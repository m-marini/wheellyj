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

package org.mmarini.wheelly.behaviours;

import org.mmarini.wheelly.perception.WorldModel;

/**
 * Defines the contract for an immutable snapshot of the reinforcement learning
 * environment state at a specific execution step.
 * <p>
 * Implementations of this interface encapsulate the essential sensory, structural,
 * and kinematic context required for agent observation parsing, reward evaluation,
 * and behavioural modelling.
 * </p>
 */
public interface BehaviourState {
    BehaviourConfig config();

    /**
     * Indicates whether the head action active during this state has reached completion.
     * <p>
     * This flag reflects whether the current gaze adjustment, camera orientation,
     * or sensory focus maneuver has finished executing at this specific step.
     * </p>
     *
     * @return {@code true} if the current head action is completed, {@code false} otherwise
     */
    boolean headActionCompleted();

    /**
     * Indicates whether the head action active during this state can be preempted or replaced.
     * <p>
     * This flag reflects whether the current gaze adjustment, camera orientation,
     * or sensory focus maneuver has elapsed its minimum commitment duration and may
     * be switched to a new head action at this specific step.
     * </p>
     *
     * @return {@code true} if the current head action can be replaced with a new one, {@code false} otherwise
     */
    boolean headActionExpired();

    /**
     * Retrieves the identifier of the head action executed or active during this state.
     * <p>
     * This typically corresponds to the agent's gaze direction, camera orientation,
     * or sensory focus adjustments within the environment.
     * </p>
     *
     * @return the non-null {@link HeadActionId} representing the current head action
     */
    HeadActionId headActionId();

    /**
     * Indicates whether the movement action active during this state has reached completion.
     * <p>
     * This flag reflects whether the current locomotion, navigation, or spatial translation
     * command has finished executing at this specific step.
     * </p>
     *
     * @return {@code true} if the current movement action is completed, {@code false} otherwise
     */
    boolean moveActionCompleted();

    /**
     * Indicates whether the movement action active during this state can be preempted or replaced.
     * <p>
     * This flag reflects whether the current locomotion, navigation, or spatial translation
     * command has elapsed its minimum commitment duration and may be switched to a new
     * movement action at this specific step.
     * </p>
     *
     * @return {@code true} if the current movement action can be replaced with a new one, {@code false} otherwise
     */
    boolean moveActionExpired();

    /**
     * Retrieves the identifier of the movement action executed or active during this state.
     * <p>
     * This represents the agent's locomotion, navigation, or spatial translation
     * command at this specific execution step.
     * </p>
     *
     * @return the non-null {@link MoveActionId} representing the current movement action
     */
    MoveActionId moveActionId();

    /**
     * Indicates whether both the active head and movement actions have reached completion
     * or elapsed their minimum commitment duration.
     * <p>
     * When {@code true}, neither action is locked into execution, allowing the decision-making
     * model or policy to freely select and transition to new concurrent actions at this step.
     * </p>
     *
     * @return {@code true} if both the head action and movement action are either completed or expired,
     * {@code false} otherwise
     */
    default boolean uncommited() {
        return (headActionExpired() || headActionCompleted())
                && (moveActionExpired() || moveActionCompleted());
    }

    /**
     * Retrieves the internal representation of the environment as perceived at this step.
     * <p>
     * The returned model provides the structural, spatial, and entity-level context
     * used for state evaluation, planning, and policy decision-making.
     * </p>
     *
     * @return the non-null {@link WorldModel} snapshot associated with this state
     */
    WorldModel worldModel();

}