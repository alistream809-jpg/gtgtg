package com.mindcraft.ai.client;

import com.mindcraft.ai.Net;
import net.minecraft.client.Minecraft;

public final class ClientHooks {
    public static void state(Net.StateS2C m) {
        Minecraft mc = Minecraft.getInstance();
        if (m.open) mc.setScreen(new NpcScreen(m));
        else if (mc.screen instanceof NpcScreen s && s.npcId() == m.id) s.update(m);
    }
    private ClientHooks() {}
}
