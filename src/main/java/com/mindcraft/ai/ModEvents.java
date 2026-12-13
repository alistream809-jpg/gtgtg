package com.mindcraft.ai;

import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** /mindcraft ... — server-side only configuration. Safer: edit config/mindcraftai-common.toml directly (command text can appear in server logs). */
@Mod.EventBusSubscriber(modid = MindCraftAI.MODID)
public class ModEvents {
    private static void ok(CommandSourceStack s, String m) { s.sendSuccess(() -> Component.literal(m), false); }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent e) {
        e.getDispatcher().register(Commands.literal("mindcraft")
            .requires(s -> s.hasPermission(2) || s.getServer().isSingleplayer())
            .then(Commands.literal("status").executes(c -> { ok(c.getSource(), "Provider: " + AiConfig.status()); return 1; }))
            .then(Commands.literal("provider").then(Commands.argument("name", StringArgumentType.word()).executes(c -> {
                String v = StringArgumentType.getString(c, "name").toLowerCase();
                if (!List.of("openai", "gemini", "anthropic", "custom", "local").contains(v)) { c.getSource().sendFailure(Component.literal("Use: openai | gemini | anthropic | custom | local")); return 0; }
                AiConfig.PROVIDER.set(v); AiConfig.PROVIDER.save(); ok(c.getSource(), "Provider set to " + v); return 1; })))
            .then(Commands.literal("model").then(Commands.argument("name", StringArgumentType.word()).executes(c -> {
                AiConfig.MODEL.set(StringArgumentType.getString(c, "name")); AiConfig.MODEL.save(); ok(c.getSource(), "Model saved"); return 1; })))
            .then(Commands.literal("endpoint").then(Commands.argument("url", StringArgumentType.greedyString()).executes(c -> {
                String u = StringArgumentType.getString(c, "url").trim();
                if (!u.startsWith("http://") && !u.startsWith("https://")) { c.getSource().sendFailure(Component.literal("URL must start with http(s)://")); return 0; }
                AiConfig.ENDPOINT.set(u); AiConfig.ENDPOINT.save(); ok(c.getSource(), "Endpoint saved"); return 1; })))
            .then(Commands.literal("key").then(Commands.argument("apikey", StringArgumentType.greedyString()).executes(c -> {
                AiConfig.API_KEY.set(StringArgumentType.getString(c, "apikey").trim()); AiConfig.API_KEY.save(); ok(c.getSource(), "API key saved (server only)."); return 1; })))
            .then(Commands.literal("test").executes(c -> {
                CommandSourceStack src = c.getSource();
                if (!AiConfig.online()) { src.sendFailure(Component.literal("Not configured: " + AiConfig.status())); return 0; }
                ok(src, "Testing connection...");
                var server = src.getServer();
                AiClient.chat("Reply with exactly this JSON: {\"say\":\"ok\"}", java.util.Collections.singletonList(new String[]{"user", "ping"})).whenComplete((r, err) -> server.execute(() -> {
                    if (err != null) { Throwable t = err.getCause() != null ? err.getCause() : err; src.sendFailure(Component.literal("Connection FAILED: " + t.getMessage())); }
                    else ok(src, "Connection OK (" + AiConfig.PROVIDER.get() + " / " + AiConfig.MODEL.get() + ")");
                }));
                return 1; })));
    }
}
