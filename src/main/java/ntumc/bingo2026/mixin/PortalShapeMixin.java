package ntumc.bingo2026.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.portal.PortalShape;
import ntumc.bingo2026.task.BingoTasks;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 任務 9：點燃最大尺寸（外框 23x23，內部 21x21）的地獄傳送門。
 * 只算用打火石或火焰彈點火的玩家（見 IgniterItemMixin）；火焰蔓延、岩漿、發射器等點燃的不算。
 */
@Mixin(PortalShape.class)
public abstract class PortalShapeMixin {
	@Shadow @Final private int height;
	@Shadow @Final private int width;

	@Inject(method = "createPortalBlocks", at = @At("HEAD"))
	private void ntumcBingo$onCreate(LevelAccessor level, CallbackInfo ci) {
		if (level instanceof ServerLevel serverLevel && this.width == PortalShape.MAX_WIDTH && this.height == PortalShape.MAX_HEIGHT) {
			BingoTasks.onMaxPortalLit(serverLevel);
		}
	}
}
