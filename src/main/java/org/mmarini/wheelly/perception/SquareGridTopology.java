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
import java.util.function.IntConsumer;
import java.util.stream.IntStream;

import static java.lang.Math.floor;
import static java.lang.String.format;

/**
 * Represents the spatial topology of a two-dimensional square grid.
 * <p>
 * This record defines the geometric layout and indexing rules for a square grid
 * of cells, mapping between 2D grid coordinates {@code (row, col)}, 1D linear
 * indices, and continuous spatial coordinates {@code (x, y)}. The origin
 * {@code (x0, y0)} corresponds to the centre of the cell at {@code (0, 0)}.
 * </p>
 *
 * @param x0         the x-coordinate of the centre of cell {@code (0, 0)}
 * @param y0         the y-coordinate of the centre of cell {@code (0, 0)}
 * @param dimension  the number of cells along each side of the square grid (must be positive)
 * @param resolution the physical side length of each square cell (must be positive)
 */
public record SquareGridTopology(float x0, float y0, int dimension, float resolution) {

    /**
     * Creates a new {@code SquareGridTopology} centred at the specified spatial coordinates.
     *
     * @param x          the x-coordinate of the grid's geometric centre
     * @param y          the y-coordinate of the grid's geometric centre
     * @param dimension  the number of cells along each side of the square grid (must be positive)
     * @param resolution the physical side length of each square cell (must be positive)
     * @return a new {@code SquareGridTopology} instance centred at {@code (x, y)}
     * @throws IllegalArgumentException if {@code dimension} or {@code resolution} is not positive
     */
    public static SquareGridTopology fromCentre(float x, float y, int dimension, float resolution) {
        float x0 = x - (dimension - 1) * resolution / 2;
        float y0 = y - (dimension - 1) * resolution / 2;
        return new SquareGridTopology(x0, y0, dimension, resolution);
    }

    /**
     * Validates the grid parameters upon construction.
     *
     * @throws IllegalArgumentException if {@code dimension <= 0} or {@code resolution <= 0}
     */
    public SquareGridTopology {
        if (!(dimension > 0)) {
            throw new IllegalArgumentException(format("dimension must be >0 (%d)", dimension));
        }
        if (!(resolution > 0)) {
            throw new IllegalArgumentException(format("resolution must be >0 (%f)", resolution));
        }
    }

    /**
     * Traverses a straight-line path between two continuous spatial points using Bresenham's
     * line algorithm, passing the 1D row-major linear index of each visited cell to the given
     * consumer.
     *
     * @param from     the starting spatial coordinates
     * @param to       the ending spatial coordinates
     * @param consumer the action to perform on the linear index of each traversed cell
     */
    public void bresenham(Point2D.Float from, Point2D.Float to, IntConsumer consumer) {
        bresenham(row(from), col(from), row(to), col(to), consumer);
    }

    /**
     * Traverses a straight-line path between two grid cells using Bresenham's line algorithm,
     * passing the 1D row-major linear index of each visited cell within the grid bounds to the
     * given consumer.
     * <p>
     * Both endpoints are inclusive. Any cells along the line that lie outside the grid bounds
     * are safely skipped.
     * </p>
     *
     * @param r0       the zero-based row index of the starting cell
     * @param c0       the zero-based column index of the starting cell
     * @param r1       the zero-based row index of the ending cell
     * @param c1       the zero-based column index of the ending cell
     * @param consumer the action to perform on the linear index of each in-bounds traversed cell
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
                consumer.accept(r * dimension + c);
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
            consumer.accept(r * dimension + c);
        }
    }

    /**
     * Returns the spatial coordinates of the geometric centre of the grid.
     *
     * @return a {@link Point2D} representing the centre of the grid
     */
    public Point2D.Float center() {
        return new Point2D.Float(x0 + (dimension - 1) * resolution / 2,
                y0 + (dimension - 1) * resolution / 2);
    }

