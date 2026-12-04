package ntumc.bingo2026;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.resources.Identifier;
import ntumc.bingo2026.command.BingoCommand;
import ntumc.bingo2026.map.BingoMaps;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class NTUMCBingo2026 implements ModInitializer {
	public static final String MOD_ID = "ntumc-bingo-2026";

	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		ServerLifecycleEvents.SERVER_STARTING.register(server -> BingoMaps.reload());
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> BingoCommand.register(dispatcher));
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
