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

import com.fasterxml.jackson.databind.JsonNode;
import org.mmarini.wheelly.utils.Angle;
import org.mmarini.yaml.Locator;

import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;

import static java.lang.Math.PI;
import static java.util.Objects.requireNonNull;

/**
 * Robot specification (geometries of robot and behaviour parameters)
 *
 * @param maxRadarDistance   the maximum radar distance (m)
 * @param lidarFOV           the lidar field of view
 * @param contactRadius      the contact radius (m)
 * @param cameraFOV          the camera field of view
 * @param headLocation       the relative sensor pivot location
 * @param frontLidarDistance the distance of front lidar from head (m)
 * @param rearLidarDistance  the distance of rear lidar from head (m)
 * @param cameraDistance     the distance of camera from head (m)
 * @param headFOV            the head field of view (the head rotation angle limit)
 * @param targetRange        the target distance below which the robot stops the movement (m)
 * @param directionRange     the minimum rotation range below which the robot stops rotation
 * @param maxRotRange        the maximum rotation range beyond which the robot rotates at maximum speed
 * @param maxRotPps          the maximum rotation speed (pps)
 * @param maxSpeed           the maximum linear speed (pps)
 * @param decelerateDistance the decelerate distance beyond which the robot moves at maximum speed
 * @param sendInterval       the send status interval (ms)
 * @param scanInterval       the scan interval (ms)
 */
