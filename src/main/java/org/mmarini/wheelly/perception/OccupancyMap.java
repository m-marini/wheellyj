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
import java.util.ArrayList;
import java.util.List;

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
public record OccupancyMap(SquareGridTopology topology, float[] lidarLogOdds,
                           float[] contactsLogOdds) implements WithTopology {

    /**
     * The log-odds magnitude threshold used to classify grid cells: values above {@code +1}
     * indicate an occupied cell (probability &gt; {@code 0.731}), whereas values below {@code -1}
     * indicate a free cell (probability &lt; {@code 0.269}).
     */
    public static final float LOG_ODD_THRESHOLD = 1;

    /**
     * Creates a new, empty {@link OccupancyMap} initialised with zero log-odds
     * for both LiDAR and contact sensors across all cells in the specified topology.
     *
     * @param topology the grid topology defining the spatial layout and number of cells
     * @return a newly initialised {@link OccupancyMap} instance
     * @throws NullPointerException if {@code topology} is {@code null}
     */
    public static OccupancyMap create(SquareGridTopology topology) {
        float[] lidarLogOdds = new float[topology.numCells()];
        float[] contactsLogOdds = new float[topology.numCells()];
        return new OccupancyMap(topology, lidarLogOdds, contactsLogOdds);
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
     * Retrieves the contact sensor log-odds occupancy value for the cell containing the specified coordinates.
     *
     * @param location the {@link Point2D.Float} coordinates within the map to query
     * @return the contact log-odds occupancy value at the specified location
     * @throws AssertionError if {@code location} lies outside the bounds of the map topology
     */
    public float contactsLogOdd(Point2D.Float location) {
        int idx = topology.indexOf(location);
        if (idx == -1) {
            throw new AssertionError("location out of map");
        }
        return contactsLogOdds[idx];
    }

    /**
     * Counts the total number of cells in this occupancy map that satisfy the given {@link CellFilter}.
     *
     * @param filter the predicate used to test each cell
     * @return the number of matching cells in the map
     */
    public int countCells(CellFilter<OccupancyMap> filter) {
        return topology.countCells(this, filter);
    }

    /**
     * Creates a 1D row-major boolean array representing the occupancy state of every cell
     * in the map.
     *
     * @return a boolean array of length {@code topology.numCells()} where {@code true}
     * indicates an occupied cell and {@code false} indicates an unoccupied cell
     */
    public boolean[] createOccupiedGrid() {
        int n = topology.numCells();
        boolean[] result = new boolean[n];
        for (int i = 0; i < n; i++) {
            result[i] = isOccupied(i);
        }
        return result;
    }

    /**
     * Finds the spatial centre coordinates of all cells in this occupancy map that satisfy
     * the given {@link CellFilter}.
     *
     * @param filter the predicate used to test each cell
     * @return an unmodifiable {@link List} of {@link Point2D.Float} representing the spatial
     * centres of all matching cells, ordered by ascending linear index
     */
    public List<Point2D.Float> findCells(CellFilter<OccupancyMap> filter) {
        return topology.findIndices(this, filter)
                .mapToObj(topology::location)
                .toList();
    }

    /**
     * Finds the spatial centre coordinates of the closest cell in this occupancy map
     * to the specified target point that satisfies the given {@link CellFilter}.
     *
     * @param centre the target spatial coordinates (must lie within the map bounds)
     * @param filter the predicate used to test whether a cell is a valid candidate
     * @return a {@link Point2D.Float} representing the spatial centre of the nearest matching cell,
     * or {@code null} if no cell in the map satisfies the filter
     * @throws IllegalArgumentException if {@code centre} lies outside the map bounds
     */
    public Point2D.Float findNearestCell(Point2D.Float centre, CellFilter<OccupancyMap> filter) {
        return topology.findNearestCell(centre, this, filter);
    }

    /**
     * Finds the linear index of the closest cell in this occupancy map to the specified target
     * point that satisfies the given {@link CellFilter}.
     *
     * @param centre the target spatial coordinates (must lie within the map bounds)
     * @param filter the predicate used to test whether a cell is a valid candidate
     * @return the 1D row-major linear index of the nearest matching cell,
     * or {@code -1} if no cell in the map satisfies the filter
     * @throws IllegalArgumentException if {@code centre} lies outside the map bounds
     */
    public int findNearestIndex(Point2D.Float centre, CellFilter<OccupancyMap> filter) {
        return topology.findNearestIndex(centre, this, filter);
    }

    /**
     * Finds the spatial centre coordinates of all cells in this occupancy map that satisfy
     * the given {@link CellFilter}, sorted in ascending order of Euclidean distance from
     * the specified reference point.
     *
     * @param filter the predicate used to test each cell
     * @param ref    the reference spatial coordinates used to compute distances
     * @return a {@link List} of {@link Point2D.Float} representing the spatial centres of all
     * matching cells, sorted from nearest to farthest from {@code ref}
     */
    public List<Point2D.Float> findSortedCells(CellFilter<OccupancyMap> filter, Point2D.Float ref) {
        int[] indices = topology.findSortedIndices(this, filter, ref);
        List<Point2D.Float> result = new ArrayList<>(indices.length);
        for (int index : indices) {
            result.add(topology.location(index));
        }
        return result;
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
     * Retrieves the LiDAR log-odds occupancy value for the cell containing the specified coordinates.
     *
     * @param location the {@link Point2D.Float} coordinates within the map to query
     * @return the log-odds occupancy value at the specified location
     * @throws AssertionError if {@code location} lies outside the bounds of the map topology
     */
    public float lidarLogOdd(Point2D.Float location) {
        int idx = topology.indexOf(location);
        if (idx == -1) {
            throw new AssertionError("location out of map");
        }
        return lidarLogOdds[idx];
    }
}
