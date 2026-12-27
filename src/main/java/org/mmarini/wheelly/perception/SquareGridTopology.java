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

import static java.lang.String.format;
import static org.jbox2d.common.MathUtils.floor;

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
    public static SquareGridTopology fromCenter(float x, float y, int dimension, float resolution) {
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
     * Returns the spatial coordinates of the geometric centre of the grid.
     *
     * @return a {@link Point2D} representing the centre of the grid
     */
    public Point2D.Float center() {
        return new Point2D.Float(x0 + (dimension - 1) * resolution / 2,
                y0 + (dimension - 1) * resolution / 2);
    }

    public int col(float x) {
        return floor((x - x0) / resolution + 0.5f);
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
     * Returns the total number of cells in the square grid.
     *
     * @return the total cell count ({@code dimension * dimension})
     */
    public int numCells() {
        return dimension * dimension;
    }

    public int row(float y) {
        return floor((y - y0) / resolution + 0.5f);
    }
}
