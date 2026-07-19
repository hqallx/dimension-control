# Dimension Control 模组设计文档

- 日期：2026-07-17
- 目标 MC 版本：1.20.1
- Forge 版本：47.4.21
- 作者：Hqallx
- 包名：`com.hqallx.dimcontrol`
- ModID：`dimcontrol`
- 映射：parchment
- 编码：UTF-8

## 1. 目标与范围

### 1.1 功能目标

在游戏内运行时创建、加载、卸载、删除自定义维度，并指定：

- 地形类型：超平坦 / 单一生物群系 / 主世界型 / 下界型 / 末地型，行为与原版一致
- 维度种子
- 自定义 dimension_type（维度类型，包括是否有天光、顶棚、坐标缩放、高度等）

支持通过命令与传送门方块两种方式进出自定义维度。

### 1.2 非目标

- 不支持运行时修改已创建维度的 terrainType / seed / dimension_type（需删除重建）
- 不支持自定义生物群系生成（仅复用原版 biome 与 noise_settings 预设）
- 不支持自定义结构生成（仅复用原版结构配置）

### 1.3 运行环境定位

- 双端皆可运行：服务端装客户端不装时不显示红叉；单人游戏装载亦可运行
- 主要开发方向侧重服务端：核心功能（命令、维度生命周期）在物理服务端或集成服务器运行；传送门方块为增强体验的可选层
- 客户端缺失时传送退化为命令交互

## 2. 总体架构

### 2.1 实现方案

采用"运行时手动构造 ServerLevel + 临时数据包注册 dimension_type + 触发 reload"方案：

- 维度的 `ChunkGenerator` 与 `BiomeSource` 由本 mod 在运行时按 terrainType 直接构造
- `dimension_type` 通过写入临时数据包 JSON 并触发 `MinecraftServer.reloadResources` 注册到原版动态注册表
- `ServerLevel` 由本 mod 在 reload 完成回调中构造，注入 `MinecraftServer.levels`
- 区块数据与配置 JSON 由本 mod 在 `<world>/dimcontrol/` 下持久化

选择此方案的原因：

- 运行时任意切换四种地形类型
- 流畅增删（仅新建带新 dimension_type 的维度触发一次 reload）
- 干净持久化（JSON 可读，区块文件夹独立）

### 2.2 包结构

```
com.hqallx.dimcontrol
├── DimControlMod.java            @Mod 主类，事件订阅，双端入口
├── config/
│   └── DimControlConfig.java     Forge 配置（权限等级等可配置项）
├── dimension/
│   ├── DimDefinition.java        维度定义 POJO（对应 JSON）
│   ├── DimensionTypeConfig.java  自定义维度类型 POJO
│   ├── FlatLayer.java            超平坦层 POJO
│   ├── TerrainType.java          枚举：FLAT / SINGLE_BIOME / DEFAULT / NETHER / END
│   ├── DimLevelData.java         自定义 ServerLevelData 实现（隔离主世界存档）
│   ├── DimDefinitionStore.java   JSON 持久化 + dimension_type 数据包管理
│   ├── DimFactory.java           构造 ChunkGenerator + BiomeSource + ServerLevel
│   └── DimLifecycleService.java  创建/加载/卸载/删除 ServerLevel 状态机
├── command/
│   └── DimControlCommand.java    /dimcontrol 根命令与子命令树
├── portal/
│   ├── PortalBlock.java          传送门方块
│   ├── PortalBlockEntity.java    绑定维度名 + 目标坐标
│   ├── PortalTeleporter.java     跨维度传送逻辑
│   └── PortalRegistry.java       方块/方块实体/物品 DeferredRegister
├── network/
│   ├── PacketHandler.java        SimpleChannel
│   ├── PortalBindOpenPacket.java             C→S 请求打开绑定 GUI
│   ├── PortalBindOpenResponsePacket.java     S→C 响应（allowed + message + 维度列表）
│   ├── PortalBindPacket.java                 C→S 提交绑定
│   ├── PortalTeleportRequestPacket.java      C→S 请求传送
│   └── DimListSyncPacket.java                S→C 同步维度列表
├── client/
│   ├── ClientDimListCache.java   客户端维度列表缓存
│   ├── ClientEventSubscriber.java 客户端事件订阅（隔离）
│   └── PortalBindScreen.java     传送门绑定 GUI（仅客户端）
└── data/
    └── DimControlDataGen.java    GatherDataEvent 入口
```

### 2.3 元信息改动

- `gradle.properties`：`mod_id=dimcontrol`、`mod_name=Dimension Control`、`mod_authors=Hqallx`、`mod_group_id=com.hqallx.dimcontrol`
- `build.gradle`：启用 parchment 仓库与 mappings channel（参考 https://parchmentmc.org/docs/getting-started）
- 删除 `com.example.examplemod` 包，迁移到新包
- `mods.toml`：设置 `displayTest="IGNORE_SERVER_VERSION"`，使服务端装客户端不装时不显示红叉
- 启用 Access Transformer：`accessTransformer = file('src/main/resources/META-INF/accesstransformer.cfg')`

### 2.4 双端策略

- 主类注册命令、维度生命周期、配置：全部在物理服务端逻辑（`Dist.DEDICATED_SERVER` 或集成服务器）执行
- 传送门方块的 GUI 与网络包仅客户端，通过 `@Mod.EventBusSubscriber(value = Dist.CLIENT)` 与 `DistExecutor` 隔离
- 客户端缺失时：传送门方块对客户端不可见（不在客户端注册表），传送退化为命令；服务端独立运行核心功能

