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

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mmarini.RandomArgumentsGenerator;

import java.awt.geom.Point2D;
import java.util.function.Predicate;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mmarini.wheelly.utils.GeometryPredicates.box;
import static org.mmarini.wheelly.utils.GeometryPredicates.halfPlane;
import static org.mmarini.wheelly.utils.Utils.MM;

class GeometryPredicateTest {

    public static final int NUM_RANDOM_TEST_CASES = 30;

    public static Stream<Arguments> dataInBox() {
        return RandomArgumentsGenerator.create(1234)
                .uniform(-2f, 2f, 10)
                .uniform(-2f, 2f, 10)
                .exponential(0.1f, 1f, 10)
                .exponential(0.1f, 1f, 10)
                .uniform(0f, 1f)
                .uniform(0f, 1f)
                .build(NUM_RANDOM_TEST_CASES);
    }

    public static Stream<Arguments> dataInCircle() {
        return RandomArgumentsGenerator.create(1234)
                .uniform(-2f, 2f, 10)
                .uniform(-2f, 2f, 10)
                .exponential(0.1f, 1f, 10)
                .uniform(-180, 0)
                .uniform(0f, 1f)
                .build(NUM_RANDOM_TEST_CASES);
    }

    public static Stream<Arguments> dataInHalfPlan() {
        return RandomArgumentsGenerator.create(1234)
                .uniform(-2f, 2f, 10)
                .uniform(-2f, 2f, 10)
                .uniform(-180, 0)
                .uniform(-90, 9)
                .uniform(0f, 1f)
                .build(NUM_RANDOM_TEST_CASES);
    }

    public static Stream<Arguments> dataOutBox() {
        return RandomArgumentsGenerator.create(1234)
                .uniform(-2f, 2f, 10)
                .uniform(-2f, 2f, 10)
                .exponential(0.1f, 1f, 10)
                .exponential(0.1f, 1f, 10)
                .exponential(MM, 1f, 10)
                .exponential(MM, 1f, 10)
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

    @ParameterizedTest
    @CsvSource({
            "0,0,1,1, 0,0"
    })
    @MethodSource("dataInBox")
    void testInBox(float xl, float yb, float w, float h, float kx, float ky) {
        float xr = xl + w;
        float yu = yb + h;
        Point2D.Float centre = new Point2D.Float((xl + xr) / 2, (yb + yu) / 2);

        Point2D.Float p = new Point2D.Float(xl + kx * w, yb + ky * h);
        boolean result0 = box(xl, xr, yb, yu).test(p);
        boolean result1 = box(centre, w, h).test(p);

        assertTrue(result0);
        assertTrue(result1);
    }

    @ParameterizedTest
    @CsvSource({
            "0,0,1, 0,0",
    })
    @MethodSource("dataInCircle")
    void testInCircle(float x0, float y0, float r0, int dir, float k) {
        Point2D.Float centre = new Point2D.Float(x0, y0);
        Point2D.Float p = Angle.fromDeg(dir).at(centre, r0 * k);
        boolean result1 = GeometryPredicates.circle(x0, y0, r0).test(p);
        boolean result2 = GeometryPredicates.circle(centre, r0).test(p);

        assertTrue(result1);
        assertTrue(result2);
    }

    @ParameterizedTest
    @CsvSource({
            "0,0,0, 0,0"
    })
    @MethodSource("dataInHalfPlan")
    void testInHalfPlan(float x0, float y0, int dirDeg, int targetDirDeg, float targetDistance) {
        Angle dir = Angle.fromDeg(dirDeg);
        Point2D.Float p0 = new Point2D.Float(x0, y0);
        Angle targetDir = Angle.fromDeg(dirDeg + targetDirDeg);
        Point2D.Float p = targetDir.at(p0, targetDistance);

        Predicate<Point2D.Float> predicate1 = halfPlane(x0, y0, dir);
        Predicate<Point2D.Float> predicate2 = halfPlane(p0, dir);

        assertTrue(predicate1.test(p));
        assertTrue(predicate2.test(p));
    }

    @ParameterizedTest
    @CsvSource({
            "0,0,1,1, 2,2"
    })
    @MethodSource("dataOutBox")
    void testOutBox(float xl, float yb, float w, float h, float dx, float dy) {
        float xr = xl + w;
        float yu = yb + h;
        Point2D.Float centre = new Point2D.Float((xl + xr) / 2, (yb + yu) / 2);
        Point2D.Float psw = new Point2D.Float(xl - dx, yb - dy);
        Point2D.Float pw = new Point2D.Float(xl - dx, centre.y);
        Point2D.Float pnw = new Point2D.Float(xl - dx, yu + dy);
        Point2D.Float ps = new Point2D.Float(centre.x, yb - dy);
        Point2D.Float pn = new Point2D.Float(centre.x, yu + dy);
        Point2D.Float pse = new Point2D.Float(xr + dx, yb - dy);
        Point2D.Float pe = new Point2D.Float(xr + dx, centre.y);
        Point2D.Float pne = new Point2D.Float(xr + dx, yu + dy);

        Predicate<Point2D.Float> predicate0 = box(xl, xr, yb, yu);
        Predicate<Point2D.Float> predicate1 = box(centre, w, h);

        assertFalse(predicate0.test(psw));
        assertFalse(predicate0.test(pw));
        assertFalse(predicate0.test(pnw));
        assertFalse(predicate0.test(ps));
        assertFalse(predicate0.test(pn));
        assertFalse(predicate0.test(pse));
        assertFalse(predicate0.test(pe));
        assertFalse(predicate0.test(pne));

        assertFalse(predicate1.test(psw));
        assertFalse(predicate1.test(pw));
        assertFalse(predicate1.test(pnw));
        assertFalse(predicate1.test(ps));
        assertFalse(predicate1.test(pn));
        assertFalse(predicate1.test(pse));
        assertFalse(predicate1.test(pe));
        assertFalse(predicate1.test(pne));
    }

    @ParameterizedTest
    @CsvSource({
            "0,0,1, 0,2",
    })
    @MethodSource("dataOutCircle")
    void testOutCircle(float x0, float y0, float r0, int dir, float k) {
        Point2D.Float centre = new Point2D.Float(x0, y0);
        Point2D.Float p = Angle.fromDeg(dir).at(centre, r0 + k + MM);
        boolean result1 = GeometryPredicates.circle(x0, y0, r0).test(p);
        boolean result2 = GeometryPredicates.circle(centre, r0).test(p);

        assertFalse(result1);
        assertFalse(result2);
    }

    @ParameterizedTest
    @CsvSource({
            "0,0,0, 0,0"
    })
    @MethodSource("dataInHalfPlan")
    void testOutHalfPlan(float x0, float y0, int dirDeg, int targetDirDeg, float targetDistance) {
        Angle dir = Angle.fromDeg(dirDeg);
        Point2D.Float p0 = new Point2D.Float(x0, y0);
        Angle targetDir = Angle.fromDeg(dirDeg + targetDirDeg).opposite();
        Point2D.Float p = targetDir.at(p0, targetDistance + MM);

        Predicate<Point2D.Float> predicate1 = halfPlane(x0, y0, dir);
        Predicate<Point2D.Float> predicate2 = halfPlane(p0, dir);

        assertFalse(predicate1.test(p));
        assertFalse(predicate2.test(p));
    }
}