package com.fantasyclouds.lose_blood.editor;

import com.fantasyclouds.lose_blood.LoseBlood;
import com.fantasyclouds.lose_blood.data.*;
import com.google.gson.*;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.*;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.io.IOException;

import static net.minecraft.server.command.CommandManager.literal;

/** Server-authoritative editor. The client never writes world files directly. */
public final class EditorPackets {
    private static final int MAX_EDIT = 24_000;
    private static final int MAX_VIEW = 500_000;
    private EditorPackets() {}

    public record Open(String json) implements CustomPayload {
        public static final Id<Open> ID = new Id<>(LoseBlood.id("editor_open"));
        static final PacketCodec<RegistryByteBuf, Open> CODEC = PacketCodec.of(
                (value, buf) -> buf.writeString(value.json, MAX_VIEW), buf -> new Open(buf.readString(MAX_VIEW)));
        @Override public Id<Open> getId() { return ID; }
    }

    public record Save(String json) implements CustomPayload {
        public static final Id<Save> ID = new Id<>(LoseBlood.id("editor_save"));
        static final PacketCodec<RegistryByteBuf, Save> CODEC = PacketCodec.of(
                (value, buf) -> buf.writeString(value.json, MAX_EDIT), buf -> new Save(buf.readString(MAX_EDIT)));
        @Override public Id<Save> getId() { return ID; }
    }

    public record Result(boolean success, String message) implements CustomPayload {
        public static final Id<Result> ID = new Id<>(LoseBlood.id("editor_result"));
        static final PacketCodec<RegistryByteBuf, Result> CODEC = PacketCodec.of((value, buf) -> {
            buf.writeBoolean(value.success);
            buf.writeString(value.message, 512);
        }, buf -> new Result(buf.readBoolean(), buf.readString(512)));
        @Override public Id<Result> getId() { return ID; }
    }

    public static void init() {
        PayloadTypeRegistry.playS2C().register(Open.ID, Open.CODEC);
        PayloadTypeRegistry.playS2C().register(Result.ID, Result.CODEC);
        PayloadTypeRegistry.playC2S().register(Save.ID, Save.CODEC);
        CommandRegistrationCallback.EVENT.register((dispatcher, access, environment) ->
                dispatcher.register(literal("loseblood").then(literal("editor")
                        .requires(source -> source.hasPermissionLevel(2)).executes(context -> {
                            ServerPlayerEntity player = context.getSource().getPlayerOrThrow();
                            if (!ServerPlayNetworking.canSend(player, Open.ID)) {
                                context.getSource().sendError(Text.literal("Lose Blood editor is unavailable on this client"));
                                return 0;
                            }
                            try { ServerPlayNetworking.send(player, view(RoleStore.snapshot(player.getServer()), RoleStore.DEFAULT_ID)); }
                            catch (IllegalArgumentException e) { context.getSource().sendError(Text.literal(e.getMessage())); return 0; }
                            return 1;
                        }))));
        ServerPlayNetworking.registerGlobalReceiver(Save.ID, (payload, context) -> save(context.player(), payload));
    }

    private static void save(ServerPlayerEntity player, Save payload) {
        if (!ServerPlayNetworking.canSend(player, Result.ID)) return;
        if (!player.hasPermissionLevel(2) || !ServerPlayNetworking.canSend(player, Open.ID)) {
            ServerPlayNetworking.send(player, new Result(false, "Permission denied"));
            return;
        }
        try {
            JsonObject input = RoleProfile.object(JsonParser.parseString(payload.json), "edit");
            if (!input.has("revision") || !input.has("id") || !input.has("role")) throw new IllegalArgumentException("Incomplete edit");
            long revision = Long.parseLong(input.get("revision").getAsString());
            Identifier id = Identifier.of(input.get("id").getAsString());
            RoleProfile profile = RoleProfile.parse(RoleProfile.object(input.get("role"), "role"), RoleStore.snapshot(player.getServer()).base().get(id));
            RoleStore.Snapshot old = RoleStore.snapshot(player.getServer());
            var updated = new java.util.TreeMap<>(old.roles());
            updated.put(id, profile);
            Open next = view(new RoleStore.Snapshot(old.revision() + 1, old.base(), updated, old.overrides()), id);
            RoleStore.save(player.getServer(), revision, id, profile.toJson());
            ServerPlayNetworking.send(player, next);
            ServerPlayNetworking.send(player, new Result(true, "Saved to this world"));
        } catch (IOException e) {
            LoseBlood.LOGGER.error("Could not persist role override", e);
            ServerPlayNetworking.send(player, new Result(false, "Could not write world override; check server log"));
        } catch (RuntimeException e) {
            String message = e.getMessage() == null ? "Invalid edit" : e.getMessage();
            ServerPlayNetworking.send(player, new Result(false, message.substring(0, Math.min(message.length(), 300))));
        }
    }

    private static Open view(RoleStore.Snapshot snapshot, Identifier selected) {
        JsonObject json = new JsonObject();
        json.addProperty("revision", snapshot.revision());
        json.addProperty("selected", selected.toString());
        JsonObject roles = new JsonObject();
        new java.util.TreeMap<>(snapshot.roles()).forEach((id, profile) -> roles.add(id.toString(), profile.toJson()));
        json.add("roles", roles);
        JsonObject baseline = new JsonObject();
        new java.util.TreeMap<>(snapshot.base()).forEach((id, profile) -> baseline.add(id.toString(), profile.toJson()));
        json.add("baseline", baseline);
        JsonObject fields = new JsonObject();
        DiseaseType.TYPES.forEach((id, disease) -> {
            JsonObject definitions = new JsonObject();
            disease.fields().forEach((key, field) -> {
                JsonObject definition = new JsonObject();
                definition.addProperty("min", field.min());
                definition.addProperty("max", field.max());
                definition.addProperty("default", field.defaultValue());
                definition.addProperty("integer", field.integer());
                definitions.add(key, definition);
            });
            fields.add(id.toString(), definitions);
        });
        json.add("fields", fields);
        String text = json.toString();
        if (text.length() > MAX_VIEW) throw new IllegalArgumentException("Too many role settings for the editor packet");
        return new Open(text);
    }
}
