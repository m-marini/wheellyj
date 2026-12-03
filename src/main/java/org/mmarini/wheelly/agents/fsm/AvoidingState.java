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
import org.mmarini.wheelly.utils.WheellyJsonSchemas;
import org.mmarini.yaml.Locator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Generates the behaviour to avoid the contact obstacle.
 * <p>
 * Moves the robot opposite the contact position.<br>
 * When the contact disappears, it moves the robot to the nearest safety radar position.
 * If it does not exist, it moves the robot to safe distance in the opposite direction of the contact point
 * <code>completed</code> is generated at completion (no blocking signals).<br>
 * <code>timeout</code> is generated at timeout.
 * <code>blocked</code> is generated blocking state (no move possible).<br>
 * </p>
 */
public class AvoidingState extends TimeOutState {
    public static final String SCHEMA_NAME = "https://mmarini.org/wheelly/fsm-state-avoid-schema-0.1";

    private static final Logger logger = LoggerFactory.getLogger(AvoidingState.class);

    /**
     * Returns the avoid state from JSON node
     *
     * @param root    the JSON node
     * @param locator the definition document locator
     * @param id      the node identifier
     */
    public static AvoidingState create(JsonNode root, Locator locator, String id) {
        WheellyJsonSchemas.instance().validateOrThrow(locator.getNode(root), SCHEMA_NAME);
        long timeout = locator.path(TIMEOUT_ID).getNode(root).asLong(DEFAULT_TIMEOUT);
        return new AvoidingState(id, timeout);
    }

    /**
     * Creates the abstract node
     *
     * @param id      the state identifier
     * @param timeout the timeout (ms)
     */
    protected AvoidingState(String id, long timeout) {
        super(id, timeout);
    }

        @Override
    public StateResult step(ProcessorContextApi ctx) {
        return null;
    }
}
