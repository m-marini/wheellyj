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

import org.mmarini.wheelly.utils.AreaExpression;
import org.mmarini.wheelly.utils.QVect;

import java.awt.geom.Point2D;
import java.util.Set;
import java.util.function.IntConsumer;
import java.util.function.IntPredicate;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static java.lang.Math.round;
import static java.util.Objects.requireNonNull;

/**
 * Represents the spatial topology of a two-dimensional regular grid centred at a specific point.
 * <p>
 * This record maps continuous 2D spatial coordinates to discrete cell indices and vice versa,
 * providing utilities for snapping coordinates, querying cell locations, and filtering cells
 * by geometric area expressions.
 * </p>
 *
 * @param center         the geometric centre of the grid in world coordinates
 * @param width          the number of columns in the grid
 * @param height         the number of rows in the grid
 * @param cellSize       the side length of each square grid cell
 * @param vertices       the array of quad-tree or grid vertices used for spatial calculations
 * @param verticesByCell the mapping of cell indices to their corresponding vertex indices
 */
public record GridTopology(Point2D center, int width, int height, double cellSize, QVect[] vertices,
                           int[][] verticesByCell) {
    /**
     * Creates a new {@code GridTopology} instance, automatically initialising its vertices
     * and cell-to-vertex index mappings.
     *
     * @param center   the geometric centre of the grid
     * @param width    the number of columns in the grid
     * @param height   the number of rows in the grid
     * @param gridSize the side length of each square cell
     * @return a newly initialised {@code GridTopology} instance
     */
    public static GridTopology create(Point2D center, int width, int height, double gridSize) {
        QVect[] vertices = AreaExpression.createQVertices(center, width, height, gridSize);
        int[][] verticesByCell = AreaExpression.createVerticesIndices(width, height);
        return new GridTopology(center, width, height, gridSize, vertices, verticesByCell);
    }

    /**
     * Validates that required reference components are non-null upon initialisation.
     *
     * @throws NullPointerException if {@code center}, {@code vertices}, or {@code verticesByCell} is null
     */
    public GridTopology {
        requireNonNull(center);
        requireNonNull(vertices);
        requireNonNull(verticesByCell);
    }

    /**
     * Traces a straight line between two grid cells using Bresenham's line algorithm,
     * passing the linear index of each intersected cell within the grid boundaries to the specified consumer.
     * <p>
     * The traversal covers the closed interval {@code [(r0, c0), (r1, c1)]}, including both the starting
     * and ending endpoints. If the start and end coordinates coincide, that single cell is processed
     * once if within bounds. Out-of-bounds cells along the trajectory are silently skipped.
     * </p>
     *
     * @param r0       the starting row index (y-axis, inclusive)
     * @param c0       the starting column index (x-axis, inclusive)
     * @param r1       the ending row index (y-axis, inclusive)
     * @param c1       the ending column index (x-axis, inclusive)
     * @param consumer the {@link IntConsumer} accepting the linear cell index ({@code r * width + c}) for each valid cell along the line
     * @throws NullPointerException if {@code consumer} is null and at least one valid cell is visited
     */
    public void bresenham(int r0, int c0, int r1, int c1, IntConsumer consumer) {
        int dr = Math.abs(r1 - r0);
        int dc = Math.abs(c1 - c0);
        int sr = r0 < r1 ? 1 : -1;
        int sc = c0 < c1 ? 1 : -1;
        int err = dc - dr;

        int r = r0;
        int c = c0;
        while (r != r1 || c != c1) {
            if (contains(r, c)) {
                consumer.accept(r * width + c);
            }

            int e2 = 2 * err;
            if (e2 > -dr) {
                err -= dr;
                c += sc;
            }
            if (e2 < dc) {
                err += dc;
                r += sr;
            }
        }
        if (contains(r, c)) {
            consumer.accept(r * width + c);
        }
    }

    /**
     * Traces a straight line between two grid cells specified by their linear indices using
     * Bresenham's line algorithm, passing each intersected cell index within the grid boundaries
     * to the specified consumer.
     * <p>
     * Both indices are converted into {@code (row, column)} coordinates assuming row-major ordering
     * ({@code row = index / width}, {@code column = index % width}) before delegating to
     * {@link #bresenham(int, int, int, int, IntConsumer)}.
     * </p>
     *
     * @param i0       the starting linear cell index (inclusive)
     * @param i1       the ending linear cell index (inclusive)
     * @param consumer the {@link IntConsumer} accepting the linear cell index for each valid cell along the line
     * @throws NullPointerException if {@code consumer} is null and at least one valid cell is visited
     */
    public void bresenham(int i0, int i1, IntConsumer consumer) {
        bresenham(i0 / width, i0 % width, i1 / width, i1 % width, consumer);
    }

    /**
     * Traces a straight line between two 2D world points using Bresenham's line algorithm,
     * passing the linear index of each intersected cell within the grid boundaries to the specified consumer.
     * <p>
     * Both endpoints are first snapped to their nearest unbounded {@code [row, column]} grid indices
     * via {@link #snapToGridIndex(double, double)} before delegating to
     * {@link #bresenham(int, int, int, int, IntConsumer)}. This allows lines starting or ending
     * outside the grid to be accurately clipped to the grid boundaries.
     * </p>
     *
     * @param from     the starting 2D world coordinates (inclusive)
     * @param to       the ending 2D world coordinates (inclusive)
     * @param consumer the {@link IntConsumer} accepting the linear cell index for each valid cell along the line
     * @throws NullPointerException if {@code from} or {@code to} is null, or if {@code consumer} is null
     *                              and at least one valid cell is visited
     */
    public void bresenham(Point2D from, Point2D to, IntConsumer consumer) {
        int[] fromIdx = snapToGridIndex(from);
        int[] toIdx = snapToGridIndex(to);
        bresenham(fromIdx[0], fromIdx[1], toIdx[0], toIdx[1], consumer);
    }

    /**
     * Checks whether the specified row and column indices fall within the grid boundaries.
     *
     * @param i the row index (y-axis)
     * @param j the column index (x-axis)
     * @return {@code true} if {@code 0 <= i < height} and {@code 0 <= j < width}; {@code false} otherwise
     */
    public boolean contains(int i, int j) {
        return j >= 0 && i >= 0 && j < width && i < height;
    }

    /**
     * Extracts the boundary (contour) cell indices from a given set of cell indices.
     * <p>
     * A cell is considered part of the contour if it lies on the outer edge of the grid
     * or if at least one of its 8-connected neighbours (N, NE, E, SE, S, SW, W, NW) is not
     * present in the provided set.
     * </p>
     *
     * @param indices the set of linear cell indices defining a region
     * @return an {@link IntStream} containing the linear indices of the contour cells
     */
    public IntStream contour(Set<Integer> indices) {
        return indices.stream()
                .mapToInt(x -> x)
                .filter(i -> {
                    int ix = i % width;
                    int iy = i / width;
                    if (ix == 0 || ix >= width - 1 || iy == 0 || iy >= height - 1) {
                        return true;
                    }
                    Set<Integer> adj = Set.of(
                            ix + (iy + 1) * width, // N
                            ix + 1 + (iy + 1) * width, // NE
                            ix + 1 + iy * width, // E
                            ix + 1 + (iy - 1) * width, // SE
                            ix + (iy - 1) * width, // S
                            ix - 1 + (iy - 1) * width, // SW
                            ix - 1 + iy * width, // W
                            ix - 1 + (iy + 1) * width // NW
                    );
                    return !indices.containsAll(adj);
                });
    }

    /**
     * Returns a predicate that tests whether a linear cell index lies within the specified area expression.
     *
     * @param area the geometric {@link AreaExpression} used to evaluate cells
     * @return an {@link IntPredicate} returning {@code true} for cells inside the area
     */
    public IntPredicate inArea(AreaExpression area) {
        return AreaExpression.filterByArea(area, vertices, verticesByCell);
    }

    /**
     * Computes the linear cell index corresponding to the given 2D point.
     *
     * @param p the 2D coordinates to locate
     * @return the linear cell index in the range {@code [0, width * height - 1]},
     * or {@code -1} if the point lies outside the grid bounds
     */
    public int indexOf(Point2D p) {
        return indexOf(p.getX(), p.getY());
    }

    /**
     * Computes the linear cell index corresponding to the given {@code (x, y)} coordinates.
     *
     * @param x the x-coordinate in world space
     * @param y the y-coordinate in world space
     * @return the linear cell index in the range {@code [0, width * height - 1]},
     * or {@code -1} if the coordinates lie outside the grid bounds
     */
    public int indexOf(double x, double y) {
        int[] idx = snapToGridIndex(x, y);
        return (idx[0] >= 0 && idx[0] < height && idx[1] >= 0 && idx[1] < width)
                ? idx[0] * width + idx[1]
                : -1;
    }

    /**
     * Returns a sequential stream of all valid linear cell indices in the grid.
     *
     * @return an {@link IntStream} from {@code 0} (inclusive) to {@code width * height} (exclusive)
     */
    public IntStream indices() {
        return IntStream.range(0, width * height);
    }

    /**
     * Returns a stream of linear cell indices that fall within the specified area expression.
     *
     * @param area the geometric {@link AreaExpression} used to filter cells
     * @return an {@link IntStream} of matching cell indices
     */
    public IntStream indicesByArea(AreaExpression area) {
        return indices().filter(inArea(area));
    }

    /**
     * Maps a stream of 2D spatial points to their corresponding distinct, valid grid cell indices.
     * <p>
     * Any points falling outside
     * e the bounds of the grid topology (where {@link #indexOf(Point2D)}
     * returns a negative value) are discarded.
     * </p>
     *
     * @param points the stream of {@link Point2D} coordinates to resolve into cell indices
     * @return an {@link IntStream} containing unique, non-negative cell indices within the grid
     */
    public IntStream indicesByPoints(Stream<Point2D> points) {
        return points.mapToInt(this::indexOf)
                .filter(i -> i >= 0)
                .distinct();
    }

    /**
     * Snaps a 2D point to the centre of the nearest grid cell, constrained within the grid boundaries.
     *
     * @param point the point to snap
     * @return the {@link Point2D} centre of the matching grid cell, or {@code null} if the point falls outside the grid
     */
    public Point2D innerSnap(Point2D point) {
        return location(indexOf(point));
    }

    /**
     * Computes the world coordinates of the centre of the cell identified by its linear index.
     *
     * @param index the linear cell index
     * @return the {@link Point2D} centre of the cell, or {@code null} if the index is out of bounds
     */
    public Point2D location(int index) {
        if (!(index >= 0 && index < width * height)) {
            return null;
        } else {
            return location(new int[]{index / width, index % width});
        }
    }

    /**
     * Computes the world coordinates of the centre of the cell identified by its {@code [row, column]} indices.
     * <p>
     * Note that this method does not perform bounds checking and can compute locations outside the grid.
     * </p>
     *
     * @param indices a 2-element array where {@code indices[0]} is the row index and {@code indices[1]} is the column index
     * @return the {@link Point2D} centre of the specified grid cell
     * @throws ArrayIndexOutOfBoundsException if {@code indices} contains fewer than two elements
     */
    public Point2D location(int[] indices) {
        return location(indices[0], indices[1]);
    }

    /**
     * Computes the world coordinates of the centre of the cell identified by its row and column indices.
     * <p>
     * Note that this method does not perform bounds checking and can compute locations outside the grid.
     * </p>
     *
     * @param i the row index (y-axis)
     * @param j the column index (x-axis)
     * @return the {@link Point2D} centre of the specified grid cell
     */
    public Point2D location(int i, int j) {
        return new Point2D.Double(
                (2 * j - width + 1) * cellSize / 2 + center.getX(),
                (2 * i - height + 1) * cellSize / 2 + center.getY());
    }

    /**
     * Snaps a 2D point to the centre of the nearest grid cell without clamping to the grid boundaries.
     *
     * @param point the point to snap
     * @return the {@link Point2D} centre of the nearest virtual or actual grid cell
     */
    public Point2D outerSnap(Point2D point) {
        return location(snapToGridIndex(point.getX(), point.getY()));
    }

    /**
     * Returns a {@code GridTopology} with the specified dimensions, preserving the current centre and grid size.
     * <p>
     * If the requested dimensions match the current ones, this instance is returned unchanged;
     * otherwise, a new instance is created.
     * </p>
     *
     * @param width  the desired number of columns
     * @param height the desired number of rows
     * @return a {@code GridTopology} with the specified width and height
     */
    public GridTopology size(int width, int height) {
        return this.width != width || this.height != height
                ? GridTopology.create(center, width, height, cellSize)
                : this;
    }

    /**
     * Converts world {@code (x, y)} coordinates into unbounded {@code [row, column]} grid indices
     * by rounding to the nearest cell centre.
     *
     * @param x the x-coordinate in world space
     * @param y the y-coordinate in world space
     * @return a 2-element integer array containing {@code [row, column]} indices
     */
    public int[] snapToGridIndex(double x, double y) {
        double x0 = -(width - 1) * cellSize / 2 + center.getX();
        double y0 = -(height - 1) * cellSize / 2 + center.getY();
        int i = (int) round((y - y0) / cellSize);
        int j = (int) round((x - x0) / cellSize);
        return new int[]{i, j};
    }

    /**
     * Converts a 2D world point into unbounded {@code [row, column]} grid indices
     * by rounding to the nearest cell centre.
     *
     * @param location the 2D coordinates in world space
     * @return a 2-element integer array containing {@code [row, column]} indices
     * @throws NullPointerException if {@code location} is null
     */
    public int[] snapToGridIndex(Point2D location) {
        return snapToGridIndex(location.getX(), location.getY());
    }
}
