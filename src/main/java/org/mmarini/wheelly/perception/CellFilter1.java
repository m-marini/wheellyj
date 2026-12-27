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

/**
 * Represents a predicate (boolean-valued function) used to filter grid cells
 * based on their spatial coordinates and sensor log-odds values.
 */
@FunctionalInterface
public interface CellFilter1 {

    CellFilter1 OCCUPIED_CELL_PREDICATE = (Point2D ignored, float logOddLidar, float logOddContacts) ->
            logOddLidar > OccupancyMap.LOG_ODD_THRESHOLD || logOddContacts > OccupancyMap.LOG_ODD_THRESHOLD;
    CellFilter1 UNKNOWN_CELL_PREDICATE = (Point2D ignored, float logOddLidar, float logOddContacts) ->
            logOddLidar >= -OccupancyMap.LOG_ODD_THRESHOLD
                    && logOddLidar <= -OccupancyMap.LOG_ODD_THRESHOLD
                    && logOddContacts >= -OccupancyMap.LOG_ODD_THRESHOLD
                    && logOddContacts <= OccupancyMap.LOG_ODD_THRESHOLD;

    static CellFilter1 near(Point2D center, double distance) {
        return (p, liddar, contacts) ->
                p.distance(center) <= distance;
    }

    /**
     * Returns a cell filter that tests whether a grid cell is considered
     * occupied based on its LiDAR and contact log-odds values.
     *
     * @return a {@link CellFilter1} matching occupied cells
     */
    static CellFilter1 occupiedCell() {
        return OCCUPIED_CELL_PREDICATE;
    }

    /**
     * Returns a cell filter that tests whether a grid cell's occupancy state is
     * unknown based on its LiDAR and contact log-odds values.
     *
     * @return a {@link CellFilter1} matching unknown cells
     */
    static CellFilter1 unknownCell() {
        return UNKNOWN_CELL_PREDICATE;
    }

    default CellFilter1 and(CellFilter1 other) {
        return (p, l, c) ->
                test(p, l, c) && other.test(p, l, c);
    }

    default CellFilter1 not() {
        return (p, l, c) ->
                !test(p, l, c);
    }

    /**
     * Evaluates this predicate on the given cell properties.
     *
     * @param obj           the 2D spatial coordinates of the cell
     * @param lidarLogOdd   the LiDAR log-odds value associated with the cell
     * @param contactLogOdd the contact sensor log-odds value associated with the cell
     * @return {@code true} if the cell matches the filter criteria; {@code false} otherwise
     */
    boolean test(Point2D obj, float lidarLogOdd, float contactLogOdd);
}
