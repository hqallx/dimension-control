# Dimension Control 模组实现计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 实现一个 1.20.1 Forge 模组，支持运行时创建/加载/卸载/删除自定义维度，指定地形类型、种子、自定义 dimension_type，通过命令与传送门方块进出自定义维度。

**Architecture:** 运行时手动构造 ServerLevel + 临时数据包注册 dimension_type + 触发 reload。维度的 ChunkGenerator 与 BiomeSource 由 mod 按 terrainType 直接构造；dimension_type 通过写入数据包 JSON 并触发 reloadResources 注册；ServerLevel 由 mod 在 reload 完成回调中构造并注入 MinecraftServer.levels。配置与区块数据在 `<world>/dimcontrol/` 下 JSON 持久化。

**Tech Stack:** Minecraft 1.20.1, Forge 47.4.21, Java 17, parchment mappings, Access Transformer, Brigadier, Forge Config API, SimpleChannel 网络通信。

**特殊约定：**
- 全程 UTF-8 编码
- 不使用 git 指令（用户规则）；commit 步骤替换为"任务完成检查点"
- 模组开发无传统 TDD；采用"实现→编译→运行时验证"模式
- 运行时验证命令：`./gradlew runData`（数据生成）、`./gradlew runServer`（服务端启动验证）、`./gradlew runClient`（客户端验证）

