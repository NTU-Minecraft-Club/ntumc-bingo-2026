package ntumc.bingo2026.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.FireChargeItem;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.context.UseOnContext;
import ntumc.bingo2026.task.BingoTasks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 任務 9：記下「正在用打火石／火焰彈點火」的玩家。
 * useOn 內放置火焰時，BaseFireBlock#onPlace 會在同一次呼叫中生成傳送門（見 PortalShapeMixin）。
 */
@Mixin({FlintAndSteelItem.class, FireChargeItem.class})
public abstract class IgniterItemMixin {
	@Inject(method = "useOn", at = @At("HEAD"))
	private void ntumcBingo$beginIgnite(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
		if (context.getPlayer() instanceof ServerPlayer player) {
			BingoTasks.beginIgnite(player);
		}
	}

	@Inject(method = "useOn", at = @At("RETURN"))
	private void ntumcBingo$endIgnite(UseOnContext context, CallbackInfoReturnable<InteractionResult> cir) {
		BingoTasks.endIgnite();
	}
}
