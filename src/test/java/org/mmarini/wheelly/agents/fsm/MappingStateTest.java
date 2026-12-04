/*
 * Copyright (c) 2026 Marco Marini, marco.marini@mmarini.org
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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Iterator;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mmarini.Matchers.angleCloseTo;
import static org.mmarini.wheelly.agents.fsm.StateResult.COMPLETED_RESULT;
import static org.mmarini.wheelly.agents.fsm.StateResult.NONE_EXIT;
import static org.mmarini.wheelly.behaviours.HeadActionId.LOOK_STRAIGHT_ACTION;
import static org.mmarini.wheelly.behaviours.HeadActionId.SCAN_ACTION;
import static org.mmarini.wheelly.behaviours.MoveActionId.HALT_ACTION;
import static org.mmarini.wheelly.behaviours.MoveActionId.TURN_RIGHT_SCAN_ACTION;

class MappingStateTest {

    private MappingState state;
    private BehaviourStateBuilder builder;

    @BeforeEach
    void setUp() {
        this.state = new MappingState("mapping", AvoidingState.DEFAULT_TIMEOUT);
        this.builder = new BehaviourStateBuilder();
    }

    @ParameterizedTest
    @CsvSource({
            "15"
    })
    void test1(int dirDeg) {
        // Given the sequence of contexts
        Iterator<FsmContextApi> iter = builder
                // Step 0
                .robotDir(dirDeg).add()
                // Step 1 - 20 DEG not completed
                .addTime(500).headAngle(20).headActionCompleted(false).add()
                // Step 2 - 65 DEG completed
                .addTime(500).headAngle(65).headActionCompleted(true).add()
                // Step 3 - rotate 10 - not completed
                .addTime(500).robotDir(dirDeg + 10).headActionCompleted(true).moveActionCompleted(false).add()
                // Step 4 - rotate 50 - completed
                .addTime(500).robotDir(dirDeg + 60).headActionCompleted(true).moveActionCompleted(true).add()
                // Step 5 - 65 DEG completed
                .addTime(500).headAngle(65).headActionCompleted(true).moveActionCompleted(true)
                .headActionCompleted(true).moveActionCompleted(true).add()
                // Step 6 - rotation to dirDeg-64 completed
                .addTime(500).headAngle(0).robotDir(dirDeg - 64)
                .headActionCompleted(true).moveActionCompleted(true).add()
                // Step 7 - -65 DEG not completed
                .addTime(500).headAngle(-65).headActionCompleted(false).moveActionCompleted(true).add()
                // Step 8 - 65 DEG not completed
                .addTime(500).headAngle(65).headActionCompleted(false).moveActionCompleted(true).add()
                // Step 9 - 65 DEG not completed
                .addTime(500).headAngle(65).headActionCompleted(true).moveActionCompleted(true).add()
                // Step 10 - 65 DEG not completed
                .addTime(500).add()
                .buildIterator();

        // When init and entry
        FsmContextApi ctx = iter.next();
        state.init(ctx);
        state.entry(ctx);
        // Then state should not timed out
        assertFalse(state.isTimeout(ctx));
        assertThat(state.initialDirection(), angleCloseTo(dirDeg - 65));

        // When step 0
        StateResult action = state.step(ctx);
        assertNotNull(action);
        // Then result exi code should be NONE
        assertEquals(StateResult.SCAN_RESULT, action);

        // When Step 1 - 20 DEG not completed
        ctx = iter.next();
        action = state.step(ctx);
        assertNull(action);

        // When Step 2 - 65 DEG completed
        ctx = iter.next();
        action = state.step(ctx);
        assertNotNull(action);
        // Then result exit code should be NONE
        assertEquals(NONE_EXIT, action.exitCode());
        // Then action should be the turn right
        assertEquals(TURN_RIGHT_SCAN_ACTION, action.action().moveActionId());
        assertEquals(LOOK_STRAIGHT_ACTION, action.action().headActionId());

        // When Step 3 - rotate 10 - not completed
        ctx = iter.next();
        action = state.step(ctx);
        assertNull(action);

        // When Step 4 - rotate 50 - completed
        ctx = iter.next();
        action = state.step(ctx);
        assertNotNull(action);
        // Then result exit code should be NONE
        assertEquals(NONE_EXIT, action.exitCode());
        // Then action should be the turn right
        assertEquals(HALT_ACTION, action.action().moveActionId());
        assertEquals(SCAN_ACTION, action.action().headActionId());

        // When Step 5 - 65 DEG completed
        ctx = iter.next();
        action = state.step(ctx);
        assertNotNull(action);
        // Then result exit code should be NONE
        assertEquals(NONE_EXIT, action.exitCode());
        // Then action should be the turn right
        assertEquals(TURN_RIGHT_SCAN_ACTION, action.action().moveActionId());
        assertEquals(LOOK_STRAIGHT_ACTION, action.action().headActionId());

        // When Step 6 - rotation to dirDeg-64 completed
        ctx = iter.next();
        action = state.step(ctx);
        assertNotNull(action);
        // Then result exit code should be NONE
        assertEquals(NONE_EXIT, action.exitCode());
        // Then action should be the turn right
        assertEquals(HALT_ACTION, action.action().moveActionId());
        assertEquals(SCAN_ACTION, action.action().headActionId());

        // When Step 7 - -65 DEG completed
        ctx = iter.next();
        action = state.step(ctx);
        assertNull(action);

        // When 8 - 65 DEG not completed
        ctx = iter.next();
        action = state.step(ctx);
        assertNull(action);

        // When Step 9 - rotation to dirDeg-64 completed
        ctx = iter.next();
        action = state.step(ctx);
        assertNotNull(action);
        // Then result exit code should be NONE
        assertEquals(COMPLETED_RESULT, action);

        // When Step 10 - rotation to dirDeg-64 completed
        ctx = iter.next();
        action = state.step(ctx);
        assertNotNull(action);
        // Then result exit code should be NONE
        assertEquals(COMPLETED_RESULT, action);
    }
}