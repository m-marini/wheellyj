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
import org.mmarini.yaml.Locator;

import java.util.List;

import static org.mmarini.yaml.Utils.createObject;

/**
 * Represents a single node within the finite-state machine responsible for generating
 * a specific robot behaviour.
 */
public interface StateNode {

    /**
     * Instantiates a {@link StateNode} from a configuration document node.
     *
     * @param root    the root configuration document
     * @param locator the locator pointing to the state node definition
     * @param id      the unique identifier of the state node
     * @return a configured {@link StateNode} instance
     */
    static StateNode createNode(JsonNode root, Locator locator, String id) {
        return createObject(root, locator, new Object[]{id}, new Class[]{String.class});
    }

    /**
     * Creates a list of {@link StateNode} instances from all entries under the specified locator.
     *
     * @param root    the root configuration document
     * @param locator the locator pointing to the collection of state node definitions
     * @return the list of instantiated {@link StateNode} objects
     */
    static List<StateNode> createNodes(JsonNode root, Locator locator) {
        return locator.propertyNames(root)
                .mapToObj((key, value) -> createNode(root, value, key))
                .toList();
    }

    /**
     * Computes the time elapsed since this state node was entered.
     *
     * @param context the finite-state machine execution context
     * @return the elapsed duration in milliseconds
     */
    long elapsedTime(FsmContextApi context);

    /**
     * Performs initialisation logic when the finite-state machine enters this state node.
     *
     * @param context the finite-state machine execution context
     */
    void entry(FsmContextApi context);

    /**
     * Retrieves the timestamp at which this state node was entered.
     *
     * @param context the finite-state machine execution context
     * @return the state entry timestamp in milliseconds
     */
    long entryTime(FsmContextApi context);

    /**
     * Performs clean-up logic when the finite-state machine exits this state node.
     *
     * @param context the finite-state machine execution context
     */
    void exit(FsmContextApi context);

    /**
     * Returns the unique identifier of this state node.
     *
     * @return the state identifier
     */
    String id();

    /**
     * Initialises this state node before finite-state machine execution begins.
     *
     * @param context the finite-state machine execution context
     */
    void init(FsmContextApi context);

    /**
     * Evaluates a single execution step and returns any resulting transition trigger or robot command.
     *
     * @param context the finite-state machine execution context
     * @return the resulting {@link StateResult}, or {@code null} if no transition or command is emitted
     */
    StateResult step(FsmContextApi context);
}
