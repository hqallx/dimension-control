package com.hqallx.dimcontrol.dimension;

import com.hqallx.dimcontrol.DimControlMod;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.progress.ChunkProgressListener;
import net.minecraft.util.thread.BlockableEventLoop;
import net.minecraft.world.Difficulty;
import net.minecraft.world.RandomSequences;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.CustomSpawner;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList;
import net.minecraft.world.level.biome.TheEndBiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.flat.FlatLayerInfo;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.storage.LevelStorageSource;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * 构造 ChunkGenerator + BiomeSource + ServerLevel 的工厂类。
 * 所有 API 调用基于 1.20.1 Forge 47.4.21 parchment mappings。
 */
public class DimFactory {

    /**
     * 构造维度 ResourceKey（命名空间 dimcontrol）。
     */
    public static ResourceKey<Level> dimKey(String name) {
        return ResourceKey.create(Registries.DIMENSION,
                new ResourceLocation(DimControlMod.MOD_ID, name));
    }

    /**
     * 构造 dimension_type ResourceKey（后缀 _type）。
     */
    public static ResourceKey<DimensionType> dimTypeKey(String name) {
        return ResourceKey.create(Registries.DIMENSION_TYPE,
                new ResourceLocation(DimControlMod.MOD_ID, name + "_type"));
    }

    /**
     * 根据 TerrainType 构造对应的 ChunkGenerator + BiomeSource。
     */
    public static ChunkGenerator createChunkGenerator(MinecraftServer server, DimDefinition def) {
        RegistryAccess access = server.registryAccess();
        switch (def.getTerrainType()) {
            case FLAT:         return createFlat(access, def);
            case SINGLE_BIOME: return createSingleBiome(access, def);
            case DEFAULT:      return createDefault(access);
            case NETHER:       return createNether(access);
            case END:          return createEnd(access);
            default: throw new IllegalArgumentException("未知地形类型: " + def.getTerrainType());
        }
    }

    /**
     * FLAT：FlatLevelSource + FlatLevelGeneratorSettings（自定义层 + 单一 biome）。
     * 简化：FlatLayerInfo 仅接受 Block，不支持属性语法，使用方块默认状态。
     * TODO: 支持 blockState 完整属性语法（需绕过 FlatLayerInfo 直接构造 layers）。
     */
    private static ChunkGenerator createFlat(RegistryAccess access, DimDefinition def) {
        // 1.20.1 中 Registry<T> 不继承 HolderGetter<T>，
        // 但 RegistryAccess extends HolderLookup.Provider，可用 lookupOrThrow 拿到
        // RegistryLookup<T>（间接实现 HolderGetter<T>）。
        HolderGetter<Biome> biomeGetter = access.lookupOrThrow(Registries.BIOME);
        HolderGetter<StructureSet> structGetter = access.lookupOrThrow(Registries.STRUCTURE_SET);
        HolderGetter<PlacedFeature> featGetter = access.lookupOrThrow(Registries.PLACED_FEATURE);
        Registry<net.minecraft.world.level.block.Block> blockReg =
                access.registryOrThrow(Registries.BLOCK);

        // 默认 settings（含原版默认层与 lakes）
        FlatLevelGeneratorSettings settings = FlatLevelGeneratorSettings.getDefault(
                biomeGetter, structGetter, featGetter);

        // 解析 biome（缺省 plains）。HolderGetter.getOrThrow 返回 Holder.Reference<Biome>，
        // 其实现 Holder<Biome>，可直接赋值。
        String biomeId = (def.getBiomeId() != null && !def.getBiomeId().isEmpty())
                ? def.getBiomeId() : "minecraft:plains";
        Holder<Biome> biomeHolder = biomeGetter.getOrThrow(
                ResourceKey.create(Registries.BIOME, new ResourceLocation(biomeId)));

        // 解析层：仅取 block 命名空间部分，用默认 BlockState（不支持 [属性]）
        List<FlatLayerInfo> layers = new ArrayList<>();
        for (FlatLayer fl : def.getFlatLayers()) {
            String state = fl.getBlockState();
            if (state == null || state.isEmpty()) continue;
            try {
                String id = state.split("\\[", 2)[0];
                ResourceLocation rl = new ResourceLocation(id);
                net.minecraft.world.level.block.Block block = blockReg.get(rl);
                if (block != null) {
                    layers.add(new FlatLayerInfo(fl.getHeight(), block));
                } else {
                    DimControlMod.LOGGER.warn("跳过超平坦层（方块未注册）: {}", state);
                }
            } catch (Exception e) {
                DimControlMod.LOGGER.warn("跳过无法解析的超平坦层: {}", state, e);
            }
        }

        // withBiomeAndLayers 创建新实例（替换默认层与 biome）
        FlatLevelGeneratorSettings custom = settings.withBiomeAndLayers(
                layers, Optional.empty(), biomeHolder);
        return new FlatLevelSource(custom);
    }

