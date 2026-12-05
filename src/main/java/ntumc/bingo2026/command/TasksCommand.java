package ntumc.bingo2026.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import ntumc.bingo2026.data.BingoData;
import ntumc.bingo2026.map.BingoMapRenderer;
import ntumc.bingo2026.task.BingoTasks;
import ntumc.bingo2026.task.TaskInfo;

/**
 * /bingo tasks          16 個任務的簡易敘述與完成狀態，每項可點擊查看詳細說明
 * /bingo tasks <1-16>   單一任務的詳細說明
 */
public final class TasksCommand {
	private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

	private TasksCommand() {
	}

	public static LiteralArgumentBuilder<CommandSourceStack> build() {
		return Commands.literal("tasks")
			.executes(TasksCommand::list)
			.then(Commands.argument("task", IntegerArgumentType.integer(1, BingoMapRenderer.CELLS))
				.executes(c -> detail(c, IntegerArgumentType.getInteger(c, "task"))));
	}

	private static int list(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
		ServerPlayer player = c.getSource().getPlayerOrException();
		int marks = BingoData.getMarks(player);

		MutableComponent message = Component.empty()
			.append(Component.literal("━━━ NTUMC 賓果任務 ━━━").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
			.append("\n")
			.append(Component.literal("已完成 " + Integer.bitCount(marks) + "/" + BingoMapRenderer.CELLS + " 格，"
				+ BingoMapRenderer.countLines(marks) + " 條連線").withStyle(ChatFormatting.YELLOW));

		for (int task = 1; task <= BingoMapRenderer.CELLS; task++) {
			boolean done = (marks & (1 << (task - 1))) != 0;
			ClickEvent click = detailClick(task);
			message.append("\n")
				.append(statusIcon(done))
				.append(Component.literal(" " + task + ". " + TaskInfo.get(task).title())
					.withStyle(done ? ChatFormatting.GRAY : ChatFormatting.WHITE)
					.withStyle(s -> s.withClickEvent(click).withHoverEvent(detailHover())))
				.append(" ")
				.append(Component.literal("[詳細]")
					.withStyle(ChatFormatting.AQUA)
					.withStyle(s -> s.withClickEvent(click).withHoverEvent(detailHover())));
		}

		c.getSource().sendSuccess(() -> message, false);
		return Integer.bitCount(marks);
	}

	private static int detail(CommandContext<CommandSourceStack> c, int task) throws CommandSyntaxException {
		ServerPlayer player = c.getSource().getPlayerOrException();
		TaskInfo info = TaskInfo.get(task);
		String completedAt = BingoData.getCompletedAt(player, task);

		MutableComponent message = Component.empty()
			.append(Component.literal("━━━ 第 " + task + " 格：" + info.title() + " ━━━").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
			.append("\n")
			.append(Component.literal("狀態：").withStyle(ChatFormatting.YELLOW))
			.append(completedAt != null
				? Component.literal("✔ 已完成（" + formatTime(completedAt) + "）").withStyle(ChatFormatting.GREEN)
				: Component.literal("✘ 未完成").withStyle(ChatFormatting.RED));

		for (String paragraph : info.detail()) {
			message.append("\n").append(Component.literal(paragraph).withStyle(ChatFormatting.WHITE));
		}

		if (task == BingoTasks.ALL_WOODEN_DOORS) {
			appendDoorProgress(message, player);
		}

		message.append("\n");
		if (info.submit() != null) {
			message.append(Component.literal("[點我輸入 " + info.submit() + "]")
					.withStyle(ChatFormatting.GREEN)
					.withStyle(s -> s.withClickEvent(new ClickEvent.SuggestCommand(info.submit()))
						.withHoverEvent(new HoverEvent.ShowText(Component.literal("把指令放進聊天欄")))))
				.append(" ");
		}
		message.append(Component.literal("[« 回到任務列表]")
			.withStyle(ChatFormatting.AQUA)
			.withStyle(s -> s.withClickEvent(new ClickEvent.RunCommand("bingo tasks"))
				.withHoverEvent(new HoverEvent.ShowText(Component.literal("查看全部任務")))));

		c.getSource().sendSuccess(() -> message, false);
		return completedAt != null ? 1 : 0;
	}

	/** 任務 3：已合成幾種，以及還沒合成的物品（物品名稱用翻譯鍵，會顯示成玩家的遊戲語言）。 */
	private static void appendDoorProgress(MutableComponent message, ServerPlayer player) {
		List<Item> missing = BingoTasks.missingWoodenDoors(player);
		int total = BingoTasks.WOODEN_DOORS.size();
		message.append("\n")
			.append(Component.literal("合成進度：").withStyle(ChatFormatting.YELLOW))
			.append(Component.literal((total - missing.size()) + "/" + total)
				.withStyle(missing.isEmpty() ? ChatFormatting.GREEN : ChatFormatting.WHITE));
		if (missing.isEmpty()) {
			return;
		}
		message.append("\n").append(Component.literal("尚未合成：").withStyle(ChatFormatting.YELLOW));
		for (int i = 0; i < missing.size(); i++) {
			if (i > 0) {
				message.append(Component.literal("、").withStyle(ChatFormatting.GRAY));
			}
			message.append(missing.get(i).getDefaultInstance().getHoverName().copy().withStyle(ChatFormatting.RED));
		}
	}

	private static Component statusIcon(boolean done) {
		return done
			? Component.literal("✔").withStyle(ChatFormatting.GREEN)
			: Component.literal("✘").withStyle(ChatFormatting.RED);
	}

	private static ClickEvent detailClick(int task) {
		return new ClickEvent.RunCommand("bingo tasks " + task);
	}

	private static HoverEvent detailHover() {
		return new HoverEvent.ShowText(Component.literal("點擊查看詳細說明"));
	}

	private static String formatTime(String iso) {
		try {
			return OffsetDateTime.parse(iso).format(TIME_FORMAT);
		} catch (DateTimeParseException e) {
			return iso;
		}
	}
}