    /**
     * Evaluates a single cell against the given filter and updates the nearest matching cell
     * if this cell is closer to the target point than the current minimum.
     *
     * @param nearest       a single-element array holding the linear index of the closest valid cell found so far
     * @param minDistanceSq a single-element array holding the squared distance to the closest valid cell found so far
     * @param map           the grid data structure passed to the filter
     * @param row           the zero-based row index of the cell to check
     * @param col           the zero-based column index of the cell to check
     * @param center        the target spatial coordinates
     * @param filter        the predicate used to test whether the cell is a valid candidate
     * @param <T>           the type of the underlying map data
     */
    private <T> void checkCell(int[] nearest, double[] minDistanceSq, T map, int row, int col, Point2D.Float center, CellFilter<T> filter) {
        int idx = encodeIndex(row, col);
        if (filter.test(map, idx)) {
            double d = location(row, col).distanceSq(center);
            if (d < minDistanceSq[0]) {
                minDistanceSq[0] = d;
                nearest[0] = idx;
            }
        }
    }

    /**
     * Converts continuous spatial coordinates into their corresponding zero-based column index.
     * <p>
     * Note that the returned index is unbounded and may be negative or greater than or equal to
     * {@code dimension} if the point lies outside the grid.
     * </p>
     *
     * @param point the continuous spatial coordinates
     * @return the zero-based column index containing {@code point.x}
     */
    public int col(Point2D.Float point) {
        return col(point.x);
    }

    /**
     * Converts a continuous spatial x-coordinate into its corresponding zero-based column index.
     * <p>
     * Note that the returned index is unbounded and may be negative or greater than or equal to
     * {@code dimension} if the coordinate lies outside the grid.
     * </p>
     *
     * @param x the continuous spatial x-coordinate
     * @return the zero-based column index containing {@code x}
     */
    public int col(float x) {
        return (int) floor((x - x0) / resolution + 0.5f);
    }

    /**
     * Checks whether the specified grid coordinates lie within the bounds of the grid.
     *
     * @param row the zero-based row index
     * @param col the zero-based column index
     * @return {@code true} if {@code 0 <= row < dimension} and {@code 0 <= col < dimension};
     * {@code false} otherwise
     */
    public boolean contains(int row, int col) {
        return row >= 0 && col >= 0 && row < dimension && col < dimension;
    }

    /**
     * Counts the total number of cells in the grid that satisfy the given {@link CellFilter}.
     *
     * @param map    the grid data structure passed to the filter
     * @param filter the predicate used to test each cell
     * @param <T>    the type of the underlying map data
     * @return the number of matching cells in the range {@code [0, numCells()]}
     */
    public <T> int countCells(T map, CellFilter<T> filter) {
        int counter = 0;
        int n = numCells();
        for (int i = 0; i < n; i++) {
            if (filter.test(map, i)) {
                counter++;
            }
        }
        return counter;
    }

    /**
     * Decodes a 1D linear cell index into its corresponding zero-based column index.
     *
     * @param index the 1D linear cell index
     * @return the column index in the range {@code [0, dimension - 1]}, or {@code -1} if the index is out of bounds
     */
    public int decodeCol(int index) {
        return index >= 0 && index < numCells()
                ? index % dimension : -1;
    }

    /**
     * Decodes a 1D linear cell index into its corresponding zero-based row index.
     *
     * @param index the 1D linear cell index
     * @return the row index in the range {@code [0, dimension - 1]}, or {@code -1} if the index is out of bounds
     */
    public int decodeRow(int index) {
        return index >= 0 && index < numCells()
                ? index / dimension : -1;
    }

    /**
     * Encodes 2D grid coordinates into a 1D row-major linear cell index.
     *
     * @param row the zero-based row index
     * @param col the zero-based column index
     * @return the linear index in the range {@code [0, numCells() - 1]}, or {@code -1} if the coordinates are out of bounds
     */
    public int encodeIndex(int row, int col) {
        return contains(row, col)
                ? row * dimension + col : -1;
    }

    /**
     * Returns a sequential {@link IntStream} of 1D row-major linear indices for all cells
     * in the grid that satisfy the given {@link CellFilter}.
     * <p>
     * Elements are evaluated lazily as the stream is consumed.
     * </p>
     *
     * @param map    the grid data structure passed to the filter
     * @param filter the predicate used to test each cell
     * @param <T>    the type of the underlying map data
     * @return an {@link IntStream} yielding the matching linear cell indices in ascending order
     */
    public <T> IntStream findIndices(T map, CellFilter<T> filter) {
        return IntStream.range(0, numCells())
                .filter(i -> filter.test(map, i));
    }

