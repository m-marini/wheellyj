package org.mmarini.wheelly.perception;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static java.util.Objects.requireNonNull;

/**
 * Provides fast collision checking against a 2D occupancy grid using a precomputed
 * Euclidean Distance Transform (EDT) map and grid raycasting.
 *
 * @param topology
 * @param x0          the world X-coordinate of the centre of the bottom-left cell {@code (0, 0)}
 * @param y0          the world Y-coordinate of the centre of the bottom-left cell {@code (0, 0)}
 * @param distanceMap a 2D matrix {@code [y][x]} containing the Euclidean distance in metres
 *                    from each cell to the nearest obstacle
 */
public record GridCollisionChecker(GridTopology topology,
                                   float x0, float y0,
                                   float[][] distanceMap) {
    /**
     * Computes the exact Euclidean Distance Transform (EDT) in {@code O(width * height)} time
     * using the Felzenszwalb &amp; Huttenlocher algorithm.
     *
     * @param grid       a 2D boolean grid {@code [y][x]} where {@code true} represents an obstacle
     * @param resolution the physical size of each grid cell in metres
     * @return a 2D matrix {@code [y][x]} of Euclidean distances to the nearest obstacle, expressed in metres
     * (or {@link Float#POSITIVE_INFINITY} if the grid contains no obstacles)
     */
    private static float[][] computeEuclideanDistanceTransform(boolean[][] grid, float resolution) {
        int height = grid.length;
        int width = grid[0].length;
        float[][] dt = new float[height][width];

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                dt[y][x] = grid[y][x] ? 0f : Float.POSITIVE_INFINITY;
            }
        }

        // Pass along columns
        float[] f = new float[Math.max(width, height)];
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                f[y] = dt[y][x];
            }
            float[] d = edt1D(f, height);
            for (int y = 0; y < height; y++) {
                dt[y][x] = d[y];
            }
        }

        // Pass along rows and convert to metric units
        for (int y = 0; y < height; y++) {
            System.arraycopy(dt[y], 0, f, 0, width);
            float[] d = edt1D(f, width);
            for (int x = 0; x < width; x++) {
                dt[y][x] = (float) (Math.sqrt(d[x]) * resolution);
            }
        }
        return dt;
    }

    /**
     * Creates a new {@code GridCollisionChecker} from a boolean occupancy grid.
     *
     * @param x0           the world X-coordinate of the centre of cell {@code (0, 0)}
     * @param y0           the world Y-coordinate of the centre of cell {@code (0, 0)}
     * @param resolution   the physical size of a single cell in metres
     * @param occupiedGrid a 2D boolean grid {@code [y][x]} where {@code true} indicates an obstacle
     * @return a newly initialised {@code GridCollisionChecker} instance
     */
    public static GridCollisionChecker create(float x0, float y0, float resolution, boolean[][] occupiedGrid) {
        float[][] distanceMap = computeEuclideanDistanceTransform(occupiedGrid, resolution);
        return new GridCollisionChecker(null, x0, y0, distanceMap);
    }

    /**
     * Creates a new {@code GridCollisionChecker} directly from an {@link OccupancyMap}.
     *
     * @param map the occupancy map containing the grid topology and cell occupancy states
     * @return a newly initialised {@code GridCollisionChecker} instance
     */
    public static GridCollisionChecker create(OccupancyMap map) {
        GridTopology topology = map.topology();
        float x0 = (float) (topology.center().getX() - (topology.width() - 1) * topology.cellSize() / 2);
        float y0 = (float) (topology.center().getY() - (topology.height() - 1) * topology.cellSize() / 2);
        boolean[][] occupiedGrid = map.createOccupiedGrid();
        return create(topology, x0, y0, occupiedGrid);
    }

    private static GridCollisionChecker create(GridTopology topology, float x0, float y0, boolean[][] occupiedGrid) {
        float[][] distanceMap = computeEuclideanDistanceTransform(occupiedGrid, (float) topology.cellSize());
        return new GridCollisionChecker(topology, x0, y0, distanceMap);
    }

    /**
     * Computes the 1D squared Euclidean Distance Transform using the lower envelope of parabolas.
     * <p>
     * Infinite input values ({@link Float#POSITIVE_INFINITY}) are skipped safely without producing
     * {@code NaN} during parabola intersection calculations. If all elements in {@code f} are
     * infinite, the returned array is filled with {@link Float#POSITIVE_INFINITY}.
     *
     * @param f the 1D array of initial squared distance values
     * @param n the number of elements to process in {@code f}
     * @return a 1D array containing the computed squared Euclidean distances
     */
    private static float[] edt1D(float[] f, int n) {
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

    public GridCollisionChecker {
        requireNonNull(topology);
        requireNonNull(distanceMap);
    }

    public List<Point2D> findCells(float margin) {
        List<Point2D> cells = new ArrayList<>();
        for (int y = 0; y < topology.height(); y++) {
            for (int x = 0; x < topology.width(); x++) {
                if (!isCellBlocked(x, y, margin)) {
                    cells.add(topology.location(y, x));
                }
            }
        }
        return cells;
    }

    /**
     * Checks whether a specific grid cell is considered blocked given a safety margin.
     * <p>
     * Coordinates falling outside the grid boundaries are treated as collisions.
     *
     * @param x      the X-coordinate (column index) of the cell
     * @param y      the Y-coordinate (row index) of the cell
     * @param margin the minimum required clearance distance from obstacles in metres
     * @return {@code true} if the cell is out of bounds or within {@code margin} of an obstacle;
     * {@code false} otherwise
     */


    private boolean isCellBlocked(int x, int y, float margin) {
        // Treat out-of-bounds as a collision
        if (x < 0 || y < 0 || x >= topology.width() || y >= topology.height()) {
            return true;
        }
        return distanceMap[y][x] <= margin;
    }

    /**
     * Checks whether the linear trajectory segment between {@code (x0, y0)} and {@code (x1, y1)}
     * (in world coordinates) passes within a distance less than or equal to {@code margin} from any obstacle.
     * <p>
     * Uses the Amanatides &amp; Woo fast voxel traversal algorithm to inspect all grid cells
     * intersected by the segment.
     *
     * @param x0     the starting world X-coordinate in metres
     * @param y0     the starting world Y-coordinate in metres
     * @param x1     the ending world X-coordinate in metres
     * @param y1     the ending world Y-coordinate in metres
     * @param margin the minimum required clearance distance from obstacles in metres
     * @return {@code true} if any traversed cell violates the safety margin or lies outside the map;
     * {@code false} if the trajectory is collision-free
     */
    public boolean isTrajectoryColliding(float x0, float y0, float x1, float y1, float margin) {
        // Convert world coordinates to continuous grid coordinates
        x0 -= this.x0;
        y0 -= this.y0;
        x1 -= this.x0;
        y1 -= this.y0;

        float resolution = (float) topology.cellSize();

        float gx0 = (x0 / resolution) + 0.5f;
        float gy0 = (y0 / resolution) + 0.5f;
        float gx1 = (x1 / resolution) + 0.5f;
        float gy1 = (y1 / resolution) + 0.5f;

        int x = (int) Math.floor(gx0);
        int y = (int) Math.floor(gy0);
        int endX = (int) Math.floor(gx1);
        int endY = (int) Math.floor(gy1);

        float dx = gx1 - gx0;
        float dy = gy1 - gy0;

        int stepX = Integer.compare((int) Math.signum(dx), 0);
        int stepY = Integer.compare((int) Math.signum(dy), 0);

        float tDeltaX = (stepX != 0) ? (float) Math.abs(1.0 / dx) : Float.POSITIVE_INFINITY;
        float tDeltaY = (stepY != 0) ? (float) Math.abs(1.0 / dy) : Float.POSITIVE_INFINITY;

        float tMaxX = (stepX > 0) ? ((float) Math.floor(gx0) + 1.0f - gx0) * tDeltaX : (gx0 - (float) Math.floor(gx0)) * tDeltaX;
        float tMaxY = (stepY > 0) ? ((float) Math.floor(gy0) + 1.0f - gy0) * tDeltaY : (gy0 - (float) Math.floor(gy0)) * tDeltaY;
        if (stepX == 0) tMaxX = Float.POSITIVE_INFINITY;
        if (stepY == 0) tMaxY = Float.POSITIVE_INFINITY;

        // Amanatides & Woo traversal
        while (true) {
            if (isCellBlocked(x, y, margin)) {
                return true;
            }
            if (x == endX && y == endY) {
                break;
            }
            if (tMaxX < tMaxY) {
                tMaxX += tDeltaX;
                x += stepX;
            } else {
                tMaxY += tDeltaY;
                y += stepY;
            }
        }
        return false;
    }

    public boolean isTrajectoryColliding(Point2D from, Point2D to, float margin) {
        return isTrajectoryColliding((float) from.getX(), (float) from.getY(),
                (float) to.getX(), (float) to.getY(), margin);
    }
}