## 3. 维度数据模型

### 3.1 DimDefinition

```java
public class DimDefinition {
    private String name;                  // 唯一标识，ResourceLocation 路径
    private TerrainType terrainType;      // FLAT / SINGLE_BIOME / DEFAULT / NETHER / END
    private long seed;                    // 维度种子
    private String biomeId;               // SINGLE_BIOME 必填，FLAT 可选（默认 plains）
    private List<FlatLayer> flatLayers;   // FLAT 必填
    private boolean generateStructures;   // FLAT/DEFAULT 是否生成结构，默认 true
    private DimensionTypeConfig dimensionType; // 自定义维度类型，必填
    private String spawnPoint;            // "x,y,z" 可选，缺省 (0,64,0)
    private String displayName;           // 显示名，可选
    private String gameRuleSnapshot;      // "rule1=val1;rule2=val2" 落盘快照
    private String difficulty;            // peaceful|easy|normal|hard
}
```

### 3.2 TerrainType

```java
public enum TerrainType { FLAT, SINGLE_BIOME, DEFAULT, NETHER, END }
```

### 3.3 FlatLayer

```java
public class FlatLayer {
    private String blockState;  // 完整属性语法，如 "minecraft:grass_block[snowy=true]"
    private int height;         // 层数
}
```

### 3.4 DimensionTypeConfig

```java
public class DimensionTypeConfig {
    private boolean hasSkyLight;           // 是否有天光，默认 true
    private boolean hasCeiling;            // 是否有顶棚，默认 false
    private boolean ultrawarm;             // 超暖（下界=true），默认 false
    private boolean natural;               // 是否自然，默认 true
    private double coordinateScale;        // 坐标缩放，默认 1.0
    private boolean bedWorks;              // 床是否可用，默认 true
    private boolean respawnAnchorWorks;    // 重生锚是否可用，默认 false
    private int minY;                      // 最低 Y，默认 -64
    private int height;                    // 高度，默认 384
    private int logicalHeight;             // 逻辑高度，默认 384
    private String infiniburnTag;          // 无尽燃烧标签，如 "minecraft:infiniburn_overworld"
    private String effectsLocation;        // 维度效果资源路径，如 "minecraft:overworld"
    private boolean piglinSafe;            // 猪灵安全，默认 false
    private boolean raiderCeaseSpawning;   // 袭击者停止，默认 false
    private Long fixedTime;                // 固定时间，null=不固定（原版为 OptionalLong）
    private boolean createDragonFight;     // 仅 END 用，默认 false
    private boolean createMonsterSpawning; // 怪物生成，默认 true
}
```

### 3.5 JSON 示例

`<world>/dimcontrol/configs/my_flat.json`：

```json
{
  "name": "my_flat",
  "terrainType": "FLAT",
  "seed": 123456789,
  "biomeId": "minecraft:plains",
  "flatLayers": [
    {"blockState": "minecraft:bedrock", "height": 1},
    {"blockState": "minecraft:dirt", "height": 2},
    {"blockState": "minecraft:grass_block", "height": 1}
  ],
  "generateStructures": false,
  "dimensionType": {
    "hasSkyLight": true,
    "hasCeiling": false,
    "ultrawarm": false,
    "natural": true,
    "coordinateScale": 1.0,
    "bedWorks": true,
    "respawnAnchorWorks": false,
    "minY": -64,
    "height": 384,
    "logicalHeight": 384,
    "infiniburnTag": "minecraft:infiniburn_overworld",
    "effectsLocation": "minecraft:overworld",
    "piglinSafe": false,
    "raiderCeaseSpawning": false,
    "fixedTime": null,
    "createDragonFight": false,
    "createMonsterSpawning": true
  },
  "spawnPoint": "0,64,0",
  "displayName": "我的超平坦",
  "difficulty": "normal"
}
```

### 3.6 地形生成器映射

| TerrainType | ChunkGenerator | BiomeSource | dimension_type |
|---|---|---|---|
| FLAT | `FlatLevelSource` + `FlatLevelGeneratorSettings`（按 flatLayers 构造） | 固定单一 biome | 自定义 |
| SINGLE_BIOME | `NoiseBasedChunkGenerator` + overworld noise settings | `FixedBiomeSource(biome)` | 自定义 |
| DEFAULT | `NoiseBasedChunkGenerator` + overworld noise settings | `MultiNoiseBiomeSource`（overworld 预设） | 自定义 |
| NETHER | `NoiseBasedChunkGenerator` + nether noise settings | `MultiNoiseBiomeSource`（nether 预设） | 自定义 |
| END | `NoiseBasedChunkGenerator` + end noise settings | `TheEndBiomeSource` | 自定义 |

### 3.7 默认预设

为四种地形类型提供默认 `DimensionTypeConfig` 预设：

- overworld-like：用于 FLAT / SINGLE_BIOME / DEFAULT
- nether-like：用于 NETHER（`ultrawarm=true`、`hasCeiling=true`、`bedWorks=false`、`respawnAnchorWorks=true`、`infiniburnTag=minecraft:infiniburn_nether`、`effectsLocation=minecraft:nether`）
- end-like：用于 END（`fixedTime=6000`、`hasSkyLight=false`、`createDragonFight=false`、`infiniburnTag=minecraft:infiniburn_end`、`effectsLocation=minecraft:the_end`）

