package com.mindcraft.ai;

import net.minecraftforge.common.ForgeConfigSpec;

/** COMMON config lives in config/mindcraftai-common.toml on the machine running the server. It is never synced to clients. */
public final class AiConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.ConfigValue<String> PROVIDER, MODEL, ENDPOINT, API_KEY, LANGUAGE;
    public static final ForgeConfigSpec.DoubleValue TEMPERATURE, FOLLOW_DISTANCE, DETECT_DISTANCE, SPEED;
    public static final ForgeConfigSpec.IntValue MAX_TOKENS, TIMEOUT, MAX_NPCS, HISTORY, HEALTH_CAP, MIN_REQUEST_MS;
    public static final ForgeConfigSpec.BooleanValue ALLOW_COMBAT, REGEN, ATTACK_OWNER, TACZ_SHOOT, TACZ_INF_AMMO, ALLOW_BUILD, BUILD_CLEAR_SITE, TACZ_FALLBACK;
    public static final ForgeConfigSpec.IntValue BUILD_PER_TICK, BUILD_MAX_BLOCKS;
    public static final ForgeConfigSpec.DoubleValue TACZ_FALLBACK_DMG;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("ai");
        PROVIDER = b.comment("openai | gemini | anthropic | custom | local").define("provider", "openai");
        MODEL = b.define("model", "gpt-4o-mini");
        ENDPOINT = b.comment("For custom/local: OpenAI-compatible URL, e.g. http://localhost:11434/v1/chat/completions").define("endpoint", "");
        API_KEY = b.comment("Your API key. Stays on the server, never sent to clients.").define("apiKey", "");
        TEMPERATURE = b.defineInRange("creativity", 0.7, 0.0, 2.0);
        MAX_TOKENS = b.defineInRange("responseLength", 500, 50, 4000);
        TIMEOUT = b.defineInRange("timeoutSeconds", 30, 5, 120);
        MIN_REQUEST_MS = b.defineInRange("minMillisBetweenRequests", 1500, 0, 60000);
        LANGUAGE = b.comment("en | tr").define("language", "en");
        b.pop().push("npc");
        MAX_NPCS = b.defineInRange("maxNpcsPerPlayer", 5, 1, 50);
        HISTORY = b.comment("Chat history entries sent to the AI / kept in memory").defineInRange("memoryCapacity", 24, 4, 100);
        FOLLOW_DISTANCE = b.defineInRange("followDistance", 4.0, 2.0, 20.0);
        DETECT_DISTANCE = b.defineInRange("detectionDistance", 14.0, 4.0, 48.0);
        SPEED = b.defineInRange("movementSpeed", 0.3, 0.1, 0.6);
        ALLOW_COMBAT = b.define("allowCombat", true);
        REGEN = b.define("regeneration", true);
        ATTACK_OWNER = b.comment("When 'attack players' is on, also attack the owner (survival only)").define("attackOwnerWhenAggressive", true);
        TACZ_SHOOT = b.comment("NPC fires TACZ guns it holds (needs TACZ installed)").define("taczShoot", true);
        ALLOW_BUILD = b.comment("NPCs may build structures").define("allowBuilding", true);
        BUILD_PER_TICK = b.comment("Blocks placed per tick while building").defineInRange("buildBlocksPerTick", 6, 1, 64);
        BUILD_MAX_BLOCKS = b.comment("Max blocks per structure").defineInRange("buildMaxBlocks", 8000, 100, 30000);
        BUILD_CLEAR_SITE = b.comment("Clear trees/terrain inside the building area first").define("buildClearSite", true);
        TACZ_FALLBACK = b.comment("If the TACZ API fails, the NPC still hurts targets with a built-in gunshot").define("taczFallbackShot", true);
        TACZ_FALLBACK_DMG = b.defineInRange("taczFallbackDamage", 4.0, 1.0, 20.0);
        TACZ_INF_AMMO = b.comment("NPC guns never run out of ammo").define("taczInfiniteAmmo", true);
        HEALTH_CAP = b.defineInRange("maxHealthCap", 100, 1, 1000);
        b.pop();
        SPEC = b.build();
    }

    public static boolean needsKey() { String p = PROVIDER.get(); return p.equals("openai") || p.equals("gemini") || p.equals("anthropic"); }

    public static boolean online() {
        if (needsKey()) return !API_KEY.get().isBlank();
        return !ENDPOINT.get().isBlank();
    }

    public static String status() {
        if (!online()) return needsKey() ? "No API key - offline keyword mode" : "No endpoint - offline keyword mode";
        return PROVIDER.get() + " / " + MODEL.get();
    }

    private AiConfig() {}
}
