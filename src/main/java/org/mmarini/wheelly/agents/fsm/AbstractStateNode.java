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

import java.util.function.Function;

import static java.util.Objects.requireNonNull;
import static org.mmarini.wheelly.agents.fsm.StateResult.*;

/**
 * Abstract state node
 */
public abstract class AbstractStateNode implements StateNode {
    private final String id;
    private long entryTime;
    private Function<FsmContextApi, StateResult> stepFunc;

    /**
     * Creates the abstract node
     *
     * @param id the state identifier
     */
    protected AbstractStateNode(String id) {
        this.id = requireNonNull(id);
    }

    @Override
    public long elapsedTime(FsmContextApi context) {
        return context.state().worldModel().robotStatus().robotTime() - entryTime;
    }

    @Override
    public void entry(FsmContextApi context) {
        this.entryTime = context.state().worldModel().robotStatus().robotTime();
    }

    @Override
    public long entryTime(FsmContextApi context) {
        return 0;
    }

    public long entryTime() {
        return entryTime;
    }

    @Override
    public void exit(FsmContextApi context) {
    }

    @Override
    public String id() {
        return id;
    }

    @Override
    public void init(FsmContextApi context) {
    }

    @Override
    public StateResult step(FsmContextApi context) {
        RobotStatus status = context.state().worldModel().robotStatus();
        return !status.canMoveForward()
                ? !status.canMoveBackward()
                ? blocked()
                : frontBlocked()
                : !status.canMoveBackward()
                ? rearBlocked()
                : stepFunc.apply(context);
    }

    protected void setStepFunction(Function<FsmContextApi, StateResult> func) {
        stepFunc = func;
    }
}
