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

import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

import static java.util.Objects.requireNonNull;

/**
 * Models the world by interpreting incoming sensor and event flows, maintaining the global
 * occupancy radar map, the robot-relative egocentric map, and detected fiducial markers.
 */
public class WorldModeller implements Perceptor {
    public static final String SCHEMA_NAME = "https://mmarini.org/wheelly/world-modeller-schema-1.0";
    public static final double DEFAULT_RESOLUTION = 0.2;
    public static final String MAP_SIZE_ID = "mapSize";
    public static final String EGOCENTRIC_MAP_SIZE_ID = "egocentricMapSize";
    public static final String MAP_RESOLUTION_ID = "mapResolution";
    public static final String LIDAR_LOG_ODD_SCALE_ID = "lidarLogOddScale";
    public static final String CONTACTS_LOG_ODD_SCALE_ID = "contactsLogOddScale";
    public static final float DEFAULT_LIDAR_LOG_ODD_SCALE = 0.01f;
    public static final float DEFAULT_CONTACTS_LOG_ODD_SCALE = 0.01f;

    /**
     * Creates a {@code WorldModeller} instance from the root of a JSON configuration document.
     *
     * @param root    the root JSON document
     * @param ignored the configuration file path (unused; the root locator is used instead)
     * @return a configured {@code WorldModeller} instance
     */
    public static WorldModeller create(JsonNode root, Path ignored) {
        return create(root, Locator.root());
    }

    /**
     * Creates a {@link WorldModeller} instance from a JSON configuration node.
     * <p>
     * The JSON node is validated against {@value #SCHEMA_NAME} before initialising the marker
     * locator, occupancy mapper, log-odds scaling factors, and grid topologies for both the
     * global radar map and the robot-relative egocentric map.
     * </p>
     *
     * @param root    the root JSON document
     * @param locator the locator pointing to the world modeller definition within the document
     * @return a configured {@link WorldModeller} instance
     * @throws NullPointerException     if {@code root} or {@code locator} is {@code null}
     * @throws IllegalArgumentException if the configuration node fails validation against {@value #SCHEMA_NAME}
     */
    public static WorldModeller create(JsonNode root, Locator locator) {
        WheellyJsonSchemas.instance().validateOrThrow(locator.getNode(root), SCHEMA_NAME);
        MarkerLocator markerModeller = MarkerLocator.create(root, locator);
        int mapSize = locator.path(MAP_SIZE_ID).getNode(root).asInt();
        int egocentricMapSize = locator.path(EGOCENTRIC_MAP_SIZE_ID).getNode(root).asInt();
        float mapResolution = (float) (locator.path(MAP_RESOLUTION_ID).getNode(root).asDouble(DEFAULT_RESOLUTION));
        float lidarLogOddScale = (float) (locator.path(LIDAR_LOG_ODD_SCALE_ID).getNode(root).asDouble(DEFAULT_LIDAR_LOG_ODD_SCALE));
        float contactsLogOddScale = (float) (locator.path(CONTACTS_LOG_ODD_SCALE_ID).getNode(root).asDouble(DEFAULT_CONTACTS_LOG_ODD_SCALE));
        SquareGridTopology radarTopology = SquareGridTopology.fromCentre(0, 0, mapSize, mapResolution);
        SquareGridTopology egocentricTopology = SquareGridTopology.fromCentre(0, 0, egocentricMapSize, mapResolution);
        OccupancyMapper mapper = OccupancyMapper.create(root, locator);
        return new WorldModeller(markerModeller, mapper, lidarLogOddScale, contactsLogOddScale, radarTopology, egocentricTopology, null);
    }

    /**
     * Loads and instantiates a {@code WorldModeller} from a configuration file.
     *
     * @param file the path to the configuration file
     * @return a configured {@code WorldModeller} instance
     * @throws Throwable if an I/O, parsing, or validation error occurs whilst loading the file
     */
    public static WorldModeller fromFile(Path file) throws Throwable {
        return Utils.createObject(file);
    }

