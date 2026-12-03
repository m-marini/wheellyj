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

import static java.util.Objects.requireNonNull;

/**
 * Defines the exit code and the commands of a state result
 *
 * @param exitCode the exit code
 * @param action   the acton (null if not available)
 */
public record StateResult(String exitCode, BehaviourAction action) {
    public static String TIMEOUT_EXIT = "timeout";
    public static String FRONT_BLOCKED_EXIT = "frontBlocked";
    public static String REAR_BLOCKED_EXIT = "rearBlocked";
    public static String BLOCKED_EXIT = "blocked";
    public static String COMPLETED_EXIT = "completed";
    public static String NONE_EXIT = "none";
    public static String FOUND_EXIT = "found";
    public static String NOT_FOUND_EXIT = "notFound";

    public static StateResult blocked() {
        return new StateResult(BLOCKED_EXIT, null);
    }


    public static StateResult frontBlocked() {
        return new StateResult(FRONT_BLOCKED_EXIT, null);
    }


    public static StateResult rearBlocked() {
        return new StateResult(REAR_BLOCKED_EXIT, null);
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
