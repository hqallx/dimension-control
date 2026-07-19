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
