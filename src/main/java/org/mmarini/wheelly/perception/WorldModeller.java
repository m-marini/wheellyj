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

import com.fasterxml.jackson.databind.JsonNode;
import io.reactivex.rxjava3.schedulers.Schedulers;
import org.mmarini.Tuple2;
import org.mmarini.wheelly.control.Controller;
import org.mmarini.wheelly.control.ControllerApi;
import org.mmarini.wheelly.control.RobotStatus;
import org.mmarini.wheelly.robots.CorrelatedCameraEvent;
import org.mmarini.wheelly.robots.RobotCommand;
import org.mmarini.wheelly.robots.RobotSpec;
import org.mmarini.wheelly.utils.WheellyJsonSchemas;
import org.mmarini.yaml.Locator;
import org.mmarini.yaml.Utils;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

import static java.util.Objects.requireNonNull;
import static org.mmarini.Utils.toPoint2DFloat;

/**
 * Models the world by interpreting the event flow,
 * creating the radar map, the polar map and the robot relative radar map.
 */
public class WorldModeller implements Perceptor {

    public static final String SCHEMA_NAME = "https://mmarini.org/wheelly/world-modeller-schema-0.2";

    /**
     * Returns the world map modeller
     *
     * @param root    the document
     * @param ignored the locator of radar map definition
     */
    public static WorldModeller create(JsonNode root, Path ignored) {
        return create(root, Locator.root());
    }

    /**
     * Returns the world map modeller
     *
     * @param root    the document
     * @param locator the locator of radar map definition
     */
    public static WorldModeller create(JsonNode root, Locator locator) {
        WheellyJsonSchemas.instance().validateOrThrow(locator.getNode(root), SCHEMA_NAME);
        RadarModeller radarModeller = PointRadarModeller.create(root, locator);
        MarkerLocator markerModeller = MarkerLocator.create(root, locator);
        int gridSize = locator.path("robotMapSize").getNode(root).asInt();
        OccupancyMapper1 mapper = OccupancyMapper1.DEFAULT_OCCUPANCY_MAPPER;
        return new WorldModeller(radarModeller, markerModeller, mapper, null, gridSize);
    }

    /**
     * Returns the world modeller loaded from the modeller configuration file
     *
     * @param file the filename
     * @throws IOException in case of error
     */
    public static WorldModeller fromFile(Path file) throws Throwable {
        return Utils.createObject(file);
    }

    private final RadarModeller radarModeller;
    private final MarkerLocator markerLocator;
    private final OccupancyMapper1 mapper;
    private final SquareGridTopology egocentricTopology;
    private Consumer<Tuple2<WorldModel, RobotCommand>> onDecision;
    private WorldModelSpec worldSpec;
    private WorldModel currentModel;
    private Controller controller;
    private DecisionMaker<WorldModel, RobotCommand> decisionMaker;

    /**
     * Creates the world modeller
     *
     * @param radarModeller the radar modeller
     * @param markerLocator the marker locator
     * @param mapper        the occupancy mapper
     * @param onDecision    the inference callback list
     * @param robotMapSize  the robot relative map size
     */
    protected WorldModeller(RadarModeller radarModeller, MarkerLocator markerLocator, OccupancyMapper1 mapper,
                            Consumer<Tuple2<WorldModel, RobotCommand>> onDecision, int robotMapSize) {
        this.radarModeller = requireNonNull(radarModeller);
        this.mapper = requireNonNull(mapper);
        this.onDecision = onDecision;
        this.worldSpec = new WorldModelSpec(null, robotMapSize);
        this.egocentricTopology = SquareGridTopology.fromCentre(0, 0, robotMapSize, (float) radarModeller.topology().cellSize());
        this.markerLocator = requireNonNull(markerLocator);
    }

    @Override
    public WorldModel clearRadarMap() {
        WorldModel model = currentModel;
        if (model != null) {
            OccupancyMap1 clearMap = OccupancyMap1.create(model.occupancyMap().topology());
            model = model.setRadarMap(model.radarMap().clean())
                    .occupancyMap(clearMap)
                    .markers(Map.of());
            currentModel = model;
        }
        return model;
    }

    @Override
    @SuppressWarnings("ResultOfMethodCallIgnored")
    public WorldModeller connectController(ControllerApi controller) {
        this.controller = requireNonNull(controller);
        controller.onLatch(this::onLatch);
        controller.onInference(this::onInference);
        controller.readReady()
                .subscribeOn(Schedulers.computation())
                .subscribe(this::onConnected);
        return this;
    }

    @Override
    public void decisionMaker(DecisionMaker<WorldModel, RobotCommand> decisionMaker) {
        this.decisionMaker = decisionMaker;
    }

    @Override
    public void init(RobotSpec robotSpec, ControllerApi controller) {
        setRobotSpec(robotSpec);
        connectController(controller);
    }

    /**
     * Handles the connection of controller
     *
     * @param connected true if the controller has been connected
     */
    private void onConnected(boolean connected) {
        if (connected) {
            clearRadarMap();
        }
    }

