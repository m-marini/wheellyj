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

package org.mmarini.wheelly.behaviours.fsm;

import io.reactivex.rxjava3.core.Completable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mmarini.RandomArgumentsGenerator;
import org.mmarini.wheelly.perception.WorldModelBuilder;
import org.mmarini.wheelly.robots.MotionStatus;
import org.mmarini.wheelly.utils.Angle;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mmarini.Matchers.pointCloseTo;
import static org.mmarini.wheelly.behaviours.MoveActionId.*;
import static org.mmarini.wheelly.behaviours.fsm.DisengageStateTest.MOVE_DISTANCE;
import static org.mmarini.wheelly.behaviours.fsm.MacroActionConfig.DEFAULT_MACRO_ACTION_CONFIG;
import static org.mmarini.wheelly.behaviours.fsm.MacroActionConfig.DEFAULT_MICRO_DISTANCE;
import static org.mmarini.wheelly.engines.AvoidingState.DEFAULT_SAFE_DISTANCE;
import static org.mmarini.wheelly.robots.MotionStatusId.BACKWARD;
import static org.mmarini.wheelly.robots.MotionStatusId.FORWARD;
import static org.mmarini.wheelly.robots.RobotSpec.DEFAULT_TARGET_RANGE;
import static org.mmarini.wheelly.utils.Utils.MM;

class MotionMacroActionsStateMoveTest {
    public static final int SEED = 1234;
    public static final int NUM_RANDOM_TEST_CASES = 30;
    public static final String EXPLORE_MAP = """
            +++++++++++++++++
            +++++++++++++++++
            +++++++++++++++++
            +++++++++++++++++
            +++++++++++++++++
            +++++++++++++++++
            +++++++++++++++++
            +++++++++++++++++
            ++.+++++^++++++++
            +++++++++++++++++
            +++++++++++++++++
            +++++++++++++++++
            +++++++++++++++++
            +++++++++++++++++
            +++++++++++++++++
            +++++++++++++++++
            +++++++++++++++++
            """;
    public static final String MARKER_MAP = """
            ..0.....^........
            """;
    public static final String NO_MARKER_MAP = """
            ..o.....^........
            """;
    public static final String OBSTACLE_MAP = """
            ..o.....^........
            """;

    static Stream<Arguments> dataRobot() {
        return RandomArgumentsGenerator.create(SEED)
                .uniform(-3.0, 3.0, 10)
                .uniform(-3.0, 3.0, 10)
                .uniform(-180, 179)
                .build(NUM_RANDOM_TEST_CASES);
    }

    WorldModelBuilder<?> builder;
    MotionMacroActionState state;
    List<FSMContext> onCompletions;

    @BeforeEach
    void setUp() {
        this.builder = new WorldModelBuilder<>();
        this.onCompletions = new ArrayList<>();
        this.state = new MotionMacroActionState(DEFAULT_MACRO_ACTION_CONFIG, new Random(SEED))
                .onCompletion((ctx, def) -> {
                    onCompletions.add(ctx);
                    return def;
                });
    }

