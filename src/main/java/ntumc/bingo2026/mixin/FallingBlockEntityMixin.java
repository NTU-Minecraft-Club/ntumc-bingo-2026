package ntumc.bingo2026.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import ntumc.bingo2026.task.BingoTasks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 任務 16：鐵砧落地摔壞。
 * callOnBrokenAfterFall 在「摔壞」和「無法放置、掉成物品」兩種情況都會被呼叫；
 * 只有摔壞時 cancelDrop 會是 true（見 FallingBlockEntity#causeFallDamage）。
 */
@Mixin(FallingBlockEntity.class)
public abstract class FallingBlockEntityMixin {
	@Shadow private BlockState blockState;
	@Shadow private boolean cancelDrop;

	@Inject(method = "callOnBrokenAfterFall", at = @At("HEAD"))
	private void ntumcBingo$onBroken(Block block, BlockPos pos, CallbackInfo ci) {
		if (this.cancelDrop && this.blockState.is(BlockTags.ANVIL)
			&& ((FallingBlockEntity) (Object) this).level() instanceof ServerLevel level) {
			BingoTasks.completeNearby(level, pos, BingoTasks.BREAK_ANVIL);
		}
	}
}
