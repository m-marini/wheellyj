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

class OccupancyMap1Test {
    private static final SquareGridTopology TOPOLOGY = SquareGridTopology.fromCenter(0, 0, 3, 0.2f);

    @Test
    void testCreate() {
        float[] logOdds = {
                -1, -1, -1,
                0, 0, 0,
                1, 1, 1,
        };
        OccupancyMap1 map = new OccupancyMap1(TOPOLOGY, logOdds, logOdds);
        assertNotNull(map);
        assertEquals(logOdds, map.lidarLogOdds());
    }

    @Test
    void testCreateOccupiedGrid() {
        SquareGridTopology topology = SquareGridTopology.fromCenter(0, 0, 5, 0.2f);
        OccupancyMap1 map = OccupancyMap1.create(topology);
        map.lidarLogOdds()[2] = 3.5f;
        map.lidarLogOdds()[11] = 3.5f;

        boolean[] occ = map.createOccupiedGrid();
        assertArrayEquals(new boolean[]{
                false, false, true, false, false,
                false, false, false, false, false,
                false, true, false, false, false,
                false, false, false, false, false,
                false, false, false, false, false,
        }, occ);
    }

    @Test
    void testEmpty() {
        OccupancyMap1 map = OccupancyMap1.create(TOPOLOGY);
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
        SquareGridTopology topology = SquareGridTopology.fromCenter(0, 0, 5, 0.2f);
        OccupancyMap1 map = OccupancyMap1.create(topology);
        map.lidarLogOdds()[topology.indexOf(ox, oy)] = 3.5f;
        map.lidarLogOdds()[topology.indexOf(ox1, oy1)] = 3.5f;

        CellFilter<OccupancyMap1> filter = (m, i) ->
                m.lidarLogOdds()[i] > OccupancyMap.LOG_ODD_THRESHOLD;
        Point2D.Float target = map.findNearestCell(new Point2D.Float(x, y), filter);

        assertThat(target, pointCloseTo(ex, ey, MM));
    }
}