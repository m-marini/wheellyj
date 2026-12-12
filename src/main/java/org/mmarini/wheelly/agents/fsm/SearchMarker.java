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
import org.mmarini.wheelly.perception.WorldModel;
import org.mmarini.wheelly.utils.WheellyJsonSchemas;
import org.mmarini.yaml.Locator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.geom.Point2D;

import static org.mmarini.wheelly.agents.fsm.StateResult.*;
import static org.mmarini.wheelly.behaviours.MoveActionId.TRACK_MARKER;

/**
 * Generates the fiducial marker search and approach behaviour within the finite state machine.
 * <p>
 * Once both head and movement actions are uncommitted, this state checks whether any
 * fiducial markers are perceived in the world model and initiates a tracking movement
 * until the target is reached.
 * </p>
 * <p>
 * Emitted events:
 * <ul>
 *   <li>{@code blocked}, {@code frontBlocked}, {@code rearBlocked} — generated upon contact sensor triggers</li>
 *   <li>{@code timeout} — generated when the state exceeds its allotted execution duration</li>
 *   <li>{@code notFound} — generated if no fiducial markers are currently present in the world model</li>
 *   <li>{@code completed} — generated once the robot reaches the target marker</li>
 * </ul>
 * </p>
 */
public class SearchMarker extends AbstractStateNode {
    public static final String SCHEMA_NAME = "https://mmarini.org/wheelly/fsm-state-search-marker-schema-0.1";
    public static final double SQRT2 = Math.sqrt(2);
    private static final Logger logger = LoggerFactory.getLogger(SearchMarker.class);

    /**
     * Creates a {@code SearchMarker} state instance from a JSON configuration node.
     *
     * @param root    the root configuration document
     * @param locator the locator pointing to the search marker state definition
     * @param id      the unique identifier of this state
     * @return a configured {@link SearchMarker} instance
     */
    public static SearchMarker create(JsonNode root, Locator locator, String id) {
        WheellyJsonSchemas.instance().validateOrThrow(locator.getNode(root), SCHEMA_NAME);
        long timeout = locator.path(TIMEOUT_ID).getNode(root).asLong(DEFAULT_TIMEOUT);
        return new SearchMarker(id, timeout);
    }

    /**
     * Constructs a {@code SearchMarker} state with the specified identifier and timeout.
     *
     * @param id      the state identifier
     * @param timeout the execution timeout in milliseconds
     */
    protected SearchMarker(String id, long timeout) {
        super(id, timeout);
        setStepFunction(this::waitForUncommitted);
    }

    /**
     * Initialises the search marker state upon entry by resetting the step function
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
     * Waits for acknowledgement that the marker tracking movement action has started executing.
     *
     * @param ctx the finite state machine execution context
     * @return a {@link StateResult#trackMarker()} command once acknowledged, or {@code null} while awaiting acknowledgement
     */
    private StateResult waitForAckMovement(FsmContextApi ctx) {
        if (!TRACK_MARKER.equals(ctx.state().moveActionId())) {
            return null;
        }
        logger.atDebug().log("waitForAckMovement ack");
        setStepFunction(this::waitForTargetReached);
        return waitForTargetReached(ctx);
    }

    /**
     * Waits for the marker tracking movement action to reach completion.
     *
     * @param ctx the finite state machine execution context
     * @return {@link StateResult#completed()} once the target marker is reached, or {@code null} while moving
     */
    private StateResult waitForTargetReached(FsmContextApi ctx) {
        BehaviourState state = ctx.state();
        if (!state.moveActionCompleted()) {
            return null;
        }
        // Search for minimum marker distance
        WorldModel worldModel = state.worldModel();
        Point2D robotLocation = worldModel.robotStatus().location();
        double distance = worldModel.markers().values().stream()
                .mapToDouble(f -> robotLocation.distance(f.location()))
                .min()
                .orElse(0);
        if (distance > state.config().markerStopDistance() * SQRT2) {
            logger.atDebug().log("waitForTargetReached not found");
            return notFound();
        } else {
            logger.atDebug().log("waitForTargetReached completed");
            return completed();
        }
    }

    /**
     * Waits until both head and movement actions are uncommitted, verifies whether any
     * fiducial markers exist in the world model, and initiates tracking if at least one is present.
     *
     * @param ctx the finite state machine execution context
     * @return {@link StateResult#notFound()} if no markers are available,
     * {@link StateResult#trackMarker()} once a marker is detected,
     * or {@code null} while actions remain committed
     */
    private StateResult waitForUncommitted(FsmContextApi ctx) {
        BehaviourState state = ctx.state();
        if (!state.uncommited()) {
            return null;
        }
        logger.atDebug().log("waitForUncommitted uncommitted");
        WorldModel worldModel = state.worldModel();
        if (worldModel.markers().isEmpty()) {
            logger.atDebug().log("waitForTargetReached not found");
            return notFound();
        }
        setStepFunction(this::waitForAckMovement);
        return trackMarker();
    }
}

