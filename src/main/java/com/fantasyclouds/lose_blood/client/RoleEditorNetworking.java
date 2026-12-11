package com.fantasyclouds.lose_blood.client;

import com.fantasyclouds.lose_blood.LoseBlood;
import com.fantasyclouds.lose_blood.editor.EditorPackets;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

/** Client play-channel wiring. Payload types and codecs are registered by the common entrypoint. */
public final class RoleEditorNetworking {
    private RoleEditorNetworking() {
    }

    public static void register() {
        ClientPlayNetworking.registerGlobalReceiver(EditorPackets.Open.ID, (payload, context) -> {
            var client = context.client();
            client.execute(() -> receiveOpen(client, payload.json()));
        });
        ClientPlayNetworking.registerGlobalReceiver(EditorPackets.Result.ID, (payload, context) -> {
            var client = context.client();
            client.execute(() -> {
                if (client.currentScreen instanceof RoleEditorScreen screen) {
                    screen.receiveResult(payload.success(), payload.message());
                }
            });
        });
    }

    private static void receiveOpen(MinecraftClient client, String json) {
        if (client.player == null) {
            return;
        }
        try {
            var snapshot = RoleEditorScreen.Snapshot.parse(json);
            if (client.currentScreen instanceof RoleEditorScreen screen) {
                screen.receiveOpen(snapshot);
            } else {
                client.setScreen(new RoleEditorScreen(snapshot));
            }
        } catch (RuntimeException exception) {
            LoseBlood.LOGGER.warn("Could not open the Lose Blood role editor", exception);
            Text error = Text.translatable("lose_blood.editor.invalid_snapshot");
            if (client.currentScreen instanceof RoleEditorScreen screen) {
                screen.snapshotError(error);
            } else {
                client.player.sendMessage(error, false);
            }
        }
    }

    static boolean canSave() {
        return ClientPlayNetworking.canSend(EditorPackets.Save.ID);
    }

    static void save(String json) {
        ClientPlayNetworking.send(new EditorPackets.Save(json));
    }
}
