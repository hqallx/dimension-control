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
    private String infiniburnTag = "#minecraft:infiniburn_overworld";
    private String effectsLocation = "minecraft:overworld";
    private boolean piglinSafe = false;
    private boolean raiderCeaseSpawning = false;
    private Long fixedTime = null; // null=不固定
    private boolean createDragonFight = false;
    private boolean createMonsterSpawning = true;
    private float ambientLight = 0.0f; // 环境光照，overworld=0.0, nether=0.1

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
        c.infiniburnTag = "#minecraft:infiniburn_nether";
        c.effectsLocation = "minecraft:nether";
        c.piglinSafe = true;
        c.ambientLight = 0.1f;
        c.fixedTime = 18000L;
        c.minY = 0;
        c.height = 256;
        c.logicalHeight = 128;
        return c;
    }

    public static DimensionTypeConfig endLike() {
        DimensionTypeConfig c = new DimensionTypeConfig();
        c.hasSkyLight = false;
        c.natural = false;
        c.coordinateScale = 1.0;
        c.bedWorks = false;
        c.respawnAnchorWorks = false;
        c.infiniburnTag = "#minecraft:infiniburn_end";
        c.effectsLocation = "minecraft:the_end";
        c.fixedTime = 6000L;
        c.minY = 0;
        c.height = 256;
        c.logicalHeight = 256;
        return c;
    }

    // getters/setters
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
    public float getAmbientLight() { return ambientLight; }
    public void setAmbientLight(float v) { this.ambientLight = v; }
}
