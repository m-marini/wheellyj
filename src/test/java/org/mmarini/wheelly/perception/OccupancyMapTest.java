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

package org.mmarini.wheelly.perception;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.awt.geom.Point2D;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mmarini.Matchers.pointCloseTo;
import static org.mmarini.wheelly.utils.Utils.MM;

class OccupancyMapTest {
    private static final GridTopology TOPOLOGY = GridTopology.create(new Point2D.Double(), 3, 3, 0.2);

    @Test
    void testCreate() {
        float[] logOdds = {
                -1, -1, -1,
                0, 0, 0,
                1, 1, 1,
        };
        OccupancyMap map = new OccupancyMap(TOPOLOGY, logOdds, logOdds);
        assertNotNull(map);
        assertEquals(logOdds, map.lidarLogOdds());
        float y_1 = 1.0f / (1.0f + (float) Math.E);
        float y1 = 1.0f / (1.0f + 1f / (float) Math.E);
        assertArrayEquals(new float[]{
                y_1, y_1, y_1,
                0.5f, 0.5f, 0.5f,
                y1, y1, y1
        }, map.createProbabilities());
    }

    @Test
    void testEmpty() {
        OccupancyMap map = OccupancyMap.empty(TOPOLOGY);
        assertNotNull(map);
        assertArrayEquals(new float[]{
                0, 0, 0,
                0, 0, 0,
                0, 0, 0
        }, map.lidarLogOdds());
        assertArrayEquals(new float[]{
                0, 0, 0,
                0, 0, 0,
                0, 0, 0
        }, map.contactsLogOdds());
        assertArrayEquals(new float[]{
                0.5f, 0.5f, 0.5f,
                0.5f, 0.5f, 0.5f,
                0.5f, 0.5f, 0.5f
        }, map.createProbabilities());
    }

    @ParameterizedTest
    @CsvSource({
            "0,0,      -0.4,-0.2",
            "0.2,0.2,  0.4,0.4",
            "0.4,0.4,  0.4,0.4",
            "-0.4, 0.0,  -0.4, -0.2",
            "-0.2, -0.4,  -0.4, -0.2",
            "0.2, 0.4,  0.4, 0.4"
    })
    void testFindNearest(float x, float y, double ex, double ey) {
        float ox = -0.4f;
        float oy = -0.2f;
        float ox1 = 0.4f;
        float oy1 = 0.4f;
        GridTopology topology = GridTopology.create(new Point2D.Float(), 5, 5, 0.2);
        OccupancyMap map = OccupancyMap.empty(topology);
        map.lidarLogOdds()[topology.indexOf(ox, oy)] = 3.5f;
        map.lidarLogOdds()[topology.indexOf(ox1, oy1)] = 3.5f;

        OccupancyMap.CellFilter filter = (p, lidar, contacts) ->
                lidar > OccupancyMap.LOG_ODD_THRESHOLD;
        Point2D target = map.findNearestCell(new Point2D.Float(x, y), filter);

        assertThat(target, pointCloseTo(ex, ey, MM));
    }
}