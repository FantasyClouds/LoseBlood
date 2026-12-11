package com.fantasyclouds.lose_blood.runtime;

import com.fantasyclouds.lose_blood.data.RoleProfile;
import com.fantasyclouds.lose_blood.data.RoleStore;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.command.argument.IdentifierArgumentType;
import net.minecraft.entity.attribute.EntityAttributeInstance;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.Locale;

/** Server-owned role and blood state. No automatic disease or blood-loss gameplay. */
public final class BloodRuntime {
    private BloodRuntime() {}

    public static void init() {
        BloodAttributes.bloodCapacity();
        TestDisease.register();
        BloodHudSync.register();
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            refreshPlayer(server, handler.player);
            BloodHudSync.send(handler.player, data(handler.player));
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> BloodHudSync.send(newPlayer, data(newPlayer)));
        ServerPlayerEvents.COPY_FROM.register((oldPlayer, newPlayer, alive) -> {
            data(newPlayer).copyFrom(data(oldPlayer));
            refreshPlayer(newPlayer.getServerWorld().getServer(), newPlayer);
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(CommandManager.literal("loseblood")
                        .then(CommandManager.literal("status")
                                .executes(ctx -> status(ctx.getSource(), ctx.getSource().getPlayerOrThrow())))
                        .then(CommandManager.literal("role").requires(source -> source.hasPermissionLevel(2))
                                .then(CommandManager.argument("id", IdentifierArgumentType.identifier())
                                        .executes(ctx -> selectRole(ctx.getSource(), ctx.getSource().getPlayerOrThrow(),
                                                IdentifierArgumentType.getIdentifier(ctx, "id")))))
                        .then(CommandManager.literal("test").requires(source -> source.hasPermissionLevel(2))
                                .then(CommandManager.literal("reset")
                                        .executes(ctx -> reset(ctx.getSource(), ctx.getSource().getPlayerOrThrow())))
                                .then(CommandManager.argument("loss_ratio", DoubleArgumentType.doubleArg(0.0, 1.0))
                                        .executes(ctx -> test(ctx.getSource(), ctx.getSource().getPlayerOrThrow(),
                                                DoubleArgumentType.getDouble(ctx, "loss_ratio")))))));
    }

    /** Call on the server thread after publishing a validated RoleStore snapshot. */
    public static void refreshOnlinePlayers(MinecraftServer server) {
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            refreshPlayer(server, player);
        }
    }

    private static void refreshPlayer(MinecraftServer server, ServerPlayerEntity player) {
        RoleProfile profile = profile(server, data(player));
        EntityAttributeInstance capacity = player.getAttributeInstance(BloodAttributes.bloodCapacity());
        if (capacity != null) {
            capacity.setBaseValue(profile == null ? RoleProfile.DEFAULT_CAPACITY : profile.bloodCapacity());
        }
        // Relative blood volume and any active effect duration are unchanged by a role update.
    }

    private static RoleProfile profile(MinecraftServer server, BloodPlayerData playerData) {
        RoleProfile selected = RoleStore.get(server, playerData.role());
        return selected == null ? RoleStore.get(server, RoleStore.DEFAULT_ID) : selected;
    }

    private static BloodPlayerData data(ServerPlayerEntity player) {
        return ((BloodPlayerData.Access) player).loseBlood$data();
    }

    private static int status(ServerCommandSource source, ServerPlayerEntity player) {
        BloodPlayerData state = data(player);
        boolean missing = RoleStore.get(source.getServer(), state.role()) == null && !state.role().equals(RoleStore.DEFAULT_ID);
        Identifier active = missing ? RoleStore.DEFAULT_ID : state.role();
        double capacity = player.getAttributeValue(BloodAttributes.bloodCapacity());
        int remaining = TestDisease.remaining(player);
        source.sendFeedback(() -> Text.translatable("commands.lose_blood.status", active.toString(),
                format(capacity * (1.0 - state.lossRatio())), format(capacity),
                format(state.lossRatio() * 100), remaining), false);
        if (missing) {
            source.sendFeedback(() -> Text.translatable("commands.lose_blood.role.fallback", state.role().toString()), false);
        }
        RoleProfile profile = profile(source.getServer(), state);
        if (profile != null) {
            for (String line : profile.presentation()) {
                source.sendFeedback(() -> Text.literal(line), false);
            }
        }
        return 1;
    }

    private static int selectRole(ServerCommandSource source, ServerPlayerEntity player, Identifier id) {
        if (!id.equals(RoleStore.DEFAULT_ID) && RoleStore.get(source.getServer(), id) == null) {
            source.sendError(Text.translatable("commands.lose_blood.role.unknown", id.toString()));
            return 0;
        }
        data(player).setRole(id);
        refreshPlayer(source.getServer(), player);
        source.sendFeedback(() -> Text.translatable("commands.lose_blood.role.selected", id.toString()), false);
        return 1;
    }

    private static int test(ServerCommandSource source, ServerPlayerEntity player, double ratio) {
        BloodPlayerData state = data(player);
        state.setLossRatio(ratio);
        BloodHudSync.send(player, state);
        RoleProfile profile = profile(source.getServer(), state);
        int duration = TestDisease.trigger(player, profile, state.lossRatio());
        if (duration > 0) {
            source.sendFeedback(() -> Text.translatable("commands.lose_blood.test.triggered", duration), false);
        } else {
            source.sendFeedback(() -> Text.translatable("commands.lose_blood.test.below_threshold",
                    format(state.lossRatio()), format(TestDisease.threshold(profile))), false);
        }
        return 1;
    }

    private static int reset(ServerCommandSource source, ServerPlayerEntity player) {
        BloodPlayerData state = data(player);
        state.setLossRatio(0.0);
        BloodHudSync.send(player, state);
        TestDisease.clear(player);
        source.sendFeedback(() -> Text.translatable("commands.lose_blood.test.reset"), false);
        return 1;
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }
}
