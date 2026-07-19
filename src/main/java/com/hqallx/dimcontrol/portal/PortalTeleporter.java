package com.hqallx.dimcontrol.portal;

import com.hqallx.dimcontrol.dimension.DimFactory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

public class PortalTeleporter {

    public static void teleport(ServerPlayer player, String dimensionName, BlockPos targetPos) {
        MinecraftServer server = player.getServer();
        ServerLevel targetLevel = server.getLevel(DimFactory.dimKey(dimensionName));

        if (targetLevel == null) {
            player.sendSystemMessage(Component.literal("维度未加载或不存在: " + dimensionName));
            return;
        }

        BlockPos safe = findSafePos(targetLevel, targetPos);
        if (safe == null) {
            player.sendSystemMessage(Component.literal("目标维度无安全落脚点"));
            return;
        }

        player.teleportTo(targetLevel,
                safe.getX() + 0.5, safe.getY(), safe.getZ() + 0.5,
                player.getYRot(), player.getXRot());
    }

    private static BlockPos findSafePos(ServerLevel level, BlockPos origin) {
        if (isSafe(level, origin)) return origin;
        for (int y = origin.getY(); y < 320; y++) {
            BlockPos p = new BlockPos(origin.getX(), y, origin.getZ());
            if (isSafe(level, p)) return p;
        }
        return null;
    }

    private static boolean isSafe(ServerLevel level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        BlockState feet = level.getBlockState(pos);
        BlockState head = level.getBlockState(pos.above());
        boolean belowSolid = below.isFaceSturdy(level, pos.below(), Direction.UP);
        // 1.20.1 BlockState.canBeReplaced() 无参版本不存在，简化为 isAir() 判断
        boolean feetClear = feet.isAir();
        boolean headClear = head.isAir();
        return belowSolid && feetClear && headClear;
    }
}
