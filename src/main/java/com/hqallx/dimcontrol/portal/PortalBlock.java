package com.hqallx.dimcontrol.portal;

import com.hqallx.dimcontrol.DimControlMod;
import com.hqallx.dimcontrol.network.PacketHandler;
import com.hqallx.dimcontrol.network.PortalBindOpenPacket;
import com.hqallx.dimcontrol.network.PortalTeleportRequestPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = DimControlMod.MOD_ID)
public class PortalBlock extends BaseEntityBlock {

    public PortalBlock(Properties properties) {
        super(properties);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PortalBlockEntity(pos, state);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos,
                                  Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof PortalBlockEntity portal) {
                if (portal.getBoundDimension() == null) {
                    PacketHandler.INSTANCE.sendToServer(new PortalBindOpenPacket(pos));
                } else {
                    PacketHandler.INSTANCE.sendToServer(new PortalTeleportRequestPacket(pos));
                }
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public ItemStack getCloneItemStack(BlockGetter level, BlockPos pos, BlockState state) {
        ItemStack stack = new ItemStack(PortalRegistry.PORTAL_ITEM.get());
        BlockEntity be = level.getBlockEntity(pos);
        if (be instanceof PortalBlockEntity portal) {
            CompoundTag tag = new CompoundTag();
            portal.saveAdditional(tag);
            stack.getOrCreateTag().put("BlockEntityTag", tag);
        }
        return stack;
    }

    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.getState().getBlock() instanceof PortalBlock) {
            Player player = event.getPlayer();
            if (!player.isCreative()) {
                event.setCanceled(true);
            }
        }
    }
}
