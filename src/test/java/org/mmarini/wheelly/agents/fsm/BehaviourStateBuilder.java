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

import org.mmarini.wheelly.behaviours.BehaviourState;
import org.mmarini.wheelly.behaviours.HeadActionId;
import org.mmarini.wheelly.behaviours.MacroActionsState;
import org.mmarini.wheelly.behaviours.MoveActionId;
import org.mmarini.wheelly.perception.WorldModelBuilder;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class BehaviourStateBuilder extends WorldModelBuilder<BehaviourStateBuilder> {
    private final List<FsmContextApi> list;
    private MoveActionId moveId;
    private HeadActionId headId;
    private boolean moveActionCompleted;
    private boolean headActionCompleted;

    public BehaviourStateBuilder() {
        this.moveId = MoveActionId.HALT_ACTION;
        this.headId = HeadActionId.LOOK_STRAIGHT_ACTION;
        moveActionCompleted = headActionCompleted = true;
        this.list = new ArrayList<>();
    }

    public BehaviourStateBuilder add() {
        list.add(buildContext());
        return this;
    }

    public FsmContextApi buildContext() {
        BehaviourState state = buildState();
        return () -> state;
    }

    public Iterator<FsmContextApi> buildIterator() {
        return list.iterator();
    }

    public BehaviourState buildState() {
        return new MacroActionsState(buildWorldModel(), moveId, moveActionCompleted, true, headId, headActionCompleted,
                true,
                () -> 0);
    }

    public BehaviourStateBuilder headActionCompleted(boolean headActionCompleted) {
        this.headActionCompleted = headActionCompleted;
        return this;
    }

    public BehaviourStateBuilder headId(HeadActionId headId) {
        this.headId = headId;
        return this;
    }

    public BehaviourStateBuilder moveActionCompleted(boolean moveActionCompleted) {
        this.moveActionCompleted = moveActionCompleted;
        return this;
    }

    public BehaviourStateBuilder moveId(MoveActionId moveId) {
        this.moveId = moveId;
        return this;
    }
}
