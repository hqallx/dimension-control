package com.hqallx.dimcontrol.command;

import com.hqallx.dimcontrol.DimControlMod;
import com.hqallx.dimcontrol.config.DimControlConfig;
import com.hqallx.dimcontrol.dimension.DimDefinition;
import com.hqallx.dimcontrol.dimension.DimFactory;
import com.hqallx.dimcontrol.dimension.DimLifecycleService;
import com.hqallx.dimcontrol.dimension.DimensionTypeConfig;
import com.hqallx.dimcontrol.dimension.FlatLayer;
import com.hqallx.dimcontrol.dimension.TerrainType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.tree.LiteralCommandNode;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.Arrays;
import java.util.Random;

public class DimControlCommand {

    public static final SuggestionProvider<CommandSourceStack> DIM_NAME_SUGGEST =
            (ctx, builder) -> {
                DimLifecycleService svc = DimControlMod.getLifecycleService();
                if (svc != null) {
                    return SharedSuggestionProvider.suggest(svc.getStore().getAllNames().stream(), builder);
                }
                return SharedSuggestionProvider.suggest(Arrays.stream(new String[0]), builder);
            };

    public static final SuggestionProvider<CommandSourceStack> TERRAIN_SUGGEST =
            (ctx, builder) -> SharedSuggestionProvider.suggest(
                Arrays.asList("flat", "single_biome", "default", "nether", "end"), builder);

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        LiteralCommandNode<CommandSourceStack> dimcontrolNode = event.getDispatcher().register(
            Commands.literal("dimcontrol")
                .then(Commands.literal("create")
                    .requires(src -> src.hasPermission(DimControlConfig.CREATE_PERMISSION_LEVEL.get()))
                    .then(Commands.argument("name", StringArgumentType.string())
                        .then(Commands.argument("terrainType", StringArgumentType.string())
                            .suggests(TERRAIN_SUGGEST)
                            .executes(this::createDim)
                            .then(Commands.argument("seed", LongArgumentType.longArg())
                                .executes(this::createDim))
                            .then(Commands.literal("--biome")
                                .then(Commands.argument("biome", ResourceLocationArgument.id())
                                    .executes(this::createDim)
                                    .then(Commands.literal("--layers")
                                        .then(Commands.argument("layers", StringArgumentType.greedyString())
                                            .executes(this::createDim)))))
                            .then(Commands.literal("--layers")
                                .then(Commands.argument("layers", StringArgumentType.greedyString())
                                    .executes(this::createDim))
                                .then(Commands.literal("--biome")
                                    .then(Commands.argument("biome", ResourceLocationArgument.id())
                                        .executes(this::createDim)))))))
                .then(Commands.literal("delete")
                    .requires(src -> src.hasPermission(DimControlConfig.DELETE_PERMISSION_LEVEL.get()))
                    .then(Commands.argument("name", StringArgumentType.string())
                        .suggests(DIM_NAME_SUGGEST)
                        .executes(ctx -> deleteDim(ctx, false))
                        .then(Commands.literal("--confirm")
                            .executes(ctx -> deleteDim(ctx, true)))))
                .then(Commands.literal("unload")
                    .requires(src -> src.hasPermission(DimControlConfig.UNLOAD_PERMISSION_LEVEL.get()))
                    .then(Commands.argument("name", StringArgumentType.string())
                        .suggests(DIM_NAME_SUGGEST)
                        .executes(this::unloadDim)))
                .then(Commands.literal("load")
                    .requires(src -> src.hasPermission(DimControlConfig.LOAD_PERMISSION_LEVEL.get()))
                    .then(Commands.argument("name", StringArgumentType.string())
                        .suggests(DIM_NAME_SUGGEST)
                        .executes(this::loadDim)))
                .then(Commands.literal("edit")
                    .requires(src -> src.hasPermission(DimControlConfig.EDIT_PERMISSION_LEVEL.get()))
                    .then(Commands.argument("name", StringArgumentType.string())
                        .suggests(DIM_NAME_SUGGEST)
                        .then(Commands.argument("property", StringArgumentType.string())
                            .suggests((ctx, b) -> SharedSuggestionProvider.suggest(
                                Arrays.asList("spawnPoint", "displayName", "gameRule", "difficulty"), b))
                            .then(Commands.argument("value", StringArgumentType.greedyString())
                                .executes(this::editDim)))))
                .then(Commands.literal("list")
                    .executes(this::listDims))
                .then(Commands.literal("info")
                    .then(Commands.argument("name", StringArgumentType.string())
                        .suggests(DIM_NAME_SUGGEST)
                        .executes(this::infoDim)))
                .then(Commands.literal("tp")
                    .requires(src -> src.hasPermission(DimControlConfig.TELEPORT_PERMISSION_LEVEL.get()))
                    .then(Commands.argument("name", StringArgumentType.string())
                        .suggests(DIM_NAME_SUGGEST)
                        .executes(ctx -> teleport(ctx, null))
                        .then(Commands.argument("player", StringArgumentType.string())
                            .executes(ctx -> teleport(ctx, StringArgumentType.getString(ctx, "player"))))))
                .then(Commands.literal("refresh")
                    .requires(src -> src.hasPermission(DimControlConfig.REFRESH_PERMISSION_LEVEL.get()))
                    .executes(this::refreshDims))
        );
        // 别名 /dimc
        event.getDispatcher().register(Commands.literal("dimc")
            .redirect(dimcontrolNode));
    }

    private int createDim(CommandContext<CommandSourceStack> ctx) {
        String name = StringArgumentType.getString(ctx, "name");
        String terrainStr = StringArgumentType.getString(ctx, "terrainType");
        TerrainType terrainType;
        try {
            terrainType = TerrainType.valueOf(terrainStr.toUpperCase());
        } catch (IllegalArgumentException e) {
            ctx.getSource().sendFailure(Component.literal("未知地形类型: " + terrainStr));
            return 0;
        }

        if (!name.matches("^[a-z0-9_]{3,32}$")) {
            ctx.getSource().sendFailure(Component.literal("维度名必须为 3-32 位小写字母数字下划线"));
            return 0;
        }

        DimLifecycleService svc = DimControlMod.getLifecycleService();
        if (svc == null) {
            ctx.getSource().sendFailure(Component.literal("服务未就绪"));
            return 0;
        }
        if (svc.getStore().exists(name)) {
            ctx.getSource().sendFailure(Component.literal("维度已存在: " + name));
            return 0;
        }

        // 解析可选种子
        long seed;
        try {
            seed = ctx.getArgument("seed", Long.class);
        } catch (IllegalArgumentException e) {
            seed = new Random().nextLong();
        }

        // 解析可选 --biome
        String biomeId = null;
        try {
            ResourceLocation rl = ctx.getArgument("biome", ResourceLocation.class);
            biomeId = rl.toString();
        } catch (IllegalArgumentException e) {
            // 未提供 --biome
        }

        // 解析可选 --layers
        String layersStr = null;
        try {
            layersStr = ctx.getArgument("layers", String.class);
        } catch (IllegalArgumentException e) {
            // 未提供 --layers
        }

        // 校验必填参数
        if (terrainType == TerrainType.SINGLE_BIOME && biomeId == null) {
            ctx.getSource().sendFailure(Component.literal("single_biome 地形必须指定 --biome"));
            return 0;
        }
        if (terrainType == TerrainType.FLAT && layersStr == null) {
            ctx.getSource().sendFailure(Component.literal("flat 地形必须指定 --layers，格式 bedrock:1,dirt:2,grass_block:1"));
            return 0;
        }

        // 构造 DimDefinition
        DimDefinition def = new DimDefinition();
        def.setName(name);
        def.setTerrainType(terrainType);
        def.setSeed(seed);
        if (biomeId != null) def.setBiomeId(biomeId);
        if (layersStr != null) {
            // 解析 "bedrock:1,dirt:2,grass_block:1"
            for (String layer : layersStr.split(",")) {
                String trimmed = layer.trim();
                if (trimmed.isEmpty()) continue;
                // blockState 可能含冒号（如 minecraft:bedrock:1），从右往左找最后一个冒号
                int lastColon = trimmed.lastIndexOf(":");
                if (lastColon <= 0) {
                    ctx.getSource().sendFailure(Component.literal("层解析失败: " + layer));
                    return 0;
                }
                String blockState = trimmed.substring(0, lastColon);
                try {
                    int height = Integer.parseInt(trimmed.substring(lastColon + 1));
                    def.getFlatLayers().add(new FlatLayer(blockState, height));
                } catch (NumberFormatException ex) {
                    ctx.getSource().sendFailure(Component.literal("层解析失败: " + layer));
                    return 0;
                }
            }
        }

        // 默认 dimensionType 预设
        switch (terrainType) {
            case FLAT: case SINGLE_BIOME: case DEFAULT:
                def.setDimensionType(DimensionTypeConfig.overworldLike()); break;
            case NETHER:
                def.setDimensionType(DimensionTypeConfig.netherLike()); break;
            case END:
                def.setDimensionType(DimensionTypeConfig.endLike()); break;
        }

        try {
            svc.create(def);
            ctx.getSource().sendSuccess(() -> Component.literal(
                "维度 " + name + " 配置已保存，请重启服务器以加载该维度"), true);
        } catch (Exception e) {
            ctx.getSource().sendFailure(Component.literal("创建失败: " + e.getMessage()));
            return 0;
        }
        return 1;
    }

    private int deleteDim(CommandContext<CommandSourceStack> ctx, boolean confirmed) {
        String name = StringArgumentType.getString(ctx, "name");
        if (!confirmed) {
            ctx.getSource().sendSuccess(() -> Component.literal(
                "[警告] 删除维度将永久清除其所有区块数据，不可恢复！\n" +
                "请重新执行：/dimcontrol delete " + name + " --confirm"), false);
            return 1;
        }
        DimLifecycleService svc = DimControlMod.getLifecycleService();
        if (svc == null) {
            ctx.getSource().sendFailure(Component.literal("服务未就绪"));
            return 0;
        }
        try {
            svc.delete(name);
            ctx.getSource().sendSuccess(() -> Component.literal(
                "维度 " + name + " 已删除，请重启服务器以应用更改"), true);
        } catch (Exception e) {
            ctx.getSource().sendFailure(Component.literal("删除失败: " + e.getMessage()));
            return 0;
        }
        return 1;
    }

    private int unloadDim(CommandContext<CommandSourceStack> ctx) {
        // 重构后不再支持运行时卸载：维度生命周期由原版管理
        ctx.getSource().sendFailure(Component.literal(
            "运行时卸载不再支持。维度生命周期由原版管理，请通过删除数据包并重启服务器来卸载维度"));
        return 0;
    }

    private int loadDim(CommandContext<CommandSourceStack> ctx) {
        // 重构后不再支持运行时加载：维度生命周期由原版管理
        ctx.getSource().sendFailure(Component.literal(
            "运行时加载不再支持。维度生命周期由原版管理，请通过数据包并重启服务器来加载维度"));
        return 0;
    }

    private int editDim(CommandContext<CommandSourceStack> ctx) {
        String name = StringArgumentType.getString(ctx, "name");
        String property = StringArgumentType.getString(ctx, "property");
        String value = StringArgumentType.getString(ctx, "value");
        DimLifecycleService svc = DimControlMod.getLifecycleService();
        if (svc == null) {
            ctx.getSource().sendFailure(Component.literal("服务未就绪"));
            return 0;
        }
        try {
            svc.edit(name, property, value);
            ctx.getSource().sendSuccess(() -> Component.literal(
                "维度 " + name + " 的 " + property + " 已更新为 " + value), true);
        } catch (Exception e) {
            ctx.getSource().sendFailure(Component.literal("编辑失败: " + e.getMessage()));
            return 0;
        }
        return 1;
    }

    private int listDims(CommandContext<CommandSourceStack> ctx) {
        DimLifecycleService svc = DimControlMod.getLifecycleService();
        if (svc == null) {
            ctx.getSource().sendFailure(Component.literal("服务未就绪"));
            return 0;
        }
        if (svc.getStore().getAll().isEmpty()) {
            ctx.getSource().sendSuccess(() -> Component.literal("无自定义维度"), false);
            return 1;
        }
        for (DimDefinition def : svc.getStore().getAll()) {
            String state = svc.getState(def.getName()).name();
            ctx.getSource().sendSuccess(() -> Component.literal(
                String.format("%-16s %-12s %s", def.getName(), def.getTerrainType(), state)), false);
        }
        return 1;
    }

    private int infoDim(CommandContext<CommandSourceStack> ctx) {
        String name = StringArgumentType.getString(ctx, "name");
        DimLifecycleService svc = DimControlMod.getLifecycleService();
        if (svc == null) {
            ctx.getSource().sendFailure(Component.literal("服务未就绪"));
            return 0;
        }
        DimDefinition def = svc.getStore().get(name);
        if (def == null) {
            ctx.getSource().sendFailure(Component.literal("维度不存在: " + name));
            return 0;
        }
        String state = svc.getState(name).name();
        ctx.getSource().sendSuccess(() -> Component.literal(
            "名称: " + def.getName() + "\n" +
            "地形: " + def.getTerrainType() + "\n" +
            "种子: " + def.getSeed() + "\n" +
            "出生点: " + def.getSpawnPoint() + "\n" +
            "状态: " + state), false);
        return 1;
    }

    private int teleport(CommandContext<CommandSourceStack> ctx, String playerName) {
        String name = StringArgumentType.getString(ctx, "name");
        DimLifecycleService svc = DimControlMod.getLifecycleService();
        if (svc == null) {
            ctx.getSource().sendFailure(Component.literal("服务未就绪"));
            return 0;
        }

        ServerPlayer target;
        if (playerName != null) {
            target = ctx.getSource().getServer().getPlayerList().getPlayerByName(playerName);
            if (target == null) {
                ctx.getSource().sendFailure(Component.literal("玩家不存在: " + playerName));
                return 0;
            }
        } else {
            try {
                target = ctx.getSource().getPlayerOrException();
            } catch (CommandSyntaxException e) {
                ctx.getSource().sendFailure(Component.literal("必须由玩家执行或指定玩家"));
                return 0;
            }
        }

        // 检查维度状态
        DimLifecycleService.State state = svc.getState(name);
        if (state != DimLifecycleService.State.LOADED) {
            ctx.getSource().sendFailure(Component.literal("维度未加载，当前状态: " + state));
            return 0;
        }

        // 获取目标维度（由原版从数据包创建并管理）
        ServerLevel targetLevel = ctx.getSource().getServer().getLevel(DimFactory.dimKey(name));
        if (targetLevel == null) {
            ctx.getSource().sendFailure(Component.literal("维度 ServerLevel 不存在"));
            return 0;
        }

        // 获取出生点坐标
        DimDefinition def = svc.getStore().get(name);
        String[] spawnParts = def.getSpawnPoint().split(",");
        if (spawnParts.length != 3) {
            ctx.getSource().sendFailure(Component.literal("出生点格式错误"));
            return 0;
        }
        try {
            int sx = Integer.parseInt(spawnParts[0].trim());
            int sy = Integer.parseInt(spawnParts[1].trim());
            int sz = Integer.parseInt(spawnParts[2].trim());
            double x = sx + 0.5;
            double y = sy;
            double z = sz + 0.5;

            // 原版 teleportTo 会自动处理 chunk 生成与 respawn packet
            target.teleportTo(targetLevel, x, y, z, target.getYRot(), target.getXRot());
            ctx.getSource().sendSuccess(() -> Component.literal(
                "已传送 " + target.getName().getString() + " 到维度 " + name), true);
        } catch (NumberFormatException e) {
            ctx.getSource().sendFailure(Component.literal("出生点坐标解析失败"));
            return 0;
        }
        return 1;
    }

    private int refreshDims(CommandContext<CommandSourceStack> ctx) {
        // 重构后不再支持运行时刷新：维度生命周期由原版管理
        ctx.getSource().sendFailure(Component.literal(
            "运行时刷新不再支持。维度生命周期由原版管理，请重启服务器以重新加载数据包"));
        return 0;
    }
}
