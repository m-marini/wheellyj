/*
 * Copyright (c) 2023-2026 Marco Marini, marco.marini@mmarini.org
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

import org.mmarini.Tuple2;
import org.mmarini.Utils;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static java.lang.Math.*;
import static org.mmarini.wheelly.utils.Angle.*;

/**
 * Utilities geometry functions
 */
public interface Geometry {

    float HALF_MM = 500e-6f;
    Angle HALF_DEG_COMPLEX = Angle.fromDeg(0.5f);
    float BROAD_ANGLE = (float) toRadians(89.5f);

    /**
     * Returns all the safe points from the vertices with the direction from the nearest point
     * Each safe point is located at same direction of vertex from the centre and at a distance from vertex equals
     * to the distance of the nearest vertices from centre
     *
     * @param center   the centre
     * @param vertices the vertices
     */
    static Stream<Tuple2<Point2D.Float, Angle>> computeAllSafePoints(Point2D.Float center, List<Point2D.Float> vertices) {
        // Finds nearest
        int nearestIndex = Utils.zipWithIndex(vertices)
                .min(Comparator.comparingDouble(t -> center.distanceSq(t.v2())))
                .map(Tuple2::v1)
                .orElse(-1);

        // Computes directions and safe locations
        float distance = (float) vertices.get(nearestIndex).distance(center);
        float x0 = center.x;
        float y0 = center.y;
        int n = vertices.size();
        return IntStream.range(0, n)
                .map(i -> (i + nearestIndex) % n)
                .mapToObj(i -> {
                    Point2D.Float point = vertices.get(i);
                    Angle direction = direction(center, point);
                    if (i == nearestIndex) {
                        return Tuple2.of(center, direction);
                    } else {
                        float xb = point.x;
                        float yb = point.y;
                        float distance2 = (float) center.distance(point);
                        float distance1 = distance2 - distance;
                        float x1 = (xb - x0) * distance1 / distance2 + x0;
                        float y1 = (yb - y0) * distance1 / distance2 + y0;
                        return Tuple2.of(new Point2D.Float(x1, y1),
                                direction);
                    }
                });
    }

    /**
     * Returns the centroid
     *
     * @param vertices the vertices
     */
    static Point2D.Float computeCentroid(List<Point2D.Float> vertices) {
        float x = 0;
        float y = 0;
        for (Point2D.Float vertex : vertices) {
            x += vertex.x;
            y += vertex.y;
        }
        int n = vertices.size();
        return new Point2D.Float(x / n, y / n);
    }

    /**
     * Returns the filtered safe points and half planes from the vertices
     * Each safe point is located at same direction of vertex from the centre and at a distance from vertex equals
     * to the distance of the nearest vertices from centre
     * and must be contained in all the half planes passing from the safe points and directed orthogonally the
     * direction from centre
     *
     * @param center   the centre
     * @param vertices the vertices
     */
    static Stream<Tuple2<Point2D.Float, QVect>> computeFilteredSafePoints(Point2D.Float center, List<Point2D.Float> vertices) {
        List<Tuple2<Point2D.Float, Angle>> safePointsDirections = computeAllSafePoints(center, vertices).toList();
        List<Tuple2<Point2D.Float, QVect>> safePoints = safePointsDirections.stream().map(t -> {
                    QVect ineq = QVect.line(t.v1(), t.v2().add(DEG90));
                    return t.v2(ineq);
                })
                .toList();
        Predicate<QVect> exp = safePoints.stream()
                .<Predicate<QVect>>map(t ->
                        x ->
                                t.v2().mmult(x) >= 0)
                .reduce(Predicate::and)
                .orElse(null);
        return Utils.zipWithIndex(safePoints)
                .filter(p -> p.v1() == 0 || exp.test(QVect.from(p.v2().v1())))
                .map(Tuple2::v2);
    }

