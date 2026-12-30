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

import org.hamcrest.Matcher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mmarini.RandomArgumentsGenerator;
import org.mmarini.Tuple2;

import java.awt.geom.Point2D;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static java.lang.Math.*;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mmarini.Matchers.*;
import static org.mmarini.Matchers.closeTo;
import static org.mmarini.wheelly.TestFunctions.jsonFileArguments;
import static org.mmarini.wheelly.utils.Angle.fromDeg;
import static org.mmarini.wheelly.utils.Geometry.*;
import static org.mmarini.wheelly.utils.Utils.MM;

class GeometryTest {

    public static final long SEED = 1234L;
    public static final int NUM_RANDOM_TEST_CASES = 30;

    static Stream<Arguments> computeFilteredSafePointsDataset() throws IOException {
        return jsonFileArguments("/org/mmarini/wheelly/apis/GeometryTest/computeFilteredSafePoints.yml")
                .addPoint("center")
                .addPoints("vertices")
                .addPoints("expected")
                .parse();
    }

    public static Stream<Arguments> computeInnerVerticesDataset() throws IOException {
        return jsonFileArguments("/org/mmarini/wheelly/apis/GeometryTest/computeInnerVertices.yml")
                .addPoint("center")
                .addPoints("vertices")
                .addPoints("expected")
                .parse();
    }

    public static Stream<Arguments> computeSafePoint1Dataset() throws IOException {
        return jsonFileArguments("/org/mmarini/wheelly/apis/GeometryTest/computeSafePoint1.yml")
                .addPoint("center")
                .addPoints("vertices")
                .addPoint("expected")
                .parse();
    }

    public static Stream<Arguments> computeSafePointDataset() throws IOException {
        return jsonFileArguments("/org/mmarini/wheelly/apis/GeometryTest/computeSafePoint.yml")
                .addPoint("center")
                .addPoints("vertices")
                .addPoint("expected")
                .parse();
    }

    public static Stream<Arguments> dataArcPoints() {
        return RandomArgumentsGenerator.create(SEED)
                .uniform(-2d, -2d, 11)
                .uniform(-2d, -2d, 11)
                .exponential(0.1, 1d, 11)
                .uniform(-180, 179)
                .build(NUM_RANDOM_TEST_CASES);
    }

    /**
     * Returns the dataset for test
     * centre, from, directionDeg, expected list
     */
    public static Stream<Arguments> lineSquareProjectionsDataset() {
        return Stream.of(
                Arguments.arguments(
                        new Point2D.Float(1, 1),
                        new Point2D.Float(0, 0), 0,
                        List.of(
                                new Point2D.Float(0.5f, 0.5f),
                                new Point2D.Float(1.5f, 0.5f),
                                new Point2D.Float(0.5f, 1.5f),
                                new Point2D.Float(1.5f, 1.5f)
                        )
                ),
                Arguments.arguments(
                        new Point2D.Float(1, 1),
                        new Point2D.Float(0, 0), 90,
                        List.of(
                                new Point2D.Float(-0.5f, 0.5f),
                                new Point2D.Float(-1.5f, 0.5f),
                                new Point2D.Float(-0.5f, 1.5f),
                                new Point2D.Float(-1.5f, 1.5f)
                        )
                ),
                Arguments.arguments(
                        new Point2D.Float(1, 1),
                        new Point2D.Float(0, 0), -90,
                        List.of(
                                new Point2D.Float(0.5f, -0.5f),
                                new Point2D.Float(1.5f, -0.5f),
                                new Point2D.Float(0.5f, -1.5f),
                                new Point2D.Float(1.5f, -1.5f)
                        )
                ),
                Arguments.arguments(
                        new Point2D.Float(1, 1),
                        new Point2D.Float(0, 0), -180,
                        List.of(
                                new Point2D.Float(-0.5f, -0.5f),
                                new Point2D.Float(-1.5f, -0.5f),
                                new Point2D.Float(-0.5f, -1.5f),
                                new Point2D.Float(-1.5f, -1.5f)
                        )
                ),
                Arguments.arguments(
                        new Point2D.Float(1, 1),
                        new Point2D.Float(1, 1), 0,
                        List.of(
                                new Point2D.Float(-0.5f, -0.5f),
                                new Point2D.Float(-0.5f, 0.5f),
                                new Point2D.Float(0.5f, 0.5f),
                                new Point2D.Float(0.5f, -0.5f),
                                new Point2D.Float(0, -0.5f),
                                new Point2D.Float(0, 0.5f)
                        )),
                Arguments.arguments(
                        new Point2D.Float(1, 1),
                        new Point2D.Float(1, 1), 30,
                        List.of(
                                new Point2D.Float(0.183f, 0.683f),
                                new Point2D.Float(-0.183f, -0.683f),
                                new Point2D.Float(-0.683f, 0.183f),
                                new Point2D.Float(0.683f, -0.183f),
                                new Point2D.Float(0, 0.577f),
                                new Point2D.Float(0, -0.577f)
                        )
                )
        );
    }

