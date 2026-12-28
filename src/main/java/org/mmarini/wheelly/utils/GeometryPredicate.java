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

public interface GeometryPredicate extends Predicate<Point2D.Float> {
    static GeometryPredicate box(Point2D.Float centre, float width, float height) {
        return box(centre.x - width / 2, centre.x + width / 2, centre.y - height / 2, centre.y + height / 2);
    }

    static GeometryPredicate box(float xLeft, float xRight, float yBottom, float yUpper) {
        return p ->
                p.x >= xLeft
                        && p.x < xRight
                        && p.y >= yBottom
                        && p.y < yUpper;
    }

    static GeometryPredicate circle(Point2D.Float centre, float radius) {
        return circle(centre.x, centre.y, radius);
    }

    static GeometryPredicate circle(float x0, float y0, float radius) {
        float rSq = radius * radius;
        return p -> {
            float dx = p.x - x0;
            float dy = p.y - y0;
            float sq = dx * dx + dy * dy;
            return sq <= rSq;
        };
    }
}