    @Override
    public void onDecision(Consumer<Tuple2<WorldModel, RobotCommand>> callback) {
        requireNonNull(callback);
        onDecision = onDecision != null ? onDecision.andThen(callback) : callback;
    }

    /**
     * Handles the robot status inference
     *
     * @param robotStatus the robot status
     */
    public void onInference(RobotStatus robotStatus) {
        if (decisionMaker == null) {
            throw new IllegalStateException("No decisionMaker set");
        }
        WorldModel model = this.updateForInference(this.currentModel);
        RobotCommand command = decisionMaker.decide(model);
        if (command != null) {
            controller.motionStatus(command.motionStatus());
            controller.headStatus(command.headStatus());
            if (onDecision != null) {
                onDecision.accept(Tuple2.of(model, command));
            }
        }
        if (onDecision != null) {
            onDecision.accept(Tuple2.of(model, command));
        }
    }

    /**
     * Handles the robot status latch
     *
     * @param robotStatus the robot status
     */
    public void onLatch(RobotStatus robotStatus) {
        WorldModel model = currentModel;
        if (model == null) {
            RadarMap radarMap = radarModeller.empty();
            OccupancyMap1 map = OccupancyMap1.create(radarMap.topology().toSquareGridTopology());
            Map<Integer, FiducialMarker> markers = Map.of();
            model = new WorldModel(worldSpec, robotStatus, map, null, null, radarMap, markers, null);
        }
        model = this.updateStatus(model, robotStatus);
        currentModel = model;
    }

    /**
     * Sets the robot specification
     *
     * @param robotSpec the robot specification
     */
    public WorldModeller setRobotSpec(RobotSpec robotSpec) {
        this.worldSpec = worldSpec.setRobotSpec(robotSpec);
        return this;
    }

    /**
     * Returns the new world model updated for inference purpose
     * It creates the polar map
     *
     * @param model the model
     */
    @Override
    public WorldModel updateForInference(WorldModel model) {
        RobotStatus robotStatus = model.robotStatus();
        // Create the robot-relative radar map
        OccupancyMap1 map = model.occupancyMap();
        OccupancyMap1 egoMap = mapper.egocentricMap(map,
                toPoint2DFloat(robotStatus.location()), robotStatus.direction(),
                egocentricTopology);
        CollisionMap collisionMap = CollisionMap.create(map);
        return model.egocentricMap(egoMap).collisionMap(collisionMap);
    }

    /**
     * Returns the new world model updated by current robot status
     * It updates just the robot status, the markers and the radar map in the world model
     *
     * @param model  the current world model
     * @param status the current robot status
     */
    public WorldModel updateStatus(WorldModel model, RobotStatus status) {
        RadarMap newRadarMap = radarModeller.update(model.radarMap(), status);
        OccupancyMap1 map = updatedOccupancyMap(model.occupancyMap(), status);
        model = model.robotStatus(status)
                .setRadarMap(newRadarMap)
                .occupancyMap(map);
        CorrelatedCameraEvent camera = status.cameraEvent();
        CorrelatedCameraEvent prevCamera = model.prevCameraEvent();
        if (!Objects.equals(camera, prevCamera)) {
            // new camera event, new proxy: store camera event and proxy event and reset wait for first proxy
            Map<Integer, FiducialMarker> newMarker = markerLocator.update(model.markers(), camera, status.robotSpec());
            return model.markers(newMarker)
                    .prevCameraEvent(camera);
        }
        return model;
    }

    /**
     * Produces an updated occupancy map by integrating the latest LiDAR and contact sensor
     * readings from the robot's current status.
     * <p>
     * The method first determines whether the front and rear LiDAR distances represent valid
     * obstacle detections (i.e. strictly less than {@code maxRadarDistance}) and delegates the
     * LiDAR log-odds update to the mapper. It then applies the front and rear contact sensor
     * readings—derived from the robot's movement clearance flags and contact radius—to the
     * resulting map.
     *
     * @param map    the current occupancy map to be updated
     * @param status the current status of the robot, providing pose, sensor readings, and specifications
     * @return a new {@link OccupancyMap} incorporating both the LiDAR and contact sensor updates
     */
    private OccupancyMap1 updatedOccupancyMap(OccupancyMap1 map, RobotStatus status) {
        float frontDistance = (float) status.frontDistance();
        boolean frontSignal = frontDistance > 0 && frontDistance < status.robotSpec().maxRadarDistance();
        float rearDistance = (float) status.rearDistance();
        boolean rearSignal = rearDistance > 0 && rearDistance < status.robotSpec().maxRadarDistance();

        OccupancyMap1 updatedMap = mapper.updateLidars(map, status.headAbsDirection(),
                toPoint2DFloat(status.frontLidarLocation()), frontDistance, frontSignal,
                toPoint2DFloat(status.rearLidarLocation()), rearDistance, rearSignal);
        float contactDistance = (float) status.robotSpec().contactRadius();
        updatedMap = mapper.updateContacts(updatedMap, toPoint2DFloat(status.location()), status.direction(), contactDistance,
                status.canMoveForward(), status.canMoveBackward());
        return updatedMap;
    }

    @Override
    public WorldModelSpec worldModelSpec() {
        return worldSpec;
    }

}
