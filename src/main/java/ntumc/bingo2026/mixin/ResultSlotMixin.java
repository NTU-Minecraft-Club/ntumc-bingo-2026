package ntumc.bingo2026.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import ntumc.bingo2026.task.BingoTasks;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 任務 12：用木炭合成火把。
 * onTake 每被呼叫一次 = 合成一次（shift 點擊連續合成時也是每次各呼叫一次）。
 * 此時合成格內的材料還沒被扣掉，用材料判斷：恰好一格木炭 + 一格木棒 → 只可能是火把。
 * （傳入的 carried 在 shift 點擊時可能已經被移空，不能拿來判斷。）
 */
@Mixin(ResultSlot.class)
public abstract class ResultSlotMixin {
	@Shadow
	@Final
	private CraftingContainer craftSlots;

	@Inject(method = "onTake", at = @At("HEAD"))
	private void ntumcBingo$onTake(Player player, ItemStack carried, CallbackInfo ci) {
		if (!(player instanceof ServerPlayer serverPlayer)) {
			return;
		}
		int charcoal = 0;
		int stick = 0;
		for (ItemStack stack : this.craftSlots.getItems()) {
			if (stack.isEmpty()) {
				continue;
			}
			if (stack.is(Items.CHARCOAL)) {
				charcoal++;
			} else if (stack.is(Items.STICK)) {
				stick++;
			} else {
				return;
			}
		}
		if (charcoal == 1 && stick == 1) {
			BingoTasks.onCharcoalTorchCrafted(serverPlayer);
		}
	}
}
