package ntumc.bingo2026.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.projectile.FishingHook;
import ntumc.bingo2026.task.BingoTasks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 任務 5：用釣竿把羊往上拉 5 格以上（之後的高度變化在 BingoTasks.tick 追蹤）。 */
@Mixin(FishingHook.class)
public abstract class FishingHookMixin {
	@Inject(method = "pullEntity", at = @At("HEAD"))
	private void ntumcBingo$onPull(Entity entity, CallbackInfo ci) {
		if (entity instanceof Sheep && ((FishingHook) (Object) this).getPlayerOwner() instanceof ServerPlayer player) {
			BingoTasks.onSheepPulled(player, entity);
		}
	}
}
