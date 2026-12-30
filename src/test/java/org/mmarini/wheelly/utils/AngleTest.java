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
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.awt.geom.Point2D;

import static java.lang.Math.PI;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mmarini.Matchers.closeTo;
import static org.mmarini.wheelly.utils.Angle.*;

class AngleTest {

    @ParameterizedTest
    @CsvSource({
            "0, 0",
            "90,90",
            "-180,-180",
            "-90, 90",
            "45,45",
            "-45,45",
    })
    void abs(float a, float expected) {
        Angle complexA = fromDeg(a);
        assertThat(complexA.abs().toDeg(), closeTo(expected, 1e-3f));
    }

    @ParameterizedTest
    @CsvSource({
            "0,90, 90",
            "30,30, 60",
            "30,60, 90",
            "60,60, 120",
            "90,90, -180",
            "100,100, -160",
            "0,-90, -90",
            "-30,-30, -60",
            "-30,-60, -90",
            "-60,-60, -120",
            "-90,-90, -180",
            "-100,-100, 160"
    })
    void add(float a, float b, float expected) {
        Angle complexA = fromDeg(a);
        Angle complexB = fromDeg(b);
        Angle addAB = complexA.add(complexB);
        assertThat(addAB.toDeg(), closeTo(expected, 1e-3f));
        Angle addBa = complexB.add(complexA);
        assertThat(addBa.toDeg(), closeTo(expected, 1e-3f));
    }

    @Test
    void constants() {
        assertEquals(0, Angle.DEG0.toDeg());
        assertEquals(90, DEG90.toDeg());
        assertEquals(-180, Angle.DEG180.toDeg());
        assertEquals(-90, Angle.DEG270.toDeg());
    }

    @ParameterizedTest
    @CsvSource({
            "0, 0,1",
            "90, 1,0",
            "-180, -0,-1",
            "-90, -1,-0",
            "45, 0.707, 0.707",
            "120, 0.866, -0.5"
    })
    void fromDegTest(float deg, float x, float y) {
        Angle complex = fromDeg(deg);
        assertThat(complex.sin(), closeTo(x, 1e-3f));
        assertThat(complex.cos(), closeTo(y, 1e-3f));
    }

    @ParameterizedTest
    @CsvSource({
            "0,0, 0,1",
            "0,1, 0,1",
            "2,0, 1,0",
            "0,-3, 0,-1",
            "-4,0, -1,0",
            "-1,1, -0.707,0.707",
            "3,4, 0.6,0.8",
    })
    void fromPoint(float x, float y, float ax, float ay) {
        Angle complex = Angle.fromPoint(new Point2D.Float(x, y));
        assertThat(complex.sin(), closeTo(ax, 1e-3f));
        assertThat(complex.cos(), closeTo(ay, 1e-3f));
    }

    @Test
    void fromRadTest1() {
        Angle complex0 = fromRad(0);
        assertThat(complex0.sin(), closeTo(0f, 1e-6f));
        assertThat(complex0.cos(), closeTo(1f, 1e-6f));

        Angle complex90 = fromRad((float) (PI / 2));
        assertThat(complex90.sin(), closeTo(1f, 1e-6f));
        assertThat(complex90.cos(), closeTo(0f, 1e-6f));

        Angle complex180 = fromRad((float) -PI);
        assertThat(complex180.sin(), closeTo(0f, 1e-6f));
        assertThat(complex180.cos(), closeTo(-1f, 1e-6f));

        Angle complex270 = fromRad((float) (-PI / 2));
        assertThat(complex270.sin(), closeTo(-1f, 1e-6f));
        assertThat(complex270.cos(), closeTo(0f, 1e-6f));
    }

    @ParameterizedTest
    @CsvSource({
            // Strict
            "0, 0.572957, 10e-3, true",
            "0, 0.572958, 10e-3, false",
            "0, -0.572957, 10e-3, true",
            "0, -0.572958, 10e-3, false",
            "45, 45.572957, 10e-3, true",
            "45, 45.572958, 10e-3, false",
            "45, 44.427043, 10e-3, true",
            "45, 44.427042, 10e-3, false",
            "-45, -45.572957, 10e-3, true",
            "-45, -45.572958, 10e-3, false",
            "-45, -44.427043, 10e-3, true",
            "-45, -44.427042, 10e-3, false",
    })
    void isTest(float a, float b, float range, boolean close) {
        Angle complexA = fromDeg(a);
        Angle complexB = fromDeg(b);
        assertEquals(close, complexA.isCloseTo(complexB, range));
        assertEquals(close, complexB.isCloseTo(complexA, range));
        /*
        assertEquals(close, complexA.isCloseToEpsilon(complexB, epsilon));
        assertEquals(close, complexB.isCloseToEpsilon(complexA, epsilon));

         */
    }