用户不显式配置 dimensionType 时按 terrainType 选用预设。

### 3.8 ResourceKey 与命名空间

- 维度 ResourceKey：`ResourceKey.create(Registries.DIMENSION, new ResourceLocation("dimcontrol", name))`
- 避开原版 `minecraft:overworld/nether/the_end`
- dimension_type ResourceKey：`ResourceKey.create(Registries.DIMENSION_TYPE, new ResourceLocation("dimcontrol", name + "_type"))`

## 4. 维度生命周期与持久化

### 4.1 持久化结构

```
<world>/dimcontrol/
├── configs/
│   ├── my_flat.json                  DimDefinition
│   └── test_nether.json
├── datapack/                          dimension_type 数据包
│   ├── pack.mcmeta
│   └── data/
│       └── dimcontrol/
│           └── dimension_type/
│               ├── my_flat_type.json
│               └── test_nether_type.json
├── my_flat/                           维度区块数据（LevelStorageAccess）
│   └── region/...
└── test_nether/
    └── region/...
```

`DimDefinitionStore` 同时管理 configs 与 datapack 两部分，GSON + UTF-8。

### 4.2 状态机

每个自定义维度有四个状态：

```
REGISTERED   配置 + dimension_type JSON 已存在，ServerLevel 未实例化
LOADED       ServerLevel 已构造并注入 levels map
UNLOADING    卸载流程进行中（分帧自然 unload，期间拒绝 tp/load/delete 等操作）
FAILED       加载失败（dimension_type 缺失 / biome 不存在等），配置保留
```

状态转换：

- 启动期：原版自动加载数据包 → dimension_type 全部就绪 → `ServerStartingEvent` 为每个 def 构造 ServerLevel → `LOADED`（失败则 `FAILED`）
- 运行时新建：写 JSON + datapack → reload → reload 完成回调中构造 ServerLevel → `LOADED`
- `unload` 命令：`LOADED` → `UNLOADING`（分帧卸载）→ `REGISTERED`
- `load` 命令：`REGISTERED` → `LOADED`
- `delete` 命令：`LOADED` 先经 `UNLOADING` → `REGISTERED` → 清理文件；`REGISTERED` / `FAILED` 直接清理
- `UNLOADING` 期间拒绝 `load` / `delete` / `edit` 操作，提示"维度正在卸载，请稍候"
- `UNLOADING` 期间 `tp` 的**撤离例外**：
  - 玩家**位于**正在卸载的维度内，且 `tp` 目标为**其他维度** → **允许执行**（用于撤离玩家）
  - 玩家**位于其他维度**，且 `tp` 目标为正在卸载的维度 → **拒绝执行**，提示"目标维度正在卸载，请稍候"
  - 实现：`tp` 命令 handler 检查目标维度是否在 `unloadingDims` 中，若在则进一步检查 `source instanceof Player player && player.level().dimension() == targetKey`，满足撤离条件放行

### 4.3 启动期重建流程

`ServerAboutToStartEvent` → `ServerStartingEvent`：

1. 扫描 `configs/*.json` 加载所有 `DimDefinition`
2. 原版已在数据包加载阶段注册所有 dimension_type（无需本 mod 介入）
3. `ServerStartingEvent` 阶段为每个 def 构造 `ServerLevel`，注入 `MinecraftServer.levels`
4. 构造失败则标记 `FAILED`，写入 `configs/<name>.json.error`，不阻塞其他维度

### 4.4 运行时新建流程

1. 写 `configs/<name>.json` + `datapack/data/dimcontrol/dimension_type/<name>_type.json`
2. **并发 reload 防护**（防止静默重入）：
   - `DimLifecycleService` 维护 `AtomicBoolean reloadInProgress`
   - 检查点覆盖所有可能触发 reload 的入口：`create` 命令、`refresh` 命令、外部 `/reload` 命令拦截
   - 若 `reloadInProgress == true` → 拒绝并提示"正在处理上一个重载请求，请稍候"
   - **外部 `/reload` 拦截**：在 `CommandEvent` 中监听原版 `reload` 命令，若 `reloadInProgress == true` 则取消执行并提示
   - **兜底机制**：`reloadInProgress` 设置时同时记录时间戳，超过 30 秒未清除则强制清除（防止异常导致死锁）
3. 向所有在线玩家发送 actionbar 消息"正在加载新维度，服务器暂停响应..."
4. 调用 `server.reloadResources(List.of())`（返回 `CompletableFuture`）
5. `CompletableFuture.thenRun(() -> 构造 ServerLevel 并注入，清除 reloadInProgress)`；`CompletableFuture.exceptionally(ex -> 记录日志，回滚 JSON 与数据包文件，清除 reloadInProgress，向发送者反馈失败)`
6. reload 成功完成后发送 actionbar 消息"加载完成"；失败则发送"加载失败，已回滚"
7. 向所有在线玩家广播 `DimListSyncPacket`

### 4.5 卸载流程（unload 命令）

**关键原则**：不直接操作 `ChunkMap` 内部集合（`visibleChunks`、`entityTickingChunks`），否则会破坏 `ChunkHolder` 状态机，在后续 `ChunkMap.tick()` 中触发 `ConcurrentModificationException` 或 `NullPointerException`。必须走原版 ticket 驱动的自然卸载路径。

**卸载顺序**：

