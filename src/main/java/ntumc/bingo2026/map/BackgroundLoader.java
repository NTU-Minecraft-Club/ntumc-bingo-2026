package ntumc.bingo2026.map;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import ntumc.bingo2026.NTUMCBingo2026;
import ntumc.bingo2026.config.BingoConfig;

/**
 * 讀取 map_#.dat（https://minecraft.wiki/w/Map_item_format）中的 data.colors 作為底圖。
 */
public final class BackgroundLoader {
	private BackgroundLoader() {
	}

	public static byte[] load(BingoConfig config) {
		Path path = config.backgroundPath();
		if (!Files.isRegularFile(path)) {
			NTUMCBingo2026.LOGGER.warn("找不到底圖檔 {}，改用內建的簡易格線底圖", path);
			return BingoMapRenderer.fallbackBackground(config);
		}

		try {
			CompoundTag root = readNbt(path);
			// 標準格式是 root.data.colors；部分工具直接把 colors 放在 root
			Optional<byte[]> colors = root.getCompound("data").flatMap(d -> d.getByteArray("colors"))
				.or(() -> root.getByteArray("colors"));
			if (colors.isEmpty()) {
				throw new IOException("檔案內沒有 data.colors");
			}
			byte[] bytes = colors.get();
			if (bytes.length != BingoMapRenderer.SIZE * BingoMapRenderer.SIZE) {
				throw new IOException("colors 長度應為 16384，實際為 " + bytes.length);
			}
			NTUMCBingo2026.LOGGER.info("已載入賓果底圖 {}", path);
			return bytes.clone();
		} catch (IOException | RuntimeException e) {
			NTUMCBingo2026.LOGGER.error("讀取底圖檔 {} 失敗，改用內建的簡易格線底圖", path, e);
			return BingoMapRenderer.fallbackBackground(config);
		}
	}

	private static CompoundTag readNbt(Path path) throws IOException {
		try {
			return NbtIo.readCompressed(path, NbtAccounter.uncompressedQuota());
		} catch (IOException gzipFailure) {
			// 有些工具輸出未壓縮的 NBT
			CompoundTag tag = NbtIo.read(path);
			if (tag == null) {
				throw gzipFailure;
			}
			return tag;
		}
	}
}
