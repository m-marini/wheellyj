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
public class Disengage extends AbstractStateNode {
    public static final String SCHEMA_NAME = "https://mmarini.org/wheelly/fsm-state-disengage-schema-0.1";

    private static final Logger logger = LoggerFactory.getLogger(Disengage.class);

    /**
     * Creates a {@link Disengage} instance from a JSON configuration node.
     *
     * @param root    the root JSON node containing the state definition
     * @param locator the document locator used to resolve configuration paths
     * @param id      the unique identifier of the FSM state
     * @return a validated and configured {@link Disengage} instance
     */
    public static Disengage create(JsonNode root, Locator locator, String id) {
        WheellyJsonSchemas.instance().validateOrThrow(locator.getNode(root), SCHEMA_NAME);
        long timeout = locator.path(TIMEOUT_ID).getNode(root).asLong(DEFAULT_TIMEOUT);
        return new Disengage(id, timeout);
    }

    /**
     * Initialises a new obstacle-avoidance state with the specified identifier and timeout.
     *
     * @param id      the unique state identifier
     * @param timeout the maximum duration allowed for the avoidance manoeuvre, in milliseconds
     */
    protected Disengage(String id, long timeout) {
        super(id, timeout);
    }

    /**
     * Initialises the disengage state upon entry by resetting the step function
     * to await uncommitted actions.
     *
     * @param context the finite state machine execution context
     */
    public void entry(FsmContextApi context) {
        super.entry(context);
        setStepFunction(this::waitForUncommitted);
    }

    /**
     * Executes a single evaluation step of the disengage state, checking for full immobilisation
     * and timeout conditions before delegating to the active step function.
     *
     * @param context the finite state machine execution context
     * @return a {@link StateResult} representing a blocking exit, timeout, disengage command,
     * completion event, or {@code null} while awaiting state progression
     */
    @Override
    public StateResult step(FsmContextApi context) {
        StateResult result = blockedResult(context);
        if (result != null && BLOCKED_EXIT.equals(result.exitCode())) {
            return result;
        }
        result = timeoutResult(context);
        if (result != null) {
            return result;
        }
        return stepFunc().apply(context);
    }

    /**
     * Waits for the active disengage movement action to reach completion.
     *
     * @param ctx the finite state machine execution context
     * @return {@link StateResult#completed()} once the disengage manoeuvre finishes,
     * or {@code null} while the manoeuvre is still in progress
     */
    public StateResult waitForDisengaged(FsmContextApi ctx) {
        logger.atDebug().log("waitForDisengaged");
        if (ctx.state().moveActionCompleted()) {
            logger.atDebug().log("waitForDisengaged disengaged");
            return completed();
        }
        return null;
    }

    /**
     * Waits until both head and movement actions are uncommitted before initiating
     * the disengage manoeuvre.
     *
     * @param ctx the finite state machine execution context
     * @return a {@link StateResult#disengage()} command once actions are uncommitted,
     * or {@code null} while actions remain committed
     */
    private StateResult waitForUncommitted(FsmContextApi ctx) {
        logger.atDebug().log("waitForUncommitted");
        BehaviourState state = ctx.state();
        if (state.uncommited()) {
            logger.atDebug().log("waitForUncommitted uncommited");
            setStepFunction(this::waitForDisengaged);
            return disengage();
        }
        return null;
    }
}
