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

package org.mmarini.wheelly.agents.fsm;

import com.fasterxml.jackson.databind.JsonNode;
import org.mmarini.wheelly.behaviours.BehaviourState;
import org.mmarini.wheelly.control.RobotStatus;
import org.mmarini.wheelly.perception.FiducialMarker;
import org.mmarini.wheelly.perception.WorldModel;
import org.mmarini.wheelly.robots.RobotSpec;
import org.mmarini.wheelly.utils.Angle;
import org.mmarini.wheelly.utils.WheellyJsonSchemas;
import org.mmarini.yaml.Locator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.geom.Point2D;
import java.util.Comparator;

import static org.mmarini.wheelly.agents.fsm.StateResult.notFound;

/**
 * Generates the marker-facing and distance-holding behaviour within the finite state machine.
 * <p>
 * Once both head and movement actions are uncommitted, this state locates the nearest
 * perceived fiducial marker and issues corrective micro-movements to keep the robot
 * aligned towards the marker within the configured {@code [minDistance, maxDistance]}
 * range measured from the front LiDAR sensor.
 * </p>
 * <p>
 * Emitted events:
 * <ul>
 *   <li>{@code blocked}, {@code frontBlocked}, {@code rearBlocked} — generated upon contact sensor triggers</li>
 *   <li>{@code timeout} — generated when the state exceeds its allotted execution duration</li>
 *   <li>{@code notFound} — generated if no fiducial markers are currently present in the world model</li>
 * </ul>
 * </p>
 */
public class FaceMarker extends AbstractStateNode {
    public static final String SCHEMA_NAME = "https://mmarini.org/wheelly/fsm-state-face-marker-schema-0.1";
    public static final double DEFAULT_MIN_DISTANCE = 0.3;
    public static final double DEFAULT_MAX_DISTANCE = 0.8;
    public static final String MIN_DISTANCE_ID = "minDistance";
    public static final String MAX_DISTANCE_ID = "maxDistance";
    private static final Logger logger = LoggerFactory.getLogger(FaceMarker.class);

    /**
     * Creates a {@code FaceMarker} state instance from a JSON configuration node.
     *
     * @param root    the root configuration document
     * @param locator the locator pointing to the face marker state definition
     * @param id      the unique identifier of this state
     * @return a configured {@link FaceMarker} instance
     */
    public static FaceMarker create(JsonNode root, Locator locator, String id) {
        WheellyJsonSchemas.instance().validateOrThrow(locator.getNode(root), SCHEMA_NAME);
        long timeout = locator.path(TIMEOUT_ID).getNode(root).asLong(DEFAULT_TIMEOUT);
        double minDistance = locator.path(MIN_DISTANCE_ID).getNode(root).asDouble(DEFAULT_MIN_DISTANCE);
        double maxDistance = locator.path(MAX_DISTANCE_ID).getNode(root).asDouble(DEFAULT_MAX_DISTANCE);
        return new FaceMarker(id, timeout, minDistance, maxDistance);
    }

    private final double minDistance;
    private final double maxDistance;

    /**
     * Constructs a {@code FaceMarker} state with the specified identifier, timeout, and distance bounds.
     *
     * @param id          the state identifier
     * @param timeout     the execution timeout in milliseconds
     * @param minDistance the minimum allowed distance from the front LiDAR to the marker (in metres)
     * @param maxDistance the maximum allowed distance from the front LiDAR to the marker (in metres)
     */
    protected FaceMarker(String id, long timeout, double minDistance, double maxDistance) {
        super(id, timeout);
        this.minDistance = minDistance;
        this.maxDistance = maxDistance;
        setStepFunction(this::waitForUncommitted);
    }

    /**
     * Initialises the face marker state upon entry by resetting the step function
     * to await uncommitted actions.
     *
     * @param context the finite state machine execution context
     */
    @Override
    public void entry(FsmContextApi context) {
        super.entry(context);
        setStepFunction(this::waitForUncommitted);
    }

    /**
     * Waits until both head and movement actions are uncommitted, locates the nearest
     * fiducial marker, and selects the appropriate alignment or distance-adjustment command.
     *
     * @param ctx the finite state machine execution context
     * @return {@link StateResult#notFound()} if no marker is perceived,
     * {@link StateResult#turnToMarker()} if the marker lies outside the angular tolerance,
     * {@link StateResult#microBackward()} or {@link StateResult#microForward()} to restore the target distance range,
     * {@link StateResult#completeLookMarker()} when properly aligned and positioned,
     * or {@code null} while actions remain committed
     */
    private StateResult waitForUncommitted(FsmContextApi ctx) {
        BehaviourState state = ctx.state();
        if (!state.uncommited()) {
            return null;
        }
        logger.atDebug().log("waitForUncommitted uncommited");
        // Search for the nearest fiducial marker
        WorldModel worldModel = ctx.state().worldModel();
        RobotStatus robotStatus = worldModel.robotStatus();
        Point2D.Float robotLocation = robotStatus.location();
        Point2D.Float markerLocation = worldModel.markers().values().stream()
                .map(FiducialMarker::location)
                .min(Comparator.comparingDouble(robotLocation::distanceSq))
                .orElse(null);
        if (markerLocation == null) {
            logger.atDebug().log("waitForUncommitted not found");
            return notFound();
        }
        // Check angular alignment towards the marker
        Angle markerDir = Angle.direction(robotLocation, markerLocation);
        Angle markerRelDir = markerDir.sub(robotStatus.direction());
        RobotSpec spec = robotStatus.robotSpec();
        boolean isInDirRange = markerRelDir.isCloseTo(spec.directionRange());
        if (!isInDirRange) {
            logger.atDebug().log("waitForUncommitted turn to marker");
            return StateResult.turnToMarker();
        }
        // Check front LiDAR distance bounds to the marker
        double distance = markerLocation.distance(robotStatus.frontLidarLocation());
        if (distance < minDistance) {
            logger.atDebug().log("waitForUncommitted micro backward");
            return StateResult.microBackward();
        }
        if (distance > maxDistance) {
            logger.atDebug().log("waitForUncommitted micro forward");
            return StateResult.microForward();
        }
        logger.atDebug().log("waitForUncommitted completed");
        return StateResult.completeLookMarker();
    }
}
