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

package org.mmarini.wheelly.utils;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mmarini.RandomArgumentsGenerator;

import java.awt.geom.Point2D;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mmarini.wheelly.utils.Utils.MM;

class GeometryPredicateTest {

    public static final int NUM_RANDOM_TEST_CASES = 30;

    public static Stream<Arguments> dataInCircle() {
        return RandomArgumentsGenerator.create(1234)
                .uniform(-2f, 2f, 10)
                .uniform(-2f, 2f, 10)
                .exponential(0.1f, 1f, 10)
                .uniform(-180, 0)
                .uniform(0f, 1f)
                .build(NUM_RANDOM_TEST_CASES);
    }

    public static Stream<Arguments> dataOutCircle() {
        return RandomArgumentsGenerator.create(1234)
                .uniform(-2f, 2f, 10)
                .uniform(-2f, 2f, 10)
                .exponential(0.1f, 1f, 10)
                .uniform(-180, 0)
                .uniform(0f, 2f)
                .build(NUM_RANDOM_TEST_CASES);
    }

    @Test
    void testCircle() {

    }

    @ParameterizedTest
    @CsvSource({
            "0,0,1, 0,0",
    })
    @MethodSource("dataInCircle")
    void testInCircle(float x0, float y0, float r0, int dir, float k) {
        Point2D.Float centre = new Point2D.Float(x0, y0);
        Point2D.Float p = Angle.fromDeg(dir).at(centre, r0 * k);
        boolean result1 = GeometryPredicate.circle(x0, y0, r0).test(p);
        boolean result2 = GeometryPredicate.circle(centre, r0).test(p);

        assertTrue(result1);
        assertTrue(result2);
    }

    @ParameterizedTest
    @CsvSource({
            "0,0,1, 0,2",
    })
    @MethodSource("dataOutCircle")
    void testOutCircle(float x0, float y0, float r0, int dir, float k) {
        Point2D.Float centre = new Point2D.Float(x0, y0);
        Point2D.Float p = Angle.fromDeg(dir).at(centre, r0 + k + MM);
        boolean result1 = GeometryPredicate.circle(x0, y0, r0).test(p);
        boolean result2 = GeometryPredicate.circle(centre, r0).test(p);

        assertFalse(result1);
        assertFalse(result2);
    }
}