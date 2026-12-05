package ntumc.bingo2026;

import net.fabricmc.fabric.api.permission.v1.PermissionContextOwner;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

/**
 * 權限控制，透過 Fabric API 的 fabric-permission-api-v1。LuckPerms 會把 Identifier 轉成
 * 「namespace.path」格式的節點，所以實際節點名稱為：
 * <ul>
 *   <li>{@code ntumc-bingo-2026.use}：任務偵測，以及 /bingo 底下所有指令</li>
 *   <li>{@code ntumc-bingo-2026.admin}：/bingo reload、/bingo debug</li>
 * </ul>
 *
 * <p>沒裝 LuckPerms 時行為不變：所有玩家都能使用，管理指令需要 OP（等級 2）。
 * 有裝 LuckPerms 時：沒被授予節點的玩家一律不能使用（即使是 OP），方便只開放給內部人員測試。
 * 控制台、指令方塊等非玩家來源不受節點限制，照原本的權限等級判斷。
 */
public final class BingoPermissions {
	public static final Identifier USE = NTUMCBingo2026.id("use");
	public static final Identifier ADMIN = NTUMCBingo2026.id("admin");

	private static final boolean LUCKPERMS = FabricLoader.getInstance().isModLoaded("luckperms");

	private BingoPermissions() {
	}

	/** 玩家是否參加活動（任務偵測、加入訊息、自動發卡）。 */
	public static boolean canUse(ServerPlayer player) {
		return ((PermissionContextOwner) player).checkPermission(USE, !LUCKPERMS);
	}

	/** /bingo 底下所有指令。 */
	public static boolean canUseCommand(CommandSourceStack source) {
		if (source.getPlayer() == null) {
			return true;
		}
		return ((PermissionContextOwner) source).checkPermission(USE, !LUCKPERMS);
	}

	/** /bingo reload、/bingo debug。 */
	public static boolean isAdmin(CommandSourceStack source) {
		if (LUCKPERMS && source.getPlayer() != null) {
			return ((PermissionContextOwner) source).checkPermission(ADMIN, false);
		}
		return Commands.<CommandSourceStack>hasPermission(Commands.LEVEL_GAMEMASTERS).test(source);
	}
}
