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

import java.awt.geom.Point2D;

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
    public static final float LOG_ODD_THRESHOLD = 1;

    public static final CellFilter OCCUPIED_CELL_PREDICATE = (Point2D ignored, float logOddLidar, float logOddContacts) ->
            logOddLidar > LOG_ODD_THRESHOLD || logOddContacts > LOG_ODD_THRESHOLD;

    public static final CellFilter UNKNOWN_CELL_PREDICATE = (Point2D ignored, float logOddLidar, float logOddContacts) ->
            logOddLidar >= -LOG_ODD_THRESHOLD
                    && logOddLidar <= -LOG_ODD_THRESHOLD
                    && logOddContacts >= -LOG_ODD_THRESHOLD
                    && logOddContacts <= LOG_ODD_THRESHOLD;

    /**
     * Returns a cell metric that computes the Euclidean distance from each
     * cell's location to the specified target point.
     *
     * @param target the target point from which the distance is measured
     * @return a {@link CellMetric} yielding the distance to {@code target}
     */
    public static CellMetric distanceFrom(Point2D target) {
        return (p, lidarLogOdd, contactLogOdd) ->
                target.distance(p);
    }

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
     * Returns a cell filter that tests whether a grid cell is considered
     * occupied based on its LiDAR and contact log-odds values.
     *
     * @return a {@link CellFilter} matching occupied cells
     */
    public static CellFilter occupiedCell() {
        return OCCUPIED_CELL_PREDICATE;
    }

    /**
     * Returns a cell filter that tests whether a grid cell's occupancy state is
     * unknown based on its LiDAR and contact log-odds values.
     *
     * @return a {@link CellFilter} matching unknown cells
     */
    public static CellFilter unknownCell() {
        return UNKNOWN_CELL_PREDICATE;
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
    public int countLidarCells(CellFilter filter) {
        int counter = 0;
        for (int i = 0; i < lidarLogOdds.length; i++) {
            Point2D p = topology.location(i);
            if (filter.test(p, lidarLogOdds[i], contactsLogOdds[i])) {
                counter++;
            }
        }
        return counter;
    }

    public boolean[][] createOccupiedGrid() {
        return null;
    }

    /**
     * Finds the nearest LiDAR cell location that satisfies the given filter
     * predicate according to the specified distance or cost metric.
     *
     * <p>For each cell in the grid, the filter predicate is evaluated against
     * the cell's 2D location, its LiDAR log-odds value, and its contact
     * log-odds value. Among all matching cells, the one minimising the value
     * returned by the metric function—evaluated with the same three cell
     * attributes—is selected.
     *
     * @param filter the predicate used to test each cell, accepting the cell
     *               location, the LiDAR log-odds, and the contact log-odds
     * @param metric the function used to compute the distance or cost metric
     *               for a candidate cell, accepting the cell location, the
     *               LiDAR log-odds, and the contact log-odds
     * @return the {@link Point2D} location of the nearest matching cell, or
     * {@code null} if no cell satisfies the filter
     */
    public Point2D findNearestLidarCell(CellFilter filter, CellMetric metric) {
        Point2D nearest = null;
        double distance = Double.MAX_VALUE;
        for (int i = 0; i < lidarLogOdds.length; i++) {
            Point2D p = topology.location(i);
            if (filter.test(p, lidarLogOdds[i], contactsLogOdds[i])) {
                double d = metric.apply(p, lidarLogOdds[i], contactsLogOdds[i]);
                if (d < distance) {
                    distance = d;
                    nearest = p;
                }
            }
        }
        return nearest;
    }

    public boolean isOccupied(int index) {
        return lidarLogOdds[index] > LOG_ODD_THRESHOLD
                || contactsLogOdds[index] > LOG_ODD_THRESHOLD;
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

    @FunctionalInterface
    public interface CellMetric {
        double apply(Point2D obj, float lidarLogOdd, float contactLogOdd);
    }

    @FunctionalInterface
    public interface CellFilter {
        boolean test(Point2D obj, float lidarLogOdd, float contactLogOdd);
    }
}