**设计文档：** [docs/superpowers/specs/2026-07-17-dimension-control-design.md](file:///d:/Projects/dimension-control/docs/superpowers/specs/2026-07-17-dimension-control-design.md)

---

## 文件结构总览

**新建文件：**
- `gradle.properties`（修改）：mod 元信息
- `build.gradle`（修改）：parchment 仓库、AT 启用
- `src/main/resources/META-INF/mods.toml`（修改）：modId、displayTest
- `src/main/resources/META-INF/accesstransformer.cfg`（新建）：AT 项
- `src/main/resources/pack.mcmeta`（修改）：pack_format
- `src/main/java/com/hqallx/dimcontrol/DimControlMod.java`：@Mod 主类
- `src/main/java/com/hqallx/dimcontrol/config/DimControlConfig.java`：Forge 配置
- `src/main/java/com/hqallx/dimcontrol/dimension/TerrainType.java`：地形枚举
- `src/main/java/com/hqallx/dimcontrol/dimension/FlatLayer.java`：超平坦层 POJO
- `src/main/java/com/hqallx/dimcontrol/dimension/DimensionTypeConfig.java`：维度类型 POJO
- `src/main/java/com/hqallx/dimcontrol/dimension/DimDefinition.java`：维度定义 POJO
- `src/main/java/com/hqallx/dimcontrol/dimension/DimLevelData.java`：自定义 ServerLevelData
- `src/main/java/com/hqallx/dimcontrol/dimension/DimDefinitionStore.java`：JSON 持久化
- `src/main/java/com/hqallx/dimcontrol/dimension/DimFactory.java`：ChunkGenerator + ServerLevel 构造
- `src/main/java/com/hqallx/dimcontrol/dimension/DimLifecycleService.java`：状态机
- `src/main/java/com/hqallx/dimcontrol/dimension/DimensionTypeWriter.java`：dimension_type JSON 写入
- `src/main/java/com/hqallx/dimcontrol/command/DimControlCommand.java`：命令树
- `src/main/java/com/hqallx/dimcontrol/command/ModArgumentTypes.java`：自定义参数类型
- `src/main/java/com/hqallx/dimcontrol/portal/PortalRegistry.java`：DeferredRegister
- `src/main/java/com/hqallx/dimcontrol/portal/PortalBlock.java`：传送门方块
- `src/main/java/com/hqallx/dimcontrol/portal/PortalBlockEntity.java`：方块实体
- `src/main/java/com/hqallx/dimcontrol/portal/PortalTeleporter.java`：跨维度传送
- `src/main/java/com/hqallx/dimcontrol/portal/AccessMode.java`：访问模式枚举
- `src/main/java/com/hqallx/dimcontrol/network/PacketHandler.java`：SimpleChannel
- `src/main/java/com/hqallx/dimcontrol/network/PortalBindOpenPacket.java`
- `src/main/java/com/hqallx/dimcontrol/network/PortalBindOpenResponsePacket.java`
- `src/main/java/com/hqallx/dimcontrol/network/PortalBindPacket.java`
- `src/main/java/com/hqallx/dimcontrol/network/PortalTeleportRequestPacket.java`
- `src/main/java/com/hqallx/dimcontrol/network/DimListSyncPacket.java`
- `src/main/java/com/hqallx/dimcontrol/client/ClientDimListCache.java`
- `src/main/java/com/hqallx/dimcontrol/client/ClientEventSubscriber.java`
- `src/main/java/com/hqallx/dimcontrol/client/PortalBindScreen.java`
- `src/main/java/com/hqallx/dimcontrol/data/DimControlDataGen.java`：数据生成入口
- `src/main/java/com/hqallx/dimcontrol/data/DimControlLanguageProvider.java`
- `src/main/java/com/hqallx/dimcontrol/data/DimControlBlockStateProvider.java`
- `src/main/java/com/hqallx/dimcontrol/data/DimControlItemModelProvider.java`
- `src/main/java/com/hqallx/dimcontrol/data/DimControlLootTableProvider.java`
- `src/main/resources/assets/dimcontrol/lang/zh_cn.json`（数据生成）
- `src/main/resources/assets/dimcontrol/lang/en_us.json`（数据生成）
- `src/main/resources/assets/dimcontrol/blockstates/portal_block.json`（数据生成）
- `src/main/resources/assets/dimcontrol/models/block/portal_block.json`（数据生成）
- `src/main/resources/assets/dimcontrol/models/item/portal_block.json`（数据生成）
- `src/main/resources/data/dimcontrol/loot_tables/blocks/portal_block.json`（数据生成）

**删除文件：**
- `src/main/java/com/example/examplemod/Config.java`
- `src/main/java/com/example/examplemod/ExampleMod.java`

---

## Task 1: 项目骨架与元信息迁移

**Files:**
- Modify: `gradle.properties`
- Modify: `build.gradle`
- Modify: `src/main/resources/META-INF/mods.toml`
- Modify: `src/main/resources/pack.mcmeta`
- Delete: `src/main/java/com/example/examplemod/Config.java`
- Delete: `src/main/java/com/example/examplemod/ExampleMod.java`
- Create: `src/main/java/com/hqallx/dimcontrol/DimControlMod.java`
- Create: `src/main/resources/META-INF/accesstransformer.cfg`

- [ ] **Step 1: 修改 gradle.properties**

将 `gradle.properties` 的 mod 属性部分修改为：

```properties
## Mod Properties
mod_id=dimcontrol
mod_name=Dimension Control
mod_license=All Rights Reserved
mod_version=1.0.0
mod_group_id=com.hqallx.dimcontrol
mod_authors=Hqallx
mod_description=运行时创建与管理自定义维度的模组。\n支持超平坦/单一生物群系/主世界型/下界型/末地型地形，自定义种子与维度类型。
```

同时修改 mappings 配置：

```properties
mapping_channel=parchment
mapping_version=2023.09.03-1.20.1
```

- [ ] **Step 2: 修改 build.gradle 启用 parchment 与 AT**

在 `build.gradle` 的 `plugins` 块之前添加 parchment 仓库：

```groovy
pluginManagement {
    repositories {
        maven { url = 'https://maven.parchmentmc.org' }
        gradlePluginPortal()
        maven { url = 'https://maven.minecraftforge.net/' }
    }
}
```

在 `minecraft` 块中替换 mappings 行（保留原有内容）：

```groovy
minecraft {
    mappings channel: mapping_channel, version: mapping_version

    // 启用 Access Transformer
    accessTransformer = file('src/main/resources/META-INF/accesstransformer.cfg')

    // ... 其余 runs 块保持不变
}
```

- [ ] **Step 3: 修改 mods.toml**

替换 `src/main/resources/META-INF/mods.toml` 的 `[[mods]]` 块：

```toml
modLoader="javafml"
loaderVersion="${loader_version_range}"
license="${mod_license}"

[[mods]]
modId="${mod_id}"
version="${mod_version}"
displayName="${mod_name}"
authors="${mod_authors}"
displayTest="IGNORE_SERVER_VERSION"
description='''${mod_description}'''

[[dependencies.${mod_id}]]
    modId="forge"
    mandatory=true
    versionRange="${forge_version_range}"
    ordering="NONE"
    side="BOTH"

[[dependencies.${mod_id}]]
    modId="minecraft"
    mandatory=true
    versionRange="${minecraft_version_range}"
    ordering="NONE"
    side="BOTH"
```

- [ ] **Step 4: 修改 pack.mcmeta**

```json
{
  "pack": {
    "description": "Dimension Control resources",
    "pack_format": 15
  }
}
```

- [ ] **Step 5: 创建 Access Transformer 文件**

创建 `src/main/resources/META-INF/accesstransformer.cfg`：

```
# MinecraftServer.levels 字段（注入/移除 ServerLevel）
public net.minecraft.server.MinecraftServer f_129749_ # levels

# MinecraftServer.markWorldsDirty 方法
public net.minecraft.server.MinecraftServer m_129811_()V # markWorldsDirty

# DistanceManager.removeTicketsOnChunk（若非公开）
public net.minecraft.server.level.DistanceManager m_140832_(JLnet/minecraft/server/level/TicketType;Ljava/lang/Object;)V # removeTicket

# ChunkMap.getChunks（若非公开）
public net.minecraft.server.level.ChunkMap m_140316_()Ljava/lang/Iterable; # getChunks

# LevelStorageSource.createAccess（若需自定义路径）
public net.minecraft.world.level.storage.LevelStorageSource m_78260_(Ljava/lang/String;)Lnet/minecraft/world/level/storage/LevelStorageSource$LevelStorageAccess; # createAccess

# PrimaryLevelData 构造器（若需直接构造，备选；优先使用 DimLevelData）
# public net.minecraft.world.level.storage.PrimaryLevelData <init>(Lcom/mojang/datafixers/DataFixer;ILnet/minecraft/nbt/CompoundTag;ZIIIFJJJJJZZZILnet/minecraft/world/level/levelgen/WorldGenSettings;Lnet/minecraft/world/level/storage/ServerLevelData;Lnet/minecraft/core/RegistryAccess;)V
```

注意：实际 SRG 名称在编译后由 ForgeGradle 反混淆；以上为参考，编译失败时根据报错调整。

- [ ] **Step 6: 删除 examplemod 包**

删除以下文件：
- `src/main/java/com/example/examplemod/Config.java`
- `src/main/java/com/example/examplemod/ExampleMod.java`

- [ ] **Step 7: 创建 DimControlMod 主类**

创建 `src/main/java/com/hqallx/dimcontrol/DimControlMod.java`：

```java
package com.hqallx.dimcontrol;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(DimControlMod.MOD_ID)
public class DimControlMod {
    public static final String MOD_ID = "dimcontrol";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public DimControlMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        modBus.addListener(this::commonSetup);
        MinecraftForge.EVENT_BUS.register(this);
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        LOGGER.info("Dimension Control 正在初始化");
    }
}
```

- [ ] **Step 8: 编译验证**

运行：`./gradlew compileJava`
预期：BUILD SUCCESSFUL

- [ ] **Step 9: 任务完成检查点**

确认：gradle.properties、build.gradle、mods.toml、pack.mcmeta 已修改；AT 文件已创建；examplemod 包已删除；DimControlMod 主类可编译。

提醒：手动推送到仓库（按规则不使用 git）。

---

## Task 2: 维度数据模型 POJO

**Files:**
- Create: `src/main/java/com/hqallx/dimcontrol/dimension/TerrainType.java`
- Create: `src/main/java/com/hqallx/dimcontrol/dimension/FlatLayer.java`
- Create: `src/main/java/com/hqallx/dimcontrol/dimension/DimensionTypeConfig.java`
- Create: `src/main/java/com/hqallx/dimcontrol/dimension/DimDefinition.java`

- [ ] **Step 1: 创建 TerrainType 枚举**

创建 `src/main/java/com/hqallx/dimcontrol/dimension/TerrainType.java`：

```java
package com.hqallx.dimcontrol.dimension;

/**
 * 维度地形类型枚举。
 */
public enum TerrainType {
    /** 超平坦：FlatLevelSource + 自定义层 */
    FLAT,
    /** 单一生物群系：NoiseBasedChunkGenerator + FixedBiomeSource */
    SINGLE_BIOME,
    /** 主世界型：NoiseBasedChunkGenerator + overworld 多群系 */
    DEFAULT,
    /** 下界型：NoiseBasedChunkGenerator + nether 多群系 */
    NETHER,
    /** 末地型：NoiseBasedChunkGenerator + TheEndBiomeSource */
    END
}
```

- [ ] **Step 2: 创建 FlatLayer POJO**

创建 `src/main/java/com/hqallx/dimcontrol/dimension/FlatLayer.java`：

```java
package com.hqallx.dimcontrol.dimension;

/**
 * 超平坦层定义。
 */
public class FlatLayer {
    private String blockState; // 完整属性语法，如 "minecraft:grass_block[snowy=true]"
    private int height;        // 层数

    public FlatLayer() {
    }

    public FlatLayer(String blockState, int height) {
        this.blockState = blockState;
        this.height = height;
    }

    public String getBlockState() {
        return blockState;
    }

    public void setBlockState(String blockState) {
        this.blockState = blockState;
    }

    public int getHeight() {
        return height;
    }

    public void setHeight(int height) {
        this.height = height;
    }
}
```

- [ ] **Step 3: 创建 DimensionTypeConfig POJO**

创建 `src/main/java/com/hqallx/dimcontrol/dimension/DimensionTypeConfig.java`：

```java
package com.hqallx.dimcontrol.dimension;

/**
 * 自定义维度类型配置，对应原版 DimensionType 字段。
 */
public class DimensionTypeConfig {
    private boolean hasSkyLight = true;
    private boolean hasCeiling = false;
    private boolean ultrawarm = false;
    private boolean natural = true;
    private double coordinateScale = 1.0;
    private boolean bedWorks = true;
    private boolean respawnAnchorWorks = false;
    private int minY = -64;
    private int height = 384;
    private int logicalHeight = 384;
    private String infiniburnTag = "minecraft:infiniburn_overworld";
    private String effectsLocation = "minecraft:overworld";
    private boolean piglinSafe = false;
    private boolean raiderCeaseSpawning = false;
    private Long fixedTime = null; // null=不固定
    private boolean createDragonFight = false;
    private boolean createMonsterSpawning = true;

    public DimensionTypeConfig() {
    }

    // 预设构造器
    public static DimensionTypeConfig overworldLike() {
        return new DimensionTypeConfig();
    }

    public static DimensionTypeConfig netherLike() {
        DimensionTypeConfig c = new DimensionTypeConfig();
        c.hasSkyLight = false;
        c.hasCeiling = true;
        c.ultrawarm = true;
        c.natural = false;
        c.coordinateScale = 8.0;
        c.bedWorks = false;
        c.respawnAnchorWorks = true;
        c.infiniburnTag = "minecraft:infiniburn_nether";
        c.effectsLocation = "minecraft:nether";
        c.piglinSafe = true;
        return c;
    }

    public static DimensionTypeConfig endLike() {
        DimensionTypeConfig c = new DimensionTypeConfig();
        c.hasSkyLight = false;
        c.natural = false;
        c.coordinateScale = 1.0;
        c.bedWorks = false;
        c.respawnAnchorWorks = false;
        c.infiniburnTag = "minecraft:infiniburn_end";
        c.effectsLocation = "minecraft:the_end";
        c.fixedTime = 6000L;
        return c;
    }

    // 按需生成的 getters/setters
    public boolean isHasSkyLight() { return hasSkyLight; }
    public void setHasSkyLight(boolean v) { this.hasSkyLight = v; }
    public boolean isHasCeiling() { return hasCeiling; }
    public void setHasCeiling(boolean v) { this.hasCeiling = v; }
    public boolean isUltrawarm() { return ultrawarm; }
    public void setUltrawarm(boolean v) { this.ultrawarm = v; }
    public boolean isNatural() { return natural; }
    public void setNatural(boolean v) { this.natural = v; }
    public double getCoordinateScale() { return coordinateScale; }
    public void setCoordinateScale(double v) { this.coordinateScale = v; }
    public boolean isBedWorks() { return bedWorks; }
    public void setBedWorks(boolean v) { this.bedWorks = v; }
    public boolean isRespawnAnchorWorks() { return respawnAnchorWorks; }
    public void setRespawnAnchorWorks(boolean v) { this.respawnAnchorWorks = v; }
    public int getMinY() { return minY; }
    public void setMinY(int v) { this.minY = v; }
    public int getHeight() { return height; }
    public void setHeight(int v) { this.height = v; }
    public int getLogicalHeight() { return logicalHeight; }
    public void setLogicalHeight(int v) { this.logicalHeight = v; }
    public String getInfiniburnTag() { return infiniburnTag; }
    public void setInfiniburnTag(String v) { this.infiniburnTag = v; }
    public String getEffectsLocation() { return effectsLocation; }
    public void setEffectsLocation(String v) { this.effectsLocation = v; }
    public boolean isPiglinSafe() { return piglinSafe; }
    public void setPiglinSafe(boolean v) { this.piglinSafe = v; }
    public boolean isRaiderCeaseSpawning() { return raiderCeaseSpawning; }
    public void setRaiderCeaseSpawning(boolean v) { this.raiderCeaseSpawning = v; }
    public Long getFixedTime() { return fixedTime; }
    public void setFixedTime(Long v) { this.fixedTime = v; }
    public boolean isCreateDragonFight() { return createDragonFight; }
    public void setCreateDragonFight(boolean v) { this.createDragonFight = v; }
    public boolean isCreateMonsterSpawning() { return createMonsterSpawning; }
    public void setCreateMonsterSpawning(boolean v) { this.createMonsterSpawning = v; }
}
```

- [ ] **Step 4: 创建 DimDefinition POJO**

创建 `src/main/java/com/hqallx/dimcontrol/dimension/DimDefinition.java`：

```java
package com.hqallx.dimcontrol.dimension;

import java.util.ArrayList;
import java.util.List;

/**
 * 维度定义 POJO，对应 configs/<name>.json。
 */
public class DimDefinition {
    private String name;
    private TerrainType terrainType;
    private long seed;
    private String biomeId; // SINGLE_BIOME 必填，FLAT 可选（默认 plains）
    private List<FlatLayer> flatLayers = new ArrayList<>(); // FLAT 必填
    private boolean generateStructures = true;
    private DimensionTypeConfig dimensionType;
    private String spawnPoint = "0,64,0";
    private String displayName;
    private String gameRuleSnapshot; // "rule1=val1;rule2=val2"
    private String difficulty; // peaceful|easy|normal|hard

    public DimDefinition() {
    }

    public String getName() { return name; }
    public void setName(String v) { this.name = v; }
    public TerrainType getTerrainType() { return terrainType; }
    public void setTerrainType(TerrainType v) { this.terrainType = v; }
    public long getSeed() { return seed; }
    public void setSeed(long v) { this.seed = v; }
    public String getBiomeId() { return biomeId; }
    public void setBiomeId(String v) { this.biomeId = v; }
    public List<FlatLayer> getFlatLayers() { return flatLayers; }
    public void setFlatLayers(List<FlatLayer> v) { this.flatLayers = v; }
    public boolean isGenerateStructures() { return generateStructures; }
    public void setGenerateStructures(boolean v) { this.generateStructures = v; }
    public DimensionTypeConfig getDimensionType() { return dimensionType; }
    public void setDimensionType(DimensionTypeConfig v) { this.dimensionType = v; }
    public String getSpawnPoint() { return spawnPoint; }
    public void setSpawnPoint(String v) { this.spawnPoint = v; }
    public String getDisplayName() { return displayName; }
    public void setDisplayName(String v) { this.displayName = v; }
    public String getGameRuleSnapshot() { return gameRuleSnapshot; }
    public void setGameRuleSnapshot(String v) { this.gameRuleSnapshot = v; }
    public String getDifficulty() { return difficulty; }
    public void setDifficulty(String v) { this.difficulty = v; }
}
```

- [ ] **Step 5: 编译验证**

运行：`./gradlew compileJava`
预期：BUILD SUCCESSFUL

- [ ] **Step 6: 任务完成检查点**

四个 POJO 类已创建，编译通过。

---

## Task 3: JSON 持久化（DimDefinitionStore）

**Files:**
- Create: `src/main/java/com/hqallx/dimcontrol/dimension/DimDefinitionStore.java`

- [ ] **Step 1: 创建 DimDefinitionStore**

创建 `src/main/java/com/hqallx/dimcontrol/dimension/DimDefinitionStore.java`：

```java
package com.hqallx.dimcontrol.dimension;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.hqallx.dimcontrol.DimControlMod;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * 维度定义持久化：管理 configs/*.json 与 datapack/dimension_type/*.json。
 */
public class DimDefinitionStore {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final String CONFIGS_DIR = "dimcontrol/configs";
    private static final String DATAPACK_DIR = "dimcontrol/datapack";
    private static final String DATAPACK_DIMTYPE_DIR = "data/dimcontrol/dimension_type";

    private final Path worldDir;
    private final ConcurrentMap<String, DimDefinition> definitions = new ConcurrentHashMap<>();

    public DimDefinitionStore(Path worldDir) {
        this.worldDir = worldDir;
    }

    /**
     * 从磁盘加载所有维度定义。
     */
    public void loadAll() {
        definitions.clear();
        Path configsDir = worldDir.resolve(CONFIGS_DIR);
        if (!Files.exists(configsDir)) {
            return;
        }
        try (var stream = Files.list(configsDir)) {
            stream.filter(p -> p.toString().endsWith(".json"))
                  .forEach(this::loadOne);
        } catch (IOException e) {
            DimControlMod.LOGGER.error("扫描维度配置目录失败", e);
        }
    }

    private void loadOne(Path file) {
        try {
            String json = Files.readString(file, StandardCharsets.UTF_8);
            DimDefinition def = GSON.fromJson(json, DimDefinition.class);
            if (def != null && def.getName() != null) {
                definitions.put(def.getName(), def);
            }
        } catch (Exception e) {
            DimControlMod.LOGGER.error("加载维度配置失败: {}", file, e);
        }
    }

    /**
     * 保存单个维度定义到 configs/<name>.json。
     */
    public void save(DimDefinition def) throws IOException {
        Path configsDir = worldDir.resolve(CONFIGS_DIR);
        Files.createDirectories(configsDir);
        Path file = configsDir.resolve(def.getName() + ".json");
        String json = GSON.toJson(def);
        Files.writeString(file, json, StandardCharsets.UTF_8);
        definitions.put(def.getName(), def);
    }

    /**
     * 删除维度定义文件。
     */
    public void delete(String name) throws IOException {
        Path file = worldDir.resolve(CONFIGS_DIR).resolve(name + ".json");
        Files.deleteIfExists(file);
        // 错误文件一并清理
        Files.deleteIfExists(worldDir.resolve(CONFIGS_DIR).resolve(name + ".json.error"));
        definitions.remove(name);
    }

    public DimDefinition get(String name) {
        return definitions.get(name);
    }

    public Collection<DimDefinition> getAll() {
        return definitions.values();
    }

    public List<String> getAllNames() {
        return new ArrayList<>(definitions.keySet());
    }

    public boolean exists(String name) {
        return definitions.containsKey(name);
    }

    public Path getConfigsDir() {
        return worldDir.resolve(CONFIGS_DIR);
    }

    public Path getWorldDir() {
        return worldDir;
    }

    public Path getDimensionChunkDir(String name) {
        return worldDir.resolve("dimcontrol").resolve(name);
    }
}
```

- [ ] **Step 2: 编译验证**

运行：`./gradlew compileJava`
预期：BUILD SUCCESSFUL

- [ ] **Step 3: 任务完成检查点**

DimDefinitionStore 已创建，支持加载/保存/删除 DimDefinition JSON。

---

## Task 4: dimension_type 数据包写入（DimensionTypeWriter）

**Files:**
- Create: `src/main/java/com/hqallx/dimcontrol/dimension/DimensionTypeWriter.java`

- [ ] **Step 1: 创建 DimensionTypeWriter**

创建 `src/main/java/com/hqallx/dimcontrol/dimension/DimensionTypeWriter.java`：

```java
package com.hqallx.dimcontrol.dimension;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.hqallx.dimcontrol.DimControlMod;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 将 DimensionTypeConfig 写入数据包 JSON。
 * 数据包结构：<world>/dimcontrol/datapack/
 *   ├── pack.mcmeta
 *   └── data/dimcontrol/dimension_type/<name>_type.json
 */
public class DimensionTypeWriter {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int PACK_FORMAT = 15;

    private final Path datapackDir;

    public DimensionTypeWriter(Path worldDir) {
        this.datapackDir = worldDir.resolve("dimcontrol/datapack");
    }

    /**
     * 确保 pack.mcmeta 存在。
     */
    public void ensurePackMeta() throws IOException {
        Files.createDirectories(datapackDir);
        Path mcmeta = datapackDir.resolve("pack.mcmeta");
        if (!Files.exists(mcmeta)) {
            JsonObject pack = new JsonObject();
            pack.addProperty("description", "Dimension Control dynamic dimension_type");
            pack.addProperty("pack_format", PACK_FORMAT);
            JsonObject root = new JsonObject();
            root.add("pack", pack);
            Files.writeString(mcmeta, GSON.toJson(root), StandardCharsets.UTF_8);
        }
    }

    /**
     * 写入 dimension_type JSON。
     */
    public void writeDimensionType(String name, DimensionTypeConfig cfg) throws IOException {
        ensurePackMeta();
        Path dir = datapackDir.resolve("data/dimcontrol/dimension_type");
        Files.createDirectories(dir);
        Path file = dir.resolve(name + "_type.json");
        Files.writeString(file, GSON.toJson(toJson(cfg)), StandardCharsets.UTF_8);
    }

    /**
     * 删除 dimension_type JSON。
     */
    public void deleteDimensionType(String name) throws IOException {
        Path file = datapackDir.resolve("data/dimcontrol/dimension_type").resolve(name + "_type.json");
        Files.deleteIfExists(file);
    }

    private JsonObject toJson(DimensionTypeConfig cfg) {
        JsonObject o = new JsonObject();
        o.addProperty("ultrawarm", cfg.isUltrawarm());
        o.addProperty("natural", cfg.isNatural());
        o.addProperty("piglin_safe", cfg.isPiglinSafe());
        o.addProperty("respawn_anchor_works", cfg.isRespawnAnchorWorks());
        o.addProperty("bed_works", cfg.isBedWorks());
        o.addProperty("has_raids", !cfg.isRaiderCeaseSpawning());
        o.addProperty("has_skylight", cfg.isHasSkyLight());
        o.addProperty("has_ceiling", cfg.isHasCeiling());
        o.addProperty("coordinate_scale", cfg.getCoordinateScale());
        o.addProperty("effects", cfg.getEffectsLocation());
        o.addProperty("infiniburn", cfg.getInfiniburnTag());
        o.addProperty("min_y", cfg.getMinY());
        o.addProperty("height", cfg.getHeight());
        o.addProperty("logical_height", cfg.getLogicalHeight());
        if (cfg.getFixedTime() != null) {
            o.addProperty("fixed_time", cfg.getFixedTime());
        }
        o.addProperty("create_dragoon_fight", cfg.isCreateDragonFight()); // 注意：原版键名拼写
        o.addProperty("monster_spawn_light_level", 0);
        o.addProperty("monster_spawn_block_light_limit", 0);
        return o;
    }
}
```

注意：`create_dragoon_fight` 是原版 1.20.1 数据包键名（原版拼写错误保留向后兼容）；`monster_spawn_light_level` 与 `monster_spawn_block_light_limit` 为必填项，此处简化为 0，实际实现时应根据 `createMonsterSpawning` 设置为合理值（如 7 与 0）。

- [ ] **Step 2: 编译验证**

运行：`./gradlew compileJava`
预期：BUILD SUCCESSFUL

- [ ] **Step 3: 任务完成检查点**

DimensionTypeWriter 已创建，支持写入/删除 dimension_type 数据包 JSON。

---

## Task 5: 自定义 ServerLevelData（DimLevelData）

**Files:**
- Create: `src/main/java/com/hqallx/dimcontrol/dimension/DimLevelData.java`

- [ ] **Step 1: 创建 DimLevelData**

创建 `src/main/java/com/hqallx/dimcontrol/dimension/DimLevelData.java`：

```java
package com.hqallx.dimcontrol.dimension;

import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.storage.ServerLevelData;

/**
 * 自定义 ServerLevelData 实现，隔离主世界存档。
 * setDayTime/setDifficulty/setSpawn 等仅写入自身字段，不委托任何外部 WorldData。
 */
public class DimLevelData implements ServerLevelData {
    private long seed;
    private long dayTime = 0;
    private long gameTicks = 0;
    private boolean raining = false;
    private boolean thundering = false;
    private int rainTime = 0;
    private int thunderTime = 0;
    private int clearWeatherTime = 0;
    private Difficulty difficulty = Difficulty.NORMAL;
    private boolean difficultyLocked = false;
    private GameRules gameRules;
    private int spawnX = 0;
    private int spawnY = 64;
    private int spawnZ = 0;

    public DimLevelData(long seed, GameRules gameRules, Difficulty difficulty) {
        this.seed = seed;
        this.gameRules = gameRules;
        this.difficulty = difficulty;
    }

    @Override
    public long getDayTime() { return dayTime; }

    @Override
    public void setDayTime(long time) { this.dayTime = time; }

    @Override
    public long getGameTime() { return gameTicks; }

    @Override
    public void setGameTime(long time) { this.gameTicks = time; }

    @Override
    public boolean isThundering() { return thundering; }

    @Override
    public void setThundering(boolean v) { this.thundering = v; }

    @Override
    public int getThunderTime() { return thunderTime; }

    @Override
    public void setThunderTime(int v) { this.thunderTime = v; }

    @Override
    public boolean isRaining() { return raining; }

    @Override
    public void setRaining(boolean v) { this.raining = v; }

    @Override
    public int getRainTime() { return rainTime; }

    @Override
    public void setRainTime(int v) { this.rainTime = v; }

    @Override
    public int getClearWeatherTime() { return clearWeatherTime; }

    @Override
    public void setClearWeatherTime(int v) { this.clearWeatherTime = v; }

    @Override
    public Difficulty getDifficulty() { return difficulty; }

    @Override
    public void setDifficulty(Difficulty d) { this.difficulty = d; }

    @Override
    public boolean isDifficultyLocked() { return difficultyLocked; }

    @Override
    public void setDifficultyLocked(boolean v) { this.difficultyLocked = v; }

    @Override
    public GameRules getGameRules() { return gameRules; }

    @Override
    public int getXSpawn() { return spawnX; }

    @Override
    public int getYSpawn() { return spawnY; }

    @Override
    public int getZSpawn() { return spawnZ; }

    @Override
    public void setSpawn(int x, int y, int z) {
        this.spawnX = x;
        this.spawnY = y;
        this.spawnZ = z;
    }

    public long getSeed() { return seed; }

    public void setSpawnFromDefinition(String spawnPoint) {
        if (spawnPoint == null || spawnPoint.isEmpty()) return;
        String[] parts = spawnPoint.split(",");
        if (parts.length == 3) {
            try {
                setSpawn(Integer.parseInt(parts[0].trim()),
                         Integer.parseInt(parts[1].trim()),
                         Integer.parseInt(parts[2].trim()));
            } catch (NumberFormatException ignored) {
            }
        }
    }
}
```

注意：`ServerLevelData` 接口可能包含更多方法（如 `getSpawnAngle`、`getWorldBorder` 等）。编译时根据报错补全实现，未使用的字段可返回默认值。

- [ ] **Step 2: 编译并补全接口方法**

运行：`./gradlew compileJava`

若报错"DimLevelData is not abstract and does not override abstract method..."，根据报错补全缺失方法。常见缺失方法：

```java
@Override
public float getSpawnAngle() { return 0.0F; }
```

预期：BUILD SUCCESSFUL

- [ ] **Step 3: 任务完成检查点**

DimLevelData 已实现 ServerLevelData，所有 setter 仅写入自身字段。

---

## Task 6: Forge 配置（DimControlConfig）

**Files:**
- Create: `src/main/java/com/hqallx/dimcontrol/config/DimControlConfig.java`
- Modify: `src/main/java/com/hqallx/dimcontrol/DimControlMod.java`

- [ ] **Step 1: 创建 DimControlConfig**

创建 `src/main/java/com/hqallx/dimcontrol/config/DimControlConfig.java`：

```java
package com.hqallx.dimcontrol.config;

import net.minecraftforge.common.ForgeConfigSpec;

public class DimControlConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.IntValue CREATE_PERMISSION_LEVEL;
    public static final ForgeConfigSpec.IntValue DELETE_PERMISSION_LEVEL;
    public static final ForgeConfigSpec.IntValue UNLOAD_PERMISSION_LEVEL;
    public static final ForgeConfigSpec.IntValue LOAD_PERMISSION_LEVEL;
    public static final ForgeConfigSpec.IntValue EDIT_PERMISSION_LEVEL;
    public static final ForgeConfigSpec.IntValue TELEPORT_PERMISSION_LEVEL;
    public static final ForgeConfigSpec.IntValue REFRESH_PERMISSION_LEVEL;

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
        SPEC = b.build();
    }
}
```

- [ ] **Step 2: 在主类注册配置**

修改 `DimControlMod.java` 构造器，在 `commonSetup` 之前注册配置：

```java
package com.hqallx.dimcontrol;

import com.hqallx.dimcontrol.config.DimControlConfig;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(DimControlMod.MOD_ID)
public class DimControlMod {
    public static final String MOD_ID = "dimcontrol";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public DimControlMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        modBus.addListener(this::commonSetup);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, DimControlConfig.SPEC);
        MinecraftForge.EVENT_BUS.register(this);
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        LOGGER.info("Dimension Control 正在初始化");
    }
}
```

- [ ] **Step 3: 编译验证**

运行：`./gradlew compileJava`
预期：BUILD SUCCESSFUL

- [ ] **Step 4: 任务完成检查点**

DimControlConfig 已创建并注册，权限等级可配置。

---

## Task 7: ChunkGenerator 与 ServerLevel 构造（DimFactory）

**Files:**
- Create: `src/main/java/com/hqallx/dimcontrol/dimension/DimFactory.java`

这是最复杂的任务，涉及原版 API 调用。如遇具体 API 不明确，用 context7 MCP 查询。

- [ ] **Step 1: 创建 DimFactory 骨架**

创建 `src/main/java/com/hqallx/dimcontrol/dimension/DimFactory.java`：

```java
package com.hqallx.dimcontrol.dimension;

import com.hqallx.dimcontrol.DimControlMod;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.TheEndBiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.levelgen.structure.placement.ConcentratedStructurePlacement;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.ServerLevelData;

import java.util.Optional;

/**
 * 构造 ChunkGenerator + BiomeSource + ServerLevel。
 */
public class DimFactory {

    /**
     * 构造维度 ResourceKey。
     */
    public static ResourceKey<Level> dimKey(String name) {
        return ResourceKey.create(Registries.DIMENSION,
                new ResourceLocation(DimControlMod.MOD_ID, name));
    }

    /**
     * 构造 dimension_type ResourceKey。
     */
    public static ResourceKey<DimensionType> dimTypeKey(String name) {
        return ResourceKey.create(Registries.DIMENSION_TYPE,
                new ResourceLocation(DimControlMod.MOD_ID, name + "_type"));
    }

    /**
     * 构造 ChunkGenerator。
     */
    public static ChunkGenerator createChunkGenerator(MinecraftServer server, DimDefinition def) {
        RegistryAccess access = server.registryAccess();
        switch (def.getTerrainType()) {
            case FLAT: return createFlat(server, def, access);
            case SINGLE_BIOME: return createSingleBiome(server, def, access);
            case DEFAULT: return createDefault(server, access);
            case NETHER: return createNether(server, access);
            case END: return createEnd(server, access);
            default: throw new IllegalArgumentException("未知地形类型: " + def.getTerrainType());
        }
    }

    private static ChunkGenerator createFlat(MinecraftServer server, DimDefinition def, RegistryAccess access) {
        // 构造 FlatLevelGeneratorSettings
        FlatLevelGeneratorSettings settings = FlatLevelGeneratorSettings.getDefault(
                server.registryAccess().registryOrThrow(Registries.BIOME),
                server.registryAccess().registryOrThrow(Registries.STRUCTURE_SET));

        // 清除默认层，按 def.getFlatLayers() 添加
        settings.getLayers().clear();
        for (FlatLayer layer : def.getFlatLayers()) {
            // blockState 解析由调用方保证；此处简化，假设 layer.getBlockState() 已是 ResourceLocation
            // 实际实现需用 BlockStateParser 解析完整属性语法
            // TODO: 解析 blockState 字符串为 BlockState
        }

        Biome biome = access.registryOrThrow(Registries.BIOME)
                .get(new ResourceLocation(def.getBiomeId() != null ? def.getBiomeId() : "minecraft:plains"));
        if (biome != null) {
            settings.setBiome(Holder.direct(biome));
        }

        BiomeSource biomeSource = new FixedBiomeSource(Holder.direct(biome));
        return new FlatLevelSource(access.registryOrThrow(Registries.STRUCTURE_SET), settings);
    }

    private static ChunkGenerator createSingleBiome(MinecraftServer server, DimDefinition def, RegistryAccess access) {
        Biome biome = access.registryOrThrow(Registries.BIOME)
                .get(new ResourceLocation(def.getBiomeId()));
        if (biome == null) {
            throw new IllegalArgumentException("生物群系不存在: " + def.getBiomeId());
        }
        BiomeSource biomeSource = new FixedBiomeSource(Holder.direct(biome));

        Holder<NoiseGeneratorSettings> noiseSettings = access.registryOrThrow(Registries.NOISE_SETTINGS)
                .getOrThrow(net.minecraft.world.level.levelgen.NoiseGeneratorSettings.OVERWORLD);

        return new NoiseBasedChunkGenerator(biomeSource, noiseSettings);
    }

    private static ChunkGenerator createDefault(MinecraftServer server, RegistryAccess access) {
        Holder<MultiNoiseBiomeSource.NoiseBiomeSource> presetHolder = Holder.direct(
                net.minecraft.world.level.biome.MultiNoiseBiomeSource.Preset.OVERWORLD);
        BiomeSource biomeSource = MultiNoiseBiomeSource.createVanilla(access.registryOrThrow(Registries.BIOME));
        Holder<NoiseGeneratorSettings> noiseSettings = access.registryOrThrow(Registries.NOISE_SETTINGS)
                .getOrThrow(net.minecraft.world.level.levelgen.NoiseGeneratorSettings.OVERWORLD);
        return new NoiseBasedChunkGenerator(biomeSource, noiseSettings);
    }

    private static ChunkGenerator createNether(MinecraftServer server, RegistryAccess access) {
        BiomeSource biomeSource = MultiNoiseBiomeSource.createVanilla(access.registryOrThrow(Registries.BIOME));
        Holder<NoiseGeneratorSettings> noiseSettings = access.registryOrThrow(Registries.NOISE_SETTINGS)
                .getOrThrow(net.minecraft.world.level.levelgen.NoiseGeneratorSettings.NETHER);
        return new NoiseBasedChunkGenerator(biomeSource, noiseSettings);
    }

    private static ChunkGenerator createEnd(MinecraftServer server, RegistryAccess access) {
        BiomeSource biomeSource = new TheEndBiomeSource(access.registryOrThrow(Registries.BIOME));
        Holder<NoiseGeneratorSettings> noiseSettings = access.registryOrThrow(Registries.NOISE_SETTINGS)
                .getOrThrow(net.minecraft.world.level.levelgen.NoiseGeneratorSettings.END);
        return new NoiseBasedChunkGenerator(biomeSource, noiseSettings);
    }

    /**
     * 构造 ServerLevel 并注入 MinecraftServer.levels。
     */
    public static ServerLevel createAndRegister(MinecraftServer server, DimDefinition def,
                                                 DimDefinitionStore store) {
        // 实现见 Task 8，此处先返回 null
        throw new UnsupportedOperationException("待 Task 8 实现");
    }
}
```

注意：以上为骨架，`FlatLevelGeneratorSettings` 的 API 在 1.20.1 中可能略有差异。编译时根据报错调整。`MultiNoiseBiomeSource.Preset.OVERWORLD` 等常量的访问方式也需编译验证。

- [ ] **Step 2: 编译并修正 API 调用**

运行：`./gradlew compileJava`

根据报错修正：
- `FlatLevelGeneratorSettings.getDefault` 签名
- `MultiNoiseBiomeSource.createVanilla` 签名
- `NoiseGeneratorSettings.OVERWORLD` 等 ResourceKey 的访问方式
- `FlatLevelSource` 构造器参数

预期：BUILD SUCCESSFUL（即使 createAndRegister 抛 UnsupportedOperationException）

- [ ] **Step 3: 用 context7 查询不明确的 API**

若 `FlatLevelGeneratorSettings` 或 `NoiseGeneratorSettings` 的构造方式不明确，调用 context7：

```
run_mcp server_name=mcp_context7 tool_name=query-docs
args={"libraryId": "/websites/minecraftforge_net_en_1_20_1",
      "query": "FlatLevelGeneratorSettings construction 1.20.1 add layer blockstate biome NoiseGeneratorSettings OVERWORLD ResourceKey holder registry"}
```

- [ ] **Step 4: 任务完成检查点**

DimFactory 骨架已创建，五种地形的 ChunkGenerator 构造逻辑就绪（createAndRegister 待 Task 8）。

---

## Task 8: ServerLevel 构造与注入

**Files:**
- Modify: `src/main/java/com/hqallx/dimcontrol/dimension/DimFactory.java`

- [ ] **Step 1: 实现 createAndRegister**

在 `DimFactory.java` 中替换 `createAndRegister` 的占位实现：

```java
public static ServerLevel createAndRegister(MinecraftServer server, DimDefinition def,
                                             DimDefinitionStore store) {
    ResourceKey<Level> dimKey = dimKey(def.getName());
    RegistryAccess access = server.registryAccess();

    // 1. 查询 dimension_type Holder
    Holder<DimensionType> dimTypeHolder = access.registryOrThrow(Registries.DIMENSION_TYPE)
            .getOrThrow(dimTypeKey(def.getName()));

    // 2. 构造 ChunkGenerator
    ChunkGenerator chunkGenerator = createChunkGenerator(server, def);

    // 3. 构造 DimLevelData（深拷贝主世界 GameRules 与 Difficulty）
    GameRules gameRules = new GameRules(server.getGameRules().getVisitor());
    // 简化：从 def 读取 difficulty，缺省用主世界
    Difficulty difficulty = def.getDifficulty() != null
            ? Difficulty.valueOf(def.getDifficulty().toUpperCase())
            : server.overworld().getDifficulty();

    DimLevelData levelData = new DimLevelData(def.getSeed(), gameRules, difficulty);
    levelData.setSpawnFromDefinition(def.getSpawnPoint());

    // 4. 构造 LevelStem（dimType + chunkGenerator）
    LevelStem stem = new LevelStem(dimTypeHolder, chunkGenerator);

    // 5. 构造 LevelStorageAccess（自定义路径）
    Path chunkDir = store.getDimensionChunkDir(def.getName());
    LevelStorageSource.LevelStorageAccess storageAccess =
            server.storageSource.createAccess(chunkDir.getFileName().toString());

    // 6. 构造 ServerLevel
    // 注意：ServerLevel 构造器参数较多，需根据 1.20.1 实际签名调整
    ServerLevel level = new ServerLevel(
            server,
            server.executor,
            storageAccess,
            levelData,
            dimKey,
            stem,
            server.getProgressListenerFactory().fromServer(server),
            server.isDebugging(),  // isDebug
            BiomeManager.obfuscateSeed(def.getSeed()),
            server.overworld().spawningAnimals(),  // 其余标志位
            server.overworld().spawningMonsters(),
            server.overworld().getWorldBorder().getSettings(),
            server.overworld().spawningTesting(),
            server.overworld().getLevel().chasings(),
            true  // tickTime
    );

    // 7. 注入 MinecraftServer.levels
    // 通过 AT 暴露 levels 字段
    server.levels.put(dimKey, level);

    return level;
}
```

注意：以上为参考实现，`ServerLevel` 构造器参数在 1.20.1 中可能不同。编译时根据报错调整。`GameRules` 的深拷贝方式（`getVisitor()`）也可能不正确，需用 context7 查询或反射拷贝。

- [ ] **Step 2: 编译并修正 ServerLevel 构造器**

运行：`./gradlew compileJava`

根据报错调整 `ServerLevel` 构造器参数。1.20.1 中 `ServerLevel` 构造器大致为：

```java
ServerLevel(MinecraftServer server, Executor executor, LevelStorageSource.LevelStorageAccess storageAccess,
            ServerLevelData serverLevelData, ResourceKey<Level> dimension, LevelStem levelStem,
            ChunkProgressListener progressListener, boolean debugWorld, long seed,
            boolean spawnAnimals, boolean spawnMonsters, WorldBorder.Settings worldBorderSettings,
            boolean tickTime, RandomSequences randomSequences)
```

- [ ] **Step 3: 用 context7 查询 ServerLevel 构造器**

若构造器签名不明确：

```
run_mcp server_name=mcp_context7 tool_name=query-docs
args={"libraryId": "/websites/minecraftforge_net_en_1_20_1",
      "query": "ServerLevel constructor 1.20.1 parameters LevelStem LevelStorageAccess ServerLevelData ChunkProgressListener seed spawnAnimals"}
```

- [ ] **Step 4: 任务完成检查点**

DimFactory.createAndRegister 已实现，可构造 ServerLevel 并注入 levels map。

---

## Task 9: 维度生命周期状态机（DimLifecycleService）

**Files:**
- Create: `src/main/java/com/hqallx/dimcontrol/dimension/DimLifecycleService.java`

- [ ] **Step 1: 创建 DimLifecycleService**

创建 `src/main/java/com/hqallx/dimcontrol/dimension/DimLifecycleService.java`：

```java
package com.hqallx.dimcontrol.dimension;

import com.hqallx.dimcontrol.DimControlMod;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 维度生命周期状态机：管理 REGISTERED / LOADED / UNLOADING / FAILED 状态。
 */
public class DimLifecycleService {
    public enum State { REGISTERED, LOADED, UNLOADING, FAILED }

    private final MinecraftServer server;
    private final DimDefinitionStore store;
    private final DimensionTypeWriter typeWriter;
    private final ConcurrentHashMap<String, State> states = new ConcurrentHashMap<>();
    private final Set<String> unloadingDims = ConcurrentHashMap.newKeySet();
    private final AtomicBoolean reloadInProgress = new AtomicBoolean(false);
    private volatile long reloadStartTime = 0;
    private final ConcurrentHashMap<String, Integer> tickCounter = new ConcurrentHashMap<>();

    public DimLifecycleService(MinecraftServer server, DimDefinitionStore store,
                                DimensionTypeWriter typeWriter) {
        this.server = server;
        this.store = store;
        this.typeWriter = typeWriter;
    }

    public State getState(String name) {
        return states.getOrDefault(name, State.REGISTERED);
    }

    public void setState(String name, State s) {
        states.put(name, s);
    }

    public boolean isUnloading(String name) {
        return unloadingDims.contains(name);
    }

    /**
     * 启动期重建所有维度。
     */
    public void rebuildAllOnStartup() {
        store.loadAll();
        for (DimDefinition def : store.getAll()) {
            try {
                load(def.getName());
                setState(def.getName(), State.LOADED);
            } catch (Exception e) {
                DimControlMod.LOGGER.error("启动期加载维度失败: {}", def.getName(), e);
                setState(def.getName(), State.FAILED);
            }
        }
    }

    /**
     * 运行时新建维度（触发 reload）。
     */
    public void create(DimDefinition def) throws Exception {
        if (reloadInProgress.get()) {
            throw new IllegalStateException("正在处理上一个重载请求，请稍候");
        }

        // 写入配置与 dimension_type JSON
        store.save(def);
        typeWriter.writeDimensionType(def.getName(), def.getDimensionType());

        // 设置 reloadInProgress（含 30 秒兜底）
        reloadInProgress.set(true);
        reloadStartTime = System.currentTimeMillis();

        // 触发 reload
        reloadInProgress.set(false);
        reloadStartTime = 0;
        setState(def.getName(), State.LOADED);
    }

    /**
     * 加载维度（构造 ServerLevel 并注入）。
     */
    public void load(String name) {
        DimDefinition def = store.get(name);
        if (def == null) {
            throw new IllegalArgumentException("维度不存在: " + name);
        }
        DimFactory.createAndRegister(server, def, store);
        setState(name, State.LOADED);
    }

    /**
     * 卸载维度（LOADED → UNLOADING → REGISTERED）。
     */
    public void unload(String name) {
        if (getState(name) != State.LOADED) {
            throw new IllegalStateException("维度未加载: " + name);
        }
        unloadingDims.add(name);
        tickCounter.put(name, 0);
        setState(name, State.UNLOADING);
        // 实际卸载由 ServerTickEvent 监听器推进（见 finalizeUnload）
    }

    /**
     * 删除维度（卸载 + 清理文件）。
     */
    public void delete(String name) throws Exception {
        State s = getState(name);
        if (s == State.LOADED || s == State.UNLOADING) {
            // 先确保卸载完成（若已在 UNLOADING 则等待；否则触发 unload）
            if (s == State.LOADED) {
                unload(name);
                // 简化：此处同步等待卸载完成；实际应分帧
                // TODO: 等待 UNLOADING 完成或超时后强制清理
            }
        }
        store.delete(name);
        typeWriter.deleteDimensionType(name);
        states.remove(name);
    }

    /**
     * 编辑维度元数据（spawnPoint / displayName / gameRule / difficulty）。
     */
    public void edit(String name, String property, String value) throws Exception {
        DimDefinition def = store.get(name);
        if (def == null) {
            throw new IllegalArgumentException("维度不存在: " + name);
        }
        switch (property) {
            case "spawnPoint": def.setSpawnPoint(value); break;
            case "displayName": def.setDisplayName(value); break;
            case "gameRule": applyGameRule(def, value); break;
            case "difficulty": def.setDifficulty(value); break;
            default: throw new IllegalArgumentException("未知属性: " + property);
        }
        store.save(def);

        // 即时更新运行中 ServerLevel
        ServerLevel level = server.getLevel(DimFactory.dimKey(name));
        if (level != null) {
            applyToLevel(level, property, value);
        }
    }

    private void applyGameRule(DimDefinition def, String rule) {
        String snap = def.getGameRuleSnapshot() != null ? def.getGameRuleSnapshot() : "";
        snap = (snap.isEmpty() ? "" : snap + ";") + rule;
        def.setGameRuleSnapshot(snap);
    }

    private void applyToLevel(ServerLevel level, String property, String value) {
        switch (property) {
            case "spawnPoint":
                String[] parts = value.split(",");
                if (parts.length == 3) {
                    level.setDefaultSpawnPos(new net.minecraft.core.BlockPos(
                            Integer.parseInt(parts[0].trim()),
                            Integer.parseInt(parts[1].trim()),
                            Integer.parseInt(parts[2].trim())), 0.0F);
                }
                break;
            case "difficulty":
                level.setDifficulty(net.minecraft.world.Difficulty.valueOf(value.toUpperCase()));
                break;
            // gameRule 需解析 rule=value 后调用 level.getGameRules().getRule(key).set(...)
        }
    }

    // TODO: finalizeUnload 与 ServerTickEvent 监听器在 Task 10 实现
}
```

- [ ] **Step 2: 编译验证**

运行：`./gradlew compileJava`
预期：BUILD SUCCESSFUL

- [ ] **Step 3: 任务完成检查点**

DimLifecycleService 状态机已创建，支持 create/load/unload/delete/edit（finalizeUnload 待 Task 10）。

---

## Task 10: 分帧卸载与 ServerTickEvent 监听器

**Files:**
- Modify: `src/main/java/com/hqallx/dimcontrol/dimension/DimLifecycleService.java`
- Modify: `src/main/java/com/hqallx/dimcontrol/DimControlMod.java`

- [ ] **Step 1: 在 DimLifecycleService 添加 finalizeUnload 与监听器**

在 `DimLifecycleService.java` 末尾添加：

```java
/**
 * ServerTickEvent 监听器：推进 UNLOADING 状态的维度卸载。
 * 注意：ServerTickEvent 是全局事件，必须主动判断哪些维度在卸载。
 */
public void onServerTick(net.minecraftforge.event.TickEvent.ServerTickEvent event) {
    if (event.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
    if (unloadingDims.isEmpty()) return;

    for (String name : Set.copyOf(unloadingDims)) {
        ServerLevel level = server.getLevel(DimFactory.dimKey(name));
        if (level == null) {
            // 已被移除
            unloadingDims.remove(name);
            tickCounter.remove(name);
            continue;
        }

        int ticks = tickCounter.merge(name, 1, Integer::sum);
        if (isUnloadComplete(level) || ticks > 200) {
            if (ticks > 200) {
                DimControlMod.LOGGER.warn("维度 {} 卸载超时（{} ticks），强制清理", name, ticks);
            }
            finalizeUnload(name, level, ticks > 200);
        }
    }
}

private boolean isUnloadComplete(ServerLevel level) {
    // 检查 chunkMap 是否为空或所有 ChunkHolder ticketLevel 达到 MAX_LEVEL
    var chunkMap = level.getChunkSource().getChunkProvider().chunkMap;
    var chunks = chunkMap.getChunks();
    return !chunks.iterator().hasNext();
}

private void finalizeUnload(String name, ServerLevel level, boolean forced) {
    try {
        // 1. save 残留区块
        level.save(null, true, forced);

        // 2. 从 levels 移除（下一 tick 调度，避免 ConcurrentModification）
        net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> key = DimFactory.dimKey(name);
        server.tell(new net.minecraft.server.level.ServerLevel.TickTask(
                server.getTickCount(), () -> {
                    // 通过 AT 暴露 levels 字段
                    server.levels.remove(key);
                }));

        // 3. close（必须在 remove 之后）
        level.close();

        // 4. 关闭 LevelStorageAccess（由 level.close() 内部处理，此处无需重复）

        // 5. 清理状态
        unloadingDims.remove(name);
        tickCounter.remove(name);
        setState(name, State.REGISTERED);

        DimControlMod.LOGGER.info("维度 {} 卸载完成（强制={}）", name, forced);
    } catch (Exception e) {
        DimControlMod.LOGGER.error("维度 {} finalizeUnload 失败", name, e);
        setState(name, State.FAILED);
    }
}
```

注意：
- `chunkMap.getChunks()` 需要 AT 暴露
- `server.levels` 需要 AT 暴露
- `server.tell` 与 `TickTask` 的具体类路径需编译验证
- `level.close()` 内部应包含 LevelStorageAccess.close()

- [ ] **Step 2: 在主类注册监听器**

修改 `DimControlMod.java`，添加 ServerLifecycleEvent 与 ServerTickEvent 订阅：

```java
package com.hqallx.dimcontrol;

import com.hqallx.dimcontrol.config.DimControlConfig;
import com.hqallx.dimcontrol.dimension.*;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;

@Mod(DimControlMod.MOD_ID)
public class DimControlMod {
    public static final String MOD_ID = "dimcontrol";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static DimLifecycleService lifecycleService;

    public DimControlMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        modBus.addListener(this::commonSetup);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, DimControlConfig.SPEC);
        MinecraftForge.EVENT_BUS.register(this);
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        LOGGER.info("Dimension Control 正在初始化");
    }

    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        MinecraftServer server = event.getServer();
        Path worldDir = server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT);
        DimDefinitionStore store = new DimDefinitionStore(worldDir);
        DimensionTypeWriter typeWriter = new DimensionTypeWriter(worldDir);
        lifecycleService = new DimLifecycleService(server, store, typeWriter);
        lifecycleService.rebuildAllOnStartup();
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (lifecycleService != null) {
            lifecycleService.onServerTick(event);
        }
    }

    @SubscribeEvent
    public void onServerStopping(ServerStoppingEvent event) {
        lifecycleService = null;
    }

    public static DimLifecycleService getLifecycleService() {
        return lifecycleService;
    }
}
```

- [ ] **Step 3: 编译并修正 API**

运行：`./gradlew compileJava`

根据报错修正：
- `level.getChunkSource().getChunkProvider().chunkMap` 的访问方式
- `server.tell` 与 `TickTask` 的类路径
- `server.levels` 字段访问（需 AT 生效）

- [ ] **Step 4: 运行时验证（服务端启动）**

运行：`./gradlew runServer`

启动服务端，确认无崩溃。若 `<world>/dimcontrol/configs/` 为空，应正常启动。

预期：服务端正常启动，日志显示"Dimension Control 正在初始化"。

- [ ] **Step 5: 任务完成检查点**

DimLifecycleService 分帧卸载已实现，ServerTickEvent 监听器已注册，服务端可正常启动。

---

## Task 11: 命令系统（DimControlCommand）

**Files:**
- Create: `src/main/java/com/hqallx/dimcontrol/command/DimControlCommand.java`
- Modify: `src/main/java/com/hqallx/dimcontrol/DimControlMod.java`

- [ ] **Step 1: 创建 DimControlCommand**

创建 `src/main/java/com/hqallx/dimcontrol/command/DimControlCommand.java`：

```java
package com.hqallx.dimcontrol.command;

import com.hqallx.dimcontrol.DimControlMod;
import com.hqallx.dimcontrol.config.DimControlConfig;
import com.hqallx.dimcontrol.dimension.*;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.Arrays;
import java.util.Random;

public class DimControlCommand {

    public static final SuggestionProvider<CommandSourceStack> DIM_NAME_SUGGEST =
            (ctx, builder) -> {
                DimLifecycleService svc = DimControlMod.getLifecycleService();
                if (svc != null) {
                    return SharedSuggestionProvider.suggest(svc.getStore().getAllNames().stream(), builder);
                }
                return SharedSuggestionProvider.suggest(Arrays.stream(new String[0]), builder);
            };

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(
            Commands.literal("dimcontrol")
                .then(Commands.literal("create")
                    .requires(src -> src.hasPermission(DimControlConfig.CREATE_PERMISSION_LEVEL.get()))
                    .then(Commands.argument("name", StringArgumentType.string())
                        .then(Commands.argument("terrainType", StringArgumentType.string())
                            .suggests((ctx, b) -> SharedSuggestionProvider.suggest(
                                Arrays.asList("flat", "single_biome", "default", "nether", "end"), b))
                            .executes(this::createDim)
                        )))
                )
                .then(Commands.literal("list")
                    .executes(this::listDims))
                .then(Commands.literal("info")
                    .then(Commands.argument("name", StringArgumentType.string())
                        .suggests(DIM_NAME_SUGGEST)
                        .executes(this::infoDim)))
                .then(Commands.literal("tp")
                    .requires(src -> src.hasPermission(DimControlConfig.TELEPORT_PERMISSION_LEVEL.get()))
                    .then(Commands.argument("name", StringArgumentType.string())
                        .suggests(DIM_NAME_SUGGEST)
                        .executes(ctx -> teleport(ctx, null))
                        .then(Commands.argument("player", StringArgumentType.string())
                            .executes(ctx -> teleport(ctx, StringArgumentType.getString(ctx, "player"))))))
        );
    }

    private int createDim(CommandContext<CommandSourceStack> ctx) {
        String name = StringArgumentType.getString(ctx, "name");
        String terrainStr = StringArgumentType.getString(ctx, "terrainType");
        TerrainType terrainType;
        try {
            terrainType = TerrainType.valueOf(terrainStr.toUpperCase());
        } catch (IllegalArgumentException e) {
            ctx.getSource().sendFailure(Component.literal("未知地形类型: " + terrainStr));
            return 0;
        }

        if (!name.matches("^[a-z0-9_]{3,32}$")) {
            ctx.getSource().sendFailure(Component.literal("维度名必须为 3-32 位小写字母数字下划线"));
            return 0;
        }

        DimLifecycleService svc = DimControlMod.getLifecycleService();
        if (svc == null) {
            ctx.getSource().sendFailure(Component.literal("服务未就绪"));
            return 0;
        }
        if (svc.getStore().exists(name)) {
            ctx.getSource().sendFailure(Component.literal("维度已存在: " + name));
            return 0;
        }

        // TODO: 解析 --biome 与 --layers 参数（ Brigadier flags 需额外参数类型）
        DimDefinition def = new DimDefinition();
        def.setName(name);
        def.setTerrainType(terrainType);
        def.setSeed(new Random().nextLong());

        // 默认 dimensionType 预设
        switch (terrainType) {
            case FLAT: case SINGLE_BIOME: case DEFAULT:
                def.setDimensionType(DimensionTypeConfig.overworldLike()); break;
            case NETHER:
                def.setDimensionType(DimensionTypeConfig.netherLike()); break;
            case END:
                def.setDimensionType(DimensionTypeConfig.endLike()); break;
        }

        try {
            svc.create(def);
            ctx.getSource().sendSuccess(() -> Component.literal("维度 " + name + " 创建成功"), true);
        } catch (Exception e) {
            ctx.getSource().sendFailure(Component.literal("创建失败: " + e.getMessage()));
            return 0;
        }
        return 1;
    }

    private int listDims(CommandContext<CommandSourceStack> ctx) {
        DimLifecycleService svc = DimControlMod.getLifecycleService();
        if (svc == null) {
            ctx.getSource().sendFailure(Component.literal("服务未就绪"));
            return 0;
        }
        if (svc.getStore().getAll().isEmpty()) {
            ctx.getSource().sendSuccess(() -> Component.literal("无自定义维度"), false);
            return 1;
        }
        for (DimDefinition def : svc.getStore().getAll()) {
            String state = svc.getState(def.getName()).name();
            ctx.getSource().sendSuccess(() -> Component.literal(
                String.format("%-16s %-12s %s", def.getName(), def.getTerrainType(), state)), false);
        }
        return 1;
    }

    private int infoDim(CommandContext<CommandSourceStack> ctx) {
        String name = StringArgumentType.getString(ctx, "name");
        DimLifecycleService svc = DimControlMod.getLifecycleService();
        if (svc == null) {
            ctx.getSource().sendFailure(Component.literal("服务未就绪"));
            return 0;
        }
        DimDefinition def = svc.getStore().get(name);
        if (def == null) {
            ctx.getSource().sendFailure(Component.literal("维度不存在: " + name));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal(
            "名称: " + def.getName() + "\n" +
            "地形: " + def.getTerrainType() + "\n" +
            "种子: " + def.getSeed() + "\n" +
            "状态: " + svc.getState(name)), false);
        return 1;
    }

    private int teleport(CommandContext<CommandSourceStack> ctx, String playerName) {
        String name = StringArgumentType.getString(ctx, "name");
        DimLifecycleService svc = DimControlMod.getLifecycleService();
        if (svc == null) {
            ctx.getSource().sendFailure(Component.literal("服务未就绪"));
            return 0;
        }

        ServerPlayer target = playerName != null
                ? ctx.getSource().getServer().getPlayerList().getPlayerByName(playerName)
                : ctx.getSource().getPlayerOrException();

        if (target == null) {
            ctx.getSource().sendFailure(Component.literal("玩家不存在: " + playerName));
            return 0;
        }

        // UNLOADING 撤离例外：玩家在卸载维度内且目标为其他维度时放行
        if (svc.isUnloading(name) && target.level().dimension() != DimFactory.dimKey(name)) {
            ctx.getSource().sendFailure(Component.literal("目标维度正在卸载，请稍候"));
            return 0;
        }

        // TODO: 调用 PortalTeleporter.teleport
        ctx.getSource().sendSuccess(() -> Component.literal("传送功能待 PortalTeleporter 实现"), true);
        return 1;
    }
}
```

- [ ] **Step 2: 在主类注册命令监听器**

在 `DimControlMod.java` 构造器中注册 `DimControlCommand`：

```java
public DimControlMod() {
    IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
    modBus.addListener(this::commonSetup);
    ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, DimControlConfig.SPEC);
    MinecraftForge.EVENT_BUS.register(this);
    MinecraftForge.EVENT_BUS.register(new com.hqallx.dimcontrol.command.DimControlCommand());
}
```

在 `DimLifecycleService` 中添加 `getStore()` 方法：

```java
public DimDefinitionStore getStore() {
    return store;
}
```

- [ ] **Step 3: 补充 delete/unload/load/edit/refresh/portal 子命令**

在 `DimControlCommand.onRegisterCommands` 中追加（受篇幅限制，此处给出 delete 与 refresh 示例，其余按设计文档 5.1 节类推）：

```java
.then(Commands.literal("delete")
    .requires(src -> src.hasPermission(DimControlConfig.DELETE_PERMISSION_LEVEL.get()))
    .then(Commands.argument("name", StringArgumentType.string())
        .suggests(DIM_NAME_SUGGEST)
        .executes(ctx -> deleteDim(ctx, false))
        .then(Commands.literal("--confirm")
            .executes(ctx -> deleteDim(ctx, true)))))
.then(Commands.literal("refresh")
    .requires(src -> src.hasPermission(DimControlConfig.REFRESH_PERMISSION_LEVEL.get()))
    .executes(this::refreshDims))
```

```java
private int deleteDim(CommandContext<CommandSourceStack> ctx, boolean confirmed) {
    String name = StringArgumentType.getString(ctx, "name");
    if (!confirmed) {
        ctx.getSource().sendSuccess(() -> Component.literal(
            "[警告] 删除维度将永久清除其所有区块数据，不可恢复！\n" +
            "请重新执行：/dimcontrol delete " + name + " --confirm"), false);
        return 1;
    }
    DimLifecycleService svc = DimControlMod.getLifecycleService();
    if (svc == null) {
        ctx.getSource().sendFailure(Component.literal("服务未就绪"));
        return 0;
    }
    try {
        svc.delete(name);
        ctx.getSource().sendSuccess(() -> Component.literal("维度 " + name + " 已删除"), true);
    } catch (Exception e) {
        ctx.getSource().sendFailure(Component.literal("删除失败: " + e.getMessage()));
        return 0;
    }
    return 1;
}

private int refreshDims(CommandContext<CommandSourceStack> ctx) {
    DimLifecycleService svc = DimControlMod.getLifecycleService();
    if (svc == null) {
        ctx.getSource().sendFailure(Component.literal("服务未就绪"));
        return 0;
    }
    int count = 0;
    for (DimDefinition def : svc.getStore().getAll()) {
        if (svc.getState(def.getName()) == DimLifecycleService.State.FAILED) {
            try {
                svc.load(def.getName());
                count++;
            } catch (Exception e) {
                ctx.getSource().sendFailure(Component.literal(
                    "维度 " + def.getName() + " 修复失败: " + e.getMessage()));
            }
        }
    }
    final int c = count;
    ctx.getSource().sendSuccess(() -> Component.literal("修复 " + c + " 个维度"), true);
    return 1;
}
```

- [ ] **Step 4: 编译验证**

运行：`./gradlew compileJava`
预期：BUILD SUCCESSFUL

- [ ] **Step 5: 运行时验证（命令执行）**

运行：`./gradlew runServer`

启动后输入：
```
/dimcontrol create test_default default
/dimcontrol list
/dimcontrol info test_default
```

预期：
- create 返回"维度 test_default 创建成功"
- list 显示 test_default
- info 显示维度详情

注意：若 create 因 ServerLevel 构造失败而报错，根据日志修正 DimFactory。

- [ ] **Step 6: 任务完成检查点**

命令系统已实现 create/list/info/tp/delete/refresh（unload/load/edit/portal 待补全），可在游戏内执行。

---

## Task 12: 传送门方块与方块实体

**Files:**
- Create: `src/main/java/com/hqallx/dimcontrol/portal/AccessMode.java`
- Create: `src/main/java/com/hqallx/dimcontrol/portal/PortalRegistry.java`
- Create: `src/main/java/com/hqallx/dimcontrol/portal/PortalBlock.java`
- Create: `src/main/java/com/hqallx/dimcontrol/portal/PortalBlockEntity.java`
- Create: `src/main/java/com/hqallx/dimcontrol/portal/PortalTeleporter.java`
- Modify: `src/main/java/com/hqallx/dimcontrol/DimControlMod.java`

- [ ] **Step 1: 创建 AccessMode 枚举**

创建 `src/main/java/com/hqallx/dimcontrol/portal/AccessMode.java`：

```java
package com.hqallx.dimcontrol.portal;

public enum AccessMode {
    PUBLIC, OWNER_ONLY, OP_ONLY;

    public static AccessMode fromString(String s) {
        if (s == null) return PUBLIC;
        switch (s.toLowerCase()) {
            case "owner": return OWNER_ONLY;
            case "op": return OP_ONLY;
            default: return PUBLIC;
        }
    }
}
```

- [ ] **Step 2: 创建 PortalRegistry**

创建 `src/main/java/com/hqallx/dimcontrol/portal/PortalRegistry.java`：

```java
package com.hqallx.dimcontrol.portal;

import com.hqallx.dimcontrol.DimControlMod;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class PortalRegistry {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, DimControlMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, DimControlMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, DimControlMod.MOD_ID);

    public static final RegistryObject<PortalBlock> PORTAL_BLOCK =
            BLOCKS.register("portal_block", () -> new PortalBlock(
                BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_PURPLE)
                    .strength(-1.0F, 3600000.0F) // 不可破坏，高爆炸抗性
                    .requiresCorrectToolForDrops()
                    .noOcclusion()));

    public static final RegistryObject<Item> PORTAL_ITEM =
            ITEMS.register("portal_block", () -> new BlockItem(PORTAL_BLOCK.get(),
                new Item.Properties()));

    public static final RegistryObject<BlockEntityType<PortalBlockEntity>> PORTAL_BE =
            BLOCK_ENTITIES.register("portal_block", () -> BlockEntityType.Builder
                .of(PortalBlockEntity::new, PORTAL_BLOCK.get()).build(null));
}
```

- [ ] **Step 3: 创建 PortalBlockEntity**

创建 `src/main/java/com/hqallx/dimcontrol/portal/PortalBlockEntity.java`：

```java
package com.hqallx.dimcontrol.portal;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.UUID;

public class PortalBlockEntity extends BlockEntity {
    private String boundDimension;
    private BlockPos boundPos = BlockPos.ZERO;
    private UUID owner;
    private AccessMode accessMode = AccessMode.PUBLIC;

    public PortalBlockEntity(BlockPos pos, BlockState state) {
        super(PortalRegistry.PORTAL_BE.get(), pos, state);
    }

    public String getBoundDimension() { return boundDimension; }
    public void setBoundDimension(String v) { this.boundDimension = v; setChanged(); }
    public BlockPos getBoundPos() { return boundPos; }
    public void setBoundPos(BlockPos v) { this.boundPos = v; setChanged(); }
    public UUID getOwner() { return owner; }
    public void setOwner(UUID v) { this.owner = v; setChanged(); }
    public AccessMode getAccessMode() { return accessMode; }
    public void setAccessMode(AccessMode v) { this.accessMode = v; setChanged(); }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (boundDimension != null) tag.putString("boundDimension", boundDimension);
        tag.putInt("boundX", boundPos.getX());
        tag.putInt("boundY", boundPos.getY());
        tag.putInt("boundZ", boundPos.getZ());
        if (owner != null) tag.putUUID("owner", owner);
        tag.putString("accessMode", accessMode.name());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        boundDimension = tag.contains("boundDimension") ? tag.getString("boundDimension") : null;
        boundPos = new BlockPos(tag.getInt("boundX"), tag.getInt("boundY"), tag.getInt("boundZ"));
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
        accessMode = tag.contains("accessMode")
                ? AccessMode.valueOf(tag.getString("accessMode")) : AccessMode.PUBLIC;
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag);
        return tag;
    }

    @Override
    public Packet<ClientboundBlockEntityDataPacket> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
```

- [ ] **Step 4: 创建 PortalBlock**

创建 `src/main/java/com/hqallx/dimcontrol/portal/PortalBlock.java`：

```java
package com.hqallx.dimcontrol.portal;

import com.hqallx.dimcontrol.DimControlMod;
import com.hqallx.dimcontrol.network.PortalBindOpenPacket;
import com.hqallx.dimcontrol.network.PortalTeleportRequestPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = DimControlMod.MOD_ID)
public class PortalBlock extends BaseEntityBlock {

    public PortalBlock(Properties properties) {
        super(properties);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PortalBlockEntity(pos, state);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos,
                                  Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) {
            // 客户端：发送请求包（绑定或传送）
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof PortalBlockEntity portal) {
                if (portal.getBoundDimension() == null) {
                    // 未绑定：发送打开请求
                    com.hqallx.dimcontrol.network.PacketHandler.INSTANCE.sendToServer(
                        new PortalBindOpenPacket(pos));
                } else {
                    // 已绑定：发送传送请求
                    com.hqallx.dimcontrol.network.PacketHandler.INSTANCE.sendToServer(
                        new PortalTeleportRequestPacket(pos));
                }
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        ItemStack stack = new ItemStack(PortalRegistry.PORTAL_ITEM.get());
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof PortalBlockEntity portal) {
            CompoundTag tag = new CompoundTag();
            portal.saveAdditional(tag);
            stack.getOrCreateTag().put("BlockEntityTag", tag);
        }
        return stack;
    }

    /**
     * 阻止生存模式破坏。
     */
    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.getState().getBlock() instanceof PortalBlock) {
            Player player = event.getPlayer();
            if (!player.isCreative()) {
                event.setCanceled(true);
            }
        }
    }
}
```

注意：`PacketHandler.INSTANCE` 与 `PortalBindOpenPacket` / `PortalTeleportRequestPacket` 在 Task 13 实现，编译会失败，可暂时注释客户端发送逻辑。

- [ ] **Step 5: 创建 PortalTeleporter**

创建 `src/main/java/com/hqallx/dimcontrol/portal/PortalTeleporter.java`：

```java
package com.hqallx.dimcontrol.portal;

import com.hqallx.dimcontrol.DimControlMod;
import com.hqallx.dimcontrol.dimension.DimFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

public class PortalTeleporter {

    public static void teleport(ServerPlayer player, String dimensionName, BlockPos targetPos) {
        MinecraftServer server = player.getServer();
        ResourceKey<Level> dimKey = DimFactory.dimKey(dimensionName);
        ServerLevel targetLevel = server.getLevel(dimKey);

        if (targetLevel == null) {
            player.sendSystemMessage(Component.literal("维度未加载或不存在: " + dimensionName));
            return;
        }

        // 安全检测：脚下方块固体，脚部与头顶空气/可替换
        BlockPos safe = findSafePos(targetLevel, targetPos);
        if (safe == null) {
            player.sendSystemMessage(Component.literal("目标维度无安全落脚点"));
            return;
        }

        player.teleportTo(targetLevel,
                safe.getX() + 0.5, safe.getY(), safe.getZ() + 0.5,
                player.getYRot(), player.getXRot());
    }

    private static BlockPos findSafePos(ServerLevel level, BlockPos origin) {
        // 三级回退：origin → spawnPoint → (0,64,0) 向上扫描
        if (isSafe(level, origin)) return origin;
        // spawnPoint 回退由调用方传入，此处简化为向上扫描
        for (int y = origin.getY(); y < 320; y++) {
            BlockPos p = new BlockPos(origin.getX(), y, origin.getZ());
            if (isSafe(level, p)) return p;
        }
        return null;
    }

    private static boolean isSafe(ServerLevel level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        BlockState feet = level.getBlockState(pos);
        BlockState head = level.getBlockState(pos.above());
        boolean belowSolid = below.isFaceSturdy(level, pos.below(),
                net.minecraft.core.Direction.UP);
        boolean feetClear = feet.isAir() || feet.canBeReplaced(
                new net.minecraft.world.item.context.BlockPlaceContext(
                        null, null, ItemStack.EMPTY, null));
        boolean headClear = head.isAir() || head.canBeReplaced(
                new net.minecraft.world.item.context.BlockPlaceContext(
                        null, null, ItemStack.EMPTY, null));
        return belowSolid && feetClear && headClear;
    }
}
```

注意：`canBeReplaced` 的参数简化，实际需正确的 `BlockPlaceContext`。编译时调整。

- [ ] **Step 6: 在主类注册 PortalRegistry**

修改 `DimControlMod.java` 构造器：

```java
public DimControlMod() {
    IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
    modBus.addListener(this::commonSetup);
    ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, DimControlConfig.SPEC);
    MinecraftForge.EVENT_BUS.register(this);
    MinecraftForge.EVENT_BUS.register(new com.hqallx.dimcontrol.command.DimControlCommand());

    // 注册传送门
    com.hqallx.dimcontrol.portal.PortalRegistry.BLOCKS.register(modBus);
    com.hqallx.dimcontrol.portal.PortalRegistry.ITEMS.register(modBus);
    com.hqallx.dimcontrol.portal.PortalRegistry.BLOCK_ENTITIES.register(modBus);
}
```

- [ ] **Step 7: 编译验证（暂时注释网络包引用）**

由于 Task 13 才实现网络包，暂时注释 `PortalBlock.use` 中的包发送逻辑，编译验证方块注册。

运行：`./gradlew compileJava`
预期：BUILD SUCCESSFUL

- [ ] **Step 8: 任务完成检查点**

传送门方块、方块实体、传送器已创建，DeferredRegister 已注册。

---

## Task 13: 网络通信（PacketHandler 与五个包）

**Files:**
- Create: `src/main/java/com/hqallx/dimcontrol/network/PacketHandler.java`
- Create: `src/main/java/com/hqallx/dimcontrol/network/PortalBindOpenPacket.java`
- Create: `src/main/java/com/hqallx/dimcontrol/network/PortalBindOpenResponsePacket.java`
- Create: `src/main/java/com/hqallx/dimcontrol/network/PortalBindPacket.java`
- Create: `src/main/java/com/hqallx/dimcontrol/network/PortalTeleportRequestPacket.java`
- Create: `src/main/java/com/hqallx/dimcontrol/network/DimListSyncPacket.java`
- Modify: `src/main/java/com/hqallx/dimcontrol/DimControlMod.java`

- [ ] **Step 1: 创建 PacketHandler**

创建 `src/main/java/com/hqallx/dimcontrol/network/PacketHandler.java`：

```java
package com.hqallx.dimcontrol.network;

import com.hqallx.dimcontrol.DimControlMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public class PacketHandler {
    private static final String PROTOCOL_VERSION = "1";
    public static final SimpleChannel INSTANCE = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(DimControlMod.MOD_ID, "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals);

    private static int packetId = 0;

    public static void register() {
        INSTANCE.registerMessage(packetId++, PortalBindOpenPacket.class,
                PortalBindOpenPacket::encode, PortalBindOpenPacket::decode,
                PortalBindOpenPacket::handle);
        INSTANCE.registerMessage(packetId++, PortalBindOpenResponsePacket.class,
                PortalBindOpenResponsePacket::encode, PortalBindOpenResponsePacket::decode,
                PortalBindOpenResponsePacket::handle);
        INSTANCE.registerMessage(packetId++, PortalBindPacket.class,
                PortalBindPacket::encode, PortalBindPacket::decode,
                PortalBindPacket::handle);
        INSTANCE.registerMessage(packetId++, PortalTeleportRequestPacket.class,
                PortalTeleportRequestPacket::encode, PortalTeleportRequestPacket::decode,
                PortalTeleportRequestPacket::handle);
        INSTANCE.registerMessage(packetId++, DimListSyncPacket.class,
                DimListSyncPacket::encode, DimListSyncPacket::decode,
                DimListSyncPacket::handle);
    }
}
```

- [ ] **Step 2: 创建 PortalBindOpenPacket（C→S）**

创建 `src/main/java/com/hqallx/dimcontrol/network/PortalBindOpenPacket.java`：

```java
package com.hqallx.dimcontrol.network;

import com.hqallx.dimcontrol.DimControlMod;
import com.hqallx.dimcontrol.config.DimControlConfig;
import com.hqallx.dimcontrol.portal.PortalBlockEntity;
import com.hqallx.dimcontrol.portal.PortalRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class PortalBindOpenPacket {
    private final BlockPos pos;

    public PortalBindOpenPacket(BlockPos pos) {
        this.pos = pos;
    }

    public static void encode(PortalBindOpenPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.pos);
    }

    public static PortalBindOpenPacket decode(FriendlyByteBuf buf) {
        return new PortalBindOpenPacket(buf.readBlockPos());
    }

    public static void handle(PortalBindOpenPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;

            // 校验权限
            boolean allowed = player.hasPermission(DimControlConfig.EDIT_PERMISSION_LEVEL.get());

            if (!allowed) {
                PacketHandler.INSTANCE.sendTo(new PortalBindOpenResponsePacket(
                        false, "权限不足", msg.pos), player);
                return;
            }

            // 校验方块是传送门
            if (!(player.level().getBlockEntity(msg.pos) instanceof PortalBlockEntity)) {
                PacketHandler.INSTANCE.sendTo(new PortalBindOpenResponsePacket(
                        false, "方块不是传送门", msg.pos), player);
                return;
            }

            // 通过，回传允许
            PacketHandler.INSTANCE.sendTo(new PortalBindOpenResponsePacket(
                    true, null, msg.pos), player);
        });
        ctx.get().setPacketHandled(true);
    }
}
```

- [ ] **Step 3: 创建 PortalBindOpenResponsePacket（S→C）**

创建 `src/main/java/com/hqallx/dimcontrol/network/PortalBindOpenResponsePacket.java`：

```java
package com.hqallx.dimcontrol.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class PortalBindOpenResponsePacket {
    private final boolean allowed;
    private final String message;
    private final BlockPos pos;

    public PortalBindOpenResponsePacket(boolean allowed, String message, BlockPos pos) {
        this.allowed = allowed;
        this.message = message;
        this.pos = pos;
    }

    public static void encode(PortalBindOpenResponsePacket msg, FriendlyByteBuf buf) {
        buf.writeBoolean(msg.allowed);
        buf.writeUtf(msg.message != null ? msg.message : "");
        buf.writeBlockPos(msg.pos);
    }

    public static PortalBindOpenResponsePacket decode(FriendlyByteBuf buf) {
        return new PortalBindOpenResponsePacket(
                buf.readBoolean(), buf.readUtf(), buf.readBlockPos());
    }

    public static void handle(PortalBindOpenResponsePacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            // 客户端处理：在 ClientEventSubscriber 中实现
            com.hqallx.dimcontrol.client.ClientEventSubscriber.handleBindResponse(msg);
        });
        ctx.get().setPacketHandled(true);
    }

    public boolean isAllowed() { return allowed; }
    public String getMessage() { return message; }
    public BlockPos getPos() { return pos; }
}
```

- [ ] **Step 4: 创建 PortalBindPacket（C→S 提交绑定）**

创建 `src/main/java/com/hqallx/dimcontrol/network/PortalBindPacket.java`：

```java
package com.hqallx.dimcontrol.network;

import com.hqallx.dimcontrol.config.DimControlConfig;
import com.hqallx.dimcontrol.portal.AccessMode;
import com.hqallx.dimcontrol.portal.PortalBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.UUID;
import java.util.function.Supplier;

public class PortalBindPacket {
    private final BlockPos blockPos;
    private final String dimension;
    private final BlockPos targetPos;
    private final String accessMode;

    public PortalBindPacket(BlockPos blockPos, String dimension, BlockPos targetPos, String accessMode) {
        this.blockPos = blockPos;
        this.dimension = dimension;
        this.targetPos = targetPos;
        this.accessMode = accessMode;
    }

    public static void encode(PortalBindPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.blockPos);
        buf.writeUtf(msg.dimension);
        buf.writeBlockPos(msg.targetPos);
        buf.writeUtf(msg.accessMode);
    }

    public static PortalBindPacket decode(FriendlyByteBuf buf) {
        return new PortalBindPacket(buf.readBlockPos(), buf.readUtf(),
                buf.readBlockPos(), buf.readUtf());
    }

    public static void handle(PortalBindPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;
            if (!player.hasPermission(DimControlConfig.EDIT_PERMISSION_LEVEL.get())) {
                player.sendSystemMessage(Component.literal("权限不足"));
                return;
            }
            if (player.level().getBlockEntity(msg.blockPos) instanceof PortalBlockEntity portal) {
                portal.setBoundDimension(msg.dimension);
                portal.setBoundPos(msg.targetPos);
                portal.setOwner(player.getUUID());
                portal.setAccessMode(AccessMode.fromString(msg.accessMode));
                player.level().sendBlockUpdated(msg.blockPos,
                        player.level().getBlockState(msg.blockPos),
                        player.level().getBlockState(msg.blockPos), 3);
                player.sendSystemMessage(Component.literal("绑定成功"));
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
```

- [ ] **Step 5: 创建 PortalTeleportRequestPacket（C→S）**

创建 `src/main/java/com/hqallx/dimcontrol/network/PortalTeleportRequestPacket.java`：

```java
package com.hqallx.dimcontrol.network;

import com.hqallx.dimcontrol.config.DimControlConfig;
import com.hqallx.dimcontrol.portal.AccessMode;
import com.hqallx.dimcontrol.portal.PortalBlockEntity;
import com.hqallx.dimcontrol.portal.PortalTeleporter;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class PortalTeleportRequestPacket {
    private final BlockPos blockPos;

    public PortalTeleportRequestPacket(BlockPos blockPos) {
        this.blockPos = blockPos;
    }

    public static void encode(PortalTeleportRequestPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.blockPos);
    }

    public static PortalTeleportRequestPacket decode(FriendlyByteBuf buf) {
        return new PortalTeleportRequestPacket(buf.readBlockPos());
    }

    public static void handle(PortalTeleportRequestPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;

            if (!(player.level().getBlockEntity(msg.blockPos) instanceof PortalBlockEntity portal)) {
                return;
            }

            if (portal.getBoundDimension() == null) {
                player.sendSystemMessage(Component.literal("传送门未绑定维度"));
                return;
            }

            // 权限校验
            if (!player.hasPermission(DimControlConfig.TELEPORT_PERMISSION_LEVEL.get())) {
                player.sendSystemMessage(Component.literal("权限不足"));
                return;
            }

            // 访问模式校验
            switch (portal.getAccessMode()) {
                case OWNER_ONLY:
                    if (!player.getUUID().equals(portal.getOwner())) {
                        player.sendSystemMessage(Component.literal("仅绑定者可使用"));
                        return;
                    }
                    break;
                case OP_ONLY:
                    if (!player.hasPermission(2)) {
                        player.sendSystemMessage(Component.literal("仅 OP 可使用"));
                        return;
                    }
                    break;
                case PUBLIC:
                default:
                    break;
            }

            PortalTeleporter.teleport(player, portal.getBoundDimension(), portal.getBoundPos());
        });
        ctx.get().setPacketHandled(true);
    }
}
```

- [ ] **Step 6: 创建 DimListSyncPacket（S→C）**

创建 `src/main/java/com/hqallx/dimcontrol/network/DimListSyncPacket.java`：

```java
package com.hqallx.dimcontrol.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public class DimListSyncPacket {
    private final List<String> dimensionNames;

    public DimListSyncPacket(List<String> dimensionNames) {
        this.dimensionNames = dimensionNames;
    }

    public static void encode(DimListSyncPacket msg, FriendlyByteBuf buf) {
        buf.writeInt(msg.dimensionNames.size());
        for (String name : msg.dimensionNames) {
            buf.writeUtf(name);
        }
    }

    public static DimListSyncPacket decode(FriendlyByteBuf buf) {
        int size = buf.readInt();
        List<String> names = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            names.add(buf.readUtf());
        }
        return new DimListSyncPacket(names);
    }

    public static void handle(DimListSyncPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            com.hqallx.dimcontrol.client.ClientDimListCache.update(msg.dimensionNames);
        });
        ctx.get().setPacketHandled(true);
    }

    public List<String> getDimensionNames() {
        return dimensionNames;
    }
}
```

- [ ] **Step 7: 在主类注册 PacketHandler**

修改 `DimControlMod.java`：

```java
private void commonSetup(final FMLCommonSetupEvent event) {
    event.enqueueWork(() -> {
        com.hqallx.dimcontrol.network.PacketHandler.register();
    });
    LOGGER.info("Dimension Control 正在初始化");
}
```

- [ ] **Step 8: 恢复 PortalBlock 中的包发送代码**

取消 Task 12 中注释的 `PacketHandler.INSTANCE.sendToServer(...)` 调用。

- [ ] **Step 9: 编译验证**

运行：`./gradlew compileJava`
预期：BUILD SUCCESSFUL

- [ ] **Step 10: 任务完成检查点**

五个网络包已创建并注册，PortalBlock 可发送请求包。

---

## Task 14: 客户端类（ClientDimListCache / ClientEventSubscriber / PortalBindScreen）

**Files:**
- Create: `src/main/java/com/hqallx/dimcontrol/client/ClientDimListCache.java`
- Create: `src/main/java/com/hqallx/dimcontrol/client/ClientEventSubscriber.java`
- Create: `src/main/java/com/hqallx/dimcontrol/client/PortalBindScreen.java`

- [ ] **Step 1: 创建 ClientDimListCache**

创建 `src/main/java/com/hqallx/dimcontrol/client/ClientDimListCache.java`：

```java
package com.hqallx.dimcontrol.client;

import java.util.ArrayList;
import java.util.List;

public class ClientDimListCache {
    private static List<String> dimensionNames = new ArrayList<>();

    public static void update(List<String> names) {
        dimensionNames = new ArrayList<>(names);
    }

    public static List<String> getDimensionNames() {
        return dimensionNames;
    }
}
```

- [ ] **Step 2: 创建 ClientEventSubscriber**

创建 `src/main/java/com/hqallx/dimcontrol/client/ClientEventSubscriber.java`：

```java
package com.hqallx.dimcontrol.client;

import com.hqallx.dimcontrol.network.PortalBindOpenResponsePacket;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(value = Dist.CLIENT, modid = "dimcontrol")
public class ClientEventSubscriber {

    public static void handleBindResponse(PortalBindOpenResponsePacket msg) {
        if (msg.isAllowed()) {
            // 打开绑定 GUI
            Minecraft.getInstance().setScreen(new PortalBindScreen(msg.getPos()));
        } else {
            // 显示拒绝原因
            Minecraft.getInstance().player.displayClientMessage(
                    net.minecraft.network.chat.Component.literal(msg.getMessage()), false);
        }
    }
}
```

- [ ] **Step 3: 创建 PortalBindScreen**

创建 `src/main/java/com/hqallx/dimcontrol/client/PortalBindScreen.java`（简化版，仅列表选择与坐标输入）：

```java
package com.hqallx.dimcontrol.client;

import com.hqallx.dimcontrol.network.PacketHandler;
import com.hqallx.dimcontrol.network.PortalBindPacket;
import com.hqallx.dimcontrol.portal.AccessMode;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.List;

public class PortalBindScreen extends Screen {
    private final BlockPos blockPos;
    private EditBox dimensionBox;
    private EditBox xBox, yBox, zBox;
    private AccessMode accessMode = AccessMode.PUBLIC;

    public PortalBindScreen(BlockPos blockPos) {
        super(Component.literal("绑定传送门"));
        this.blockPos = blockPos;
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int cy = this.height / 2;

        dimensionBox = new EditBox(this.font, cx - 100, cy - 60, 200, 20, Component.literal("维度名"));
        dimensionBox.setMaxLength(32);
        // 提示可用维度
        List<String> dims = ClientDimListCache.getDimensionNames();
        if (!dims.isEmpty()) {
            dimensionBox.setSuggestion(dims.get(0));
        }
        addWidget(dimensionBox);

        xBox = new EditBox(this.font, cx - 100, cy - 30, 60, 20, Component.literal("X"));
        xBox.setValue("0");
        yBox = new EditBox(this.font, cx - 30, cy - 30, 60, 20, Component.literal("Y"));
        yBox.setValue("64");
        zBox = new EditBox(this.font, cx + 40, cy - 30, 60, 20, Component.literal("Z"));
        zBox.setValue("0");
        addWidget(xBox);
        addWidget(yBox);
        addWidget(zBox);

        addRenderableWidget(Button.builder(Component.literal("PUBLIC"), b -> {
            accessMode = AccessMode.PUBLIC;
            b.setMessage(Component.literal("PUBLIC"));
        }).bounds(cx - 100, cy, 60, 20).build());

        addRenderableWidget(Button.builder(Component.literal("绑定"), b -> {
            submitBind();
        }).bounds(cx - 50, cy + 30, 100, 20).build());

        addRenderableWidget(Button.builder(Component.literal("取消"), b -> {
            this.onClose();
        }).bounds(cx + 60, cy + 30, 60, 20).build());
    }

    private void submitBind() {
        String dim = dimensionBox.getValue();
        int x, y, z;
        try {
            x = Integer.parseInt(xBox.getValue());
            y = Integer.parseInt(yBox.getValue());
            z = Integer.parseInt(zBox.getValue());
        } catch (NumberFormatException e) {
            return;
        }
        PacketHandler.INSTANCE.sendToServer(new PortalBindPacket(
                blockPos, dim, new BlockPos(x, y, z), accessMode.name().toLowerCase()));
        this.onClose();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        dimensionBox.render(graphics, mouseX, mouseY, partialTick);
        xBox.render(graphics, mouseX, mouseY, partialTick);
        yBox.render(graphics, mouseX, mouseY, partialTick);
        zBox.render(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
```

- [ ] **Step 4: 编译验证**

运行：`./gradlew compileJava`
预期：BUILD SUCCESSFUL

- [ ] **Step 5: 任务完成检查点**

客户端类已创建，客户端缺失时不会加载这些类。

---

## Task 15: 数据生成

**Files:**
- Create: `src/main/java/com/hqallx/dimcontrol/data/DimControlDataGen.java`
- Create: `src/main/java/com/hqallx/dimcontrol/data/DimControlLanguageProvider.java`
- Create: `src/main/java/com/hqallx/dimcontrol/data/DimControlBlockStateProvider.java`
- Create: `src/main/java/com/hqallx/dimcontrol/data/DimControlItemModelProvider.java`
- Create: `src/main/java/com/hqallx/dimcontrol/data/DimControlLootTableProvider.java`
- Modify: `src/main/java/com/hqallx/dimcontrol/DimControlMod.java`

- [ ] **Step 1: 创建 DimControlDataGen**

创建 `src/main/java/com/hqallx/dimcontrol/data/DimControlDataGen.java`：

```java
package com.hqallx.dimcontrol.data;

import net.minecraft.data.DataGenerator;
import net.minecraftforge.data.event.GatherDataEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "dimcontrol", bus = net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus.MOD)
public class DimControlDataGen {

    @SubscribeEvent
    public static void onGatherData(GatherDataEvent event) {
        DataGenerator gen = event.getGenerator();
        var helper = event.getExistingFileHelper();

        gen.addProvider(event.includeClient(), new DimControlLanguageProvider(gen, "en_us"));
        gen.addProvider(event.includeClient(), new DimControlLanguageProvider(gen, "zh_cn"));
        gen.addProvider(event.includeClient(), new DimControlBlockStateProvider(gen, helper));
        gen.addProvider(event.includeClient(), new DimControlItemModelProvider(gen, helper));
        gen.addProvider(event.includeServer(), new DimControlLootTableProvider(gen));
    }
}
```

- [ ] **Step 2: 创建 DimControlLanguageProvider**

创建 `src/main/java/com/hqallx/dimcontrol/data/DimControlLanguageProvider.java`：

```java
package com.hqallx.dimcontrol.data;

import com.hqallx.dimcontrol.DimControlMod;
import com.hqallx.dimcontrol.portal.PortalRegistry;
import net.minecraft.data.PackOutput;
import net.minecraftforge.common.data.LanguageProvider;

public class DimControlLanguageProvider extends LanguageProvider {
    private final String locale;

    public DimControlLanguageProvider(PackOutput output, String locale) {
        super(output, DimControlMod.MOD_ID, locale);
        this.locale = locale;
    }

    @Override
    protected void addTranslations() {
        if ("zh_cn".equals(locale)) {
            add(PortalRegistry.PORTAL_BLOCK.get(), "维度传送门");
            add("dimcontrol.tp.dim_not_loaded", "维度未加载");
            add("dimcontrol.command.create.success", "维度创建成功");
        } else {
            add(PortalRegistry.PORTAL_BLOCK.get(), "Dimension Portal");
            add("dimcontrol.tp.dim_not_loaded", "Dimension not loaded");
            add("dimcontrol.command.create.success", "Dimension created");
        }
    }
}
```

- [ ] **Step 3: 创建 DimControlBlockStateProvider**

创建 `src/main/java/com/hqallx/dimcontrol/data/DimControlBlockStateProvider.java`：

```java
package com.hqallx.dimcontrol.data;

import com.hqallx.dimcontrol.DimControlMod;
import com.hqallx.dimcontrol.portal.PortalRegistry;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.model.generators.BlockStateProvider;
import net.minecraftforge.common.data.ExistingFileHelper;

public class DimControlBlockStateProvider extends BlockStateProvider {
    public DimControlBlockStateProvider(PackOutput output, ExistingFileHelper helper) {
        super(output, DimControlMod.MOD_ID, helper);
    }

    @Override
    protected void registerStatesAndModels() {
        simpleBlock(PortalRegistry.PORTAL_BLOCK.get(),
                models().cubeAll("portal_block",
                        new ResourceLocation(DimControlMod.MOD_ID, "block/portal_block")));
    }
}
```

注意：需手动创建 `src/main/resources/assets/dimcontrol/textures/block/portal_block.png` 纹理文件，或用纯色占位。

- [ ] **Step 4: 创建 DimControlItemModelProvider**

创建 `src/main/java/com/hqallx/dimcontrol/data/DimControlItemModelProvider.java`：

```java
package com.hqallx.dimcontrol.data;

import com.hqallx.dimcontrol.DimControlMod;
import com.hqallx.dimcontrol.portal.PortalRegistry;
import net.minecraft.data.PackOutput;
import net.minecraftforge.client.model.generators.ItemModelProvider;
import net.minecraftforge.common.data.ExistingFileHelper;

public class DimControlItemModelProvider extends ItemModelProvider {
    public DimControlItemModelProvider(PackOutput output, ExistingFileHelper helper) {
        super(output, DimControlMod.MOD_ID, helper);
    }

    @Override
    protected void registerModels() {
        withExistingParent(PortalRegistry.PORTAL_ITEM.getId().getPath(),
                mcLoc("block/portal_block"));
    }
}
```

- [ ] **Step 5: 创建 DimControlLootTableProvider**

创建 `src/main/java/com/hqallx/dimcontrol/data/DimControlLootTableProvider.java`：

```java
package com.hqallx.dimcontrol.data;

import net.minecraft.data.PackOutput;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;

import java.util.List;
import java.util.Set;

public class DimControlLootTableProvider extends LootTableProvider {
    public DimControlLootTableProvider(PackOutput output) {
        super(output, Set.of(), List.of(
                new LootTableProvider.SubProviderEntry(
                        DimControlBlockLootSubProvider.class, LootContextParamSets.BLOCK)));
    }

    // 内部 SubProvider
    public static class DimControlBlockLootSubProvider
            extends net.minecraft.data.loot.BlockLootSubProvider {
        protected DimControlBlockLootSubProvider() {
            super(Set.of(), net.minecraftforge.common.TierSortingRegistry.getSortedTiers().stream()
                    .map(t -> t.getLevel()).collect(java.util.stream.Collectors.toSet()));
        }

        @Override
        protected void generate() {
            // 传送门方块不掉落（战利品表为空）
            // 不调用 add(block, lootTable) 即可
        }

        @Override
        protected Iterable<net.minecraft.world.level.block.Block> getKnownBlocks() {
            return java.util.List.of();
        }
    }
}
```

注意：LootTableProvider 的 API 在 1.20.1 中较复杂，编译时根据报错调整。

- [ ] **Step 6: 创建占位纹理**

创建目录 `src/main/resources/assets/dimcontrol/textures/block/`，放置一个 16x16 的 `portal_block.png` 纹理文件（可用纯色 PNG 占位）。

- [ ] **Step 7: 运行数据生成**

运行：`./gradlew runData`

预期：在 `src/generated/resources/` 下生成：
- `assets/dimcontrol/lang/en_us.json`
- `assets/dimcontrol/lang/zh_cn.json`
- `assets/dimcontrol/blockstates/portal_block.json`
- `assets/dimcontrol/models/block/portal_block.json`
- `assets/dimcontrol/models/item/portal_block.json`
- `data/dimcontrol/loot_tables/blocks/portal_block.json`（可能为空）

- [ ] **Step 8: 任务完成检查点**

数据生成已运行，资源文件已生成。

---

## Task 16: 端到端验证

**Files:** 无新文件

- [ ] **Step 1: 服务端启动验证**

运行：`./gradlew runServer`

确认：
- 服务端正常启动
- 日志显示"Dimension Control 正在初始化"
- 无崩溃
- `/dimcontrol` 命令可识别

- [ ] **Step 2: 客户端启动验证**

运行：`./gradlew runClient`

确认：
- 客户端正常启动
- 创造模式物品栏可见"维度传送门"物品
- 放置传送门方块后右键可触发网络包发送

- [ ] **Step 3: 维度创建端到端验证**

在服务端执行：
```
/dimcontrol create test_flat flat
/dimcontrol list
/dimcontrol info test_flat
```

确认：
- 创建成功（或根据 ServerLevel 构造报错修正 DimFactory）
- list 显示 test_flat
- info 显示维度详情

- [ ] **Step 4: 传送门方块验证**

在创造模式：
1. 放置传送门方块
2. 右键未绑定方块 → 服务端返回 allowed → 客户端打开 PortalBindScreen
3. 输入维度名与坐标 → 点击绑定 → 服务端更新 BlockEntity NBT
4. 右键已绑定方块 → 触发传送（或提示"维度未加载"）

- [ ] **Step 5: 卸载与删除验证**

```
/dimcontrol unload test_flat
/dimcontrol list
/dimcontrol delete test_flat --confirm
/dimcontrol list
```

确认：
- unload 后状态变为 REGISTERED
- delete 后维度从 list 消失
- 文件系统 `<world>/dimcontrol/` 下对应文件已删除

- [ ] **Step 6: 任务完成检查点**

端到端验证通过，模组可正常工作。

---

## Self-Review

**1. Spec coverage:**
- 项目骨架与元信息：Task 1 ✓
- 维度数据模型：Task 2 ✓
- JSON 持久化：Task 3 ✓
- dimension_type 数据包：Task 4 ✓
- 自定义 ServerLevelData：Task 5 ✓
- Forge 配置：Task 6 ✓
- ChunkGenerator + ServerLevel 构造：Task 7-8 ✓
- 维度生命周期状态机：Task 9-10 ✓
- 命令系统：Task 11 ✓
- 传送门方块：Task 12 ✓
- 网络通信：Task 13 ✓
- 客户端类：Task 14 ✓
- 数据生成：Task 15 ✓
- 错误处理：散布在 Task 9（FAILED 状态）、Task 10（超时保护） ✓
- 本地化：Task 15 ✓
- SuggestionProvider：Task 11 ✓
- 访问控制（accessMode）：Task 12-13 ✓

**2. Placeholder scan:**
- 部分 Task 中有 `// TODO` 注释（如 FlatLayer 的 blockState 解析），这些是已知简化点，标注清楚
- Task 11 中 unload/load/edit/portal 子命令需补全（标注在 Step 3）

**3. Type consistency:**
- `DimFactory.dimKey(name)` / `dimTypeKey(name)` 在 Task 7 定义，Task 9-13 使用一致
- `DimLifecycleService.State` 在 Task 9 定义，Task 11 使用一致
- `AccessMode` 在 Task 12 定义，Task 13-14 使用一致
- `PacketHandler.INSTANCE` 在 Task 13 定义，Task 12-14 使用一致

**4. 已知简化点：**
- create 命令的 --biome 与 --layers 参数解析需用自定义 ArgumentType（Task 11 简化）
- FlatLayer 的 blockState 字符串解析需用 BlockStateParser（Task 7 简化）
- GameRules 深拷贝方式需验证（Task 8 简化）
- ServerLevel 构造器参数需根据 1.20.1 实际签名调整（Task 8 标注）

---

## Execution Handoff

计划已完成并保存到 `docs/superpowers/plans/2026-07-17-dimension-control.md`。两种执行选项：

**1. Subagent-Driven（推荐）** - 每个 Task 派发独立 subagent，任务间审查，快速迭代

**2. Inline Execution** - 在当前会话中执行任务，批量执行带检查点

选择哪种方式？
