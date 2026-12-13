package com.mindcraft.ai;

import java.util.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraftforge.registries.ForgeRegistries;

/** Real inventory-based crafting + dependency planner. Simplification: a crafting_table ITEM in inventory is required for tools (not placed). */
public final class Crafting {
    public record Recipe(int yield, Map<String, Integer> in, boolean table) {}

    public static final Map<String, Item> ITEMS = new HashMap<>();
    public static final Map<String, Recipe> RECIPES = new HashMap<>();
    static {
        ITEMS.put("stick", Items.STICK); ITEMS.put("cobblestone", Items.COBBLESTONE); ITEMS.put("crafting_table", Items.CRAFTING_TABLE);
        ITEMS.put("wooden_pickaxe", Items.WOODEN_PICKAXE); ITEMS.put("wooden_axe", Items.WOODEN_AXE); ITEMS.put("wooden_sword", Items.WOODEN_SWORD);
        ITEMS.put("stone_pickaxe", Items.STONE_PICKAXE); ITEMS.put("stone_axe", Items.STONE_AXE); ITEMS.put("stone_sword", Items.STONE_SWORD);
        RECIPES.put("planks", new Recipe(4, Map.of("log", 1), false));
        RECIPES.put("stick", new Recipe(4, Map.of("planks", 2), false));
        RECIPES.put("crafting_table", new Recipe(1, Map.of("planks", 4), false));
        RECIPES.put("wooden_pickaxe", new Recipe(1, Map.of("planks", 3, "stick", 2), true));
        RECIPES.put("wooden_axe", new Recipe(1, Map.of("planks", 3, "stick", 2), true));
        RECIPES.put("wooden_sword", new Recipe(1, Map.of("planks", 2, "stick", 1), true));
        RECIPES.put("stone_pickaxe", new Recipe(1, Map.of("cobblestone", 3, "stick", 2), true));
        RECIPES.put("stone_axe", new Recipe(1, Map.of("cobblestone", 3, "stick", 2), true));
        RECIPES.put("stone_sword", new Recipe(1, Map.of("cobblestone", 2, "stick", 1), true));
    }

    public static boolean craft(AiNpcEntity n, String item, int crafts) {
        Recipe r = RECIPES.get(item);
        if (r == null || crafts < 1) return false;
        if (r.table && n.count("crafting_table") < 1) return false;
        for (var e : r.in.entrySet()) if (n.count(e.getKey()) < e.getValue() * crafts) return false;
        ItemStack logType = ItemStack.EMPTY;
        for (var e : r.in.entrySet()) {
            ItemStack t = n.consume(e.getKey(), e.getValue() * crafts);
            if (e.getKey().equals("log")) logType = t;
        }
        Item out = item.equals("planks") ? planksFor(logType) : ITEMS.get(item);
        n.give(new ItemStack(out, r.yield * crafts));
        return true;
    }

    private static Item planksFor(ItemStack log) {
        if (!log.isEmpty()) {
            ResourceLocation k = ForgeRegistries.ITEMS.getKey(log.getItem());
            if (k != null) {
                String p = k.getPath().replace("_log", "_planks").replace("_stem", "_planks").replace("_wood", "_planks");
                Item it = ForgeRegistries.ITEMS.getValue(new ResourceLocation(k.getNamespace(), p));
                if (it != null && it != Items.AIR) return it;
            }
        }
        return Items.OAK_PLANKS;
    }

    /** Builds an ordered task list: what must be collected / crafted so that npc ends up with `qty` more of `goal`. */
    public static List<Tasks.Task> plan(AiNpcEntity n, String goal, int qty) {
        Map<String, Integer> sim = new HashMap<>();
        for (String k : List.of("log", "planks", "stick", "cobblestone", "crafting_table", "wooden_pickaxe", "wooden_axe", "wooden_sword", "stone_pickaxe", "stone_axe", "stone_sword"))
            sim.put(k, n.count(k));
        List<Tasks.Task> out = new ArrayList<>();
        ensure(goal, sim.getOrDefault(goal, 0) + qty, sim, out, 0);
        return out;
    }

    private static void ensure(String item, int qty, Map<String, Integer> sim, List<Tasks.Task> out, int depth) {
        if (depth > 8) throw new IllegalStateException("recipe too deep");
        int have = sim.getOrDefault(item, 0);
        if (have >= qty) return;
        int missing = qty - have;
        if (item.equals("log")) { out.add(new Tasks.CollectTask("log", missing)); sim.merge("log", missing, Integer::sum); return; }
        if (item.equals("cobblestone")) {
            if (sim.getOrDefault("wooden_pickaxe", 0) + sim.getOrDefault("stone_pickaxe", 0) < 1) ensure("wooden_pickaxe", 1, sim, out, depth + 1);
            out.add(new Tasks.CollectTask("cobblestone", missing)); sim.merge("cobblestone", missing, Integer::sum); return;
        }
        Recipe r = RECIPES.get(item);
        if (r == null) throw new IllegalStateException("unknown item: " + item);
        int crafts = (missing + r.yield - 1) / r.yield;
        if (r.table) ensure("crafting_table", 1, sim, out, depth + 1);
        for (var e : r.in.entrySet()) {
            ensure(e.getKey(), e.getValue() * crafts, sim, out, depth + 1);
            sim.merge(e.getKey(), -e.getValue() * crafts, Integer::sum);
        }
        out.add(new Tasks.CraftTask(item, crafts));
        sim.merge(item, crafts * r.yield, Integer::sum);
    }
    private Crafting() {}
}
