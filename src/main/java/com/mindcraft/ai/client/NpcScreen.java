package com.mindcraft.ai.client;

import com.mindcraft.ai.Net;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.LivingEntity;

public class NpcScreen extends Screen {
    private Net.StateS2C st;
    private EditBox input;
    private int scroll;
    private static final int LW = 170;

    public NpcScreen(Net.StateS2C s) { super(Component.literal("MindCraft AI")); this.st = s; }
    public int npcId() { return st.id; }
    public void update(Net.StateS2C s) { this.st = s; }

    private Button attackBtn;

    @Override protected void init() {
        input = new EditBox(font, LW + 18, height - 30, width - LW - 90, 20, Component.empty());
        input.setMaxLength(400);
        addRenderableWidget(input);
        setInitialFocus(input);
        addRenderableWidget(Button.builder(Component.translatable("gui.mindcraftai.send"), b -> send()).bounds(width - 66, height - 30, 56, 20).build());
        String[][] cmds = {{"follow", "follow"}, {"stay", "stay"}, {"sit", "toggle_sit"}, {"protect", "protect"}, {"passive", "passive"}, {"cancel", "cancel"}, {"give", "give_items"}};
        int bw = (LW - 16) / 2, by = Math.max(120, Math.min(156, height - 112));
        for (int i = 0; i < cmds.length; i++) {
            String c = cmds[i][1];
            addRenderableWidget(Button.builder(Component.translatable("gui.mindcraftai." + cmds[i][0]), b -> Net.CH.sendToServer(new Net.ChatC2S(st.id, 1, c)))
                    .bounds(10 + (i % 2) * (bw + 4), by + (i / 2) * 20, bw, 18).build());
        }
        int i = cmds.length;
        attackBtn = addRenderableWidget(Button.builder(Component.empty(), b -> Net.CH.sendToServer(new Net.ChatC2S(st.id, 1, "toggle_attack")))
                .bounds(10 + (i % 2) * (bw + 4), by + (i / 2) * 20, bw, 18).build());
        i++;
        addRenderableWidget(Button.builder(Component.translatable("gui.mindcraftai.skins"), b -> minecraft.setScreen(new SkinScreen(st.id, this)))
                .bounds(10 + (i % 2) * (bw + 4), by + (i / 2) * 20, bw, 18).build());
        i++;
        addRenderableWidget(Button.builder(Component.translatable("gui.mindcraftai.inventory"), b -> Net.CH.sendToServer(new Net.ChatC2S(st.id, 1, "inventory")))
                .bounds(10 + (i % 2) * (bw + 4), by + (i / 2) * 20, bw, 18).build());
    }

    private void send() {
        String t = input.getValue().trim();
        if (t.isEmpty()) return;
        Net.CH.sendToServer(new Net.ChatC2S(st.id, 0, t));
        input.setValue(""); scroll = 0;
    }

    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(0, 0, width, height, 0xFF0B0B12);
        g.fill(6, 6, LW + 6, height - 6, 0xFF171722);
        g.fill(LW + 12, 6, width - 6, height - 38, 0xFF13131B);
        if (minecraft != null && minecraft.level != null && minecraft.level.getEntity(st.id) instanceof LivingEntity le)
            InventoryScreen.renderEntityInInventoryFollowsMouse(g, 6 + LW / 2, 100, 38, (float) (6 + LW / 2 - mx), (float) (50 - my), le);
        g.drawString(font, st.name, 12, 106, 0xFFFFFFFF);
        g.drawString(font, "HP " + (int) st.hp + " / " + (int) st.maxHp, 12, 118, 0xFFFF6B6B);
        g.drawString(font, Component.translatable("gui.mindcraftai.doing"), 12, 130, 0xFF8888AA);
        g.drawString(font, font.plainSubstrByWidth(st.activity, LW - 12), 12, 141, 0xFFCCCCEE);
        attackBtn.setMessage(Component.translatable(st.aggro ? "gui.mindcraftai.attack_on" : "gui.mindcraftai.attack_off").withStyle(st.aggro ? ChatFormatting.RED : ChatFormatting.WHITE));
        g.drawString(font, font.plainSubstrByWidth("AI: " + st.status, width - LW - 40), LW + 20, 11, st.status.startsWith("No ") ? 0xFFFFAA55 : 0xFF66DD88);

        int w = width - LW - 40;
        List<FormattedCharSequence> rows = new ArrayList<>(); List<Integer> cols = new ArrayList<>();
        for (String line : st.lines) {
            int col = line.startsWith("You: ") ? 0xFF9FD4FF : line.startsWith("[system]") ? 0xFFFFAA55 : 0xFFE8E8E8;
            for (FormattedCharSequence s : font.split(Component.literal(line), w)) { rows.add(s); cols.add(col); }
        }
        if (st.busy) { rows.add(Component.literal("Thinking" + ".".repeat((int) (System.currentTimeMillis() / 400 % 4))).getVisualOrderText()); cols.add(0xFF888899); }
        scroll = Math.max(0, Math.min(scroll, Math.max(0, rows.size() - 5)));
        int y = height - 52;
        for (int i = rows.size() - 1 - scroll; i >= 0 && y > 24; i--, y -= 11) g.drawString(font, rows.get(i), LW + 20, y, cols.get(i));
        super.render(g, mx, my, pt);
    }

    @Override public boolean mouseScrolled(double mx, double my, double d) { scroll += d > 0 ? 1 : -1; return true; }
    @Override public boolean keyPressed(int k, int sc, int m) {
        if ((k == 257 || k == 335) && input.isFocused()) { send(); return true; }
        return super.keyPressed(k, sc, m);
    }
    @Override public boolean isPauseScreen() { return false; }
}
