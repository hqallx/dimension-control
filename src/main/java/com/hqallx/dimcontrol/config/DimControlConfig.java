package com.hqallx.dimcontrol.config;

import net.minecraftforge.common.ForgeConfigSpec;

public class DimControlConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.IntValue CREATE_PERMISSION_LEVEL;
    public static final ForgeConfigSpec.IntValue DELETE_PERMISSION_LEVEL;
    public static final ForgeConfigSpec.IntValue UNLOAD_PERMISSION_LEVEL;
    public static final ForgeConfigSpec.IntValue LOAD_PERMISSION_LEVEL;
    public static final ForgeConfigSpec.IntValue EDIT_PERMISSION_LEVEL;
    public static final ForgeConfigSpec.IntValue TELEPORT_PERMISSION_LEVEL;
    public static final ForgeConfigSpec.IntValue REFRESH_PERMISSION_LEVEL;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("permissions");
        CREATE_PERMISSION_LEVEL    = b.defineInRange("create",   2, 0, 4);
        DELETE_PERMISSION_LEVEL    = b.defineInRange("delete",   2, 0, 4);
        UNLOAD_PERMISSION_LEVEL    = b.defineInRange("unload",   2, 0, 4);
        LOAD_PERMISSION_LEVEL      = b.defineInRange("load",     2, 0, 4);
        EDIT_PERMISSION_LEVEL      = b.defineInRange("edit",     2, 0, 4);
        TELEPORT_PERMISSION_LEVEL  = b.defineInRange("teleport", 2, 0, 4);
        REFRESH_PERMISSION_LEVEL   = b.defineInRange("refresh",  2, 0, 4);
        b.pop();
        SPEC = b.build();
    }
}
