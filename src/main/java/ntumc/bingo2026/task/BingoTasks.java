package ntumc.bingo2026.task;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import ntumc.bingo2026.BingoPermissions;
import ntumc.bingo2026.data.BingoData;
import ntumc.bingo2026.map.BingoMapRenderer;
import org.jspecify.annotations.Nullable;

/**
 * 16 個賓果任務的完成判定。各種遊戲事件（mixin、Fabric event）最後都呼叫 {@link #complete}。
 *
 * <pre>
 *  1  2  3  4
 *  5  6  7  8
 *  9 10 11 12
 * 13 14 15 16
 * </pre>
 */
public final class BingoTasks {
	public static final int BULLSEYE = 1;
	public static final int SUFFOCATE_CREEPER = 2;
	public static final int ALL_WOODEN_DOORS = 3;
	public static final int NTU_REDSTONE = 4;
	public static final int FISH_SHEEP = 5;
	public static final int GOLDEN_HOE = 6;
	public static final int FREE_FALL = 7;
	public static final int STAR_TRADER = 8;
	public static final int MAX_NETHER_PORTAL = 9;
	public static final int COBBLESTONE_CHEST = 10;
	public static final int LEVEL_29 = 11;
	public static final int CHARCOAL_TORCHES = 12;
	public static final int VILLAGER_DIARY = 13;
	public static final int ENDERMAN_CAULDRON = 14;
	public static final int SOUND_OF_MUSIC = 15;
	public static final int BREAK_ANVIL = 16;

	/** 任務 2、14、16：事件發生地點方圓幾格內的玩家都算完成。 */
	public static final double NEARBY_RADIUS = 30.0;

	private static final Map<Identifier, Integer> ADVANCEMENT_TASKS = Map.of(
		Identifier.withDefaultNamespace("adventure/bullseye"), BULLSEYE,
		Identifier.withDefaultNamespace("adventure/trade_at_world_height"), STAR_TRADER,
		Identifier.withDefaultNamespace("adventure/play_jukebox_in_meadows"), SOUND_OF_MUSIC
	);

	/** 任務 3：13 種木門 + 13 種木地板門。 */
	public static final List<Item> WOODEN_DOORS = List.of(
		Items.OAK_DOOR, Items.SPRUCE_DOOR, Items.BIRCH_DOOR, Items.JUNGLE_DOOR, Items.ACACIA_DOOR,
		Items.DARK_OAK_DOOR, Items.MANGROVE_DOOR, Items.CHERRY_DOOR, Items.PALE_OAK_DOOR, Items.POPLAR_DOOR,
		Items.BAMBOO_DOOR, Items.CRIMSON_DOOR, Items.WARPED_DOOR,
		Items.OAK_TRAPDOOR, Items.SPRUCE_TRAPDOOR, Items.BIRCH_TRAPDOOR, Items.JUNGLE_TRAPDOOR, Items.ACACIA_TRAPDOOR,
		Items.DARK_OAK_TRAPDOOR, Items.MANGROVE_TRAPDOOR, Items.CHERRY_TRAPDOOR, Items.PALE_OAK_TRAPDOOR, Items.POPLAR_TRAPDOOR,
		Items.BAMBOO_TRAPDOOR, Items.CRIMSON_TRAPDOOR, Items.WARPED_TRAPDOOR
	);

	/** 任務 5：被釣竿拉動後，追蹤羊的高度多久（tick）。 */
	private static final int SHEEP_TRACK_TICKS = 60;
	private static final double SHEEP_MIN_RISE = 5.0;

	/** 任務 12：60 秒內 320 次合成。 */
	private static final int TORCH_WINDOW_TICKS = 1200;
	private static final int TORCH_CRAFTS_REQUIRED = 320;

	/** 任務 7 */
	public static final double FREE_FALL_DISTANCE = 100.0;

	private record SheepTrack(Entity sheep, UUID player, double startY, int expireTick) {
	}

	/** 任務 9：正在用打火石／火焰彈點火的玩家，以及當下的 tick（防止例外中斷時沒清掉而誤判）。 */
	private static @Nullable ServerPlayer igniter;
	private static int igniteTick;

	private static final Map<UUID, SheepTrack> SHEEP_TRACKS = new HashMap<>();
	private static final Map<UUID, ArrayDeque<Integer>> TORCH_CRAFTS = new HashMap<>();

	private BingoTasks() {
	}

	// ---------------------------------------------------------------- 完成

	/**
	 * 任務偵測用：沒有 {@link BingoPermissions#USE} 權限的玩家不會完成任務。
	 *
	 * @return 這次新完成時回傳 true
	 */
	public static boolean complete(ServerPlayer player, int task) {
		if (BingoData.isCompleted(player, task) || !BingoPermissions.canUse(player)) {
			return false;
		}
		return markCompleted(player, task);
	}

