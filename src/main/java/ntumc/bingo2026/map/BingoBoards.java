package ntumc.bingo2026.map;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

/**
 * 玩家賓果進度。
 *
 * <p>TODO: 目前只存在記憶體中（伺服器重開就消失），僅供 /bingo debug 測試動態地圖用。
 * 之後要換成真正的任務偵測與持久化儲存。
 */
public final class BingoBoards {
	private static final Map<UUID, Integer> MARKS = new HashMap<>();

	private BingoBoards() {
	}

	/** bit i = 第 i 格已完成（row-major，0 = 左上）。 */
	public static int getMarks(ServerPlayer player) {
		return MARKS.getOrDefault(player.getUUID(), 0);
	}

	public static void setMarks(ServerPlayer player, int marks) {
		MARKS.put(player.getUUID(), marks & 0xFFFF);
	}

	public static void setCell(ServerPlayer player, int cell, boolean done) {
		int marks = getMarks(player);
		marks = done ? marks | (1 << cell) : marks & ~(1 << cell);
		setMarks(player, marks);
	}
}