    @ParameterizedTest
    @MethodSource("dataRobot")
    void testDisengaged(float x, float y, int robotDeg) {
        // Given a robot
        Point2D.Float robotLocation = new Point2D.Float(x, y);
        Angle robotDir = Angle.fromDeg(robotDeg);
        float targetRange = builder.robotLocation(robotLocation)
                .robotDir(robotDeg)
                .canMoveForward(false)
                .buildWorldModel()
                .robotStatus()
                .robotSpec()
                .targetRange();
        Point2D.Float target1 = robotDir.opposite().at(robotLocation, targetRange + DEFAULT_SAFE_DISTANCE);
        Point2D.Float target2 = robotDir.opposite().at(robotLocation, targetRange + DEFAULT_SAFE_DISTANCE + MOVE_DISTANCE);
        Iterator<MockFSMContext> iter = MockFSMContext.builder()
                // 0 - init
                .add(builder)
                // 1 - front contact
                .add(builder)
                // 2 - contact released
                .add(builder.addTime(1)
                        // move backward MOVE_DISTANCE
                        .backward(MOVE_DISTANCE)
                        .canMoveForward(true))
                // 3 - before safety point
                .add(builder.addTime(1)
                        .backward(DEFAULT_SAFE_DISTANCE - MM))
                // 4 - move backward at safe distance
                .add(builder.addTime(1)
                        .backward(2 * MM))
                // 5 - after completion
                .add(builder.addTime(1))
                .build()
                .iterator();

        // When 0 - init
        MockFSMContext ctx = iter.next();
        state.init(ctx, DISENGAGE_ON_CONTACT_ACTION);

        // When 1 - front contact
        ctx = iter.next();
        MotionStatus cmd = state.tick(ctx);
        // Then state should be DISENGAGE_ON_CONTACT_ACTION
        assertEquals(DISENGAGE_ON_CONTACT_ACTION, state.currentAction());
        // Then the command should be backward to disengaging position
        assertEquals(BACKWARD, cmd.status());
        assertThat(cmd.target(), pointCloseTo(target1, MM));
        // And no completion
        assertFalse(state.completed());
        assertThat(onCompletions, empty());

        // When 2 - contact released
        ctx = iter.next();
        cmd = state.tick(ctx);
        // Then state should be DISENGAGE_ON_CONTACT_ACTION
        assertEquals(DISENGAGE_ON_CONTACT_ACTION, state.currentAction());
        // Then the command should be backward to safe point
        assertEquals(BACKWARD, cmd.status());
        assertThat(cmd.target(), pointCloseTo(target2, MM));
        // And no completion
        assertFalse(state.completed());
        assertThat(onCompletions, empty());

        // When 3 - before safety point
        ctx = iter.next();
        cmd = state.tick(ctx);
        // Then state should be DISENGAGE_ON_CONTACT_ACTION
        assertEquals(DISENGAGE_ON_CONTACT_ACTION, state.currentAction());
        // Then the command should be backward to safe position
        assertEquals(BACKWARD, cmd.status());
        assertThat(cmd.target(), pointCloseTo(target2, MM));
        // And no completion
        assertFalse(state.completed());
        assertThat(onCompletions, empty());

        // When 4 - move backward at safe distance
        ctx = iter.next();
        cmd = state.tick(ctx);
        // Then state should be HALT
        assertEquals(DISENGAGE_ON_CONTACT_ACTION, state.currentAction());
        // Then the command should halt
        assertEquals(MotionStatus.halt(), cmd);
        // And completion
        assertTrue(state.completed());
        assertThat(onCompletions, contains(ctx));

        // When 5 - after completion
        ctx = iter.next();
        cmd = state.tick(ctx);
        // Then state should be HALT
        assertEquals(DISENGAGE_ON_CONTACT_ACTION, state.currentAction());
        // Then the command should halt
        assertEquals(MotionStatus.halt(), cmd);
        // And completion
        assertTrue(state.completed());
        assertThat(onCompletions, hasSize(1));
    }

