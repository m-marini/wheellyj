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
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mmarini.RandomArgumentsGenerator;

import java.util.Iterator;
import java.util.stream.Stream;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mmarini.Matchers.angleCloseTo;
import static org.mmarini.wheelly.agents.fsm.StateResult.*;
import static org.mmarini.wheelly.behaviours.HeadActionId.SCAN_ACTION;
import static org.mmarini.wheelly.behaviours.MoveActionId.TURN_LEFT_SCAN_ACTION;
import static org.mmarini.wheelly.behaviours.MoveActionId.TURN_RIGHT_SCAN_ACTION;

class ScanTest {

    public static final int NUM_RANDOM_TEST_CASES = 30;

    public static Stream<Arguments> dataDir() {
        return RandomArgumentsGenerator.create(1234)
                .uniform(-180, 179)
                .build(NUM_RANDOM_TEST_CASES);
    }

    private Scan state;
    private BehaviourStateBuilder builder;

    @BeforeEach
    void setUp() {
        this.state = new Scan("mapping", Disengage.DEFAULT_TIMEOUT, () -> true);
        this.builder = new BehaviourStateBuilder();
    }

    @ParameterizedTest
    @CsvSource({
            "15"
    })
    @MethodSource("dataDir")
    void testLeft(int dirDeg) {
        // Given the sequence of contexts
        this.state = new Scan("mapping", Disengage.DEFAULT_TIMEOUT, () -> false);
        Iterator<FsmContextApi> iter = builder
                // Step 0 - wait for uncommited, idle
                .robotDir(dirDeg).add()
                // Step 1 - wait for scan ack, scanning, head 20
                .addTime(500).headAngle(20).headActionCompleted(false).headId(SCAN_ACTION).add()
                // Step 2 - wait for scan, scan completed head 65
                .addTime(500).headAngle(65).headActionCompleted(true).add()
                // Step 3 - wait for rot ack, rotating -10
                .addTime(500).robotDir(dirDeg - 10)
                .headActionCompleted(true).moveActionCompleted(false).moveId(TURN_LEFT_SCAN_ACTION).add()
                // Step 4 - wait for rot, rotate completed -60
                .addTime(500).robotDir(dirDeg - 60).headActionCompleted(true).moveActionCompleted(true).add()
                // Step 5 - wait for scan ack, scan completed, head 65
                .addTime(500).headAngle(65).headActionCompleted(true).moveActionCompleted(true).headId(SCAN_ACTION).add()
                // Step 6 - wait for rot ack, rotate completed dir 124;
                .addTime(500).headAngle(0).robotDir(dirDeg + 64)
                .headActionCompleted(true).moveActionCompleted(true).add()
                // Step 7 - wait for scan ack, scan completed head 65 DEG
                .addTime(500).headAngle(65).headActionCompleted(true).moveActionCompleted(true).add()
                // Step 8 - wait for rot ack, rotate completed -1
                .addTime(500).headAngle(0).robotDir(dirDeg - 1)
                .headActionCompleted(true).moveActionCompleted(true).add()
                // Step 9 - wait for scan ack, scanning head -65
                .addTime(500).headAngle(-65).headActionCompleted(false).moveActionCompleted(true).add()
                // Step 10 - wait for scan, scanning head 65
                .addTime(500).headAngle(65).headActionCompleted(false).moveActionCompleted(true).add()
                // Step 11 - wait for scan, scan completed head 65
                .addTime(500).headAngle(65).headActionCompleted(true).moveActionCompleted(true).add()
                // Step 12 - wait for scan, scan completed head 65
                .addTime(500).add()
                .buildIterator();

        // When init and entry
        FsmContextApi ctx = iter.next();
        state.init(ctx);
        state.entry(ctx);
        // Then state should not time out
        assertFalse(state.isTimeout(ctx));

        // When Step 0 - wait for uncommited, idle
        StateResult action = state.step(ctx);
        assertNotNull(action);
        // Then result exit code should be NONE
        assertEquals(StateResult.SCAN_RESULT, action);
        assertThat(state.lastScanEdge(), angleCloseTo(dirDeg + 65));

        // When Step 1 - wait for scan ack, scanning, head 20
        ctx = iter.next();
        action = state.step(ctx);
        assertNull(action);

        // When Step 2 - wait for scan, scan completed head 65
        ctx = iter.next();
        action = state.step(ctx);
        assertNotNull(action);
        // Then result exit code should be TURN_RIGHT_FOR_SCAN_RESULT
        assertEquals(TURN_LEFT_FOR_SCAN_RESULT, action);

        // When Step 3 - wait for rot ack, rotating -10
        ctx = iter.next();
        action = state.step(ctx);
        assertNull(action);

        // When Step 4 - wait for rot, rotate completed -60
        ctx = iter.next();
        action = state.step(ctx);
        assertNotNull(action);
        // Then result exit code should be NONE
        assertEquals(SCAN_RESULT, action);

        // When Step 5 - wait for scan ack, scan completed, head 65
        ctx = iter.next();
        action = state.step(ctx);
        assertNotNull(action);
        // Then result exit code should be TURN_RIGHT_FOR_SCAN_RESULT
        assertEquals(TURN_LEFT_FOR_SCAN_RESULT, action);

        // When Step 6 - wait for rot ack, rotate completed dir -124;
        ctx = iter.next();
        action = state.step(ctx);
        // Then result exit code should be SCAN_RESULT
        assertEquals(SCAN_RESULT, action);

        // When Step 7 - wait for rot ack, rotate completed dir -124;
        ctx = iter.next();
        action = state.step(ctx);
        // Then result exit code should be TURN_RIGHT_FOR_SCAN_RESULT
        assertEquals(TURN_LEFT_FOR_SCAN_RESULT, action);

        // When Step 8 - wait for rot ack, rotate completed +1
        ctx = iter.next();
        action = state.step(ctx);
        // Then result exit code should be SCAN_RESULT
        assertEquals(SCAN_RESULT, action);

        // When Step 9 - wait for scan ack, scanning head -65
        ctx = iter.next();
        action = state.step(ctx);
        assertNull(action);

        // When Step 10 - wait for scan, scanning head 65
        ctx = iter.next();
        action = state.step(ctx);
        assertNull(action);

        // When Step 11 - wait for scan, scan completed head 65
        ctx = iter.next();
        action = state.step(ctx);
        assertEquals(COMPLETED_RESULT, action);

        // When Step 12 - wait for scan, scan completed head 65
        ctx = iter.next();
        action = state.step(ctx);
        assertNotNull(action);
        // Then result exit code should be NONE
        assertEquals(COMPLETED_RESULT, action);
    }

