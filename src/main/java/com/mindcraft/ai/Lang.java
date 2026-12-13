package com.mindcraft.ai;

public final class Lang {
    public static String t(String k) {
        boolean tr = AiConfig.LANGUAGE.get().equalsIgnoreCase("tr");
        return switch (k) {
            case "done" -> tr ? "Görev tamamlandı!" : "Task complete!";
            case "fail" -> tr ? "Görev başarısız: " : "Task failed: ";
            case "noperm" -> tr ? "Sadece sahibim bana komut verebilir." : "Only my owner can command me.";
            case "wait" -> tr ? "Biraz bekle, hâlâ düşünüyorum." : "One moment, I'm still thinking.";
            case "offline" -> tr ? "(çevrimdışı anahtar kelime modu - doğal sohbet için API anahtarı ekle)" : "(offline keyword mode - add an API key for natural conversation)";
            case "unknown" -> tr ? "Bunu anlayamadım." : "I didn't understand that.";
            default -> k;
        };
    }
    private Lang() {}
}
