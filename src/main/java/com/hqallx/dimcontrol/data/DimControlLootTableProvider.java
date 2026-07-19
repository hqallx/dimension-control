package com.hqallx.dimcontrol.data;

import net.minecraft.data.PackOutput;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;

import java.util.List;
import java.util.Set;

public class DimControlLootTableProvider extends LootTableProvider {
    public DimControlLootTableProvider(PackOutput output) {
        super(output, Set.of(), List.of());
    }
}
