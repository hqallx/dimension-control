package com.hqallx.dimcontrol.dimension;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 将 DimensionTypeConfig 与 DimDefinition 写入数据包 JSON。
 *
 * 数据包结构：<world>/datapacks/dimcontrol/
 *   ├── pack.mcmeta
 *   ├── data/dimcontrol/dimension_type/<name>_type.json   (dimension_type 定义)
 *   └── data/dimcontrol/dimension/<name>.json              (dimension 定义，引用 dimension_type)
 *
 * 重构思路：把维度创建完全交给原版。模组仅写 JSON + 状态管理，
 * 不再运行时 new ServerLevel(...)，避免 stopServer 卡死、tp 死锁等问题。
 */
public class DimensionTypeWriter {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int PACK_FORMAT = 15;
    public static final String PACK_ID = "dimcontrol";

    private final Path datapackDir;

    public DimensionTypeWriter(Path worldDir) {
        this.datapackDir = worldDir.resolve("datapacks/dimcontrol");
    }

    /**
     * 确保 pack.mcmeta 存在。
     */
    public void ensurePackMeta() throws IOException {
        Files.createDirectories(datapackDir);
        Path mcmeta = datapackDir.resolve("pack.mcmeta");
        if (!Files.exists(mcmeta)) {
            JsonObject pack = new JsonObject();
            pack.addProperty("description", "Dimension Control dynamic dimensions");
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
     * 写入 dimension JSON（引用 dimension_type + ChunkGenerator 配置）。
     * 原版在存档加载时解析此文件并自动创建 ServerLevel。
     */
    public void writeDimension(String name, DimDefinition def) throws IOException {
        ensurePackMeta();
        Path dir = datapackDir.resolve("data/dimcontrol/dimension");
        Files.createDirectories(dir);
        Path file = dir.resolve(name + ".json");
        Files.writeString(file, GSON.toJson(toDimensionJson(name, def)), StandardCharsets.UTF_8);
    }

    /**
     * 删除 dimension_type JSON 与 dimension JSON。
     */
    public void deleteDimensionType(String name) throws IOException {
        Files.deleteIfExists(datapackDir.resolve("data/dimcontrol/dimension_type").resolve(name + "_type.json"));
        Files.deleteIfExists(datapackDir.resolve("data/dimcontrol/dimension").resolve(name + ".json"));
    }

    private JsonObject toJson(DimensionTypeConfig cfg) {
        JsonObject o = new JsonObject();
        o.addProperty("ambient_light", cfg.getAmbientLight());
        o.addProperty("bed_works", cfg.isBedWorks());
        o.addProperty("coordinate_scale", cfg.getCoordinateScale());
        o.addProperty("effects", cfg.getEffectsLocation());
        o.addProperty("has_ceiling", cfg.isHasCeiling());
        o.addProperty("has_raids", !cfg.isRaiderCeaseSpawning());
        o.addProperty("has_skylight", cfg.isHasSkyLight());
        o.addProperty("height", cfg.getHeight());
        o.addProperty("infiniburn", cfg.getInfiniburnTag());
        o.addProperty("logical_height", cfg.getLogicalHeight());
        o.addProperty("min_y", cfg.getMinY());
        o.addProperty("monster_spawn_block_light_limit", 0);
        JsonObject lightProvider = new JsonObject();
        lightProvider.addProperty("type", "minecraft:uniform");
        JsonObject lightValue = new JsonObject();
        lightValue.addProperty("min_inclusive", 0);
        lightValue.addProperty("max_inclusive", 7);
        lightProvider.add("value", lightValue);
        o.add("monster_spawn_light_level", lightProvider);
        o.addProperty("natural", cfg.isNatural());
        o.addProperty("piglin_safe", cfg.isPiglinSafe());
        o.addProperty("respawn_anchor_works", cfg.isRespawnAnchorWorks());
        o.addProperty("ultrawarm", cfg.isUltrawarm());
        if (cfg.getFixedTime() != null) {
            o.addProperty("fixed_time", cfg.getFixedTime());
        }
        return o;
    }

    /**
     * 根据 DimDefinition 构造 dimension JSON。
     *
     * 结构：
     * {
     *   "generator": { "type": "...", "seed": ..., "biome_source": {...}, ... },
     *   "type": "dimcontrol:<name>_type"
     * }
     *
     * 不同地形对应不同的 ChunkGenerator 与 BiomeSource：
     *   DEFAULT      -> minecraft:noise + multi_noise(overworld) + overworld settings
     *   NETHER       -> minecraft:noise + multi_noise(nether)    + nether settings
     *   END          -> minecraft:noise + the_end                + end settings
     *   FLAT         -> minecraft:flat + 自定义 layers + biome
     *   SINGLE_BIOME -> minecraft:noise + fixed(biome)           + overworld settings
     */
    private JsonObject toDimensionJson(String name, DimDefinition def) {
        JsonObject root = new JsonObject();
        root.addProperty("type", "dimcontrol:" + name + "_type");
        root.add("generator", toGeneratorJson(def));
        return root;
    }

    private JsonObject toGeneratorJson(DimDefinition def) {
        switch (def.getTerrainType()) {
            case DEFAULT:      return noiseGenerator(def.getSeed(), "minecraft:overworld", "minecraft:overworld", null);
            case NETHER:       return noiseGenerator(def.getSeed(), "minecraft:nether", "minecraft:nether", null);
            case END:          return endGenerator(def.getSeed());
            case FLAT:         return flatGenerator(def);
            case SINGLE_BIOME: return singleBiomeGenerator(def);
            default: throw new IllegalArgumentException("未知地形类型: " + def.getTerrainType());
        }
    }

    /**
     * minecraft:noise 生成器 + multi_noise biome source。
     * settingsName 为 NoiseGeneratorSettings 的资源位置（如 "minecraft:overworld"）。
     */
    private JsonObject noiseGenerator(long seed, String settingsName,
                                       String biomePreset, String fixedBiome) {
        JsonObject gen = new JsonObject();
        gen.addProperty("type", "minecraft:noise");
        gen.addProperty("seed", seed);
        gen.addProperty("settings", settingsName);

        JsonObject biomeSource = new JsonObject();
        if (biomePreset != null) {
            biomeSource.addProperty("type", "minecraft:multi_noise");
            biomeSource.addProperty("preset", biomePreset);
        } else if (fixedBiome != null) {
            biomeSource.addProperty("type", "minecraft:fixed");
            biomeSource.addProperty("biome", fixedBiome);
        }
        gen.add("biome_source", biomeSource);
        return gen;
    }

    /**
     * END 生成器：minecraft:noise + the_end biome_source + end settings。
     */
    private JsonObject endGenerator(long seed) {
        JsonObject gen = new JsonObject();
        gen.addProperty("type", "minecraft:noise");
        gen.addProperty("seed", seed);
        gen.addProperty("settings", "minecraft:end");

        JsonObject biomeSource = new JsonObject();
        biomeSource.addProperty("type", "minecraft:the_end");
        biomeSource.addProperty("seed", seed);
        gen.add("biome_source", biomeSource);
        return gen;
    }

    /**
     * SINGLE_BIOME 生成器：minecraft:noise + fixed biome_source + overworld settings。
     */
    private JsonObject singleBiomeGenerator(DimDefinition def) {
        String biomeId = (def.getBiomeId() != null && !def.getBiomeId().isEmpty())
                ? def.getBiomeId() : "minecraft:plains";
        return noiseGenerator(def.getSeed(), "minecraft:overworld", null, biomeId);
    }

    /**
     * FLAT 生成器：minecraft:flat + 自定义 layers + biome。
     */
    private JsonObject flatGenerator(DimDefinition def) {
        JsonObject gen = new JsonObject();
        gen.addProperty("type", "minecraft:flat");
        gen.addProperty("seed", def.getSeed());

        JsonObject biomeSource = new JsonObject();
        biomeSource.addProperty("type", "minecraft:fixed");
        String biomeId = (def.getBiomeId() != null && !def.getBiomeId().isEmpty())
                ? def.getBiomeId() : "minecraft:plains";
        biomeSource.addProperty("biome", biomeId);
        gen.add("biome_source", biomeSource);

        // Flat 生成器配置（layers + biome + decoration）
        JsonObject settings = new JsonObject();
        JsonArray layers = new JsonArray();
        for (FlatLayer fl : def.getFlatLayers()) {
            String state = fl.getBlockState();
            if (state == null || state.isEmpty()) continue;
            JsonObject layer = new JsonObject();
            layer.addProperty("block", state.split("\\[", 2)[0]);
            layer.addProperty("height", fl.getHeight());
            layers.add(layer);
        }
        settings.add("layers", layers);
        settings.addProperty("biome", biomeId);
        settings.addProperty("lakes", false);
        settings.addProperty("features", false);
        gen.add("settings", settings);
        return gen;
    }
}

