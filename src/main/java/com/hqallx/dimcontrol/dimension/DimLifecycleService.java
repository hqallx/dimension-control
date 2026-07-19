package com.hqallx.dimcontrol.dimension;

import com.hqallx.dimcontrol.DimControlMod;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import java.util.concurrent.ConcurrentHashMap;

/**
 * 维度生命周期状态管理服务。
 *
 * 重构思路：把维度创建/卸载完全交给原版。模组仅负责：
 *   1. 写 dimension_type + dimension 数据包 JSON
 *   2. 维护维度状态（REGISTERED / LOADED / FAILED）
 *   3. 启动期检查原版是否已创建 ServerLevel，标记状态
 *
 * 不再运行时 new ServerLevel(...)，避免：
 *   - stopServer() 中 while(chunkMap.hasWork()) 卡死
 *   - teleportTo 死锁（chunk 未生成时等待 tick）
 *   - 自定义 ServerLevelData 实现不完整导致渲染异常
 *
 * 状态机：
 *   REGISTERED -> LOADED   (服务端重启后，原版从数据包加载)
 *             \-> FAILED   (原版未加载该维度)
 */
public class DimLifecycleService {
    public enum State { REGISTERED, LOADED, FAILED }

    private final MinecraftServer server;
    private final DimDefinitionStore store;
    private final DimensionTypeWriter typeWriter;
    private final ConcurrentHashMap<String, State> states = new ConcurrentHashMap<>();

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

    public DimDefinitionStore getStore() {
        return store;
    }

    /**
     * 启动期重建：加载所有 def，检查原版是否已从数据包创建 ServerLevel。
     * 已创建 -> LOADED；未创建 -> FAILED。
     *
     * 原版在存档加载时解析 dimension 数据包 JSON，自动构造 ServerLevel
     * 并加入 server.levels。本方法仅做状态登记，不再调用 createAndRegister。
     */
    public void rebuildAllOnStartup() {
        store.loadAll();
        for (DimDefinition def : store.getAll()) {
            String name = def.getName();
            ResourceKey<Level> key = DimFactory.dimKey(name);
            ServerLevel level = server.getLevel(key);
            if (level != null) {
                setState(name, State.LOADED);
                DimControlMod.LOGGER.info("维度 {} 已由原版加载，标记为 LOADED", name);
            } else {
                setState(name, State.FAILED);
                DimControlMod.LOGGER.warn("维度 {} 未被原版加载（数据包可能缺失或格式错误），标记为 FAILED", name);
            }
        }
    }

    /**
     * 运行时新建维度：写维度定义 JSON + dimension_type + dimension 数据包 JSON。
     *
     * 1.20.1 中 dimension_type 与 dimension 属于 WORLDGEN 层注册表，
     * 仅在存档加载时由原版从数据包解析，运行时 reloadResources 不会更新。
     * 因此本方法仅完成文件写入与状态登记，实际 ServerLevel 的构造
     * 交由下次服务端启动时由原版完成。
     *
     * 调用方应在命令反馈中提示用户重启服务器以加载维度。
     */
    public void create(DimDefinition def) throws Exception {
        store.save(def);
        typeWriter.writeDimensionType(def.getName(), def.getDimensionType());
        typeWriter.writeDimension(def.getName(), def);
        setState(def.getName(), State.REGISTERED);
        DimControlMod.LOGGER.info("维度 {} 配置已保存（dimension_type + dimension JSON），等待服务端重启后加载",
                def.getName());
    }

    /**
     * 删除维度：仅允许 REGISTERED / FAILED 状态。
     * LOADED 状态的维度需先重启服务器（原版会根据数据包是否存在决定是否加载）。
     *
     * 流程：删除 def JSON + dimension_type JSON + dimension JSON，
     * 提示用户重启服务器以应用更改。
     */
    public void delete(String name) throws Exception {
        State s = getState(name);
        if (s == State.LOADED) {
            throw new IllegalStateException("维度已加载，请先删除数据包文件并重启服务器");
        }
        store.delete(name);
        typeWriter.deleteDimensionType(name);
        states.remove(name);
        DimControlMod.LOGGER.info("维度 {} 配置已删除，请重启服务器以应用更改", name);
    }

    /**
     * 编辑维度属性（spawnPoint/displayName/gameRule/difficulty）。
     * 仅写入 def JSON，运行时级别不修改（原版管理的 ServerLevel 不支持直接修改）。
     * 出生点等需要重启服务器生效。
     */
    public void edit(String name, String property, String value) throws Exception {
        DimDefinition def = store.get(name);
        if (def == null) throw new IllegalArgumentException("维度不存在: " + name);
        switch (property) {
            case "spawnPoint": def.setSpawnPoint(value); break;
            case "displayName": def.setDisplayName(value); break;
            case "gameRule": applyGameRule(def, value); break;
            case "difficulty": def.setDifficulty(value); break;
            default: throw new IllegalArgumentException("未知属性: " + property);
        }
        store.save(def);
        // dimension JSON 中的 generator 不受这些属性影响，无需重写
        DimControlMod.LOGGER.info("维度 {} 属性 {} 已更新为 {}", name, property, value);
    }

    private void applyGameRule(DimDefinition def, String rule) {
        String snap = def.getGameRuleSnapshot() != null ? def.getGameRuleSnapshot() : "";
        snap = (snap.isEmpty() ? "" : snap + ";") + rule;
        def.setGameRuleSnapshot(snap);
    }
}
