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
import org.mmarini.wheelly.perception.OccupancyMapper;
import org.mmarini.wheelly.perception.WorldModelBuilder;
import org.mmarini.yaml.Locator;
import org.mmarini.yaml.Utils;

import java.io.IOException;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.closeTo;

class ExploreTest {

    public static final double DECAY = 10000d;


    static BehaviourState createState(int knownCount) {
        long timestamp = System.currentTimeMillis();
        return new MacroActionsState(new WorldModelBuilder<>()
                .mapLidarCells((p, lidar, contact) ->
                        OccupancyMapper.DEFAULT_CONTACT_LOG_MIN
                )
                .buildWorldModel(),
                MoveActionId.HALT_ACTION,
                true, true, HeadActionId.LOOK_STRAIGHT_ACTION,
                true, true,
                () -> 0);
    }

    @ParameterizedTest
    @CsvSource({
            "0, 10, 10",
            "1, 10, 11",
            "0, 11, 10"
    })
    void create(double expected,
                int knownCount0,
                int knownCount1
    ) throws IOException {
        JsonNode root = Utils.fromText(TestFunctions.text("---",
                "$schema: " + Explore.SCHEMA_NAME,
                "class: " + Explore.class.getName()));
        RewardFunction f = Explore.create(root, Locator.root());
        BehaviourState state0 = createState(knownCount0);
        BehaviourState state1 = createState(knownCount1);

        double result = f.reward(state0, null, state1);

        assertThat(result, closeTo(expected, 1e-4));
    }

    @ParameterizedTest
    @CsvSource({
            "0, 10, 10",
            "2, 10, 11",
            "0, 11, 10"
    })
    void createWithReward(double expected,
                          int knownCount0,
                          int knownCount1
    ) throws IOException {
        JsonNode root = Utils.fromText(TestFunctions.text("---",
                "$schema: " + Explore.SCHEMA_NAME,
                "class: " + Explore.class.getName(),
                "reward: 2"));
        RewardFunction f = Explore.create(root, Locator.root());
        BehaviourState state0 = createState(knownCount0);
        BehaviourState state1 = createState(knownCount1);

        double result = f.reward(state0, null, state1);

        assertThat(result, closeTo(expected, 1e-4));
    }
}