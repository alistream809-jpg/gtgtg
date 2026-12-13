package com.mindcraft.ai.client;

import com.mindcraft.ai.MindCraftAI;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = MindCraftAI.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) { e.registerEntityRenderer(MindCraftAI.NPC.get(), AiNpcRenderer::new); }

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent e) { e.enqueueWork(() -> MenuScreens.register(MindCraftAI.NPC_MENU.get(), NpcInvScreen::new)); }
}
