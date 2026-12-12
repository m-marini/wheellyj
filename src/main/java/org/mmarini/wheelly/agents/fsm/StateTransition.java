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
import org.mmarini.Tuple2;
import org.mmarini.yaml.Locator;

import java.util.List;
import java.util.regex.Pattern;

import static java.util.Objects.requireNonNull;

/**
 * Defines a directed transition between two finite-state machine nodes, governed by
 * a regular-expression trigger pattern.
 *
 * @param trigger the compiled regular-expression pattern matching triggering events
 * @param from    the identifier of the source state
 * @param to      the identifier of the target state
 */
public record StateTransition(Pattern trigger, String from, String to) {

    /**
     * Instantiates a {@link StateTransition} from a configuration document node.
     *
     * @param root    the root configuration document
     * @param locator the locator pointing to the transition definition
     * @param from    the identifier of the source state
     * @param trigger the regular-expression trigger pattern string
     * @return a configured {@link StateTransition} instance
     */
    public static StateTransition create(JsonNode root, Locator locator, String from, String trigger) {
        Pattern trigger1 = Pattern.compile(trigger);
        String to1 = locator.path("to").getNode(root).asText();
        return new StateTransition(trigger1, from, to1);
    }

    /**
     * Parses and collects all {@link StateTransition} definitions declared across
     * all states under the specified locator.
     *
     * @param root    the root configuration document
     * @param locator the locator pointing to the collection of state definitions
     * @return the list of instantiated {@link StateTransition} objects
     */
    public static List<StateTransition> createList(JsonNode root, Locator locator) {
        return locator.propertyNames(root)
                .flatMap((from1, l) ->
                        l.path("transitions")
                                .propertyNames(root)
                                .mapKeys(trigger1 -> Tuple2.of(from1, trigger1))
                                .mapValues((t, l1) ->
                                        create(root, l1, t.v1(), t.v2()))
                                .toMap()
                )
                .values()
                .toList();
    }

    /**
     * Constructs a {@link StateTransition} validating that none of its components are {@code null}.
     *
     * @param trigger the compiled trigger pattern (must not be {@code null})
     * @param from    the source state identifier (must not be {@code null})
     * @param to      the target state identifier (must not be {@code null})
     */
    public StateTransition {
        requireNonNull(trigger);
        requireNonNull(from);
        requireNonNull(to);
    }

    /**
     * Evaluates whether the supplied event key matches this transition's trigger pattern.
     *
     * @param key the event or exit key to test
     * @return {@code true} if the entire key matches the trigger pattern, {@code false} otherwise
     */
    public boolean isTriggered(String key) {
        return trigger.asMatchPredicate().test(key);
    }
}
