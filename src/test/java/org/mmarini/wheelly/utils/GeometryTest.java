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

package org.mmarini.wheelly.utils;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mmarini.RandomArgumentsGenerator;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static java.lang.Math.*;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.mmarini.Matchers.angleCloseTo;
import static org.mmarini.Matchers.pointCloseTo;
import static org.mmarini.wheelly.utils.Angle.fromDeg;
import static org.mmarini.wheelly.utils.Geometry.*;
import static org.mmarini.wheelly.utils.Utils.MM;

class GeometryTest {

    public static final long SEED = 1234L;
    public static final int NUM_RANDOM_TEST_CASES = 30;

    public static Stream<Arguments> dataArcPoints() {
        return RandomArgumentsGenerator.create(SEED)
                .uniform(-2f, -2f, 11)
                .uniform(-2f, -2f, 11)
                .exponential(0.1f, 1f, 11)
                .uniform(-180, 179)
                .build(NUM_RANDOM_TEST_CASES);
    }

    @Test
    void testArcAngles() {
        float dir = 0;
        float size = (float) PI;
        float step = (float) (PI / 6);
        List<Angle> angles = new ArrayList<>();
        forEachArcAngles(dir, size, step, angles::add);
        assertThat(angles, contains(
                angleCloseTo(-90),
                angleCloseTo(-60),
                angleCloseTo(-30),
                angleCloseTo(0),
                angleCloseTo(30),
                angleCloseTo(60),
                angleCloseTo(90)
        ));
    }

    @Test
    void testArcAngles15() {
        float dir = (float) toRadians(15);
        float size = (float) toRadians(20);
        float step = (float) toRadians(3);
        List<Angle> angles = new ArrayList<>();
        forEachArcAngles(dir, size, step, angles::add);
        assertThat(angles, contains(
                angleCloseTo(-10 + 15),
                angleCloseTo(-9 + 15),
                angleCloseTo(-6 + 15),
                angleCloseTo(-3 + 15),
                angleCloseTo(15),
                angleCloseTo(3 + 15),
                angleCloseTo(6 + 15),
                angleCloseTo(9 + 15),
                angleCloseTo(10 + 15)
        ));
    }

    @ParameterizedTest
    @MethodSource("dataArcPoints")
    void testArcPoints(float x, float y, float radius, int dirDeg) {
        Angle direction = fromDeg(dirDeg);
        Point2D.Float center = new Point2D.Float(x, y);
        float angleSize = (float) toRadians(20);
        float step = (float) (toRadians(6) * radius);
        List<Point2D.Float> angles = new ArrayList<>();
        forEachArcPoints(center, radius, direction, angleSize, step, angles::add);
        assertThat(angles, contains(
                pointCloseTo(x + radius * (float) sin(toRadians(dirDeg - 10)), y + radius * (float) cos(toRadians(dirDeg - 10)), 1e-3f),
                pointCloseTo(x + radius * (float) sin(toRadians(dirDeg - 6)), y + radius * (float) cos(toRadians(dirDeg - 6)), 1e-3f),
                pointCloseTo(x + radius * (float) sin(toRadians(dirDeg)), y + radius * (float) cos(toRadians(dirDeg)), 1e-3f),
                pointCloseTo(x + radius * (float) sin(toRadians(dirDeg + 6)), y + radius * (float) cos(toRadians(dirDeg + 6)), 1e-3f),
                pointCloseTo(x + radius * (float) sin(toRadians(dirDeg + 10)), y + radius * (float) cos(toRadians(dirDeg + 10)), 1e-3f)
        ));
    }

    @Test
    void testSectorPoints() {
        float x = 0;
        float y = 0;
        float radius = 2;
        int dirDeg = 0;
        float step = 1;
        Angle direction = fromDeg(dirDeg);
        Point2D.Float centre = new Point2D.Float(x, y);
        float angleSize = (float) PI;
        List<Point2D.Float> angles = new ArrayList<>();
        forEachSectorPoints(centre, radius, direction, angleSize, step, angles::add);
        assertThat(angles, contains(
                pointCloseTo(centre, MM),
                pointCloseTo(fromDeg(dirDeg - 90).at(centre, 1), MM),
                pointCloseTo(fromDeg(dirDeg - 57.3f).at(centre, 1), MM),
                pointCloseTo(fromDeg(dirDeg).at(centre, 1), MM),
                pointCloseTo(fromDeg(dirDeg + 57.3f).at(centre, 1), MM),
                pointCloseTo(fromDeg(dirDeg + 90).at(centre, 1), MM),
                pointCloseTo(fromDeg(dirDeg - 90).at(centre, 2), MM),
                pointCloseTo(fromDeg(dirDeg - 85.94f).at(centre, 2), MM),
                pointCloseTo(fromDeg(dirDeg - 57.3f).at(centre, 2), MM),
                pointCloseTo(fromDeg(dirDeg - 28.65f).at(centre, 2), MM),
                pointCloseTo(fromDeg(dirDeg).at(centre, 2), MM),
                pointCloseTo(fromDeg(dirDeg + 28.65f).at(centre, 2), MM),
                pointCloseTo(fromDeg(dirDeg + 57.3f).at(centre, 2), MM),
                pointCloseTo(fromDeg(dirDeg + 85.94f).at(centre, 2), MM),
                pointCloseTo(fromDeg(dirDeg + 90).at(centre, 2), MM)
        ));
    }

}