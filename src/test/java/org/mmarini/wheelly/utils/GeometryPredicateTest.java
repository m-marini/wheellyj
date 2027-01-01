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

import static java.lang.Math.*;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mmarini.wheelly.robots.Obstacle.DEFAULT_OBSTACLE_RADIUS;
import static org.mmarini.wheelly.robots.RobotSpec.*;
import static org.mmarini.wheelly.utils.GeometryPredicates.*;
import static org.mmarini.wheelly.utils.Utils.MM;

class GeometryPredicateTest {

    public static final int NUM_RANDOM_TEST_CASES = 30;
    public static final long SEED = 1234L;
    public static final float MAX_RADIAL_DISTANCE = 1.0f;
    // distance between the centre and the sized centre
    static final float SIZED_CENTRE_DISTANCE = DEFAULT_OBSTACLE_RADIUS / (float) sin(toRadians((float) DEFAULT_LIDAR_FOV_DEG / 2));
    /**
     * <pre>
     *  C      B
     *  +---+
     *  |\  |
     *  \ \ |
     *   \ \+ O
     *    \ |
     *     \|
     *      + A
     *
     *  OA = CENTRES_DISTANCE
     *  OC = MAX_RADAR_DISTANCE
     *  ^BOC = DEFAULT_LIFAR_FOV / 2
     *  AC^2 = AB^2 + BC^2
     *  AB = OA + OB
     *  BC = OC sin(alpha)
     *  OB = OC cos(alpha)
     *  BC = OA + OB
     *  AC = sqrt(OA^2 + OC^2 + 2 OA OC cos(alpha))
     * </pre>
     */
    static final float MAX_RADIAL_DISTANCE1 = (float) sqrt(MAX_RADAR_DISTANCE * MAX_RADIAL_DISTANCE
            + SIZED_CENTRE_DISTANCE * SIZED_CENTRE_DISTANCE
            + 2 * SIZED_CENTRE_DISTANCE * MAX_RADAR_DISTANCE * cos((float) DEFAULT_LIDAR_FOV_DEG / 2));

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

    public static Stream<Arguments> dataInFovFalse() {
        return RandomArgumentsGenerator.create(SEED)
                .uniform(-2f, 2f, 10)
                .uniform(-2f, 2f, 10)
                .uniform(-180, 179)
                .uniform(5, 359)
                .uniform(-0.99f, 0.99f)
                .uniform(0.01f, 2f)
                .build(NUM_RANDOM_TEST_CASES);
    }

    public static Stream<Arguments> dataInFovTrue() {
        return RandomArgumentsGenerator.create(SEED)
                .uniform(-2f, 2f, 10)
                .uniform(-2f, 2f, 10)
                .uniform(-180, 179)
                .uniform(5, 359)
                .uniform(-1, 1f)
                .uniform(0f, 2f)
                .build(NUM_RANDOM_TEST_CASES);
    }

    public static Stream<Arguments> dataInFovWithMarginFalse() {
        return RandomArgumentsGenerator.create(SEED)
                .uniform(-2f, 2f, 10)
                .uniform(-2f, 2f, 10)
                .uniform(-180, 179)
                .uniform(5, 355)
                .uniform(0.01f, 0.5f)
                .uniform(0.001f, 1f)
                .uniform(0.01f, 2f)
                .build(NUM_RANDOM_TEST_CASES);
    }

