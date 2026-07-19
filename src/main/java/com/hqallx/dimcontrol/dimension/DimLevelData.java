package com.hqallx.dimcontrol.dimension;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.level.timers.TimerCallbacks;
import net.minecraft.world.level.timers.TimerQueue;

import java.util.UUID;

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
    private float spawnAngle = 0.0F;
    private GameType gameType = GameType.SURVIVAL;
    private boolean initialized = false;
    private boolean allowCommands = false;
    private int wanderingTraderSpawnDelay = 0;
    private int wanderingTraderSpawnChance = 0;
    private UUID wanderingTraderId = null;
    private WorldBorder.Settings worldBorder = WorldBorder.DEFAULT_SETTINGS;
    private final TimerQueue<MinecraftServer> scheduledEvents = new TimerQueue<>(new TimerCallbacks<>());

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

    /** 辅助方法：接口未定义 setDifficulty，仅写入自身字段。 */
    public void setDifficulty(Difficulty d) { this.difficulty = d; }

    @Override
    public boolean isDifficultyLocked() { return difficultyLocked; }

    /** 辅助方法：接口未定义 setDifficultyLocked，仅写入自身字段。 */
    public void setDifficultyLocked(boolean v) { this.difficultyLocked = v; }

    @Override
    public boolean isHardcore() { return false; }

    @Override
    public GameRules getGameRules() { return gameRules; }

    @Override
    public int getXSpawn() { return spawnX; }

    @Override
    public int getYSpawn() { return spawnY; }

    @Override
    public int getZSpawn() { return spawnZ; }

    @Override
    public float getSpawnAngle() { return spawnAngle; }

    @Override
    public void setXSpawn(int x) { this.spawnX = x; }

    @Override
    public void setYSpawn(int y) { this.spawnY = y; }

    @Override
    public void setZSpawn(int z) { this.spawnZ = z; }

    @Override
    public void setSpawnAngle(float angle) { this.spawnAngle = angle; }

    /** 辅助方法：以整数坐标设置出生点（接口未定义此签名）。 */
    public void setSpawn(int x, int y, int z) {
        this.spawnX = x;
        this.spawnY = y;
        this.spawnZ = z;
    }

    @Override
    public void setSpawn(BlockPos pos, float angle) {
        this.spawnX = pos.getX();
        this.spawnY = pos.getY();
        this.spawnZ = pos.getZ();
        this.spawnAngle = angle;
    }

    @Override
    public String getLevelName() { return "dimcontrol"; }

    @Override
    public int getWanderingTraderSpawnDelay() { return wanderingTraderSpawnDelay; }

    @Override
    public void setWanderingTraderSpawnDelay(int v) { this.wanderingTraderSpawnDelay = v; }

    @Override
    public int getWanderingTraderSpawnChance() { return wanderingTraderSpawnChance; }

    @Override
    public void setWanderingTraderSpawnChance(int v) { this.wanderingTraderSpawnChance = v; }

    @Override
    public UUID getWanderingTraderId() { return wanderingTraderId; }

    @Override
    public void setWanderingTraderId(UUID id) { this.wanderingTraderId = id; }

    @Override
    public GameType getGameType() { return gameType; }

    @Override
    public void setGameType(GameType type) { this.gameType = type; }

    @Override
    public boolean getAllowCommands() { return allowCommands; }

    @Override
    public boolean isInitialized() { return initialized; }

    @Override
    public void setInitialized(boolean v) { this.initialized = v; }

    @Override
    public WorldBorder.Settings getWorldBorder() { return worldBorder; }

    @Override
    public void setWorldBorder(WorldBorder.Settings settings) { this.worldBorder = settings; }

    @Override
    public TimerQueue<MinecraftServer> getScheduledEvents() { return scheduledEvents; }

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
