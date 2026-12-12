/*
 * Copyright (c) 2026 Marco Marini, marco.marini@mmarini.org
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

package org.mmarini.wheelly.behaviours;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mmarini.wheelly.control.RobotController;
import org.mmarini.wheelly.perception.DecisionMaker;
import org.mmarini.wheelly.perception.WorldModeller;
import org.mmarini.wheelly.robots.SimRobot;
import org.mmarini.yaml.Utils;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mmarini.Matchers.angleCloseTo;

public class MacroActionBehaviorSimTest {
    public static final Path ROBOT_FILE = Path.of("src/test/conf/robots/simRobotSmallNoObstacles.yml");
    public static final Path CONTROLLER_FILE = Path.of("src/test/conf/control/controller.yml");
    public static final Path PERCEPTOR_FILE = Path.of("src/test/conf/perception/perceptor.yml");
    public static final Path BEHAVIOUR_FILE = Path.of("src/test/conf/behaviours/macro-actions.yml");
    public static final MacroAction SCAN_ACTION = new MacroAction(MoveActionId.HALT_ACTION, HeadActionId.SCAN_ACTION);
    public static final MacroAction CONTINUE_ACTION = new MacroAction(MoveActionId.CONTINUE_MOVE_ACTION, HeadActionId.CONTINUE_HEAD_ACTION);
    public static final MacroAction ROTATE_ACTION = new MacroAction(MoveActionId.TURN_RIGHT_SCAN_ACTION, HeadActionId.LOOK_STRAIGHT_ACTION);
    private RobotController controller;
    private BehaviourApi behaviour;
    private List<BehaviourState> states;

    @BeforeEach
    void setUp() throws Throwable {
        this.states = new ArrayList<>();
        JsonNode robotJson = Utils.fromFile(ROBOT_FILE);
        JsonNode controllerJson = Utils.fromFile(CONTROLLER_FILE);
        SimRobot robot = SimRobot.create(robotJson, ROBOT_FILE);
        this.controller = RobotController.create(controllerJson, CONTROLLER_FILE);
        WorldModeller perceptor = WorldModeller.fromFile(PERCEPTOR_FILE);
        this.behaviour = BehaviourApi.fromFile(BEHAVIOUR_FILE);

        controller.init(robot);
        perceptor.init(robot.robotSpec(), controller);
        perceptor.connectController(controller);
        perceptor.decisionMaker(behaviour);

    }

    @Test
    void testRotate() {
        // Given a decision maker that triggers two consecutive rotation actions before shutting down
        int maxNumber = 200;
        behaviour.decisionMaker(new DecisionMaker<>() {
            boolean secondRot;

            @Override
            public BehaviourAction decide(BehaviourState state) {
                states.add(state);
                int n = states.size();
                if (n >= maxNumber) {
                    controller.shutdown();
                }
                if (n == 1) {
                    return ROTATE_ACTION;
                }
                if (state.moveActionCompleted()) {
                    if (secondRot) {
                        controller.shutdown();
                        return CONTINUE_ACTION;
                    }
                    secondRot = true;
                    return ROTATE_ACTION;
                }
                return CONTINUE_ACTION;
            }
        });

        // When the robot controller starts and runs until shutdown is signalled
        controller.start();
        controller.readShutdown().blockingAwait();

        // Then the simulation completes within the expected step bounds
        assertThat(states, hasSize(lessThan(maxNumber)));
        assertThat(states, hasSize(greaterThan(1)));

        // And the first rotation reaches completion before the end of the simulation
        int firstCompletionIdx = IntStream.range(1, states.size())
                .filter(i -> states.get(i).moveActionCompleted())
                .findFirst()
                .orElse(-1);
        assertThat(firstCompletionIdx, greaterThanOrEqualTo(0));
        assertThat(states, hasSize(greaterThan(firstCompletionIdx + 1)));

        // And the robot orientation and active move action match the expected values after the first rotation
        BehaviourState s = states.get(firstCompletionIdx);
        assertThat(s.worldModel().robotStatus().direction(), angleCloseTo(120, 5));
        assertEquals(MoveActionId.TURN_RIGHT_SCAN_ACTION, s.moveActionId());

        // And the robot orientation reaches the cumulative expected angle with the active move action preserved after the second rotation
        s = states.getLast();
        assertThat(s.worldModel().robotStatus().direction(), angleCloseTo(240, 5));
        assertEquals(MoveActionId.TURN_RIGHT_SCAN_ACTION, s.moveActionId());
    }

    @Test
    void testScan() {
        // Given a decision maker that triggers two consecutive head scan actions before shutting down
        int maxNumber = 200;
        behaviour.decisionMaker(new DecisionMaker<>() {
            boolean secondScan;

            @Override
            public BehaviourAction decide(BehaviourState state) {
                states.add(state);
                int n = states.size();
                if (n >= maxNumber) {
                    controller.shutdown();
                }
                if (n == 1) {
                    return SCAN_ACTION;
                }
                if (state.headActionCompleted()) {
                    if (secondScan) {
                        controller.shutdown();
                        return CONTINUE_ACTION;
                    }
                    secondScan = true;
                    return SCAN_ACTION;
                }
                return CONTINUE_ACTION;
            }
        });

        // When the robot controller starts and runs until shutdown is signalled
        controller.start();
        controller.readShutdown().blockingAwait();

        // Then the simulation completes within the expected step bounds
        assertThat(states, hasSize(lessThan(maxNumber)));
        assertThat(states, hasSize(greaterThan(1)));

        // And the first scan action starts executing without immediate completion
        BehaviourState s = states.get(2);
        assertFalse(s.headActionCompleted());
        assertThat(s.worldModel().robotStatus().headDirection(), angleCloseTo(-65));

        // And the first scan reaches completion before the end of the simulation
        int firstCompletionIdx = IntStream.range(1, states.size())
                .filter(i -> states.get(i).headActionCompleted())
                .findFirst()
                .orElse(-1);
        assertThat(firstCompletionIdx, greaterThanOrEqualTo(0));
        assertThat(states, hasSize(greaterThan(firstCompletionIdx + 1)));

        // And the second scan action starts immediately afterwards, resetting the head orientation
        s = states.get(firstCompletionIdx);
        assertEquals(HeadActionId.SCAN_ACTION, s.headActionId());
        assertThat(s.worldModel().robotStatus().headDirection(), angleCloseTo(65));

        s = states.get(firstCompletionIdx + 1);
        assertFalse(s.headActionCompleted());
        assertEquals(HeadActionId.SCAN_ACTION, s.headActionId());
        assertThat(s.worldModel().robotStatus().headDirection(), angleCloseTo(-65));

        // And the second scan reaches completion at the expected end angle
        s = states.getLast();
        assertTrue(s.headActionCompleted());
        assertEquals(HeadActionId.SCAN_ACTION, s.headActionId());
        assertThat(s.worldModel().robotStatus().headDirection(), angleCloseTo(65));
    }
}
