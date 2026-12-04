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
import org.mmarini.wheelly.behaviours.MoveActionId;
import org.mmarini.wheelly.control.RobotStatus;
import org.mmarini.wheelly.utils.WheellyJsonSchemas;
import org.mmarini.yaml.Locator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static org.mmarini.wheelly.agents.fsm.StateResult.*;

/**
 * Finite-state machine (FSM) state that manages obstacle avoidance behaviour when
 * physical contact is detected.
 * <p>
 * During execution, this state triggers a disengagement manoeuvre if movement
 * constraints exist and waits until any active disengage action concludes:
 * </p>
 * <ul>
 *   <li><code>completed</code> is returned once contact is cleared and no disengage action remains active.</li>
 *   <li><code>timeout</code> is returned if the avoidance manoeuvre exceeds the configured time limit.</li>
 *   <li><code>blocked</code> is returned if the robot is completely immobilised and cannot move.</li>
 * </ul>
 */
public class AvoidingState extends TimeOutState {
    public static final String SCHEMA_NAME = "https://mmarini.org/wheelly/fsm-state-avoid-schema-0.1";

    private static final Logger logger = LoggerFactory.getLogger(AvoidingState.class);

    /**
     * Creates an {@link AvoidingState} instance from a JSON configuration node.
     *
     * @param root    the root JSON node containing the state definition
     * @param locator the document locator used to resolve configuration paths
     * @param id      the unique identifier of the FSM state
     * @return a validated and configured {@link AvoidingState} instance
     */
    public static AvoidingState create(JsonNode root, Locator locator, String id) {
        WheellyJsonSchemas.instance().validateOrThrow(locator.getNode(root), SCHEMA_NAME);
        long timeout = locator.path(TIMEOUT_ID).getNode(root).asLong(DEFAULT_TIMEOUT);
        return new AvoidingState(id, timeout);
    }

    /**
     * Initialises a new obstacle-avoidance state with the specified identifier and timeout.
     *
     * @param id      the unique state identifier
     * @param timeout the maximum duration allowed for the avoidance manoeuvre, in milliseconds
     */
    protected AvoidingState(String id, long timeout) {
        super(id, timeout);
    }

    /**
     * Executes a single evaluation step of the obstacle-avoidance behaviour.
     * <p>
     * Evaluates superclass timeout and immobilisation conditions first. If the robot
     * still experiences forward or backward movement restrictions, a disengage result
     * is issued. Once contact is cleared, it returns {@link StateResult#none()} while
     * {@link MoveActionId#DISENGAGE_ON_CONTACT_ACTION} is still executing, or transitions
     * to {@link StateResult#completed()} once the action finishes.
     * </p>
     *
     * @param ctx the current FSM processor execution context
     * @return the {@link StateResult} indicating the next action or exit transition
     */
    @Override
    public StateResult step(ProcessorContextApi ctx) {
        // Default behaviours for timeout or robot completely blocked
        StateResult result = super.step(ctx);
        if (result != null
                && (TIMEOUT_EXIT.equals(result.exitCode())
                || BLOCKED_EXIT.equals(result.exitCode()))) {
            // Robot blocked or timeout
            // Clear target
            logger.atDebug().log("Exit code {}", result.exitCode());
            return result;
        }
        RobotStatus status = ctx.state().worldModel().robotStatus();
        if (!status.canMoveBackward() || !status.canMoveForward()) {
            // Robot with contact
            return disengage();
        }
        return ctx.state().moveActionId().equals(MoveActionId.DISENGAGE_ON_CONTACT_ACTION)
                ? none()
                : completed();
    }
}