    @ParameterizedTest
    @CsvSource({
            "0, 0",
            "30, -30",
            "45, -45",
            "90, -90",
            "120, -120",
            "-180, -180",
    })
    void neg(float deg, float neg) {
        assertThat(Angle.fromDeg(deg).neg().toDeg(), closeTo(neg, 1e-3f));
        assertThat(Angle.fromDeg(neg).neg().toDeg(), closeTo(deg, 1e-3f));
    }

    @ParameterizedTest
    @CsvSource({
            "0, -180",
            "30, -150",
            "45, -135",
            "90, -90",
            "120, -60"
    })
    void opposite(float deg, float opposite) {
        assertThat(Angle.fromDeg(deg).opposite().toDeg(), closeTo(opposite, 1e-3f));
        assertThat(Angle.fromDeg(opposite).opposite().toDeg(), closeTo(deg, 1e-3f));
    }

    @ParameterizedTest
    @CsvSource({
            "0, false, false",
            "1, false, true",
            "-1, true, false",
            "-180, true, false",
    })
    void posneg(float a, boolean negative, boolean positive) {
        Angle ca = fromDeg(a);
        assertEquals(negative, ca.negative());
        assertEquals(positive, ca.positive());
    }

    @ParameterizedTest
    @CsvSource({
            "0,90, -90",
            "90,90, 0",
            "60,30, 30",
            "30,180, -150",
    })
    void sub(float a, float b, float expected) {
        Angle complexA = fromDeg(a);
        Angle complexB = fromDeg(b);
        Angle subAB = complexA.sub(complexB);
        assertThat(subAB.toDeg(), closeTo(expected, 1e-3f));
        Angle subBa = complexB.sub(complexA);
        assertThat(subBa.neg().toDeg(), closeTo(expected, 1e-3f));
    }

    @ParameterizedTest
    @CsvSource({
            "0, 0",
            "45,1",
            "-180,0",
            "-45, -1",
            "135,-1",
            "-135,1",
    })
    void tan(float a, float expected) {
        Angle complexA = fromDeg(a);
        assertThat(complexA.tan(), closeTo(expected, 1e-3f));
    }

    @ParameterizedTest
    @CsvSource(value = {
            "0,1,0",
            "1,1,45",
            "1,0,90",
            "1,-1,135",
            "0,-1,-180",
            "-1,1,-45",
            "-1,0,-90",
            "-1,-1,-135",
    })
    void testDirection1(float x1, float y1, int deg) {
        Point2D.Float offset = new Point2D.Float();
        Point2D.Float location = new Point2D.Float(x1, y1);

        Angle dir = Angle.direction(offset, location);

        float deg1 = dir.toDeg();
        assertThat(deg1, closeTo(deg, 1e-2f));
    }

    @ParameterizedTest
    @CsvSource({
            "0, 0",
            "90, 90",
            "-90, -90",
            "-180, -180",
            "0.7, 1",
            "-90.7, -91",
            "179.2, 179",
            "179.6, -180",
            "-179.9, -180",
    })
    void toIntDegTest(float ddeg, int deg) {
        assertEquals(deg, Angle.fromDeg(ddeg).toIntDeg());
    }

    @Test
    void toRadiansTest() {
        assertEquals(0f, DEG0.toRad());
        assertEquals(PI / 2, DEG90.toRad());
        assertEquals(-PI, DEG180.toRad());
        assertEquals(-PI / 2, DEG270.toRad());
    }

    @ParameterizedTest
    @ValueSource(floats = {0f, (float) PI / 4, (float) PI / 3, (float) PI / 2, (float) -PI})
    void toRadiansTest1(float radians) {
        assertEquals(radians, Angle.fromRad(radians).toRad());
    }
}