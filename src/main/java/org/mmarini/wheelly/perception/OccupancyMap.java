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

package org.mmarini.wheelly.perception;

import org.mmarini.ObjectFloatPredicate;

import java.awt.geom.Point2D;
import java.util.function.ToDoubleFunction;

import static java.util.Objects.requireNonNull;

/**
 * Represents a 2D occupancy grid map storing cell occupancy beliefs as log-odds values.
 * <p>
 * Each cell in the grid defined by {@code topology} corresponds to an entry in the
 * {@code lidarLogOdds} array, where {@code 0.0f} denotes an unknown state (50% probability),
 * positive values indicate likely occupancy, and negative values indicate likely free space.
 * </p>
 *
 * @param topology        the spatial layout, resolution, and dimensions of the grid
 * @param lidarLogOdds    the flattened array of log-odds occupancy values for each grid cell
 * @param contactsLogOdds
 */
public record OccupancyMap(GridTopology topology, float[] lidarLogOdds, float[] contactsLogOdds) {
    /**
     * The log-odds magnitude threshold used to classify grid cells: values above {@code +1}
     * indicate an occupied cell (probability &gt; {@code 0.731}), whereas values below {@code -1}
     * indicate a free cell (probability &lt; {@code 0.269}).
     */
    public static final double LOG_ODD_THRESHOLD = 1;

    /**
     * Creates an empty occupancy map initialised with zero log-odds (unknown probability) for all cells.
     *
     * @param topology the grid topology defining the dimensions of the map
     * @return a new {@link OccupancyMap} with all cells set to {@code 0.0f}
     */
    public static OccupancyMap empty(GridTopology topology) {
        float[] logOdds = new float[topology.width() * topology.height()];
        float[] contactsLogOdds = new float[topology.width() * topology.height()];
        return new OccupancyMap(topology, logOdds, contactsLogOdds);
    }

    /**
     * Determines whether a grid cell is classified as free based on its log-odds value.
     * <p>
     * Designed for use as a cell predicate (such as with {@code countLidarCells} or
     * {@code findNearest}); the spatial coordinate parameter is unused.
     * </p>
     *
     * @param ignored the world coordinates of the cell (unused)
     * @param logOdd  the log-odds occupancy value of the cell
     * @return {@code true} if {@code logOdd} is strictly less than {@code -LOG_ODDS_THRESHOLD}; {@code false} otherwise
     */
    public static boolean freeCell(Point2D ignored, float logOdd) {
        return logOdd < -LOG_ODD_THRESHOLD;
    }

    /**
     * Determines whether a grid cell is classified as occupied based on its log-odds value.
     * <p>
     * Designed for use as a cell predicate (such as with {@code countLidarCells} or
     * {@code findNearest}); the spatial coordinate parameter is unused.
     * </p>
     *
     * @param ignored the world coordinates of the cell (unused)
     * @param logOdd  the log-odds occupancy value of the cell
     * @return {@code true} if {@code logOdd} strictly exceeds {@link #LOG_ODD_THRESHOLD}; {@code false} otherwise
     */
    public static boolean occupiedCell(Point2D ignored, float logOdd) {
        return logOdd > LOG_ODD_THRESHOLD;
    }

    /**
     * Determines whether a grid cell is classified as occupied based on its log-odds value.
     * <p>
     * Designed for use as a cell predicate (such as with {@code countLidarCells} or
     * {@code findNearest}); the spatial coordinate parameter is unused.
     * </p>
     *
     * @param ignored the world coordinates of the cell (unused)
     * @param logOdd  the log-odds occupancy value of the cell
     * @return {@code true} if {@code logOdd} strictly exceeds {@link #LOG_ODD_THRESHOLD}; {@code false} otherwise
     */
    public static boolean unknownCell(Point2D ignored, float logOdd) {
        return logOdd >= -LOG_ODD_THRESHOLD && logOdd <= LOG_ODD_THRESHOLD;
    }

    /**
     * Compact constructor validating that neither the topology nor the log-odds array is {@code null}.
     *
     * @throws NullPointerException if {@code topology} or {@code lidarLogOdds} is {@code null}
     */
    public OccupancyMap {
        requireNonNull(topology);
        requireNonNull(lidarLogOdds);
        requireNonNull(contactsLogOdds);
    }
    /**
     * Counts the number of cells in the LiDAR occupancy grid that satisfy the given predicate.
     *
     * @param filter the predicate evaluated against each cell's centre {@link Point2D} coordinates
     *               and its LiDAR log-odds value
     * @return the number of cells matching {@code filter}
     * @throws NullPointerException if {@code filter} is null
     */
    public int countLidarCells(ObjectFloatPredicate<Point2D> filter) {
        int counter = 0;
        for (int i = 0; i < lidarLogOdds.length; i++) {
            Point2D p = topology.location(i);
            if (filter.test(p, lidarLogOdds[i])) {
                counter++;
            }
        }
        return counter;
    }

    /**
     * Finds the world coordinates of the LiDAR grid cell matching the specified predicate
     * that minimises the given distance metric.
     * <p>
     * Iterates over all cells in the LiDAR log-odds grid, evaluating {@code metric} on the centre
     * coordinates of every cell that satisfies {@code filter}. If multiple cells share the same
     * minimum metric value, the first one encountered in row-major order is returned.
     * </p>
     *
     * @param filter the predicate evaluated against each cell's centre {@link Point2D} coordinates
     *               and its LiDAR log-odds value
     * @param metric the {@link ToDoubleFunction} computing the cost or distance to minimise for a candidate cell centre
     * @return the {@link Point2D} coordinates of the matching cell centre with the lowest metric value,
     *         or {@code null} if no cell satisfies {@code filter}
     * @throws NullPointerException if {@code filter} or {@code metric} is null (and at least one cell satisfies {@code filter})
     */
    public Point2D findNearestLidarCell(ObjectFloatPredicate<Point2D> filter, ToDoubleFunction<Point2D> metric) {
        Point2D nearest = null;
        double distance = Double.MAX_VALUE;
        for (int i = 0; i < lidarLogOdds.length; i++) {
            Point2D p = topology.location(i);
            if (filter.test(p, lidarLogOdds[i])) {
                double d = metric.applyAsDouble(p);
                if (d < distance) {
                    distance = d;
                    nearest = p;
                }
            }
        }
        return nearest;
    }

    /**
     * Converts the stored log-odds values into occupancy probabilities in the range {@code [0.0, 1.0]}.
     * <p>
     * Applies the standard logistic sigmoid function {@code p = 1 / (1 + exp(-logOdds))} to each cell.
     * </p>
     *
     * @return a newly allocated array containing the occupancy probability for each cell
     */
    public float[] prob() {
        float[] p = new float[lidarLogOdds.length];
        for (int i = 0; i < p.length; i++) {
            p[i] = 1.0f / (1.0f + (float) Math.exp(-lidarLogOdds[i]));
        }
        return p;
    }
}