public record RobotSpec(float maxRadarDistance, Angle lidarFOV, float contactRadius,
                        Angle cameraFOV, Point2D headLocation, float frontLidarDistance,
                        float rearLidarDistance, float cameraDistance,
                        Angle headFOV, float targetRange, Angle directionRange,
                        Angle maxRotRange,
                        int maxRotPps,
                        int maxSpeed,
                        float decelerateDistance,
                        long sendInterval,
                        long scanInterval) {

    public static final float MAX_RADAR_DISTANCE = 2.0f;
    public static final int DEFAULT_LIDAR_FOV_DEG = 25;
    public static final float DEFAULT_CONTACT_RADIUS = 180e-3f;
    public static final int DEFAULT_CAMERA_FOV_DEG = 60;
    public static final float DEFAULT_HEAD_X = 0;
    public static final float DEFAULT_HEAD_Y = 30e-3f;
    public static final float DEFAULT_FRONT_LIDAR_DISTANCE = 15e-3f;
    public static final float DEFAULT_REAR_LIDAR_DISTANCE = 15e-3f;
    public static final float DEFAULT_CAMERA_DISTANCE = 15e-3f;
    public static final int DEFAULT_HEAD_FOV_DEG = 130;
    public static final int DEFAULT_DIRECTION_RANGE = 5;
    public static final float DEFAULT_TARGET_RANGE = 0.1f;
    public static final int DEFAULT_MAX_ROT_RANGE = 30;
    public static final int DEFAULT_MAX_ROT_PPS = 20;
    public static final int DEFAULT_SEND_INTERVAL = 500;
    public static final int DEFAULT_SCAN_INTERVAL = 500;
    public static final float DEFAULT_DECELERATE_DISTANCE = 0.4f;

    /**
     * Number of pulses per wheel root
     */
    public static final int PULSES_PER_ROOT = 40;
    /**
     * Wheel diameter (m)
     */
    public static final float WHEEL_DIAMETER = 67e-3f;
    /**
     * Distance per pulse (m)
     */
    public static final float DISTANCE_PER_PULSE = WHEEL_DIAMETER * (float) PI / PULSES_PER_ROOT;
    /**
     * Unknown qr code
     */
    public static final int UNKNOWN_MARKER = -1;
    /**
     * Roboto radius (m)
     */
    public static final float ROBOT_RADIUS = 180e-3f;
    /**
     * Max whells power (pps)
     */
    public static final int MAX_PPS = 60;
    /**
     * Robot track, distance between wheels (m)
     */
    public static final float ROBOT_TRACK = 136e-3f;

    /**
     * Robot mass (Kg)
     */
    public static final float ROBOT_MASS = 0.785f;

    public static final int DEFAULT_MAX_SPEED = 40;
    /**
     * Default robot specification
     */
    public static final RobotSpec DEFAULT_ROBOT_SPEC = create(MAX_RADAR_DISTANCE, DEFAULT_LIDAR_FOV_DEG,
            DEFAULT_CONTACT_RADIUS, DEFAULT_CAMERA_FOV_DEG, 0, DEFAULT_HEAD_Y,
            DEFAULT_FRONT_LIDAR_DISTANCE, DEFAULT_REAR_LIDAR_DISTANCE, DEFAULT_CAMERA_DISTANCE, DEFAULT_HEAD_FOV_DEG,
            DEFAULT_TARGET_RANGE, DEFAULT_DIRECTION_RANGE, DEFAULT_MAX_ROT_RANGE, DEFAULT_MAX_ROT_PPS, DEFAULT_MAX_SPEED,
            DEFAULT_DECELERATE_DISTANCE, DEFAULT_SEND_INTERVAL, DEFAULT_SCAN_INTERVAL);

    /**
     * Applies the transformation from robot coordinate to absolute coordinate
     *
     * @param trans         the current transformation
     * @param robotLocation the robot location
     * @param robotDir      the robot direction
     */
    public static AffineTransform applyRobotView(AffineTransform trans, Point2D robotLocation, Angle robotDir) {
        trans.translate(robotLocation.getX(), robotLocation.getY());
        trans.rotate(-robotDir.toRad());
        return trans;
    }

    /**
     * Creates the robot specification
     *
     * @param maxRadarDistance   the maximum radar distance (m)
     * @param lidarFOVDeg        the lidar field of view (DEG)
     * @param contactRadius      the contact radius (m)
     * @param cameraFOVDeg       the camera field of view (DEG)
     * @param headX              the relative sensor pivot location abscissa
     * @param headY              the relative sensor pivot location ordinate
     * @param frontLidarDistance the distance of front lidar from head (m)
     * @param rearLidarDistance  the distance of rear lidar from head (m)
     * @param cameraDistance     the distance of camera from head (m)
     * @param headFOVDeg         the head field of view (the head rotation angle limit) (DEG)
     * @param targetRange        the target range (m)
     * @param directionRangeDeg  the direction range (DEG)
     * @param maxRotRange        the maximum rotation range beyond which the robot rotates at maximum speed (DEG)
     * @param maxRotPps          the maximum rotation speed (pps)
     * @param maxSpeed           the maximum linear speed (pps)
     * @param decelerateDistance the decelerate distance beyond which the robot moves at maximum speed
     * @param sendInterval       the send status interval (ms)
     * @param scanInterval       the scan interval (ms)
     */
    public static RobotSpec create(float maxRadarDistance, int lidarFOVDeg, float contactRadius, int cameraFOVDeg,
                                   float headX, float headY, float frontLidarDistance, float rearLidarDistance,
                                   float cameraDistance, int headFOVDeg, float targetRange, int directionRangeDeg,
                                   int maxRotRange, int maxRotPps, int maxSpeed, float decelerateDistance,
                                   long sendInterval, long scanInterval) {
        return new RobotSpec(maxRadarDistance, Angle.fromDeg(lidarFOVDeg), contactRadius, Angle.fromDeg(cameraFOVDeg),
                new Point2D.Float(headX, headY), frontLidarDistance, rearLidarDistance, cameraDistance,
                Angle.fromDeg(headFOVDeg), targetRange, Angle.fromDeg(directionRangeDeg),
                Angle.fromDeg(maxRotRange), maxRotPps, maxSpeed, decelerateDistance, sendInterval, scanInterval);
    }

    /**
     * Returns the pulses for the given distance
     *
     * @param distance the distance (m)
     */
    public static float distance2Pulse(float distance) {
        return distance / DISTANCE_PER_PULSE;
    }

    /**
     * Returns the robot specification from JSON configuration
     *
     * @param root    the JSON document
     * @param locator the locator
     */
    public static RobotSpec fromJson(JsonNode root, Locator locator) {
        int lidarFOV = locator.path("lidarFOV").getNode(root).asInt(DEFAULT_LIDAR_FOV_DEG);
        float maxRadarDistance = (float) locator.path("maxRadarDistance").getNode(root).asDouble();
        int cameraFOV = locator.path("cameraFOV").getNode(root).asInt();
        float contactRadius = (float) locator.path("contactRadius").getNode(root).asDouble();
        int headFOV = locator.path("headFOV").getNode(root).asInt(DEFAULT_HEAD_FOV_DEG);
        float headX = (float) locator.path("headX").getNode(root).asDouble(DEFAULT_HEAD_X);
        float headY = (float) locator.path("headY").getNode(root).asDouble(DEFAULT_HEAD_Y);
        float frontLidarDistance = (float) locator.path("frontLidarDistance").getNode(root).asDouble(DEFAULT_FRONT_LIDAR_DISTANCE);
        float rearLidarDistance = (float) locator.path("rearLidarDistance").getNode(root).asDouble(DEFAULT_REAR_LIDAR_DISTANCE);
        float cameraDistance = (float) locator.path("cameraDistance").getNode(root).asDouble(DEFAULT_CAMERA_DISTANCE);
        float targetRange = (float) locator.path("targetRange").getNode(root).asDouble(DEFAULT_TARGET_RANGE);
        int directionRange = locator.path("directionRange").getNode(root).asInt(DEFAULT_DIRECTION_RANGE);
        int maxRotRange = locator.path("maxRotRange").getNode(root).asInt(DEFAULT_MAX_ROT_RANGE);
        int maxRotPps = locator.path("maxRotPps").getNode(root).asInt(DEFAULT_MAX_ROT_PPS);
        int maxSpeed = locator.path("maxSpeed").getNode(root).asInt(MAX_PPS);
        float decelerateDistance = (float) locator.path("decelerateDistance").getNode(root).asDouble(DEFAULT_DECELERATE_DISTANCE);
        long sendInterval = locator.path("sendInterval").getNode(root).asLong(DEFAULT_SEND_INTERVAL);
        long scanInterval = locator.path("scanInterval").getNode(root).asLong(DEFAULT_SEND_INTERVAL);
        return create(maxRadarDistance, lidarFOV, contactRadius, cameraFOV,
                headX, headY, frontLidarDistance, rearLidarDistance, cameraDistance,
                headFOV, targetRange, directionRange, maxRotRange, maxRotPps, maxSpeed, decelerateDistance,
                sendInterval, scanInterval);
    }

    /**
     * Returns the pulses for the given pulses
     *
     * @param x the abscissa (m)
     * @param y the ordinate (m)
     */
    public static Point2D.Float location2Pulses(float x, float y) {
        return new Point2D.Float(distance2Pulse(x), distance2Pulse(y));
    }

    /**
     * Returns the pulses for the given pulses
     *
     * @param location the location (m)
     */
    public static Point2D.Float location2Pulses(Point2D.Float location) {
        return location2Pulses(location.x, location.y);
    }

    /**
     * Returns the distance the given pulses
     *
     * @param pulses the number of pulses
     */
    public static float pulse2Distance(float pulses) {
        return pulses * DISTANCE_PER_PULSE;
    }

    /**
     * Returns the location (m) for the given pulses
     *
     * @param xPulses the x pulse coordinate
     * @param yPulses the y pulse coordinate
     */
    public static Point2D.Float pulses2Location(float xPulses, float yPulses) {
        return new Point2D.Float(pulse2Distance(xPulses), pulse2Distance(yPulses));
    }

    /**
     * Creates the robot specification
     *
     * @param maxRadarDistance   the maximum radar distance (m)
     * @param lidarFOV           the lidar field of view
     * @param contactRadius      the contact radius (m)
     * @param cameraFOV          the camera field of view
     * @param headLocation       the relative sensor pivot location
     * @param frontLidarDistance the distance of front lidar from head (m)
     * @param rearLidarDistance  the distance of rear lidar from head (m)
     * @param cameraDistance     the distance of camera from head (m)
     * @param headFOV            the head field of view (the head rotation angle limit)
     * @param targetRange        the target distance below which the robot stops the movement (m)
     * @param directionRange     the minimum rotation range below which the robot stops rotation
     * @param maxRotRange        the maximum rotation range beyond which the robot rotates at maximum speed
     * @param maxRotPps          the maximum rotation speed (pps)
     * @param maxSpeed           the maximum linear speed (pps)
     * @param decelerateDistance the decelerate distance beyond which the robot moves at maximum speed
     * @param sendInterval       the send status interval (ms)
     * @param scanInterval       the scan interval (ms)
     */
    public RobotSpec(float maxRadarDistance, Angle lidarFOV, float contactRadius, Angle cameraFOV, Point2D headLocation, float frontLidarDistance, float rearLidarDistance, float cameraDistance, Angle headFOV, float targetRange, Angle directionRange, Angle maxRotRange, int maxRotPps, int maxSpeed, float decelerateDistance, long sendInterval, long scanInterval) {
        this.maxRadarDistance = maxRadarDistance;
        this.lidarFOV = requireNonNull(lidarFOV);
        this.contactRadius = contactRadius;
        this.cameraFOV = requireNonNull(cameraFOV);
        this.headLocation = requireNonNull(headLocation);
        this.frontLidarDistance = frontLidarDistance;
        this.rearLidarDistance = rearLidarDistance;
        this.cameraDistance = cameraDistance;
        this.headFOV = requireNonNull(headFOV);
        this.targetRange = targetRange;
        this.directionRange = requireNonNull(directionRange);
        this.maxRotRange = maxRotRange;
        this.maxRotPps = maxRotPps;
        this.maxSpeed = maxSpeed;
        this.decelerateDistance = decelerateDistance;
        this.sendInterval = sendInterval;
        this.scanInterval = scanInterval;
    }

    /**
     * Applies the transformation from camera view coordinates to absolute coordinates
     *
     * @param trans         the current transformation
     * @param robotLocation the robot location
     * @param robotDir      the robot direction
     * @param sensorDir     the relative sensor direction
     */
    public AffineTransform applyCameraView(AffineTransform trans, Point2D robotLocation, Angle robotDir, Angle sensorDir) {
        AffineTransform trans1 = applyRobotView(trans, robotLocation, robotDir);
        trans1.translate(headLocation.getX(), headLocation.getY());
        trans1.rotate(-sensorDir.toRad());
        trans1.translate(0, cameraDistance);
        return trans1;
    }

    /**
     * Applies the transformation from front lidar view coordinates to absolute coordinates
     *
     * @param trans         the current transformation
     * @param robotLocation the robot location
     * @param robotDir      the robot direction
     * @param sensorDir     the relative sensor direction
     */
    public AffineTransform applyFrontLidarView(AffineTransform trans, Point2D robotLocation, Angle robotDir, Angle sensorDir) {
        AffineTransform trans1 = applyHeadView(trans, robotLocation, robotDir);
        trans1.rotate(-sensorDir.toRad());
        trans1.translate(0, frontLidarDistance);
        return trans1;
    }

    /**
     * Applies the transformation from head view coordinates to absolute coordinates
     *
     * @param trans         the current transformation
     * @param robotLocation the robot location
     * @param robotDir      the robot direction
     */
    private AffineTransform applyHeadView(AffineTransform trans, Point2D robotLocation, Angle robotDir) {
        AffineTransform trans1 = applyRobotView(trans, robotLocation, robotDir);
        trans1.translate(headLocation.getX(), headLocation.getY());
        return trans1;
    }

    /**
     * Applies the transformation from rear lidar view coordinates to absolute coordinates
     *
     * @param trans         the current transformation
     * @param robotLocation the robot location
     * @param robotDir      the robot direction
     * @param sensorDir     the relative sensor direction
     */
    public AffineTransform applyRearLidarView(AffineTransform trans, Point2D robotLocation, Angle robotDir, Angle sensorDir) {
        AffineTransform trans1 = applyHeadView(trans, robotLocation, robotDir);
        trans1.rotate(PI - sensorDir.toRad());
        trans1.translate(0, rearLidarDistance);
        return trans1;
    }

    /**
     * Returns the camera location
     *
     * @param robotLocation the robot location
     * @param robotDir      the robot direction
     * @param sensorDir     the relative sensor direction
     */
    public Point2D.Float cameraLocation(Point2D robotLocation, Angle robotDir, Angle sensorDir) {
        return (Point2D.Float) applyCameraView(new AffineTransform(), robotLocation, robotDir, sensorDir)
                .transform(new Point2D.Float(), null);
    }

    /**
     * Returns the front lidar absolute location
     *
     * @param robotLocation the robot location
     * @param robotDir      the robot direction
     * @param sensorDir     the relative sensor direction
     */
    public Point2D.Float frontLidarLocation(Point2D robotLocation, Angle robotDir, Angle sensorDir) {
        return (Point2D.Float) applyFrontLidarView(new AffineTransform(), robotLocation, robotDir, sensorDir)
                .transform(new Point2D.Float(), null);
    }

    /**
     * Returns the head absolute location
     *
     * @param robotLocation the robot location
     * @param robotDir      the robot direction
     */
    public Point2D.Float headLocation(Point2D robotLocation, Angle robotDir) {
        return (Point2D.Float) applyHeadView(new AffineTransform(), robotLocation,
                robotDir).transform(new Point2D.Float(), null);
    }

    /**
     * Returns the front lidar absolute location
     *
     * @param robotLocation the robot location
     * @param robotDir      the robot direction
     * @param sensorDir     the relative sensor direction
     */
    public Point2D.Float rearLidarLocation(Point2D robotLocation, Angle robotDir, Angle sensorDir) {
        return (Point2D.Float) applyRearLidarView(new AffineTransform(), robotLocation, robotDir, sensorDir)
                .transform(new Point2D.Float(), null);
    }
}
