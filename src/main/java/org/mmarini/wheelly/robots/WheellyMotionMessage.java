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

package org.mmarini.wheelly.robots;

import org.mmarini.wheelly.utils.Angle;

import java.awt.geom.Point2D;
import java.util.Objects;

import static java.util.Objects.requireNonNull;
import static org.mmarini.wheelly.robots.RobotSpec.pulses2Location;


/**
 * Contains the telemetry and motion information emitted by the Wheelly robot.
 * This record holds parameters related to robot odometry, motor statuses,
 * targets, and simulated timeline markers.
 *
 * @param time           the simulation marker time in milliseconds (ms)
 * @param xPulses        the robot location coordinates along the X axis measured in pulses
 * @param yPulses        the robot location coordinates along the Y axis measured in pulses
 * @param directionDeg   the robot direction angle in degrees (DEG)
 * @param leftPps        the actual speed of the left motor in pulses per second (pps)
 * @param rightPps       the actual speed of the right motor in pulses per second (pps)
 * @param imuFailure     the IMU status indicator flag, where non-zero signals a failure
 * @param status         the functional status indicator
 * @param targetDeg      the target heading angle in degrees (DEG)
 * @param leftTargetPps  the target speed setpoint for the left motor in pulses per second (pps)
 * @param rightTargetPps the target speed setpoint for the right motor in pulses per second (pps)
 * @param leftPower      the raw power level value assigned to the left motor
 * @param rightPower     the raw power level value assigned to the right motor
 * @param xTarget        the target position coordinates along the X axis measured in pulses
 * @param yTarget        the target position coordinates along the Y axis measured in pulses
 * @param direction      the computed complex vector representing the robot current direction
 * @param targetDir      the computed complex vector representing the target direction
 * @param location       the mapped 2D coordinate point representing the robot position
 * @param target         the mapped 2D coordinate point representing the target position
 */
