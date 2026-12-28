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

    /**
     * Creates a {@link CellFilter} that matches cells in a {@link CollisionMap}
     * that are blocked within the specified safety distance.
     *
     * @param safetyDistance the minimum clearance radius checked around each cell
     * @return a {@link CellFilter} returning {@code true} for cells blocked within the safety distance
     */
    static CellFilter<CollisionMap> blocked(float safetyDistance) {
        return (map, i) ->
                map.isCellBlocked(i, safetyDistance);
    }

    static <T extends WithTopology> CellFilter<T> near(Point2D.Float centre, float distance) {
        double distanceSq = distance * distance;
        return (map, i) -> {
            Point2D.Float p = map.topology().location(i);
            double d = p.distanceSq(centre);
            return d < distanceSq;
        };
    }

    /**
     * Creates a composite {@link CellFilter} that matches cells located within the specified
     * maximum distance from at least one of the given reference points.
     *
     * @param maxDistance the maximum distance threshold from a reference point
     * @param points      zero or more reference {@link Point2D.Float} coordinates
     * @return a {@link CellFilter} matching cells within {@code maxDistance} of any point,
     * or {@code null} if {@code points} is null or empty
     */
    static CellFilter<WithTopology> near(float maxDistance, Point2D.Float... points) {
        if (points == null || points.length == 0) {
            return null;
        }
        CellFilter<WithTopology> result = near(points[0], maxDistance);
        for (int i = 1; i < points.length; i++) {
            result = result.or(near(points[i], maxDistance));
        }
        return result;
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
     * Creates a {@link CellFilter} that matches cells located within a distance range
     * defined by {@code minDistance} and {@code maxDistance} from the reference point.
     *
     * @param ref         the reference {@link Point2D.Float} coordinates
     * @param minDistance the minimum distance threshold from the reference point
     * @param maxDistance the maximum distance threshold from the reference point
     * @return a {@link CellFilter} matching cells within the specified distance range
     */
    static CellFilter<WithTopology> withinRange(Point2D.Float ref, float minDistance, float maxDistance) {
        return near(ref, maxDistance)
                .and(near(ref, minDistance).not());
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
