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

import org.mmarini.wheelly.behaviours.BehaviourAction;
import org.mmarini.wheelly.behaviours.MacroAction;

import static java.util.Objects.requireNonNull;
import static org.mmarini.wheelly.behaviours.HeadActionId.*;
import static org.mmarini.wheelly.behaviours.MoveActionId.*;

/**
 * Defines the exit code and the commands of a state result
 *
 * @param exitCode the exit code
 * @param action   the acton (null if not available)
 */
public record StateResult(String exitCode, BehaviourAction action) {
    public static final MacroAction HALT_MACRO_ACTION = new MacroAction(HALT_ACTION,
            LOOK_STRAIGHT_ACTION);
    public static final MacroAction CONTINUE_MACRO_ACTION = new MacroAction(CONTINUE_MOVE_ACTION,
            CONTINUE_HEAD_ACTION);
    public static String TIMEOUT_EXIT = "timeout";
    public static final StateResult TIMEOUT_RESULT = new StateResult(TIMEOUT_EXIT, new MacroAction(CONTINUE_MOVE_ACTION, CONTINUE_HEAD_ACTION));
    public static String FRONT_BLOCKED_EXIT = "frontBlocked";
    public static final StateResult FRONT_BLOCKED_RESULT = new StateResult(FRONT_BLOCKED_EXIT,
            HALT_MACRO_ACTION);
    public static String REAR_BLOCKED_EXIT = "rearBlocked";
    public static final StateResult REAR_BLOCKED_RESULT = new StateResult(REAR_BLOCKED_EXIT, HALT_MACRO_ACTION);
    public static String BLOCKED_EXIT = "blocked";
    public static String COMPLETED_EXIT = "completed";
    public static final StateResult COMPLETE_LOOK_MARKER_RESULT = new StateResult(COMPLETED_EXIT, new MacroAction(HALT_ACTION, LOOK_FACE_AT_MARKER_ACTION));
    public static final StateResult COMPLETED_RESULT = new StateResult(COMPLETED_EXIT,
            HALT_MACRO_ACTION);
    public static String NONE_EXIT = "none";
    public static final StateResult TURN_LEFT_FOR_SCAN_RESULT = new StateResult(NONE_EXIT, new MacroAction(TURN_LEFT_SCAN_ACTION, LOOK_STRAIGHT_ACTION));
    public static final StateResult TRACK_MARKER_RESULT = new StateResult(NONE_EXIT, new MacroAction(TRACK_MARKER, LOOK_FACE_AT_MARKER_ACTION));
    public static final StateResult EXPLORE_UNKNOWN_RESULT = new StateResult(NONE_EXIT, new MacroAction(EXPLORE_UNKNOWN_AREA, LOOK_FACE_AT_EXPLORATION_ACTION));
    public static final StateResult MICRO_FORWARD_RESULT = new StateResult(NONE_EXIT, new MacroAction(MICRO_FORWARD_ACTION, LOOK_FACE_AT_MARKER_ACTION));
    public static final StateResult MICRO_BACKWARD_RESULT = new StateResult(NONE_EXIT, new MacroAction(MICRO_BACKWARD_ACTION, LOOK_FACE_AT_MARKER_ACTION));
    public static final StateResult TURN_TO_MARKER = new StateResult(NONE_EXIT, new MacroAction(TURN_FACE_AT_MARKER_ACTION, LOOK_FACE_AT_MARKER_ACTION));
    public static final StateResult TURN_RIGHT_FOR_SCAN_RESULT = new StateResult(NONE_EXIT, new MacroAction(TURN_RIGHT_SCAN_ACTION, LOOK_STRAIGHT_ACTION));
    public static final StateResult SCAN_RESULT = new StateResult(NONE_EXIT, new MacroAction(HALT_ACTION, SCAN_ACTION));
    public static final StateResult NONE_RESULT = new StateResult(NONE_EXIT, CONTINUE_MACRO_ACTION);
    public static final StateResult DISENGAGE_RESULT = new StateResult(NONE_EXIT,
            new MacroAction(DISENGAGE_ON_CONTACT_ACTION,
                    LOOK_STRAIGHT_ACTION));
    public static String NOT_FOUND_EXIT = "notFound";
    public static final StateResult NOT_FOUND_RESULT = new StateResult(NOT_FOUND_EXIT, HALT_MACRO_ACTION);

    public static StateResult blocked() {
        return new StateResult(BLOCKED_EXIT, null);
    }

    public static StateResult completeLookMarker() {
        return COMPLETE_LOOK_MARKER_RESULT;
    }

    public static StateResult completed() {
        return COMPLETED_RESULT;
    }

    public static StateResult disengage() {
        return DISENGAGE_RESULT;
    }

    public static StateResult exploreUnknown() {
        return EXPLORE_UNKNOWN_RESULT;
    }

    public static StateResult frontBlocked() {
        return FRONT_BLOCKED_RESULT;
    }

    public static StateResult microBackward() {
        return MICRO_BACKWARD_RESULT;
    }

    public static StateResult microForward() {
        return MICRO_FORWARD_RESULT;
    }

    public static StateResult none() {
        return NONE_RESULT;
    }

    public static StateResult notFound() {
        return NOT_FOUND_RESULT;
    }

    public static StateResult rearBlocked() {
        return REAR_BLOCKED_RESULT;
    }

    public static StateResult scan() {
        return SCAN_RESULT;
    }

    public static StateResult timeout() {
        return TIMEOUT_RESULT;
    }

    public static StateResult trackMarker() {
        return TRACK_MARKER_RESULT;
    }

    public static StateResult turnLeftForScan() {
        return TURN_LEFT_FOR_SCAN_RESULT;
    }

    public static StateResult turnRightForScan() {
        return TURN_RIGHT_FOR_SCAN_RESULT;
    }

    public static StateResult turnToMarker() {
        return TURN_TO_MARKER;
    }

    /**
     * Creates the state result
     *
     * @param exitCode the exit code
     * @param action   the action
     */
    public StateResult {
        requireNonNull(exitCode);
    }
}
