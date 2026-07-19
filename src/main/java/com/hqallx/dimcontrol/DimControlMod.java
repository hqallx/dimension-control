package com.hqallx.dimcontrol;

import com.hqallx.dimcontrol.config.DimControlConfig;
import com.hqallx.dimcontrol.dimension.DimDefinitionStore;
import com.hqallx.dimcontrol.dimension.DimLifecycleService;
import com.hqallx.dimcontrol.dimension.DimensionTypeWriter;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.event.server.ServerStartingEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;

@Mod(DimControlMod.MOD_ID)
public class DimControlMod {
    public static final String MOD_ID = "dimcontrol";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static DimLifecycleService lifecycleService;

    public DimControlMod() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        modBus.addListener(this::commonSetup);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, DimControlConfig.SPEC);
        MinecraftForge.EVENT_BUS.register(this);
        MinecraftForge.EVENT_BUS.register(new com.hqallx.dimcontrol.command.DimControlCommand());
        com.hqallx.dimcontrol.portal.PortalRegistry.BLOCKS.register(modBus);
        com.hqallx.dimcontrol.portal.PortalRegistry.ITEMS.register(modBus);
        com.hqallx.dimcontrol.portal.PortalRegistry.BLOCK_ENTITIES.register(modBus);
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        LOGGER.info("Dimension Control 正在初始化");
        event.enqueueWork(() -> {
            com.hqallx.dimcontrol.network.PacketHandler.register();
        });
    }

    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        MinecraftServer server = event.getServer();
        Path worldDir = server.getWorldPath(LevelResource.ROOT);
        DimDefinitionStore store = new DimDefinitionStore(worldDir);
        DimensionTypeWriter typeWriter = new DimensionTypeWriter(worldDir);
        lifecycleService = new DimLifecycleService(server, store, typeWriter);
        lifecycleService.rebuildAllOnStartup();
    }

    public static DimLifecycleService getLifecycleService() {
        return lifecycleService;
    }
}
