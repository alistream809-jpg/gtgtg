package com.mindcraft.ai.client;

import com.mindcraft.ai.NpcMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

public class NpcInvScreen extends AbstractContainerScreen<NpcMenu> {
    public NpcInvScreen(NpcMenu m, Inventory inv, Component title) {
        super(m, inv, title);
        imageWidth = 176; imageHeight = 194; titleLabelY = 6; inventoryLabelY = 100;
    }

    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        super.render(g, mx, my, pt);
        renderTooltip(g, mx, my);
    }

    @Override protected void renderLabels(GuiGraphics g, int mx, int my) {
        super.renderLabels(g, mx, my);
        g.drawString(font, Component.translatable("gui.mindcraftai.backpack"), 8, 34, 0x404040, false);
    }

    @Override protected void renderTooltip(GuiGraphics g, int x, int y) {
        if (hoveredSlot != null && hoveredSlot.index < 6 && !hoveredSlot.hasItem())
            g.renderTooltip(font, Component.translatable("gui.mindcraftai.eq." + hoveredSlot.index), x, y);
        else super.renderTooltip(g, x, y);
    }

    @Override protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFFC6C6C6);
        g.fill(x, y, x + imageWidth, y + 1, 0xFFFFFFFF); g.fill(x, y, x + 1, y + imageHeight, 0xFFFFFFFF);
        g.fill(x + imageWidth - 1, y, x + imageWidth, y + imageHeight, 0xFF555555); g.fill(x, y + imageHeight - 1, x + imageWidth, y + imageHeight, 0xFF555555);
        for (Slot s : menu.slots) {
            g.fill(x + s.x - 1, y + s.y - 1, x + s.x + 17, y + s.y + 17, 0xFF373737);
            g.fill(x + s.x, y + s.y, x + s.x + 17, y + s.y + 17, 0xFFFFFFFF);
            g.fill(x + s.x, y + s.y, x + s.x + 16, y + s.y + 16, 0xFF8B8B8B);
        }
        InventoryScreen.renderEntityInInventoryFollowsMouse(g, x + 148, y + 42, 17, (float) (x + 148 - mx), (float) (y - 10 - my), menu.npc);
    }
}
