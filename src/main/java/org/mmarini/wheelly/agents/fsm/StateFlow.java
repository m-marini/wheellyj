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
import java.util.Optional;

import static java.lang.String.format;
import static java.util.Objects.requireNonNull;


/**
 * Defines the complete finite-state machine topology, comprising all process states,
 * state transitions, and the initial entry state.
 *
 * @param states      the list of state nodes in the flow
 * @param transitions the list of transitions between states
 * @param entry       the initial entry state node
 */
public record StateFlow(List<StateNode> states, List<StateTransition> transitions, StateNode entry) {

    /**
     * Creates a validated {@link StateFlow} instance from a JSON configuration document.
     *
     * @param root    the root configuration document
     * @param locator the locator pointing to the state flow definition in the document
     * @return a validated and configured {@link StateFlow} instance
     * @throws IllegalArgumentException if the entry state or any transition endpoint does not exist
     */
    public static StateFlow create(JsonNode root, Locator locator) {
        List<StateNode> states = StateNode.createNodes(root, locator.path("states"));
        List<StateTransition> transitions = StateTransition.createList(root, locator.path("states"));
        String entry = locator.path("entry").getNode(root).asText();
        validateTransitions(transitions, states, entry);
        StateNode entryNode = findState(states, entry).orElseThrow();
        return new StateFlow(states, transitions, entryNode);
    }

    /**
     * Searches for a state node matching the given identifier within the supplied list.
     *
     * @param states the list of state nodes to search
     * @param id     the unique state identifier
     * @return an {@link Optional} containing the matching {@link StateNode}, or empty if not found
     */
    private static Optional<StateNode> findState(List<StateNode> states, String id) {
        return states.stream().filter(n ->
                        n.id().equals(id))
                .findAny();
    }

    /**
     * Validates that the entry state and all source and target states referenced by the
     * transitions exist within the defined state list.
     *
     * @param transitions the list of transitions to validate
     * @param states      the list of defined state nodes
     * @param entry       the identifier of the entry state
     * @throws IllegalArgumentException if the entry state or any transition source/target state is missing
     */
    private static void validateTransitions(List<StateTransition> transitions, List<StateNode> states, String entry) {
        if (findState(states, entry).isEmpty()) {
            throw new IllegalArgumentException(format("entry state %s not found", entry));
        }
        for (int i = 0; i < transitions.size(); i++) {
            StateTransition tr = transitions.get(i);
            if (findState(states, tr.from()).isEmpty()) {
                throw new IllegalArgumentException(format("transition %d  (%s -- %s --> %s) from state not found",
                        i, tr.from(), tr.trigger(), tr.to()));
            }
            if (findState(states, tr.to()).isEmpty()) {
                throw new IllegalArgumentException(format("transition %d  (%s -- %s --> %s) to state not found",
                        i, tr.from(), tr.trigger(), tr.to()));
            }
        }

    }

    /**
     * Validates non-null components when constructing a {@link StateFlow} record.
     *
     * @param states      the list of state nodes (must not be {@code null})
     * @param transitions the list of transitions (must not be {@code null})
     * @param entry       the initial entry state node (must not be {@code null})
     */
    public StateFlow {
        requireNonNull(states);
        requireNonNull(transitions);
        requireNonNull(entry);
    }

    /**
     * Retrieves the state node matching the specified identifier.
     *
     * @param id the unique state identifier
     * @return the matching {@link StateNode}, or {@code null} if no such state exists
     */
    public StateNode getState(String id) {
        return findState(states, id).orElse(null);
    }
}
