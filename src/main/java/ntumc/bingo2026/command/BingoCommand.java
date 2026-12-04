package ntumc.bingo2026.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Collection;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.ItemStack;
import ntumc.bingo2026.map.BingoBoards;
import ntumc.bingo2026.map.BingoMaps;

/**
 * /bingo map                              取得自己的賓果卡（所有玩家）
 * /bingo reload                           重新讀取 config 與底圖（OP）
 * /bingo debug mark|unmark <1-16> [玩家]   手動打圈/取消（OP，任務偵測完成前的測試用）
 * /bingo debug clear [玩家]                清空（OP）
 */
public final class BingoCommand {
	private BingoCommand() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("bingo")
			.then(Commands.literal("map").executes(BingoCommand::giveMap))
			.then(Commands.literal("reload")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.executes(BingoCommand::reload))
			.then(Commands.literal("debug")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(cellCommand("mark", true))
				.then(cellCommand("unmark", false))
				.then(Commands.literal("clear")
					.executes(c -> clear(c, java.util.List.of(c.getSource().getPlayerOrException())))
					.then(Commands.argument("targets", EntityArgument.players())
						.executes(c -> clear(c, EntityArgument.getPlayers(c, "targets")))))));
	}

	private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> cellCommand(String name, boolean done) {
		return Commands.literal(name)
			.then(Commands.argument("cell", IntegerArgumentType.integer(1, 16))
				.executes(c -> setCell(c, java.util.List.of(c.getSource().getPlayerOrException()), done))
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

	private static int reload(CommandContext<CommandSourceStack> c) {
		BingoMaps.reload();
		c.getSource().sendSuccess(() -> Component.literal("已重新載入賓果設定與底圖"), true);
		return 1;
	}

	private static int setCell(CommandContext<CommandSourceStack> c, Collection<ServerPlayer> targets, boolean done) {
		int cell = IntegerArgumentType.getInteger(c, "cell") - 1;
		for (ServerPlayer target : targets) {
			BingoBoards.setCell(target, cell, done);
		}
		c.getSource().sendSuccess(() -> Component.literal((done ? "已打圈" : "已取消") + " 第 " + (cell + 1) + " 格（" + targets.size() + " 位玩家）"), true);
		return targets.size();
	}

	private static int clear(CommandContext<CommandSourceStack> c, Collection<ServerPlayer> targets) {
		for (ServerPlayer target : targets) {
			BingoBoards.setMarks(target, 0);
		}
		c.getSource().sendSuccess(() -> Component.literal("已清空 " + targets.size() + " 位玩家的賓果卡"), true);
		return targets.size();
	}
}
