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
import io.reactivex.rxjava3.core.Flowable;
import io.reactivex.rxjava3.processors.PublishProcessor;
import org.mmarini.wheelly.behaviours.BehaviourAction;
import org.mmarini.wheelly.behaviours.BehaviourState;
import org.mmarini.wheelly.perception.DecisionMaker;
import org.mmarini.wheelly.utils.WheellyJsonSchemas;
import org.mmarini.yaml.Locator;
import org.mmarini.yaml.Utils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;

import static java.util.Objects.requireNonNull;
import static org.mmarini.wheelly.agents.fsm.StateResult.CONTINUE_MACRO_ACTION;
import static org.mmarini.wheelly.agents.fsm.StateResult.NONE_EXIT;

/**
 * Finite-state machine agent that controls robot behaviour according to a configured {@link StateFlow}.
 * <p>
 * Evaluates incoming {@link BehaviourState} snapshots, drives state transitions based on emitted
 * exit triggers, emits reactive telemetry streams for monitoring, and produces the corresponding
 * {@link BehaviourAction} commands.
 * </p>
 * <p>
 * Note: this class is mutable and maintains the active state node and latest behaviour state across decision cycles.
 * </p>
 */
public class BehaviourFSMAgent implements FsmContextApi, DecisionMaker<BehaviourState, BehaviourAction> {
    public static final String SCHEMA_NAME = "https://mmarini.org/wheelly/agent-behaviour-fsm-schema-0.1";
    public static final String FLOW_ID = "flow";
    private static final Logger logger = LoggerFactory.getLogger(BehaviourFSMAgent.class);

    /**
     * Instantiates a {@link BehaviourFSMAgent} from a JSON configuration document node.
     *
     * @param root    the root configuration document
     * @param locator the locator pointing to the agent specification within the document
     * @return a validated and configured {@link BehaviourFSMAgent} instance
     */
    public static BehaviourFSMAgent create(JsonNode root, Locator locator) {
        WheellyJsonSchemas.instance().validateOrThrow(locator.getNode(root), SCHEMA_NAME);
        StateFlow flow = StateFlow.create(root, locator.path(FLOW_ID));
        return new BehaviourFSMAgent(flow);
    }

    /**
     * Loads and instantiates a {@link BehaviourFSMAgent} from a YAML or JSON configuration file.
     *
     * @param file the path to the configuration file
     * @return a validated and configured {@link BehaviourFSMAgent} instance
     * @throws IOException if an error occurs while reading the configuration file
     */
    public static BehaviourFSMAgent fromFile(Path file) throws IOException {
        JsonNode root = Utils.fromFile(file);
        Locator locator = Locator.root();
        WheellyJsonSchemas.instance().validateOrThrow(locator.getNode(root), SCHEMA_NAME);
        StateFlow flow = StateFlow.create(root, locator.path(FLOW_ID));
        return new BehaviourFSMAgent(flow);
    }

    private final PublishProcessor<TriggerInfo> triggerProcessor;
    private final StateFlow flow;
    private StateNode currentNode;
    private BehaviourState state;

    /**
     * Constructs a {@link BehaviourFSMAgent} driven by the specified state flow.
     *
     * @param flow the finite-state machine flow definition
     */
    public BehaviourFSMAgent(StateFlow flow) {
        this.flow = flow;
        this.triggerProcessor = PublishProcessor.create();
    }

    /**
     * Evaluates the current {@link BehaviourState}, advances the finite-state machine,
     * publishes step telemetry, and returns the resulting robot action.
     *
     * @param state the latest perceived behaviour state
     * @return the {@link BehaviourAction} to execute
     */
    @Override
    public BehaviourAction decide(BehaviourState state) {
        this.state = state;
        if (this.currentNode == null) {
            initContext();
        }
        return step();
    }

    /**
     * Returns the finite-state machine flow definition governing this agent.
     *
     * @return the configured {@link StateFlow}
     */
    public StateFlow flow() {
        return flow;
    }

    /**
     * Initialises all state nodes in the flow and transitions into the configured entry state.
     */
    private void initContext() {

        // Initialises all states
        for (StateNode state : flow.states()) {
            state.init(this);
        }

        // Entry state
        this.currentNode = flow.entry();
        logger.atDebug().log("{}: entry", currentNode.id());
        this.currentNode.entry(this);
    }

    /**
     * Returns a reactive stream emitting exit trigger keys produced during state evaluations.
     *
     * @return a {@link Flowable} of trigger strings
     */
    public Flowable<TriggerInfo> readTriggers() {
        return triggerProcessor;
    }

    /**
     * Returns the most recent {@link BehaviourState} supplied to this agent.
     *
     * @return the current behaviour state
     */
    @Override
    public BehaviourState state() {
        return this.state;
    }

    /**
     * Executes a single evaluation step on the active state node, processes any matching
     * state transition, and returns the resulting {@link BehaviourAction}.
     *
     * @return the {@link BehaviourAction} produced by the active state, or {@link StateResult#CONTINUE_MACRO_ACTION}
     * if no result is emitted
     */
    public BehaviourAction step() {
        // Process the state node
        StateResult result = currentNode.step(this);
        logger.atDebug().log("node: {}, result: {}", currentNode, result);
        if (result == null) {
            return CONTINUE_MACRO_ACTION;
        }
        // Execute robot command
        String exitTag = result.exitCode();
        triggerProcessor.onNext(new TriggerInfo(currentNode, exitTag));
        if (!NONE_EXIT.equals(exitTag)) {
            //find for transition match
            StateTransition t = flow.transitions().stream()
                    .filter(t1 ->
                            t1.from().equals(currentNode.id()) && t1.isTriggered(exitTag))
                    .findFirst()
                    .orElse(null);
            if (t != null) {
                // trigger the exit call back
                logger.atDebug().log("{}: Trigger {}", currentNode.id(), result);
                currentNode.exit(this);
                // Change the state
                currentNode = flow.getState(t.to());
                // trigger the entry state call back
                currentNode.entry(this);
            } else {
                logger.atDebug().log("Trigger {} - {} ignored", currentNode.id(), exitTag);
            }
        }
        return result.action();
    }

    /**
     * Encapsulates trigger event details associated with a finite state machine transition,
     * pairing the active state node with the received signal.
     *
     * @param node   the active {@link StateNode} where the trigger occurred; must not be {@code null}
     * @param signal the identifier or description of the signal received; must not be {@code null}
     */
    public record TriggerInfo(StateNode node, String signal) {
        public TriggerInfo {
            requireNonNull(node);
            requireNonNull(signal);
        }
    }
}
