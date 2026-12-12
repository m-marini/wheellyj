/*
 * Copyright (c) 2022-2026 Marco Marini, marco.marini@mmarini.org
 *
 *  Permission is hereby granted, free of charge, to any person
 * obtaining a copy of this software and associated documentation
 * files (the "Software"), to deal in the Software without
 * restriction, including without limitation the rights to use,
 * copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the
 * Software is furnished to do so, subject to the following
 * conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND,
 * EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES
 * OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
 * NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT
 * HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY,
 * WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING
 * FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR
 * OTHER DEALINGS IN THE SOFTWARE.
 *
 *    END OF TERMS AND CONDITIONS
 *
 */

package org.mmarini.wheelly.objectives;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mmarini.wheelly.TestFunctions;
import org.mmarini.wheelly.behaviours.BehaviourState;
import org.mmarini.wheelly.behaviours.HeadActionId;
import org.mmarini.wheelly.behaviours.MacroActionsState;
import org.mmarini.wheelly.behaviours.MoveActionId;
import org.mmarini.wheelly.gyms.RewardFunction;
import org.mmarini.wheelly.perception.WorldModelBuilder;
import org.mmarini.yaml.Locator;
import org.mmarini.yaml.Utils;

import java.io.IOException;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.closeTo;

class StuckTest {
    static BehaviourState createEnvironment(int sensorDir, double distance) {
        return new MacroActionsState(new WorldModelBuilder<>()
                .headAngle(sensorDir)
                .frontDistance(distance)
                .buildWorldModel(),
                MoveActionId.HALT_ACTION,
                true, true, HeadActionId.LOOK_STRAIGHT_ACTION, true, true,
                () -> 0);
    }

    @ParameterizedTest(name = "[{index}] Sensor {1} DEG, D {2} m")
    @CsvSource({
            "1,0,1",
            "1,0,0.9",
            "1,0,1.1",
            "0,0,0.5",
            "0,0,0.5",
            "0,0,1.5",
            "0.5,0,0.7",
            "0.5,0,1.3",
            "0.5,10,1",
            "0.5,-10,1",
            "0,20,1",
            "0,-20,1",
            "0,0,0",
            "0,0,3",
    })
    void testCreate(double expected,
                    int sensorDir,
                    double distance) throws IOException {
        JsonNode root = Utils.fromText(TestFunctions.text("---",
                "$schema: " + Stuck.SCHEMA_NAME,
                "class: " + Stuck.class.getName(),
                "distance0: 0.5",
                "distance1: 0.9",
                "distance2: 1.1",
                "distance3: 1.5",
                "sensorRange: 20"));
        RewardFunction f = Stuck.create(root, Locator.root());
        BehaviourState env = createEnvironment(sensorDir, distance);
        double result = f.reward(null, null, env);
        assertThat(result, closeTo(expected, 1e-3));
    }

    @ParameterizedTest
    @CsvSource({
            "1,0,1",
            "1,0,0.9",
            "1,0,1.1",
            "0,0,0.5",
            "0,0,0.5",
            "0,0,1.5",
            "0.5,0,0.7",
            "0.5,0,1.3",
            "0.5,10,1",
            "0.5,-10,1",
            "0,20,1",
            "0,-20,1",
            "0,0,0",
            "0,0,3",
    })
    void testStuck(double expected,
                   int sensorDir,
                   double distance) {
        double x1 = 0.5;
        double x2 = 0.9;
        double x3 = 1.1;
        double x4 = 1.5;
        int directionRange = 20;
        RewardFunction f = Stuck.stuck(x1, x2, x3, x4, directionRange);
        BehaviourState state = createEnvironment(sensorDir, distance);

        double result = f.reward(state, null, state);

        assertThat(result, closeTo(expected, 1e-3));
    }
}