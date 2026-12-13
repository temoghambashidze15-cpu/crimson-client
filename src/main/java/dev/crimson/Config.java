package dev.crimson;

import com.google.gson.*;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.*;
import java.util.*;

public class Config {
    static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("crimson");
    public static String profile = "default";
    public static int openKey = 344, closeKey = 344; // Right Shift

    public static void save() {
        JsonObject root = new JsonObject(), mods = new JsonObject();
        root.addProperty("openKey", openKey);
        root.addProperty("closeKey", closeKey);
        for (Module m : Crimson.MODULES) {
            JsonObject o = new JsonObject();
            o.addProperty("on", m.on); o.addProperty("bg", m.bg); o.addProperty("key", m.key);
            o.addProperty("x", m.x); o.addProperty("y", m.y);
            mods.add(m.name, o);
        }
        root.add("modules", mods);
        try {
            Files.createDirectories(DIR);
            Files.writeString(DIR.resolve(profile + ".json"), root.toString());
            Files.writeString(DIR.resolve("active.txt"), profile);
        } catch (Exception e) { System.err.println("Crimson save failed: " + e); }
    }

    static void start() {
        try { profile = Files.readString(DIR.resolve("active.txt")).trim(); } catch (Exception ignored) {}
        load(profile);
    }

    static void load(String name) {
        profile = name;
        try {
            JsonObject root = JsonParser.parseString(Files.readString(DIR.resolve(name + ".json"))).getAsJsonObject();
            openKey = root.get("openKey").getAsInt();
            closeKey = root.get("closeKey").getAsInt();
            JsonObject mods = root.getAsJsonObject("modules");
            for (Module m : Crimson.MODULES) {
                JsonObject o = mods.getAsJsonObject(m.name);
                if (o == null) continue;
                m.on = o.get("on").getAsBoolean(); m.bg = o.get("bg").getAsBoolean(); m.key = o.get("key").getAsInt();
                m.x = o.get("x").getAsInt(); m.y = o.get("y").getAsInt();
            }
        } catch (Exception ignored) {} // first run: keep defaults
    }

    static void nextProfile() {
        save();
        List<String> all = new ArrayList<>();
        try (var files = Files.list(DIR)) {
            files.map(p -> p.getFileName().toString()).filter(n -> n.endsWith(".json")).sorted()
                 .forEach(n -> all.add(n.substring(0, n.length() - 5)));
        } catch (Exception ignored) {}
        if (!all.isEmpty()) load(all.get((all.indexOf(profile) + 1) % all.size()));
        save();
    }

    static void newProfile() {
        save();
        int i = 2;
        while (Files.exists(DIR.resolve("profile" + i + ".json"))) i++;
        profile = "profile" + i;
        save();
    }

    static void reset() { defaults(); save(); }

    static void defaults() {
        openKey = closeKey = 344;
        for (int i = 0; i < Crimson.MODULES.size(); i++) {
            Module m = Crimson.MODULES.get(i);
            m.on = false; m.bg = true; m.key = -1; m.x = 4 + (i % 3) * 120; m.y = 4 + (i / 3) * 22;
        }
    }
}
