package com.hqallx.dimcontrol.network;

import com.hqallx.dimcontrol.config.DimControlConfig;
import com.hqallx.dimcontrol.portal.PortalBlockEntity;
import com.hqallx.dimcontrol.portal.PortalTeleporter;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class PortalTeleportRequestPacket {
    private final BlockPos blockPos;

    public PortalTeleportRequestPacket(BlockPos blockPos) {
        this.blockPos = blockPos;
    }

    public static void encode(PortalTeleportRequestPacket msg, FriendlyByteBuf buf) {
        buf.writeBlockPos(msg.blockPos);
    }

    public static PortalTeleportRequestPacket decode(FriendlyByteBuf buf) {
        return new PortalTeleportRequestPacket(buf.readBlockPos());
    }

    public static void handle(PortalTeleportRequestPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;

            if (!(player.level().getBlockEntity(msg.blockPos) instanceof PortalBlockEntity portal)) {
                return;
            }

            if (portal.getBoundDimension() == null) {
                player.sendSystemMessage(Component.literal("传送门未绑定维度"));
                return;
            }

            if (!player.hasPermissions(DimControlConfig.TELEPORT_PERMISSION_LEVEL.get())) {
                player.sendSystemMessage(Component.literal("权限不足"));
                return;
            }

            switch (portal.getAccessMode()) {
                case OWNER_ONLY:
                    if (!player.getUUID().equals(portal.getOwner())) {
                        player.sendSystemMessage(Component.literal("仅绑定者可使用"));
                        return;
                    }
                    break;
                case OP_ONLY:
                    if (!player.hasPermissions(2)) {
                        player.sendSystemMessage(Component.literal("仅 OP 可使用"));
                        return;
                    }
                    break;
                case PUBLIC:
                default:
                    break;
            }

            PortalTeleporter.teleport(player, portal.getBoundDimension(), portal.getBoundPos());
        });
        ctx.get().setPacketHandled(true);
    }
}
