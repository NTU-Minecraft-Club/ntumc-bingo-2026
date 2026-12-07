package ntumc.bingo2026.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import ntumc.bingo2026.task.BingoTasks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 任務 14：終界使者站在裝水的鍋釜裡。
 * entityInside 只有在實體碰撞箱碰到鍋釜內的水（getEntityInsideCollisionShape）時才會被呼叫，
 * 站在鍋釜旁邊不算。粉雪鍋釜也是 LayeredCauldronBlock，所以要另外檢查是不是水鍋釜。
 */
@Mixin(LayeredCauldronBlock.class)
public abstract class LayeredCauldronBlockMixin {
	@Inject(method = "entityInside", at = @At("HEAD"))
	private void ntumcBingo$onEntityInside(BlockState state, Level level, BlockPos pos, Entity entity,
		InsideBlockEffectApplier effectApplier, boolean isPrecise, CallbackInfo ci) {
		if (entity instanceof Enderman && state.is(Blocks.WATER_CAULDRON) && level instanceof ServerLevel serverLevel) {
			BingoTasks.completeNearby(serverLevel, pos, BingoTasks.ENDERMAN_CAULDRON);
		}
	}
}
