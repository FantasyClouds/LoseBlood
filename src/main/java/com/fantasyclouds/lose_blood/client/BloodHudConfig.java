package com.fantasyclouds.lose_blood.client;

import com.fantasyclouds.lose_blood.LoseBlood;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Client-only position settings in GUI-scaled pixels, relative to an edge anchor. */
record BloodHudConfig(boolean enabled, Anchor anchor, int xOffset, int yOffset, boolean showNumbers) {
    enum Anchor { TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("lose_blood-client.json");
    private static final BloodHudConfig DEFAULTS = new BloodHudConfig(true, Anchor.BOTTOM_LEFT, 10, -12, true);
    private static BloodHudConfig current = DEFAULTS;

    static BloodHudConfig get() { return current; }

    private static boolean flag(com.google.gson.JsonObject json, String key, boolean fallback) {
        if (!json.has(key)) return fallback;
        var value = json.get(key).getAsJsonPrimitive();
        if (!value.isBoolean()) throw new IllegalArgumentException(key + " must be a boolean");
        return value.getAsBoolean();
    }

    private static int offset(com.google.gson.JsonObject json, String key, int fallback) {
        if (!json.has(key)) return fallback;
        var value = json.get(key).getAsJsonPrimitive();
        if (!value.isNumber()) throw new IllegalArgumentException(key + " must be an integer");
        return value.getAsBigDecimal().intValueExact();
    }

    static boolean reload() {
        try {
            if (Files.notExists(FILE)) {
                Files.createDirectories(FILE.getParent());
                Files.writeString(FILE, GSON.toJson(DEFAULTS) + "\n");
                current = DEFAULTS;
            } else {
                try (var reader = Files.newBufferedReader(FILE)) {
                    var json = com.google.gson.JsonParser.parseReader(reader).getAsJsonObject();
                    var defaults = DEFAULTS;
                    var candidate = new BloodHudConfig(
                            flag(json, "enabled", defaults.enabled),
                            json.has("anchor") ? Anchor.valueOf(json.get("anchor").getAsString()) : defaults.anchor,
                            offset(json, "xOffset", defaults.xOffset),
                            offset(json, "yOffset", defaults.yOffset),
                            flag(json, "showNumbers", defaults.showNumbers));
                    current = candidate;
                }
            }
            return true;
        } catch (IOException | RuntimeException e) {
            LoseBlood.LOGGER.warn("Invalid blood HUD configuration {}; keeping previous settings", FILE, e);
            return false;
        }
    }
}
