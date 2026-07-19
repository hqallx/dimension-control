package com.hqallx.dimcontrol.data;

import net.minecraft.data.DataGenerator;
import net.minecraftforge.data.event.GatherDataEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "dimcontrol", bus = net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus.MOD)
public class DimControlDataGen {

    @SubscribeEvent
    public static void onGatherData(GatherDataEvent event) {
        DataGenerator gen = event.getGenerator();
        var helper = event.getExistingFileHelper();

        gen.addProvider(event.includeClient(), new DimControlLanguageProvider(gen.getPackOutput(), "en_us"));
        gen.addProvider(event.includeClient(), new DimControlLanguageProvider(gen.getPackOutput(), "zh_cn"));
        gen.addProvider(event.includeClient(), new DimControlBlockStateProvider(gen.getPackOutput(), helper));
        gen.addProvider(event.includeClient(), new DimControlItemModelProvider(gen.getPackOutput(), helper));
        gen.addProvider(event.includeServer(), new DimControlLootTableProvider(gen.getPackOutput()));
    }
}
