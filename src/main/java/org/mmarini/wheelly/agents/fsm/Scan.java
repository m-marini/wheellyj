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
import org.mmarini.wheelly.utils.Angle;
import org.mmarini.wheelly.utils.WheellyJsonSchemas;
import org.mmarini.yaml.Locator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Random;
import java.util.function.BooleanSupplier;

import static java.util.Objects.requireNonNull;
import static org.mmarini.wheelly.agents.fsm.StateResult.*;
import static org.mmarini.wheelly.behaviours.HeadActionId.SCAN_ACTION;


/**
 * Generates the environment scanning behaviour within the finite-state machine.
 * <p>
 * Halts the robot and sweeps the sensor head to scan the surrounding area.
 * Once a scan completes, the robot rotates either clockwise or anticlockwise
 * (determined upon state entry) and rescans, repeating the cycle until a full
 * 360-degree sweep around the initial heading is achieved.
 * </p>
 * <p>
 * Emitted events:
 * <ul>
 *   <li>{@code blocked}, {@code frontBlocked}, {@code rearBlocked} — generated upon contact sensor triggers</li>
 *   <li>{@code timeout} — generated when the state exceeds its allotted execution duration</li>
 *   <li>{@code completed} — generated once the full 360-degree scanning cycle finishes</li>
 * </ul>
 * </p>
 */
public class Scan extends AbstractStateNode {
    public static final String SCHEMA_NAME = "https://mmarini.org/wheelly/fsm-state-scan-schema-0.1";
    private static final Logger logger = LoggerFactory.getLogger(Scan.class);

    /**
     * Creates a {@link Scan} state instance from a JSON configuration node.
     *
     * @param root    the root configuration document
     * @param locator the locator pointing to the scan state definition
     * @param id      the unique identifier of this state
     * @return a validated and configured {@link Scan} instance
     */
    public static Scan create(JsonNode root, Locator locator, String id) {
        WheellyJsonSchemas.instance().validateOrThrow(locator.getNode(root), SCHEMA_NAME);
        long timeout = locator.path(TIMEOUT_ID).getNode(root).asLong(DEFAULT_TIMEOUT);
        long seed = locator.path(TIMEOUT_ID).getNode(root).asLong();
        Random random = seed == 0 ? new Random() : new Random(seed);
        return new Scan(id, timeout, random::nextBoolean);
    }

    private final BooleanSupplier rightTurnFunc;

    private Angle lastScanEdge;
    private int coverage;
    private boolean rightTurn;
    private StateResult turnResult;

    /**
     * Constructs a {@link Scan} state with the specified identifier, timeout, and turn-direction supplier.
     *
     * @param id            the unique state identifier
     * @param timeout       the execution timeout in milliseconds
     * @param rightTurnFunc the supplier determining whether the robot rotates clockwise ({@code true})
     *                      or anticlockwise ({@code false}) between scan sectors (must not be {@code null})
     */
    protected Scan(String id, long timeout, BooleanSupplier rightTurnFunc) {
        super(id, timeout);
        setStepFunction(this::waitForUncommitted);
        this.rightTurnFunc = requireNonNull(rightTurnFunc);
    }

    /**
     * Initialises the scan state upon entry by selecting the rotation direction
     * and resetting the step function to await uncommitted actions.
     *
     * @param context the finite-state machine execution context
     */
    @Override
    public void entry(FsmContextApi context) {
        super.entry(context);
        this.rightTurn = rightTurnFunc.getAsBoolean();
        this.turnResult = rightTurn
                ? turnRightForScan()
                : StateResult.turnLeftForScan();
        setStepFunction(this::waitForUncommitted);
    }

    /**
     * Retrieves the angular edge of the most recently completed scan sector.
     *
     * @return the latest scanned boundary {@link Angle}
     */
    Angle lastScanEdge() {
        return lastScanEdge;
    }

    /**
     * Waits for acknowledgement that the rotation action has started executing.
     *
     * @param ctx the finite-state machine execution context
     * @return {@code null} while awaiting acknowledgement, or delegates to {@link #waitForRotation(FsmContextApi)}
     * once acknowledged
     */
    private StateResult waitForRotAck(FsmContextApi ctx) {
        logger.atDebug().log("waitForRotAck");
        BehaviourState state = ctx.state();
        if (!turnResult.action().moveActionId().equals(state.moveActionId())) {
            return null;
        }
        logger.atDebug().log("waitForRotAck acknowledged");
        setStepFunction(this::waitForRotation);
        return waitForRotation(ctx);
    }

