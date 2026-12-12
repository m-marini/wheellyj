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
import org.mmarini.wheelly.utils.WheellyJsonSchemas;
import org.mmarini.yaml.Locator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.geom.Point2D;

import static org.mmarini.wheelly.agents.fsm.StateResult.completed;
import static org.mmarini.wheelly.agents.fsm.StateResult.notFound;
import static org.mmarini.wheelly.behaviours.MoveActionId.EXPLORE_UNKNOWN_AREA;

/**
 * Generates the unknown-area exploration behaviour within the finite-state machine.
 * <p>
 * Once both head and movement actions are uncommitted, this state triggers a movement
 * towards an unexplored region of the map and monitors execution until the destination
 * is reached.
 * </p>
 * <p>
 * Emitted events:
 * <ul>
 *   <li>{@code blocked}, {@code frontBlocked}, {@code rearBlocked} — generated upon contact sensor triggers</li>
 *   <li>{@code timeout} — generated when the state exceeds its allotted execution duration</li>
 *   <li>{@code completed} — generated once the robot reaches the target unknown area</li>
 * </ul>
 * </p>
 */
public class ExploreUnknown extends AbstractStateNode {
    public static final String SCHEMA_NAME = "https://mmarini.org/wheelly/fsm-state-explore-unknown-schema-0.1";
    private static final Logger logger = LoggerFactory.getLogger(ExploreUnknown.class);

    /**
     * Creates an {@link ExploreUnknown} state instance from a JSON configuration node.
     *
     * @param root    the root JSON node containing the state definition
     * @param locator the document locator used to resolve configuration paths
     * @param id      the unique identifier of the FSM state
     * @return a validated and configured {@link ExploreUnknown} instance
     */
    public static ExploreUnknown create(JsonNode root, Locator locator, String id) {
        WheellyJsonSchemas.instance().validateOrThrow(locator.getNode(root), SCHEMA_NAME);
        long timeout = locator.path(TIMEOUT_ID).getNode(root).asLong(DEFAULT_TIMEOUT);
        return new ExploreUnknown(id, timeout);
    }

    private Point2D robotLocation;

    /**
     * Initialises a new unknown-area exploration state with the specified identifier and timeout.
     *
     * @param id      the unique state identifier
     * @param timeout the maximum duration allowed for exploration, in milliseconds
     */
    protected ExploreUnknown(String id, long timeout) {
        super(id, timeout);
        setStepFunction(this::waitForUncommitted);
    }

    /**
     * Initialises the explore-unknown state upon entry by resetting the step function
     * to await uncommitted actions.
     *
     * @param context the finite-state machine execution context
     */
    @Override
    public void entry(FsmContextApi context) {
        super.entry(context);
        setStepFunction(this::waitForUncommitted);
    }

    /**
     * Waits for acknowledgement that the unknown-area exploration movement action has started executing.
     *
     * @param ctx the finite-state machine execution context
     * @return {@code null} while awaiting or processing the acknowledgement
     */
    private StateResult waitForAckMovement(FsmContextApi ctx) {
        if (EXPLORE_UNKNOWN_AREA.equals(ctx.state().moveActionId())) {
            logger.atDebug().log("waitForAckMovement ack");
            setStepFunction(this::waitForTargetReached);
            return waitForTargetReached(ctx);
        }
        return null;
    }

    /**
     * Waits for the unknown-area exploration movement action to reach completion.
     *
     * @param ctx the finite-state machine execution context
     * @return {@link StateResult#completed()} once the target unknown area is reached,
     * or {@code null} while moving
     */
    private StateResult waitForTargetReached(FsmContextApi ctx) {
        BehaviourState state = ctx.state();
        if (!state.moveActionCompleted()) {
            return null;
        }
        RobotStatus robotStatus = state.worldModel().robotStatus();
        double distance = robotLocation.distance(robotStatus.location());
        if (distance >= robotStatus.robotSpec().targetRange()) {
            logger.atDebug().log("waitForTargetReached completed");
            return completed();
        } else {
            logger.atDebug().log("waitForTargetReached not found");
            return notFound();
        }
    }

    /**
     * Waits until both head and movement actions are uncommitted before initiating
     * movement towards an unknown area.
     *
     * @param ctx the finite-state machine execution context
     * @return a {@link StateResult#exploreUnknown()} command once actions are uncommitted,
     * or {@code null} while actions remain committed
     */
    private StateResult waitForUncommitted(FsmContextApi ctx) {
        BehaviourState state = ctx.state();
        if (!state.uncommited()) {
            return null;
        }
        logger.atDebug().log("waitForUncommitted uncommited");
        setStepFunction(this::waitForAckMovement);
        this.robotLocation = state.worldModel().robotStatus().location();
        return StateResult.exploreUnknown();
    }

}

