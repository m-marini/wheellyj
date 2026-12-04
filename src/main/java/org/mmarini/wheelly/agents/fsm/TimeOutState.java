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

import static org.mmarini.wheelly.agents.fsm.StateResult.timeout;

public abstract class TimeOutState extends AbstractStateNode {
    public static final String TIMEOUT_ID = "timeout";
    public static final long DEFAULT_TIMEOUT = 60 * 60 * 1000L;
    private final long timeout;

    /**
     * Creates the abstract node
     *
     * @param id      the state identifier
     * @param timeout the timeout (ms)
     */
    protected TimeOutState(String id, long timeout) {
        super(id);
        this.timeout = timeout;
    }

    @Override
    public void entry(FsmContextApi context) {
        super.entry(context);
    }

    /**
     * Returns true if time elapsed is grater than the timeout
     *
     * @param context the processor context
     */
    public boolean isTimeout(FsmContextApi context) {
        return elapsedTime(context) >= timeout;
    }

    @Override
    public StateResult step(FsmContextApi context) {
        return isTimeout(context)
                ? timeout()
                : super.step(context);
    }
}
