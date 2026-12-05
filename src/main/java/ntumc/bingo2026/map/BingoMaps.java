package ntumc.bingo2026.map;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundMapItemDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import ntumc.bingo2026.BingoPermissions;
import ntumc.bingo2026.config.BingoConfig;
import ntumc.bingo2026.data.BingoData;
import org.jspecify.annotations.Nullable;

/**
 * 動態賓果地圖的核心。
 *
 * <p>運作原理：vanilla 的 client 不會「請求」地圖資料，而是伺服器在以下時機主動推送
 * {@link ClientboundMapItemDataPacket}：
 * <ul>
 *   <li>ServerPlayer#tick → synchronizeSpecialItemUpdates：玩家背包內每一張地圖，每 tick 一次</li>
 *   <li>ServerEntity#sendChanges：展示框內的地圖，每 10 tick 對該維度所有玩家一次</li>
 * </ul>
 * 兩者都是 {@code level.getMapData(id)} → {@code data.getUpdatePacket(id, player)}。
 * 所以我們 mixin {@code ServerLevel#getMapData}，讓保留區段的 ID 回傳一個不存檔的虛擬
 * {@link MapItemSavedData}；再 mixin 它的 {@code getUpdatePacket}，依「觀看者」即時產生色塊。
 *
 * <p>因為封包是依觀看者產生的，同一個地圖 ID 對每位玩家顯示的都是「自己的」賓果卡
 * （包含掛在展示框上的時候）。
 */
public final class BingoMaps {
	/** 保留給本模組的地圖 ID 區段：[RESERVED_MIN, Integer.MAX_VALUE]。vanilla 的 MapIndex 從 0 遞增，不可能用到這裡。 */
	public static final int RESERVED_MIN = Integer.MAX_VALUE - 1023;
	/** 「觀看者自己的賓果卡」使用的地圖 ID。 */
	public static final int BOARD_MAP_ID = Integer.MAX_VALUE;

	private static final MapItemSavedData BOARD_DATA = MapItemSavedData.createForClient((byte) 0, true, Level.OVERWORLD);

	private static BingoConfig config = new BingoConfig();
	private static byte[] background = new byte[BingoMapRenderer.SIZE * BingoMapRenderer.SIZE];
	/** 每次 reload 遞增，讓所有玩家重新收到整張圖。 */
	private static int generation = 0;

	/**
	 * 每位玩家「上次送出的畫面」的 key。以 ServerPlayer 物件為 key：
	 * 重新登入或重生會產生新的 ServerPlayer，自然會重送整張圖（client 端的地圖快取在重新登入時也會清掉）。
	 */
	private static final Map<ServerPlayer, Long> SENT = new WeakHashMap<>();

	private BingoMaps() {
	}

	public static void reload() {
		config = BingoConfig.load();
		background = BackgroundLoader.load(config);
		generation++;
		SENT.clear();
	}

	public static boolean isReserved(int id) {
		return id >= RESERVED_MIN;
	}

	/** 保留區段內的 ID：已知的回傳虛擬資料，其餘回傳 null（當作不存在的地圖）。 */
	public static @Nullable MapItemSavedData getVirtualData(int id) {
		return id == BOARD_MAP_ID ? BOARD_DATA : null;
	}

	public static boolean isVirtual(MapItemSavedData data) {
		return data == BOARD_DATA;
	}

	/** 取代 vanilla 的 HoldingPlayer 機制：只有畫面內容改變時才送封包。 */
	public static @Nullable Packet<?> createUpdatePacket(MapId id, Player player) {
		if (!(player instanceof ServerPlayer serverPlayer)) {
			return null;
		}

		int marks = BingoData.getMarks(serverPlayer);
		long key = ((long) generation << 32) | (marks & 0xFFFFL);
		Long previous = SENT.put(serverPlayer, key);
		if (previous != null && previous == key) {
			return null;
		}

		byte[] colors = BingoMapRenderer.render(background, marks, config);
		MapItemSavedData.MapPatch patch = new MapItemSavedData.MapPatch(0, 0, BingoMapRenderer.SIZE, BingoMapRenderer.SIZE, colors);
		// 第一次送的時候附上空的 decoration 清單，確保 client 上沒有殘留的圖示
		return new ClientboundMapItemDataPacket(id, (byte) 0, true, previous == null ? List.of() : null, patch);
	}

	public static BingoConfig config() {
		return config;
	}

	/** 給玩家一張賓果卡，物品欄滿了就丟在腳下。 */
	public static void giveBoard(ServerPlayer player) {
		ItemStack stack = createBoardItem();
		if (!player.getInventory().add(stack) || !stack.isEmpty()) {
			player.drop(stack, false, Prediction.SERVER_ONLY);
		}
		player.containerMenu.broadcastChanges();
		BingoData.markMapGiven(player);
	}

	/** 玩家加入伺服器：依 config 自動發卡、發送提示訊息（沒有 use 權限的玩家都不做）。 */
	public static void onJoin(ServerPlayer player) {
		if (!BingoPermissions.canUse(player)) {
			return;
		}
		if (config.giveMapOnFirstJoin && !BingoData.isMapGiven(player)) {
			giveBoard(player);
		}
		if (config.sendJoinMessage) {
			player.sendSystemMessage(Component.literal("[賓果] ").withStyle(ChatFormatting.GOLD)
				.append(Component.literal("輸入 ").withStyle(ChatFormatting.WHITE))
				.append(commandLink("/bingo tasks"))
				.append(Component.literal(" 查看任務說明；賓果卡弄丟了可以輸入 ").withStyle(ChatFormatting.WHITE))
				.append(commandLink("/bingo map"))
				.append(Component.literal(" 再拿一張").withStyle(ChatFormatting.WHITE)));
		}
	}

	/** 可點擊執行的指令文字。 */
	private static Component commandLink(String command) {
		return Component.literal(command).withStyle(ChatFormatting.AQUA, ChatFormatting.UNDERLINE)
			.withStyle(s -> s.withClickEvent(new ClickEvent.RunCommand(command.substring(1)))
				.withHoverEvent(new HoverEvent.ShowText(Component.literal("點擊執行 " + command))));
	}

	public static ItemStack createBoardItem() {
		ItemStack stack = new ItemStack(Items.FILLED_MAP);
		stack.set(DataComponents.MAP_ID, new MapId(BOARD_MAP_ID));
		stack.set(DataComponents.ITEM_NAME, Component.literal("NTUMC 賓果卡").withStyle(ChatFormatting.GOLD));
		stack.set(DataComponents.LORE, new ItemLore(List.of(
			Component.literal("完成任務即可在賓果卡上打圈").withStyle(ChatFormatting.GRAY),
			Component.literal("輸入 /bingo tasks 查看任務說明").withStyle(ChatFormatting.GRAY),
			Component.literal("賓果卡弄丟了可以輸入 /bingo map 再拿一張").withStyle(ChatFormatting.GRAY)
		)));
		// 隱藏 "Id #2147483647" 這行
		stack.set(DataComponents.TOOLTIP_DISPLAY, TooltipDisplay.DEFAULT.withHidden(DataComponents.MAP_ID, true));
		return stack;
	}
}
