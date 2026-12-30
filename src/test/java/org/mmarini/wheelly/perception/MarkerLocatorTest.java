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

package org.mmarini.wheelly.perception;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mmarini.RandomArgumentsGenerator;
import org.mmarini.Utils;
import org.mmarini.wheelly.robots.CameraEvent;
import org.mmarini.wheelly.robots.CorrelatedCameraEvent;
import org.mmarini.wheelly.robots.HeadStatusId;
import org.mmarini.wheelly.robots.WheellyLidarMessage;
import org.mmarini.wheelly.utils.Angle;

import java.awt.geom.Point2D;
import java.util.Map;
import java.util.stream.Stream;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mmarini.Matchers.pointCloseTo;
import static org.mmarini.Utils.add;
import static org.mmarini.wheelly.robots.RobotSpec.*;
import static org.mmarini.wheelly.utils.Utils.MM;
import static org.mmarini.wheelly.utils.Utils.mm2m;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public class MarkerLocatorTest {
    public static final long CORRELATION_INTERVAL = 500;
    public static final float DECAY_TIME = 600;
    public static final long CLEAN_INTERVAL = 600;

    public static final long T0 = 100;
    public static final long CORRELATED_CAMERA_TIME = T0 + CORRELATION_INTERVAL;
    public static final long UNCORRELATED_CAMERA_TIME = T0 + CORRELATION_INTERVAL + 1;

    public static final long SEED = 1234;
    public static final float MARKER_SIZE = 0.2f;
    public static final int MARKER0 = 0;
    public static final int MARKER1 = 1;
    public static final int NUM_RANDOM_TEST_CASES = 30;

    static CameraEvent createCameraEvent(long cameraTime, int label, int labelDeg) {
        return new CameraEvent(cameraTime, label, 0, 0, new Point2D.Float[0], Angle.fromDeg(labelDeg));
    }

    static CorrelatedCameraEvent createCorrelateEvent(float xRobot, float yRobot, int robotDeg,
                                                      int headDeg, int distance, int label, int labelDeg) {
        WheellyLidarMessage lidar = createLidar(xRobot, yRobot, robotDeg, headDeg, distance);
        CameraEvent camera = createCameraEvent(CORRELATED_CAMERA_TIME, label, labelDeg);
        return new CorrelatedCameraEvent(camera, lidar);
    }

    static WheellyLidarMessage createLidar(float xRobot, float yRobot, int robotDeg, int headDeg, int distance) {
        Point2D.Float pulses = location2Pulses(xRobot, yRobot);
        return new WheellyLidarMessage(MarkerLocatorTest.T0, distance, 0, pulses.x, pulses.y,
                robotDeg, headDeg, HeadStatusId.FIX_DIRECTION, 0, 0, 0);
    }

    static FiducialMarker createMarkerAt(CorrelatedCameraEvent event, int markerDeg, float markerDistance) {
        return createMarkerAt(T0, event, markerDeg, markerDistance);
    }

    static FiducialMarker createMarkerAt(long time, CorrelatedCameraEvent event, int markerDeg, float markerDistance) {
        return createMarkerAt(time, time - CLEAN_INTERVAL, event, markerDeg, markerDistance);
    }

    static FiducialMarker createMarkerAt(long markerTime, long cleanTime, CorrelatedCameraEvent event, int markerDeg, float markerDistance) {
        Point2D.Float lidarLocation = DEFAULT_ROBOT_SPEC.frontLidarLocation(event.robotLocation(), event.robotDirection(), event.headDirection());
        Point2D.Float markerLocation = event.lidarYaw().add(Angle.fromDeg(markerDeg)).at(lidarLocation, markerDistance);
        return new FiducialMarker(MARKER0, markerLocation, 1, markerTime, cleanTime);
    }

    static CorrelatedCameraEvent createUncorrelatedEvent(float xRobot, float yRobot, int robotDeg, int headDeg, int distance,
                                                         int labelDeg) {
        WheellyLidarMessage lidar = createLidar(xRobot, yRobot, robotDeg, headDeg, distance);
        CameraEvent camera = createCameraEvent(UNCORRELATED_CAMERA_TIME, MarkerLocatorTest.MARKER0, labelDeg);
        return new CorrelatedCameraEvent(camera, lidar);
    }

    static Stream<Arguments> dataExistingMarker() {
        return RandomArgumentsGenerator.create(SEED)
                .uniform(-2.0f, 2.0f, 9) // xRobot
                .uniform(-2.0f, 2.0f, 9) // yRobot
                .uniform(0, 359) // robotDeg
                .uniform(-90, 90) // headDeg
                .exponential(400, 1500, 5) // distance
                .uniform(-DEFAULT_LIDAR_FOV_DEG / 2, DEFAULT_LIDAR_FOV_DEG / 2) // labelDeg
                .uniform(0, 3000, 17) //  dTimeMarker
                .uniform(0, 359) // markerDeg
                .exponential(0.4f, 2, 17) // markerDistance
                .build(100);
    }

    static Stream<Arguments> dataNewBehindDifferentMarkerInRange() {
        return RandomArgumentsGenerator.create(SEED)
                .uniform(-2.0f, 2.0f, 9) // xRobot
                .uniform(-2.0f, 2.0f, 9) // yRobot
                .uniform(0, 359) // robotDeg
                .uniform(-90, 90) // headDeg
                .exponential(1000, 2000, 5) // distance
                .uniform(-DEFAULT_LIDAR_FOV_DEG / 2, DEFAULT_LIDAR_FOV_DEG / 2) // labelDeg
                .uniform(DEFAULT_LIDAR_FOV_DEG / 2 + 1, 360 - DEFAULT_LIDAR_FOV_DEG / 2 - 1) // markerRange
                .exponential(0.3f, 1, 5) // distance
                .build(NUM_RANDOM_TEST_CASES);
    }

    static Stream<Arguments> dataNewDifferentMarkerInRange() {
        return RandomArgumentsGenerator.create(SEED)
                .uniform(-2.0f, 2.0f, 9) // xRobot
                .uniform(-2.0f, 2.0f, 9) // yRobot
                .uniform(0, 359) // robotDeg
                .uniform(-90, 90) // headDeg
                .exponential(1000, 2000, 5) // distance
                .uniform(-DEFAULT_LIDAR_FOV_DEG / 2, DEFAULT_LIDAR_FOV_DEG / 2) // labelDeg
                .uniform(-DEFAULT_LIDAR_FOV_DEG / 2 + 2, DEFAULT_LIDAR_FOV_DEG / 2 - 2) // markerRange
                .exponential(0.3f, 1, 5) // distance
                .build(NUM_RANDOM_TEST_CASES);
    }

    static Stream<Arguments> dataNewFarDifferentMarker() {
        return RandomArgumentsGenerator.create(SEED)
                .uniform(-2.0f, 2.0f, 9) // xRobot
                .uniform(-2.0f, 2.0f, 9) // yRobot
                .uniform(0, 359) // robotDeg
                .uniform(-90, 90) // headDeg
                .exponential(300, 1000, 17) // distance
                .uniform(-DEFAULT_LIDAR_FOV_DEG / 2, DEFAULT_LIDAR_FOV_DEG / 2) // labelDeg
                .uniform(-DEFAULT_LIDAR_FOV_DEG / 2 + 2, DEFAULT_LIDAR_FOV_DEG / 2 - 2) // markerRange
                .exponential(1.001f + MARKER_SIZE / 2, 2, 17) // distance
                .build(NUM_RANDOM_TEST_CASES);
    }

    static Stream<Arguments> dataNewMarker() {
        return RandomArgumentsGenerator.create(SEED)
                .uniform(-2.0f, 2.0f, 9) // xRobot
                .uniform(-2.0f, 2.0f, 9) // yRobot
                .uniform(0, 359) // robotDeg
                .uniform(-90, 90) // headDeg
                .exponential(400, 1500, 5) // distance
                .uniform(-DEFAULT_LIDAR_FOV_DEG / 2, DEFAULT_LIDAR_FOV_DEG / 2) // labelDeg
                .build(NUM_RANDOM_TEST_CASES);
    }

    static Stream<Arguments> dataNoSignalBehindMarker() {
        return RandomArgumentsGenerator.create(SEED)
                .uniform(-2.0f, 2.0f, 9) // xRobot
                .uniform(-2.0f, 2.0f, 9) // yRobot
                .uniform(0, 359) // robotDeg
                .uniform(-90, 90) // headDeg
                .uniform(DEFAULT_LIDAR_FOV_DEG / 2 + 1, 360 - DEFAULT_LIDAR_FOV_DEG / 2 - 1) // labelDeg
                .exponential(10e-3f, 1.5f, 5) // markerDistance
                .build(NUM_RANDOM_TEST_CASES);
    }

    static Stream<Arguments> dataNoSignalFarMarker() {
        return RandomArgumentsGenerator.create(SEED)
                .uniform(-2.0f, 2.0f, 9) // xRobot
                .uniform(-2.0f, 2.0f, 9) // yRobot
                .uniform(0, 359) // robotDeg
                .uniform(-90, 90) // headDeg
                .uniform(-DEFAULT_LIDAR_FOV_DEG / 2, DEFAULT_LIDAR_FOV_DEG / 2) // labelDeg
                .exponential(2.001f, 3, 17) // markerDistance
                .build(NUM_RANDOM_TEST_CASES);
    }

    static Stream<Arguments> dataNoSignalInRange() {
        return RandomArgumentsGenerator.create(SEED)
                .uniform(-2.0f, 2.0f, 9) // xRobot
                .uniform(-2.0f, 2.0f, 9) // yRobot
                .uniform(0, 359) // robotDeg
                .uniform(-90, 90) // headDeg
                .uniform(-DEFAULT_LIDAR_FOV_DEG / 2, DEFAULT_LIDAR_FOV_DEG / 2) // labelDeg
                .exponential(10e-3f, 1.5f, 5) // markerDistance
                .build(NUM_RANDOM_TEST_CASES);
    }

    static Stream<Arguments> dataNoSignalRecentMarker() {
        return RandomArgumentsGenerator.create(SEED)
                .uniform(-2.0f, 2.0f, 9) // xRobot
                .uniform(-2.0f, 2.0f, 9) // yRobot
                .uniform(0, 359) // robotDeg
                .uniform(-90, 90) // headDeg
                .uniform(-DEFAULT_LIDAR_FOV_DEG / 2, DEFAULT_LIDAR_FOV_DEG / 2) // labelDeg
                .exponential(10e-3f, 1.5f, 5) // markerDistance
                .uniform(1, (int) (CLEAN_INTERVAL / 2 - 1))
                .build(NUM_RANDOM_TEST_CASES);
    }

    static Stream<Arguments> dataUnknownBehindMarker() {
        return RandomArgumentsGenerator.create(SEED)
                .uniform(-2.0f, 2.0f, 9) // xRobot
                .uniform(-2.0f, 2.0f, 9) // yRobot
                .uniform(0, 359) // robotDeg
                .uniform(-90, 90) // headDeg
                .exponential(30, 100, 5) // distance
                .uniform(DEFAULT_LIDAR_FOV_DEG / 2 + 1, 360 - DEFAULT_LIDAR_FOV_DEG / 2 + 1) // markerDeg
                .exponential(0.3f, 2f, 17) // markerDistance
                .build(NUM_RANDOM_TEST_CASES);
    }

    static Stream<Arguments> dataUnknownFarMarker() {
        return RandomArgumentsGenerator.create(SEED)
                .uniform(-2.0f, 2.0f, 9) // xRobot
                .uniform(-2.0f, 2.0f, 9) // yRobot
                .uniform(0, 359) // robotDeg
                .uniform(-90, 90) // headDeg
                .exponential(30, 100, 5) // distance
                .uniform(-DEFAULT_LIDAR_FOV_DEG / 2 + 2, DEFAULT_LIDAR_FOV_DEG / 2 - 2) // markerDeg
                .exponential(1.001f + MARKER_SIZE / 2, 2, 5) // markerDistance
                .build(NUM_RANDOM_TEST_CASES);
    }

    static Stream<Arguments> dataUnknownInRange() {
        return RandomArgumentsGenerator.create(SEED)
                .uniform(-2.0f, 2.0f, 9) // xRobot
                .uniform(-2.0f, 2.0f, 9) // yRobot
                .uniform(0, 359) // robotDeg
                .uniform(-90, 90) // headDeg
                .uniform(1000, 2000) // distance
                .uniform(-DEFAULT_LIDAR_FOV_DEG / 2 + 2, DEFAULT_LIDAR_FOV_DEG / 2 - 2) // markerDeg
                .exponential(0.3f, 0.999f) // markerDistance
                .build(NUM_RANDOM_TEST_CASES);
    }

    MarkerLocator locator;

    Stream<Arguments> dataUnknownNearInRange() {
        return RandomArgumentsGenerator.create(SEED)
                .uniform(-2.0f, 2.0f, 9) // xRobot
                .uniform(-2.0f, 2.0f, 9) // yRobot
                .uniform(0, 359) // robotDeg
                .uniform(-90, 90) // headDeg
                .uniform(100, 200) // distance
                .uniform(-DEFAULT_LIDAR_FOV_DEG / 2 + 2, DEFAULT_LIDAR_FOV_DEG / 2 - 2) // markerDeg
                .uniform(0f, MARKER_SIZE / 2) // deltaMarkerDistance
                .build(NUM_RANDOM_TEST_CASES);
    }

    @BeforeEach
    void setUp() {
        locator = new MarkerLocator(DECAY_TIME, DECAY_TIME, CORRELATION_INTERVAL, 1, MARKER_SIZE);
    }

    /**
     * update map with an existing label marker
     */
    @ParameterizedTest(name = "[{index}] robot @({0},{1}) R{2} head {3} DEG, label {4} mm, {5} DEG, marker {6} ms, {8} m, {7} DEG")
    @CsvSource({
            "0,0, 0,0, 1000,0, 0,0,0.3"
    })
    @MethodSource("dataExistingMarker")
    void testExistingMarker(float xRobot, float yRobot, int robotDeg, int headDeg, int distance, int labelDeg,
                            int dTimeMarker, int markerDeg, float markerDistance) {
        // Given a correlated event with a label
        CorrelatedCameraEvent event = createCorrelateEvent(xRobot, yRobot, robotDeg, headDeg, distance, MARKER0, labelDeg);
        // And a marker
        FiducialMarker marker = createMarkerAt(T0 - dTimeMarker, event, markerDeg, markerDistance);
        Map<Integer, FiducialMarker> map = Map.of(MARKER0, marker);

        // When update by marker locator
        Map<Integer, FiducialMarker> newMap = locator.update(map, event, DEFAULT_ROBOT_SPEC);

        // Then the marker should exist
        FiducialMarker newMarker = newMap.get(MARKER0);
        assertNotNull(newMarker);

        // And the marker should have event time
        assertEquals(event.lidarTime(), newMarker.markerTime());

        // And the marker should be located between signal location and marker location
        float gamma = (float)Math.expm1(-(float) dTimeMarker / DECAY_TIME) + 1;
        float notGamma = 1 - gamma;
        Angle robotDir = Angle.fromDeg(robotDeg);
        Angle headDir = Angle.fromDeg(headDeg);
        Point2D.Float robotLocation = new Point2D.Float(xRobot, yRobot);
        Point2D.Float lidarLocation = DEFAULT_ROBOT_SPEC.frontLidarLocation(robotLocation,
                robotDir, headDir);
        Angle labelDir = robotDir.add(headDir).add(Angle.fromDeg(labelDeg));
        Point2D.Float labelLocation = labelDir.at(lidarLocation, mm2m(distance));

        Point2D.Float expectedMarker = add(
                Utils.mul(marker.location(), gamma),
                Utils.mul(labelLocation, notGamma));
        assertThat(newMarker.location(), pointCloseTo(expectedMarker, MM));
    }

    /**
     * A new marker in an empty map
     */
    @ParameterizedTest(name = "[{index}] robot @({0},{1}) R{2} head {3} DEG, label {4} mm, {5} DEG, marker {6} DEG, D{7} m")
    @CsvSource({
            "0,0, 0,0, 1000,0, 0,0.3"
    })
    @MethodSource("dataNewDifferentMarkerInRange")
    void testNewDifferentMarkerInRange(float xRobot, float yRobot, int robotDeg, int headDeg, int distance, int labelDeg, int markerDeg, float markerDistance) {
        // Given a correlated event with a marker
        CorrelatedCameraEvent event = createCorrelateEvent(xRobot, yRobot, robotDeg, headDeg, distance, MARKER1, labelDeg);
        // And a marker in lidar range
        Map<Integer, FiducialMarker> map = Map.of(MARKER0,
                createMarkerAt(event, markerDeg, markerDistance));

        // When update by marker locator
        Map<Integer, FiducialMarker> newMap = locator.update(map, event, DEFAULT_ROBOT_SPEC);

        // Then the marker should exist
        assertThat(newMap, hasKey(MARKER1));
        assertThat(newMap, not(hasKey(MARKER0)));

        // And the marker should be labelled "B"
        FiducialMarker marker = newMap.get(MARKER1);
        assertEquals(MARKER1, marker.markerId());

        // And should have lidar message markerTime
        assertEquals(T0, marker.markerTime());

        // And should be located at signal location
        Angle robotDir = Angle.fromDeg(robotDeg);
        Angle headDir = Angle.fromDeg(headDeg);
        Point2D.Float robotLocation = new Point2D.Float(xRobot, yRobot);
        Point2D.Float lidarLocation = DEFAULT_ROBOT_SPEC.frontLidarLocation(robotLocation,
                robotDir, headDir);
        Angle labelDir = robotDir.add(headDir).add(Angle.fromDeg(labelDeg));
        Point2D.Float expected = labelDir.at(lidarLocation, mm2m(distance));
        assertThat(marker.location(), pointCloseTo(expected, MM));
    }

    /**
     * A new marker in an empty map
     */
    @ParameterizedTest(name = "[{index}] robot @({0},{1}) R{2} head {3} DEG, label {4} cm, {5} DEG, marker {6} DEG, D{7} m")
    /*
    @CsvSource({
            "0,0, 0, 0, 99,0, 0,1"
    })

     */
    @MethodSource({
            "dataNewBehindDifferentMarkerInRange",
            "dataNewFarDifferentMarker",
    })
    void testNewDifferentMarkerOutRange(float xRobot, float yRobot, int robotDeg, int headDeg, int distance, int labelDeg, int markerDeg, float markerDistance) {
        // Given a correlated event with a marker
        CorrelatedCameraEvent event = createCorrelateEvent(xRobot, yRobot, robotDeg, headDeg, distance, MARKER1, labelDeg);
        // And a marker in lidar range
        FiducialMarker marker = createMarkerAt(event, markerDeg, markerDistance);
        Map<Integer, FiducialMarker> map = Map.of(MARKER0, marker);

        // When update by marker locator
        Map<Integer, FiducialMarker> newMap = locator.update(map, event, DEFAULT_ROBOT_SPEC);

        // Then the marker should exist
        assertThat(newMap, hasKey(MARKER1));
        // and the old marker should still remain
        assertThat(newMap, hasEntry(MARKER0, marker));

        // And the marker should be labelled "B"
        FiducialMarker markerB = newMap.get(MARKER1);
        assertEquals(MARKER1, markerB.markerId());

        // And should have lidar message markerTime
        assertEquals(T0, markerB.markerTime());

        // And should be located at signal location
        Angle robotDir = Angle.fromDeg(robotDeg);
        Angle headDir = Angle.fromDeg(headDeg);
        Point2D.Float robotLocation = new Point2D.Float(xRobot, yRobot);
        Point2D.Float lidarLocation = DEFAULT_ROBOT_SPEC.frontLidarLocation(robotLocation,
                robotDir, headDir);
        Angle labelDir = robotDir.add(headDir).add(Angle.fromDeg(labelDeg));
        Point2D.Float expected = labelDir.at(lidarLocation, mm2m(distance));
        assertThat(markerB.location(), pointCloseTo(expected, MM));
    }

    /**
     * A new marker in an empty map
     */
    @ParameterizedTest(name = "[{index}] robot @({0},{1}) R{2} head {3} DEG, label {4} cm, {5} DEG ")
    @CsvSource({
            "0,0, 0,0, 400, 0",
            "1,0, 0,0, 400, 0",
    })
    @MethodSource("dataNewMarker")
    void testNewMarker(float xRobot, float yRobot, int robotDeg, int headDeg, int distance, int labelDeg) {
        // Given a correlated event with a marker
        CorrelatedCameraEvent event = createCorrelateEvent(xRobot, yRobot, robotDeg, headDeg, distance, MARKER0, labelDeg);
        // And an empty map
        Map<Integer, FiducialMarker> map = Map.of();

        // When update by marker locator
        Map<Integer, FiducialMarker> newMap = locator.update(map, event, DEFAULT_ROBOT_SPEC);

        // Then the marker should exist
        assertThat(newMap, hasKey(MARKER0));

        // And the marker should be labelled 0
        FiducialMarker marker = newMap.get(MARKER0);
        assertEquals(MARKER0, marker.markerId());

        // And should have lidar message markerTime
        assertEquals(T0, marker.markerTime());

        // And should be located at signal location
        Angle robotDir = Angle.fromDeg(robotDeg);
        Angle headDir = Angle.fromDeg(headDeg);
        Point2D.Float robotLocation = new Point2D.Float(xRobot, yRobot);
        Point2D.Float cameraLocation = DEFAULT_ROBOT_SPEC.cameraLocation(robotLocation,
                robotDir, headDir);
        Angle labelDir = robotDir.add(headDir).add(Angle.fromDeg(labelDeg));
        Point2D.Float expected = labelDir.at(cameraLocation, mm2m(distance));
        assertThat(marker.location(), pointCloseTo(expected, MM));
    }

    /**
     * No signal in a map with label marker in lidar range
     */
    @ParameterizedTest(name = "[{index} Robot @({0},{1}) R{2} head {3} DEG, marker {4} DEG, D{5} m")
    @MethodSource("dataNoSignalInRange")
    void testNoSignalInRange(float xRobot, float yRobot, int robotDeg, int headDeg, int markerDeg, float markerDistance) {
        // Given a correlated event with a marker
        CorrelatedCameraEvent event = createCorrelateEvent(xRobot, yRobot, robotDeg, headDeg, 0, UNKNOWN_MARKER, 0);
        // And a marker in lidar range
        Map<Integer, FiducialMarker> map = Map.of(MARKER0,
                createMarkerAt(event, markerDeg, markerDistance));

        // When update by marker locator
        Map<Integer, FiducialMarker> newMap = locator.update(map, event, DEFAULT_ROBOT_SPEC);

        // Then the map should be empty
        assertTrue(newMap.isEmpty());
    }

    /**
     * No signal in a map with label marker out of lidar range
     */
    @ParameterizedTest(name = "[{index} Robot @({0},{1}) R{2} head {3} DEG, marker {4} DEG, D{5} m")
    @MethodSource({
            "dataNoSignalBehindMarker",
            "dataNoSignalFarMarker"
    })
    void testNoSignalOutRange(float xRobot, float yRobot, int robotDeg, int headDeg, int markerDeg, float markerDistance) {
        // Given a correlated event with a marker
        CorrelatedCameraEvent event = createCorrelateEvent(xRobot, yRobot, robotDeg, headDeg, 0, UNKNOWN_MARKER, 0);
        // And a marker in lidar range
        FiducialMarker marker = createMarkerAt(event, markerDeg, markerDistance);
        Map<Integer, FiducialMarker> map = Map.of(MARKER0, marker);

        // When update by marker locator
        Map<Integer, FiducialMarker> newMap = locator.update(map, event, DEFAULT_ROBOT_SPEC);

        // Then the map should be empty
        assertThat(newMap, hasEntry(MARKER0, marker));
    }

    /**
     * No signal in a map with recent label marker in lidar range
     */
    @ParameterizedTest(name = "[{index} Robot @({0},{1}) R{2} head {3} DEG, marker {4} DEG, D{5} m, dt{6} ms")
    @MethodSource("dataNoSignalRecentMarker")
    void testNoSignalRecentMarker(float xRobot, float yRobot, int robotDeg, int headDeg, int markerDeg, float markerDistance, long dtCleanTime) {
        // Given a correlated event with a marker
        CorrelatedCameraEvent event = createCorrelateEvent(xRobot, yRobot, robotDeg, headDeg, 0, UNKNOWN_MARKER, 0);
        // And a marker in lidar range
        FiducialMarker marker = createMarkerAt(T0, T0 - dtCleanTime, event, markerDeg, markerDistance);
        Map<Integer, FiducialMarker> map = Map.of(MARKER0, marker);

        // When update by marker locator
        Map<Integer, FiducialMarker> newMap = locator.update(map, event, DEFAULT_ROBOT_SPEC);

        // Then the map should have the label
        FiducialMarker newMarker = newMap.get(MARKER0);
        assertNotNull(newMarker);
        assertThat(newMarker.weight(), greaterThan(0f));
        assertThat(newMarker.weight(), lessThan(marker.weight()));
    }

    /**
     * A new marker in an empty map
     */
    @ParameterizedTest(name = "[{index}] robot @({0},{1}) R{2} head {3} DEG, label {4} mm, {5} DEG ")
    @CsvSource({
            "0,0, 0,0, 400, 0",
    })
    @MethodSource("dataNewMarker")
    void testUncorrelatedSignals(float xRobot, float yRobot, int robotDeg, int headDeg, int distance, int labelDeg) {
        // Given a correlated event with a marker
        CorrelatedCameraEvent event = createUncorrelatedEvent(xRobot, yRobot, robotDeg, headDeg, distance, labelDeg);
        // And an empty map
        Map<Integer, FiducialMarker> map = Map.of();

        // When update by marker locator
        Map<Integer, FiducialMarker> newMap = locator.update(map, event, DEFAULT_ROBOT_SPEC);

        // Then the marker should exist
        assertTrue(newMap.isEmpty());
    }

    /**
     * A new unknown marker in a map with marker in range
     */
    @CsvSource({
            "0,0, 0,0, 1000, 0,0.4"
    })
    @ParameterizedTest(name = "[{index} Robot @({0},{1}) R{2} head {3} DEG, D{4} mm, marker {5} DEG, D{6} m")
    @MethodSource("dataUnknownInRange")
    void testUnknownInRange(float xRobot, float yRobot, int robotDeg, int headDeg, int distance,
                            int markerDeg, float markerDistance) {
        // Given a correlated event with a marker
        CorrelatedCameraEvent event = createCorrelateEvent(xRobot, yRobot, robotDeg, headDeg, distance, UNKNOWN_MARKER, 0);
        // And a marker in lidar range
        Map<Integer, FiducialMarker> map = Map.of(MARKER0,
                createMarkerAt(event, markerDeg, markerDistance));

        // When update by event
        Map<Integer, FiducialMarker> newMap = locator.update(map, event, DEFAULT_ROBOT_SPEC);

        // Then the map should be empty
        assertTrue(newMap.isEmpty());
    }

    /**
     * A new unknown marker in a map with marker in range
     */
    @ParameterizedTest(name = "[{index}] Robot @({0},{1}) R{2} head {3} DEG, D{4} mm, marker {5} DEG, +{6} m")
    @CsvSource({
            "0,0, 0,0, 1000, 0,0.0"
    })
    @MethodSource("dataUnknownNearInRange")
    void testUnknownNearInRange(float xRobot, float yRobot, int robotDeg, int headDeg, int distance,
                                int markerDeg, float deltaDistance) {
        // Given a correlated event with a marker
        CorrelatedCameraEvent event = createCorrelateEvent(xRobot, yRobot, robotDeg, headDeg, distance, UNKNOWN_MARKER, 0);
        // And a marker near lidar range
        Map<Integer, FiducialMarker> map = Map.of(MARKER0,
                createMarkerAt(event, markerDeg, mm2m(distance) + deltaDistance));

        // When update by event
        Map<Integer, FiducialMarker> newMap = locator.update(map, event, DEFAULT_ROBOT_SPEC);

        // Then the map should be empty
        assertTrue(newMap.isEmpty());
    }

    /**
     * A new unknown marker in a map with marker in range
     */
    @ParameterizedTest(name = "[{index} Robot @({0},{1}) R{2} head {3} DEG, D{4} cm, marker {5} DEG, D{6} m")
    @MethodSource({
            "dataUnknownBehindMarker",
            "dataUnknownFarMarker",
    })
    void testUnknownOutRange(float xRobot, float yRobot, int robotDeg, int headDeg, int distance, int markerDeg, float markerDistance) {
        // Given generates a mock CorrelatedCameraEvent simulating the robot's camera detecting an object.
        // Crucially, this object is flagged as an UNKNOWN_MARKER.
        CorrelatedCameraEvent event = createCorrelateEvent(xRobot, yRobot, robotDeg, headDeg, distance, UNKNOWN_MARKER, 0);
        // And instantiates a FiducialMarker based on the specified parameters (markerDeg and markerDistance).
        FiducialMarker marker = createMarkerAt(event, markerDeg, markerDistance);
        // And defines a starting map (map) that contains one valid, known marker (MARKER0).
        Map<Integer, FiducialMarker> map = Map.of(MARKER0, marker);

        // When invokes the update method on the locator component
        // (the object responsible for tracking and updating marker positions).
        Map<Integer, FiducialMarker> newMap = locator.update(map, event, DEFAULT_ROBOT_SPEC);

        // Then the map should still contain the original marker
        assertThat(newMap, hasEntry(MARKER0, marker));
    }
}