# NTUMC Bingo 2026

台大 Minecraft 社賓果活動用的**純伺服器端** Fabric 模組。玩家完成 16 個任務會在 4x4 賓果卡上打圈，之後依連線數決定抽獎資格。

- Minecraft 26.3、Fabric Loader 0.20.1、Fabric API 0.167.0+26.3、Java 25（版本見 `gradle.properties`）
- 26.x 沒有混淆，程式碼直接用 Mojang 官方名稱，mixin 不需要 refmap
- 只能用伺服器端的東西：client 是 vanilla，不能加新物品、方塊或封包

## Minecraft 原始碼

反編譯的 Minecraft 原始碼放在 `./minecraftSrc`（已 gitignore）。要查 vanilla 行為、找 mixin 注入點或確認方法簽章時，**grep 這個資料夾**，例如：

```
grep -rn "getUpdatePacket" minecraftSrc/net/minecraft --include=*.java
```

## 建置

- 編譯：`./gradlew compileJava`；打包 jar：`./gradlew build`
- **不要啟動 `runServer` 或 `minecraftServer` 這類 gradle task**，伺服器由使用者自己開來測
- 本機測試用的 config 放在 `run/config/ntumc-bingo-2026/`（已 gitignore）
- LuckPerms 以 `localRuntime` 載入（Modrinth maven，版本見 `gradle.properties` 的 `luckperms_version`），只在本機測試時存在，不是模組的依賴

## 權限（`BingoPermissions`）

- 使用 Fabric API 內建的 `fabric-permission-api-v1`（`PermissionContextOwner#checkPermission`），不直接依賴 LuckPerms。LuckPerms 會把 Identifier `ns:a/b` 轉成節點 `ns.a.b`
- `ntumc-bingo-2026.use`：任務偵測（`BingoTasks.complete`）、加入訊息／自動發卡、`/bingo` 底下所有指令
- `ntumc-bingo-2026.admin`：`/bingo reload`、`/bingo debug`
- 沒裝 LuckPerms（`FabricLoader.isModLoaded("luckperms")`）：行為同原本，所有人可用、管理指令需 OP 等級 2。有裝：沒被授予節點就不能用（OP 也一樣）。控制台等非玩家來源不看節點
- `/bingo debug mark` 走 `BingoTasks.markCompleted`，不檢查權限

## 架構

動態賓果地圖（`ntumc.bingo2026.map`）：

- Client 不會主動請求地圖資料。伺服器在玩家背包有地圖時（`ServerPlayer#synchronizeSpecialItemUpdates`，每 tick）和展示框裡有地圖時（`ServerEntity#sendChanges`，每 10 tick）主動推送 `ClientboundMapItemDataPacket`
- `ServerLevelMixin`：保留地圖 ID 區段 `[Integer.MAX_VALUE - 1023, Integer.MAX_VALUE]`，`getMapData` 回傳不存檔的虛擬 `MapItemSavedData`，`setMapData` 直接擋掉
- `MapItemSavedDataMixin`：虛擬地圖的 `getUpdatePacket` 改由 `BingoMaps` 依**觀看者**產生整張 128x128 色塊。同一個 ID（`BOARD_MAP_ID = Integer.MAX_VALUE`）每位玩家看到的都是自己的卡，掛在展示框上也一樣。另外停用 `tickCarriedBy` 和 `toggleBanner`
- `BingoMapRenderer`：純像素運算，不依賴 MC 類別。底圖加綠圈，再加黃色連線（10 條：4 橫、4 直、2 斜）。`countLines()` 可以拿來算抽獎資格
- `BackgroundLoader`：讀取 `map_#.dat` 格式（GZip NBT，`data.colors` 為 16384 bytes）當作底圖
- `BingoConfig`：`config/ntumc-bingo-2026/config.json`，顏色可以填 `"MapColor欄位名:亮度"`（例如 `"EMERALD:HIGH"`）或 packed id 數字。每次讀取後會寫回，讓新增的欄位自動出現在設定檔裡
- 加入伺服器（`BingoMaps.onJoin`，由 config 控制，預設都關閉）：`sendJoinMessage` 每次加入都發送可點擊的 `/bingo tasks`、`/bingo map` 提示；`giveMapOnFirstJoin` 在玩家還沒拿過賓果卡時（JSON 的 `mapGiven`，`/bingo map` 也會設定）自動發卡

資料儲存（`ntumc.bingo2026.data.BingoData`）：

- 伺服器根目錄的 `ntumc-bingo-2026-data.json`，每次有變動就整份重寫。玩家人數不會超過 50，刻意保持簡單，不要過度設計
- 活動結束後由人工讀這個檔整理資料，所以格式要好讀。內容包含玩家名稱、各任務完成時間、連線數、任務 13 的日記內容

任務偵測（`ntumc.bingo2026.task`）：所有判定最後都呼叫 `BingoTasks.complete(player, task)`。任務編號就是賓果卡上的格子編號（1~16，row-major）

| 任務 | 偵測方式 |
|---|---|
| 1、8、15 進度 | `PlayerAdvancementsMixin`，登入時也會補判（`adventure/bullseye`、`trade_at_world_height`、`play_jukebox_in_meadows`） |
| 2 苦力怕窒息 | Fabric `ServerLivingEntityEvents.AFTER_DEATH` + `DamageTypes.IN_WALL`，30 格內玩家 |
| 3 26 種木門 | `ItemStackMixin#onCraftedBy` 後檢查 vanilla 的 `Stats.ITEM_CRAFTED` |
| 4 紅石 NTU | `BlockItemMixin#place` → `NtuPattern`（4 個水平方向，直立） |
| 5 釣羊 | `FishingHookMixin#pullEntity` 登記，`BingoTasks.tick` 追蹤 3 秒內上升 5 格 |
| 6 金鋤頭 | `ItemStackMixin#applyDamage` |
| 7 自由落體 | `PlayerMixin#causeFallDamage`（≥100 格、有受傷、沒死） |
| 9 最大傳送門 | `PortalShapeMixin#createPortalBlocks`（內部 21x21），只算用打火石／火焰彈點火的玩家（`IgniterItemMixin` 在 `useOn` 期間記下玩家） |
| 10 鵝卵石 | `/bingo submit 10`，扣 27*64 個 |
| 11 等級 29 | `BingoTasks.tick` 每 tick 檢查 |
| 12 木炭火把 | `ResultSlotMixin#onTake`（合成格恰好木炭 + 木棒），60 秒滑動窗口 320 次 |
| 13 日記 | `/bingo submit 13`，主手書本，不含空白 ≥80 字，存進 JSON |
| 14 終界使者水鍋釜 | `LayeredCauldronBlockMixin#entityInside`（`WATER_CAULDRON`、`Enderman`），30 格內玩家 |
| 16 鐵砧摔壞 | `FallingBlockEntityMixin#callOnBrokenAfterFall` + `cancelDrop`，30 格內玩家 |

任務說明（`TaskInfo`）：每格的簡述與詳細說明。**改判定規則時要一起改這裡的文字**

指令（`BingoCommand`）：`/bingo map`、`/bingo tasks [1-16]`（`TasksCommand`，列表可點擊看詳細）、`/bingo submit <10|13>`、`/bingo reload`（OP）、`/bingo debug mark|unmark <1-16> [玩家]`、`/bingo debug clear [玩家]`（OP，要保留）

## 待辦

- 依連線數決定抽獎資格

## 慣例

- 程式註解、log 訊息、遊戲內文字一律用繁體中文
- Commit message 格式：英文 Conventional 前綴 + 繁體中文說明，例如 `feat: 新增任務偵測`
