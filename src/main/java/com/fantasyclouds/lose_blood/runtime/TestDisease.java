package com.fantasyclouds.lose_blood.runtime;

import com.fantasyclouds.lose_blood.LoseBlood;
import com.fantasyclouds.lose_blood.data.DiseaseType;
import com.fantasyclouds.lose_blood.data.RoleProfile;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;

import java.util.Map;

/** Marker effect only: no damage, attribute modifiers or tick gameplay. */
final class TestDisease extends StatusEffect {
    private static final Map<String, DiseaseType.Field> FIELDS =
            DiseaseType.TYPES.get(DiseaseType.TEST_ID).fields();

    private static final RegistryEntry<StatusEffect> EFFECT = Registry.registerReference(
            Registries.STATUS_EFFECT, LoseBlood.id("test_disease"), new TestDisease());

    private TestDisease() { super(StatusEffectCategory.NEUTRAL, 0xCE4167); }

    static void register() { /* Initialize EFFECT before Minecraft freezes its registries. */ }

    static double threshold(RoleProfile profile) { return value(profile, "threshold"); }

    static int trigger(ServerPlayerEntity player, RoleProfile profile, double lossRatio) {
        if (lossRatio < threshold(profile)) return 0;
        int duration = (int) value(profile, "duration_ticks");
        player.removeStatusEffect(EFFECT);
        player.addStatusEffect(new StatusEffectInstance(EFFECT, duration, 0, false, true, true));
        return duration;
    }

    static void clear(ServerPlayerEntity player) { player.removeStatusEffect(EFFECT); }

    static int remaining(ServerPlayerEntity player) {
        StatusEffectInstance instance = player.getStatusEffect(EFFECT);
        return instance == null ? 0 : instance.getDuration();
    }

    private static double value(RoleProfile profile, String name) {
        double fallback = FIELDS.get(name).defaultValue();
        return profile == null ? fallback : profile.disease(DiseaseType.TEST_ID).getOrDefault(name, fallback);
    }
}
