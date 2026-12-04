package ntumc.bingo2026.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import ntumc.bingo2026.map.BingoMaps;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 保留區段內的地圖 ID 不經過 SavedDataStorage（不讀檔、不存檔），改由 {@link BingoMaps} 提供虛擬資料。
 */
@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {
	@Inject(method = "getMapData", at = @At("HEAD"), cancellable = true)
	private void ntumcBingo$getVirtualMapData(MapId id, CallbackInfoReturnable<MapItemSavedData> cir) {
		if (BingoMaps.isReserved(id.id())) {
			cir.setReturnValue(BingoMaps.getVirtualData(id.id()));
		}
	}

	@Inject(method = "setMapData", at = @At("HEAD"), cancellable = true)
	private void ntumcBingo$blockReservedMapData(MapId id, MapItemSavedData data, CallbackInfo ci) {
		if (BingoMaps.isReserved(id.id())) {
			ci.cancel();
		}
	}
}
