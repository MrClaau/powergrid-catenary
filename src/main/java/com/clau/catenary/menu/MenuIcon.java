package com.clau.catenary.menu;

import com.clau.catenary.PowerGridCatenary;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.gui.AllIcons;
import net.createmod.catnip.theme.Color;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/** Icons of our own, sixteen in a row. Only for the client. */
public final class MenuIcon extends AllIcons {
    private static final ResourceLocation ATLAS = ResourceLocation.fromNamespaceAndPath(PowerGridCatenary.ID, "textures/gui/icons.png");
    private final int x;

    public MenuIcon(int index) {
        super(index, 0);
        x = 16 * index;
    }

    @Override
    public void bind() {
        RenderSystem.setShaderTexture(0, ATLAS);
    }

    @Override
    public void render(GuiGraphics graphics, int x, int y) {
        graphics.blit(ATLAS, x, y, 0, this.x, 0, 16, 16, 256, 16);
    }

    @Override
    public void render(PoseStack ms, MultiBufferSource buffer, int color) {
        var builder = buffer.getBuffer(RenderType.text(ATLAS));
        var matrix = ms.last().pose();
        Color rgb = new Color(color);
        for (int i = 0; i < 4; i++) {
            int right = i / 2, down = i == 1 || i == 2 ? 1 : 0;
            builder.addVertex(matrix, right, down, 0).setColor(rgb.getRed(), rgb.getGreen(), rgb.getBlue(), 255)
                    .setUv((x + 16 * right) / 256f, down).setLight(0xF000F0);
        }
    }
}