    @Test
    void testExplore() {
        // Given the map
        builder.setRadarDimension(17)
                .applyMap(EXPLORE_MAP);
        Point2D.Float target = new Point2D.Float(-1.2f, 0);
        Iterator<MockFSMContext> iter = MockFSMContext.builder()
                // 0 - init
                .add(builder)
                // 1 - 1st tick
                .add(builder)
                // 2 - at path
                .add(builder.addTime(1))
                // 3 - at target
                .add(builder.addTime(1)
                        .robotLocation(target))
                // 4 - after completion
                .add(builder)
                .build()
                .iterator();

        // When 0 - init
        MockFSMContext ctx = iter.next();
        state.init(ctx, EXPLORE_UNKNOWN_AREA);

        // When 1 - 1st tick
        ctx = iter.next();
        MotionStatus cmd = state.tick(ctx);
        // Then state should be TRACK_NEAREST_MARKER
        assertEquals(EXPLORE_UNKNOWN_AREA, state.currentAction());
        // And cmd should halt
        assertEquals(MotionStatus.halt(), cmd);
        // And not completed
        assertFalse(state.completed());
        assertThat(onCompletions, empty());

        // When 2 - at path
        Completable.timer(300, TimeUnit.MILLISECONDS)
                .blockingAwait();
        ctx = iter.next();
        cmd = state.tick(ctx);
        // Then state should be TRACK_NEAREST_MARKER
        assertEquals(EXPLORE_UNKNOWN_AREA, state.currentAction());
        // And cmd should halt
        assertEquals(FORWARD, cmd.status());
        assertThat(cmd.target(), pointCloseTo(target));
        // And not completed
        assertFalse(state.completed());
        assertThat(onCompletions, empty());

        // When 3 - at target
        ctx = iter.next();
        cmd = state.tick(ctx);
        // Then state should be halt
        assertEquals(EXPLORE_UNKNOWN_AREA, state.currentAction());
        // And cmd should halt
        assertEquals(MotionStatus.halt(), cmd);
        // And completed
        assertTrue(state.completed());
        assertThat(onCompletions, contains(ctx));

        // When 4 - after completion
        ctx = iter.next();
        cmd = state.tick(ctx);
        // Then state should be halt
        assertEquals(EXPLORE_UNKNOWN_AREA, state.currentAction());
        // And cmd should halt
        assertEquals(MotionStatus.halt(), cmd);
        // And completed
        assertTrue(state.completed());
        assertThat(onCompletions, hasSize(1));
    }

    @ParameterizedTest
    @CsvSource({
            "0,0,0"
    })
    @MethodSource("dataRobot")
    void testMicroBacward(float x, float y, int robotDeg) {
        // Given robot location
        Point2D.Float robotLocation = new Point2D.Float(x, y);
        // And location target point
        Point2D.Float target = Angle.fromDeg(robotDeg).opposite().at(robotLocation, DEFAULT_MICRO_DISTANCE + DEFAULT_TARGET_RANGE);
        builder.robotLocation(robotLocation)
                .robotDir(robotDeg);
        Iterator<MockFSMContext> iter = MockFSMContext.builder()
                // 0 - init
                .add(builder)
                // 1 - 1st tick
                .add(builder)
                // 2 - at target
                .add(builder.addTime(1)
                        .backward(DEFAULT_MICRO_DISTANCE + MM))
                // 3 - after completion
                .add(builder.addTime(1))
                .build()
                .iterator();

        // When 0 - init
        MockFSMContext ctx = iter.next();
        state.init(ctx, MICRO_BACKWARD_ACTION);

        // When 1 - 1st tick
        ctx = iter.next();
        MotionStatus cmd = state.tick(ctx);
        // Then state should be micro backward
        assertEquals(MICRO_BACKWARD_ACTION, state.currentAction());
        // And cmd should backward to target
        assertEquals(BACKWARD, cmd.status());
        assertThat(cmd.target(), pointCloseTo(target));
        // And not completed
        assertFalse(state.completed());
        assertThat(onCompletions, empty());

        // When  2 - rotate to target
        ctx = iter.next();
        cmd = state.tick(ctx);
        // Then state should be halt
        assertEquals(MICRO_BACKWARD_ACTION, state.currentAction());
        // And cmd should halt
        assertEquals(MotionStatus.halt(), cmd);
        // And completed
        assertTrue(state.completed());
        assertThat(onCompletions, contains(ctx));

        // When 3 - after completion
        ctx = iter.next();
        cmd = state.tick(ctx);
        // Then state should be halt
        assertEquals(MICRO_BACKWARD_ACTION, state.currentAction());
        // And cmd should halt
        assertEquals(MotionStatus.halt(), cmd);
        // And completed
        assertTrue(state.completed());
        assertThat(onCompletions, hasSize(1));
    }

