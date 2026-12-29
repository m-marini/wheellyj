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

package org.mmarini.wheelly.robots;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mmarini.RandomArgumentsGenerator;
import org.mmarini.wheelly.perception.SquareGridTopology;
import org.mmarini.wheelly.utils.Angle;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.Stream;

import static java.lang.Math.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mmarini.Utils.toFloat;
import static org.mmarini.wheelly.TestFunctions.waitForMessages;
import static org.mmarini.wheelly.robots.Obstacle.DEFAULT_OBSTACLE_RADIUS;
import static org.mmarini.wheelly.robots.RobotSpec.*;
import static org.mmarini.wheelly.robots.SimRobot.*;
import static org.mmarini.wheelly.robots.SimRobotObstacleTest.GRID_SIZE;
import static org.mmarini.wheelly.utils.Utils.*;

public class SimRobotLidarTest {

    public static final long SEED = 1234;
    public static final double MIN_OBSTACLE_DISTANCE = DEFAULT_OBSTACLE_RADIUS + ROBOT_RADIUS + MM;
    public static final double MAX_OBSTACLE_DISTANCE = MAX_RADAR_DISTANCE - DEFAULT_OBSTACLE_RADIUS - DEFAULT_HEAD_Y - DEFAULT_FRONT_LIDAR_DISTANCE;
    public static final double CENTRES_DISTANCE = MIN_OBSTACLE_DISTANCE / sin(toRadians((double) DEFAULT_LIDAR_FOV_DEG / 2));
    public static final long CHANGE_MAP_PERIOD = 600000;
    public static final int NUM_RANDOM_TEST_CASES = 30;
    public static final int LIDAR_INTERVAL = 5;

    public static Stream<Arguments> dataLidarFarObstacle() {
        return RandomArgumentsGenerator.create(SEED)
                .uniform(-5.0, 5.0, 17) // x
                .uniform(-5.0, 5.0, 17) // x
                .uniform(0, 359) // robot dir
                .uniform(-90, 90) // head dir
                .uniform(0, 359) // obs dir
                .choice(MAX_RADAR_DISTANCE + MM, MAX_RADAR_DISTANCE + 1) // obs distance
                .build(NUM_RANDOM_TEST_CASES);
    }

    public static Stream<Arguments> dataLidarFarOuterObstacle() {
        int outerAngleDeg = (int) (round(2 * toDegrees(asin(DEFAULT_OBSTACLE_RADIUS / MAX_OBSTACLE_DISTANCE)) + (double) DEFAULT_LIDAR_FOV_DEG / 2) + 1);
        return RandomArgumentsGenerator.create(SEED)
                .uniform(-5.0, 5.0, 17) // x
                .uniform(-5.0, 5.0, 17) // x
                .uniform(0, 359) // robot dir
                .uniform(-90, 90) // head dir
                .uniform(outerAngleDeg, 360 - outerAngleDeg, 3) // obs dir
                .choice(MAX_OBSTACLE_DISTANCE, MAX_OBSTACLE_DISTANCE) // obs distance
                .build(NUM_RANDOM_TEST_CASES);
    }

    public static Stream<Arguments> dataLidarInnerObstacle() {
        return RandomArgumentsGenerator.create(SEED)
                .uniform(-5.0, 5.0, 17) // x
                .uniform(-5.0, 5.0, 17) // x
                .uniform(0, 359) // robot dir
                .uniform(-90, 90) // head dir
                .uniform(-10, 10) // obs dir
                .choice(m2mm(MIN_OBSTACLE_DISTANCE), m2mm(MAX_OBSTACLE_DISTANCE) - 1) // obs distance
                .build(NUM_RANDOM_TEST_CASES);
    }

    public static Stream<Arguments> dataLidarNearOuterObstacle() {
        double d = MIN_OBSTACLE_DISTANCE + CENTRES_DISTANCE;
        int outerAngleDeg = (int) (round(2 * toDegrees(asin(DEFAULT_OBSTACLE_RADIUS / d)) + (double) DEFAULT_LIDAR_FOV_DEG / 2) + 1);
        return RandomArgumentsGenerator.create(SEED)
                .uniform(-5.0, 5.0, 17) // x
                .uniform(-5.0, 5.0, 17) // x
                .uniform(0, 359) // robot dir
                .uniform(-90, 90) // head dir
                .uniform(outerAngleDeg, 360 - outerAngleDeg, 3) // obs dir
                .choice(d, d) // obs distance
                .build(NUM_RANDOM_TEST_CASES);
    }

    private SimRobot robot;
    private List<WheellyLidarMessage> lidars;

    /**
     * Adds an obstacle at given distance + obstacle radius directed to the direction from the front lidar
     *
     * @param obsDirDeg   the direction (DEG)
     * @param obsDistance the distance (m)
     */
    void createFrontObstacle(int obsDirDeg, float obsDistance) {
        Point2D.Float lidar = toFloat(robot.frontLidarLocation());
        Angle headDir = robot.headAbsDirection();
        Angle obsDir = headDir.add(Angle.fromDeg(obsDirDeg));
        Point2D.Float obsLoc = obsDir.at(lidar, obsDistance + DEFAULT_OBSTACLE_RADIUS);
        Obstacle obstacle = new Obstacle(obsLoc, DEFAULT_OBSTACLE_RADIUS, null);
        robot.obstacleMap(List.of(obstacle));
    }