    /**
     * Returns the vertices of inner polygon
     *
     * @param center   the centre
     * @param vertices the vertices
     */
    static Stream<Point2D.Float> computeInnerVertices(Point2D.Float center, List<Point2D.Float> vertices) {
        List<Tuple2<Point2D.Float, Angle>> safePointsDirections = computeAllSafePoints(center, vertices).toList();
        List<Tuple2<Point2D.Float, QVect>> safePoints = safePointsDirections.stream().map(t -> {
                    QVect ineq = QVect.line(t.v1(), t.v2().add(DEG90));
                    return t.v2(ineq);
                })
                .toList();
        Predicate<QVect> exp = safePoints.stream()
                .<Predicate<QVect>>map(t ->
                        x ->
                                t.v2().mmult(x) >= -1e-4)
                .reduce(Predicate::and)
                .orElse(null);
        int n = safePoints.size();
        Stream.Builder<Point2D.Float> pts = Stream.builder();
        int i = 0;
        QVect linei = safePoints.getFirst().v2();
        do {
            int j = i + 1;
            do {
                int jj = j % n;
                QVect linej = safePoints.get(jj).v2();
                Point2D.Float p = linei.intersect(linej);
                if (p != null && exp.test(QVect.from(p))) {
                    // Add points
                    pts.add(p);
                    i = j;
                    linei = linej;
                    break;
                }
                j++;
            } while (j <= n);
            if (j > n) {
                // ??
                break;
            }
        } while (i < n);
        return pts.build().distinct();
    }

    /**
     * Returns the safe point location
     *
     * @param center   the centre
     * @param vertices the vertices
     */
    static Point2D.Float computeSafePoint(Point2D.Float center, List<Point2D.Float> vertices) {
        return computeCentroid(computeInnerVertices(center, vertices).toList());
    }

    /**
     * Generates angles across a symmetric angular arc centred on a given direction,
     * passing each resulting {@link Angle} to the specified consumer.
     * <p>
     * The arc spans the closed interval {@code [direction - size / 2, direction + size / 2]}
     * in increments of {@code step}, with the extreme endpoints clamped to the exact arc boundaries.
     * </p>
     *
     * @param direction the central direction angle in radians
     * @param size      the total angular span of the arc in radians
     * @param step      the angular step size in radians
     * @param consumer  the {@link Consumer} accepting each generated {@link Angle}
     * @throws NullPointerException if {@code consumer} is null
     */
    static void forEachArcAngles(float direction, float size, float step, Consumer<Angle> consumer) {
        float halfSize = size / 2;
        float min = direction - halfSize;
        float max = direction + halfSize;
        int n = (int) ceil(halfSize / step);
        for (int i = -n; i <= n; i++) {
            float clamp = clamp(i * step + direction, min, max);
            Angle angle = fromRad(clamp);
            consumer.accept(angle);
        }
    }

    /**
     * Generates points along a circular arc centred on a given location and direction,
     * passing each resulting {@link Point2D} to the specified consumer.
     * <p>
     * The angular step size is derived from the desired linear arc length resolution
     * ({@code arcSize / radius}). The arc spans the closed angular interval
     * {@code [centerAngle - size / 2, centerAngle + size / 2]} at distance {@code radius}
     * from {@code center}.
     * </p>
     *
     * @param centre      the centre of the circle in world coordinates
     * @param radius      the radius of the circular arc
     * @param centreAngle the central heading {@link Angle} of the arc
     * @param size        the total angular span of the arc in radians
     * @param arcSize     the linear step length along the arc perimeter
     * @param consumer    the {@link Consumer} accepting each generated {@link Point2D} along the arc
     * @throws NullPointerException if {@code center}, {@code centerAngle}, or {@code consumer} is null
     */
    static void forEachArcPoints(Point2D.Float centre, float radius, Angle centreAngle, float size, float arcSize,
                                 Consumer<Point2D.Float> consumer) {
        forEachArcAngles((float) centreAngle.toRad(), size, arcSize / radius, a ->
                consumer.accept(a.at(centre, radius)));
    }

    /**
     * Iterates over a discrete set of points covering a circular sector and applies the given
     * action to each point.
     * <p>
     * The sampling begins at {@code centre} and expands outward along concentric arcs up to
     * {@code radius}, using a radial increment of {@code step} (clamped to {@code radius} on the
     * outermost arc). Along each arc of radius {@code r}, points are sampled across the angular
     * span {@code size} centred on {@code centreAngle}, with an angular step of {@code step / r}
     * to maintain an approximately uniform arc-length spacing.
     *
     * @param centre      the central vertex of the circular sector
     * @param radius      the outer radius of the sector
     * @param centreAngle the central angle bisecting the sector
     * @param size        the total angular width of the sector, in radians
     * @param step        the target linear distance between consecutive sampled points (both radially and along each arc)
     * @param consumer    the operation to be performed on each sampled {@link Point2D}
     */
    static void forEachSectorPoints(Point2D.Float centre, float radius, Angle centreAngle, float size, float step,
                                    Consumer<Point2D.Float> consumer) {
        consumer.accept(centre);
        int n = (int) ceil(radius / step);
        for (int i = 1; i <= n; i++) {
            float r = min(i * step, radius);
            forEachArcAngles((float) centreAngle.toRad(), size, step / r, a ->
                    consumer.accept(a.at(centre, r)));
        }
    }

