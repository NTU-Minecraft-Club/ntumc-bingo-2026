package ntumc.bingo2026.map;

import ntumc.bingo2026.config.BingoConfig;

/**
 * 純粹的像素運算：把底圖複製一份，再在已完成的格子上畫圈。
 * 不依賴任何 Minecraft 類別，方便單獨測試。
 */
public final class BingoMapRenderer {
	public static final int SIZE = 128;
	public static final int GRID = 4;
	public static final int CELLS = GRID * GRID;

	/**
	 * 10 條可能的連線：4 橫、4 直、2 斜。每條以 {起點格, 終點格} 表示（格子編號 row-major，0 = 左上）。
	 */
	public static final int[][] LINES = {
		{0, 3}, {4, 7}, {8, 11}, {12, 15},   // 橫
		{0, 12}, {1, 13}, {2, 14}, {3, 15},  // 直
		{0, 15}, {3, 12}                     // 斜
	};
	/** 每條連線包含的格子 bitmask，順序同 {@link #LINES}。 */
	public static final int[] LINE_MASKS = new int[LINES.length];

	static {
		for (int i = 0; i < LINES.length; i++) {
			int from = LINES[i][0];
			int to = LINES[i][1];
			int step = (to - from) / (GRID - 1);
			int mask = 0;
			for (int k = 0; k < GRID; k++) {
				mask |= 1 << (from + step * k);
			}
			LINE_MASKS[i] = mask;
		}
	}

	/** 已完成的連線數（0~10），之後決定抽獎資格可以直接用。 */
	public static int countLines(int marks) {
		int count = 0;
		for (int mask : LINE_MASKS) {
			if ((marks & mask) == mask) {
				count++;
			}
		}
		return count;
	}

	private BingoMapRenderer() {
	}

	/**
	 * @param background 128*128 的地圖色碼（packed id：colorId * 4 + brightness）
	 * @param marks      bit i 代表第 i 格（row-major，0 = 左上，15 = 右下）已完成
	 * @return 新的 128*128 色碼陣列，可直接放進 MapPatch
	 */
	public static byte[] render(byte[] background, int marks, BingoConfig config) {
		byte[] out = background.clone();
		if (marks == 0) {
			return out;
		}

		double outer = config.markOuterRadius;
		double inner = Math.max(0.0, outer - config.markThickness);
		double outerSq = outer * outer;
		double innerSq = inner * inner;
		byte color = (byte) config.markColorPackedId();
		int reach = (int) Math.ceil(outer) + 1;

		for (int cell = 0; cell < CELLS; cell++) {
			if ((marks & (1 << cell)) == 0) {
				continue;
			}

			double cx = cellCenterX(cell, config);
			double cy = cellCenterY(cell, config);

			int minX = Math.max(0, (int) Math.floor(cx) - reach);
			int maxX = Math.min(SIZE - 1, (int) Math.ceil(cx) + reach);
			int minY = Math.max(0, (int) Math.floor(cy) - reach);
			int maxY = Math.min(SIZE - 1, (int) Math.ceil(cy) + reach);

			for (int y = minY; y <= maxY; y++) {
				double dy = y + 0.5 - cy;
				for (int x = minX; x <= maxX; x++) {
					double dx = x + 0.5 - cx;
					double distSq = dx * dx + dy * dy;
					if (distSq <= outerSq && distSq >= innerSq) {
						out[x + y * SIZE] = color;
					}
				}
			}
		}

		drawLines(out, marks, config);
		return out;
	}

	/** 在完成的連線上畫粗線（畫在圈圈之上）。 */
	private static void drawLines(byte[] out, int marks, BingoConfig config) {
		double half = config.lineThickness / 2.0;
		double halfSq = half * half;
		byte color = (byte) config.lineColorPackedId();

		for (int i = 0; i < LINES.length; i++) {
			if ((marks & LINE_MASKS[i]) != LINE_MASKS[i]) {
				continue;
			}

			double ax = cellCenterX(LINES[i][0], config);
			double ay = cellCenterY(LINES[i][0], config);
			double bx = cellCenterX(LINES[i][1], config);
			double by = cellCenterY(LINES[i][1], config);

			// 兩端各往外延伸 lineExtend
			double len = Math.hypot(bx - ax, by - ay);
			double ux = (bx - ax) / len;
			double uy = (by - ay) / len;
			ax -= ux * config.lineExtend;
			ay -= uy * config.lineExtend;
			bx += ux * config.lineExtend;
			by += uy * config.lineExtend;

			double dx = bx - ax;
			double dy = by - ay;
			double segLenSq = dx * dx + dy * dy;

			int minX = Math.max(0, (int) Math.floor(Math.min(ax, bx) - half) - 1);
			int maxX = Math.min(SIZE - 1, (int) Math.ceil(Math.max(ax, bx) + half) + 1);
			int minY = Math.max(0, (int) Math.floor(Math.min(ay, by) - half) - 1);
			int maxY = Math.min(SIZE - 1, (int) Math.ceil(Math.max(ay, by) + half) + 1);

			for (int y = minY; y <= maxY; y++) {
				double py = y + 0.5;
				for (int x = minX; x <= maxX; x++) {
					double px = x + 0.5;
					// 點到線段的最短距離
					double t = ((px - ax) * dx + (py - ay) * dy) / segLenSq;
					t = Math.max(0.0, Math.min(1.0, t));
					double ex = px - (ax + t * dx);
					double ey = py - (ay + t * dy);
					if (ex * ex + ey * ey <= halfSq) {
						out[x + y * SIZE] = color;
					}
				}
			}
		}
	}

	private static double cellCenterX(int cell, BingoConfig config) {
		return config.gridOriginX + (cell % GRID) * config.cellSize + config.cellSize / 2.0;
	}

	private static double cellCenterY(int cell, BingoConfig config) {
		return config.gridOriginY + (cell / GRID) * config.cellSize + config.cellSize / 2.0;
	}

	/** 找不到底圖檔時使用的簡易底圖：淺灰底 + 深灰格線。 */
	public static byte[] fallbackBackground(BingoConfig config) {
		byte[] out = new byte[SIZE * SIZE];
		byte fill = (byte) (22 << 2 | 2);  // COLOR_LIGHT_GRAY, HIGH
		byte line = (byte) (21 << 2 | 1);  // COLOR_GRAY, NORMAL
		java.util.Arrays.fill(out, fill);
		for (int i = 0; i <= GRID; i++) {
			int x = Math.min(SIZE - 1, config.gridOriginX + i * config.cellSize - (i == GRID ? 1 : 0));
			int y = Math.min(SIZE - 1, config.gridOriginY + i * config.cellSize - (i == GRID ? 1 : 0));
			for (int t = 0; t < SIZE; t++) {
				if (x >= 0) out[x + t * SIZE] = line;
				if (y >= 0) out[t + y * SIZE] = line;
			}
		}
		return out;
	}
}
