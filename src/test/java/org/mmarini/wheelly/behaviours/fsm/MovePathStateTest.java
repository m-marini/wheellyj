/*
 * Copyright (c) 2025-2026 Marco Marini, marco.marini@mmarini.org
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
import io.reactivex.rxjava3.core.Single;
import io.reactivex.rxjava3.schedulers.Schedulers;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mmarini.RandomArgumentsGenerator;
import org.mmarini.wheelly.perception.WorldModelBuilder;
import org.mmarini.wheelly.robots.MotionStatus;
import org.mmarini.wheelly.utils.Angle;

import java.awt.geom.Point2D;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mmarini.Matchers.pointCloseTo;
import static org.mmarini.wheelly.robots.MotionStatusId.*;
import static org.mmarini.wheelly.utils.Utils.MM;

class MovePathStateTest {
    public static final int SEED = 1234;
    public static final int NUM_RANDOM_TEST_CASES = 30;
    public static final float DISTANCE0 = 1;
    public static final Angle DIR_DEG_0 = Angle.fromDeg(45);
    public static final Angle DIR_DEG_1 = Angle.fromDeg(-135);
    public static final int BUILDING_TIME = 10;
    public static final int CONTINGENCY_TIME = 20;
    private static final float DISTANCE1 = 1.5f;

    static Stream<Arguments> dataRobot() {
        return RandomArgumentsGenerator.create(SEED)
                .uniform(-3.0f, 3.0f, 100)
                .uniform(-3.0f, 3.0f, 100)
                .uniform(-180, 179)
                .build(NUM_RANDOM_TEST_CASES);
    }

    WorldModelBuilder<?> builder;
    MovePathState state;
    List<FSMContext> onCompletionContexts;
    List<FSMContext> onContactContexts;

    @BeforeEach
    void setUp() {
        this.builder = new WorldModelBuilder<>();
        this.onCompletionContexts = new ArrayList<>();
        this.onContactContexts = new ArrayList<>();
        this.state = new MovePathState()
                .onContact((ctx1, def) -> {
                    onContactContexts.add(ctx1);
                    return def;
                })
                .onCompletion((ctx1, def) -> {
                    onCompletionContexts.add(ctx1);
                    return def;
                })
        ;
    }

    @ParameterizedTest
    @CsvSource({"0,0,0"})
    @MethodSource("dataRobot")
    void testDelayedPath(float x, float y, int robotDeg) {
        // Given o robot location
        Point2D.Float robotLocation = new Point2D.Float(x, y);
        // And path
        List<Point2D.Float> path = PathBuilder.builder(robotLocation, robotDeg)
                .turn(DIR_DEG_0).move(DISTANCE0).add()
                .turn(DIR_DEG_1).move(DISTANCE1).add()
                .build();
        Single<List<Point2D.Float>> pathSingle = Single.just(path)
                .subscribeOn(Schedulers.io())
                .delay(BUILDING_TIME, TimeUnit.MILLISECONDS);
        // and heading to first target
        Angle heading0 = Angle.fromDeg(robotDeg).add(DIR_DEG_0);
        // And heading to second target
        Angle heading1 = heading0.add(DIR_DEG_1);
        // And contexts
        Iterator<MockFSMContext> iter = MockFSMContext.builder()
                // Init
                .add(builder.robotLocation(robotLocation)
                        .robotDir(robotDeg))
                // First no path
                .add(builder)
                // First path
                .add(builder)
                // move to 1st point
                .add(builder.robotDir(heading0.toIntDeg())
                        .forward(DISTANCE0))
                // move to 2nd point
                .add(builder.robotDir(heading1.toIntDeg())
                        .forward(DISTANCE1))
                // after complete
                .add(builder)
                .build()
                .iterator();

        //--------
        // When init
        MockFSMContext ctx = iter.next();
        state.init(ctx, pathSingle);

        // When 1st tick no path
        ctx = iter.next();
        MotionStatus cmd = state.tick(ctx);
        // Than 1st tick should return forward to target0
        assertEquals(HALT, cmd.status());
        assertFalse(state.completed());

        // When tick after path
        Completable.timer(BUILDING_TIME + CONTINGENCY_TIME, TimeUnit.MILLISECONDS).blockingAwait();
        ctx = iter.next();
        cmd = state.tick(ctx);
        // Than 1st tick should return forward to target0
        assertEquals(FORWARD, cmd.status());
        assertThat(cmd.target(), pointCloseTo(path.getFirst(), MM));

        // When move to 1st point
        ctx = iter.next();
        cmd = state.tick(ctx);
        // Than 2nd tick should return forward to target1
        assertEquals(BACKWARD, cmd.status());
        assertThat(cmd.target(), pointCloseTo(path.getLast(), MM));

        // When move to 2nd point
        ctx = iter.next();
        cmd = state.tick(ctx);
        // Than 3rd tick should return halt
        assertEquals(HALT, cmd.status());
        assertThat(onCompletionContexts, contains(ctx));

        // When tick after completion
        ctx = iter.next();
        cmd = state.tick(ctx);
        // Than 4th tick should return halt
        assertEquals(HALT, cmd.status());

        // Than completion should have been invoked twice
        assertThat(onCompletionContexts, hasSize(1));
        assertThat(onContactContexts, empty());
    }

    @ParameterizedTest
    @CsvSource({"0,0,0"})
    @MethodSource("dataRobot")
    void testDisposedPath(float x, float y, int robotDeg) {
        // Given o robot location
        Point2D.Float robotLocation = new Point2D.Float(x, y);
        builder.robotLocation(robotLocation)
                .robotDir(robotDeg);
        // And 1st path empty
        Single<List<Point2D.Float>> pathSingle0 = Single.just(List.<Point2D.Float>of())
                .subscribeOn(Schedulers.io())
                .delay(BUILDING_TIME, TimeUnit.MILLISECONDS);
        // And 2nd path
        List<Point2D.Float> path = PathBuilder.builder(robotLocation, robotDeg)
                .turn(DIR_DEG_0).move(DISTANCE0).add()
                .turn(DIR_DEG_1).move(DISTANCE1).add()
                .build();
        Single<List<Point2D.Float>> pathSingle1 = Single.just(path)
                .subscribeOn(Schedulers.io())
                .delay(BUILDING_TIME, TimeUnit.MILLISECONDS);
        // and heading to first target
        Angle heading0 = Angle.fromDeg(robotDeg).add(DIR_DEG_0);
        // And heading to second target
        Angle heading1 = heading0.add(DIR_DEG_1);
        // And contexts
        List<MockFSMContext> ctxs = MockFSMContext.builder()
                // 0 - Init
                .add(builder)
                // 1 - 2nd init
                .add()
                // 2 - First no path
                .add()
                // 3 - First path
                .add()
                // 4 - move to 1st point
                .add(builder.robotDir(heading0.toIntDeg())
                        .forward(DISTANCE0))
                // 5 - move to 2nd point
                .add(builder.robotDir(heading1.toIntDeg())
                        .forward(DISTANCE1))
                // 6 - after complete
                .add()
                .build();

        //--------
        // When 0 - 1st init
        Iterator<MockFSMContext> iter = ctxs.iterator();
        MockFSMContext ctx = iter.next();
        state.init(ctx, pathSingle0);

        //--------
        // When 1 - 2nd init
        ctx = iter.next();
        state.init(ctx, pathSingle1);

        // When 2 - 1st tick no path
        ctx = iter.next();
        MotionStatus cmd = state.tick(ctx);
        // Than 1st tick should return forward to target0
        assertEquals(HALT, cmd.status());
        assertFalse(state.completed());

        // When 3 - tick after path
        Completable.timer(BUILDING_TIME + CONTINGENCY_TIME, TimeUnit.MILLISECONDS).blockingAwait();
        ctx = iter.next();
        cmd = state.tick(ctx);
        // Than 1st tick should return forward to target0
        assertEquals(FORWARD, cmd.status());
        assertThat(cmd.target(), pointCloseTo(path.getFirst(), MM));

        // When 4 - move to 1st point
        ctx = iter.next();
        cmd = state.tick(ctx);
        // Than 2nd tick should return forward to target1
        assertEquals(BACKWARD, cmd.status());
        assertThat(cmd.target(), pointCloseTo(path.getLast(), MM));

        // When 5 - move to 2nd point
        ctx = iter.next();
        cmd = state.tick(ctx);
        // Than 3rd tick should return halt
        assertEquals(HALT, cmd.status());
        assertThat(onCompletionContexts, contains(ctx));

        // When 6 - after complete
        ctx = iter.next();
        cmd = state.tick(ctx);
        // Than 4th tick should return halt
        assertEquals(HALT, cmd.status());

        // Than completion should have been invoked twice
        assertThat(onCompletionContexts, hasSize(1));
        assertThat(onContactContexts, empty());
    }

    @ParameterizedTest
    @CsvSource({"0,0,0"})
    @MethodSource("dataRobot")
    void testEmptyPath(float x, float y, int robotDeg) {
        // Given o robot location
        Point2D.Float robotLocation = new Point2D.Float(x, y);
        // And empty path
        Single<List<Point2D.Float>> singlePath = Single.just(List.<Point2D.Float>of())
                .subscribeOn(Schedulers.io());
        // And context
        List<MockFSMContext> ctxs = MockFSMContext.builder()
                // Init
                .add(builder.robotLocation(robotLocation)
                        .robotDir(robotDeg))
                // First
                .add(builder)
                // after complete
                .add(builder)
                .build();
        //--------
        // When init
        Iterator<MockFSMContext> iter = ctxs.iterator();
        MockFSMContext ctx = iter.next();
        state.init(ctx, singlePath);

        // When 1st tick after path
        Completable.timer(10, TimeUnit.MILLISECONDS).blockingAwait();
        ctx = iter.next();
        MotionStatus cmd = state.tick(ctx);
        // Than 1st tick should return HALT
        assertEquals(MotionStatus.halt(), cmd);
        assertThat(onCompletionContexts, contains(ctx));

        // When tick after completion
        ctx = iter.next();
        cmd = state.tick(ctx);
        // Than should return HALT
        assertEquals(MotionStatus.halt(), cmd);

        assertThat(onCompletionContexts, hasSize(1));
        assertThat(onContactContexts, empty());
    }

    @ParameterizedTest
    @CsvSource({"0,0,0"})
    @MethodSource("dataRobot")
    void testPath(float x, float y, int robotDeg) {
        // Given o robot location
        Point2D.Float robotLocation = new Point2D.Float(x, y);
        // And path
        List<Point2D.Float> path = PathBuilder.builder(robotLocation, robotDeg)
                .turn(DIR_DEG_0).move(DISTANCE0).add()
                .turn(DIR_DEG_1).move(DISTANCE1).add()
                .build();
        // and heading to first target
        Angle heading0 = Angle.fromDeg(robotDeg).add(DIR_DEG_0);
        // And heading to second target
        Angle heading1 = heading0.add(DIR_DEG_1);
        // And contexts
        List<MockFSMContext> ctxs = MockFSMContext.builder()
                // Init
                .add(builder.robotLocation(robotLocation)
                        .robotDir(robotDeg))
                // First
                .add(builder)
                // move to 1st point
                .add(builder.robotDir(heading0.toIntDeg())
                        .forward(DISTANCE0))
                // move to 2nd point
                .add(builder.robotDir(heading1.toIntDeg())
                        .forward(DISTANCE1))
                // after complete
                .add(builder)
                .build();

        //--------
        // When init
        Iterator<MockFSMContext> iter = ctxs.iterator();
        MockFSMContext ctx = iter.next();
        state.init(ctx, Single.just(path));

        // When 1st tick
        ctx = iter.next();
        MotionStatus cmd = state.tick(ctx);
        // Than 1st tick should return forward to target0
        assertEquals(FORWARD, cmd.status());
        assertThat(cmd.target(), pointCloseTo(path.getFirst(), MM));

        // When move to 1st point
        ctx = iter.next();
        cmd = state.tick(ctx);
        // Than 2nd tick should return forward to target1
        assertEquals(BACKWARD, cmd.status());
        assertThat(cmd.target(), pointCloseTo(path.getLast(), MM));

        // When move to 2nd point
        ctx = iter.next();
        cmd = state.tick(ctx);
        // Than 3rd tick should return halt
        assertEquals(HALT, cmd.status());
        assertThat(onCompletionContexts, contains(ctx));

        // When tick after completion
        ctx = iter.next();
        cmd = state.tick(ctx);
        // Than 4th tick should return halt
        assertEquals(HALT, cmd.status());

        // Than completion should have been invoked twice
        assertThat(onCompletionContexts, hasSize(1));
        assertThat(onContactContexts, empty());
    }

    @ParameterizedTest
    @CsvSource({"0,0,0"})
    @MethodSource("dataRobot")
    void testPathContact(float x, float y, int robotDeg) {
        // Given o robot location
        Point2D.Float robotLocation = new Point2D.Float(x, y);
        // And path points
        Angle heading0 = Angle.fromDeg(robotDeg).add(DIR_DEG_0);
        Point2D.Float target0 = heading0.at(robotLocation, DISTANCE0);
        Angle heading1 = DIR_DEG_1.add(heading0);
        Point2D.Float target1 = heading1.at(target0, DISTANCE1);
        List<Point2D.Float> path = List.of(target0, target1);
        // And context
        Iterator<MockFSMContext> iter = MockFSMContext.builder()
                // Init
                .add(builder.robotLocation(robotLocation)
                        .robotDir(robotDeg))
                // First
                .add(builder)
                // move to 1st point
                .add(builder.robotDir(heading0.toIntDeg())
                        .addTime(1)
                        .forward(DISTANCE0))
                // move to 2nd point
                .add(builder.robotDir(heading1.toIntDeg())
                        .addTime(1)
                        .forward(DISTANCE1 - 0.5f)
                        .canMoveForward(false))
                // after complete
                .add(builder.addTime(1))
                .build()
                .iterator();

        //--------
        // When init
        MockFSMContext ctx = iter.next();
        state.init(ctx, Single.just(path));

        // When 1 - 1st tick should return forward to target0
        ctx = iter.next();
        MotionStatus cmd = state.tick(ctx);
        // Than 1st tick should return forward to target0
        assertEquals(MotionStatus.forward(target0), cmd);

        // When 2 - 2nd tick should return forward to target1
        ctx = iter.next();
        cmd = state.tick(ctx);
        // Than 2nd tick should return forward to target1
        assertEquals(MotionStatus.backward(target1), cmd);

        // When 3 - 3rd tick should return halt
        ctx = iter.next();
        cmd = state.tick(ctx);
        // Than 3rd tick should return halt
        assertEquals(MotionStatus.halt(), cmd);
        // Contacts
        assertTrue(state.contacted());
        assertThat(onContactContexts, contains(ctx));
        // And completed
        assertTrue(state.completed());
        assertThat(onCompletionContexts, contains(ctx));

        // When 4 - after completion
        ctx = iter.next();
        cmd = state.tick(ctx);
        // Than 3rd tick should return halt
        assertEquals(MotionStatus.halt(), cmd);
        // Contacts
        assertTrue(state.contacted());
        assertThat(onContactContexts, hasSize(1));
        // And completed
        assertTrue(state.completed());
        assertThat(onCompletionContexts, hasSize(1));

    }

    @ParameterizedTest
    @CsvSource({"0,0,0"})
    @MethodSource("dataRobot")
    void testPathError(float x, float y, int robotDeg) {
        // Given o robot location
        Point2D.Float robotLocation = new Point2D.Float(x, y);
        // And empty path
        Single<List<Point2D.Float>> pathSupplier = Single.<List<Point2D.Float>>error(new IOException("Simulated error"))
                .subscribeOn(Schedulers.io());

        // And context
        List<MockFSMContext> ctxs = MockFSMContext.builder()
                // Init
                .add(builder.robotLocation(robotLocation)
                        .robotDir(robotDeg))
                // First
                .add(builder)
                // after complete
                .add(builder)
                .build();
        //--------
        // When init
        Iterator<MockFSMContext> iter = ctxs.iterator();
        MockFSMContext ctx = iter.next();
        state.init(ctx, pathSupplier);

        // When 1st tick after path
        Completable.timer(10, TimeUnit.MILLISECONDS).blockingAwait();
        ctx = iter.next();
        MotionStatus cmd = state.tick(ctx);
        // Than 1st tick should return HALT
        assertEquals(HALT, cmd.status());
        assertThat(onCompletionContexts, contains(ctx));

        // When tick after completion
        ctx = iter.next();
        cmd = state.tick(ctx);
        // Than should return HALT
        assertEquals(HALT, cmd.status());

        assertThat(onCompletionContexts, hasSize(1));
        assertThat(onContactContexts, empty());
    }
}