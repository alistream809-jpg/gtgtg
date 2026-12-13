package com.mindcraft.ai;

import java.util.regex.*;

/** Keyword command parser used ONLY when no AI provider is configured. English + Turkish. */
public final class Offline {
    public static Reply parse(String raw) {
        String s = raw.toLowerCase();
        Reply r = new Reply();
        boolean holdW = s.contains("eline al") || s.contains("tut ") || s.endsWith("tut") || s.contains("equip") || s.contains("hold") || s.contains("kuşan") || s.contains("kusan");
        if (holdW && (s.contains("silah") || s.contains("gun") || s.contains("weapon"))) { r.actions.add(Reply.act("equip", "item", "gun")); r.say = "OK. " + Lang.t("offline"); return r; }
        if (holdW && (s.contains("kılıç") || s.contains("sword"))) { r.actions.add(Reply.act("equip", "item", "sword")); r.say = "OK. " + Lang.t("offline"); return r; }
        if (s.contains("skin") || s.contains("giy") || s.contains("kıyafet") || s.contains("görünüm") || s.contains("change") || s.contains("değiştir") || s.contains("ol")) {
            Skins.Skin k = Skins.findInText(s);
            if (k != null) { r.actions.add(Reply.act("skin", "name", k.id())); r.say = "OK. " + Lang.t("offline"); return r; }
        }
        boolean buildW = s.contains("yap") || s.contains("inşa") || s.contains("insa") || s.contains("build") || s.contains("kur") || s.contains("construct");
        if (buildW) {
            java.util.regex.Pattern ev = java.util.regex.Pattern.compile("(^|\\s)(ev|evi|evim|house|home|cabin|kulübe|kulube)(\\s|$)");
            String tpl = s.contains("kule") || s.contains("tower") ? "tower" : s.contains("duvar") || s.contains("wall") ? "wall" : s.contains("piramit") || s.contains("pyramid") ? "pyramid" : ev.matcher(s).find() ? "house" : null;
            if (tpl != null) {
                com.google.gson.JsonObject b = Reply.act("build", "template", tpl);
                b.addProperty("size", s.contains("büyük") || s.contains("large") || s.contains("big") ? "large" : s.contains("küçük") || s.contains("small") ? "small" : "medium");
                if (s.contains("taş") || s.contains("stone")) { b.addProperty("wall", "stone_bricks"); b.addProperty("roof", "stone_brick_stairs"); b.addProperty("pillar", "stone_bricks"); b.addProperty("floor", "stone_bricks"); }
                else if (s.contains("tuğla") || s.contains("brick")) { b.addProperty("wall", "bricks"); b.addProperty("roof", "brick_stairs"); }
                else if (s.contains("kum") || s.contains("sand")) { b.addProperty("wall", "sandstone"); b.addProperty("roof", "sandstone_stairs"); b.addProperty("pillar", "cut_sandstone"); }
                r.actions.add(b); r.say = "OK. " + Lang.t("offline"); return r;
            }
        }
        if (s.contains("geri al") || s.contains("undo")) { r.actions.add(Reply.act("undo_build")); r.say = "OK. " + Lang.t("offline"); return r; }
        boolean atk = s.contains("saldır") || s.contains("saldir") || s.contains("attack") || s.contains("dövüş");
        boolean noAtk = s.contains("saldırma") || s.contains("saldirma") || s.contains("don't attack") || s.contains("dont attack") || s.contains("stop attack") || s.contains("vazgeç");
        if (atk && !noAtk && (s.contains("oyuncu") || s.contains("player") || s.contains("bana") || s.contains("beni") || s.contains(" me"))) {
            r.actions.add(Reply.act("attack_players", "value", "true")); r.say = "OK. " + Lang.t("offline"); return r;
        }
        Matcher m = Pattern.compile("(\\d+)").matcher(s);
        int num = m.find() ? Integer.parseInt(m.group(1)) : -1;
        boolean neg = s.contains("stop") || s.contains("don't") || s.contains("dont") || s.contains("etme") || s.contains("dur ") || s.endsWith("dur");
        if (s.contains("health") || s.contains("can")&&num>=0 && s.contains("ayarla")) {
            if (num >= 0) r.actions.add(Reply.act("set_health", "value", num));
        } else if (s.contains("heal") || s.contains("iyileş")) r.actions.add(Reply.act("heal"));
        else if (s.contains("pickaxe") || s.contains("kazma")) r.actions.add(Reply.act("craft", "item", (s.contains("stone") || s.contains("taş")) ? "stone_pickaxe" : "wooden_pickaxe", "count", 1));
        else if (s.contains("axe") || s.contains("balta")) r.actions.add(Reply.act("craft", "item", (s.contains("stone") || s.contains("taş")) ? "stone_axe" : "wooden_axe", "count", 1));
        else if (s.contains("sword") || s.contains("kılıç")) r.actions.add(Reply.act("craft", "item", (s.contains("stone") || s.contains("taş")) ? "stone_sword" : "wooden_sword", "count", 1));
        else if (s.contains("stand") || s.contains("kalk")) r.actions.add(Reply.act("stand"));
        else if (s.contains("sit") || s.contains("otur")) r.actions.add(Reply.act("sit"));
        else if (s.contains("follow") || s.contains("takip")) r.actions.add(Reply.act(neg ? "stay" : "follow"));
        else if (s.contains("come") || s.contains("buraya gel") || s.contains("return") || s.contains("dön")) r.actions.add(Reply.act("come"));
        else if (s.contains("stay") || s.contains("bekle")) r.actions.add(Reply.act("stay"));
        else if (s.contains("protect") || s.contains("koru")) r.actions.add(Reply.act("protect"));
        else if (s.contains("don't attack") || s.contains("saldırma") || s.contains("stop fight")) r.actions.add(Reply.act("passive"));
        else if (s.contains("attack") || s.contains("saldır")) r.actions.add(Reply.act("attack_hostile"));
        else if (s.contains("give") || s.contains("ver")) r.actions.add(Reply.act("give_items"));
        else if (s.contains("explore") || s.contains("keşfet")) r.actions.add(Reply.act("explore"));
        else if (s.contains("cancel") || s.contains("iptal") || neg) r.actions.add(Reply.act("cancel"));
        else if (s.contains("stone") || s.contains("taş") || s.contains("cobble")) r.actions.add(Reply.act("collect", "what", "cobblestone", "count", num > 0 ? num : 16));
        else if (s.contains("wood") || s.contains("log") || s.contains("tree") || s.contains("odun") || s.contains("ağaç") || s.contains("tree")) r.actions.add(Reply.act("collect", "what", "log", "count", num > 0 ? num : 8));
        r.say = r.actions.isEmpty() ? Lang.t("unknown") + " " + Lang.t("offline") : "OK. " + Lang.t("offline");
        return r;
    }
    private Offline() {}
}