    /**
     * SINGLE_BIOME：NoiseBasedChunkGenerator + FixedBiomeSource + overworld noise。
     */
    private static ChunkGenerator createSingleBiome(RegistryAccess access, DimDefinition def) {
        if (def.getBiomeId() == null || def.getBiomeId().isEmpty()) {
            throw new IllegalArgumentException("SINGLE_BIOME 需要指定 biomeId");
        }
        Registry<Biome> biomeReg = access.registryOrThrow(Registries.BIOME);
        Holder<Biome> biomeHolder = biomeReg.getHolderOrThrow(
                ResourceKey.create(Registries.BIOME, new ResourceLocation(def.getBiomeId())));
        BiomeSource biomeSource = new FixedBiomeSource(biomeHolder);
        Holder<NoiseGeneratorSettings> noiseSettings = access.registryOrThrow(Registries.NOISE_SETTINGS)
                .getHolderOrThrow(NoiseGeneratorSettings.OVERWORLD);
        return new NoiseBasedChunkGenerator(biomeSource, noiseSettings);
    }

    /**
     * DEFAULT：NoiseBasedChunkGenerator + MultiNoiseBiomeSource(OVERWORLD preset) + overworld noise。
     * 1.20.1 中 MultiNoiseBiomeSource 无 createVanilla 方法，需通过 MultiNoiseBiomeSourceParameterList 创建。
     */
    private static ChunkGenerator createDefault(RegistryAccess access) {
        HolderGetter<Biome> biomeGetter = access.lookupOrThrow(Registries.BIOME);
        MultiNoiseBiomeSourceParameterList paramList = new MultiNoiseBiomeSourceParameterList(
                MultiNoiseBiomeSourceParameterList.Preset.OVERWORLD, biomeGetter);
        BiomeSource biomeSource = MultiNoiseBiomeSource.createFromPreset(Holder.direct(paramList));
        Holder<NoiseGeneratorSettings> noiseSettings = access.registryOrThrow(Registries.NOISE_SETTINGS)
                .getHolderOrThrow(NoiseGeneratorSettings.OVERWORLD);
        return new NoiseBasedChunkGenerator(biomeSource, noiseSettings);
    }

    /**
     * NETHER：NoiseBasedChunkGenerator + MultiNoiseBiomeSource(NETHER preset) + nether noise。
     */
    private static ChunkGenerator createNether(RegistryAccess access) {
        HolderGetter<Biome> biomeGetter = access.lookupOrThrow(Registries.BIOME);
        MultiNoiseBiomeSourceParameterList paramList = new MultiNoiseBiomeSourceParameterList(
                MultiNoiseBiomeSourceParameterList.Preset.NETHER, biomeGetter);
        BiomeSource biomeSource = MultiNoiseBiomeSource.createFromPreset(Holder.direct(paramList));
        Holder<NoiseGeneratorSettings> noiseSettings = access.registryOrThrow(Registries.NOISE_SETTINGS)
                .getHolderOrThrow(NoiseGeneratorSettings.NETHER);
        return new NoiseBasedChunkGenerator(biomeSource, noiseSettings);
    }

    /**
     * END：NoiseBasedChunkGenerator + TheEndBiomeSource + end noise。
     * 1.20.1 中 TheEndBiomeSource 构造器私有，使用 create(HolderGetter<Biome>) 静态工厂。
     */
    private static ChunkGenerator createEnd(RegistryAccess access) {
        HolderGetter<Biome> biomeGetter = access.lookupOrThrow(Registries.BIOME);
        BiomeSource biomeSource = TheEndBiomeSource.create(biomeGetter);
        Holder<NoiseGeneratorSettings> noiseSettings = access.registryOrThrow(Registries.NOISE_SETTINGS)
                .getHolderOrThrow(NoiseGeneratorSettings.END);
        return new NoiseBasedChunkGenerator(biomeSource, noiseSettings);
    }