    @Test
    void computeAllSafePoints() {
        // Given ...
        Point2D.Float center = new Point2D.Float(0, 0);
        List<Point2D.Float> vertices = List.of(
                new Point2D.Float(0, 1.5f),
                new Point2D.Float(3, 0),
                new Point2D.Float(0, -1),
                new Point2D.Float(-2, 0)
        );

        // When ...
        List<Tuple2<Point2D.Float, Angle>> result = Geometry.computeAllSafePoints(center, vertices).toList();

        // Then ...
        assertNotNull(result);
        assertThat(result.getFirst().v1(), pointCloseTo(0, 0, 1e-3f));
        assertThat(result.get(1).v1(), pointCloseTo(-1, 0, 1e-3f));
        assertThat(result.get(2).v1(), pointCloseTo(0, 0.5f, 1e-3f));
        assertThat(result.get(3).v1(), pointCloseTo(2, 0, 1e-3f));

        assertThat(result.getFirst().v2().sub(Angle.DEG180).abs().toDeg(), lessThan(1.0f));
        assertThat(result.get(1).v2().sub(Angle.DEG270).abs().toDeg(), lessThan(1.0f));
        assertThat(result.get(2).v2().sub(Angle.DEG0).abs().toDeg(), lessThan(1.0f));
        assertThat(result.get(3).v2().sub(Angle.DEG90).abs().toDeg(), lessThan(1.0f));
    }

    @Test
    void computeCentroid() {
        List<Point2D.Float> vertices = List.of(
                new Point2D.Float(-1, -1),
                new Point2D.Float(-1, 1),
                new Point2D.Float(1, 1),
                new Point2D.Float(2, -1)
        );
        Point2D.Float result = Geometry.computeCentroid(vertices);
        assertThat(result, pointCloseTo(0.25f, 0, 1e-3f));
    }

    @ParameterizedTest
    @MethodSource("computeFilteredSafePointsDataset")
    void computeFilteredSafePoints(Point2D.Float center, List<Point2D.Float> vertices, List<Point2D.Float> expected) {
        // Given ...

        // When ...
        List<Tuple2<Point2D.Float, QVect>> result = Geometry.computeFilteredSafePoints(center, vertices).toList();

        // Then ...
        assertEquals(expected.size(), result.size());
        for (int i = 0; i < expected.size(); i++) {
            assertThat(result.get(i).v1(), pointCloseTo(expected.get(i), 1e-3f));
        }
    }

    @ParameterizedTest
    @MethodSource("computeInnerVerticesDataset")
    void computeInnerVertices(Point2D.Float center, List<Point2D.Float> vertices, List<Point2D.Float> expected) {
        // Given ...

        // When ...
        List<Point2D.Float> result = Geometry.computeInnerVertices(center, vertices).toList();

        // Then ...
        assertEquals(expected.size(), result.size());
        for (int i = 0; i < expected.size(); i++) {
            assertThat(result.get(i), pointCloseTo(expected.get(i), 1e-3f));
        }
    }

    @ParameterizedTest
    @MethodSource("computeSafePointDataset")
    void computeSafePoint(Point2D.Float center,
                          List<Point2D.Float> vertices,
                          Point2D.Float expected) {

        for (Point2D.Float vertex : vertices) {
            assertThat(vertex.distance(center), lessThanOrEqualTo(3.001));
        }

        Point2D.Float result = Geometry.computeSafePoint(center, vertices);

        assertThat(result, pointCloseTo(expected, 1e-3f));
    }

    @ParameterizedTest
    @MethodSource("computeSafePoint1Dataset")
    void computeSafePoint1(Point2D.Float center,
                           List<Point2D.Float> vertices,
                           Point2D.Float expected) {

        for (Point2D.Float vertex : vertices) {
            assertThat(vertex.distance(center), lessThanOrEqualTo(3.001));
        }

        List<Tuple2<Point2D.Float, Angle>> result1 = Geometry.computeAllSafePoints(center, vertices).toList();

        Point2D.Float nearest = result1.getFirst().v1();
        float minDistance = (float) nearest.distance(center);
        vertices.stream().skip(1).forEach(p -> assertThat(p.distance(center), lessThanOrEqualTo(3.001 - minDistance)));

        List<Point2D.Float> result3 = Geometry.computeInnerVertices(center, vertices).toList();
        assertThat(result3, hasSize(10));
    }

