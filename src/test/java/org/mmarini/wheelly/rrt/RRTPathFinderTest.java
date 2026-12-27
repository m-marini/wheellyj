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

package org.mmarini.wheelly.rrt;

import org.junit.jupiter.api.Test;
import org.mmarini.wheelly.perception.CollisionMap;
import org.mmarini.wheelly.perception.OccupancyMap;
import org.mmarini.wheelly.perception.OccupancyMapper;
import org.mmarini.wheelly.perception.SquareGridTopology;

import java.awt.geom.Point2D;
import java.util.List;
import java.util.Random;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.*;
import static org.mmarini.wheelly.engines.AbstractSearchAndMoveState.DEFAULT_GROWTH_DISTANCE;
import static org.mmarini.wheelly.engines.AbstractSearchAndMoveState.DEFAULT_SAFETY_DISTANCE;
import static org.mmarini.wheelly.engines.SearchRefreshState.FREE_PROB;
import static org.mmarini.wheelly.engines.SearchRefreshState.NEAREST_TARGET_PROB;

class RRTPathFinderTest {

    public static final long SEED = 1234L;
    public static final int MAX_ITERATIONS = 100;
    public static final float GRID_SIZE = 0.1f;
    public static final int RADAR_WIDTH = 100;
    public static final float EMPTY_RADIUS = 2f;

    @Test
    void testUnknownTarget() {
        // Given a radar with unknown cells at distance > 2 m
        SquareGridTopology topology = SquareGridTopology.fromCentre(0, 0, RADAR_WIDTH, GRID_SIZE);
        Point2D.Float initial = new Point2D.Float();
        OccupancyMap map = new OccupancyMapBuilder(topology)
                .mapLidars((p, l, c) ->
                        p.distance(initial) < EMPTY_RADIUS
                                ? OccupancyMapper.DEFAULT_LIDAR_LOG_MIN
                                : l)
                .build();
        Random random = new Random(SEED);
        // Given the related pathfinder
        RRTPathFinder.Config config1 = new RRTPathFinder.Config(DEFAULT_GROWTH_DISTANCE, NEAREST_TARGET_PROB, FREE_PROB, initial);
        CollisionMap checker = CollisionMap.create(map);
        RRTPathFinder pathFinder = RRTPathFinder.createUnknownTargets(config1, map, checker, DEFAULT_SAFETY_DISTANCE, random);

        // Then the target should not be empty
        assertFalse(pathFinder.targets().isEmpty());

        pathFinder.init();

        // When growing pathfinder
        for (int i = 0; i < MAX_ITERATIONS
                && !pathFinder.isCompleted()
                && pathFinder.rrt().goals().isEmpty(); i++) {
            pathFinder.grow();
        }

        // Then the path should be found
        assertTrue(pathFinder.isFound());

        // And the path should contain a point
        List<Point2D.Float> path = pathFinder.path();
        assertNotNull(path);
        assertThat(path, not(empty()));
    }

}