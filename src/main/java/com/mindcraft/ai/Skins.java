package com.mindcraft.ai;

import java.util.*;
import net.minecraft.resources.ResourceLocation;

/** Available NPC skins. Textures live in assets/mindcraftai/textures/entity/skins/<id>.png */
public final class Skins {
    public record Skin(String id, String name) {}
    public static final List<Skin> ALL = List.of(
            new Skin("steve", "Steve"),
            new Skin("suit_glasses", "Suit Glasses"),
            new Skin("mafia_yakuza", "Mafia Yakuza"),
            new Skin("mafia_fancy", "Mafia Fancy"),
            new Skin("police", "Police"));
    private static final Map<String, ResourceLocation> CACHE = new HashMap<>();

    public static Skin byId(String id) {
        for (Skin s : ALL) if (s.id().equals(id)) return s;
        return ALL.get(0);
    }
    public static boolean exists(String id) { for (Skin s : ALL) if (s.id().equals(id)) return true; return false; }

    public static synchronized ResourceLocation texture(String id) {
        if (!exists(id) || id.equals("steve")) return new ResourceLocation("textures/entity/player/wide/steve.png");
        return CACHE.computeIfAbsent(id, k -> new ResourceLocation(MindCraftAI.MODID, "textures/entity/skins/" + k + ".png"));
    }

    /** Fuzzy lookup from a skin id/name given by the AI or typed text (EN + TR keywords). Returns null if nothing matches. */
    public static Skin find(String q) {
        if (q == null) return null;
        String s = q.toLowerCase().trim().replace(' ', '_').replace('-', '_');
        for (Skin k : ALL) if (k.id().equals(s)) return k;
        return findInText(q);
    }

    public static Skin findInText(String text) {
        String s = text.toLowerCase();
        if (s.contains("police") || s.contains("polis") || s.contains("cop")) return byId("police");
        if (s.contains("yakuza")) return byId("mafia_yakuza");
        if (s.contains("fancy") || s.contains("şık") || s.contains("mafia") || s.contains("mafya")) return byId("mafia_fancy");
        if (s.contains("suit") || s.contains("glass") || s.contains("takım") || s.contains("takim") || s.contains("gözlük") || s.contains("gozluk") || s.contains("elbise")) return byId("suit_glasses");
        if (s.contains("steve") || s.contains("default") || s.contains("varsayılan")) return byId("steve");
        return null;
    }
    private Skins() {}
}