    @ParameterizedTest
    @CsvSource({
            "0,0,0"
    })
    @MethodSource("dataRobot")
    void testMicroForward(float x, float y, int robotDeg) {
        // Given robot location
        Point2D.Float robotLocation = new Point2D.Float(x, y);
        // And location target point
        Point2D.Float target = Angle.fromDeg(robotDeg).at(robotLocation, DEFAULT_MICRO_DISTANCE + DEFAULT_TARGET_RANGE);
        builder.robotLocation(robotLocation)
                .robotDir(robotDeg);
        Iterator<MockFSMContext> iter = MockFSMContext.builder()
                // 0 - init
                .add(builder)
                // 1 - 1st tick
                .add(builder)
                // 2 - at target
                .add(builder.addTime(1)
                        .forward(DEFAULT_MICRO_DISTANCE))
                // 3 - after completion
                .add(builder.addTime(1))
                .build()
                .iterator();

        // When 0 - init
        MockFSMContext ctx = iter.next();
        state.init(ctx, MICRO_FORWARD_ACTION);

        // When 1 - 1st tick
        ctx = iter.next();
        MotionStatus cmd = state.tick(ctx);
        // Then state should be micro forward
        assertEquals(MICRO_FORWARD_ACTION, state.currentAction());
        // And cmd should forward to target
        assertEquals(FORWARD, cmd.status());
        assertThat(cmd.target(), pointCloseTo(target, MM));
        // And not completed
        assertFalse(state.completed());
        assertThat(onCompletions, empty());

        // When 2 - at target
        ctx = iter.next();
        cmd = state.tick(ctx);
        // Then state should be halt
        assertEquals(MICRO_FORWARD_ACTION, state.currentAction());
        // And cmd should halt
        assertEquals(MotionStatus.halt(), cmd);
        // And completed
        assertTrue(state.completed());
        assertThat(onCompletions, contains(ctx));

        // When 3 - after completion
        ctx = iter.next();
        cmd = state.tick(ctx);
        // Then state should be halt
        assertEquals(MICRO_FORWARD_ACTION, state.currentAction());
        // And cmd should halt
        assertEquals(MotionStatus.halt(), cmd);
        // And completed
        assertTrue(state.completed());
        assertThat(onCompletions, hasSize(1));

    }

    @ParameterizedTest
    @CsvSource({
            "0,0,0"
    })
    @MethodSource("dataRobot")
    void testMicroForwardContact(float x, float y, int robotDeg) {
        // Given robot location
        Point2D.Float robotLocation = new Point2D.Float(x, y);
        // And location target point
        Point2D.Float target = Angle.fromDeg(robotDeg).at(robotLocation, DEFAULT_MICRO_DISTANCE + DEFAULT_TARGET_RANGE);
        builder.robotLocation(robotLocation)
                .robotDir(robotDeg);
        Iterator<MockFSMContext> iter = MockFSMContext.builder()
                // 0 - init
                .add(builder)
                // 1 - 1st tick
                .add(builder)
                // 2 - contact
                .add(builder.addTime(1)
                        .canMoveForward(false))
                // 3 - after completion
                .add(builder.addTime(1))
                .build()
                .iterator();

        // When 0 - init
        MockFSMContext ctx = iter.next();
        state.init(ctx, MICRO_FORWARD_ACTION);

        // When 1 - 1st tick
        ctx = iter.next();
        MotionStatus cmd = state.tick(ctx);
        // Then state should be micro forward
        assertEquals(MICRO_FORWARD_ACTION, state.currentAction());
        // And cmd should foward to target
        assertEquals(FORWARD, cmd.status());
        assertThat(cmd.target(), pointCloseTo(target));
        // And not completed
        assertFalse(state.completed());
        assertThat(onCompletions, empty());

        // When 2 - contact
        ctx = iter.next();
        cmd = state.tick(ctx);
        // Then state should be halt
        assertEquals(MICRO_FORWARD_ACTION, state.currentAction());
        // And cmd should halt
        assertEquals(MotionStatus.halt(), cmd);
        // And completed
        assertTrue(state.completed());
        assertThat(onCompletions, contains(ctx));

        // When 3 - after completion
        ctx = iter.next();
        cmd = state.tick(ctx);
        // Then state should be halt
        assertEquals(MICRO_FORWARD_ACTION, state.currentAction());
        // And cmd should halt
        assertEquals(MotionStatus.halt(), cmd);
        // And completed
        assertTrue(state.completed());
        assertThat(onCompletions, hasSize(1));

    }

