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

import java.awt.geom.Point2D;

import static java.lang.Math.sqrt;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;

class GridCollisionCheckerTest {

    private static final GridTopology TOPOLOGY = GridTopology.create(new Point2D.Float(), 5, 5, 0.2);

    @Test
    void testCreate() {
        boolean[][] map = new boolean[][]{
                {false, false, false, false, false},
                {false, false, false, false, false},
                {false, false, true, false, false},
                {false, false, false, false, false},
                {false, false, false, false, false},
        };
        GridCollisionChecker checker = new GridCollisionChecker(map, 0.2f);

        float d11 = (float) (0.2 * sqrt(1 + 1));
        float d12 = (float) (0.2 * sqrt(1 + 4));
        float d22 = (float) (0.2 * sqrt(4 + 4));

        assertArrayEquals(new float[][]{
                {d22, d12, 0.4f, d12, d22},
                {d12, d11, 0.2f, d11, d12},
                {0.4f, 0.2f, 0, 0.2f, 0.4f},
                {d12, d11, 0.2f, d11, d12},
                {d22, d12, 0.4f, d12, d22},
        }, checker.distance());

    }
}