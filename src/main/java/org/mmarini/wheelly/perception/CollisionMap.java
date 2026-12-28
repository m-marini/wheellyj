package org.mmarini.wheelly.perception;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static java.util.Objects.requireNonNull;


/**
 * Represents a precomputed Euclidean Distance Transform (EDT) map over a {@link SquareGridTopology}
 * for fast spatial collision checking.
 * <p>
 * Each cell stores the metric distance to the nearest obstacle, allowing constant-time clearance
 * queries and continuous ray-traced trajectory collision checks via the Amanatides &amp; Woo
 * voxel traversal algorithm.
 * </p>
 *
 * @param topology    the spatial topology defining the grid dimensions, origin, and resolution
 * @param distanceMap a 1D row-major array containing the metric distance from each cell's centre
 *                    to the nearest occupied cell
 */
public record CollisionMap(SquareGridTopology topology,
                           float[] distanceMap) implements WithTopology {
    /**
     * Computes the 2D Euclidean Distance Transform (EDT) in metric units from a binary occupancy grid.
     *
     * @param topology the spatial topology of the square grid
     * @param grid     a 1D row-major boolean array where {@code true} denotes an occupied cell
     * @return a 1D row-major float array containing the Euclidean distance in metres to the
     * nearest occupied cell for every grid cell
     */
    private static float[] computeEuclideanDistanceTransform(SquareGridTopology topology, boolean[] grid) {
        int n = topology.numCells();
        int dim = topology.dimension();
        float resolution = topology.resolution();
        float[] dt = new float[n];

        for (int i = 0; i < n; i++) {
            dt[i] = grid[i] ? 0f : Float.POSITIVE_INFINITY;
        }

        // Pass along columns
        float[] f = new float[dim];
        for (int col = 0; col < dim; col++) {
            int i = col;
            for (int row = 0; row < dim; row++) {
                f[row] = dt[i];
                i += dim;
            }
            float[] d = edt1D(f);
            i = col;
            for (int row = 0; row < dim; row++) {
                dt[i] = d[row];
                i += dim;
            }
        }

        // Pass along rows and convert to metric units
        for (int row = 0; row < dim; row++) {
            int i = row * dim;
            System.arraycopy(dt, i, f, 0, dim);
            float[] d = edt1D(f);
            for (int col = 0; col < dim; col++) {
                dt[i] = (float) (Math.sqrt(d[col]) * resolution);
                i++;
            }
        }
        return dt;
    }

    /**
     * Creates a new {@code CollisionMap} directly from an {@link OccupancyMap}.
     *
     * @param map the occupancy map containing the grid topology and cell occupancy states
     * @return a newly initialised {@code CollisionMap} instance
     */
    public static CollisionMap create(OccupancyMap map) {
        SquareGridTopology topology = map.topology();
        boolean[] occupiedGrid = map.createOccupiedGrid();
        return create(topology, occupiedGrid);
    }

    /**
     * Creates a new {@code CollisionMap} from a {@link SquareGridTopology} and a binary occupancy array.
     *
     * @param topology     the spatial topology of the square grid
     * @param occupiedGrid a 1D row-major boolean array where {@code true} denotes an occupied cell
     * @return a newly initialised {@code CollisionMap} instance
     */
    public static CollisionMap create(SquareGridTopology topology, boolean[] occupiedGrid) {
        float[] distanceMap = computeEuclideanDistanceTransform(topology, occupiedGrid);
        return new CollisionMap(topology, distanceMap);
    }

    /**
     * Computes the 1D squared Euclidean Distance Transform using the lower envelope of parabolas.
     * <p>
     * Infinite input values ({@link Float#POSITIVE_INFINITY}) are skipped safely without producing
     * {@code NaN} during parabola intersection calculations. If all elements in {@code f} are
     * infinite, the returned array is filled with {@link Float#POSITIVE_INFINITY}.
     * </p>
     *
     * @param f the 1D array of initial squared distance values
     * @return a 1D array containing the computed squared Euclidean distances
     */
    static float[] edt1D(float[] f) {
        int n = f.length;
        float[] d = new float[n];
        int[] v = new int[n];
        double[] z = new double[n + 1];
        int k = -1;

        for (int q = 0; q < n; q++) {
            if (Float.isInfinite(f[q])) {
                continue;
            }
            if (k < 0) {
                k = 0;
                v[0] = q;
                z[0] = Double.NEGATIVE_INFINITY;
                z[1] = Double.POSITIVE_INFINITY;
            } else {
                double fq = f[q] + (double) q * q;
                double s = (fq - (f[v[k]] + (double) v[k] * v[k])) / (2.0 * (q - v[k]));
                while (s <= z[k]) {
                    k--;
                    s = (fq - (f[v[k]] + (double) v[k] * v[k])) / (2.0 * (q - v[k]));
                }
                k++;
                v[k] = q;
                z[k] = s;
                z[k + 1] = Double.POSITIVE_INFINITY;
            }
        }

        if (k < 0) {
            Arrays.fill(d, Float.POSITIVE_INFINITY);
            return d;
        }

        k = 0;
        for (int q = 0; q < n; q++) {
            while (z[k + 1] < q) {
                k++;
            }
            float dx = q - v[k];
            d[q] = dx * dx + f[v[k]];
        }
        return d;
    }

    /**
     * Validates the components of the {@code CollisionMap} upon construction.
     *
     * @throws NullPointerException if {@code topology} or {@code distanceMap} is {@code null}
     * @throws AssertionError       if {@code distanceMap.length} does not equal {@code topology.numCells()}
     */
    public CollisionMap {
        requireNonNull(topology);
        requireNonNull(distanceMap);
        if (topology.numCells() != distanceMap.length) {
            throw new AssertionError("topology length mismatch");
        }
    }

    /**
     * Finds the spatial centre coordinates of all cells in this collision map that are
     * clear given the specified safety margin (i.e. cells whose distance to the nearest
     * obstacle is strictly greater than {@code margin}).
     *
     * @param margin the minimum required clearance distance from obstacles in metres
     * @return an unmodifiable {@link List} of {@link Point2D.Float} representing the spatial
     * centres of all clear cells, ordered by ascending linear index
     */
    public List<Point2D.Float> findClearCells(float margin) {
        return topology.findIndices(this, (map, i) ->
                        !map.isCellBlocked(i, margin))
                .mapToObj(topology::location)
                .toList();
    }

    /**
     * Finds all cells matching the given filter and returns their coordinates
     * sorted relative to the reference position.
     *
     * @param ref    the reference coordinates used to sort the resulting cell locations
     * @param filter the {@link CellFilter} used to determine which cells in this {@link CollisionMap} to include
     * @return a sorted {@link List} of {@link Point2D.Float} coordinates for the matching cells
     */
    public List<Point2D.Float> findSortedCells(Point2D.Float ref, CellFilter<CollisionMap> filter) {
        int[] indices = topology.findSortedIndices(this, filter, ref);
        List<Point2D.Float> result = new ArrayList<>(indices.length);
        for (int index : indices) {
            result.add(topology.location(index));
        }
        return result;
    }

    /**
     * Checks whether a specific grid cell is considered blocked given a safety margin.
     * <p>
     * Coordinates falling outside the grid boundaries are treated as collisions.
     * </p>
     *
     * @param row    the zero-based row index of the cell
     * @param col    the zero-based column index of the cell
     * @param margin the minimum required clearance distance from obstacles in metres
     * @return {@code true} if the cell is out of bounds or within {@code margin} of an obstacle;
     * {@code false} otherwise
     */
    private boolean isCellBlocked(int row, int col, float margin) {
        return isCellBlocked(topology.encodeIndex(row, col), margin);
    }

    /**
     * Checks whether a specific grid cell is considered blocked given a safety margin.
     * <p>
     * Negative indices (representing coordinates outside the grid boundaries) are treated
     * as collisions.
     * </p>
     *
     * @param i      the 1D row-major linear index of the cell
     * @param margin the minimum required clearance distance from obstacles in metres
     * @return {@code true} if the index is out of bounds or within {@code margin} of an obstacle;
     * {@code false} otherwise
     */
    public boolean isCellBlocked(int i, float margin) {
        // Treat out-of-bounds as a collision
        return i < 0 || i >= distanceMap.length || distanceMap[i] <= margin;
    }

    /**
     * Tests whether a straight-line trajectory between two spatial points collides with any
     * obstacle or violates the specified safety margin.
     * <p>
     * Uses the Amanatides &amp; Woo fast voxel traversal algorithm to visit every grid cell
     * intersected by the line segment from {@code (x0, y0)} to {@code (x1, y1)}. Any trajectory
     * extending outside the grid bounds is treated as colliding.
     * </p>
     *
     * @param x0     the starting spatial x-coordinate in metres
     * @param y0     the starting spatial y-coordinate in metres
     * @param x1     the ending spatial x-coordinate in metres
     * @param y1     the ending spatial y-coordinate in metres
     * @param margin the minimum required clearance distance from obstacles in metres
     * @return {@code true} if any cell along the trajectory is blocked or out of bounds;
     * {@code false} if the entire path is clear
     */
    public boolean isTrajectoryColliding(float x0, float y0, float x1, float y1, float margin) {
        // Convert world coordinates to continuous grid coordinates
        x0 -= topology.x0();
        y0 -= topology.y0();
        x1 -= topology.x0();
        y1 -= topology.y0();

        float resolution = topology.resolution();

        float col0 = (x0 / resolution) + 0.5f;
        float row0 = (y0 / resolution) + 0.5f;
        float col1 = (x1 / resolution) + 0.5f;
        float row1 = (y1 / resolution) + 0.5f;

        int col = (int) Math.floor(col0);
        int row = (int) Math.floor(row0);
        int endCol = (int) Math.floor(col1);
        int endRow = (int) Math.floor(row1);

        float dc = col1 - col0;
        float dr = row1 - row0;

        int stepCol = Integer.compare((int) Math.signum(dc), 0);
        int stepRow = Integer.compare((int) Math.signum(dr), 0);

        float tDeltaX = (stepCol != 0) ? (float) Math.abs(1.0 / dc) : Float.POSITIVE_INFINITY;
        float tDeltaY = (stepRow != 0) ? (float) Math.abs(1.0 / dr) : Float.POSITIVE_INFINITY;

        float tMaxX = (stepCol > 0) ? ((float) Math.floor(col0) + 1.0f - col0) * tDeltaX : (col0 - (float) Math.floor(col0)) * tDeltaX;
        float tMaxY = (stepRow > 0) ? ((float) Math.floor(row0) + 1.0f - row0) * tDeltaY : (row0 - (float) Math.floor(row0)) * tDeltaY;
        if (stepCol == 0) tMaxX = Float.POSITIVE_INFINITY;
        if (stepRow == 0) tMaxY = Float.POSITIVE_INFINITY;

        // Amanatides & Woo traversal
        while (true) {
            if (isCellBlocked(row, col, margin)) {
                return true;
            }
            if (col == endCol && row == endRow) {
                break;
            }
            if (tMaxX < tMaxY) {
                tMaxX += tDeltaX;
                col += stepCol;
            } else {
                tMaxY += tDeltaY;
                row += stepRow;
            }
        }
        return false;
    }

    /**
     * Tests whether a straight-line trajectory between two spatial points collides with any
     * obstacle or violates the specified safety margin.
     *
     * @param from   the starting spatial point in metres
     * @param to     the ending spatial point in metres
     * @param margin the minimum required clearance distance from obstacles in metres
     * @return {@code true} if any cell along the trajectory is blocked or out of bounds;
     * {@code false} if the entire path is clear
     */
    public boolean isTrajectoryColliding(Point2D.Float from, Point2D.Float to, float margin) {
        return isTrajectoryColliding(from.x, from.y, to.x, to.y, margin);
    }
}