public record WheellyMotionMessage(long time, float xPulses, float yPulses,
                                   int directionDeg, float leftPps, float rightPps, int imuFailure,
                                   MotionStatusId status,
                                   int targetDeg, int leftTargetPps, int rightTargetPps, int leftPower, int rightPower,
                                   float xTarget, float yTarget, Angle direction,
                                   Angle targetDir, Point2D.Float location, Point2D.Float target)
        implements WheellyMessage {
    /**
     * A default telemetry message template initialised with zero values.
     */
    public static final WheellyMotionMessage DEFAULT_MESSAGE = new WheellyMotionMessage(0, 0, 0,
            0, 0, 0, 0, MotionStatusId.HALT, 0, 0, 0, 0, 0, 0, 0);

    /**
     * Initialises a {@link WheellyMotionMessage} with a reduced set of parameters,
     * automatically computing the directional complex vectors and 2D coordinate points
     * from the raw pulses and angles provided.
     *
     * @param time           the simulation marker time in milliseconds (ms)
     * @param xPulses        the robot location coordinates along the X axis measured in pulses
     * @param yPulses        the robot location coordinates along the Y axis measured in pulses
     * @param directionDeg   the robot direction angle in degrees (DEG)
     * @param leftPps        the actual speed of the left motor in pulses per second (pps)
     * @param rightPps       the actual speed of the right motor in pulses per second (pps)
     * @param imuFailure     the IMU status indicator flag, where non-zero signals a failure
     * @param status         the functional status indicator
     * @param targetDeg      the target heading angle in degrees (DEG)
     * @param leftTargetPps  the target speed setpoint for the left motor in pulses per second (pps)
     * @param rightTargetPps the target speed setpoint for the right motor in pulses per second (pps)
     * @param leftPower      the raw power level value assigned to the left motor
     * @param rightPower     the raw power level value assigned to the right motor
     * @param xTarget        the target position coordinates along the X axis measured in pulses
     * @param yTarget        the target position coordinates along the Y axis measured in pulses
     */
    public WheellyMotionMessage(long time, float xPulses, float yPulses, int directionDeg,
                                float leftPps, float rightPps, int imuFailure, MotionStatusId status,
                                int targetDeg, int leftTargetPps, int rightTargetPps, int leftPower, int rightPower,
                                float xTarget, float yTarget) {
        this(time, xPulses, yPulses,
                directionDeg, leftPps, rightPps, imuFailure, status, targetDeg, leftTargetPps, rightTargetPps,
                leftPower, rightPower,
                xTarget, yTarget,
                Angle.fromDeg(directionDeg),
                Angle.fromDeg(targetDeg), pulses2Location(xPulses, yPulses),
                pulses2Location(xTarget, yTarget));
    }

    /**
     * Compact constructor for the {@link WheellyMotionMessage} record.
     * Validates that all object properties are non-null upon instantiation.
     *
     * @throws NullPointerException if {@code direction}, {@code targetDir}, {@code location}, or {@code target} is {@code null}
     */
    public WheellyMotionMessage {
        requireNonNull(status);
        requireNonNull(direction);
        requireNonNull(targetDir);
        requireNonNull(location);
        requireNonNull(target);
    }

    /**
     * Returns a copy of this message with the specified direction,
     * recalculating the complex directional vector if the new direction differs
     * from the current one.
     *
     * @param directionDeg the new direction angle in degrees (DEG)
     * @return a {@link WheellyMotionMessage} instance with the updated direction,
     * or this instance if the direction is unchanged
     */
    public WheellyMotionMessage direction(int directionDeg) {
        return directionDeg != this.directionDeg
                ? new WheellyMotionMessage(time,
                xPulses, yPulses, directionDeg, leftPps, rightPps, imuFailure, status, targetDeg,
                leftTargetPps, rightTargetPps, leftPower, rightPower, xTarget, yTarget,
                Angle.fromDeg(directionDeg), targetDir, location, target)
                : this;
    }

    /**
     * Returns a copy of this message with the specified robot location pulses,
     * creating a new instance if either the X or Y pulse values differ from the current ones.
     *
     * @param xPulses the new robot location coordinates along the X axis measured in pulses
     * @param yPulses the new robot location coordinates along the Y axis measured in pulses
     * @return a {@link WheellyMotionMessage} instance with the updated pulses,
     * or this instance if the pulses are unchanged
     */
    public WheellyMotionMessage pulses(float xPulses, float yPulses) {
        return xPulses != this.xPulses || yPulses != this.yPulses
                ? new WheellyMotionMessage(time, xPulses, yPulses, directionDeg, leftPps, rightPps,
                imuFailure, status, targetDeg, leftTargetPps, rightTargetPps,
                leftPower, rightPower, xTarget, yTarget, direction, targetDir,
                pulses2Location(xPulses, yPulses), target)
                : this;
    }

    /**
     * Returns a copy of this message with the specified functional status indicator,
     * creating a new instance if the status value differs from the current one.
     *
     * @param status the new functional status indicator flag (where non-zero indicates a halt state)
     * @return a {@link WheellyMotionMessage} instance with the updated status,
     * or this instance if the status is unchanged
     */
    public WheellyMotionMessage status(MotionStatusId status) {
        return Objects.equals(status, this.status)
                ? this
                : new WheellyMotionMessage(time, xPulses, yPulses, directionDeg, leftPps, rightPps,
                imuFailure, status, targetDeg, leftTargetPps, rightTargetPps, leftPower, rightPower,
                xTarget, yTarget, direction, targetDir, location, target);
    }

    /**
     * Returns a copy of this message with the specified simulation marker time,
     * creating a new instance if the time value differs from the current one.
     *
     * @param time the new simulation marker time in milliseconds (ms)
     * @return a {@link WheellyMotionMessage} instance with the updated time,
     * or this instance if the time is unchanged
     */
    public WheellyMotionMessage time(long time) {
        return time != this.time
                ? new WheellyMotionMessage(time, xPulses, yPulses, directionDeg, leftPps, rightPps, imuFailure, status,
                targetDeg, leftTargetPps, rightTargetPps, leftPower, rightPower, xTarget, yTarget,
                direction, targetDir, location, target)
                : this;
    }
}