1. **强制迁出所有玩家**：遍历 `server.getPlayerList().getPlayers()`，在该维度的玩家传送到主世界 spawn；通过 `server.tell(new TickTask(...))` 延后到下一 tick 继续，确保玩家跨维度完成
2. **移除所有非持久化 ChunkTicket**：
   - 通过 `chunkSource.getChunkProvider().chunkMap` 的 `DistanceManager`，调用公开的 `removeTicketsOnChunk(ChunkPos)` 逐区块清理（若 AT 后可见）
   - 或遍历 `chunkMap.getChunks()`，对每个 `ChunkHolder` 通过 `chunkHolder.removeTicket(...)` 移除其持有的所有 ticket（Player、Portal、Forced、Start、Unknown 等）
   - **保留** `ChunkTicketType.UNKNOWN` 的持久化 ticket（原版用于强制加载），否则区块无法被 unload
   - 实际上更简单的方式：直接调用 `chunkSource.getChunkProvider().chunkMap` 释放该维度的所有 forced chunks（`serverLevel.resetEmptyTime()`、`serverLevel.getForcedBlocks().stream()...`）
3. **触发自然 unload**（分帧进行，不阻塞主线程）：
   - **不可**用 `while` 循环连续调用 `chunkSource.tick(...)`：会卡死主线程或导致死锁（`DistanceManager` 内部 `CompletableFuture` 链式依赖主线程 tick 推进）
   - **正确做法**：将该维度的 `ServerLevel` 标记为 `UNLOADING` 状态，在 `DimLifecycleService` 中维护一个 `Set<ResourceKey<Level>> unloadingDims`，并注册一个全局 `TickEvent.ServerTickEvent` 监听器（`EventPriority.NORMAL`，`Phase.END`）
   - **维度判定**：`ServerTickEvent` 是全局事件，**无法"仅对该维度生效"**。监听器回调中必须主动判断：
     ```java
     @SubscribeEvent
     public void onServerTick(TickEvent.ServerTickEvent e) {
         if (e.phase != TickEvent.Phase.END) return;
         for (ResourceKey<Level> key : unloadingDims) {
             ServerLevel level = server.getLevel(key);
             if (level == null) continue; // 已被移除
             // 检查 chunkMap 是否已空或所有 ChunkHolder ticketLevel 达到 MAX_LEVEL
             if (isUnloadComplete(level)) {
                 finalizeUnload(key, level);
             } else {
                 tickCounter.merge(key, 1, Integer::sum);
                 if (tickCounter.get(key) > 200) {
                     forceFinalizeUnload(key, level);
                 }
             }
         }
     }
     ```
   - 每个 tick 由原版 `MinecraftServer.tickServer` → `tickChildren` → `serverLevel.tick` → `chunkSource.tick(...)` 自然推进 `ChunkHolder` 的 ticket level 降低与 unload 流程（save、释放实体、清除引用）
   - 监听器在 `Phase.END` 检查 `chunkMap.getChunks()` 是否为空或所有 `ChunkHolder` 的 `ticketLevel` 达到 `MAX_LEVEL`
   - 完成则调用 `finalizeUnload(key, level)`：save 残留数据 → 下一 tick 从 levels 移除 → close → 关闭 LevelStorageAccess → 从 `unloadingDims` 移除 → 状态转 `REGISTERED`
   - **超时保护**：每个维度维护 `tickCounter`，超过 200 tick（10 秒）调用 `forceFinalizeUnload`，记录警告"维度 <name> 卸载超时，可能存在引用泄漏"
4. **finalizeUnload 顺序**（正常与强制均适用）：
   - **不可**在 `levels.remove` 之前调用 `serverLevel.close()`：`close()` 内部回调可能尝试从 `levels` 查找自身，造成死循环或 NPE
   - 正确顺序：`serverLevel.save(null, true, true)` → `MinecraftServer.levels.remove(key)`（通过 AT，下一 tick 调度避免并发修改）→ `serverLevel.close()` → `levelStorageAccess.close()` → 从 `unloadingDims` 移除 → 状态转 `REGISTERED`
   - **强制清理（forceFinalizeUnload）** 同样遵循此顺序，仅跳过"等待自然 unload 完成"的检查，直接 save + remove + close
5. **保留所有文件**（unload 不删除数据）

**为什么不能直接清空集合**：

- `ChunkHolder` 内部持有 `CompletableFuture<ChunkResult<LevelChunk>>`、`ChunkSerializer` 等引用，清空集合后这些引用悬空，`tick()` 中的 `updateChunkScheduling` / `processUnloads` 逻辑会 NPE
- `entityTickingChunks` 与 `visibleChunks` 的写入由 `ChunkHolder` 状态变更驱动（`updateRanges`），强行清空后 `ChunkHolder` 仍在 `changedBlocks`、`chunkToSave` 队列中
- 原版 `MinecraftServer` 关闭时走的是 `level.save(...)` + `level.close()` + 自然 unload，本 mod 必须复用这条路径

**备选简化方案**（若自然 unload 循环复杂度过高）：

- 不主动卸载区块，仅移除玩家与 ticket，调用 `serverLevel.save(null, true, true)` 落盘，然后 `serverLevel.close()`
- 从 `levels` 移除后，原版 GC 会回收 `ServerLevel` 对象，残留的 `ChunkHolder` 在 `MinecraftServer` 关闭时统一处理
- **风险**：若本 mod 之外的其他 mod 持有该 `ServerLevel` 引用，可能导致泄漏；需要在文档中声明"卸载后其他 mod 不应再持有引用"

### 4.6 删除流程（delete 命令）

