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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.awt.geom.Point2D;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.closeTo;
import static org.junit.jupiter.api.Assertions.*;
import static org.mmarini.Matchers.pointCloseTo;
import static org.mmarini.wheelly.utils.Utils.MM;

class SquareGridTopologyTest {

    private static final int DIMENSION = 5;
    private static final float RESOLUTION = 0.2f;
    private SquareGridTopology topology;

    @BeforeEach
    void setUp() {
        this.topology = SquareGridTopology.fromCenter(0, 0, DIMENSION, RESOLUTION);
    }

    @ParameterizedTest
    @CsvSource({
            "0,0",
            "1,0",
            "0,1",
            "1,1",
            "-1,0",
            "0,-1",
            "-1,-1",
    })
    void testCenter(float x, float y) {
        topology = SquareGridTopology.fromCenter(x, y, DIMENSION, RESOLUTION);
        assertThat(topology.center(), pointCloseTo(x, y, MM));
    }

    @ParameterizedTest
    @CsvSource({
            "0, -0.501,   -1",
            "0, -0.5,   0",
            "0, -0.4,   0",
            "0, -0.301,   0",
            "0, -0.3,   1",

            "0, -0.101,   1",
            "0, -0.1,   2",
            "0, 0,   2",
            "0, 0.099, 2",
            "0, 0.101, 3",

            "0, 0.299, 3",
            "0, 0.3,   4",
            "0, 0.4,   4",
            "0, 0.499, 4",
            "0, 0.5,   5",

            "1, 0.6, 0",
            "1, 0.8, 1",
            "1, 1,   2",
            "1, 1.2, 3",
            "1, 1.4, 4",
    })
    void testCol(float x0, float x, int expected) {
        topology = SquareGridTopology.fromCenter(x0, 0, DIMENSION, RESOLUTION);
        assertEquals(expected, topology.col(x));
    }

    @Test
    void testCountCells() {
        assertEquals(13, topology.countCells(this, (m, i) ->
                (i % 2) == 0));
        assertEquals(0, topology.countCells(this, (m, i) ->
                false));
    }

    @ParameterizedTest
    @CsvSource({
            "0, 0",
            "4, 4",
            "5, 0",
            "9, 4",
            "10, 0",
            "25, -1",
            "-1, -1",
    })
    void testDecodeCol(int index, int expected) {
        int col = topology.decodeCol(index);
        assertEquals(expected, col);
    }

    @ParameterizedTest
    @CsvSource({
            "0, 0",
            "4, 0",
            "5, 1",
            "9, 1",
            "10, 2",
            "25, -1",
            "-1, -1",
    })
    void testDecodeRow(int index, int expected) {
        int row = topology.decodeRow(index);
        assertEquals(expected, row);
    }

    @ParameterizedTest
    @CsvSource({
            "0,0, 0",
            "0,4, 4",
            "4,0, 20",
            "4,4, 24",
            "-1,0, -1",
            "0,-1, -1",
            "5,0, -1",
            "0,5, -1",
    })
    void testEncodeIndex(int row, int col, int expected) {
        int idx = topology.encodeIndex(row, col);
        assertEquals(expected, idx);
    }

    @Test
    void testFindIndices() {
        int[] indices = topology.findIndices(this, (m, i) ->
                i == 0 || i == 11).toArray();
        assertArrayEquals(new int[]{0, 11}, indices);
    }

    @ParameterizedTest
    @CsvSource({
            "0, 0, 0, 12, 12",
            "0.4, 0.4, 0, 12, 12",
            "-0.4, -0.4, 6, 12, 6",
    })
    void testFindNearest(float x, float y, int c0, int c1, int expected) {
        int idx = topology.findNearestIndex(new Point2D.Float(x, y), this, (map,
                                                                            i) ->
                i == c0 || i == c1);
        assertEquals(expected, idx);
    }

    @Test
    void testFindNearestNotFound() {
        int idx = topology.findNearestIndex(new Point2D.Float(0, 0), this, (map,
                                                                            i) -> false);
        assertEquals(-1, idx);
    }

    @Test
    void testFindSorte1() {
        int[] indices = topology.findSortedIndices(this, (m, i) ->
                        i == 0 || i == 11,
                new Point2D.Float(-0.4f, -0.4f));
        assertArrayEquals(new int[]{0, 11}, indices);
    }

    @Test
    void testFindSorted() {
        int[] indices = topology.findSortedIndices(this, (m, i) ->
                        i == 0 || i == 11,
                new Point2D.Float(0, 0));
        assertArrayEquals(new int[]{11, 0}, indices);
    }

    @ParameterizedTest
    @CsvSource({
            "0,0, 5, -0.4,-0.4",
            "0,0, 4, -0.3,-0.3",
            "1,0, 5, 0.6,-0.4",
            "0,1, 5, -0.4,0.6",
            "1,0, 4, 0.7,-0.3",
            "0,1, 4, -0.3,0.7",
    })
    void testFromCenter(float x, float y, int dimension, double x0, double y0) {
        topology = SquareGridTopology.fromCenter(x, y, dimension, RESOLUTION);
        assertThat((double) topology.x0(), closeTo(x0, MM));
        assertThat((double) topology.y0(), closeTo(y0, MM));
    }

    @ParameterizedTest
    @CsvSource({
            "0,0, 0, -0.4,-0.4",
            "0,0, 12, 0,0",
            "0,0, 24, 0.4,0.4",

            "1,2, 0, 0.6,1.6",
            "1,2, 12, 1,2",
            "1,2, 24, 1.4,2.4"
    })
    void testLocation(float x0, float y0, int idx, float expectedX, float expectedY) {
        topology = SquareGridTopology.fromCenter(x0, y0, DIMENSION, RESOLUTION);
        Point2D.Float p = topology.location(idx);
        assertThat(p, pointCloseTo(expectedX, expectedY, MM));
    }

    @ParameterizedTest
    @CsvSource({
            "0,0, -0.4,-0.4",
            "0,4, 0.4,-0.4",
            "4,0, -0.4,0.4",
            "4,4, 0.4,0.4",

            "-1,0, -0.4,-0.6",
            "0,-1, -0.6,-0.4",
            "-1,-1, -0.6,-0.6",
    })
    void testLocation(int row, int col, double x, double y) {
        Point2D.Float p = topology.location(row, col);
        assertThat(p, pointCloseTo(x, y, MM));
    }

    @ParameterizedTest
    @CsvSource({
            "-1",
            "25",
    })
    void testLocationOutOfRange(int idx) {
        Point2D.Float p = topology.location(idx);
        assertNull(p);
    }

    @ParameterizedTest
    @CsvSource({
            "0, -0.501,   -1",
            "0, -0.5,   0",
            "0, -0.4,   0",
            "0, -0.301,   0",
            "0, -0.3,   1",

            "0, -0.101,   1",
            "0, -0.1,   2",
            "0, 0,   2",
            "0, 0.099, 2",
            "0, 0.101, 3",

            "0, 0.299, 3",
            "0, 0.3,   4",
            "0, 0.4,   4",
            "0, 0.499, 4",
            "0, 0.5,   5",

            "1, 0.6, 0",
            "1, 0.8, 1",
            "1, 1,   2",
            "1, 1.2, 3",
            "1, 1.4, 4",
    })
    void testRow(float y0, float y, int expected) {
        topology = SquareGridTopology.fromCenter(0, y0, DIMENSION, RESOLUTION);
        assertEquals(expected, topology.row(y));
    }
}