    @ParameterizedTest
    @CsvSource({
            // xq,yq, y, alpha, dAlpha, xl, xr
            "1,1, 1, 89,1, 1,inf",
            "1,1, 1, 88,1, 1,1",
            "1,1, 1, -89,1, -inf,1",
            "1,1, 1, -88,1, 1,1",

            "1,1, 2, -89,1, -inf,-27.636",
            "1,1, 2, 89,1, 29.636,inf",
            "1,1, 2, 0,45, 0,2",
            "1,1, 2, -135,1, -inf,inf",
            "1,1, 2, 135,1, -inf,inf",
            "1,1, 2, -180,90, -inf,inf",
            "-1,-1, -2, -91,1, -inf,-29.636",
            "-1,-1, -2, 91,1, 27.636,inf",
            "-1,-1, -2, -180,45, -2,0",
            "-1,-1, -2, -45,1, -inf,inf",
            "-1,-1, -2, 45,1, -inf,inf",
            "-1,-1, -2, -180,90, -inf,inf",

            "0,1, 1, 90,30, 0,inf",
            "0,1, 1, -90,30, -inf,0",
    })
    void horizontalIntersectTest(float xq, float yq, float y, float alpha, float dAlpha, String xl, String xr) {
        float[] result = Geometry.horizontalArcIntersect(new Point2D.Float(xq, yq), y,
                fromDeg(alpha), fromDeg(dAlpha));
        if ("inf".equals(xl)) {
            assertEquals(Float.POSITIVE_INFINITY, result[0]);
        } else if ("-inf".equals(xl)) {
            assertEquals(Float.NEGATIVE_INFINITY, result[0]);
        } else {
            assertThat(result[0], closeTo(Float.parseFloat(xl), 1e-3f));
        }
        if ("inf".equals(xr)) {
            assertEquals(Float.POSITIVE_INFINITY, result[1]);
        } else if ("-inf".equals(xr)) {
            assertEquals(Float.NEGATIVE_INFINITY, result[1]);
        } else {
            assertThat(result[1], closeTo(Float.parseFloat(xr), 1e-3f));
        }
    }

    @ParameterizedTest
    @CsvSource({
            // xq,yq, alpha,dAlpha, xl,xr, y, exists,xn,yn, xf,yf
            "0,1, 90,30, -1,1, 1, true, 0,1, 1,1",
            "0,1, -90,30, -1,1, 1, true, 0,1, -1,1",

            "0,1, 0,30, -1,1, 2, true, 0,2, -0.5f77,2",
            "0,1, 0,60, -1,1, 2, true, 0,2, -1,2",
            "0,1, 60,30, -1,1, 2, true, 0.5f77,2, 1,2",
            "0,1, -60,30, -1,1, 2, true, -0.5f77,2, -1,2",
            "0,1, -135,15, -1,1, 2, false, 0,0, 0,0",
            "0,1, 135,15, -1,1, 2, false, 0,0, 0,0",
            "0,1, -70,10, -1,1, 2, false, 0,0, 0,0",
            "0,1, 70,10, -1,1, 2, false, 0,0, 0,0",

            "0,1, -180,30, -1,1, 0, true, 0,0, -0.5f77,0",
            "0,1, -180,60, -1,1, 0, true, 0,0, -1,0",
            "0,1, 120,30, -1,1, 0, true, 0.5f77,0, 1,0",
            "0,1, -120,30, -1,1, 0, true, -0.5f77,0, -1,0",
            "0,1, -45,15, -1,1, 0, false, 0,0, 0,0",
            "0,1, 45,15, -1,1, 0, false, 0,0, 0,0",
            "0,1, -110,10, -1,1, 0, false, 0,0, 0,0",
            "0,1, 110,10, -1,1, 0, false, 0,0, 0,0",
    })
    void horizontalIntervalTest(float xq, float yq, float alpha, float dAlpha, float xl, float xr, float y, boolean exists, float xn, float yn, float xf, float yf) {
        Tuple2<Point2D.Float, Point2D.Float> result = Geometry.horizontalArcInterval(new Point2D.Float(xq, yq),
                xl, xr, y,
                fromDeg(alpha), fromDeg(dAlpha));
        assertThat(result, exists ?
                tupleOf(
                        pointCloseTo(xn, yn, 1e-3f),
                        pointCloseTo(xf, yf, 1e-3f)
                )
                : nullValue()
        );
    }

