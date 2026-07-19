package com.hqallx.dimcontrol.data;

import com.hqallx.dimcontrol.DimControlMod;
import com.hqallx.dimcontrol.portal.PortalRegistry;
import net.minecraft.data.PackOutput;
import net.minecraftforge.client.model.generators.ItemModelProvider;
import net.minecraftforge.common.data.ExistingFileHelper;

public class DimControlItemModelProvider extends ItemModelProvider {
    public DimControlItemModelProvider(PackOutput output, ExistingFileHelper helper) {
        super(output, DimControlMod.MOD_ID, helper);
    }

    @Override
    protected void registerModels() {
        withExistingParent(PortalRegistry.PORTAL_ITEM.getId().getPath(),
                modLoc("block/portal_block"));
    }
}