	/** 不檢查權限直接打圈（/bingo debug mark 用）。 */
	public static boolean markCompleted(ServerPlayer player, int task) {
		if (!BingoData.setCompleted(player, task, true)) {
			return false;
		}
		int lines = BingoMapRenderer.countLines(BingoData.getMarks(player));
		player.sendSystemMessage(Component.literal("[賓果] ").withStyle(ChatFormatting.GOLD)
			.append(Component.literal("完成第 " + task + " 格！目前 " + lines + " 條連線").withStyle(ChatFormatting.GREEN)));
		player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.75F, 1.0F);
		return true;
	}

	/** 讓 pos 方圓 {@link #NEARBY_RADIUS} 格內（同維度、非旁觀者）的玩家完成任務。 */
	public static void completeNearby(ServerLevel level, Vec3 pos, int task) {
		double r2 = NEARBY_RADIUS * NEARBY_RADIUS;
		for (ServerPlayer player : level.players()) {
			if (!player.isSpectator() && player.distanceToSqr(pos) <= r2) {
				complete(player, task);
			}
		}
	}

	public static void completeNearby(ServerLevel level, BlockPos pos, int task) {
		completeNearby(level, Vec3.atCenterOf(pos), task);
	}

	// ---------------------------------------------------------------- 進度（1、8、15）

	public static void onAdvancementDone(ServerPlayer player, AdvancementHolder holder) {
		Integer task = ADVANCEMENT_TASKS.get(holder.id());
		if (task != null) {
			complete(player, task);
		}
	}

	/** 登入時補判：已經有的進度、已經合成過的門。 */
	public static void onJoin(ServerPlayer player) {
		BingoData.get(player); // 更新玩家名稱
		MinecraftServer server = player.level().getServer();
		for (Map.Entry<Identifier, Integer> entry : ADVANCEMENT_TASKS.entrySet()) {
			AdvancementHolder holder = server.getAdvancements().get(entry.getKey());
			if (holder != null && player.getAdvancements().getOrStartProgress(holder).isDone()) {
				complete(player, entry.getValue());
			}
		}
		checkWoodenDoors(player);
	}

	// ---------------------------------------------------------------- 3. 門

	/** 用 vanilla 的「已合成」統計判斷，所以登入前合成的也算。 */
	public static void checkWoodenDoors(ServerPlayer player) {
		if (BingoData.isCompleted(player, ALL_WOODEN_DOORS)) {
			return;
		}
		if (missingWoodenDoors(player).isEmpty()) {
			complete(player, ALL_WOODEN_DOORS);
		}
	}

	/** 還沒合成過的木門／木地板門，順序同 {@link #WOODEN_DOORS}。 */
	public static List<Item> missingWoodenDoors(ServerPlayer player) {
		return WOODEN_DOORS.stream()
			.filter(door -> player.getStats().getValue(Stats.ITEM_CRAFTED.get(door)) <= 0)
			.toList();
	}

	// ---------------------------------------------------------------- 5. 釣羊

	public static void onSheepPulled(ServerPlayer player, Entity sheep) {
		int now = player.level().getServer().getTickCount();
		SHEEP_TRACKS.put(sheep.getUUID(), new SheepTrack(sheep, player.getUUID(), sheep.getY(), now + SHEEP_TRACK_TICKS));
	}

	// ---------------------------------------------------------------- 9. 傳送門（只算用打火石／火焰彈點火的玩家）

	public static void beginIgnite(ServerPlayer player) {
		igniter = player;
		igniteTick = player.level().getServer().getTickCount();
	}

	public static void endIgnite() {
		igniter = null;
	}

	public static void onMaxPortalLit(ServerLevel level) {
		ServerPlayer player = igniter;
		if (player != null && player.level() == level && igniteTick == level.getServer().getTickCount()) {
			complete(player, MAX_NETHER_PORTAL);
		}
	}

	// ---------------------------------------------------------------- 12. 木炭火把

	public static void onCharcoalTorchCrafted(ServerPlayer player) {
		if (BingoData.isCompleted(player, CHARCOAL_TORCHES)) {
			return;
		}
		int now = player.level().getServer().getTickCount();
		ArrayDeque<Integer> crafts = TORCH_CRAFTS.computeIfAbsent(player.getUUID(), k -> new ArrayDeque<>());
		crafts.addLast(now);
		while (!crafts.isEmpty() && crafts.peekFirst() <= now - TORCH_WINDOW_TICKS) {
			crafts.removeFirst();
		}
		if (crafts.size() >= TORCH_CRAFTS_REQUIRED) {
			TORCH_CRAFTS.remove(player.getUUID());
			complete(player, CHARCOAL_TORCHES);
		}
	}

	// ---------------------------------------------------------------- 每 tick

	public static void tick(MinecraftServer server) {
		// 11. 等級恰好 29
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (player.experienceLevel == 29) {
				complete(player, LEVEL_29);
			}
		}

		// 5. 被拉動的羊上升 5 格以上
		int now = server.getTickCount();
		Iterator<SheepTrack> it = SHEEP_TRACKS.values().iterator();
		while (it.hasNext()) {
			SheepTrack track = it.next();
			if (track.sheep().isRemoved() || now > track.expireTick()) {
				it.remove();
			} else if (track.sheep().getY() - track.startY() >= SHEEP_MIN_RISE) {
				it.remove();
				ServerPlayer player = server.getPlayerList().getPlayer(track.player());
				if (player != null) {
					complete(player, FISH_SHEEP);
				}
			}
		}
	}

	public static void onPlayerLeave(ServerPlayer player) {
		TORCH_CRAFTS.remove(player.getUUID());
	}
}
