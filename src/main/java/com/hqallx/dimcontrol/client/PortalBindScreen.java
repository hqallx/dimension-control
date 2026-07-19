package com.hqallx.dimcontrol.client;

import com.hqallx.dimcontrol.network.PacketHandler;
import com.hqallx.dimcontrol.network.PortalBindPacket;
import com.hqallx.dimcontrol.portal.AccessMode;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * 传送门绑定 GUI（仅客户端）。
 * 从 ClientDimListCache 读取可用维度列表填充建议。
 */
public class PortalBindScreen extends Screen {
    private final BlockPos blockPos;
    private EditBox dimensionBox;
    private EditBox xBox, yBox, zBox;
    private AccessMode accessMode = AccessMode.PUBLIC;

    public PortalBindScreen(BlockPos blockPos) {
        super(Component.literal("绑定传送门"));
        this.blockPos = blockPos;
    }

    @Override
    protected void init() {
        int cx = this.width / 2;
        int cy = this.height / 2;

        dimensionBox = new EditBox(this.font, cx - 100, cy - 60, 200, 20, Component.literal("维度名"));
        dimensionBox.setMaxLength(32);
        List<String> dims = ClientDimListCache.getDimensionNames();
        if (!dims.isEmpty()) {
            dimensionBox.setSuggestion(dims.get(0));
        }
        addWidget(dimensionBox);

        xBox = new EditBox(this.font, cx - 100, cy - 30, 60, 20, Component.literal("X"));
        xBox.setValue("0");
        yBox = new EditBox(this.font, cx - 30, cy - 30, 60, 20, Component.literal("Y"));
        yBox.setValue("64");
        zBox = new EditBox(this.font, cx + 40, cy - 30, 60, 20, Component.literal("Z"));
        zBox.setValue("0");
        addWidget(xBox);
        addWidget(yBox);
        addWidget(zBox);

        addRenderableWidget(Button.builder(Component.literal("PUBLIC"), b -> {
            // 循环切换访问模式
            switch (accessMode) {
                case PUBLIC: accessMode = AccessMode.OWNER_ONLY; break;
                case OWNER_ONLY: accessMode = AccessMode.OP_ONLY; break;
                case OP_ONLY: accessMode = AccessMode.PUBLIC; break;
            }
            b.setMessage(Component.literal(accessMode.name()));
        }).bounds(cx - 100, cy, 200, 20).build());

        addRenderableWidget(Button.builder(Component.literal("绑定"), b -> {
            submitBind();
        }).bounds(cx - 100, cy + 30, 90, 20).build());

        addRenderableWidget(Button.builder(Component.literal("取消"), b -> {
            this.onClose();
        }).bounds(cx + 10, cy + 30, 90, 20).build());
    }

    private void submitBind() {
        String dim = dimensionBox.getValue();
        if (dim.isEmpty()) return;
        int x, y, z;
        try {
            x = Integer.parseInt(xBox.getValue());
            y = Integer.parseInt(yBox.getValue());
            z = Integer.parseInt(zBox.getValue());
        } catch (NumberFormatException e) {
            return;
        }
        PacketHandler.INSTANCE.sendToServer(new PortalBindPacket(
                blockPos, dim, new BlockPos(x, y, z), accessMode.name().toLowerCase()));
        this.onClose();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(graphics);
        dimensionBox.render(graphics, mouseX, mouseY, partialTick);
        xBox.render(graphics, mouseX, mouseY, partialTick);
        yBox.render(graphics, mouseX, mouseY, partialTick);
        zBox.render(graphics, mouseX, mouseY, partialTick);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
