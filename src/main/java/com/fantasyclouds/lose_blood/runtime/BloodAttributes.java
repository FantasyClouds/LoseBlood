package com.fantasyclouds.lose_blood.runtime;

import com.fantasyclouds.lose_blood.LoseBlood;
import com.fantasyclouds.lose_blood.data.RoleProfile;
import net.minecraft.entity.attribute.ClampedEntityAttribute;
import net.minecraft.entity.attribute.EntityAttribute;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.entry.RegistryEntry;

public final class BloodAttributes {
    private BloodAttributes() {}

    /** One vanilla tracked attribute; Minecraft handles sync to the client. */
    public static RegistryEntry<EntityAttribute> bloodCapacity() {
        return Entries.CAPACITY;
    }

    private static final class Entries {
        private static final RegistryEntry<EntityAttribute> CAPACITY = Registry.registerReference(
                Registries.ATTRIBUTE, LoseBlood.id("blood_capacity"),
                new ClampedEntityAttribute("attribute.name.lose_blood.blood_capacity",
                        RoleProfile.DEFAULT_CAPACITY, RoleProfile.MIN_CAPACITY, RoleProfile.MAX_CAPACITY)
                        .setTracked(true));
    }
}
