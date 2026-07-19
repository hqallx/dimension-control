package com.hqallx.dimcontrol.dimension;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.hqallx.dimcontrol.DimControlMod;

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