1. 执行卸载流程 4.5 的全部步骤
2. 删除 `<world>/dimcontrol/<name>/` 区块文件夹
3. 删除 `configs/<name>.json` + `configs/<name>.json.error`（若存在）
4. 删除 `datapack/data/dimcontrol/dimension_type/<name>_type.json`
5. 运行时不 reload（dimension_type 注册项下次启动自动消失）
6. 若用户希望立即清理注册表项，可手动执行 `/dimcontrol refresh`

### 4.7 编辑流程（仅元数据 + gameRule/difficulty）

修改 `DimDefinition` 的 `spawnPoint` / `displayName` / `gameRuleSnapshot` / `difficulty`：

- 落盘 JSON
- 即时更新运行中 ServerLevel 对应属性：spawnPoint 调用 `serverLevel.setDefaultSpawnPos(BlockPos, float)`；gameRule 通过 `serverLevel.getGameRules().getRule(GameRules.Key).set(value, server)`；difficulty 调用 `serverLevel.setDifficulty(Difficulty)`
- 不涉及 dimension_type / chunkGenerator 变更 → 无需 reload

### 4.8 refresh 命令安全策略

**原方案缺陷**：`refresh` 触发 `reloadResources` 会让原版重新解析 dimension_type 数据包，重建 `Registry<DimensionType>`。但内存中已 `LOADED` 的 `ServerLevel` 仍持有旧 `Holder<DimensionType>` 引用，下一次玩家进入时原版用新 Registry 查找维度，可能发生 Holder 不匹配或 `ClassCastException`。

**修订后的 refresh 语义**：

- **不触发 reload**：`refresh` 命令不再调用 `reloadResources`
- **仅修复 FAILED 状态**：遍历所有 `FAILED` 维度，尝试重新构造 `ServerLevel` 并注入 `levels`，转 `LOADED`
- **不清理残留 dimension_type 注册项**：残留项不会影响功能（仅占用少量内存），下次服务器重启时由原版自然清理（已删除的 JSON 文件不再加载）
- **若用户坚持要清理注册表项**：提示"请重启服务器以清理残留 dimension_type 注册项"，不在运行时冒险

### 4.9 ServerLevel 构造细节

- `LevelStorageSource.LevelStorageAccess` 指向 `<world>/dimcontrol/<name>/`
- **WorldData / LevelData 隔离**（关键，防止数据污染）：
  - **不可**用 `DerivedLevelData` 包装主世界的 `ServerLevelData`：`DerivedLevelData` 会委托给底层 `WorldData`，若该 `WorldData` 指向原版 `level.dat`，则自定义维度的 `setDayTime()` / `setDifficulty()` / `setSpawnPos()` 等调用会回写主世界存档，造成数据污染
  - **正确做法**：**不直接 `new PrimaryLevelData(...)`**——其构造器在 1.20.1 中非公开 API，AT 暴露不可靠。改为**自定义 `ServerLevelData` 实现类**（`DimLevelData implements ServerLevelData`），从 `DimDefinition` 初始化字段（seed、spawnPoint、gameRules、difficulty），不引用主世界 `WorldData`
  - `DimLevelData` 实现 `ServerLevelData` 接口的所有方法，setDayTime / setDifficulty / setSpawn 等仅写入自身字段，不委托任何外部 `WorldData`
  - **gameRules 默认值深拷贝**：`DimDefinition.gameRuleSnapshot` 为空时，从主世界 `server.overworld().getGameRules()` 深拷贝一份 `GameRules` 实例作为该维度默认值（而非留空，避免 `PrimaryLevelData` 使用硬编码默认值导致意外行为，如 `doDaylightCycle=false` 等）
  - **difficulty 默认值**：`DimDefinition.difficulty` 为空时，从主世界 `server.overworld().getDifficulty()` 拷贝
  - 维度的 `WorldGenSettings` 用独立的 `levelDimensionsAccess`，不与主世界共享
  - `level.dat` 不写入自定义维度目录（避免下次启动被原版 `MinecraftServer` 误加载为主世界）
- `ChunkGenerator` 由 `DimFactory` 按 terrainType 构造
- `dimension_type` Holder 从注册表查询
- 构造后 `MinecraftServer.levels.put(resourceKey, serverLevel)`（通过 AT 暴露 `levels` 字段）

**gameRule / difficulty 持久化策略**：

- `edit` 命令修改 gameRule / difficulty 后，落盘到 `DimDefinition` 的 `gameRuleSnapshot` / `difficulty` 字段
- 重启时从 `DimDefinition` 重新构造 `PrimaryLevelData`，恢复 gameRule / difficulty
- 不依赖原版 `level.dat` 序列化，彻底隔离

### 4.10 Access Transformer 项

`src/main/resources/META-INF/accesstransformer.cfg`：

- `net.minecraft.server.MinecraftServer f levels`（注入/移除 ServerLevel）
- `net.minecraft.server.MinecraftServer m markWorldsDirty`
- `net.minecraft.server.level.DistanceManager m removeTicketsOnChunk`（逐区块清理 ticket，若非公开）
- `net.minecraft.server.level.ChunkMap m getChunks`（遍历 ChunkHolder，若非公开）
- `net.minecraft.world.level.storage.LevelStorageSource m createAccess`（若需自定义路径）
- `net.minecraft.world.level.storage.DerivedLevelData` 构造器（若非公开）

