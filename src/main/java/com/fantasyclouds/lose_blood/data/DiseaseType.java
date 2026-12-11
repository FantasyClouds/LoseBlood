package com.fantasyclouds.lose_blood.data;

import com.fantasyclouds.lose_blood.LoseBlood;
import net.minecraft.util.Identifier;

import java.util.Map;

/** Code-defined disease types expose only their explicitly tunable parameters. */
public record DiseaseType(Identifier id, Map<String, Field> fields) {
    public static final Identifier TEST_ID = LoseBlood.id("test");
    public static final Map<Identifier, DiseaseType> TYPES = Map.of(TEST_ID,
            new DiseaseType(TEST_ID, Map.of(
                    "threshold", new Field(0, 1, 0.25, false),
                    "duration_ticks", new Field(1, 1200, 120, true))));

    public DiseaseType {
        fields = Map.copyOf(fields);
    }

    public record Field(double min, double max, double defaultValue, boolean integer) {
        public double validate(double value, String path) {
            if (!Double.isFinite(value) || value < min || value > max || (integer && value != Math.rint(value))) {
                throw new IllegalArgumentException(path + " must be " + (integer ? "an integer " : "")
                        + "between " + min + " and " + max);
            }
            return value;
        }
    }
}
