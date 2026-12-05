package ntumc.bingo2026.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import ntumc.bingo2026.task.BingoTasks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 任務 7：自由落體 100 格以上、有受到墜落傷害、而且沒死。
 * 落水、緩降等不會受傷的情況不會進到這裡或回傳 false；創造模式（可飛行）直接回傳 false。
 */
@Mixin(Player.class)
public abstract class PlayerMixin {
	@Inject(method = "causeFallDamage", at = @At("RETURN"))
	private void ntumcBingo$afterFall(double fallDistance, float damageModifier, DamageSource damageSource, CallbackInfoReturnable<Boolean> cir) {
		if ((Object) this instanceof ServerPlayer player
			&& cir.getReturnValueZ()
			&& fallDistance >= BingoTasks.FREE_FALL_DISTANCE
			&& player.isAlive()
			&& !player.isDeadOrDying()) {
			BingoTasks.complete(player, BingoTasks.FREE_FALL);
		}
	}
}