    public static Stream<Arguments> dataInFovWithMarginTrue() {
        return RandomArgumentsGenerator.create(SEED)
                .uniform(-2f, 2f, 10)
                .uniform(-2f, 2f, 10)
                .uniform(-180, 179)
                .uniform(5, 359)
                .uniform(0.01f, 0.5f)
                .uniform(-1, 1f)
                .uniform(0f, 2f)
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

    public static Stream<Arguments> dataRadialBehind() {
        return RandomArgumentsGenerator.create(SEED)
                .uniform(-1.0f, 1.0f, 17) // x
                .uniform(-1.0f, 1.0f, 17) // y
                .uniform(0, 359) // dirDeg
                .uniform(90, 270) // ptDir
                .exponential(0.08f, MAX_RADIAL_DISTANCE1 * 2, 17) // ptDist
                .build(100);
    }

    public static Stream<Arguments> dataRadialFar() {
        return RandomArgumentsGenerator.create(SEED)
                .uniform(-1.0f, 1.0f, 17) // x
                .uniform(-1.0f, 1.0f, 17) // y
                .uniform(0, 359) // dirDeg
                .uniform(0, 359) // ptDir
                .exponential(MAX_RADIAL_DISTANCE1 + 1 * MM, 3.0f, 17) // ptDist
                .build(100);
    }

    public static Stream<Arguments> dataRadialInner() {
        return RandomArgumentsGenerator.create(SEED)
                .uniform(-1.0f, 1.0f, 17) // x
                .uniform(-1.0f, 1.0f, 17) // y
                .uniform(0, 359) // dirDeg
                .uniform(-DEFAULT_LIDAR_FOV_DEG / 2 + 1, DEFAULT_LIDAR_FOV_DEG / 2 - 1) // ptDir
                .exponential(ROBOT_RADIUS, MAX_RADAR_DISTANCE - 10 * MM, 17) // ptDist
                .build(100);
    }

    /**
     * Generates randomised test arguments for points located within the inner blind-spot radius
     * (closer than {@code DEFAULT_OBSTACLE_RADIUS}) of the annular sector.
     * <p>
     * Produces {@value #NUM_RANDOM_TEST_CASES} test cases with uniformly distributed centre
     * coordinates {@code (x, y)}, sector orientation {@code dirDeg}, relative target angle
     * {@code ptDir}, and radial distance {@code ptDist} within
     * {@code [0.08f, DEFAULT_OBSTACLE_RADIUS - MM]}.
     * </p>
     *
     * @return a {@link Stream} of JUnit {@link Arguments} for parameterised testing
     */
    public static Stream<Arguments> dataRadialNear() {
        return RandomArgumentsGenerator.create(SEED)
                .uniform(-1.0f, 1.0f, 17) // x
                .uniform(-1.0f, 1.0f, 17) // y
                .uniform(0, 359) // dirDeg
                .uniform(0, 359) // ptDir
                .uniform(0.08f, DEFAULT_OBSTACLE_RADIUS - MM, 17) // ptDist
                .build(NUM_RANDOM_TEST_CASES);
    }

    @ParameterizedTest(name = "[{index}] O({0},{1}) R{2}, P {3} DEG, D {4} m")
    @MethodSource("dataRadialInner")
    void testInAnnularSector(float x, float y, int dirDeg, int ptDir, float ptDist) {
        Point2D.Float centre = new Point2D.Float(x, y);
        Angle dir = Angle.fromDeg(dirDeg);
        Predicate<Point2D.Float> exp = inAnnularSector(centre,
                dir, Angle.fromDeg(DEFAULT_LIDAR_FOV_DEG),
                DEFAULT_OBSTACLE_RADIUS, ROBOT_RADIUS, MAX_RADAR_DISTANCE);
        // sized centre
        Point2D.Float p0 = dir.opposite().at(centre, SIZED_CENTRE_DISTANCE);
        // target point
        Point2D.Float p = dir.add(Angle.fromDeg(ptDir)).at(p0, ptDist + SIZED_CENTRE_DISTANCE);
        assertTrue(exp.test(p));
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
    @MethodSource("dataInFovFalse")
    void testInFovFalse(float x0, float y0, int dirDeg, int fovDeg, float targetDirRange, float targetDistance) {
        Point2D.Float centre = new Point2D.Float(x0, y0);
        Angle direction = Angle.fromDeg(dirDeg);
        Angle fov = Angle.fromDeg(fovDeg);
        Angle da = Angle.fromDeg(180 - (180f - fovDeg / 2f) * targetDirRange);
        Angle targetDir = direction.add(da);
        Point2D.Float target = targetDir.at(centre, targetDistance);

        Predicate<Point2D.Float> pred = inFov(centre, direction, fov);

        boolean result = pred.test(target);

        assertFalse(result);
    }

    @ParameterizedTest
    @CsvSource({
            "0,0, 0, 10, 0, 0",
            "0,0, 0, 10, 0, 2.0",
            "0,0, 0, 10, 1, 2.0",
    })
    @MethodSource("dataInFovTrue")
    void testInFovTrue(float x0, float y0, int dirDeg, int fovDeg, float targetDirRange, float targetDistance) {
        Point2D.Float centre = new Point2D.Float(x0, y0);
        Angle direction = Angle.fromDeg(dirDeg);
        Angle fov = Angle.fromDeg(fovDeg);
        Angle da = Angle.fromDeg(fovDeg * targetDirRange / 2);
        Angle targetDir = direction.add(da);
        Point2D.Float target = targetDir.at(centre, targetDistance);

        Predicate<Point2D.Float> pred = inFov(centre, direction, fov);

        boolean result = pred.test(target);

        assertTrue(result);
    }

    @ParameterizedTest
    @MethodSource("dataInFovWithMarginFalse")
    void testInFovWithMarginFalse(float x0, float y0, int dirDeg, int fovDeg, float margin, float targetDirRange, float targetDistance) {
        Point2D.Float centre = new Point2D.Float(x0, y0);
        Angle direction = Angle.fromDeg(dirDeg);
        Angle fov = Angle.fromDeg(fovDeg);
        float marginCenterDistance = abs(margin / fov.div(2).sin());
        Point2D.Float marginCentre = direction.opposite().at(centre, marginCenterDistance);

        float daDeg = (360 - fovDeg) * targetDirRange + fovDeg / 2f;
        Angle da = Angle.fromDeg(daDeg);
        Angle targetDir = direction.add(da);
        Point2D.Float target = targetDir.at(marginCentre, targetDistance);

        Predicate<Point2D.Float> pred = inFov(centre, direction, fov, margin);

        boolean result = pred.test(target);

        assertFalse(result);
    }

    @ParameterizedTest
    @CsvSource({
            "0,0,0, 60, 0.2, 0, 2",
            "0,0,0, 300, 0.2, 0, 2"
    })
    @MethodSource("dataInFovWithMarginTrue")
    void testInFovWithMarginTrue(float x0, float y0, int dirDeg, int fovDeg, float margin, float targetDirRange, float targetDistance) {
        Point2D.Float centre = new Point2D.Float(x0, y0);
        Angle direction = Angle.fromDeg(dirDeg);
        Angle fov = Angle.fromDeg(fovDeg);
        float marginCenterDistance = abs(margin / fov.div(2).sin());
        Point2D.Float marginCentre = direction.opposite().at(centre, marginCenterDistance);

        Angle da = Angle.fromDeg(fovDeg * targetDirRange / 2);
        Angle targetDir = direction.add(da);
        Point2D.Float target = targetDir.at(marginCentre, targetDistance);

        Predicate<Point2D.Float> pred = inFov(centre, direction, fov, margin);

        boolean result = pred.test(target);

        assertTrue(result);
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

    @ParameterizedTest()
//    @ParameterizedTest(name = "[{index}] O({0},{1}) R{2} P{3},D{4}")
    @CsvSource({
            "0,-0.375, 336, 349, 0.039"
    })
    @MethodSource({
            "dataRadialNear",
            "dataRadialFar",
            "dataRadialBehind",
    })
    void testRadialOuter(float x, float y, int dirDeg, int ptDir, float ptDist) {
        // Given an annular sector centred at (x, y) oriented along dirDeg, and a target point p outside the sector
        Point2D.Float centre = new Point2D.Float(x, y);
        Angle dir = Angle.fromDeg(dirDeg);
        Predicate<Point2D.Float> exp = inAnnularSector(centre,
                dir, Angle.fromDeg(DEFAULT_LIDAR_FOV_DEG),
                DEFAULT_OBSTACLE_RADIUS,
                DEFAULT_OBSTACLE_RADIUS, MAX_RADAR_DISTANCE);
        // target point
        Point2D.Float p = dir.add(Angle.fromDeg(ptDir)).at(centre, ptDist);

        // When testing whether the target point lies within the annular sector
        boolean actual = exp.test(p);

        // Then the predicate returns false
        assertFalse(actual);
    }
}