package com.hqallx.dimcontrol.data;

import com.hqallx.dimcontrol.DimControlMod;
import com.hqallx.dimcontrol.portal.PortalRegistry;
import net.minecraft.data.PackOutput;
import net.minecraftforge.common.data.LanguageProvider;

public class DimControlLanguageProvider extends LanguageProvider {
    private final String locale;

    public DimControlLanguageProvider(PackOutput output, String locale) {
        super(output, DimControlMod.MOD_ID, locale);
        this.locale = locale;
    }

    @Override
    protected void addTranslations() {
        if ("zh_cn".equals(locale)) {
            add(PortalRegistry.PORTAL_BLOCK.get(), "维度传送门");
            add("dimcontrol.tp.dim_not_loaded", "维度未加载");
            add("dimcontrol.command.create.success", "维度创建成功");
            add("itemGroup.dimcontrol", "维度控制");
        } else {
            add(PortalRegistry.PORTAL_BLOCK.get(), "Dimension Portal");
            add("dimcontrol.tp.dim_not_loaded", "Dimension not loaded");
            add("dimcontrol.command.create.success", "Dimension created");
            add("itemGroup.dimcontrol", "Dimension Control");
        }
    }
}
