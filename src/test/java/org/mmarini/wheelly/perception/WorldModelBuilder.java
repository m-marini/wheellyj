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

import org.mmarini.Tuple2;
import org.mmarini.wheelly.control.RobotStatus;
import org.mmarini.wheelly.control.RobotStatusBuilder;
import org.mmarini.wheelly.robots.HeadStatusId;
import org.mmarini.wheelly.rrt.OccupancyMapBuilder;
import org.mmarini.wheelly.utils.Angle;

import java.awt.geom.Point2D;
import java.util.Map;

import static org.mmarini.wheelly.perception.WorldModeller.DEFAULT_CONTACTS_LOG_ODD_SCALE;
import static org.mmarini.wheelly.perception.WorldModeller.DEFAULT_LIDAR_LOG_ODD_SCALE;

public class WorldModelBuilder<T extends WorldModelBuilder<T>> {
    public static final float MARKER_SIZE = 0.3f;
    public static final String ROBOT_ID = "^";

    private final OccupancyMapBuilder mapBuilder;
    private final RobotStatusBuilder robotStatusBuilder;
    private final MarkersBuilder markersBuilder;

    public WorldModelBuilder() {
        this.robotStatusBuilder = new RobotStatusBuilder();
        this.markersBuilder = new MarkersBuilder();
        this.mapBuilder = new OccupancyMapBuilder();
    }

    public T addContactsCell(Point2D.Float location) {
        mapBuilder.setContactAt(location);
        return self();
    }

    public T addEchoCell(Point2D.Float location) {
        mapBuilder.setOccupiedAt(location);
        return self();
    }

    public T addEmptyCell(Point2D.Float location) {
        mapBuilder.setEmptyAt(location);
        return self();
    }

    public T addMarker(int id, Point2D.Float location) {
        markersBuilder.addMarker(id, location);
        mapBuilder.setOccupiedAt(location);
        return self();
    }

    /**
     * Adds a new fiducial marker to the world model by calculating its absolute position
     * relative to the robot's current location and orientation.
     * <p>
     * This method computes the absolute bearing of the marker by combining the robot's
     * heading with the relative marker angle. It then projects this polar coordinate
     * into a two-dimensional spatial point based on the specified distance, automatically
     * updating the internal markers builder repository.
     * </p>
     *
     * @param id             the unique identifier to assign to the new marker
     * @param markerDeg      the relative angle to the marker in degrees, measured from
     *                       the robot's current heading
     * @param markerDistance the radial distance from the robot to the physical marker
     * @return a reference to this builder instance to enable fluent method chaining
     */
    public T addMarker(int id, float markerDeg, float markerDistance) {
        Angle robotMarkerDir = Angle.fromDeg(markerDeg).add(robotDir());
        Point2D.Float markerLocation = robotMarkerDir.at(robotLocation(), markerDistance);
        markersBuilder.addMarker(id, markerLocation);
        return self();
    }

    public T addTime(long deltaTime) {
        robotStatusBuilder.addTime(deltaTime);
        markersBuilder.addTime(deltaTime);
        return self();
    }

    public T applyMap(String mapText) {
        mapBuilder.loadMap(mapText);
        markersBuilder.markers(mapBuilder.topology().resolution(), mapText);
        robotLocation(mapText, ROBOT_ID);
        return self();
    }

    public T backward(float distance) {
        robotStatusBuilder.backward(distance);
        return self();
    }

    /**
     *
     * Returns the World model built by the builder
     */
    public WorldModel buildWorldModel() {
        RobotStatus robotStatus = robotStatusBuilder.build();
        WorldModelSpec worldSpec = new WorldModelSpec(robotStatus.robotSpec(),
                mapBuilder.topology(), mapBuilder.topology(),
                DEFAULT_LIDAR_LOG_ODD_SCALE, DEFAULT_CONTACTS_LOG_ODD_SCALE);
        Map<Integer, FiducialMarker> markers = markersBuilder.build();
        OccupancyMap map = mapBuilder.build();
        CollisionMap collisionMap = CollisionMap.create(map);

        MarkerLocator markerLocator = new MarkerLocator(1000, 1000, 1000, 1, MARKER_SIZE);
        WorldModel model = new WorldModel(worldSpec, robotStatus, map, collisionMap, null, markers, null);
        return new WorldModeller(markerLocator, OccupancyMapper.DEFAULT_OCCUPANCY_MAPPER,
                DEFAULT_LIDAR_LOG_ODD_SCALE, DEFAULT_CONTACTS_LOG_ODD_SCALE,
                map.topology(), map.topology(), null)
                .updateForInference(model);
    }

    public T cameraMarker(int markerId) {
        robotStatusBuilder.markerId(markerId);
        return self();
    }

    public T canMoveBackward(boolean canMoveBackward) {
        this.robotStatusBuilder.canMoveBackward(canMoveBackward);
        return self();
    }

