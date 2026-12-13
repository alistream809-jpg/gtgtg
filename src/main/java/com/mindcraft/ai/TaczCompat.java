package com.mindcraft.ai;

import com.mojang.logging.LogUtils;
import java.lang.reflect.Method;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

/** Optional Timeless and Classics Zero (TACZ) support through reflection: no compile-time dependency, safe if TACZ is missing. */
public final class TaczCompat {
    private static Boolean ready;
    private static Class<?> IGUN;
    private static Method FROM, SHOOT, DRAW, BOLT;
    private static int fails;

    public static boolean loaded() { return ModList.get().isLoaded("tacz"); }

    private static synchronized boolean init() {
        if (ready != null) return ready;
        ready = false;
        if (!loaded()) return false;
        try {
            IGUN = Class.forName("com.tacz.guns.api.item.IGun");
            Class<?> op = Class.forName("com.tacz.guns.api.entity.IGunOperator");
            FROM = op.getMethod("fromLivingEntity", LivingEntity.class);
            for (Method m : op.getMethods()) {
                Class<?>[] p = m.getParameterTypes();
                String n = m.getName();
                if (n.equals("shoot") && p.length >= 2 && p.length <= 3 && Supplier.class.isAssignableFrom(p[0]) && Supplier.class.isAssignableFrom(p[1])
                        && (p.length == 2 || p[2] == long.class) && (SHOOT == null || p.length < SHOOT.getParameterCount())) SHOOT = m;
                else if (n.equals("draw") && p.length == 1) DRAW = m;
                else if (n.equals("bolt") && p.length == 0) BOLT = m;
            }
            ready = FROM != null && SHOOT != null;
        } catch (Throwable t) {
            LogUtils.getLogger().warn("[MindCraftAI] TACZ found but its API could not be hooked: {}", t.toString());
        }
        return ready;
    }

    public static boolean usable() { return fails < 8 && init(); }

    public static boolean isGun(ItemStack s) {
        if (s.isEmpty() || !loaded()) return false;
        if (init() && IGUN.isInstance(s.getItem())) return true;
        ResourceLocation k = ForgeRegistries.ITEMS.getKey(s.getItem());
        return k != null && k.getNamespace().equals("tacz") && k.getPath().contains("gun");
    }

    private static String lastRes = ""; private static int logged;

    /** Makes the NPC fire its main-hand gun. Draws the gun first (TACZ needs that), then shoots. Returns true if a shot went off. */
    public static boolean shoot(AiNpcEntity n, float pitch, float yaw) {
        if (!usable()) return false;
        try {
            ItemStack g = n.getMainHandItem();
            if (AiConfig.TACZ_INF_AMMO.get()) {
                CompoundTag t = g.getOrCreateTag();
                if (t.getInt("GunCurrentAmmoCount") < 3) t.putInt("GunCurrentAmmoCount", 30);
                if (!t.getBoolean("HasBulletInBarrel")) t.putBoolean("HasBulletInBarrel", true);
            }
            Object op = FROM.invoke(null, n);
            if (n.drawnGun != g) {
                if (DRAW != null) DRAW.invoke(op, (Supplier<ItemStack>) n::getMainHandItem);
                n.drawnGun = g; n.drawWait = 4;
                return false;
            }
            if (n.drawWait > 0) { n.drawWait--; return false; }
            Supplier<Float> ps = () -> pitch, ys = () -> yaw;
            Object res = SHOOT.getParameterCount() == 3 ? SHOOT.invoke(op, ps, ys, System.currentTimeMillis()) : SHOOT.invoke(op, ps, ys);
            String r = String.valueOf(res);
            if (!r.equals(lastRes) && logged++ < 40) { lastRes = r; LogUtils.getLogger().info("[MindCraftAI] TACZ shoot result: {}", r); }
            if (r.contains("NOT_DRAW")) n.drawnGun = ItemStack.EMPTY;
            else if (r.contains("NEED_BOLT") && BOLT != null) BOLT.invoke(op);
            return r.contains("SUCCESS");
        } catch (Throwable t) {
            if (++fails == 1 || fails == 8) LogUtils.getLogger().warn("[MindCraftAI] TACZ shoot failed ({}): {}", fails, String.valueOf(t.getCause() != null ? t.getCause() : t));
            return false;
        }
    }
    private TaczCompat() {}
}