    private final MarkerLocator markerLocator;
    private final OccupancyMapper mapper;
    private final SquareGridTopology radarTopology;
    private final SquareGridTopology egocentricTopology;
    private Consumer<Tuple2<WorldModel, RobotCommand>> onDecision;
    private WorldModelSpec worldSpec;
    private WorldModel currentModel;
    private Controller controller;
    private DecisionMaker<WorldModel, RobotCommand> decisionMaker;

    /**
     * Constructs a {@link WorldModeller} with the specified marker locator, occupancy mapper,
     * log-odds scaling factors, grid topologies, and optional decision callback.
     *
     * @param markerLocator       the locator used to estimate robot pose from visual markers
     * @param mapper              the occupancy mapper used to update and transform occupancy grids
     * @param lidarLogOddScale    the scaling factor for LiDAR log-odds values
     * @param contactsLogOddScale the scaling factor for contact-sensor log-odds values
     * @param radarTopology       the grid topology defining the global radar map
     * @param egocentricTopology  the grid topology defining the robot-relative egocentric map
     * @param onDecision          an optional callback invoked with the updated {@link WorldModel} and
     *                            generated {@link RobotCommand} upon each decision step; may be {@code null}
     * @throws NullPointerException if {@code markerLocator}, {@code mapper}, {@code radarTopology},
     *                              or {@code egocentricTopology} is {@code null}
     */
    protected WorldModeller(MarkerLocator markerLocator, OccupancyMapper mapper, float lidarLogOddScale, float contactsLogOddScale, SquareGridTopology radarTopology, SquareGridTopology egocentricTopology,
                            Consumer<Tuple2<WorldModel, RobotCommand>> onDecision) {
        this.mapper = requireNonNull(mapper);
        this.radarTopology = requireNonNull(radarTopology);
        this.egocentricTopology = requireNonNull(egocentricTopology);
        this.onDecision = onDecision;
        this.worldSpec = new WorldModelSpec(null, radarTopology, egocentricTopology, lidarLogOddScale, contactsLogOddScale);
        this.markerLocator = requireNonNull(markerLocator);
    }

    /**
     * Resets the global occupancy radar map and clears all tracked fiducial markers.
     *
     * @return the cleared {@link WorldModel}, or {@code null} if no model has been initialised yet
     */
    @Override
    public WorldModel clearRadarMap() {
        WorldModel model = currentModel;
        if (model != null) {
            OccupancyMap clearMap = OccupancyMap.create(radarTopology, worldSpec.lidarLogOddScale(), worldSpec.contactsLogOddScale());
            model = model.occupancyMap(clearMap)
                    .markers(Map.of());
            currentModel = model;
        }
        return model;
    }

    /**
     * Binds this modeller to a robot controller, subscribing to status latch, inference, and
     * connection readiness events.
     *
     * @param controller the controller API to connect
     * @return the current {@code WorldModeller} instance for method chaining
     */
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

    /**
     * Sets the decision-making strategy used to compute robot commands during inference.
     *
     * @param decisionMaker the decision maker instance
     */
    @Override
    public void decisionMaker(DecisionMaker<WorldModel, RobotCommand> decisionMaker) {
        this.decisionMaker = decisionMaker;
    }

    /**
     * Initialises the modeller with the given robot specifications and connects it to the controller.
     *
     * @param robotSpec  the physical and sensor specifications of the robot
     * @param controller the controller API to connect
     */
    @Override
    public void init(RobotSpec robotSpec, ControllerApi controller) {
        setRobotSpec(robotSpec);
        connectController(controller);
    }

    /**
     * Handles controller connection state changes, clearing the radar map upon connection.
     *
     * @param connected {@code true} if the controller is connected and ready
     */
    private void onConnected(boolean connected) {
        if (connected) {
            clearRadarMap();
        }
    }

