package com.hqallx.dimcontrol.network;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class PortalBindOpenResponsePacket {
    private final boolean allowed;
    private final String message;
    private final BlockPos pos;

    public PortalBindOpenResponsePacket(boolean allowed, String message, BlockPos pos) {
        this.allowed = allowed;
        this.message = message;
        this.pos = pos;
    }

    public static void encode(PortalBindOpenResponsePacket msg, FriendlyByteBuf buf) {
        buf.writeBoolean(msg.allowed);
        buf.writeUtf(msg.message != null ? msg.message : "");
        buf.writeBlockPos(msg.pos);
    }

    public static PortalBindOpenResponsePacket decode(FriendlyByteBuf buf) {
        return new PortalBindOpenResponsePacket(
                buf.readBoolean(), buf.readUtf(), buf.readBlockPos());
    }

    public static void handle(PortalBindOpenResponsePacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            // 客户端处理：延迟到 Task 14 的 ClientEventSubscriber 实现
            // 此处先空实现，Task 14 会修改这里
            com.hqallx.dimcontrol.client.ClientEventSubscriber.handleBindResponse(msg);
        });
        ctx.get().setPacketHandled(true);
    }

    public boolean isAllowed() { return allowed; }
    public String getMessage() { return message; }
    public BlockPos getPos() { return pos; }
}