    public T canMoveForward(boolean canMoveForward) {
        this.robotStatusBuilder.canMoveForward(canMoveForward);
        return self();
    }

    public T forward(float distance) {
        robotStatusBuilder.forward(distance);
        return self();
    }

    public T frontDistance(float frontDistance) {
        this.robotStatusBuilder.frontDistance(frontDistance);
        return self();
    }

    /**
     * Configures the front distance of the robot based on the tracked position of a
     * specific fiducial marker.
     * <p>
     * This method attempts to retrieve the marker corresponding to the provided identifier
     * from the internal markers' builder. If the marker is found, the robot's front distance
     * is calculated relative to that marker's location, adjusted by the specified delta.
     * If the marker cannot be identified or does not exist, a default fallback behaviour
     * is triggered, resetting the front distance to zero.
     * </p>
     *
     * @param id                 the unique identifier of the target fiducial marker
     * @param deltaFrontDistance the offset value used for fine-tuning or modifying the
     *                           calculated front distance
     * @return a reference to this builder instance to enable fluent method chaining
     */
    public T frontDistanceAtMarker(int id, float deltaFrontDistance) {
        FiducialMarker marker = markersBuilder.build().get(id);
        if (marker != null) {
            robotStatusBuilder.frontDistance(marker.location(), deltaFrontDistance);
        } else {
            robotStatusBuilder.frontDistance(0);
        }
        return self();
    }

    public T frontDistanceAtMarker(int id) {
        return frontDistanceAtMarker(id, 0);
    }

    public T frontSensor(boolean frontSensor) {
        this.robotStatusBuilder.frontSensor(frontSensor);
        return self();
    }

    public T halt() {
        this.robotStatusBuilder.halt();
        return self();
    }

    public T headAngle(int headAngle) {
        this.robotStatusBuilder.headAngle(headAngle);
        return self();
    }

    public T mapContactCells(OccupancyMapBuilder.CellMapper cellMapper) {
        mapBuilder.mapContacts(cellMapper);
        return self();
    }

    public T mapLidarCells(OccupancyMapBuilder.CellMapper cellMapper) {
        mapBuilder.mapLidars(cellMapper);
        return self();
    }

    public T moving(boolean forward) {
        robotStatusBuilder.moving(forward);
        return self();
    }

    public T rearDistance(float rearDistance) {
        this.robotStatusBuilder.rearDistance(rearDistance);
        return self();
    }

    public T rearSensor(boolean rearSensor) {
        this.robotStatusBuilder.rearSensor(rearSensor);
        return self();
    }

    public T robotDir(int robotDirDeg) {
        this.robotStatusBuilder.robotDir(robotDirDeg);
        return self();
    }

    public T robotDir(Angle robotDirDeg) {
        return robotDir(robotDirDeg.toIntDeg());
    }

    public Angle robotDir() {
        return this.robotStatusBuilder.robotDir();
    }

    public T robotHeadStatus(HeadStatusId value) {
        robotStatusBuilder.headStatus(value);
        return self();
    }

    public T robotHeadTarget(Point2D.Float target) {
        robotStatusBuilder.headTarget(target);
        return self();
    }

    public T robotHeadTargetDeg(int targetDeg) {
        robotStatusBuilder.headTargetDeg(targetDeg);
        return self();
    }

    public Point2D.Float robotLocation() {
        return this.robotStatusBuilder.robotLocation();
    }

    public T robotLocation(Point2D.Float robotLocation) {
        this.robotStatusBuilder.robotLocation(robotLocation);
        return self();
    }

    public T robotLocation(String mapText, String id) {
        robotStatusBuilder.robotLocation(OccupancyMapBuilder.parseMap(mapBuilder.topology().resolution(), mapText)
                .filter(t -> id.equals(t.v2()))
                .map(Tuple2::v1)
                .findAny()
                .orElse(new Point2D.Float()));
        return self();
    }

    public T robotSpeed(float leftPps, float rightPps) {
        this.robotStatusBuilder.robotSpeed(leftPps, rightPps);
        return self();
    }

    public T robotTarget(Point2D.Float target) {
        robotStatusBuilder.target(target);
        return self();
    }

    public T robotTargetDeg(int targetDeg) {
        robotStatusBuilder.targetDeg(targetDeg);
        return self();
    }

    public T rotating() {
        this.robotStatusBuilder.rotating();
        return self();
    }

    @SuppressWarnings("unchecked")
    protected final T self() {
        return (T) this;
    }

    public T setRadarDimension(int dimension) {
        mapBuilder.setDimension(dimension);
        return self();
    }

    public T setRadarResolution(float resolution) {
        mapBuilder.setResolution(resolution);
        return self();
    }

    public T time(long time) {
        this.robotStatusBuilder.time(time);
        this.markersBuilder.time(time);
        return self();
    }

    public T updateLidarTime() {
        robotStatusBuilder.updateLidarTime();
        return self();
    }
}
