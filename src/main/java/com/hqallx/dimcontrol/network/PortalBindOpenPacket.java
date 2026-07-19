package com.hqallx.dimcontrol.network;

import com.hqallx.dimcontrol.config.DimControlConfig;
import com.hqallx.dimcontrol.portal.PortalBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class PortalBindOpenPacket {
    private final BlockPos pos;

    public PortalBindOpenPacket(BlockPos pos) {
        this.pos = pos;
    }

    public static void encode(PortalBindOpenPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.pos);
    }

    public static PortalBindOpenPacket decode(FriendlyByteBuf buf) {
        return new PortalBindOpenPacket(buf.readBlockPos());
    }

    public static void handle(PortalBindOpenPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;

            // 1.20.1 中 Player 的方法名是 hasPermissions（复数），返回 boolean
            boolean allowed = player.hasPermissions(DimControlConfig.EDIT_PERMISSION_LEVEL.get());

            if (!allowed) {
                // 1.20.1 SimpleChannel.sendTo 签名：sendTo(MSG, Connection, NetworkDirection)
                PacketHandler.INSTANCE.sendTo(new PortalBindOpenResponsePacket(
                        false, "权限不足", msg.pos),
                        player.connection.connection,
                        NetworkDirection.PLAY_TO_CLIENT);
                return;
            }

            if (!(player.level().getBlockEntity(msg.pos) instanceof PortalBlockEntity)) {
                PacketHandler.INSTANCE.sendTo(new PortalBindOpenResponsePacket(
                        false, "方块不是传送门", msg.pos),
                        player.connection.connection,
                        NetworkDirection.PLAY_TO_CLIENT);
                return;
            }

            PacketHandler.INSTANCE.sendTo(new PortalBindOpenResponsePacket(
                    true, null, msg.pos),
                    player.connection.connection,
                    NetworkDirection.PLAY_TO_CLIENT);
        });
        ctx.get().setPacketHandled(true);
    }
}
