package me.mzy.tawami.assets.jbeam;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import me.mzy.tawami.simulation.physics.LampCircuit;
import me.mzy.tawami.simulation.physics.LampCircuit.Signal;
import me.mzy.tawami.simulation.physics.LampCircuit.Term;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Bind only documented simple functions from the assembled selection. Never execute vehicle scripts. */
public final class GlowMapCompiler {
    private GlowMapCompiler() {}

    public static void load(JsonObject assembly, LampCircuit lamps) {
        lamps.clear();
        JsonElement map = assembly.get("glowMap");
        if (!(map instanceof JsonObject definitions)) return;
        for (var entry : definitions.entrySet()) {
            String name = entry.getKey().trim();
            if (name.isEmpty() || !(entry.getValue() instanceof JsonObject definition)) continue;
            List<Term> terms = new ArrayList<>();
            JsonElement function = definition.get("simpleFunction");
            if (function instanceof JsonObject weights) {
                for (var part : weights.entrySet()) {
                    add(terms, part.getKey(), number(part.getValue()));
                }
            } else {
                add(terms, text(function), 1);
            }
            double maximum = definition.get("materialEmissiveScaling") instanceof JsonObject scaling
                    ? number(scaling.get("on_max")) : 0;
            lamps.bind(name, text(definition.get("off")), text(definition.get("on")),
                    text(definition.get("on_intense")), maximum, terms);
        }
    }

    private static void add(List<Term> terms, String key, double weight) {
        if (key == null || weight == 0) return;
        try {
            terms.add(new Term(Signal.valueOf(key.trim().toUpperCase(Locale.ROOT)), weight));
        } catch (IllegalArgumentException unknown) {
            // Unsupported electrics contribute zero. Other terms remain independent.
        }
    }

    private static String text(JsonElement field) {
        if (field == null || !field.isJsonPrimitive() || !field.getAsJsonPrimitive().isString()) return null;
        String value = field.getAsString().trim();
        return value.isEmpty() ? null : value;
    }

    private static double number(JsonElement field) {
        if (field == null || !field.isJsonPrimitive() || !field.getAsJsonPrimitive().isNumber()) return 0;
        double value = field.getAsDouble();
        return Double.isFinite(value) ? value : 0;
    }
}