    @Test
    void testTrackMarker() {
        // Given the environment map with a marker and a target destination
        builder.setRadarDimension(17)
                .applyMap(MARKER_MAP);
        Point2D.Float target = new Point2D.Float(-0.4f, -0.2f);
        // And a sequence of mock FSM contexts across five execution steps
        Iterator<MockFSMContext> iter = MockFSMContext.builder()
                // 0 - initialisation
                .add(builder)
                // 1 - first tick
                .add(builder)
                // 2 - following path
                .add(builder.addTime(1))
                // 3 - reaching target
                .add(builder.addTime(1)
                        .robotLocation(target))
                // 4 - post-completion
                .add(builder)
                .build()
                .iterator();

        // When initialising the state with TRACK_MARKER
        MockFSMContext ctx = iter.next();
        state.init(ctx, TRACK_MARKER);

        // When ticking the state for the first time
        ctx = iter.next();
        MotionStatus cmd = state.tick(ctx);
        // Then the current action should remain TRACK_MARKER
        assertEquals(TRACK_MARKER, state.currentAction());
        // And the motion command should be halt
        assertEquals(MotionStatus.halt(), cmd);
        // And the state should not be marked as completed
        assertFalse(state.completed());
        assertThat(onCompletions, empty());

        // When ticking the state after waiting for path computation
        Completable.timer(300, TimeUnit.MILLISECONDS)
                .blockingAwait();
        ctx = iter.next();
        cmd = state.tick(ctx);
        // Then the current action should remain TRACK_MARKER
        assertEquals(TRACK_MARKER, state.currentAction());
        // And the motion command should move backwards towards the target
        assertEquals(BACKWARD, cmd.status());
        assertThat(cmd.target(), pointCloseTo(target));
        // And the state should still not be marked as completed
        assertFalse(state.completed());
        assertThat(onCompletions, empty());

        // When ticking the state upon reaching the target location
        ctx = iter.next();
        cmd = state.tick(ctx);
        // Then the current action should remain TRACK_MARKER
        assertEquals(TRACK_MARKER, state.currentAction());
        // And the motion command should be halt
        assertEquals(MotionStatus.halt(), cmd);
        // And the state should be completed and notify the completion listener
        assertTrue(state.completed());
        assertThat(onCompletions, contains(ctx));

        // When ticking the state again after completion
        ctx = iter.next();
        cmd = state.tick(ctx);
        // Then the current action should remain TRACK_MARKER
        assertEquals(TRACK_MARKER, state.currentAction());
        // And the motion command should remain halt
        assertEquals(MotionStatus.halt(), cmd);
        // And the state should remain completed without triggering duplicate notifications
        assertTrue(state.completed());
        assertThat(onCompletions, hasSize(1));
    }

