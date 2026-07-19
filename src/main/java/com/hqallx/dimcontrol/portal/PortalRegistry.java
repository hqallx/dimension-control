package com.hqallx.dimcontrol.portal;

import com.hqallx.dimcontrol.DimControlMod;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class PortalRegistry {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, DimControlMod.MOD_ID);
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, DimControlMod.MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, DimControlMod.MOD_ID);

    public static final RegistryObject<PortalBlock> PORTAL_BLOCK =
            BLOCKS.register("portal_block", () -> new PortalBlock(
                BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_PURPLE)
                    .strength(-1.0F, 3600000.0F)
                    .requiresCorrectToolForDrops()
                    .noOcclusion()));

    public static final RegistryObject<Item> PORTAL_ITEM =
            ITEMS.register("portal_block", () -> new BlockItem(PORTAL_BLOCK.get(),
                new Item.Properties()));

    public static final RegistryObject<BlockEntityType<PortalBlockEntity>> PORTAL_BE =
            BLOCK_ENTITIES.register("portal_block", () -> BlockEntityType.Builder
                .of(PortalBlockEntity::new, PORTAL_BLOCK.get()).build(null));
}
