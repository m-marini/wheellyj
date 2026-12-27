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

package org.mmarini.wheelly.engines;

import com.fasterxml.jackson.databind.JsonNode;
import org.mmarini.wheelly.control.RobotStatus;
import org.mmarini.wheelly.perception.CollisionMap;
import org.mmarini.wheelly.perception.OccupancyMap1;
import org.mmarini.wheelly.perception.WorldModel;
import org.mmarini.wheelly.rrt.RRTPathFinder;
import org.mmarini.wheelly.utils.WheellyJsonSchemas;
import org.mmarini.yaml.Locator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.awt.geom.Point2D;
import java.util.Random;
import java.util.function.Function;

import static org.mmarini.Utils.toPoint2DFloat;
import static org.mmarini.wheelly.engines.SearchRefreshState.FREE_PROB;
import static org.mmarini.wheelly.engines.SearchRefreshState.NEAREST_TARGET_PROB;

/**
 * Generates the behaviour to select the path to the nearest unknown sector
 * <p>
 * Exits are:
 * <ul>
 *  <li><code>completed</code> at selection of path</li>
 *  <li><code>notFound</code> if no labelled point</li>
 * </ul>
 * Return vales:
 * <ul>
 *  <li><code>path</code>the list of points</li>
 * </ul>
 *
 * </p>
 */
public class SearchUnknownState extends AbstractSearchAndMoveState {
    public static final double CM = 10e-3;
    public static final int DEFAULT_MIN_GOALS = 1;
    private static final String SCHEMA_NAME = "https://mmarini.org/wheelly/state-search-unknown-schema-0.1";
    private static final Logger logger = LoggerFactory.getLogger(SearchUnknownState.class);

    /**
     * Returns the exploring state from configuration
     *
     * @param root    the configuration document
     * @param locator the locator of exploring state spec
     * @param id      the state identifier
     */
    public static SearchUnknownState create(JsonNode root, Locator locator, String id) {
        WheellyJsonSchemas.instance().validateOrThrow(locator.getNode(root), SCHEMA_NAME);
        float growthDistance = (float) locator.path(GROWTH_DISTANCE_ID).getNode(root).asDouble(DEFAULT_GROWTH_DISTANCE);
        long seed = locator.path(SEED_ID).getNode(root).asLong();
        int maxIterations = locator.path(MAX_ITERATIONS_ID).getNode(root).asInt(Integer.MAX_VALUE);
        int minGoals = locator.path(MIN_GOALS_ID).getNode(root).asInt(DEFAULT_MIN_GOALS);
        long maxSearchTime = locator.path(MAX_SEARCH_TIME_ID).getNode(root).asLong(DEFAULT_MAX_SEARCH_TIME);
        ProcessorCommand onInit = ProcessorCommand.create(root, locator.path("onInit"));
        ProcessorCommand onEntry = ProcessorCommand.create(root, locator.path("onEntry"));
        ProcessorCommand onExit = ProcessorCommand.create(root, locator.path("onExit"));
        long timeout = locator.path(TIMEOUT_ID).getNode(root).asLong(DEFAULT_TIMEOUT);
        float safetyDistance = (float) locator.path(SAFETY_DISTANCE_ID).getNode(root).asDouble(DEFAULT_SAFETY_DISTANCE);
        return create(id, onInit, onEntry, onExit, seed, timeout, maxIterations, minGoals, maxSearchTime, safetyDistance, growthDistance);
    }

    /**
     * Returns the exploring state
     *
     * @param id             the node identifier
     * @param onInit         the initialisation command or null if none
     * @param onEntry        the entry command or null if none
     * @param onExit         the exit command or null if none
     * @param seed           the random generator seed
     * @param timeout        the timeout (ms)
     * @param maxIterations  the maximum number of iterations
     * @param minGoals       the minimum number of goals
     * @param maxSearchTime  the maximum search time (ms)
     * @param safetyDistance the maximum safety distance (m)
     * @param growthDistance the growth distance(m)
     */
    public static SearchUnknownState create(String id, ProcessorCommand onInit, ProcessorCommand onEntry, ProcessorCommand onExit,
                                            long seed, long timeout, int maxIterations, int minGoals,
                                            long maxSearchTime, float safetyDistance, float growthDistance) {
        Random random = seed == 0
                ? new Random()
                : new Random(seed);
        Function<ProcessorContextApi, RRTPathFinder> pathFinderSupplier = context -> {
            WorldModel worldModel = context.worldModel();
            OccupancyMap1 map = worldModel.occupancyMap();
            RobotStatus status = worldModel.robotStatus();
            Point2D.Float location = toPoint2DFloat(status.location());
            RRTPathFinder.Config config1 = new RRTPathFinder.Config(growthDistance, NEAREST_TARGET_PROB, FREE_PROB, location);
            CollisionMap collisionMap = worldModel.collisionMap();
            return RRTPathFinder.createUnknownTargets(config1, map, collisionMap, safetyDistance + (float) CM, random);
        };
        return new SearchUnknownState(id, onInit, onEntry, onExit, timeout, maxIterations, minGoals, maxSearchTime, pathFinderSupplier);
    }

    /**
     * Creates the node
     *
     * @param id                 the node identifier
     * @param onInit             the initialisation command or null if none
     * @param onEntry            the entry command or null if none
     * @param onExit             the exit command or null if none
     * @param timeout            the timeout (ms)
     * @param maxIterations      the maximum number of iterations
     * @param minGoals           the minimum number of goals
     * @param maxSearchTime      the maximum search time (ms)
     * @param pathFinderSupplier the pathfinder supplier
     */
    public SearchUnknownState(String id, ProcessorCommand onInit, ProcessorCommand onEntry, ProcessorCommand onExit,
                              long timeout, int maxIterations, int minGoals,
                              long maxSearchTime, Function<ProcessorContextApi, RRTPathFinder> pathFinderSupplier) {
        super(id, onInit, onEntry, onExit, timeout, maxIterations, minGoals, maxSearchTime, pathFinderSupplier);
        logger.atDebug().log("Created");
    }
}