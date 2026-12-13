package com.mindcraft.ai;

import com.google.gson.JsonObject;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Maps validated action JSON to real entity behaviour. Callers have already checked permissions. */
public final class ActionExecutor {
    private static int num(JsonObject a, String k, int def, int lo, int hi) {
        try { return Math.max(lo, Math.min(hi, (int) Math.round(a.get(k).getAsDouble()))); } catch (Exception e) { return def; }
    }
    private static String str(JsonObject a, String k) {
        try { return a.get(k).getAsString().toLowerCase().trim(); } catch (Exception e) { return ""; }
    }

    public static void run(AiNpcEntity n, JsonObject a) {
        String orig = str(a, "type"); if (orig.isEmpty()) orig = str(a, "action");
        String type = canon(orig);
        switch (type) {
            case "follow" -> { n.setSitting(false); n.mode = AiNpcEntity.Mode.FOLLOW; }
            case "stay" -> { n.mode = AiNpcEntity.Mode.STAY; n.getNavigation().stop(); }
            case "come" -> { n.setSitting(false); n.tasks.clear(); n.tasks.add(new Tasks.GoToOwnerTask(false)); }
            case "stop", "cancel" -> { n.forcedTarget = null; n.tasks.clear(); n.setTarget(null); n.getNavigation().stop(); if (type.equals("stop")) n.mode = AiNpcEntity.Mode.STAY; }
            case "sit" -> n.setSitting(true);
            case "stand" -> n.setSitting(false);
            case "protect" -> { n.setSitting(false); n.canAttack = true; n.protectOwner = true; n.mode = AiNpcEntity.Mode.FOLLOW; }
            case "attack_hostile" -> { n.setSitting(false); n.canAttack = true; n.attackHostile = true; }
            case "passive" -> { n.attackHostile = false; n.protectOwner = false; n.attackPlayers = false; n.forcedTarget = null; n.setTarget(null); }
            case "attack_players" -> {
                boolean on = !str(a, "value").equals("false");
                n.attackPlayers = on;
                if (on) { n.setSitting(false); n.canAttack = true; }
                else if (n.getTarget() instanceof net.minecraft.world.entity.player.Player) n.setTarget(null);
            }
            case "attack" -> n.attackNamed(str(a, "target").isEmpty() ? str(a, "name") : str(a, "target"));
            case "build" -> {
                if (!AiConfig.ALLOW_BUILD.get()) throw new IllegalStateException("building is disabled in the config");
                n.setSitting(false);
                n.startBuild(Build.fromJson(a));
            }
            case "undo_build" -> { n.setSitting(false); n.tasks.add(new Tasks.UndoTask()); }
            case "goto" -> {
                if (!a.has("x") || !a.has("z")) throw new IllegalStateException("goto needs x,y,z");
                n.setSitting(false);
                n.tasks.add(new Tasks.GoToPosTask(num(a, "x", 0, -30000000, 30000000), num(a, "y", n.getBlockY(), -64, 400), num(a, "z", 0, -30000000, 30000000)));
            }
            case "equip" -> n.equipByName(str(a, "item").isEmpty() ? str(a, "name") : str(a, "item"));
            case "unequip" -> n.unequipHands();
            case "skin" -> {
                Skins.Skin k = Skins.find(str(a, "name"));
                if (k == null) throw new IllegalStateException("unknown skin '" + str(a, "name") + "'");
                n.setSkin(k.id());
            }
            case "guard" -> { n.setSitting(false); n.guardPos = n.blockPosition(); n.mode = AiNpcEntity.Mode.GUARD; n.attackHostile = true; n.canAttack = true; }
            case "explore" -> { n.setSitting(false); n.mode = AiNpcEntity.Mode.EXPLORE; }
            case "give_items" -> { n.setSitting(false); n.tasks.add(new Tasks.GoToOwnerTask(true)); }
            case "heal" -> n.setHealth(n.getMaxHealth());
            case "invulnerable" -> n.canTakeDamage = !(str(a, "value").equals("true"));
            case "set_health" -> n.setHealth(Math.max(1, Math.min(num(a, "value", 20, 1, 1000), n.getMaxHealth())));
            case "set_max_health" -> {
                int v = num(a, "value", 20, 1, AiConfig.HEALTH_CAP.get());
                n.getAttribute(Attributes.MAX_HEALTH).setBaseValue(v);
                if (n.getHealth() > v) n.setHealth(v);
            }
            case "collect" -> {
                String w0 = str(a, "what").isEmpty() ? str(a, "item") + orig : str(a, "what");
                String what = w0.contains("stone") || w0.contains("cobble") ? "cobblestone" : "log";
                n.setSitting(false);
                n.tasks.addAll(Crafting.plan(n, what, num(a, "count", 8, 1, 256)));
            }
            case "craft" -> {
                String item = str(a, "item");
                if (!Crafting.RECIPES.containsKey(item)) throw new IllegalStateException("cannot craft '" + item + "'");
                n.setSitting(false);
                n.tasks.addAll(Crafting.plan(n, item, num(a, "count", 1, 1, 64)));
            }
            default -> throw new IllegalStateException("unsupported action '" + type + "'");
        }
    }
    /** Maps the many names an AI may use for the same action onto the real ones. */
    private static String canon(String t) {
        t = t.replace('-', '_').replace(' ', '_');
        return switch (t) {
            case "follow_me", "follow_owner", "come_with_me" -> "follow";
            case "stop_following", "wait", "stay_here", "hold_position", "idle" -> "stay";
            case "come_here", "come_to_me", "go_to_owner", "return" -> "come";
            case "sit_down" -> "sit";
            case "stand_up", "get_up" -> "stand";
            case "protect_me", "defend", "defend_me", "guard_me" -> "protect";
            case "attack_mobs", "attack_monsters", "fight_hostile", "attack_enemies" -> "attack_hostile";
            case "stop_attacking", "peaceful", "calm_down", "stop_attack", "stand_down" -> "passive";
            case "kill", "fight", "shoot", "attack_target", "shoot_target", "hit" -> "attack";
            case "construct", "build_house", "make_house", "build_structure", "create_structure", "make", "blueprint", "build_tower", "build_wall" -> "build";
            case "undo", "undo_building", "demolish", "remove_build", "undo_last_build" -> "undo_build";
            case "wield", "hold", "take_out", "pull_out", "equip_item", "hold_item", "draw_weapon", "equip_weapon" -> "equip";
            case "holster", "put_away", "unwield" -> "unequip";
            case "change_skin", "set_skin", "wear" -> "skin";
            case "gather", "chop", "chop_wood", "collect_wood", "mine", "mine_stone", "collect_stone", "gather_wood", "get_wood" -> "collect";
            case "go_to", "move_to", "walk_to", "walk" -> "goto";
            default -> t;
        };
    }
    private ActionExecutor() {}
}
