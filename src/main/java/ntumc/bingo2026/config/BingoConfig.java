package ntumc.bingo2026.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import net.minecraft.world.level.material.MapColor;
import ntumc.bingo2026.NTUMCBingo2026;

/**
 * config/ntumc-bingo-2026/config.json
 */
public final class BingoConfig {
	private static final String DEFAULT_MARK_COLOR = "EMERALD:HIGH";
	private static final String DEFAULT_LINE_COLOR = "COLOR_YELLOW:HIGH";
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

	/** 底圖檔（map_#.dat 格式，GZip NBT）。相對路徑以 config/ntumc-bingo-2026/ 為基準。 */
	public String backgroundFile = "background_map.dat";

	/** 玩家每次加入伺服器時，發送 /bingo tasks、/bingo map 的提示訊息（可點擊執行）。 */
	public boolean sendJoinMessage = false;
	/** 玩家第一次加入伺服器（還沒拿過賓果卡）時自動發一張賓果卡。 */
	public boolean giveMapOnFirstJoin = false;

	/** 4x4 格線左上角在地圖上的像素座標（0~127）。 */
	public int gridOriginX = 0;
	public int gridOriginY = 0;
	/** 每格邊長（像素）。預設 32 * 4 = 128，剛好鋪滿整張地圖。 */
	public int cellSize = 32;

	/**
	 * 顏色欄位（markColor / lineColor）可以是：
	 * <ul>
	 *   <li>數字：packed id（colorId * 4 + brightness），例如 134 = EMERALD（綠）最亮</li>
	 *   <li>字串："EMERALD" 或 "EMERALD:HIGH"（brightness 可為 LOWEST / LOW / NORMAL / HIGH，預設 HIGH）</li>
	 * </ul>
	 * 名稱即 net.minecraft.world.level.material.MapColor 的欄位名稱。
	 */
	public JsonElement markColor = new JsonPrimitive(DEFAULT_MARK_COLOR);
	/** 圈圈外半徑（像素）。 */
	public double markOuterRadius = 13.5;
	/** 圈圈線寬（像素）。 */
	public double markThickness = 2.5;

	/** 連線（直、橫、斜，共 10 條）的顏色。 */
	public JsonElement lineColor = new JsonPrimitive(DEFAULT_LINE_COLOR);
	/** 連線粗細（像素）。 */
	public double lineThickness = 3.0;
	/** 連線兩端超出頭尾格子中心的長度（像素）。 */
	public double lineExtend = 12.0;

	private transient int resolvedMarkColor = -1;
	private transient int resolvedLineColor = -1;

	public int markColorPackedId() {
		if (this.resolvedMarkColor < 0) {
			this.resolvedMarkColor = parseColor(this.markColor);
		}
		return this.resolvedMarkColor;
	}

	public int lineColorPackedId() {
		if (this.resolvedLineColor < 0) {
			this.resolvedLineColor = parseColor(this.lineColor);
		}
		return this.resolvedLineColor;
	}

	public static Path configDir() {
		return net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve(NTUMCBingo2026.MOD_ID);
	}

	public Path backgroundPath() {
		Path p = Path.of(this.backgroundFile);
		return p.isAbsolute() ? p : configDir().resolve(p);
	}

	public static BingoConfig load() {
		Path dir = configDir();
		Path file = dir.resolve("config.json");
		BingoConfig config;
		try {
			Files.createDirectories(dir);
			if (Files.exists(file)) {
				try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
					config = GSON.fromJson(reader, BingoConfig.class);
				}
				if (config == null) {
					config = new BingoConfig();
				}
				// 寫回一次，讓新版本加入的欄位出現在設定檔裡（失敗也不影響已讀到的設定）
				try {
					write(file, config);
				} catch (IOException e) {
					NTUMCBingo2026.LOGGER.warn("無法寫回設定檔 {}", file, e);
				}
			} else {
				config = new BingoConfig();
				write(file, config);
				NTUMCBingo2026.LOGGER.info("已建立預設設定檔 {}", file);
			}
		} catch (IOException | RuntimeException e) {
			NTUMCBingo2026.LOGGER.error("讀取設定檔 {} 失敗，改用預設值", file, e);
			config = new BingoConfig();
		}

		config.validate();
		return config;
	}

	private static void write(Path file, BingoConfig config) throws IOException {
		try (Writer writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
			GSON.toJson(config, writer);
		}
	}

	private void validate() {
		if (this.cellSize <= 0) {
			NTUMCBingo2026.LOGGER.warn("cellSize 必須 > 0，改用 32");
			this.cellSize = 32;
		}
		this.resolvedMarkColor = resolveColor("markColor", this.markColor, DEFAULT_MARK_COLOR);
		this.resolvedLineColor = resolveColor("lineColor", this.lineColor, DEFAULT_LINE_COLOR);
	}

	private static int resolveColor(String name, JsonElement value, String fallback) {
		try {
			return parseColor(value);
		} catch (IllegalArgumentException e) {
			NTUMCBingo2026.LOGGER.warn("{} 無效（{}），改用 {}", name, e.getMessage(), fallback);
			return parseColor(new JsonPrimitive(fallback));
		}
	}

	private static int parseColor(JsonElement element) {
		if (element == null || !element.isJsonPrimitive()) {
			throw new IllegalArgumentException("必須是數字或字串");
		}
		JsonPrimitive primitive = element.getAsJsonPrimitive();
		if (primitive.isNumber()) {
			int v = primitive.getAsInt();
			if (v < 0 || v > 255) {
				throw new IllegalArgumentException("packed id 必須介於 0~255：" + v);
			}
			return v;
		}

		String[] parts = primitive.getAsString().trim().toUpperCase(Locale.ROOT).split(":", 2);
		MapColor color = mapColorByName(parts[0]);
		MapColor.Brightness brightness = parts.length > 1 ? MapColor.Brightness.valueOf(parts[1].trim()) : MapColor.Brightness.HIGH;
		return color.getPackedId(brightness) & 0xFF;
	}

	private static MapColor mapColorByName(String name) {
		try {
			Field field = MapColor.class.getField(name);
			if (Modifier.isStatic(field.getModifiers()) && field.getType() == MapColor.class) {
				return (MapColor) field.get(null);
			}
		} catch (NoSuchFieldException | IllegalAccessException ignored) {
		}
		throw new IllegalArgumentException("找不到 MapColor." + name);
	}
}
