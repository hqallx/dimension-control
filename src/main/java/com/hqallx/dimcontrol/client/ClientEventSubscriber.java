package com.hqallx.dimcontrol.client;

import com.hqallx.dimcontrol.network.PortalBindOpenResponsePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;

/**
 * 客户端事件订阅器：处理服务端响应。
 * 注意：此类仅在客户端加载，通过 Dist 隔离避免服务端加载客户端类。
 */
@Mod.EventBusSubscriber(value = Dist.CLIENT, modid = "dimcontrol")
public class ClientEventSubscriber {

    public static void handleBindResponse(PortalBindOpenResponsePacket msg) {
        if (msg.isAllowed()) {
            Minecraft.getInstance().setScreen(new PortalBindScreen(msg.getPos()));
        } else {
            if (Minecraft.getInstance().player != null) {
                Minecraft.getInstance().player.displayClientMessage(
                        Component.literal(msg.getMessage()), false);
            }
        }
    }
}