    /**
     * Finds the spatial centre coordinates of the closest cell in the grid to the specified
     * target point that satisfies the given {@link CellFilter}.
     *
     * @param centre the target spatial coordinates (must lie within the grid bounds)
     * @param map    the grid data structure passed to the filter
     * @param filter the predicate used to test whether a cell is a valid candidate
     * @param <T>    the type of the underlying map data
     * @return a {@link Point2D.Float} representing the spatial centre of the nearest matching cell,
     * or {@code null} if no cell in the grid satisfies the filter
     * @throws IllegalArgumentException if {@code centre} lies outside the grid bounds
     */
    public <T> Point2D.Float findNearestCell(Point2D.Float centre, T map, CellFilter<T> filter) {
        int idx = findNearestIndex(centre, map, filter);
        return idx >= 0 ? location(idx) : null;
    }

    /**
     * Finds the linear index of the closest cell to the specified target point that satisfies
     * the given {@link CellFilter}.
     * <p>
     * The search starts at the cell containing {@code centre} and expands outward in concentric
     * square rings, terminating early once no subsequent ring can contain a closer cell.
     * </p>
     *
     * @param centre the target spatial coordinates (must lie within the grid bounds)
     * @param map    the grid data structure passed to the filter
     * @param filter the predicate used to test whether a cell is a valid candidate
     * @param <T>    the type of the underlying map data
     * @return the 1D row-major linear index of the nearest matching cell,
     * or {@code -1} if no cell in the grid satisfies the filter
     * @throws IllegalArgumentException if {@code centre} lies outside the grid bounds
     */
    public <T> int findNearestIndex(Point2D.Float centre, T map, CellFilter<T> filter) {
        int d = dimension;

        int centreCol = col(centre.x);
        int centreRow = row(centre.y);
        if (!contains(centreRow, centreCol)) {
            throw new IllegalArgumentException("centre must lie in the grid");
        }

        int maxRadiusCol = Math.max(centreCol, d - 1 - centreCol);
        int maxRadiusRow = Math.max(centreRow, d - 1 - centreRow);
        int maxRadius = Math.max(maxRadiusCol, maxRadiusRow);

        double[] minDistanceSq = new double[]{Double.POSITIVE_INFINITY};
        int[] nearest = new int[]{-1};

        checkCell(nearest, minDistanceSq, map, centreRow, centreCol, centre, filter);

        for (int r = 1; r <= maxRadius; r++) {
            double minPossibleDist = (r - 1) * resolution;
            if (minPossibleDist * minPossibleDist >= minDistanceSq[0]) {
                break;
            }

            int minCol = Math.max(0, centreCol - r);
            int maxCol = Math.min(d - 1, centreCol + r);

            int bottomRow = centreRow - r;
            if (bottomRow >= 0) {
                for (int col = minCol; col <= maxCol; col++) {
                    checkCell(nearest, minDistanceSq, map, bottomRow, col, centre, filter);
                }
            }
            int upperRow = centreRow + r;
            if (upperRow < d) {
                for (int col = minCol; col <= maxCol; col++) {
                    checkCell(nearest, minDistanceSq, map, upperRow, col, centre, filter);
                }
            }
            int leftCol = centreCol - r;
            int minRow = Math.max(0, centreRow - r + 1);
            int maxRow = Math.min(d - 1, centreRow + r - 1);
            if (leftCol >= 0) {
                for (int row = minRow; row <= maxRow; row++) {
                    checkCell(nearest, minDistanceSq, map, row, leftCol, centre, filter);
                }
            }
            int rightCol = centreCol + r;
            if (rightCol < d) {
                for (int row = minRow; row <= maxRow; row++) {
                    checkCell(nearest, minDistanceSq, map, row, rightCol, centre, filter);
                }
            }
        }
        return nearest[0];
    }

    /**
     * Finds the 1D row-major linear indices of all cells in the grid that satisfy the given
     * {@link CellFilter}, sorted in ascending order of Euclidean distance from the specified
     * reference point.
     *
     * @param map    the grid data structure passed to the filter
     * @param filter the predicate used to test each cell
     * @param ref    the reference spatial coordinates used to compute distances
     * @param <T>    the type of the underlying map data
     * @return an array of matching linear cell indices sorted from nearest to farthest from {@code ref}
     */
    public <T> int[] findSortedIndices(T map, CellFilter<T> filter, Point2D.Float ref) {
        record Candidate(int idx, float distanceSq) implements Comparable<Candidate> {
            @Override
            public int compareTo(Candidate o) {
                return Float.compare(this.distanceSq, o.distanceSq);
            }
        }
        List<Candidate> candidates = new ArrayList<>();
        for (int row = 0; row < dimension; row++) {
            float dy = y0 + row * resolution - ref.y;
            float dySq = dy * dy;
            for (int col = 0; col < dimension; col++) {
                int i = encodeIndex(row, col);
                if (filter.test(map, i)) {
                    float dx = x0 + col * resolution - ref.x;
                    candidates.add(new Candidate(i, dySq + dx * dx));
                }
            }
        }
        candidates.sort(null);
        int[] result = new int[candidates.size()];
        for (int i = 0; i < result.length; i++) {
            result[i] = candidates.get(i).idx;
        }
        return result;
    }

