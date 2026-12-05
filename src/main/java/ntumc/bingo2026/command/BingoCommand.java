package ntumc.bingo2026.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WritableBookContent;
import net.minecraft.world.item.component.WrittenBookContent;
import ntumc.bingo2026.data.BingoData;
import ntumc.bingo2026.map.BingoMaps;
import ntumc.bingo2026.task.BingoTasks;

/**
 * /bingo map                              取得自己的賓果卡（所有玩家）
 * /bingo tasks [1-16]                     任務列表／單一任務詳細說明（所有玩家，見 TasksCommand）
 * /bingo submit <10|13>                   提交任務 10（鵝卵石）、13（村民觀察日記）（所有玩家）
 * /bingo reload                           重新讀取 config 與底圖（OP）
 * /bingo debug mark|unmark <1-16> [玩家]   手動打圈/取消（OP）
 * /bingo debug clear [玩家]                清空（OP）
 */
public final class BingoCommand {
	private static final int COBBLESTONE_REQUIRED = 27 * 64;
	private static final int DIARY_MIN_CHARACTERS = 80;

	private BingoCommand() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("bingo")
			.then(Commands.literal("map").executes(BingoCommand::giveMap))
			.then(TasksCommand.build())
			.then(Commands.literal("submit")
				.then(Commands.argument("task", IntegerArgumentType.integer(1, 16)).executes(BingoCommand::submit)))
			.then(Commands.literal("reload")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.executes(BingoCommand::reload))
			.then(Commands.literal("debug")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(cellCommand("mark", true))
				.then(cellCommand("unmark", false))
				.then(Commands.literal("clear")
					.executes(c -> clear(c, List.of(c.getSource().getPlayerOrException())))
					.then(Commands.argument("targets", EntityArgument.players())
						.executes(c -> clear(c, EntityArgument.getPlayers(c, "targets")))))));
	}

	private static LiteralArgumentBuilder<CommandSourceStack> cellCommand(String name, boolean done) {
		return Commands.literal(name)
			.then(Commands.argument("cell", IntegerArgumentType.integer(1, 16))
				.executes(c -> setCell(c, List.of(c.getSource().getPlayerOrException()), done))
				.then(Commands.argument("targets", EntityArgument.players())
					.executes(c -> setCell(c, EntityArgument.getPlayers(c, "targets"), done))));
	}

	private static int giveMap(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer player = c.getSource().getPlayerOrException();
		ItemStack stack = BingoMaps.createBoardItem();
		if (!player.getInventory().add(stack) || !stack.isEmpty()) {
			player.drop(stack, false, Prediction.SERVER_ONLY);
		}
		player.containerMenu.broadcastChanges();
		c.getSource().sendSuccess(() -> Component.literal("已給予賓果卡"), false);
		return 1;
	}

	// ---------------------------------------------------------------- submit

	private static int submit(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer player = c.getSource().getPlayerOrException();
		int task = IntegerArgumentType.getInteger(c, "task");
		return switch (task) {
			case BingoTasks.COBBLESTONE_CHEST -> submitCobblestone(c, player);
			case BingoTasks.VILLAGER_DIARY -> submitDiary(c, player);
			default -> {
				c.getSource().sendFailure(Component.literal("第 " + task + " 格不需要提交，達成條件時會自動打圈"));
				yield 0;
			}
		};
	}

	/** 任務 10：物品欄有 27 組鵝卵石，提交後扣除。 */
	private static int submitCobblestone(CommandContext<CommandSourceStack> c, ServerPlayer player) {
		if (BingoData.isCompleted(player, BingoTasks.COBBLESTONE_CHEST)) {
			c.getSource().sendFailure(Component.literal("你已經完成第 10 格了，不會再扣鵝卵石"));
			return 0;
		}
		var craftSlots = player.inventoryMenu.getCraftSlots();
		int count = player.getInventory().clearOrCountMatchingItems(s -> s.is(Items.COBBLESTONE), true, 0, craftSlots);
		if (count < COBBLESTONE_REQUIRED) {
			c.getSource().sendFailure(Component.literal("鵝卵石不足：需要 " + COBBLESTONE_REQUIRED + " 個（27 組），你目前有 " + count + " 個"));
			return 0;
		}
		player.getInventory().clearOrCountMatchingItems(s -> s.is(Items.COBBLESTONE), false, COBBLESTONE_REQUIRED, craftSlots);
		player.containerMenu.broadcastChanges();
		player.inventoryMenu.slotsChanged(player.getInventory());
		BingoTasks.complete(player, BingoTasks.COBBLESTONE_CHEST);
		return 1;
	}

	/** 任務 13：主手拿書和羽毛筆（或已署名的書），不含空白至少 80 字。可重複提交，覆蓋前一次。 */
	private static int submitDiary(CommandContext<CommandSourceStack> c, ServerPlayer player) {
		ItemStack book = player.getItemInHand(InteractionHand.MAIN_HAND);
		List<String> pages = new ArrayList<>();
		if (book.is(Items.WRITABLE_BOOK)) {
			WritableBookContent content = book.getOrDefault(DataComponents.WRITABLE_BOOK_CONTENT, WritableBookContent.EMPTY);
			for (Filterable<String> page : content.pages()) {
				pages.add(page.raw());
			}
		} else if (book.is(Items.WRITTEN_BOOK)) {
			WrittenBookContent content = book.get(DataComponents.WRITTEN_BOOK_CONTENT);
			if (content != null) {
				for (Filterable<Component> page : content.pages()) {
					pages.add(page.raw().getString());
				}
			}
		} else {
			c.getSource().sendFailure(Component.literal("請把寫好日記的「書和羽毛筆」拿在主手上"));
			return 0;
		}

		pages.removeIf(String::isBlank);
		int characters = pages.stream()
			.mapToInt(page -> (int) page.codePoints().filter(cp -> !Character.isWhitespace(cp)).count())
			.sum();
		if (characters < DIARY_MIN_CHARACTERS) {
			c.getSource().sendFailure(Component.literal("日記至少要 " + DIARY_MIN_CHARACTERS + " 字（含標點符號、不含空白），目前 " + characters + " 字"));
			return 0;
		}

		BingoData.setDiary(player, pages, characters);
		c.getSource().sendSuccess(() -> Component.literal("已提交村民觀察日記（" + pages.size() + " 頁，" + characters + " 字）。重新提交會覆蓋這次的內容"), false);
		BingoTasks.complete(player, BingoTasks.VILLAGER_DIARY);
		return 1;
	}

	// ---------------------------------------------------------------- 管理

	private static int reload(CommandContext<CommandSourceStack> c) {
		BingoMaps.reload();
		c.getSource().sendSuccess(() -> Component.literal("已重新載入賓果設定與底圖"), true);
		return 1;
	}

	private static int setCell(CommandContext<CommandSourceStack> c, Collection<ServerPlayer> targets, boolean done) {
		int task = IntegerArgumentType.getInteger(c, "cell");
		for (ServerPlayer target : targets) {
			if (done) {
				BingoTasks.complete(target, task);
			} else {
				BingoData.setCompleted(target, task, false);
			}
		}
		c.getSource().sendSuccess(() -> Component.literal((done ? "已打圈" : "已取消") + " 第 " + task + " 格（" + targets.size() + " 位玩家）"), true);
		return targets.size();
	}

	private static int clear(CommandContext<CommandSourceStack> c, Collection<ServerPlayer> targets) {
		for (ServerPlayer target : targets) {
			BingoData.clearCompleted(target);
		}
		c.getSource().sendSuccess(() -> Component.literal("已清空 " + targets.size() + " 位玩家的賓果卡（日記提交內容保留）"), true);
		return targets.size();
	}
}
