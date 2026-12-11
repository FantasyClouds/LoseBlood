package com.fantasyclouds.lose_blood.data;

import com.google.gson.*;
import net.minecraft.util.Identifier;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Effective immutable role settings. Player state does not belong here. */
public record RoleProfile(double bloodCapacity, Map<Identifier, Map<String, Double>> diseases,
                          List<String> presentation) {
    public static final double MIN_CAPACITY = 1, MAX_CAPACITY = 10000, DEFAULT_CAPACITY = 100;
    public static final int MAX_LINES = 20, MAX_LINE_LENGTH = 200;

    public RoleProfile {
        var copy = new LinkedHashMap<Identifier, Map<String, Double>>();
        diseases.forEach((id, values) -> copy.put(id, Map.copyOf(values)));
        diseases = Map.copyOf(copy);
        presentation = List.copyOf(presentation);
    }

    public Map<String, Double> disease(Identifier id) {
        return diseases.getOrDefault(id, Map.of());
    }

    public static RoleProfile parse(JsonObject json, RoleProfile base) {
        requireKeys(json, List.of("blood_capacity", "diseases", "presentation"), "role");
        double capacity = json.has("blood_capacity") ? new DiseaseType.Field(MIN_CAPACITY, MAX_CAPACITY,
                DEFAULT_CAPACITY, false).validate(number(json.get("blood_capacity"), "blood_capacity"), "blood_capacity")
                : base == null ? DEFAULT_CAPACITY : base.bloodCapacity;
        var values = new LinkedHashMap<Identifier, Map<String, Double>>();
        JsonObject diseaseJson = json.has("diseases") ? object(json.get("diseases"), "diseases") : new JsonObject();
        for (String key : diseaseJson.keySet()) {
            Identifier id = Identifier.tryParse(key);
            if (id == null || !id.toString().equals(key) || !DiseaseType.TYPES.containsKey(id)) {
                throw new IllegalArgumentException("Unknown disease: " + key);
            }
        }
        DiseaseType.TYPES.forEach((id, type) -> {
            JsonObject overrides = diseaseJson.has(id.toString())
                    ? object(diseaseJson.get(id.toString()), id.toString()) : new JsonObject();
            requireKeys(overrides, type.fields().keySet(), id.toString());
            var fields = new LinkedHashMap<String, Double>();
            type.fields().forEach((key, field) -> {
                String path = id + "." + key;
                double inherited = base == null ? field.defaultValue() : base.disease(id).getOrDefault(key, field.defaultValue());
                fields.put(key, overrides.has(key) ? field.validate(number(overrides.get(key), path), path) : inherited);
            });
            values.put(id, fields);
        });
        List<String> lines = base == null ? List.of() : base.presentation;
        if (json.has("presentation")) {
            if (!json.get("presentation").isJsonArray()) throw new IllegalArgumentException("presentation must be a list");
            JsonArray array = json.getAsJsonArray("presentation");
            if (array.size() > MAX_LINES) throw new IllegalArgumentException("presentation exceeds " + MAX_LINES + " lines");
            var result = new java.util.ArrayList<String>();
            for (JsonElement line : array) {
                if (!line.isJsonPrimitive() || !line.getAsJsonPrimitive().isString()
                        || line.getAsString().length() > MAX_LINE_LENGTH
                        || line.getAsString().chars().anyMatch(Character::isISOControl)) {
                    throw new IllegalArgumentException("Each presentation entry must be one line of at most " + MAX_LINE_LENGTH + " characters");
                }
                result.add(line.getAsString());
            }
            lines = result;
        }
        return new RoleProfile(capacity, values, lines);
    }

    public JsonObject toJson() { return diff(null); }

    /** Persist only values differing from the pack baseline. */
    public JsonObject diff(RoleProfile base) {
        JsonObject json = new JsonObject();
        if (base == null || bloodCapacity != base.bloodCapacity) json.addProperty("blood_capacity", bloodCapacity);
        JsonObject types = new JsonObject();
        diseases.forEach((id, values) -> {
            JsonObject fields = new JsonObject();
            values.forEach((key, value) -> {
                if (base == null || !value.equals(base.disease(id).get(key))) fields.addProperty(key, value);
            });
            if (!fields.isEmpty()) types.add(id.toString(), fields);
        });
        if (!types.isEmpty()) json.add("diseases", types);
        if (base == null || !presentation.equals(base.presentation)) {
            JsonArray lines = new JsonArray();
            presentation.forEach(lines::add);
            json.add("presentation", lines);
        }
        return json;
    }

    public static JsonObject object(JsonElement value, String path) {
        if (value == null || !value.isJsonObject()) throw new IllegalArgumentException(path + " must be an object");
        return value.getAsJsonObject();
    }

    private static double number(JsonElement value, String path) {
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException(path + " must be a number");
        }
        return value.getAsDouble();
    }

    private static void requireKeys(JsonObject object, java.util.Collection<String> keys, String path) {
        for (String key : object.keySet()) {
            if (!keys.contains(key)) throw new IllegalArgumentException("Unknown field: " + path + "." + key);
        }
    }
}
