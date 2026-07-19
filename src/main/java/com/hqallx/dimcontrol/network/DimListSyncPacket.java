package com.hqallx.dimcontrol.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public class DimListSyncPacket {
    private final List<String> dimensionNames;

    public DimListSyncPacket(List<String> dimensionNames) {
        this.dimensionNames = dimensionNames;
    }

    public static void encode(DimListSyncPacket msg, FriendlyByteBuf buf) {
        buf.writeInt(msg.dimensionNames.size());
        for (String name : msg.dimensionNames) {
            buf.writeUtf(name);
        }
    }

    public static DimListSyncPacket decode(FriendlyByteBuf buf) {
        int size = buf.readInt();
        List<String> names = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            names.add(buf.readUtf());
        }
        return new DimListSyncPacket(names);
    }

    public static void handle(DimListSyncPacket msg, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            com.hqallx.dimcontrol.client.ClientDimListCache.update(msg.dimensionNames);
        });
        ctx.get().setPacketHandled(true);
    }

    public List<String> getDimensionNames() {
        return dimensionNames;
    }
}
