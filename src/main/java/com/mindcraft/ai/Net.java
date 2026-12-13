package com.mindcraft.ai;

import java.util.*;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public final class Net {
    private static final String V = "1";
    public static final SimpleChannel CH = NetworkRegistry.newSimpleChannel(new ResourceLocation(MindCraftAI.MODID, "main"), () -> V, V::equals, V::equals);
    private static boolean done;

    public static void init() {
        if (done) return; done = true;
        int i = 0;
        CH.registerMessage(i++, ChatC2S.class, ChatC2S::encode, ChatC2S::decode, ChatC2S::handle);
        CH.registerMessage(i++, StateS2C.class, StateS2C::encode, StateS2C::decode, StateS2C::handle);
    }

    /** kind 0 = chat text, kind 1 = button command. Server re-validates distance and ownership. */
    public static class ChatC2S {
        final int id, kind; final String text;
        public ChatC2S(int id, int kind, String text) { this.id = id; this.kind = kind; this.text = text; }
        static void encode(ChatC2S m, FriendlyByteBuf b) { b.writeInt(m.id); b.writeInt(m.kind); b.writeUtf(m.text, 512); }
        static ChatC2S decode(FriendlyByteBuf b) { return new ChatC2S(b.readInt(), b.readInt(), b.readUtf(512)); }
        static void handle(ChatC2S m, Supplier<NetworkEvent.Context> c) {
            NetworkEvent.Context ctx = c.get();
            ctx.enqueueWork(() -> {
                ServerPlayer p = ctx.getSender();
                if (p == null) return;
                Entity e = p.level().getEntity(m.id);
                if (!(e instanceof AiNpcEntity n) || p.distanceToSqr(n) > 1024) return;
                if (!n.canControl(p)) return;
                if (m.kind == 0) n.handleChat(p, m.text.trim()); else n.handleButton(p, m.text);
            });
            ctx.setPacketHandled(true);
        }
    }

    public static class StateS2C {
        public final int id; public final boolean open, busy, aggro; public final String name, activity, status, skin; public final float hp, maxHp; public final List<String> lines;
        public StateS2C(int id, boolean open, boolean busy, String name, float hp, float maxHp, String activity, String status, boolean aggro, String skin, List<String> lines) {
            this.id = id; this.open = open; this.busy = busy; this.name = name; this.hp = hp; this.maxHp = maxHp; this.activity = activity; this.status = status; this.aggro = aggro; this.skin = skin; this.lines = lines;
        }
        static void encode(StateS2C m, FriendlyByteBuf b) {
            b.writeInt(m.id); b.writeBoolean(m.open); b.writeBoolean(m.busy); b.writeUtf(m.name, 64); b.writeFloat(m.hp); b.writeFloat(m.maxHp);
            b.writeUtf(m.activity, 128); b.writeUtf(m.status, 128); b.writeBoolean(m.aggro); b.writeUtf(m.skin, 64); b.writeVarInt(m.lines.size());
            for (String s : m.lines) b.writeUtf(s, 2000);
        }
        static StateS2C decode(FriendlyByteBuf b) {
            int id = b.readInt(); boolean open = b.readBoolean(), busy = b.readBoolean(); String name = b.readUtf(64); float hp = b.readFloat(), mh = b.readFloat();
            String act = b.readUtf(128), st = b.readUtf(128); boolean ag = b.readBoolean(); String sk = b.readUtf(64); int n = b.readVarInt(); List<String> l = new ArrayList<>();
            for (int i = 0; i < n; i++) l.add(b.readUtf(2000));
            return new StateS2C(id, open, busy, name, hp, mh, act, st, ag, sk, l);
        }
        static void handle(StateS2C m, Supplier<NetworkEvent.Context> c) {
            NetworkEvent.Context ctx = c.get();
            ctx.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.mindcraft.ai.client.ClientHooks.state(m)));
            ctx.setPacketHandled(true);
        }
    }
    private Net() {}
}