    @ParameterizedTest
    @MethodSource("lineSquareProjectionsDataset")
    void lineSquareProjectionsTest(Point2D.Float center, Point2D.Float from, int direction, List<Point2D.Float> expected) {
        // Given a departure point
        // And the square centre
        // And the square size
        float size = 1;

        // When computes squareLineInterval
        List<Point2D.Float> result = Geometry.lineSquareProjections(from,
                fromDeg(direction), center, size);

        // Then the result should match the existence
        Matcher<Point2D.Float>[] matchers = (Matcher<Point2D.Float>[]) expected.stream()
                .map(p -> pointCloseTo(p.x, p.y, 1e-3f))
                .toArray(Matcher<?>[]::new);
        assertThat(result, containsInAnyOrder(matchers));
    }

    @ParameterizedTest
    @CsvSource({
            // xc,yc, directionDeg,  xt,yt, xp,yp
            "0,0, 0, 0,1, 0,1",
            "0,0, 90, 1,0, 0,1",
            "0,0, -90, -1,0, 0,1",
            "0,0, -180, 0,-1, 0,1",

            "0,0, 90, 0,1, -1,0",
            "0,0, 90, 0,-1, 1,0",
            "0,0, 90, -1,0, 0,-1",

            "1,1, 45, 2,2, 0,1.414",
    })
    void projectLineTest(float xc, float yc, int direction, float xt, float yt, float xp, float yp) {
        // Given a centre point and a directionDeg
        Point2D.Float center = new Point2D.Float(xc, yc);
        // And a target point
        Point2D.Float to = new Point2D.Float(xt, yt);

        // When projectLine
        Point2D.Float p = Geometry.projectLine(center, fromDeg(direction), to);

        // Then result should be ...
        assertThat(p, pointCloseTo(xp, yp, 1e-3f));
    }

