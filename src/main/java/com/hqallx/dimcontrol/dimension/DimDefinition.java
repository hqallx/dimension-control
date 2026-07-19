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