    /**
     * Converts continuous spatial coordinates into their corresponding 1D row-major linear cell index.
     *
     * @param ox the continuous spatial x-coordinate
     * @param oy the continuous spatial y-coordinate
     * @return the linear index in the range {@code [0, numCells() - 1]},
     * or {@code -1} if the coordinates lie outside the grid bounds
     */
    public int indexOf(float ox, float oy) {
        return encodeIndex(row(oy), col(ox));
    }

    /**
     * Converts continuous spatial coordinates into their corresponding 1D row-major linear cell index.
     *
     * @param location the continuous spatial coordinates
     * @return the linear index in the range {@code [0, numCells() - 1]},
     * or {@code -1} if the coordinates lie outside the grid bounds
     */
    public int indexOf(Point2D.Float location) {
        return indexOf(location.x, location.y);
    }

    /**
     * Snaps continuous spatial coordinates to the centre of the grid cell containing them,
     * provided the point lies within the grid bounds.
     *
     * @param x the continuous spatial x-coordinate
     * @param y the continuous spatial y-coordinate
     * @return a {@link Point2D.Float} representing the spatial centre of the containing cell,
     * or {@code null} if {@code (x, y)} lies outside the grid bounds
     */
    public Point2D.Float innerSnap(float x, float y) {
        return location(indexOf(x, y));
    }

    /**
     * Computes the continuous spatial coordinates of the centre of the specified cell.
     *
     * @param row the zero-based row index
     * @param col the zero-based column index
     * @return a {@link Point2D.Float} representing the spatial centre of the cell at {@code (row, col)}
     */
    public Point2D.Float location(int row, int col) {
        float x = col * resolution + x0;
        float y = row * resolution + y0;
        return new Point2D.Float(x, y);
    }

    /**
     * Computes the continuous spatial coordinates of the centre of the cell at the specified linear index.
     *
     * @param index the 1D row-major linear cell index
     * @return a {@link Point2D.Float} representing the spatial centre of the cell,
     * or {@code null} if the index is out of bounds
     */
    public Point2D.Float location(int index) {
        return (index >= 0 && index < numCells())
                ? location(index / dimension, index % dimension)
                : null;
    }

    /**
     * Returns the total number of cells in the square grid.
     *
     * @return the total cell count ({@code dimension * dimension})
     */
    public int numCells() {
        return dimension * dimension;
    }

    /**
     * Snaps the given continuous coordinates to the discrete grid cell centre
     * of the containing cell.
     *
     * @param location the continuous {@link Point2D.Float} coordinates to snap
     * @return the discrete {@link Point2D.Float} coordinates of the corresponding grid cell
     */
    public Point2D.Float outerSnap(Point2D.Float location) {
        return location(row(location.y), col(location.x));
    }

    /**
     * Converts continuous spatial coordinates into their corresponding zero-based row index.
     * <p>
     * Note that the returned index is unbounded and may be negative or greater than or equal to
     * {@code dimension} if the point lies outside the grid.
     * </p>
     *
     * @param point the continuous spatial coordinates
     * @return the zero-based row index containing {@code point.y}
     */
    public int row(Point2D.Float point) {
        return row(point.y);
    }

    /**
     * Converts a continuous spatial y-coordinate into its corresponding zero-based row index.
     * <p>
     * Note that the returned index is unbounded and may be negative or greater than or equal to
     * {@code dimension} if the coordinate lies outside the grid.
     * </p>
     *
     * @param y the continuous spatial y-coordinate
     * @return the zero-based row index containing {@code y}
     */
    public int row(float y) {
        return (int) floor((y - y0) / resolution + 0.5f);
    }
}
