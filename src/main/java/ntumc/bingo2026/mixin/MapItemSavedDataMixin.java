package ntumc.bingo2026.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import ntumc.bingo2026.map.BingoMaps;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 虛擬賓果地圖：封包依觀看者動態產生，並停用 vanilla 的玩家/展示框/旗幟標記追蹤。
 */
@Mixin(MapItemSavedData.class)
public abstract class MapItemSavedDataMixin {
	@Inject(method = "getUpdatePacket", at = @At("HEAD"), cancellable = true)
	private void ntumcBingo$dynamicPacket(MapId id, Player player, CallbackInfoReturnable<Packet<?>> cir) {
		if (BingoMaps.isVirtual((MapItemSavedData) (Object) this)) {
			cir.setReturnValue(BingoMaps.createUpdatePacket(id, player));
		}
	}

	@Inject(method = "tickCarriedBy", at = @At("HEAD"), cancellable = true)
	private void ntumcBingo$skipTracking(Player tickingPlayer, ItemStack itemStack, ItemFrame placedInFrame, CallbackInfo ci) {
		if (BingoMaps.isVirtual((MapItemSavedData) (Object) this)) {
			ci.cancel();
		}
	}

	@Inject(method = "toggleBanner", at = @At("HEAD"), cancellable = true)
	private void ntumcBingo$noBanners(LevelAccessor level, BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
		if (BingoMaps.isVirtual((MapItemSavedData) (Object) this)) {
			cir.setReturnValue(false);
		}
	}
}
