package com.hqallx.dimcontrol.portal;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.UUID;

public class PortalBlockEntity extends BlockEntity {
    private String boundDimension;
    private BlockPos boundPos = BlockPos.ZERO;
    private UUID owner;
    private AccessMode accessMode = AccessMode.PUBLIC;

    public PortalBlockEntity(BlockPos pos, BlockState state) {
        super(PortalRegistry.PORTAL_BE.get(), pos, state);
    }

    public String getBoundDimension() { return boundDimension; }
    public void setBoundDimension(String v) { this.boundDimension = v; setChanged(); }
    public BlockPos getBoundPos() { return boundPos; }
    public void setBoundPos(BlockPos v) { this.boundPos = v; setChanged(); }
    public UUID getOwner() { return owner; }
    public void setOwner(UUID v) { this.owner = v; setChanged(); }
    public AccessMode getAccessMode() { return accessMode; }
    public void setAccessMode(AccessMode v) { this.accessMode = v; setChanged(); }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (boundDimension != null) tag.putString("boundDimension", boundDimension);
        tag.putInt("boundX", boundPos.getX());
        tag.putInt("boundY", boundPos.getY());
        tag.putInt("boundZ", boundPos.getZ());
        if (owner != null) tag.putUUID("owner", owner);
        tag.putString("accessMode", accessMode.name());
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        boundDimension = tag.contains("boundDimension") ? tag.getString("boundDimension") : null;
        boundPos = new BlockPos(tag.getInt("boundX"), tag.getInt("boundY"), tag.getInt("boundZ"));
        owner = tag.hasUUID("owner") ? tag.getUUID("owner") : null;
        accessMode = tag.contains("accessMode")
                ? AccessMode.valueOf(tag.getString("accessMode")) : AccessMode.PUBLIC;
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
