package ntumc.bingo2026;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.Event;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.monster.Creeper;
import ntumc.bingo2026.command.BingoCommand;
import ntumc.bingo2026.data.BingoData;
import ntumc.bingo2026.map.BingoMaps;
import ntumc.bingo2026.task.BingoTasks;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class NTUMCBingo2026 implements ModInitializer {
	public static final String MOD_ID = "ntumc-bingo-2026";

	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		ServerLifecycleEvents.SERVER_STARTING.register(server -> {
			BingoMaps.reload();
			BingoData.load(server);
		});
		ServerLifecycleEvents.SERVER_STOPPING.register(server -> BingoData.save());
		ServerTickEvents.END_SERVER_TICK.register(BingoTasks::tick);
		// LuckPerms 在預設 phase 的 JOIN 裡才初始化玩家權限，所以排在它之後，否則 canUse 一律是 false
		Identifier afterDefault = id("after_default");
		ServerPlayConnectionEvents.JOIN.addPhaseOrdering(Event.DEFAULT_PHASE, afterDefault);
		ServerPlayConnectionEvents.JOIN.register(afterDefault, (handler, sender, server) -> {
			BingoMaps.onJoin(handler.player);
			BingoTasks.onJoin(handler.player);
		});
		ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> BingoTasks.onPlayerLeave(handler.player));

		// 任務 2：苦力怕窒息而死，30 格內玩家都算
		ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
			if (entity instanceof Creeper && source.is(DamageTypes.IN_WALL) && entity.level() instanceof ServerLevel level) {
				BingoTasks.completeNearby(level, entity.position(), BingoTasks.SUFFOCATE_CREEPER);
			}
		});

		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> BingoCommand.register(dispatcher));
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
