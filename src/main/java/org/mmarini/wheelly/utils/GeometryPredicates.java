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

import java.awt.geom.Point2D;
import java.util.function.Predicate;

public interface GeometryPredicates {
    static Predicate<Point2D.Float> box(Point2D.Float centre, float width, float height) {
        return box(centre.x - width / 2, centre.x + width / 2, centre.y - height / 2, centre.y + height / 2);
    }

    static Predicate<Point2D.Float> box(float xLeft, float xRight, float yBottom, float yUpper) {
        return p ->
                p.x >= xLeft
                        && p.x < xRight
                        && p.y >= yBottom
                        && p.y < yUpper;
    }

    static Predicate<Point2D.Float> circle(Point2D.Float centre, float radius) {
        return circle(centre.x, centre.y, radius);
    }

    static Predicate<Point2D.Float> circle(float x0, float y0, float radius) {
        float rSq = radius * radius;
        return p -> {
            float dx = p.x - x0;
            float dy = p.y - y0;
            float sq = dx * dx + dy * dy;
            return sq <= rSq;
        };
    }

    /**
     * Creates a {@link GeometryPredicates} defining a closed half-plane bounded by the line
     * {@code ax + by + c = 0}.
     * <p>
     * The predicate evaluates to {@code true} for any point {@code (x, y)} satisfying
     * {@code a * x + b * y + c >= 0}.
     *
     * @param a the x-coefficient of the boundary line equation
     * @param b the y-coefficient of the boundary line equation
     * @param c the constant term of the boundary line equation
     * @return a {@link GeometryPredicates} returning {@code true} for points lying within the closed half-plane
     */
    static Predicate<Point2D.Float> halfPlane(float a, float b, float c) {
        return p ->
                a * p.x + b * p.y + c >= 0;
    }

    /**
     * Creates a {@link GeometryPredicates} defining a closed half-plane passing through
     * a given point with an outward normal oriented at the specified clockwise angle from the positive y-axis.
     * <p>
     * The predicate evaluates to {@code true} for points lying on the boundary line or
     * in the half-plane towards which {@code normalAngle} points.
     *
     * @param point       a {@link Point2D.Float} lying on the boundary line
     * @param normalAngle the clockwise {@link Angle} from the positive y-axis pointing into the accepted half-plane
     * @return a {@link GeometryPredicates} representing the defined closed half-plane
     */
    static Predicate<Point2D.Float> halfPlane(Point2D.Float point, Angle normalAngle) {
        return halfPlane(point.x, point.y, normalAngle);
    }

    /**
     * Creates a {@link GeometryPredicates} defining a closed half-plane passing through
     * the specified coordinates with an outward normal oriented at the given clockwise angle from the positive y-axis.
     * <p>
     * The predicate evaluates to {@code true} for points lying on the boundary line or
     * in the half-plane towards which {@code normalAngle} points.
     *
     * @param x           the x-coordinate of a point lying on the boundary line
     * @param y           the y-coordinate of a point lying on the boundary line
     * @param normalAngle the clockwise {@link Angle} from the positive y-axis pointing into the accepted half-plane
     * @return a {@link GeometryPredicates} representing the defined closed half-plane
     */
    static Predicate<Point2D.Float> halfPlane(float x, float y, Angle normalAngle) {
        float a = (float) normalAngle.sin();
        float b = (float) normalAngle.cos();
        float c = -(a * x + b * y);
        return halfPlane(a, b, c);
    }

    static Predicate<Point2D.Float> polygone(float thickness, Point2D.Float... vertices) {
        if (vertices.length == 0) {
            return null;
        }
        Point2D.Float init = vertices[0];
        if (vertices.length == 1) {
            return circle(init, thickness / 2);
        }
        Point2D.Float from = vertices[1];
        Predicate<Point2D.Float> result = roundSegment(init, from, thickness);
        if (vertices.length == 2) {
            return result;
        }
        for (int i = 2; i < vertices.length; i++) {
            Point2D.Float to = vertices[i];
            result = result.or(segment(from, to, thickness));
            from = to;
        }
        return result.or(roundSegment(from, init, thickness));
    }

    static Predicate<Point2D.Float> roundBox(float leftX, float bottomY, float width, float height, float thickness) {
        Point2D.Float p0 = new Point2D.Float(leftX, bottomY);
        Point2D.Float p1 = new Point2D.Float(leftX + width, bottomY);
        Point2D.Float p2 = new Point2D.Float(leftX + width, bottomY + height);
        Point2D.Float p3 = new Point2D.Float(leftX, bottomY + height);

        return polygone(thickness, p0, p1, p2, p3);
    }

    static Predicate<Point2D.Float> roundLine(float thickness, Point2D.Float... vertices) {
        if (vertices.length == 0) {
            return null;
        }
        Point2D.Float init = vertices[0];
        if (vertices.length == 1) {
            return circle(init, thickness / 2);
        }
        Point2D.Float from = vertices[1];
        Predicate<Point2D.Float> result = roundSegment(init, from, thickness);
        if (vertices.length == 2) {
            return result;
        }
        for (int i = 2; i < vertices.length; i++) {
            Point2D.Float to = vertices[i];
            result = result.or(segment(from, to, thickness));
            from = to;
        }
        return result;
    }

    static Predicate<Point2D.Float> roundSegment(Point2D.Float from, Point2D.Float to, float thickness) {
        return circle(from, thickness / 2)
                .or(circle(to, thickness / 2))
                .or(segment(from, to, thickness));
    }

    static Predicate<Point2D.Float> segment(Point2D.Float from, Point2D.Float to, float thickness) {
        Angle angle0 = Angle.direction(from, to);
        Angle angle90 = angle0.add(Angle.DEG90);
        Angle angle180 = angle0.opposite();
        Angle angle270 = angle0.add(Angle.DEG270);
        Point2D.Float p90 = angle270.at(from, thickness / 2);
        Point2D.Float p270 = angle90.at(from, thickness / 2);
        return halfPlane(from, angle0)
                .and(halfPlane(to, angle180))
                .and(halfPlane(p90, angle90))
                .and(halfPlane(p270, angle270));
    }
}