**不暴露** `ChunkMap.visibleChunks` / `entityTickingChunks`：这两个集合由原版 `ChunkHolder` 状态机维护，外部清空会导致 tick 崩溃（见 4.5 节"为什么不能直接清空集合"）。

实际实现阶段根据编译结果按需追加。

## 5. 命令树与权限

### 5.1 命令树

```
/dimcontrol (别名 /dimc)
├── create <name> <terrainType> [seed] [--biome <id>] [--layers <list>]
│     ├─ name：正则 ^[a-z0-9_]{3,32}$，不可与原版与已存在维度重名
│     ├─ terrainType：flat|single_biome|default|nether|end
│     ├─ seed：long，缺省 new Random().nextLong()
│     ├─ --biome：<resourceLocation>，single_biome 必填，flat 可选（默认 plains）
│     └─ --layers：<blockState:height,blockState:height,...>
│           flat 必填，blockState 支持完整属性语法，用 BlockStateParser 解析
├── delete <name> [--confirm]
│     未加 --confirm 时给出明确警告并拒绝删除：
│     "[警告] 删除维度将永久清除其所有区块数据，不可恢复！
│      请重新执行：/dimcontrol delete <name> --confirm"
├── unload <name>                        LOADED → REGISTERED
├── load <name>                          REGISTERED → LOADED
├── edit <name> <property> <value>
│     ├─ spawnPoint    "x,y,z"
│     ├─ displayName   字符串
│     ├─ gameRule      "<rule>=<value>"
│     └─ difficulty    peaceful|easy|normal|hard
├── list                                 列出所有维度及状态
├── info <name>                          显示完整 DimDefinition
├── tp <name> [player]                   传送，默认执行者，指定 player 则传送该玩家
├── refresh                              仅修复 FAILED 状态维度（重新构造 ServerLevel），不触发 reload
└── portal
    ├── bind <x> <y> <z> <dimensionName> [targetX] [targetY] [targetZ] [--access public|owner|op]
    ├── unbind <x> <y> <z>
    └── info <x> <y> <z>
```

### 5.2 list 输出示例

```
my_flat       FLAT          LOADED
test_nether   NETHER        REGISTERED
broken_dim    SINGLE_BIOME  FAILED (biomeId 未找到)
```

### 5.3 权限配置

`DimControlConfig`（Forge Config，`config/dimcontrol-common.toml`，运行时可改无需重启）：

```java
@Mod("dimcontrol")
public class DimControlMod {
    public static final ForgeConfigSpec.IntValue CREATE_PERMISSION_LEVEL;
    public static final ForgeConfigSpec.IntValue DELETE_PERMISSION_LEVEL;
    public static final ForgeConfigSpec.IntValue UNLOAD_PERMISSION_LEVEL;
    public static final ForgeConfigSpec.IntValue LOAD_PERMISSION_LEVEL;
    public static final ForgeConfigSpec.IntValue EDIT_PERMISSION_LEVEL;
    public static final ForgeConfigSpec.IntValue TELEPORT_PERMISSION_LEVEL;
    public static final ForgeConfigSpec.IntValue REFRESH_PERMISSION_LEVEL;
    // list / info / portal info 默认 0 级（所有玩家可查询）

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("permissions");
        CREATE_PERMISSION_LEVEL    = b.defineInRange("create",   2, 0, 4);
        DELETE_PERMISSION_LEVEL    = b.defineInRange("delete",   2, 0, 4);
        UNLOAD_PERMISSION_LEVEL    = b.defineInRange("unload",   2, 0, 4);
        LOAD_PERMISSION_LEVEL      = b.defineInRange("load",     2, 0, 4);
        EDIT_PERMISSION_LEVEL      = b.defineInRange("edit",     2, 0, 4);
        TELEPORT_PERMISSION_LEVEL  = b.defineInRange("teleport", 2, 0, 4);
        REFRESH_PERMISSION_LEVEL   = b.defineInRange("refresh",  2, 0, 4);
        b.pop();
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, spec);
    }
}
```

权限应用：每个子命令注册时使用 `.requires(src -> src.hasPermission(CONFIG_VALUE.get()))`。

### 5.4 参数校验规则

- `name`：正则 `^[a-z0-9_]{3,32}$`，不可与原版 `overworld/nether/the_end` 冲突，不可与已存在维度重名
- `terrainType`：枚举，由 Brigadier `ArgumentType` 约束
- `seed`：`long` 范围，缺省 `new Random().nextLong()`
- `spawnPoint`：格式 `x,y,z`，整数
- `--biome`：`ResourceLocation`，创建时校验 biome 是否存在于注册表
- `--layers`：`blockState:height,blockState:height,...`，用 `BlockStateParser` 解析 blockState

### 5.5 命令参数 SuggestionProvider

为所有 `<name>` 参数实现 `SuggestionProvider`，从 `DimDefinitionStore` 实时提供已存在维度名列表，避免玩家盲打：

- `delete` / `unload` / `load` / `edit` / `info` / `tp` 的 `<name>`：建议所有已存在维度（任意状态）
- `portal bind` 的 `<dimensionName>`：建议所有 `LOADED` 状态维度（仅 LOADED 可绑定）
- `terrainType`：建议 `flat|single_biome|default|nether|end`
- `--biome`：建议原版 biome 注册表所有条目（通过 `RegistryAccess` 查询）
- `--access`：建议 `public|owner|op`

实现方式：Brigadier 的 `.suggests((ctx, builder) -> ...)`，从 `DimDefinitionStore.getAllNames()` 流式填充 `builder`。

