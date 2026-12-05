package ntumc.bingo2026.task;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

/**
 * 任務 4：用紅石方塊直立蓋出「NTU」。
 * 'o' 必須是紅石方塊，'-' 不限。朝東西南北都可以（水平方向 4 種），躺著或倒立的不算。
 */
public final class NtuPattern {
	private static final String[] PATTERN = {
		"o---o-ooooo-o---o",
		"oo--o---o---o---o",
		"o-o-o---o---o---o",
		"o--oo---o---o---o",
		"o---o---o---ooooo",
	};

	/** 所有 'o' 的 {col, row}，row 0 = 最上面一列。 */
	private static final int[][] CELLS;

	static {
		List<int[]> cells = new ArrayList<>();
		for (int row = 0; row < PATTERN.length; row++) {
			for (int col = 0; col < PATTERN[row].length(); col++) {
				if (PATTERN[row].charAt(col) == 'o') {
					cells.add(new int[]{col, row});
				}
			}
		}
		CELLS = cells.toArray(new int[0][]);
	}

	private NtuPattern() {
	}

	/** 給玩家看的圖案示意：■ = 紅石方塊，□ = 不限。 */
	public static String diagram() {
		return String.join("\n", PATTERN).replace('o', '■').replace('-', '□');
	}

	/** 剛放下的紅石方塊 placed 是否讓圖案成形。 */
	public static boolean matches(Level level, BlockPos placed) {
		for (Direction right : Direction.Plane.HORIZONTAL) {
			// 假設 placed 是圖案中的第 i 個 'o'，反推左上角，再檢查全部
			for (int[] anchor : CELLS) {
				BlockPos topLeft = placed.relative(right, -anchor[0]).above(anchor[1]);
				if (allRedstone(level, topLeft, right)) {
					return true;
				}
			}
		}
		return false;
	}

	private static boolean allRedstone(Level level, BlockPos topLeft, Direction right) {
		for (int[] cell : CELLS) {
			BlockPos pos = topLeft.relative(right, cell[0]).below(cell[1]);
			if (!level.getBlockState(pos).is(Blocks.REDSTONE_BLOCK)) {
				return false;
			}
		}
		return true;
	}
}
