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

package org.mmarini.wheelly.engines;

import io.reactivex.rxjava3.core.Completable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mmarini.wheelly.perception.OccupancyMap;
import org.mmarini.wheelly.perception.WorldModel;

import java.awt.geom.Point2D;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mmarini.Matchers.pointCloseTo;
import static org.mmarini.wheelly.engines.AbstractSearchAndMoveState.*;
import static org.mmarini.wheelly.engines.TimeOutState.DEFAULT_TIMEOUT;
import static org.mmarini.wheelly.perception.CellFilter.near;
import static org.mmarini.wheelly.perception.MarkerLocatorTest.MARKER0;
import static org.mmarini.wheelly.utils.Utils.MM;

class SearchLabelStateTest {

    public static final float TARGET_DISTANCE = 0.8f;

    private SearchLabelState state;

    @BeforeEach
    void setUp() {
        this.state = SearchLabelState.create("id", DEFAULT_TIMEOUT, Integer.MAX_VALUE, 3, DEFAULT_MAX_SEARCH_TIME,
                TARGET_DISTANCE, DEFAULT_GROWTH_DISTANCE, 1234, DEFAULT_SAFETY_DISTANCE, null, null, null);
    }

    //@ParameterizedTest(name = "[{index}]")
    //@MethodSource("dataTest")
    @Test
    void testInit() {
        String mapText = """
                .........
                ....o....
                ..+++++..
                ..+++++..
                ..+++++..
                ..+++++..
                ..+++++..
                ..+++++..
                ..+++++..
                ..+++++..
                .+++++++.
                .+++^+++.
                .+++++++.
                ..+++++..
                ..+++++..
                ..+++++..
                ..+++++..
                ..+++++..
                ..+++++..
                ..+++++..
                ..+++++..
                ....0....
                .........
                """;
        int robotDeg = 90;
        // Given a robot status with both sensors not clear
        ProcessorContextBuilder builder = new ProcessorContextBuilder()
                .robotDir(robotDeg)
                .applyMap(mapText);

        ProcessorContextApi ctx = builder.build();
        WorldModel worldModel = ctx.worldModel();
        Point2D marker = worldModel.markers().get(MARKER0).location();
        assertThat(marker, pointCloseTo(0, -1, MM));

        // Check for free cells around target
        OccupancyMap occupancyMap = worldModel.occupancyMap();
        int[] indices = occupancyMap.topology().findIndices(occupancyMap,
                        near(new Point2D.Float(0, -1), TARGET_DISTANCE))
                .toArray();
        assertTrue(indices.length > 0);

        // When ...
        state.init(ctx);
        state.entry(ctx);
        // Wait for timer
        Completable.timer(500, TimeUnit.MILLISECONDS).blockingAwait();

        // Then ...
        List<Point2D.Float> path = state.path();
        assertNotNull(path);
        assertThat(path, hasSize(greaterThanOrEqualTo(1)));
        Point2D target = path.getLast();
        double at = marker.distance(target);
        assertThat(at, lessThanOrEqualTo((double) TARGET_DISTANCE));
    }
}