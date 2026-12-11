package com.fantasyclouds.lose_blood.data;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.List;

/** Dependency-free assertions for configuration loading and edit diffs. */
public final class RoleProfileSmoke {
    public static void main(String[] args) {
        var base = RoleProfile.parse(json("{\"presentation\":[\"a\",\"b\"]}"), null);
        check(base.bloodCapacity() == 100, "default blood capacity");
        var edited = RoleProfile.parse(json("{\"diseases\":{\"lose_blood:test\":{\"threshold\":0.6}},\"presentation\":[\"b\",\"c\"]}"), base);
        check(edited.disease(DiseaseType.TEST_ID).get("threshold") == 0.6, "edited threshold");
        check(edited.disease(DiseaseType.TEST_ID).get("duration_ticks") == 120, "inherited duration");
        check(edited.presentation().equals(List.of("b", "c")), "ordered presentation");
        var diff = edited.diff(base);
        check(!diff.has("blood_capacity"), "unchanged fields not persisted");
        check(!diff.getAsJsonObject("diseases").getAsJsonObject("lose_blood:test").has("duration_ticks"), "unchanged disease field not persisted");
        check(RoleProfile.parse(diff, base).equals(edited), "override round trip");
        check(base.diff(base).isEmpty(), "reset removes overrides");
        rejects("{\"blood_capacity\":0}");
        rejects("{\"diseases\":{\"lose_blood:test\":{\"duration_ticks\":1.5}}}");
        rejects("{\"diseases\":{\"lose_blood:missing\":{}}}");
        rejects("{\"presentation\":[12]}");
        System.out.println("RoleProfile smoke checks passed");
    }

    private static JsonObject json(String text) { return JsonParser.parseString(text).getAsJsonObject(); }

    private static void rejects(String text) {
        try { RoleProfile.parse(json(text), null); }
        catch (IllegalArgumentException expected) { return; }
        throw new AssertionError("Accepted invalid input: " + text);
    }

    private static void check(boolean valid, String label) {
        if (!valid) throw new AssertionError(label);
    }
}
