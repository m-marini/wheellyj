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
import org.mmarini.wheelly.behaviours.*;
import org.mmarini.wheelly.perception.DecisionMaker;
import org.mmarini.wheelly.utils.WheellyJsonSchemas;
import org.mmarini.yaml.Locator;
import org.mmarini.yaml.Utils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.geom.Point2D;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.mmarini.wheelly.agents.fsm.StateResult.CONTINUE_MACRO_ACTION;
import static org.mmarini.wheelly.agents.fsm.StateResult.NONE_EXIT;

/**
 * State machine agent acts the robot basing on state machine flow.
 * <p>
 * <ul>
 *     <li>The <code>interval</code> parameter defines the interval (ms) between the read robot status.</li>
 *     <li>The <code>commandInterval</code> parameter defines the interval (ms) between sending output command to the robot.</li></7LU>
 *     <li>The <code>reactionInterval</code> parameter defines the interval (ms) between each state transition</li>
 * </ul>
 * </p>
 * <p>
 *     It is a mutable object
 * </p>
 */
public class BehaviourFSMAgent implements FsmContextApi, DecisionMaker<BehaviourState, BehaviourAction> {
    public static final String SCHEMA_NAME = "https://mmarini.org/wheelly/agent-behaviour-fsm-schema-0.1";
    public static final String FLOW_ID = "flow";
    private static final Logger logger = LoggerFactory.getLogger(BehaviourFSMAgent.class);

    /**
     * Returns the agent from configuration
     *
     * @param root    the configuration document
     * @param locator the locator of agent specification in the document
     */
    public static BehaviourFSMAgent create(JsonNode root, Locator locator) {
        WheellyJsonSchemas.instance().validateOrThrow(locator.getNode(root), SCHEMA_NAME);
        StateFlow flow = StateFlow.create(root, locator.path(FLOW_ID));
        return new BehaviourFSMAgent(flow);
    }

    /**
     * Returns the agent from configuration
     *
     * @param file the configuration document
     */
    public static BehaviourFSMAgent fromFile(Path file) throws IOException {
        JsonNode root = Utils.fromFile(file);
        Locator locator = Locator.root();
        WheellyJsonSchemas.instance().validateOrThrow(locator.getNode(root), SCHEMA_NAME);
        StateFlow flow = StateFlow.create(root, locator.path(FLOW_ID));
        return new BehaviourFSMAgent(flow);
    }

    private final PublishProcessor<FsmContextApi> stepUpProcessor;
    private final PublishProcessor<String> triggerProcessor;
    private final PublishProcessor<Optional<Point2D>> targetProcessor;
    private final PublishProcessor<List<Point2D>> pathProcessor;
    private final StateFlow flow;
    private final PublishProcessor<StateNode> stateProcessor;
    private StateNode currentNode;
    private BehaviourState state;

    /**
     * Creates the agent
     *
     * @param flow the state flow
     */
    public BehaviourFSMAgent(StateFlow flow) {
        this.flow = flow;
        this.stepUpProcessor = PublishProcessor.create();
        this.triggerProcessor = PublishProcessor.create();
        this.stateProcessor = PublishProcessor.create();
        this.targetProcessor = PublishProcessor.create();
        this.pathProcessor = PublishProcessor.create();
    }

    /**
     * Returns the robot command by inferring the event world model
     *
     * @param state the world model
     */
    @Override
    public BehaviourAction decide(BehaviourState state) {
        this.state = state;
        if (this.currentNode == null) {
            initContext();
        }
        BehaviourAction action = step();
        stepUpProcessor.onNext(this);
        return action;
    }

    /**
     * Returns the state flow
     */
    public StateFlow flow() {
        return flow;
    }

    /**
     * Initialises context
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
        stateProcessor.onNext(currentNode);
    }

    /**
     * Returns the state flow
     */
    public Flowable<List<Point2D>> readPath() {
        return pathProcessor;
    }

    /**
     * Returns the state flow
     */
    public Flowable<StateNode> readState() {
        return stateProcessor;
    }

    /**
     * Returns the process context step up event
     */
    public Flowable<FsmContextApi> readStepUp() {
        return stepUpProcessor;
    }

    /**
     * Returns the flow of target points
     */
    public Flowable<Optional<Point2D>> readTargets() {
        return targetProcessor;
    }

    /**
     * Returns the trigger flow
     */
    public Flowable<String> readTriggers() {
        return triggerProcessor;
    }

    @Override
    public BehaviourState state() {
        return this.state;
    }

    /**
     * Returns the robot command by processing the next transition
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
        //RobotCommands commands = result.commands();
        triggerProcessor.onNext(exitTag);
        if (!NONE_EXIT.equals(exitTag)) {
            //find for transition match
            flow.transitions().stream()
                    .filter(t ->
                            t.from().equals(currentNode.id()) && t.isTriggered(exitTag))
                    .findFirst()
                    .ifPresentOrElse(t -> {
                                // trigger the exit call back
                                logger.atDebug().log("{}: Trigger {}", currentNode.id(), result);
                                currentNode.exit(this);
                                // trigger the transition call back
                                t.activate(this);
                                // Change the state
                                currentNode = flow.getState(t.to());
                                // trigger the entry state call back
                                currentNode.entry(this);
                                stateProcessor.onNext(currentNode);
                            },
                            () -> logger.atDebug().log("Trigger {} - {} ignored", currentNode.id(), exitTag)
                    );
        }
        return result.action();
    }
}
