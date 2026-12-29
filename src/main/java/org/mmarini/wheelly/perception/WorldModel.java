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

import org.mmarini.wheelly.control.RobotStatus;
import org.mmarini.wheelly.control.WithRobotStatus;
import org.mmarini.wheelly.robots.CorrelatedCameraEvent;

import java.util.Map;
import java.util.Objects;

import static java.util.Objects.requireNonNull;
/**
 * Immutable snapshot representing the complete perceived state of the robot and its
 * surrounding environment at a given point in time.
 *
 * @param worldSpec       the static specifications and configuration of the world model
 * @param robotStatus     the current pose, velocity, and sensor readings of the robot
 * @param occupancyMap    the probabilistic occupancy grid combining LiDAR and contact sensor log-odds
 * @param collisionMap    the spatial collision map used to evaluate obstacle proximity and physical contacts
 * @param egocentricMap   the robot-centric local occupancy grid oriented relative to the robot's current pose
 * @param markers         a map associating marker identifiers with detected {@link FiducialMarker} instances
 * @param prevCameraEvent the most recent correlated camera event processed by the perception pipeline
 */
public record WorldModel(WorldModelSpec worldSpec, RobotStatus robotStatus,
                         OccupancyMap occupancyMap, CollisionMap collisionMap, OccupancyMap egocentricMap,
                         Map<Integer, FiducialMarker> markers,
                         CorrelatedCameraEvent prevCameraEvent
) implements
        WithRobotStatus, WithFiducialMarkers, WithOccupancyMap, WithEgocentricMap {

    /**
     * Validates the required components of the {@code WorldModel} upon construction.
     *
     * @param worldSpec       the static specifications and configuration of the world model
     * @param robotStatus     the current status of the robot
     * @param occupancyMap    the global probabilistic occupancy grid
     * @param collisionMap    the spatial collision map (may be {@code null} if not computed)
     * @param egocentricMap   the robot-centric local occupancy grid (may be {@code null} if not computed)
     * @param markers         the map of detected fiducial markers
     * @param prevCameraEvent the most recent correlated camera event (may be {@code null} if none processed yet)
     * @throws NullPointerException if {@code worldSpec}, {@code robotStatus}, {@code occupancyMap},
     *                              or {@code markers} is {@code null}
     */

    public WorldModel {
        requireNonNull(worldSpec);
        requireNonNull(robotStatus);
        requireNonNull(markers);
        requireNonNull(occupancyMap);
    }

    public WorldModel collisionMap(CollisionMap collisionMap) {
        return Objects.equals(collisionMap, this.collisionMap)
                ? this
                : new WorldModel(worldSpec, robotStatus, occupancyMap, collisionMap, egocentricMap, markers, prevCameraEvent);
    }

    /**
     * Returns a copy of this {@link WorldModel} with the specified egocentric occupancy map.
     * <p>
     * If the provided map is equal to the current one, this instance is returned unchanged.
     * </p>
     *
     * @param egocentricMap the new egocentric {@link OccupancyMap}
     * @return a {@link WorldModel} instance with the updated egocentric occupancy map, or {@code this} if unchanged
     */
    public WorldModel egocentricMap(OccupancyMap egocentricMap) {
        return Objects.equals(egocentricMap, this.egocentricMap)
                ? this
                : new WorldModel(worldSpec, robotStatus, occupancyMap, collisionMap, egocentricMap, markers, prevCameraEvent);
    }

    @Override
    public RobotStatus getRobotStatus() {
        return robotStatus;
    }

    /**
     * Returns the world model with the markers
     *
     * @param markers the markers
     */
    public WorldModel markers(Map<Integer, FiducialMarker> markers) {
        return Objects.equals(markers, this.markers)
                ? this
                : new WorldModel(worldSpec, robotStatus, occupancyMap, null, egocentricMap, markers, prevCameraEvent);
    }

    /**
     * Returns a {@link WorldModel} instance with the specified occupancy map.
     * <p>
     * Since {@code WorldModel} is immutable, this method returns a new copy with the updated
     * occupancy map if it differs from the current one, or returns the existing instance unchanged
     * if they are equal.
     *
     * @param occupancyMap the new occupancy map to associate with the world model
     * @return a {@link WorldModel} instance containing the given occupancy map (either {@code this}
     * or a newly created copy)
     */
    public WorldModel occupancyMap(OccupancyMap occupancyMap) {
        return Objects.equals(occupancyMap, this.occupancyMap)
                ? this
                : new WorldModel(worldSpec, robotStatus, occupancyMap, collisionMap, egocentricMap, markers, prevCameraEvent);
    }

    /**
     * Returns the world model with the previous camera event
     *
     * @param prevCameraEvent the previous camera event
     */
    public WorldModel prevCameraEvent(CorrelatedCameraEvent prevCameraEvent) {
        return Objects.equals(prevCameraEvent, this.prevCameraEvent)
                ? this
                : new WorldModel(worldSpec, robotStatus, occupancyMap, null, egocentricMap, markers, prevCameraEvent);
    }

    /**
     * Returns the world model with the robotStatus
     *
     * @param robotStatus the robotStatus
     */
    public WorldModel robotStatus(RobotStatus robotStatus) {
        return Objects.equals(robotStatus, this.robotStatus)
                ? this
                : new WorldModel(worldSpec, robotStatus, occupancyMap, null, egocentricMap, markers, prevCameraEvent);
    }
}
