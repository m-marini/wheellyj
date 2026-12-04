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

import static org.mmarini.wheelly.agents.fsm.StateResult.completed;
import static org.mmarini.wheelly.agents.fsm.StateResult.scan;

/**
 * Generates the behaviour by mapping the environment
 * <p>
 * Stops the robot and moves the sensor for mapping following the edges.
 * Then turn right the robot by 120 DEG end rescan for mapping
 * and repeats to the original direction
 * <code>blocked</code> is generated at contact sensors signals.<br>
 * <code>frontBlocked</code> is generated at contact sensors signals.<br>
 * <code>rearBlocked</code> is generated at contact sensors signals.<br>
 * <code>blocked</code> is generated at contact sensors signals.<br>
 * <code>timeout</code> is generated at timeout.
 * <code>completed</code> is generated on completion of mapping process
 * </p>
 * <p>
 * Variables used:
 * <code>status</code> the status values<br>
 * <code>initialDirection</code> the initial robot direction<br>
 * <code>sensorDir</code> the sensor direction<br>
 * </p>
 */

public class MappingState extends TimeOutState {
    public static final String SCHEMA_NAME = "https://mmarini.org/wheelly/fsm-state-mapping-schema-0.1";
    private static final Logger logger = LoggerFactory.getLogger(MappingState.class);

    /**
     * Returns the mapping state from configuration
     *
     * @param root    the configuration document
     * @param locator the locator of mapping state
     * @param id      the status identifier
     */
    public static MappingState create(JsonNode root, Locator locator, String id) {
        WheellyJsonSchemas.instance().validateOrThrow(locator.getNode(root), SCHEMA_NAME);
        long timeout = locator.path(TIMEOUT_ID).getNode(root).asLong(DEFAULT_TIMEOUT);
        return new MappingState(id, timeout);
    }

    private Angle initialDirection;
    private int prevCovered;

    /**
     * Creates the node
     *
     * @param id      the state identifier
     * @param timeout the timeout (ms)
     */
    protected MappingState(String id, long timeout) {
        super(id, timeout);
        setStepFunction(this::initScan);
    }

    @Override
    public void entry(FsmContextApi context) {
        super.entry(context);
        RobotStatus robotStatus = context.state().worldModel().robotStatus();
        initialDirection = robotStatus.direction()
                .sub(robotStatus.robotSpec().headFOV().div(2));
        prevCovered = 0;
        setStepFunction(this::initScan);
    }

    private StateResult initScan(FsmContextApi stateResult) {
        logger.atDebug().log("initScan {} DEG", initialDirection.toIntDeg());
        setStepFunction(this::waitForScan);
        return scan();
    }

    Angle initialDirection() {
        return initialDirection;
    }

    private StateResult waitForRotation(FsmContextApi fsmContextApi) {
        BehaviourState state = fsmContextApi.state();
        logger.atDebug().log("waitForRotation at {}", state.worldModel().robotStatus().direction());
        if (!state.moveActionCompleted()) {
            return null;
        }
        logger.atDebug().log("waitForRotation completed at {}", state.worldModel().robotStatus().direction());
        setStepFunction(this::waitForScan);
        return scan();
    }

    private StateResult waitForScan(FsmContextApi fsmContextApi) {
        BehaviourState state = fsmContextApi.state();
        logger.atDebug().log("waitForScan head {}", state.worldModel().robotStatus().headAbsDirection());
        if (!state.headActionCompleted()) {
            return null;
        }
        logger.atDebug().log("waitForScan completed at head {}", state.worldModel().robotStatus().headAbsDirection());
        RobotStatus robotStatus = state.worldModel().robotStatus();
        int covered = robotStatus.headAbsDirection().sub(initialDirection).toIntDeg();
        if (prevCovered < 0 && covered >= 0) {
            return completed();
        }
        prevCovered = covered;
        setStepFunction(this::waitForRotation);
        return StateResult.turnRightForScan();
    }
}