    /**
     * Waits for the rotation action to complete before initiating the next sensor head scan.
     *
     * @param fsmContextApi the finite-state machine execution context
     * @return a {@link StateResult#scan()} command once rotation completes, or {@code null} while rotating
     */
    private StateResult waitForRotation(FsmContextApi fsmContextApi) {
        BehaviourState state = fsmContextApi.state();
        int dirDeg = state.worldModel().robotStatus().direction().toIntDeg();
        logger.atDebug().log("waitForRotation at {}", dirDeg);
        if (!state.moveActionCompleted()) {
            return null;
        }
        logger.atDebug().log("waitForRotation completed at {}", dirDeg);
        setStepFunction(this::waitForScanAck);
        return scan();
    }

    /**
     * Waits for the active sensor head scan to complete, updates cumulative angular coverage,
     * and either completes the state at 360 degrees or triggers a rotation to the next sector.
     *
     * @param ctx the finite-state machine execution context
     * @return {@link StateResult#completed()} if full 360-degree coverage is achieved,
     * the configured rotation {@link StateResult} to proceed to the next sector,
     * or {@code null} while scanning
     */
    private StateResult waitForScan(FsmContextApi ctx) {
        BehaviourState state = ctx.state();
        RobotStatus robotStatus = state.worldModel().robotStatus();
        int headDeg = robotStatus.headDirection().toIntDeg();
        logger.atDebug().log("waitForScan head {}", headDeg);
        if (!state.headActionCompleted()) {
            return null;
        }
        logger.atDebug().log("waitForScan completed at head {}", headDeg);
        // Check for coverage already completed
        if (coverage >= 360) {
            logger.atDebug().log("mapping completed");
            return completed();
        }
        // Compute the scan increment
        Angle nextScanEdge = rightTurn
                ? robotStatus.direction().add(robotStatus.robotSpec().headFOV().div(2))
                : robotStatus.direction().sub(robotStatus.robotSpec().headFOV().div(2));
        int da = nextScanEdge.sub(lastScanEdge).abs().toIntDeg();
        lastScanEdge = nextScanEdge;
        coverage += da;
        if (coverage >= 360) {
            logger.atDebug().log("mapping completed");
            return completed();
        }
        setStepFunction(this::waitForRotAck);
        return turnResult;
    }

    /**
     * Waits for acknowledgement that the sensor head scan action has started executing.
     *
     * @param ctx the finite-state machine execution context
     * @return {@code null} while awaiting acknowledgement, or delegates to {@link #waitForScan(FsmContextApi)}
     * once acknowledged
     */
    private StateResult waitForScanAck(FsmContextApi ctx) {
        logger.atDebug().log("waitForScanAck");
        BehaviourState state = ctx.state();
        if (!SCAN_ACTION.equals(state.headActionId())) {
            return null;
        }
        logger.atDebug().log("waitForScanAck acknowledged");
        setStepFunction(this::waitForScan);
        return waitForScan(ctx);
    }

    /**
     * Waits until both head and movement actions are uncommitted before initialising angular
     * coverage tracking and issuing the initial scan command.
     *
     * @param ctx the finite-state machine execution context
     * @return a {@link StateResult#scan()} command once uncommitted, or {@code null} otherwise
     */
    private StateResult waitForUncommitted(FsmContextApi ctx) {
        logger.atDebug().log("waitForUncommitted");
        BehaviourState state = ctx.state();
        if (!state.uncommited()) {
            return null;
        }
        logger.atDebug().log("waitForUncommitted uncommited");
        RobotStatus robotStatus = state.worldModel().robotStatus();
        lastScanEdge = rightTurn
                ? robotStatus.direction().sub(robotStatus.robotSpec().headFOV().div(2))
                : robotStatus.direction().add(robotStatus.robotSpec().headFOV().div(2));
        coverage = 0;
        setStepFunction(this::waitForScanAck);
        return scan();
    }
}
