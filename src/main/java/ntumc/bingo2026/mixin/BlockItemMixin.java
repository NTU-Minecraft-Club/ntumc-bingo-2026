package ntumc.bingo2026.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import ntumc.bingo2026.task.BingoTasks;
import ntumc.bingo2026.task.NtuPattern;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 任務 4：玩家每放一個紅石方塊就檢查 NTU 圖案。 */
@Mixin(BlockItem.class)
public abstract class BlockItemMixin {
	@Inject(method = "place", at = @At("RETURN"))
	private void ntumcBingo$afterPlace(BlockPlaceContext context, CallbackInfoReturnable<InteractionResult> cir) {
		if (!(cir.getReturnValue() instanceof InteractionResult.Success) || !(context.getPlayer() instanceof ServerPlayer player)) {
			return;
		}
		Level level = context.getLevel();
		BlockPos pos = context.getClickedPos();
		if (level.getBlockState(pos).is(Blocks.REDSTONE_BLOCK) && NtuPattern.matches(level, pos)) {
			BingoTasks.complete(player, BingoTasks.NTU_REDSTONE);
		}
	}
}
