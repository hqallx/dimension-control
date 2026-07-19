package com.hqallx.dimcontrol.data;

import com.hqallx.dimcontrol.DimControlMod;
import com.hqallx.dimcontrol.portal.PortalRegistry;
import net.minecraft.data.PackOutput;
import net.minecraftforge.client.model.generators.BlockStateProvider;
import net.minecraftforge.common.data.ExistingFileHelper;

public class DimControlBlockStateProvider extends BlockStateProvider {
    public DimControlBlockStateProvider(PackOutput output, ExistingFileHelper helper) {
        super(output, DimControlMod.MOD_ID, helper);
    }

    @Override
    protected void registerStatesAndModels() {
        simpleBlock(PortalRegistry.PORTAL_BLOCK.get());
    }
}
