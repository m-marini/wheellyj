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

import java.awt.geom.Point2D;
import java.util.function.Consumer;

import static java.lang.Math.*;
import static org.mmarini.wheelly.utils.Angle.*;

/**
 * Utilities geometry functions
 */
public interface Geometry {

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
}