    @ParameterizedTest
    @CsvSource({
            // xq,yq, xp,yp, alpha,dAlpha, exists, xNearest,yNearest, xFarthest, yFarthest
            "-0.1,0, 0,0, 90,45, true, -0.1,0, 0.5f,-0.5f",
            "0.1,0, 0,0, 90,45, true, 0.1,0, 0.5f,-0.4",
            "0.1,0, 0,0, -90,45, true, 0.1,0, -0.5f,-0.5f",
            "-0.1,0, 0,0, -90,45, true, -0.1,0, -0.5f,-0.4",

            "0,-0.1, 0,0, 0,45, true, 0,-0.1, -0.5f,0.5f",
            "0,0.1, 0,0, 0,45, true, 0,0.1, -0.4,0.5f",
            "0,0.1, 0,0, -180,45, true, 0,0.1, -0.5f,-0.5f",
            "0,-0.1, 0,0, -180,45, true, 0,-0.1, -0.4,-0.5f",

            "-0.5f,0.5f, 0,0, 90,1, true, -0.5f,0.5f, 0.5f,0.483",
            "-1,0, 0,0, 90,1, true, -0.5f,0, 0.5f,-0.026",
            "1,0, 0,0, -90,1, true, 0.5f,0, -0.5f,-0.026",
            "0,-1, 0,0, 0,1, true, 0,-0.5f, -0.026,0.5f",
            "0,1, 0,0, -180,1, true, 0,0.5f, -0.026,-0.5f",
            "-1,-1, 0,0, 45,1, true, -0.5f,-0.5f, 0.5f,0.5f",
            "-1,1, 0,0, 135,1, true, -0.5f,0.5f, 0.5f,-0.5f",
            "1,-1, 0,0, -45,1, true, 0.5f,-0.5f, -0.5f,0.5f",
            "1,1, 0,0, -135,1, true, 0.5f,0.5f, -0.5f,-0.5f",
    })
    void squareIntervalTest(float xq, float yq, float xp, float yp, float alpha, float dAlpha, boolean exists,
                            float xn, float yn, float xf, float yf) {
        float size = 1;
        Tuple2<Point2D.Float, Point2D.Float> result = Geometry.squareArcInterval(
                new Point2D.Float(xp, yp), size,
                new Point2D.Float(xq, yq),
                fromDeg(alpha), fromDeg(dAlpha));
        assertThat(result, exists
                ? tupleOf(
                pointCloseTo(xn, yn, 1e-3f),
                pointCloseTo(xf, yf, 1e-3f))
                : nullValue());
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

    @ParameterizedTest
    @CsvSource({
            // xq,yq, x, alpha, dAlpha, yr, yf
            "1,1, 1, 1,1, 1,inf",
            "1,1, 1, 2,1, 1,1",
            "1,1, 1, -179,1, -inf,1",
            "1,1, 1, -178,1, 1,1",

            "1,1, 2, 1,1, 29.636,inf",
            "1,1, 2, 179,1, -inf,-27.636",
            "1,1, 2, 90,45, 0,2",
            "1,1, 2, -45,1, -inf,inf",
            "1,1, 2, -135,1, -inf,inf",
            "1,1, 2, -90,90, -inf,inf",
            "-1,-1, -2, -1,1, 27.636,inf",
            "-1,-1, -2, -179,1, -inf,-29.636",
            "-1,-1, -2, -90,45, -2,0",
            "-1,-1, -2, 45,1, -inf,inf",
            "-1,-1, -2, 135,1, -inf,inf",
            "-1,-1, -2, 90,90, -inf,inf",

            "1,0, 0, -90,30, -0.5f77,0.5f77",
    })
    void verticalIntersectTest(float xq, float yq, float x, float alpha, float dAlpha, String yr, String yf) {
        float[] result = Geometry.verticalArcIntersect(new Point2D.Float(xq, yq), x,
                fromDeg(alpha), fromDeg(dAlpha));
        if ("inf".equals(yr)) {
            assertEquals(Float.POSITIVE_INFINITY, result[0]);
        } else if ("-inf".equals(yr)) {
            assertEquals(Float.NEGATIVE_INFINITY, result[0]);
        } else {
            assertThat(result[0], closeTo(Float.parseFloat(yr), 1e-3f));
        }
        if ("inf".equals(yf)) {
            assertEquals(Float.POSITIVE_INFINITY, result[1]);
        } else if ("-inf".equals(yf)) {
            assertEquals(Float.NEGATIVE_INFINITY, result[1]);
        } else {
            assertThat(result[1], closeTo(Float.parseFloat(yf), 1e-3f));
        }
    }

    @ParameterizedTest
    @CsvSource({
            // xq,yq, alpha,dAlpha, yr,yf, x, exists,xNearest,yNearest, xFarthest, yFarthest
            "1,0, 0,30, -1,1, 1, true, 1,0, 1,1",
            "1,0, -180,30, -1,1, 1, true, 1,0, 1,-1",

            "1,0, 90,30, -1,1, 2, true, 2,0, 2, -0.5f77",
            "1,0, 90,60, -1,1, 2, true, 2,0, 2,-1",
            "1,0, 150,30, -1,1, 2, true, 2,-0.5f77, 2,-1",
            "1,0, 30,30, -1,1, 2, true, 2,0.5f77, 2,1",
            "1,0, -45,15, -1,1, 2, false, 0,0, 2,0",
            "1,0, -135,15, -1,1, 2, false, 0,0, 2,0",
            "1,0, 20,10, -1,1, 2, false, 0,0, 2,0",
            "1,0, 160,10, -1,1, 2, false, 0,0, 2,0",

            "1,0, -90,30, -1,1, 0, true, 0,0, 0,-0.5f77",
            "1,0, -90,60, -1,1, 0, true, 0,0, 0,-1",
            "1,0, -150,30, -1,1, 0, true, 0,-0.5f77, 0,-1",
            "1,0, -30,30, -1,1, 0, true, 0,0.5f77, 0,1",
            "1,0, 45,15, -1,1, 0, false, 0,0, 2,0",
            "1,0, 135,15, -1,1, 0, false, 0,0, 2,0",
            "1,0, -20,10, -1,1, 0, false, 0,0, 2,0",
            "1,0, -160,10, -1,1, 0, false, 0,0, 2,0",
    })
    void verticalIntervalTest(float xq, float yq, float alpha, float dAlpha, float yr, float yf, float x,
                              boolean exists, float xn, float yn, float xft, float yft) {
        Tuple2<Point2D.Float, Point2D.Float> result = Geometry.verticalArcInterval(
                new Point2D.Float(xq, yq), yr, yf, x,
                fromDeg(alpha), fromDeg(dAlpha));
        assertThat(result, exists
                ? tupleOf(
                pointCloseTo(xn, yn, 1e-3f),
                pointCloseTo(xft, yft, 1e-3f))
                : nullValue());
    }
}