### 5.6 反馈机制

- 所有命令操作通过 `CommandSourceStack.sendSuccess` / `sendFailure` 反馈
- 支持中文与英文本地化（`lang/zh_cn.json` + `lang/en_us.json`）
- reload 期间提示"正在重载，请稍候..."，完成后提示结果

## 6. 传送门方块与网络同步

### 6.1 方块与方块实体

**`PortalBlock extends Block`**：

- 材质：玻璃/石头类，高爆炸抗性（`Blocks.BEDROCK` 级别），防止苦力怕/TNT 炸毁
- 关联 `BlockEntity`
- 右键交互逻辑：服务端处理绑定/传送，客户端发送绑定数据包
- 外观统一，不通过 BlockState 属性区分绑定状态
- `BlockEvent.BreakEvent` 监听：仅 creative 模式 + OP 2 级可破坏，生存模式破坏事件被取消
- `getCloneItemStack` 覆写：创造模式中键选取方块时返回**带有完整 NBT（boundDimension / boundPos / owner / accessMode）的物品堆叠**，便于复制粘贴
- `playerWillDestroy` 覆写：被创造模式破坏时，掉落一个**保留 NBT 的物品堆叠**（作为可放置物品），管理员可回收迁移；生存模式因 `BreakEvent` 已取消，不会触发掉落
- 战利品表为空（默认不掉落），NBT 保留通过 `playerWillDestroy` 手动处理

**`PortalBlockEntity extends BlockEntity`**：

- NBT 字段：`boundDimension`（String，绑定的维度名）、`boundPos`（BlockPos，目标坐标）、`owner`（UUID，绑定者）、`accessMode`（枚举：`PUBLIC` / `OWNER_ONLY` / `OP_ONLY`，默认 `PUBLIC`）
- `owner` 用途：记录绑定者，配合 `accessMode` 做访问控制
- 同步：`getUpdateTag` / `getUpdatePacket` 确保 `ClientboundBlockEntityDataPacket` 同步绑定信息到客户端

**访问控制逻辑**（右键已绑定方块时，服务端在 `PortalTeleportRequestPacket` 处理中校验）：

| accessMode | 谁能传送 |
|---|---|
| `PUBLIC` | 任何玩家 |
| `OWNER_ONLY` | 仅 `owner` 字段匹配的玩家 |
| `OP_ONLY` | 仅 OP 2 级以上玩家 |

`accessMode` 通过 `/dimcontrol portal bind` 命令的 `--access` 参数指定，或绑定 GUI 中的下拉选项设置。默认 `PUBLIC`，保留向后兼容。

绑定 GUI（`PortalBindScreen`）提交时同时发送 `accessMode`；`PortalBindPacket` 字段同步增加 `accessMode`。

### 6.2 注册

通过 `DeferredRegister` 注册方块、方块实体、物品：

```java
public static final DeferredRegister<Block> BLOCKS =
    DeferredRegister.create(ForgeRegistries.BLOCKS, MODID);
public static final RegistryObject<PortalBlock> PORTAL_BLOCK =
    BLOCKS.register("portal_block", () -> new PortalBlock(...));

public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
    DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, MODID);
public static final RegistryObject<BlockEntityType<PortalBlockEntity>> PORTAL_BE =
    BLOCK_ENTITIES.register("portal_block", () -> BlockEntityType.Builder
        .of(PortalBlockEntity::new, PORTAL_BLOCK.get()).build(null));

public static final DeferredRegister<Item> ITEMS =
    DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
public static final RegistryObject<Item> PORTAL_ITEM =
    ITEMS.register("portal_block", () -> new BlockItem(PORTAL_BLOCK.get(), new Item.Properties()));
```

### 6.3 交互流程

**玩家右键传送门方块**：

```
[客户端] PortalBlock.use()
  ↓
  若方块未绑定维度
    → 发送 PortalBindOpenPacket（请求打开绑定 GUI）
    → 客户端不立即打开 GUI，显示"等待服务端响应..."提示
[服务端] 接收 → 校验权限（edit 级别）
  ↓
  权限不足 → 回传 PortalBindOpenResponsePacket(allowed=false, message=拒绝原因)
  权限通过 → 回传 PortalBindOpenResponsePacket(allowed=true, message=null)
  ↓
[客户端] 收到响应
  ↓
  allowed=true → 打开 PortalBindScreen（从 ClientDimListCache 读取维度列表填充）
  allowed=false → 关闭提示，显示拒绝原因

  若方块已绑定维度
    → 发送 PortalTeleportRequestPacket（携带方块坐标）
    → 服务端校验 tp 权限
    → 服务端执行跨维度传送
```

`PortalBindPacket`（提交绑定）和 `PortalTeleportRequestPacket`（请求传送）不需要响应包：

- 绑定结果通过 `BlockEntity` 的 `getUpdatePacket` 自动同步 NBT 给所有客户端
- 传送由原版 `ServerPlayer.teleportTo` 自动处理维度切换
- 失败时聊天反馈即可

### 6.4 网络包定义

**`PacketHandler`**（`SimpleChannel`，协议版本号），`FMLCommonSetupEvent` 中注册：

