package com.fantasyclouds.lose_blood.data;

import com.fantasyclouds.lose_blood.LoseBlood;
import com.fantasyclouds.lose_blood.runtime.BloodRuntime;
import com.google.gson.*;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.resource.ResourceManager;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Identifier;
import net.minecraft.util.WorldSavePath;

import java.io.IOException;
import java.nio.file.*;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

/** One validated snapshot per running world. Mutations run on the server thread. */
public final class RoleStore {
    public static final Identifier DEFAULT_ID = LoseBlood.id("baseline");
    private static final String DIRECTORY = "lose_blood/roles";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Map<MinecraftServer, Snapshot> WORLDS = new ConcurrentHashMap<>();
    private static final RoleProfile FALLBACK = RoleProfile.parse(new JsonObject(), null);

    private RoleStore() {}

    public static void init() {
        ServerLifecycleEvents.SERVER_STARTED.register(server -> reload(server, server.getResourceManager()));
        ServerLifecycleEvents.END_DATA_PACK_RELOAD.register((server, resources, success) -> {
            if (success) reload(server, resources);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(WORLDS::remove);
    }

    public static Snapshot snapshot(MinecraftServer server) {
        return WORLDS.getOrDefault(server, new Snapshot(0, Map.of(DEFAULT_ID, FALLBACK), Map.of(DEFAULT_ID, FALLBACK), Map.of()));
    }

    public static RoleProfile get(MinecraftServer server, Identifier id) { return snapshot(server).roles.get(id); }

    private static void reload(MinecraftServer server, ResourceManager resources) {
        try {
            var base = new TreeMap<Identifier, RoleProfile>();
            for (var entry : resources.findResources(DIRECTORY, id -> id.getPath().endsWith(".json")).entrySet()) {
                var resource = entry.getKey();
                String path = resource.getPath();
                Identifier id = Identifier.of(resource.getNamespace(), path.substring(DIRECTORY.length() + 1, path.length() - 5));
                try (var reader = entry.getValue().getReader()) {
                    base.put(id, RoleProfile.parse(RoleProfile.object(JsonParser.parseReader(reader), id.toString()), null));
                } catch (RuntimeException | IOException e) {
                    throw new IllegalArgumentException(id + " (" + entry.getValue().getPackId() + "): " + e.getMessage(), e);
                }
            }
            base.putIfAbsent(DEFAULT_ID, FALLBACK);
            var overrides = new LinkedHashMap<Identifier, JsonObject>();
            Path file = file(server);
            if (Files.isRegularFile(file)) {
                try (var reader = Files.newBufferedReader(file)) {
                    for (var entry : RoleProfile.object(JsonParser.parseReader(reader), "world overrides").entrySet()) {
                        overrides.put(Identifier.of(entry.getKey()), RoleProfile.object(entry.getValue(), entry.getKey()));
                    }
                }
            }
            Snapshot next = merge(snapshot(server).revision + 1, base, overrides);
            publish(server, next);
        } catch (RuntimeException | IOException e) {
            LoseBlood.LOGGER.error("Role reload rejected; retaining previous settings: {}", e.getMessage(), e);
            for (var player : server.getPlayerManager().getPlayerList()) {
                if (player.hasPermissionLevel(2)) player.sendMessage(net.minecraft.text.Text.literal("[Lose Blood] Role reload rejected: " + e.getMessage()));
            }
        }
    }

    public static void save(MinecraftServer server, long revision, Identifier id, JsonObject json) throws IOException {
        Snapshot current = snapshot(server);
        if (current.revision != revision) throw new IllegalArgumentException("Settings changed; reopen the editor before saving");
        RoleProfile base = current.base.get(id);
        if (base == null) throw new IllegalArgumentException("Unknown role: " + id);
        var overrides = new LinkedHashMap<>(current.overrides);
        JsonObject diff = RoleProfile.parse(json, base).diff(base);
        if (diff.isEmpty()) overrides.remove(id); else overrides.put(id, diff);
        Snapshot next = merge(current.revision + 1, current.base, overrides);
        Path file = file(server);
        Files.createDirectories(file.getParent());
        Path temp = Files.createTempFile(file.getParent(), "roles-", ".tmp");
        try {
            JsonObject output = new JsonObject();
            overrides.forEach((key, value) -> output.add(key.toString(), value));
            Files.writeString(temp, GSON.toJson(output));
            try { Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException e) { Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING); }
        } finally { Files.deleteIfExists(temp); }
        publish(server, next);
    }

    private static Snapshot merge(long revision, Map<Identifier, RoleProfile> base, Map<Identifier, JsonObject> overrides) {
        var merged = new TreeMap<>(base);
        overrides.forEach((id, json) -> {
            if (base.containsKey(id)) {
                try { merged.put(id, RoleProfile.parse(json, base.get(id))); }
                catch (IllegalArgumentException e) { throw new IllegalArgumentException(id + " (world override): " + e.getMessage(), e); }
            }
        });
        return new Snapshot(revision, Map.copyOf(base), Map.copyOf(merged), Map.copyOf(overrides));
    }

    private static void publish(MinecraftServer server, Snapshot snapshot) {
        WORLDS.put(server, snapshot);
        BloodRuntime.refreshOnlinePlayers(server);
        LoseBlood.LOGGER.info("Applied {} role profiles (revision {})", snapshot.roles.size(), snapshot.revision);
    }

    private static Path file(MinecraftServer server) {
        return server.getSavePath(WorldSavePath.ROOT).resolve("data/lose_blood/role_overrides.json");
    }

    public record Snapshot(long revision, Map<Identifier, RoleProfile> base, Map<Identifier, RoleProfile> roles,
                           Map<Identifier, JsonObject> overrides) {}
}
