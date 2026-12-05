package ntumc.bingo2026.mixin;

import java.util.function.Consumer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import ntumc.bingo2026.task.BingoTasks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemStack.class)
public abstract class ItemStackMixin {
	/** 任務 3：合成後（vanilla 已更新「已合成」統計）檢查是否所有木門、木地板門都合成過。 */
	@Inject(method = "onCraftedBy", at = @At("RETURN"))
	private void ntumcBingo$onCrafted(Player player, int craftCount, CallbackInfo ci) {
		if (player instanceof ServerPlayer serverPlayer && BingoTasks.WOODEN_DOORS.contains(((ItemStack) (Object) this).getItem())) {
			BingoTasks.checkWoodenDoors(serverPlayer);
		}
	}

	/** 任務 6：金鋤頭耐久剩 1。 */
	@Inject(method = "applyDamage", at = @At("RETURN"))
	private void ntumcBingo$onDamaged(int newDamage, ServerPlayer player, Consumer<ItemStack> onBreak, CallbackInfo ci) {
		ItemStack self = (ItemStack) (Object) this;
		if (player != null && self.is(Items.GOLDEN_HOE) && self.getDamageValue() == self.getMaxDamage() - 1) {
			BingoTasks.complete(player, BingoTasks.GOLDEN_HOE);
		}
	}
}