    @Test
    void testTrackMarkerNone() {
        // Given the map
        builder.setRadarDimension(17)
                .applyMap(NO_MARKER_MAP);
        Iterator<MockFSMContext> iter = MockFSMContext.builder()
                // 0 - init
                .add(builder)
                // 1 - 1st tick
                .add(builder)
                // 2 - after completion
                .add(builder)
                .build()
                .iterator();

        // When 0 - init
        MockFSMContext ctx = iter.next();
        state.init(ctx, TRACK_MARKER);

        // When 1 - 1st tick
        ctx = iter.next();
        MotionStatus cmd = state.tick(ctx);
        // Then state should be TRACK_NEAREST_MARKER
        assertEquals(TRACK_MARKER, state.currentAction());
        // And cmd should halt
        assertEquals(MotionStatus.halt(), cmd);
        // And not completed
        assertTrue(state.completed());
        assertThat(onCompletions, contains(ctx));

        // When 2 - after completion
        ctx = iter.next();
        cmd = state.tick(ctx);
        // Then state should be halt
        assertEquals(TRACK_MARKER, state.currentAction());
        // And cmd should halt
        assertEquals(MotionStatus.halt(), cmd);
        // And completed
        assertTrue(state.completed());
        assertThat(onCompletions, hasSize(1));
    }

    @Test
    void testTrackObstacle() {
        // Given the environment map with an obstacle and a target destination
        builder.setRadarDimension(17)
                .applyMap(OBSTACLE_MAP);
        Point2D.Float target = new Point2D.Float(-0.4f, 0);
        // And a sequence of mock FSM contexts across five execution steps
        Iterator<MockFSMContext> iter = MockFSMContext.builder()
                // 0 - initialisation
                .add(builder)
                // 1 - first tick
                .add(builder)
                // 2 - following path
                .add(builder.addTime(1))
                // 3 - reaching target
                .add(builder.addTime(1)
                        .robotLocation(target))
                // 4 - post-completion
                .add(builder)
                .build()
                .iterator();

        // When initialising the state with TRACK_OBSTACLE
        MockFSMContext ctx = iter.next();
        state.init(ctx, TRACK_OBSTACLE);

        // When ticking the state for the first time
        ctx = iter.next();
        MotionStatus cmd = state.tick(ctx);
        // Then the current action should remain TRACK_OBSTACLE
        assertEquals(TRACK_OBSTACLE, state.currentAction());
        // And the motion command should be halt
        assertEquals(MotionStatus.halt(), cmd);
        // And the state should not be marked as completed
        assertFalse(state.completed());
        assertThat(onCompletions, empty());

        // When ticking the state after waiting for path computation
        Completable.timer(300, TimeUnit.MILLISECONDS)
                .blockingAwait();
        ctx = iter.next();
        cmd = state.tick(ctx);
        // Then the current action should remain TRACK_OBSTACLE
        assertEquals(TRACK_OBSTACLE, state.currentAction());
        // And the motion command should move forward towards the target
        assertEquals(FORWARD, cmd.status());
        assertThat(cmd.target(), pointCloseTo(target, MM));
        // And the state should still not be marked as completed
        assertFalse(state.completed());
        assertThat(onCompletions, empty());

        // When ticking the state upon reaching the target location
        ctx = iter.next();
        cmd = state.tick(ctx);
        // Then the current action should remain TRACK_OBSTACLE
        assertEquals(TRACK_OBSTACLE, state.currentAction());
        // And the motion command should be halt
        assertEquals(MotionStatus.halt(), cmd);
        // And the state should be completed and notify the completion listener
        assertTrue(state.completed());
        assertThat(onCompletions, contains(ctx));

        // When ticking the state again after completion
        ctx = iter.next();
        cmd = state.tick(ctx);
        // Then the current action should remain TRACK_OBSTACLE
        assertEquals(TRACK_OBSTACLE, state.currentAction());
        // And the motion command should remain halt
        assertEquals(MotionStatus.halt(), cmd);
        // And the state should remain completed without triggering duplicate notifications
        assertTrue(state.completed());
        assertThat(onCompletions, hasSize(1));
    }
}