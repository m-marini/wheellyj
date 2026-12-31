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

import static java.lang.Math.sqrt;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mmarini.wheelly.perception.WorldModeller.DEFAULT_CONTACTS_LOG_ODD_SCALE;
import static org.mmarini.wheelly.perception.WorldModeller.DEFAULT_LIDAR_LOG_ODD_SCALE;

class CollisionMapTest {
    static final float D0 = 0;
    static final float D1 = 0.2f;
    static final float D2 = 0.4f;
    static final float D3 = 0.6f;
    static final float D4 = 0.8f;
    static final float D11 = (float) (0.2 * sqrt(1 + 1));
    static final float D12 = (float) (0.2 * sqrt(1 + 4));
    static final float D13 = (float) (0.2 * sqrt(1 + 9));
    static final float D14 = (float) (0.2 * sqrt(1 + 16));
    static final float D22 = (float) (0.2 * sqrt(4 + 4));
    static final float D23 = (float) (0.2 * sqrt(4 + 9));
    static final float D24 = (float) (0.2 * sqrt(4 + 16));
    static final float D33 = (float) (0.2 * sqrt(9 + 9));
    static final float D34 = (float) (0.2 * sqrt(9 + 16));
    private static final SquareGridTopology TOPOLOGY = SquareGridTopology.fromCentre(0, 0, 5, 0.2f);

    @Test
    void testCreate() {
        boolean[] map = new boolean[]{
                false, false, false, false, false,
                false, false, false, false, false,
                false, false, true, false, false,
                false, false, false, false, false,
                false, false, false, false, false
        };
        CollisionMap checker = CollisionMap.create(TOPOLOGY, map);

        float d11 = (float) (0.2 * sqrt(1 + 1));
        float d12 = (float) (0.2 * sqrt(1 + 4));
        float d22 = (float) (0.2 * sqrt(4 + 4));

        assertArrayEquals(new float[]{
                d22, d12, 0.4f, d12, d22,
                d12, d11, 0.2f, d11, d12,
                0.4f, 0.2f, 0, 0.2f, 0.4f,
                d12, d11, 0.2f, d11, d12,
                d22, d12, 0.4f, d12, d22,
        }, checker.distanceMap());
    }

    @Test
    void testCreate1() {
        boolean[] map = new boolean[]{
                false, false, false, false, false,
                true, false, false, false, false,
                false, false, false, false, false,
                false, false, false, false, false,
                false, false, false, false, false,
        };
        CollisionMap checker = CollisionMap.create(TOPOLOGY, map);

        assertArrayEquals(new float[]{
                D1, D11, D12, D13, D14,
                D0, D1, D2, D3, D4,
                D1, D11, D12, D13, D14,
                D2, D12, D22, D23, D24,
                D3, D13, D23, D33, D34,
        }, checker.distanceMap());
    }

    @Test
    void testCreate2() {
        boolean[] map = new boolean[]{
                false, false, false, false, false,
                true, false, false, false, false,
                false, false, false, false, false,
                false, false, false, false, false,
                false, false, false, false, true,
        };
        CollisionMap checker = CollisionMap.create(TOPOLOGY, map);

        assertArrayEquals(new float[]{
                D1, D11, D12, D13, D4,
                D0, D1, D2, D3, D3,
                D1, D11, D12, D12, D2,
                D2, D12, D12, D11, D1,
                D3, D3, D2, D1, 0,
        }, checker.distanceMap());
    }

    @Test
    void testCreateByMap() {
        OccupancyMap map = OccupancyMap.create(TOPOLOGY, DEFAULT_LIDAR_LOG_ODD_SCALE, DEFAULT_CONTACTS_LOG_ODD_SCALE);
        map.lidarLogOdds()[map.topology().indexOf(-0.4f, -0.2f)] = 350;
        map.lidarLogOdds()[map.topology().indexOf(0.4f, 0.4f)] = 350;
        CollisionMap checker = CollisionMap.create(map);

        assertArrayEquals(new float[]{
                D1, D11, D12, D13, D4,
                D0, D1, D2, D3, D3,
                D1, D11, D12, D12, D2,
                D2, D12, D12, D11, D1,
                D3, D3, D2, D1, 0,
        }, checker.distanceMap());
    }

    @Test
    void testEdt1DDominatedParabola() {
        float[] f = {0f, 10f, 0f};
        float[] expected = {0f, 1f, 0f};

        float[] result = CollisionMap.edt1D(f);

        assertArrayEquals(expected, result, 1e-5f);
    }

    @ParameterizedTest
    @CsvSource({
            "0,0,       400,0,     1, false",
            "0,49,      400,49,    1, false",

            "0,50,      400,50,   1, true",
            "0,149,     400,149,   1, true",

            "0,150,     400,150,   1, false",

            "0,0,       0,400,     1, true",
            "49,0,      49,400,    1, true",
            "50,0,      50,400,   1, false",

            "0,2,       300,302,   1, true",
            "2,0,       302,300,   1, false",
    })
    void testIsTrajectoryColliding(float x0, float y0, float x1, float y1, float margin,
                                   boolean expected) {

        boolean[] map = new boolean[]{
                false, false, false, false, false,
                true, false, false, false, false,
                false, false, false, false, false,
                false, false, false, false, false,
                false, false, false, false, true,
        };
        CollisionMap checker = CollisionMap.create(new SquareGridTopology(0, 0, 5, 100f), map);

        boolean result1 = checker.isTrajectoryColliding(x0, y0, x1, y1, margin);
        boolean result2 = checker.isTrajectoryColliding(x1, y1, x0, y0, margin);

        assertEquals(expected, result1);
        assertEquals(expected, result2);
    }

    @ParameterizedTest
    @CsvSource({
            "0,0,       0,0,      1e-3, false",
            "-0.4,-0.2, 0.4,-0.2, 1e-3, true",
            "-0.2,-0.2, 0.4,-0.2, 1e-3, false",
            "-0.4,0.4, 0.4,0.4,   1e-3, true",
    })
    void testIsTrajectoryCollidingMap(float x0, float y0, float x1, float y1, float margin,
                                      boolean expected) {
        OccupancyMap map = OccupancyMap.create(TOPOLOGY, DEFAULT_LIDAR_LOG_ODD_SCALE, DEFAULT_CONTACTS_LOG_ODD_SCALE);
        map.lidarLogOdds()[map.topology().indexOf(-0.4f, -0.2f)] = 350;
        map.lidarLogOdds()[map.topology().indexOf(0.4f, 0.4f)] = 350;
        CollisionMap checker = CollisionMap.create(map);


        boolean result1 = checker.isTrajectoryColliding(x0, y0, x1, y1, margin);
        boolean result2 = checker.isTrajectoryColliding(x1, y1, x0, y0, margin);
        boolean result3 = checker.isTrajectoryColliding(new Point2D.Float(x0, y0), new Point2D.Float(x1, y1), margin);

        assertEquals(expected, result1);
        assertEquals(expected, result2);
        assertEquals(expected, result3);
    }

}