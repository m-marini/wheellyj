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

package org.mmarini.wheelly.agents.fsm;

import org.mmarini.wheelly.control.RobotStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.function.Function;

import static java.util.Objects.requireNonNull;
import static org.mmarini.wheelly.agents.fsm.StateResult.*;

/**
 * Base abstract implementation of a {@link StateNode} within the finite-state machine.
 * <p>
 * Provides common lifecycle management, elapsed-time tracking, timeout evaluation,
 * movement-block detection, and delegation to a configurable step function.
 * </p>
 */
public abstract class AbstractStateNode implements StateNode {
    public static final String TIMEOUT_ID = "timeout";
    public static final long DEFAULT_TIMEOUT = 60 * 60 * 1000L;

    private static final Logger logger = LoggerFactory.getLogger(AbstractStateNode.class);
    private final String id;
    private final long timeout;
    private long entryTime;
    private Function<FsmContextApi, StateResult> stepFunc;

    /**
     * Constructs an abstract state node with the specified identifier and timeout.
     *
     * @param id      the unique state identifier (must not be {@code null})
     * @param timeout the maximum duration allowed in this state, in milliseconds
     */
    protected AbstractStateNode(String id, long timeout) {
        this.id = requireNonNull(id);
        this.timeout = timeout;
    }

    /**
     * Evaluates the robot's movement constraints and returns a blocking {@link StateResult}
     * if forward, backward, or all movement is impeded.
     *
     * @param context the finite-state machine execution context
     * @return {@link StateResult#blocked()} if both forward and backward movement are blocked,
     * {@link StateResult#frontBlocked()} if only forward movement is blocked,
     * {@link StateResult#rearBlocked()} if only backward movement is blocked,
     * or {@code null} if movement is unobstructed
     */
    protected StateResult blockedResult(FsmContextApi context) {
        RobotStatus status = context.state().worldModel().robotStatus();
        return !status.canMoveForward()
                ? !status.canMoveBackward()
                ? blocked()
                : frontBlocked()
                : !status.canMoveBackward()
                ? rearBlocked()
                : null;
    }

    /**
     * Computes the time elapsed since this state was entered, based on the robot's clock.
     *
     * @param context the finite-state machine execution context
     * @return the elapsed duration in milliseconds
     */
    @Override
    public long elapsedTime(FsmContextApi context) {
        return context.state().worldModel().robotStatus().robotTime() - entryTime;
    }

    /**
     * Records the robot's current timestamp upon entering this state.
     *
     * @param context the finite-state machine execution context
     */
    @Override
    public void entry(FsmContextApi context) {
        logger.atDebug().log("Entry {} {}", id, this.getClass().getSimpleName());
        this.entryTime = context.state().worldModel().robotStatus().robotTime();
    }

    /**
     * Returns the entry timestamp for the given context.
     *
     * @param context the finite-state machine execution context
     * @return {@code 0} by default
     */
    @Override
    public long entryTime(FsmContextApi context) {
        return 0;
    }

    /**
     * Performs clean-up actions when exiting this state.
     *
     * @param context the finite-state machine execution context
     */
    @Override
    public void exit(FsmContextApi context) {
    }

    /**
     * Returns the unique identifier of this state node.
     *
     * @return the state identifier
     */
    @Override
    public String id() {
        return id;
    }

    /**
     * Initialises this state node before execution begins.
     *
     * @param context the finite-state machine execution context
     */
    @Override
    public void init(FsmContextApi context) {
    }

    /**
     * Checks whether the elapsed time in this state has reached or exceeded the configured timeout.
     *
     * @param context the finite-state machine execution context
     * @return {@code true} if the elapsed time is greater than or equal to the timeout, {@code false} otherwise
     */
    public boolean isTimeout(FsmContextApi context) {
        return elapsedTime(context) >= timeout;
    }

    /**
     * Sets the active step function to be invoked during subsequent state evaluations.
     *
     * @param func the step function mapping an {@link FsmContextApi} to a {@link StateResult}
     */
    protected void setStepFunction(Function<FsmContextApi, StateResult> func) {
        stepFunc = func;
    }

    /**
     * Executes a single evaluation step of this state node, checking movement-block and
     * timeout conditions in order before delegating to the active step function.
     *
     * @param context the finite-state machine execution context
     * @return the resulting {@link StateResult}, or {@code null} if no transition or action is triggered
     */
    @Override
    public StateResult step(FsmContextApi context) {
        StateResult result = blockedResult(context);
        if (result != null) {
            return result;
        }
        result = timeoutResult(context);
        if (result != null) {
            return result;
        }
        result = stepFunc.apply(context);
        return result;
    }

    /**
     * Returns the currently configured step function.
     *
     * @return the active step function
     */
    protected Function<FsmContextApi, StateResult> stepFunc() {
        return stepFunc;
    }

    /**
     * Evaluates whether this state has timed out and returns the corresponding result.
     *
     * @param context the finite-state machine execution context
     * @return {@link StateResult#timeout()} if the timeout has expired, or {@code null} otherwise
     */
    protected StateResult timeoutResult(FsmContextApi context) {
        return isTimeout(context) ? timeout() : null;
    }
}
