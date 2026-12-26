package me.mzy.tawami.assets.material;

import com.google.gson.JsonParser;
import me.mzy.tawami.assets.jbeam.GlowMapCompiler;
import me.mzy.tawami.simulation.physics.LampCircuit;
import me.mzy.tawami.simulation.physics.LampCircuit.Control;
import me.mzy.tawami.simulation.physics.PhysicsSpecs;
import me.mzy.tawami.simulation.physics.PhysicsWorld;
import me.mzy.tawami.simulation.physics.SoftBodyVehicle;
import me.mzy.tawami.simulation.physics.electrics.ElectricSignals;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LampCircuitTest {
    @Test
    void brakeAppearsOnlyWhenCompletedStepIsPublished() {
        var world = new PhysicsWorld();
        var vehicle = new SoftBodyVehicle("quartz");
        vehicle.addNode(new PhysicsSpecs.NodeSpec("seed", 0, 0, 0, 2, 1, 1, 0, false, false, List.of()));
        vehicle.finalizePhysicsSetup();
        world.addVehicle(vehicle);
        try {
            GlowMapCompiler.load(JsonParser.parseString("""
                    {"glowMap":{"ember":{"off":"ash","on":"fire","simpleFunction":"brakelights"}}}
                    """).getAsJsonObject(), vehicle.lamps);
            vehicle.electrics.set(ElectricSignals.BRAKE_INPUT, 1);
            var step = world.simulatePreparedStep(world.prepareStep(0.01));
            assertEquals("ash", vehicle.lamps.lookup("ember").material());
            world.commitPreparedStep(step);
            assertEquals("fire", vehicle.lamps.lookup("ember").material());
            vehicle.reset();
            assertEquals("ash", vehicle.lamps.lookup("ember").material());
        } finally {
            world.removeVehicle(vehicle);
        }
        assertNull(vehicle.lamps.lookup("ember"));
    }

    private static LampCircuit circuit(String channels) {
        LampCircuit circuit = new LampCircuit();
        GlowMapCompiler.load(JsonParser.parseString("{\"glowMap\":{" + channels + "}}").getAsJsonObject(), circuit);
        return circuit;
    }

    @Test
    void continuousPedalAndVariantThresholdsAreSeparate() {
        var c = circuit("""
                "iris": {"off":"ink","on":"rose","on_intense":"ruby",
                         "simpleFunction":"brake","materialEmissiveScaling":{"on_max":0.4}}
                """);
        c.advance(0, 0.0001, false, false);
        assertEquals(new LampCircuit.Output("ink", 0), c.lookup("IRIS"));
        c.advance(0, 0.02, false, false);
        assertEquals(new LampCircuit.Output("rose", 0.05f), c.lookup("iris"));
        c.advance(0, 0.5, false, false);
        assertEquals(new LampCircuit.Output("ruby", 1), c.lookup("iris"));
        c.advance(0, Double.NaN, false, false);
        assertEquals("ink", c.lookup("iris").material());
    }

    @Test
    void hazardsPulseTogetherAndDirectionChangeRestartsOn() {
        var c = circuit("""
                "port":{"simpleFunction":"signal_L","on":"lit"},
                "starboard":{"simpleFunction":"signal_R","on":"lit"},
                "switch":{"simpleFunction":"hazard_enabled","on":"lit"},
                "pulse":{"simpleFunction":"hazard","on":"lit"}
                """);
        c.press(Control.HAZARDS);
        assertEquals(1, c.lookup("port").strength());
        int falling = 0;
        for (int tick = 0; tick < 1200; tick++) {
            float before = c.lookup("port").strength();
            c.advance(0.05, 0, false, false);
            float after = c.lookup("port").strength();
            if (after < before) falling++;
            assertEquals(after, c.lookup("starboard").strength());
            assertEquals(after, c.lookup("pulse").strength());
            assertEquals(1, c.lookup("switch").strength());
        }
        assertEquals(90, falling);
        c.press(Control.RIGHT);
        assertEquals(0, c.lookup("port").strength());
        assertEquals(1, c.lookup("starboard").strength());
        c.advance(1.0 / 3, 0, false, false);
        assertEquals(0, c.lookup("starboard").strength());
        c.press(Control.LEFT);
        assertEquals(1, c.lookup("port").strength());
        c.press(Control.LEFT);
        assertEquals(0, c.lookup("port").strength());
    }

    @Test
    void controlsAreLocalAndSignedWeightsRespectSelectedInputs() {
        String rules = """
                "prism":{"on":"mist","on_intense":"ice","simpleFunction":{"lowbeam":0.3,"highbeam":1}},
                "rim":{"on":"sun","simpleFunction":{"running":1,"signal_left_input":-1}},
                "veil":{"on":"shine","simpleFunction":"fog"},
                "back":{"on":"shine","simpleFunction":"reverse"},
                "unknown":{"on":"shine","simpleFunction":{"unbound":1,"brake":[]}}
                """;
        var c = circuit(rules);
        var other = circuit(rules);
        c.advance(0, 0, true, true);
        assertEquals(1, c.lookup("back").strength());
        assertEquals(1, c.lookup("rim").strength());
        c.press(Control.LEFT);
        assertEquals(0, c.lookup("rim").strength());
        c.press(Control.HEADLAMPS);
        assertEquals("mist", c.lookup("prism").material());
        c.press(Control.HEADLAMPS);
        assertEquals("ice", c.lookup("prism").material());
        assertEquals(0, other.lookup("prism").strength());
        c.press(Control.HEADLAMPS);
        assertEquals(0, c.lookup("prism").strength());
        c.press(Control.FOG);
        assertEquals(1, c.lookup("veil").strength());
        assertEquals(0, c.lookup("unknown").strength());
        c.reset();
        assertEquals(0, c.lookup("veil").strength());
        c.clear();
        assertNull(c.lookup("veil"));
    }

    @Test
    void emissionUsesOneActiveStageAndDoesNotWhitenAnUnpaintedSheet() {
        var json = JsonParser.parseString("""
                {"Stages":[{"emissiveFactor":[1,0,0]},
                           {"emissiveMap":"prism_mask.png","emissiveFactor":[0,0.25,1]}]}
                """).getAsJsonObject();
        assertNull(MaterialDefinition.fromJson("prism", json, "synthetic").emission);
        json.addProperty("activeLayers", 2);
        var def = MaterialDefinition.fromJson("prism", json, "synthetic");
        assertEquals(new RgbaColor(0, 0.25f, 1, 1), def.emission.colorFactor());
        assertEquals("prism_mask.png", def.emission.diffusePath());
        assertEquals("Additive", def.emission.blendOp());
        assertEquals(new RgbaColor(0, 0, 0, 1), MaterialRenderPlanner.plan(def).colorFactor());
    }
}