    /**
     * Returns the farthest point from the give point or null if none
     *
     * @param q   the reference point
     * @param pts the points list (can be null)
     */
    static Point2D.Float getFarthest(Point2D.Float q, Tuple2<Point2D.Float, Point2D.Float>... pts) {
        float distance2 = Float.NEGATIVE_INFINITY;
        Point2D.Float farthest = null;
        for (Tuple2<Point2D.Float, Point2D.Float> pt : pts) {
            if (pt != null) {
                Point2D.Float p = pt.v2();
                float d2 = (float) q.distanceSq(p);
                if (d2 > distance2) {
                    farthest = p;
                    distance2 = d2;
                }
            }
        }
        return farthest;
    }

    /**
     * Returns the nearest point from the give point or null if none
     *
     * @param q   the reference point
     * @param pts the points list (can be null)
     */
    static Point2D.Float getNearest(Point2D.Float q, Tuple2<Point2D.Float, Point2D.Float>... pts) {
        float distance2 = Float.POSITIVE_INFINITY;
        Point2D.Float nearest = null;
        for (Tuple2<Point2D.Float, Point2D.Float> pt : pts) {
            if (pt != null) {
                Point2D.Float p = pt.v1();
                float d2 = (float) q.distanceSq(p);
                if (d2 < distance2) {
                    nearest = p;
                    distance2 = d2;
                }
            }
        }
        return nearest;
    }

    /**
     * Returns the intersection [xLeft, xRight] of the line y = y_0 and the directed lines from Q
     * to the directions' alpha +- dAlpha
     *
     * @param q      the point Q
     * @param y      the horizontal line ordinate
     * @param alpha  the direction from Q
     * @param dAlpha the size of direction interval
     */
    static float[] horizontalArcIntersect(Point2D.Float q, float y, Angle alpha, Angle dAlpha) {
        float xq = q.x;
        float yq = q.y;
        if (abs(y - yq) <= HALF_MM) {
            // y ~= yq
            Angle dar = DEG90.sub(alpha).abs();
            if (!dar.sub(dAlpha).sub(HALF_DEG_COMPLEX).positive()) {
                return new float[]{xq, Float.POSITIVE_INFINITY};
            }
            Angle dal = DEG270.sub(alpha).abs();
            if (!dal.sub(dAlpha).sub(HALF_DEG_COMPLEX).positive()) {
                return new float[]{Float.NEGATIVE_INFINITY, xq};
            }
            return new float[]{xq, xq};
        }
        Angle al = alpha.sub(dAlpha);
        Angle ar = alpha.add(dAlpha);
        float v = (y - yq) * al.tan() + xq;
        float v1 = (y - yq) * ar.tan() + xq;
        float xl;
        float xr;
        if (y > yq) {
            // front intersection
            xl = al.isFront(BROAD_ANGLE)
                    ? v
                    : Float.NEGATIVE_INFINITY;
            xr = ar.isFront(BROAD_ANGLE)
                    ? v1
                    : Float.POSITIVE_INFINITY;
        } else {
            xl = !ar.isRear(BROAD_ANGLE)
                    ? Float.NEGATIVE_INFINITY
                    : v1;
            xr = !al.isRear(BROAD_ANGLE)
                    ? Float.POSITIVE_INFINITY
                    : v;
        }
        return new float[]{xl, xr};
    }

