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
