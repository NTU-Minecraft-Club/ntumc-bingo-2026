package ntumc.bingo2026.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import ntumc.bingo2026.NTUMCBingo2026;
import ntumc.bingo2026.map.BingoMapRenderer;

/**
 * 玩家資料，存在伺服器根目錄的 ntumc-bingo-2026-data.json。
 * 每次有變動就整份重寫（玩家數 < 50，檔案很小）。活動結束後直接人工讀這個檔整理。
 */
public final class BingoData {
	public static final String FILE_NAME = "ntumc-bingo-2026-data.json";
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

	private static Path file;
	private static Root root = new Root();

	private BingoData() {
	}

	/** JSON 根節點：{ "players": { "<uuid>": {...} } } */
	private static final class Root {
		Map<String, PlayerRecord> players = new LinkedHashMap<>();
	}

	public static final class PlayerRecord {
		/** 最後一次看到的玩家名稱，方便人工辨識。 */
		public String name;
		/** 任務編號（1~16）→ 完成時間。 */
		public TreeMap<Integer, String> completed = new TreeMap<>();
		/** 目前連線數（由 completed 算出，只是方便人工讀檔）。 */
		public int lines;
		/** 是否拿過賓果卡（自動發卡或 /bingo map），用來判斷「第一次加入」要不要自動發卡。 */
		public boolean mapGiven;
		/** 任務 13 提交的村民觀察日記。 */
		public Diary diary;
	}

	public static final class Diary {
		public List<String> pages;
		/** 不含空白字元的字數。 */
		public int characters;
		public String submittedAt;
	}

	public static void load(MinecraftServer server) {
		file = server.getServerDirectory().resolve(FILE_NAME);
		root = new Root();
		if (Files.exists(file)) {
			try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
				Root loaded = GSON.fromJson(reader, Root.class);
				if (loaded != null && loaded.players != null) {
					root = loaded;
				}
				NTUMCBingo2026.LOGGER.info("已讀取 {} 位玩家的賓果資料", root.players.size());
			} catch (IOException | RuntimeException e) {
				// 讀檔失敗時不要用空資料覆蓋掉原檔
				Path backup = file.resolveSibling(FILE_NAME + ".broken-" + System.currentTimeMillis());
				try {
					Files.copy(file, backup);
				} catch (IOException ignored) {
				}
				NTUMCBingo2026.LOGGER.error("讀取 {} 失敗，原檔已備份為 {}", file, backup, e);
			}
		}
		for (PlayerRecord record : root.players.values()) {
			if (record.completed == null) {
				record.completed = new TreeMap<>();
			}
		}
	}

	public static void save() {
		if (file == null) {
			return;
		}
		try {
			Path tmp = file.resolveSibling(FILE_NAME + ".tmp");
			try (Writer writer = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
				GSON.toJson(root, writer);
			}
			try {
				Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			} catch (AtomicMoveNotSupportedException e) {
				Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (IOException e) {
			NTUMCBingo2026.LOGGER.error("寫入 {} 失敗", file, e);
		}
	}

	public static PlayerRecord get(ServerPlayer player) {
		String uuid = player.getUUID().toString();
		PlayerRecord record = root.players.get(uuid);
		if (record == null) {
			record = new PlayerRecord();
			root.players.put(uuid, record);
		}
		record.name = player.getPlainTextName();
		return record;
	}

	public static boolean isCompleted(ServerPlayer player, int task) {
		PlayerRecord record = root.players.get(player.getUUID().toString());
		return record != null && record.completed.containsKey(task);
	}

	public static boolean isMapGiven(ServerPlayer player) {
		PlayerRecord record = root.players.get(player.getUUID().toString());
		return record != null && record.mapGiven;
	}

	public static void markMapGiven(ServerPlayer player) {
		PlayerRecord record = get(player);
		if (!record.mapGiven) {
			record.mapGiven = true;
			save();
		}
	}

	/** @return 完成時間（ISO-8601），未完成時為 null */
	public static String getCompletedAt(ServerPlayer player, int task) {
		PlayerRecord record = root.players.get(player.getUUID().toString());
		return record == null ? null : record.completed.get(task);
	}

	/** bit (task - 1) = 任務已完成。 */
	public static int getMarks(ServerPlayer player) {
		PlayerRecord record = root.players.get(player.getUUID().toString());
		if (record == null) {
			return 0;
		}
		int marks = 0;
		for (int task : record.completed.keySet()) {
			if (task >= 1 && task <= BingoMapRenderer.CELLS) {
				marks |= 1 << (task - 1);
			}
		}
		return marks;
	}

	/** @return 原本未完成、這次新完成時回傳 true */
	public static boolean setCompleted(ServerPlayer player, int task, boolean done) {
		PlayerRecord record = get(player);
		boolean changed = done
			? record.completed.putIfAbsent(task, now()) == null
			: record.completed.remove(task) != null;
		if (changed) {
			record.lines = BingoMapRenderer.countLines(getMarks(player));
			save();
		}
		return changed;
	}

	public static void clearCompleted(ServerPlayer player) {
		PlayerRecord record = get(player);
		record.completed.clear();
		record.lines = 0;
		save();
	}

	public static void setDiary(ServerPlayer player, List<String> pages, int characters) {
		Diary diary = new Diary();
		diary.pages = pages;
		diary.characters = characters;
		diary.submittedAt = now();
		get(player).diary = diary;
		save();
	}

	private static String now() {
		return OffsetDateTime.now().truncatedTo(ChronoUnit.SECONDS).toString();
	}
}
