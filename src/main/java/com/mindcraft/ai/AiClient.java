package com.mindcraft.ai;

import com.google.gson.*;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.*;

/** Async HTTP client. Never called on the main thread for blocking IO. The API key is only ever put in a request header. */
public final class AiClient {
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private static final ExecutorService EX = Executors.newFixedThreadPool(2, r -> {
        Thread t = new Thread(r, "mindcraft-ai"); t.setDaemon(true); return t;
    });

    private record Cfg(String provider, String model, String endpoint, String key, double temp, int maxTokens, int timeout) {}

    /** msgs: {role("user"|"assistant"), text}. Returns raw model text. */
    public static CompletableFuture<String> chat(String system, List<String[]> msgs) {
        Cfg c = new Cfg(AiConfig.PROVIDER.get(), AiConfig.MODEL.get(), AiConfig.ENDPOINT.get().trim(), AiConfig.API_KEY.get().trim(),
                AiConfig.TEMPERATURE.get(), AiConfig.MAX_TOKENS.get(), AiConfig.TIMEOUT.get());
        return CompletableFuture.supplyAsync(() -> {
            try { return c.provider.equals("gemini") ? gemini(c, system, msgs) : c.provider.equals("anthropic") ? anthropic(c, system, msgs) : openai(c, system, msgs); }
            catch (java.net.http.HttpTimeoutException e) { throw new CompletionException(new RuntimeException("Request timed out")); }
            catch (java.net.ConnectException e) { throw new CompletionException(new RuntimeException("Cannot connect (no internet or wrong endpoint)")); }
            catch (RuntimeException e) { throw e; }
            catch (Exception e) { throw new CompletionException(new RuntimeException(e.getClass().getSimpleName() + ": " + e.getMessage())); }
        }, EX);
    }

    private static String openai(Cfg c, String system, List<String[]> msgs) throws Exception {
        boolean oa = c.provider.equals("openai");
        String url;
        if (oa) url = "https://api.openai.com/v1/chat/completions";
        else {
            url = c.endpoint;
            if (url.isEmpty()) throw new RuntimeException("No endpoint configured");
            if (!url.endsWith("/chat/completions")) url = url.replaceAll("/+$", "") + "/chat/completions";
        }
        boolean reasoning = c.model.startsWith("o") || c.model.startsWith("gpt-5");
        JsonObject body = new JsonObject();
        body.addProperty("model", c.model);
        JsonArray ms = new JsonArray();
        ms.add(msg("system", system));
        for (String[] m : msgs) ms.add(msg(m[0], m[1]));
        body.add("messages", ms);
        if (!reasoning) body.addProperty("temperature", c.temp);
        body.addProperty(oa ? "max_completion_tokens" : "max_tokens", reasoning ? c.maxTokens * 6 : c.maxTokens);
        if (oa) { JsonObject rf = new JsonObject(); rf.addProperty("type", "json_object"); body.add("response_format", rf); }
        HttpRequest.Builder rb = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(c.timeout))
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body.toString()));
        if (!c.key.isEmpty()) rb.header("Authorization", "Bearer " + c.key);
        JsonObject o = send(rb.build());
        return o.getAsJsonArray("choices").get(0).getAsJsonObject().getAsJsonObject("message").get("content").getAsString();
    }

    private static String anthropic(Cfg c, String system, List<String[]> msgs) throws Exception {
        JsonObject body = new JsonObject();
        body.addProperty("model", c.model);
        body.addProperty("max_tokens", c.maxTokens);
        body.addProperty("temperature", Math.min(1.0, c.temp));
        body.addProperty("system", system);
        JsonArray ms = new JsonArray();
        for (String[] m : msgs) ms.add(msg(m[0], m[1]));
        body.add("messages", ms);
        HttpRequest req = HttpRequest.newBuilder(URI.create("https://api.anthropic.com/v1/messages")).timeout(Duration.ofSeconds(c.timeout))
                .header("Content-Type", "application/json").header("x-api-key", c.key).header("anthropic-version", "2023-06-01")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
        JsonObject o = send(req);
        StringBuilder sb = new StringBuilder();
        for (var e : o.getAsJsonArray("content")) { JsonObject b = e.getAsJsonObject(); if (b.has("text")) sb.append(b.get("text").getAsString()); }
        return sb.toString();
    }

    private static String gemini(Cfg c, String system, List<String[]> msgs) throws Exception {
        String url = "https://generativelanguage.googleapis.com/v1beta/models/" + c.model + ":generateContent";
        JsonObject body = new JsonObject();
        body.add("systemInstruction", parts(null, system));
        JsonArray contents = new JsonArray();
        for (String[] m : msgs) contents.add(parts(m[0].equals("assistant") ? "model" : "user", m[1]));
        body.add("contents", contents);
        JsonObject gc = new JsonObject();
        gc.addProperty("temperature", c.temp);
        gc.addProperty("maxOutputTokens", c.maxTokens * 4);
        gc.addProperty("responseMimeType", "application/json");
        if (c.model.startsWith("gemini-4")) { // Gemini 4 thinks at HIGH by default (slow, eats the output budget): use LOW for NPC chat
            JsonObject th = new JsonObject(); th.addProperty("thinkingLevel", "low"); gc.add("thinkingConfig", th);
        }
        body.add("generationConfig", gc);
        HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(c.timeout))
                .header("Content-Type", "application/json").header("x-goog-api-key", c.key)
                .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
        JsonObject o = send(req);
        return o.getAsJsonArray("candidates").get(0).getAsJsonObject().getAsJsonObject("content")
                .getAsJsonArray("parts").get(0).getAsJsonObject().get("text").getAsString();
    }

    private static JsonObject send(HttpRequest req) throws Exception {
        HttpResponse<String> r = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
        if (r.statusCode() / 100 != 2) {
            String b = r.body() == null ? "" : r.body().replaceAll("\\s+", " ");
            String hint = r.statusCode() == 401 || r.statusCode() == 403 ? " (invalid API key / no access)" : r.statusCode() == 429 ? " (rate limit / quota)" : "";
            throw new RuntimeException("HTTP " + r.statusCode() + hint + ": " + b.substring(0, Math.min(160, b.length())));
        }
        return JsonParser.parseString(r.body()).getAsJsonObject();
    }

    private static JsonObject msg(String role, String text) {
        JsonObject o = new JsonObject(); o.addProperty("role", role); o.addProperty("content", text); return o;
    }

    private static JsonObject parts(String role, String text) {
        JsonObject o = new JsonObject();
        if (role != null) o.addProperty("role", role);
        JsonArray a = new JsonArray(); JsonObject p = new JsonObject(); p.addProperty("text", text); a.add(p);
        o.add("parts", a);
        return o;
    }
    private AiClient() {}
}
