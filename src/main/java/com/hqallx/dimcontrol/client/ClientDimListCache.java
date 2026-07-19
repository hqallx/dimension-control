package com.hqallx.dimcontrol.client;

import java.util.ArrayList;
import java.util.List;

/**
 * 客户端维度列表缓存（Task 14 完善实现）。
 */
public class ClientDimListCache {
    private static List<String> dimensionNames = new ArrayList<>();

    public static void update(List<String> names) {
        dimensionNames = new ArrayList<>(names);
    }

    public static List<String> getDimensionNames() {
        return dimensionNames;
    }
}
