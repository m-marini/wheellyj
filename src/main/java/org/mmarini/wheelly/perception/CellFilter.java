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

package org.mmarini.wheelly.perception;

import java.awt.geom.Point2D;

import static org.mmarini.wheelly.perception.OccupancyMap.LOG_ODD_THRESHOLD;

/**
 * Represents a predicate (boolean-valued function) used to evaluate cells within a grid context.
 * <p>
 * This is a {@link FunctionalInterface} whose functional method is {@link #test(Object, int)}.
 * </p>
 *
 * @param <T> the type of the grid context or map data structure being queried
 */
public interface CellFilter<T> {
    CellFilter<OccupancyMap> OCCUPIED_CELL_FILTER = (p, i) -> {
        float lidar = p.lidarLogOdds()[i];
        float contacts = p.contactsLogOdds()[i];
        return lidar > LOG_ODD_THRESHOLD || contacts > LOG_ODD_THRESHOLD;
    };

    CellFilter<OccupancyMap> UNKNOWN_CELL_FILTER = (p, i) -> {
        float lidar = p.lidarLogOdds()[i];
        float contacts = p.contactsLogOdds()[i];
        return lidar >= -LOG_ODD_THRESHOLD
                && lidar <= LOG_ODD_THRESHOLD
                && contacts >= -LOG_ODD_THRESHOLD
                && contacts <= LOG_ODD_THRESHOLD;
    };

    static <T extends WithTopology> CellFilter<T> near(Point2D.Float centre, float distance) {
        double distanceSq = distance * distance;
        return (map, i) -> {
            Point2D.Float p = map.topology().location(i);
            return p.distanceSq(centre) < distanceSq;
        };
    }

    /**
     * Returns a cell filter that tests whether a grid cell's occupancy state is
     * unknown based on its LiDAR and contact log-odds values.
     *
     * @return a {@link CellFilter} matching unknown cells
     */
    static CellFilter<OccupancyMap> occupiedCell() {
        return OCCUPIED_CELL_FILTER;
    }

    /**
     * Returns a cell filter that tests whether a grid cell's occupancy state is
     * unknown based on its LiDAR and contact log-odds values.
     *
     * @return a {@link CellFilter} matching unknown cells
     */
    static CellFilter<OccupancyMap> unknownCell() {
        return UNKNOWN_CELL_FILTER;
    }

    /**
     * Returns a composed {@code CellFilter} that represents a short-circuiting logical AND of
     * this filter and another.
     *
     * @param other a filter that will be logically-ANDed with this filter
     * @return a composed {@code CellFilter} representing the logical AND of this filter and {@code other}
     */
    default CellFilter<T> and(CellFilter<? super T> other) {
        return (ctx, index) ->
                test(ctx, index) && other.test(ctx, index);
    }

    /**
     * Returns a {@code CellFilter} that represents the logical negation of this filter.
     *
     * @return a filter representing the logical negation of this filter
     */
    default CellFilter<T> not() {
        return (ctx, index) ->
                !test(ctx, index);
    }

    /**
     * Returns a composed {@code CellFilter} that represents a short-circuiting logical OR of
     * this filter and another.
     *
     * @param other a filter that will be logically-ORed with this filter
     * @return a composed {@code CellFilter} representing the logical OR of this filter and {@code other}
     */
    default CellFilter<T> or(CellFilter<? super T> other) {
        return (ctx, index) ->
                test(ctx, index) || other.test(ctx, index);
    }

    /**
     * Evaluates this filter on the given grid context and 1D cell index.
     *
     * @param context the grid context or map data structure
     * @param index   the 1D row-major linear cell index
     * @return {@code true} if the cell matches the filter criteria; {@code false} otherwise
     */
    boolean test(T context, int index);
}