    /**
     * 构造 ServerLevel 并注入 MinecraftServer.levels。
     *
     * 1.20.1 ServerLevel 构造器签名：
     *   ServerLevel(MinecraftServer, Executor, LevelStorageAccess, ServerLevelData,
     *               ResourceKey<Level>, LevelStem, ChunkProgressListener,
     *               boolean debugWorld, long seed,
     *               List<CustomSpawner> customSpawners,
     *               boolean tickTime, RandomSequences)
     *
     * MinecraftServer 继承自 BlockableEventLoop，后者实现 java.util.concurrent.Executor，
     * 故可直接将 server 作为 Executor 参数传入。
     */
    public static ServerLevel createAndRegister(MinecraftServer server, DimDefinition def,
                                                 DimDefinitionStore store) {
        ResourceKey<Level> dimKey = dimKey(def.getName());
        RegistryAccess access = server.registryAccess();

        // 1. 查询 dimension_type Holder（需 reload 后已注册到动态注册表）
        Holder<DimensionType> dimTypeHolder = access.registryOrThrow(Registries.DIMENSION_TYPE)
                .getHolderOrThrow(dimTypeKey(def.getName()));

        // 2. 构造 ChunkGenerator
        ChunkGenerator chunkGenerator = createChunkGenerator(server, def);

        // 3. 构造 LevelStem（record 类，构造器：Holder<DimensionType>, ChunkGenerator）
        LevelStem stem = new LevelStem(dimTypeHolder, chunkGenerator);

        // 4. 构造 DimLevelData（深拷贝主世界 GameRules，避免污染）
        GameRules gameRules = server.getGameRules().copy();
        Difficulty difficulty = parseDifficulty(def.getDifficulty(), server.overworld().getDifficulty());
        DimLevelData levelData = new DimLevelData(def.getSeed(), gameRules, difficulty);
        levelData.setSpawnFromDefinition(def.getSpawnPoint());
        // TODO: 若 def.getGameRuleSnapshot() 非空，按 "rule1=val1;rule2=val2" 应用到 gameRules

        // 5. 构造 LevelStorageAccess（存档路径：<world>/dimcontrol/<name>/）
        //    LevelStorageSource.createDefault 是 public 静态方法，createAccess(String) 是 public。
        LevelStorageSource source = LevelStorageSource.createDefault(
                store.getWorldDir().resolve("dimcontrol"));
        LevelStorageSource.LevelStorageAccess storageAccess;
        try {
            storageAccess = source.createAccess(def.getName());
        } catch (IOException e) {
            throw new RuntimeException("无法创建维度存储目录: " + def.getName(), e);
        }

        // 6. ChunkProgressListener 空实现（自定义维度不参与原版进度条）
        ChunkProgressListener progressListener = new ChunkProgressListener() {
            @Override public void updateSpawnPos(ChunkPos pos) {}
            @Override public void onStatusChange(ChunkPos pos, ChunkStatus status) {}
            @Override public void start() {}
            @Override public void stop() {}
        };

        // 7. RandomSequences（用维度种子初始化）
        RandomSequences randomSequences = new RandomSequences(def.getSeed());

        // 8. 构造 ServerLevel（server 本身作为 Executor，由 BlockableEventLoop 提供）
        ServerLevel level = new ServerLevel(
                server,
                server,                 // Executor（BlockableEventLoop implements Executor）
                storageAccess,
                levelData,
                dimKey,
                stem,
                progressListener,
                false,                  // debugWorld
                def.getSeed(),          // 种子
                List.of(),              // 无自定义 CustomSpawner
                true,                   // tickTime
                randomSequences
        );

        // 9. 注入 MinecraftServer.levels（AT 已暴露为 public）
        server.levels.put(dimKey, level);
        server.markWorldsDirty();

        DimControlMod.LOGGER.info("维度 {} 已构造并注入 levels（地形={}, 种子={})",
                def.getName(), def.getTerrainType(), def.getSeed());
        return level;
    }

    /**
     * 解析难度字符串，无效时回退到主世界难度。
     */
    private static Difficulty parseDifficulty(String s, Difficulty fallback) {
        if (s == null || s.isEmpty()) return fallback;
        try {
            return Difficulty.valueOf(s.toUpperCase());
        } catch (IllegalArgumentException e) {
            DimControlMod.LOGGER.warn("无效难度 {}，回退到 {}", s, fallback);
            return fallback;
        }
    }
}
