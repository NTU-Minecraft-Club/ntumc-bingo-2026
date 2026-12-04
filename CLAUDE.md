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

## 架構

動態賓果地圖（`ntumc.bingo2026.map`）：

- Client 不會主動請求地圖資料。伺服器在玩家背包有地圖時（`ServerPlayer#synchronizeSpecialItemUpdates`，每 tick）和展示框裡有地圖時（`ServerEntity#sendChanges`，每 10 tick）主動推送 `ClientboundMapItemDataPacket`
- `ServerLevelMixin`：保留地圖 ID 區段 `[Integer.MAX_VALUE - 1023, Integer.MAX_VALUE]`，`getMapData` 回傳不存檔的虛擬 `MapItemSavedData`，`setMapData` 直接擋掉
- `MapItemSavedDataMixin`：虛擬地圖的 `getUpdatePacket` 改由 `BingoMaps` 依**觀看者**產生整張 128x128 色塊。同一個 ID（`BOARD_MAP_ID = Integer.MAX_VALUE`）每位玩家看到的都是自己的卡，掛在展示框上也一樣。另外停用 `tickCarriedBy` 和 `toggleBanner`
- `BingoMapRenderer`：純像素運算，不依賴 MC 類別。底圖加綠圈，再加黃色連線（10 條：4 橫、4 直、2 斜）。`countLines()` 可以拿來算抽獎資格
- `BackgroundLoader`：讀取 `map_#.dat` 格式（GZip NBT，`data.colors` 為 16384 bytes）當作底圖
- `BingoConfig`：`config/ntumc-bingo-2026/config.json`，顏色可以填 `"MapColor欄位名:亮度"`（例如 `"EMERALD:HIGH"`）或 packed id 數字
- `BingoBoards`：玩家進度，bit i 代表第 i 格（row-major）。**目前只存在記憶體裡**，供 `/bingo debug` 測試

指令（`BingoCommand`）：`/bingo map`、`/bingo reload`（OP）、`/bingo debug mark|unmark <1-16> [玩家]`、`/bingo debug clear [玩家]`（OP）

## 待辦

- 任務完成偵測（16 個任務）
- 玩家進度持久化儲存
- 依連線數決定抽獎資格

## 慣例

- 程式註解、log 訊息、遊戲內文字一律用繁體中文
- Commit message 格式：英文 Conventional 前綴 + 繁體中文說明，例如 `feat: 新增任務偵測`
