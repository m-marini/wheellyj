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

    /**
     * Creates and returns a 2D boolean matrix representing the occupancy state
     * of the grid.
     * <p>
     * The matrix dimensions match the height and width of the current topology.
     * Each cell is initialised in row-major order by mapping a linear index
     * to 2D coordinates.
     *
     * @return a {@code boolean[][]} grid of size {@code [height][width]}, where
     * {@code true} indicates an occupied cell and {@code false} indicates an unoccupied one.
     */
    public boolean[][] createOccupiedGrid() {
        boolean[][] result = new boolean[topology.height()][topology.width()];
        int idx = 0;
        for (int i = 0; i < topology.height(); i++) {
            for (int j = 0; j < topology.width(); j++) {
                result[i][j] = isOccupied(idx++);
            }
        }
        return result;
    }

    /**
     * Converts the stored log-odds values into occupancy probabilities in the range {@code [0.0, 1.0]}.
     * <p>
     * Applies the standard logistic sigmoid function {@code p = 1 / (1 + exp(-logOdds))} to each cell.
     * </p>
     *
     * @return a newly allocated array containing the occupancy probability for each cell
     */
    public float[] createProbabilities() {
        float[] p = new float[lidarLogOdds.length];
        for (int i = 0; i < p.length; i++) {
            p[i] = 1.0f / (1.0f + (float) Math.exp(-lidarLogOdds[i]));
        }
        return p;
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

    /**
     * Determines whether the cell at the specified linear index is occupied.
     * <p>
     * A cell is considered occupied if either its LiDAR log-odds value or its
     * contact sensor log-odds value exceeds the defined {@code LOG_ODD_THRESHOLD}.
     *
     * @param index the linear index of the cell within the grid
     * @return {@code true} if the cell is occupied; {@code false} otherwise
     * @throws IndexOutOfBoundsException if the {@code index} is out of range for the log-odds arrays
     */
    public boolean isOccupied(int index) {
        return lidarLogOdds[index] > LOG_ODD_THRESHOLD
                || contactsLogOdds[index] > LOG_ODD_THRESHOLD;
    }

    /**
     * Represents a function that calculates a numerical metric for a grid cell
     * based on its spatial coordinates and sensor log-odds values.
     */
    @FunctionalInterface
    public interface CellMetric {

        /**
         * Computes a metric value for a specific cell.
         *
         * @param obj           the 2D spatial coordinates of the cell
         * @param lidarLogOdd   the LiDAR log-odds value associated with the cell
         * @param contactLogOdd the contact sensor log-odds value associated with the cell
         * @return the computed metric as a {@code double}
         */
        double apply(Point2D obj, float lidarLogOdd, float contactLogOdd);
    }

    /**
     * Represents a predicate (boolean-valued function) used to filter grid cells
     * based on their spatial coordinates and sensor log-odds values.
     */
    @FunctionalInterface
    public interface CellFilter {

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
}