    /**
     * Returns the nearest and farthest points of segment (xl,y) (xr,y) from Q in the direction range of alpha +- dAlpha
     *
     * @param q      the Q point
     * @param xl     the left abscissa of segment
     * @param xr     the right abscissa of segment
     * @param y      the ordinate of segment
     * @param alpha  the direction from point Q
     * @param dAlpha the direction range
     */
    static Tuple2<Point2D.Float, Point2D.Float> horizontalArcInterval(Point2D.Float q, float xl, float xr, float y, Angle alpha, Angle dAlpha) {
        float[] x0 = horizontalArcIntersect(q, y, alpha, dAlpha);
        if (x0[0] == Float.NEGATIVE_INFINITY && x0[1] == Float.POSITIVE_INFINITY) {
            return null;
        }
        float x1l = max(xl, x0[0]);
        float x1r = min(xr, x0[1]);
        if (x1l > x1r) {
            return null;
        }
        float xm = (x1l + x1r) / 2;
        float xq = q.x;
        Point2D.Float nearest = xq <= x1l
                ? new Point2D.Float(x1l, y)
                : xq <= x1r
                ? new Point2D.Float(xq, y)
                : new Point2D.Float(x1r, y);
        Point2D.Float farthest = xq < xm
                ? new Point2D.Float(x1r, y)
                : new Point2D.Float(x1l, y);
        return Tuple2.of(nearest, farthest);
    }

    /**
     * Returns the  vertex's projections and intersection points of the square and line from given point
     * in the given direction
     *
     * @param from      the point (m)
     * @param direction the direction
     * @param center    the square centre (m)
     * @param size      the square size (m)
     */
    static List<Point2D.Float> lineSquareProjections(Point2D.Float from, Angle direction, Point2D.Float center, float size) {
        float xl = center.x - size / 2;
        float xr = center.x + size / 2;
        float yr = center.y - size / 2;
        float yf = center.y + size / 2;

        List<Point2D.Float> vertices = List.of(
                new Point2D.Float(xl, yr),
                new Point2D.Float(xl, yf),
                new Point2D.Float(xr, yf),
                new Point2D.Float(xr, yr)
        );

        List<Point2D.Float> projections = vertices.stream()
                .map(p -> projectLine(from, direction, p))
                .toList();
        Point2D.Float p0 = projections.get(0);
        Point2D.Float p1 = projections.get(1);
        Point2D.Float p2 = projections.get(2);
        Point2D.Float p3 = projections.get(3);

        List<Point2D.Float> intersections = Stream.of(
                        Tuple2.of(p0, p1),
                        Tuple2.of(p1, p2),
                        Tuple2.of(p2, p3),
                        Tuple2.of(p3, p0)
                ).filter(t -> signum(t.v1().getX()) != signum(t.v2().getX()))
                .map(t -> {
                    float xp0 = t.v1().x;
                    float yp0 = t.v1().y;
                    float xp1 = t.v2().x;
                    float yp1 = t.v2().y;
                    float y = (xp1 * yp0 - xp0 * yp1) / (xp1 - xp0);
                    return new Point2D.Float(0, y);
                })
                .toList();
        List<Point2D.Float> result = new ArrayList<>(projections);
        result.addAll(intersections);
        return result;
    }

    /**
     * Returns the projection of line from - to in the give direction
     * abscissa = distance from direction (cross product, positive = to at right of direction)
     * ordinate = distance from projection (scalar product)
     *
     * @param center    the centre point
     * @param direction the direction
     * @param to        the give point
     */
    static Point2D.Float projectLine(Point2D.Float center, Angle direction, Point2D.Float to) {
        float x0 = center.x;
        float y0 = center.y;
        float x1 = to.x;
        float y1 = to.y;
        float dx = x1 - x0;
        float dy = y1 - y0;
        float sa = direction.sin();
        float ca = direction.cos();
        float y = dx * sa + dy * ca;
        float x = dx * ca - dy * sa;
        return new Point2D.Float(x, y);
    }