    /**
     * Adds an obstacle at given distance + obstacle radius directed to the direction from the rear lidar
     *
     * @param obsDirDeg   the direction (DEG)
     * @param obsDistance the distance (m)
     */
    void createRearObstacle(int obsDirDeg, float obsDistance) {
        Point2D.Float lidar = toFloat(robot.rearLidarLocation());
        Angle headDir = robot.headAbsDirection();
        Angle obsDir = headDir.opposite().add(Angle.fromDeg(obsDirDeg));
        Point2D.Float obsLoc = obsDir.at(lidar, obsDistance + DEFAULT_OBSTACLE_RADIUS);
        Obstacle obstacle = new Obstacle(obsLoc, DEFAULT_OBSTACLE_RADIUS, null);
        robot.obstacleMap(List.of(obstacle));
    }

    void createRobot(double xRobot, double yRobot, int robotDirDeg, int headDirDeg) {

        robot = new SimRobot(new SimRobot.SimRobotConfig(
                DEFAULT_ROBOT_SPEC, 10, 0, DEFAULT_MOTION_INTERVAL, LIDAR_INTERVAL, DEFAULT_CAMERA_INTERVAL,
                DEFAULT_STALEMATE_INTERVAL, CHANGE_MAP_PERIOD, CHANGE_MAP_PERIOD, 0, 0,
                0, DEFAULT_WORLD_SIZE, 0, 0,
                List.of(MapBuilder1.empty(SquareGridTopology.fromCentre(0, 0, 41, GRID_SIZE))),
                DEFAULT_ANTI_GIMBAL_RADIUS),
                new Random(SEED), new Random(SEED));
        robot.robotPos(xRobot, yRobot);
        robot.robotDir(Angle.fromDeg(robotDirDeg));
        robot.sensorDirection(Angle.fromDeg(headDirDeg));
        robot.addOnLidar(lidars::add);
    }

    @BeforeEach
    void setUp() {
        this.lidars = new ArrayList<>();
    }

    @ParameterizedTest(name = "[{index}] @({0},{1}) R{2} Head {3} DEG obs {4} DEG D{5}")
    @MethodSource("dataLidarInnerObstacle")
    void testFrontLidarInnerObstacle(double xRobot, double yRobot, int robotDir, int headDir, int obsDir,
                                     int obsDistance) {
        // Given a robot location and direction and sensor direction
        // And front obstacle distance and direction
        createRobot(xRobot, yRobot, robotDir, headDir);
        createFrontObstacle(obsDir, (float) mm2m(obsDistance));

        // When connect and wait lidar message
        robot.syncConnect();
        waitForMessages(() -> robot.simulate(), lidars);

        robot.close();
        robot.simulate();

        // And the first proxy message after 1 ms should signal the obstacle
        WheellyLidarMessage lidar = lidars.getLast();
        assertNotNull(lidar);
        assertEquals(obsDistance, lidar.frontDistance());
    }

    @ParameterizedTest(name = "[{index}] @({0},{1}) R{2} Head {3} DEG obs {4} DEG D{5}")
    @MethodSource({
            "dataLidarNearOuterObstacle",
            "dataLidarFarOuterObstacle",
            "dataLidarFarObstacle"
    })
    void testFrontLidarOuterObstacle(double xRobot, double yRobot, int robotDir, int headDir, int obsDir,
                                     double obsDistance) {
        // Given a robot location and direction and sensor direction
        // And front obstacle distance and direction
        createRobot(xRobot, yRobot, robotDir, headDir);
        createFrontObstacle(obsDir, (float) obsDistance);

        // When connect and wait lidar message
        robot.syncConnect();
        waitForMessages(() -> robot.simulate(), lidars);

        robot.close();
        robot.simulate();

        // And the first proxy message after 1 ms should signal the obstacle
        WheellyLidarMessage lidar = lidars.getLast();
        assertNotNull(lidar);
        assertEquals(0, lidar.frontDistance());
    }

    @ParameterizedTest(name = "[{index}] @({0},{1}) R{2} Head {3} DEG obs {4} DEG {5} cm")
    @MethodSource("dataLidarInnerObstacle")
    void testRearLidarInnerObstacle(double xRobot, double yRobot, int robotDir, int headDir, int obsDir,
                                    int obsDistance) {
        // Given a robot location and direction and sensor direction
        // And front obstacle distance and direction
        createRobot(xRobot, yRobot, robotDir, headDir);
        createRearObstacle(obsDir, (float) mm2m(obsDistance));

        // When connect
        robot.syncConnect();
        // And wait for lidar message
        waitForMessages(() -> robot.simulate(), lidars);

        robot.close();
        robot.simulate();

        // And the first proxy message after 1 ms should signal the obstacle
        WheellyLidarMessage lidar = lidars.getLast();
        assertNotNull(lidar);
        assertEquals(obsDistance, lidar.rearDistance());
    }

    @ParameterizedTest(name = "[{index}] @({0},{1}) R{2} Head {3} DEG obs {4} DEG D{5}")
    @MethodSource({
            "dataLidarNearOuterObstacle",
            "dataLidarFarOuterObstacle",
            "dataLidarFarObstacle"
    })
    void testRearLidarOuterObstacle(double xRobot, double yRobot, int robotDir, int headDir, int obsDir,
                                    double obsDistance) {
        // Given a robot location and direction and sensor direction
        // And front obstacle distance and direction
        createRobot(xRobot, yRobot, robotDir, headDir);
        createRearObstacle(obsDir, (float) obsDistance);

        // When connect and wait for simulated 500 ms
        robot.syncConnect();
        // And wait for lidar message
        waitForMessages(() -> robot.simulate(), lidars);

        robot.close();
        robot.simulate();

        // And the first proxy message after 1 ms should signal the obstacle
        WheellyLidarMessage lidar = lidars.getLast();
        assertNotNull(lidar);
        assertEquals(0, lidar.rearDistance());
    }
}
