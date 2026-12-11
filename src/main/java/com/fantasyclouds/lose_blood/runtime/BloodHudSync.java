package com.fantasyclouds.lose_blood.runtime;

import com.fantasyclouds.lose_blood.LoseBlood;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.network.ServerPlayerEntity;

/** Private player state: only the owning client receives the current fill fraction. */
public record BloodHudSync(double fraction) implements CustomPayload {
    public static final Id<BloodHudSync> ID = new Id<>(LoseBlood.id("blood_hud"));
    private static final PacketCodec<RegistryByteBuf, BloodHudSync> CODEC = PacketCodec.of(
            (value, buffer) -> buffer.writeDouble(value.fraction), buffer -> new BloodHudSync(buffer.readDouble()));

    public static void register() {
        PayloadTypeRegistry.playS2C().register(ID, CODEC);
    }

    static void send(ServerPlayerEntity player, BloodPlayerData data) {
        if (ServerPlayNetworking.canSend(player, ID)) {
            ServerPlayNetworking.send(player, new BloodHudSync(1.0 - data.lossRatio()));
        }
    }

    @Override public Id<BloodHudSync> getId() { return ID; }
}