    @ParameterizedTest
    @CsvSource({
            "15"
    })
    @MethodSource("dataDir")
    void testRight(int dirDeg) {
        // Given the sequence of contexts
        Iterator<FsmContextApi> iter = builder
                // Step 0 - wait for uncommited, idle
                .robotDir(dirDeg).add()
                // Step 1 - wait for scan ack, scanning, head 20
                .addTime(500).headAngle(20).headActionCompleted(false).headId(SCAN_ACTION).add()
                // Step 2 - wait for scan, scan completed head 65
                .addTime(500).headAngle(65).headActionCompleted(true).add()
                // Step 3 - wait for rot ack, rotating +10
                .addTime(500).robotDir(dirDeg + 10)
                .headActionCompleted(true).moveActionCompleted(false).moveId(TURN_RIGHT_SCAN_ACTION).add()
                // Step 4 - wait for rot, rotate completed +60
                .addTime(500).robotDir(dirDeg + 60).headActionCompleted(true).moveActionCompleted(true).add()
                // Step 5 - wait for scan ack, scan completed, head 65
                .addTime(500).headAngle(65).headActionCompleted(true).moveActionCompleted(true).headId(SCAN_ACTION).add()
                // Step 6 - wait for rot ack, rotate completed dir -124;
                .addTime(500).headAngle(0).robotDir(dirDeg - 64)
                .headActionCompleted(true).moveActionCompleted(true).add()
                // Step 7 - wait for scan ack, scan completed head 65 DEG
                .addTime(500).headAngle(65).headActionCompleted(true).moveActionCompleted(true).add()
                // Step 8 - wait for rot ack, rotate completed +1
                .addTime(500).headAngle(0).robotDir(dirDeg + 1)
                .headActionCompleted(true).moveActionCompleted(true).add()
                // Step 9 - wait for scan ack, scanning head -65
                .addTime(500).headAngle(-65).headActionCompleted(false).moveActionCompleted(true).add()
                // Step 10 - wait for scan, scanning head 65
                .addTime(500).headAngle(65).headActionCompleted(false).moveActionCompleted(true).add()
                // Step 11 - wait for scan, scan completed head 65
                .addTime(500).headAngle(65).headActionCompleted(true).moveActionCompleted(true).add()
                // Step 12 - wait for scan, scan completed head 65
                .addTime(500).add()
                .buildIterator();

        // When init and entry
        FsmContextApi ctx = iter.next();
        state.init(ctx);
        state.entry(ctx);
        // Then state should not time out
        assertFalse(state.isTimeout(ctx));

        // When Step 0 - wait for uncommited, idle
        StateResult action = state.step(ctx);
        assertNotNull(action);
        // Then result exit code should be NONE
        assertEquals(StateResult.SCAN_RESULT, action);
        assertThat(state.lastScanEdge(), angleCloseTo(dirDeg - 65));

        // When Step 1 - wait for scan ack, scanning, head 20
        ctx = iter.next();
        action = state.step(ctx);
        assertNull(action);

        // When Step 2 - wait for scan, scan completed head 65
        ctx = iter.next();
        action = state.step(ctx);
        assertNotNull(action);
        // Then result exit code should be TURN_RIGHT_FOR_SCAN_RESULT
        assertEquals(TURN_RIGHT_FOR_SCAN_RESULT, action);

        // When Step 3 - wait for rot ack, rotating +10
        ctx = iter.next();
        action = state.step(ctx);
        assertNull(action);

        // When Step 4 - wait for rot, rotate completed +60
        ctx = iter.next();
        action = state.step(ctx);
        assertNotNull(action);
        // Then result exit code should be NONE
        assertEquals(SCAN_RESULT, action);

        // When Step 5 - wait for scan ack, scan completed, head 65
        ctx = iter.next();
        action = state.step(ctx);
        assertNotNull(action);
        // Then result exit code should be TURN_RIGHT_FOR_SCAN_RESULT
        assertEquals(TURN_RIGHT_FOR_SCAN_RESULT, action);

        // When Step 6 - wait for rot ack, rotate completed dir -124;
        ctx = iter.next();
        action = state.step(ctx);
        // Then result exit code should be SCAN_RESULT
        assertEquals(SCAN_RESULT, action);

        // When Step 7 - wait for rot ack, rotate completed dir -124;
        ctx = iter.next();
        action = state.step(ctx);
        // Then result exit code should be TURN_RIGHT_FOR_SCAN_RESULT
        assertEquals(TURN_RIGHT_FOR_SCAN_RESULT, action);

        // When Step 8 - wait for rot ack, rotate completed +1
        ctx = iter.next();
        action = state.step(ctx);
        // Then result exit code should be SCAN_RESULT
        assertEquals(SCAN_RESULT, action);

        // When Step 9 - wait for scan ack, scanning head -65
        ctx = iter.next();
        action = state.step(ctx);
        assertNull(action);

        // When Step 10 - wait for scan, scanning head 65
        ctx = iter.next();
        action = state.step(ctx);
        assertNull(action);

        // When Step 11 - wait for scan, scan completed head 65
        ctx = iter.next();
        action = state.step(ctx);
        assertEquals(COMPLETED_RESULT, action);

        // When Step 12 - wait for scan, scan completed head 65
        ctx = iter.next();
        action = state.step(ctx);
        assertNotNull(action);
        // Then result exit code should be NONE
        assertEquals(COMPLETED_RESULT, action);
    }
}