    /**
     * Registers an additional listener to be notified whenever a decision command is produced.
     *
     * @param callback the consumer receiving the evaluated {@link WorldModel} and resulting {@link RobotCommand}
     */
    @Override
    public void onDecision(Consumer<Tuple2<WorldModel, RobotCommand>> callback) {
        requireNonNull(callback);
        onDecision = onDecision != null ? onDecision.andThen(callback) : callback;
    }

    /**
     * Executes an inference cycle on the current world model, dispatches the resulting command
     * to the controller, and notifies registered decision listeners.
     *
     * @param robotStatus the current robot status triggering the inference step
     * @throws IllegalStateException if no {@link DecisionMaker} has been configured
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
    }

    /**
     * Handles a latched robot status update, initialising the world model on the first tick
     * and integrating new sensor readings and camera events.
     *
     * @param robotStatus the latched robot status
     */
    public void onLatch(RobotStatus robotStatus) {
        WorldModel model = currentModel;
        if (model == null) {
            OccupancyMap map = OccupancyMap.create(radarTopology, worldSpec.lidarLogOddScale(), worldSpec.contactsLogOddScale());
            Map<Integer, FiducialMarker> markers = Map.of();
            model = new WorldModel(worldSpec, robotStatus, map, null, null, markers, null);
        }
        model = this.updateStatus(model, robotStatus);
        currentModel = model;
    }

    /**
     * Updates the robot specifications within the current world model specification.
     *
     * @param robotSpec the robot specifications
     * @return the current {@code WorldModeller} instance for method chaining
     */
    public WorldModeller setRobotSpec(RobotSpec robotSpec) {
        this.worldSpec = worldSpec.setRobotSpec(robotSpec);
        return this;
    }

    /**
     * Enriches the given world model with the robot-relative egocentric occupancy map and
     * collision map required for decision-making inference.
     *
     * @param model the base world model to enrich
     * @return a new {@link WorldModel} containing the updated egocentric and collision maps
     */
    @Override
    public WorldModel updateForInference(WorldModel model) {
        RobotStatus robotStatus = model.robotStatus();
        // Create the robot-relative radar map
        OccupancyMap map = model.occupancyMap();
        OccupancyMap egoMap = mapper.egocentricMap(map,
                robotStatus.location(), robotStatus.direction(),
                egocentricTopology);
        CollisionMap collisionMap = CollisionMap.create(map);
        return model.egocentricMap(egoMap).collisionMap(collisionMap);
    }

    /**
     * Updates the world model with the latest robot pose, occupancy map sensor readings, and
     * any newly correlated camera events for fiducial marker tracking.
     *
     * @param model  the current world model
     * @param status the latest robot status
     * @return an updated {@link WorldModel} instance
     */
    public WorldModel updateStatus(WorldModel model, RobotStatus status) {
        OccupancyMap map = updatedOccupancyMap(model.occupancyMap(), status);
        model = model.robotStatus(status)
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
    private OccupancyMap updatedOccupancyMap(OccupancyMap map, RobotStatus status) {
        float frontDistance = status.frontDistance();
        boolean frontSignal = frontDistance > 0 && frontDistance < status.robotSpec().maxRadarDistance();
        float rearDistance = status.rearDistance();
        boolean rearSignal = rearDistance > 0 && rearDistance < status.robotSpec().maxRadarDistance();

        OccupancyMap updatedMap = mapper.updateLidars(map, status.headAbsDirection(),
                status.frontLidarLocation(), frontDistance, frontSignal,
                status.rearLidarLocation(), rearDistance, rearSignal);
        float contactDistance = status.robotSpec().contactRadius();
        updatedMap = mapper.updateContacts(updatedMap, status.location(), status.direction(), contactDistance,
                status.canMoveForward(), status.canMoveBackward());
        return updatedMap;
    }

    /**
     * Returns the current specification of the world model.
     *
     * @return the {@link WorldModelSpec} instance
     */
    @Override
    public WorldModelSpec worldModelSpec() {
        return worldSpec;
    }

}