| 包名 | 方向 | 用途 |
|---|---|---|
| `PortalBindOpenPacket` | C→S | 请求打开绑定 GUI（方块坐标） |
| `PortalBindOpenResponsePacket` | S→C | 响应：`allowed`(boolean) + `message` + 方块坐标（不携带维度列表，GUI 直接从 `ClientDimListCache` 读取） |
| `PortalBindPacket` | C→S | 提交绑定（维度名 + 目标坐标 + 方块坐标 + accessMode） |
| `PortalTeleportRequestPacket` | C→S | 请求传送（方块坐标） |
| `DimListSyncPacket` | S→C | 同步维度列表（供 GUI 显示） |

**主线程调度**：所有 C→S 包的 handler 必须将操作调度到主线程：

```java
public class PortalTeleportRequestPacket {
    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            // 在主线程执行传送
        });
        ctx.get().setPacketHandled(true);
    }
}
```

### 6.5 DimListSyncPacket 发送时机

- `PlayerEvent.PlayerLoggedInEvent`：向新登录玩家发送当前列表
- 维度 `create` / `delete` / `refresh` 后：广播给所有在线玩家
- 客户端缓存到 `ClientDimListCache`，供 `PortalBindScreen` 读取

### 6.6 绑定 GUI

**`PortalBindScreen`（仅客户端）**：

- 列出所有可用自定义维度（从 `ClientDimListCache`）
- 玩家选择维度 + 输入目标坐标
- 提交时发送 `PortalBindPacket(boundDimension, boundPos)` 到服务端
- 服务端更新 `PortalBlockEntity` 的 NBT，同步回所有客户端

### 6.7 跨维度传送逻辑

`PortalTeleporter`：

```java
public class PortalTeleporter {
    public static void teleport(ServerPlayer player, ResourceKey<Level> targetDim,
                                BlockPos targetPos) {
        MinecraftServer server = player.getServer();
        ServerLevel targetLevel = server.getLevel(targetDim);
        if (targetLevel == null) {
            player.sendSystemMessage(Component.translatable("dimcontrol.tp.dim_not_loaded"));
            return;
        }
        // 复用原版 ServerPlayer#teleportTo，自动处理维度切换、实体迁移、客户端同步
        player.teleportTo(targetLevel, targetPos.getX() + 0.5, targetPos.getY(),
                          targetPos.getZ() + 0.5, player.getYRot(), player.getXRot());
    }
}
```

传送前进行安全检测，**正确条件**：

- 脚下方块（`y - 1`）：必须是固体方块（`Material.isSolid()` 或 `blockState.isFaceSturdy(...)`），提供站立支撑
- 脚部方块（`y`）与头顶方块（`y + 1`）：必须为空气或可替换流体（`blockState.isAir() || blockState.canBeReplaced(...)`），确保玩家不窒息

不满足时回退到维度 `spawnPoint`；spawn 也不满足时回退到 `(0, 64, 0)` 并向上扫描首个安全位置（最高扫描至 y=320）。扫描全部失败则拒绝传送并提示"目标维度无安全落脚点"。

若绑定维度已被删除：

- `PortalTeleporter` 校验 `server.getLevel(key) == null`
- 提示"绑定的维度已不存在"，不传送
- `PortalBlockEntity` 的绑定信息保留（不自动清除），由管理员手动 unbind

### 6.8 客户端隔离

- `PortalBindScreen` 等客户端类仅在 `@Mod.EventBusSubscriber(value = Dist.CLIENT)` 中引用
- 客户端类放置于 `com.hqallx.dimcontrol.client` 包
- 通过 `if (FMLEnvironment.dist.isClient())` 或 `DistExecutor` 保护，服务端不加载客户端类，避免 `ClassNotFoundException`

### 6.9 客户端缺失时的降级

- 客户端无本 mod 时，`PortalBlock` 不在客户端注册表 → 客户端视为 air 或错误方块
- 客户端不会对该方块发送 `use` 包
- 传送退化为命令：`/dimcontrol tp` 与 `/dimcontrol portal bind` 作为 GUI 的备选

## 7. 数据生成

通过 `GatherDataEvent` 生成：

- `LanguageProvider`（`en_us` / `zh_cn`）：方块名、GUI 文本、命令反馈
- `BlockStateProvider` / `ItemModelProvider`：方块状态与物品模型
- `BlockLootSubProvider`：方块掉落（默认不掉落）

**不生成 dimension_type JSON**：因为它们是运行时动态创建的，数量与内容不固定。

## 8. 错误处理

- dimension_type JSON 格式错误 → 原版 reload 会跳过并记录日志，本 mod 在构造 ServerLevel 时检测 type 是否存在，缺失则跳过该维度，写入 `configs/<name>.json.error`
- biomeId 不存在 → `DimFactory` 构造 BiomeSource 时抛异常，捕获并同上处理
- ServerLevel 注入失败 → 回滚 JSON 与数据包文件
- 卸载/删除流程任一步骤失败 → 记录日志并保留 ServerLevel，状态标记为 FAILED，不继续删除文件

## 9. 本地化

- `lang/zh_cn.json` 与 `lang/en_us.json`
- 覆盖：方块名、GUI 文本、命令反馈、状态提示

## 10. 实现注意事项

- 全程 UTF-8 编码（`build.gradle` 已配置 `options.encoding = 'UTF-8'`）
- mappings 切换为 parchment（需在 `build.gradle` 增加 parchment 仓库配置）
- 不使用 git 指令（提醒用户手动推送仓库）
- dimension_type 运行时注册的小众机制，官方文档未覆盖，实现阶段如遇具体 API 问题用 context7 MCP 查询
- Access Transformer 项根据实际编译结果按需追加
