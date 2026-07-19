package com.hqallx.dimcontrol.network;

import com.hqallx.dimcontrol.config.DimControlConfig;
import com.hqallx.dimcontrol.portal.AccessMode;
import com.hqallx.dimcontrol.portal.PortalBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class PortalBindPacket {
    private final BlockPos blockPos;
    private final String dimension;
    private final BlockPos targetPos;
    private final String accessMode;

    public PortalBindPacket(BlockPos blockPos, String dimension, BlockPos targetPos, String accessMode) {
        this.blockPos = blockPos;
        this.dimension = dimension;
        this.targetPos = targetPos;
        this.accessMode = accessMode;
    }

    public static void encode(PortalBindPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.blockPos);
        buf.writeUtf(msg.dimension);
        buf.writeBlockPos(msg.targetPos);
        buf.writeUtf(msg.accessMode);
    }

    public static PortalBindPacket decode(FriendlyByteBuf buf) {
        return new PortalBindPacket(buf.readBlockPos(), buf.readUtf(),
                buf.readBlockPos(), buf.readUtf());
    }

    public static void handle(PortalBindPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;
            if (!player.hasPermissions(DimControlConfig.EDIT_PERMISSION_LEVEL.get())) {
                player.sendSystemMessage(Component.literal("权限不足"));
                return;
            }
            if (player.level().getBlockEntity(msg.blockPos) instanceof PortalBlockEntity portal) {
                portal.setBoundDimension(msg.dimension);
                portal.setBoundPos(msg.targetPos);
                portal.setOwner(player.getUUID());
                portal.setAccessMode(AccessMode.fromString(msg.accessMode));
                player.level().sendBlockUpdated(msg.blockPos,
                        player.level().getBlockState(msg.blockPos),
                        player.level().getBlockState(msg.blockPos), 3);
                player.sendSystemMessage(Component.literal("绑定成功"));
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