    /**
     * Returns the nearest and farthest points of square from Q and in the direction range of alpha +- dAlpha
     *
     * @param p      square centre
     * @param size   the size of square l
     * @param q      the point Q
     * @param alpha  the direction from point Q
     * @param dAlpha the direction range from point Q
     */
    static Tuple2<Point2D.Float, Point2D.Float> squareArcInterval(Point2D.Float p, float size, Point2D.Float q, Angle alpha, Angle dAlpha) {
        float xp = p.x;
        float yp = p.y;
        float xq = q.x;
        float yq = q.y;
        float xl = xp - size / 2; // square left x
        float xr = xp + size / 2; // square right x
        float yr = yp - size / 2; // square rear y
        float yf = yp + size / 2; // square front y
        Tuple2<Point2D.Float, Point2D.Float> svl = verticalArcInterval(q, yr, yf, xl, alpha, dAlpha);
        Tuple2<Point2D.Float, Point2D.Float> svr = verticalArcInterval(q, yr, yf, xr, alpha, dAlpha);
        Tuple2<Point2D.Float, Point2D.Float> shr = horizontalArcInterval(q, xl, xr, yr, alpha, dAlpha);
        Tuple2<Point2D.Float, Point2D.Float> shf = horizontalArcInterval(q, xl, xr, yf, alpha, dAlpha);

        Point2D.Float nearest = (xq >= xl && xq <= xr && yq >= yr && yq <= yf)
                ? q
                : getNearest(q, svl, svr, shr, shf);
        Point2D.Float farthest = getFarthest(q, svl, svr, shr, shf);

        return farthest != null && nearest != null
                ? Tuple2.of(nearest, farthest)
                : null;
    }

    /**
     * Returns the intersection [yRear, yFront] of the line x = x_0 and the directed lines from Q
     * to the directions' alpha +- dAlpha
     *
     * @param q      the point Q
     * @param x      the horizontal line abscissa
     * @param alpha  the direction from Q
     * @param dAlpha the size of direction interval (RAD)
     */
    static float[] verticalArcIntersect(Point2D.Float q, float x, Angle alpha, Angle dAlpha) {
        float xq = q.x;
        float yq = q.y;
        if (abs(x - xq) < HALF_MM) {
            Angle dar = alpha.abs();
            if (!dar.sub(dAlpha).sub(HALF_DEG_COMPLEX).positive()) {
                return new float[]{yq, Float.POSITIVE_INFINITY};
            }
            Angle dal = alpha.opposite().abs();
            if (!dal.sub(dAlpha).sub(HALF_DEG_COMPLEX).positive()) {
                return new float[]{Float.NEGATIVE_INFINITY, yq};
            }
            return new float[]{yq, yq};
        }
        Angle al = alpha.sub(dAlpha);
        Angle ar = alpha.add(dAlpha);
        float yr;
        float yf;
        float v = (x - xq) * DEG90.sub(ar).tan() + yq;
        float v1 = (x - xq) * DEG90.sub(al).tan() + yq;
        if (x > xq) {
            yr = !ar.isRight(BROAD_ANGLE)
                    ? Float.NEGATIVE_INFINITY
                    : v;
            yf = !al.isRight(BROAD_ANGLE)
                    ? Float.POSITIVE_INFINITY
                    : v1;
        } else {
            yr = al.isLeft(BROAD_ANGLE) && al.cos() > -1
                    ? v1
                    : Float.NEGATIVE_INFINITY;
            yf = ar.isLeft(BROAD_ANGLE) && ar.cos() > -1
                    ? v
                    : Float.POSITIVE_INFINITY;
        }
        return new float[]{yr, yf};
    }

    /**
     * Returns the nearest and farthest points of segment (x,yr) (x,yf) from Q in the direction range of alpha +- dAlpha
     *
     * @param q      the Q point
     * @param yr     the rear ordinate of segment
     * @param yf     the front ordinate of segment
     * @param x      the abscissa of segment
     * @param alpha  the direction from point Q
     * @param dAlpha the direction range
     */
    static Tuple2<Point2D.Float, Point2D.Float> verticalArcInterval(Point2D.Float q, float yr, float yf, float x, Angle alpha, Angle dAlpha) {
        float[] y0 = verticalArcIntersect(q, x, alpha, dAlpha);
        if (y0[0] == Float.NEGATIVE_INFINITY && y0[1] == Float.POSITIVE_INFINITY) {
            return null;
        }
        float y1r = max(yr, y0[0]);
        float y1f = min(yf, y0[1]);
        if (y1r > y1f) {
            return null;
        }
        float ym = (y1r + y1f) / 2;
        float yq = q.y;
        Point2D.Float nearest = yq <= y1r
                ? new Point2D.Float(x, y1r)
                : yq <= y1f
                ? new Point2D.Float(x, yq)
                : new Point2D.Float(x, y1f);
        Point2D.Float farthest = yq < ym
                ? new Point2D.Float(x, y1f)
                : new Point2D.Float(x, y1r);
        return Tuple2.of(nearest, farthest);
    }
}
