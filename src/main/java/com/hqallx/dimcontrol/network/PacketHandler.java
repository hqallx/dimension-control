package com.hqallx.dimcontrol.network;

import com.hqallx.dimcontrol.DimControlMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public class PacketHandler {
    private static final String PROTOCOL_VERSION = "1";
    public static final SimpleChannel INSTANCE = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(DimControlMod.MOD_ID, "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals);

    private static int packetId = 0;

    public static void register() {
        INSTANCE.registerMessage(packetId++, PortalBindOpenPacket.class,
                PortalBindOpenPacket::encode, PortalBindOpenPacket::decode,
                PortalBindOpenPacket::handle);
        INSTANCE.registerMessage(packetId++, PortalBindOpenResponsePacket.class,
                PortalBindOpenResponsePacket::encode, PortalBindOpenResponsePacket::decode,
                PortalBindOpenResponsePacket::handle);
        INSTANCE.registerMessage(packetId++, PortalBindPacket.class,
                PortalBindPacket::encode, PortalBindPacket::decode,
                PortalBindPacket::handle);
        INSTANCE.registerMessage(packetId++, PortalTeleportRequestPacket.class,
                PortalTeleportRequestPacket::encode, PortalTeleportRequestPacket::decode,
                PortalTeleportRequestPacket::handle);
        INSTANCE.registerMessage(packetId++, DimListSyncPacket.class,
                DimListSyncPacket::encode, DimListSyncPacket::decode,
                DimListSyncPacket::handle);
    }
}
