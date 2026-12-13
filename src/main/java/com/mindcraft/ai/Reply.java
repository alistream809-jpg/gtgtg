package com.mindcraft.ai;

import com.google.gson.*;
import java.util.*;

public final class Reply {
    public String say = "";
    public final List<JsonObject> actions = new ArrayList<>();
    public final List<String> remember = new ArrayList<>();

    public static Reply parse(String raw) {
        Reply r = new Reply();
        String t = raw == null ? "" : raw.trim();
        int a = t.indexOf('{'), b = t.lastIndexOf('}');
        if (a >= 0 && b > a) {
            try {
                JsonObject o = JsonParser.parseString(t.substring(a, b + 1)).getAsJsonObject();
                if (o.has("say") && o.get("say").isJsonPrimitive()) r.say = o.get("say").getAsString();
                if (o.has("actions") && o.get("actions").isJsonArray())
                    for (JsonElement e : o.getAsJsonArray("actions")) { if (e.isJsonObject()) r.actions.add(e.getAsJsonObject()); else if (e.isJsonPrimitive()) r.actions.add(act(e.getAsString())); }
                if (o.has("action")) { JsonElement e = o.get("action"); if (e.isJsonObject()) r.actions.add(e.getAsJsonObject()); else if (e.isJsonPrimitive()) r.actions.add(act(e.getAsString())); }
                if (o.has("remember") && o.get("remember").isJsonArray())
                    for (JsonElement e : o.getAsJsonArray("remember")) if (e.isJsonPrimitive()) r.remember.add(e.getAsString());
                return r;
            } catch (Exception ignored) { }
        }
        r.say = t;
        return r;
    }

    public static JsonObject act(String type, Object... kv) {
        JsonObject o = new JsonObject();
        o.addProperty("type", type);
        for (int i = 0; i + 1 < kv.length; i += 2) {
            if (kv[i + 1] instanceof Number n) o.addProperty((String) kv[i], n);
            else o.addProperty((String) kv[i], String.valueOf(kv[i + 1]));
        }
        return o;
    }
}
