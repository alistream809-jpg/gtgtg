package com.mindcraft.ai.client;

import com.mindcraft.ai.AiNpcEntity;
import com.mindcraft.ai.Net;
import com.mindcraft.ai.Skins;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;

/** Skin picker: one card per skin (face preview + name). The big preview on the left is the live NPC. */
public class SkinScreen extends Screen {
    private final int npcId;
    private final Screen parent;
    private static final int CW = 72, CH = 92;

    public SkinScreen(int npcId, Screen parent) { super(Component.translatable("gui.mindcraftai.skins_title")); this.npcId = npcId; this.parent = parent; }

    private int cols() { return Math.max(1, Math.min(Skins.ALL.size(), (width - 190) / (CW + 8))); }
    private int cx(int i) { int c = cols(); return 170 + (i % c) * (CW + 8); }
    private int cy(int i) { return 36 + (i / cols()) * (CH + 8); }

    @Override protected void init() {
        for (int i = 0; i < Skins.ALL.size(); i++) {
            String id = Skins.ALL.get(i).id();
            addRenderableWidget(Button.builder(Component.literal(Skins.ALL.get(i).name()), b -> Net.CH.sendToServer(new Net.ChatC2S(npcId, 1, "skin:" + id)))
                    .bounds(cx(i), cy(i) + CH - 20, CW, 18).build());
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.mindcraftai.back"), b -> minecraft.setScreen(parent)).bounds(width / 2 - 40, height - 28, 80, 20).build());
    }

    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(0, 0, width, height, 0xFF0B0B12);
        g.drawCenteredString(font, title, width / 2, 12, 0xFFFFFFFF);
        AiNpcEntity n = minecraft != null && minecraft.level != null && minecraft.level.getEntity(npcId) instanceof AiNpcEntity e ? e : null;
        if (n != null) InventoryScreen.renderEntityInInventoryFollowsMouse(g, 80, 160, 60, (float) (80 - mx), (float) (80 - my), n);
        for (int i = 0; i < Skins.ALL.size(); i++) {
            Skins.Skin k = Skins.ALL.get(i);
            int x = cx(i), y = cy(i);
            boolean sel = n != null && n.skinId().equals(k.id());
            g.fill(x, y, x + CW, y + CH, sel ? 0xFF2E7D32 : 0xFF171722);
            g.fill(x + 1, y + 1, x + CW - 1, y + CH - 1, 0xFF1E1E2C);
            var tex = Skins.texture(k.id());
            g.blit(tex, x + 12, y + 8, 48, 48, 8f, 8f, 8, 8, 64, 64);   // face
            g.blit(tex, x + 12, y + 8, 48, 48, 40f, 8f, 8, 8, 64, 64);  // hat layer
        }
        super.render(g, mx, my, pt);
    }

    @Override public boolean mouseClicked(double mx, double my, int btn) {
        if (super.mouseClicked(mx, my, btn)) return true;
        for (int i = 0; i < Skins.ALL.size(); i++)
            if (mx >= cx(i) && mx < cx(i) + CW && my >= cy(i) && my < cy(i) + CH - 20) { Net.CH.sendToServer(new Net.ChatC2S(npcId, 1, "skin:" + Skins.ALL.get(i).id())); return true; }
        return false;
    }
    @Override public boolean isPauseScreen() { return false; }
}
