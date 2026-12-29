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

package org.mmarini.wheelly.robots;

import com.fasterxml.jackson.databind.JsonNode;
import org.mmarini.wheelly.perception.CellFilter;
import org.mmarini.wheelly.perception.SquareGridTopology;
import org.mmarini.wheelly.perception.WithTopology;
import org.mmarini.wheelly.utils.GeometryPredicates;
import org.mmarini.wheelly.utils.WheellyJsonSchemas;
import org.mmarini.yaml.Locator;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import static java.lang.Math.min;
import static java.util.Objects.requireNonNull;
import static java.util.Objects.requireNonNullElse;
import static org.mmarini.wheelly.utils.AppYaml.loadFloatArray;
import static org.mmarini.wheelly.utils.GeometryPredicates.circle;
import static org.mmarini.wheelly.utils.GeometryPredicates.roundLine;

/**
 * A builder for constructing a grid-based map of {@link Obstacle} instances.
 * <p>
 * This record wraps a {@link SquareGridTopology} and a mutable array of cell labels,
 * providing a fluent interface to populate obstacles via geometric shapes, JSON definitions,
 * or random placement before building the final obstacle list.
 *
 * @param topology the square grid topology defining the spatial layout of the map
 * @param labels   an array storing the label assigned to each grid cell, or {@code null} if unoccupied
 */
public record MapBuilder1(SquareGridTopology topology, String[] labels) implements WithTopology {
    public static final String SCHEMA_NAME = "https://mmarini.org/wheelly/map-schema-1.0";
    public static final String SIZE_ID = "size";
    public static final String RESOLUTION_ID = "resolution";
    public static final String SHAPES_ID = "shapes";
    public static final String RADIUS_ID = "radius";
    public static final String COMPONENTS_ID = "components";
    public static final String SINGLES_ID = "singles";
    public static final String RECT_ID = "rect";
    public static final String LINES_ID = "lines";
    public static final String CORNER_ID = "corner";
    public static final String LABEL_ID = "label";
    public static final String OBSTACLE_LABEL = "obstacle";

    /**
     * Creates and populates a {@code MapBuilder1} instance from a JSON configuration node.
     * <p>
     * The JSON node is first validated against {@value #SCHEMA_NAME} before parsing
     * the grid dimensions and geometric shapes (singles, rectangles, and lines).
     *
     * @param root    the root JSON document
     * @param locator the locator pointing to the map definition within the document
     * @return a populated {@code MapBuilder1} instance
     */
    public static MapBuilder1 create(JsonNode root, Locator locator) {
        WheellyJsonSchemas.instance().validateOrThrow(locator.getNode(root), SCHEMA_NAME);
        int size = locator.path(SIZE_ID).getNode(root).asInt();
        float resolution = (float) locator.path(RESOLUTION_ID).getNode(root).asDouble();
        SquareGridTopology topology = SquareGridTopology.fromCentre(0, 0, size, resolution);
        MapBuilder1 builder = MapBuilder1.empty(topology);
        locator.path(SHAPES_ID).elements(root).forEach(shapeLocator -> {
            float radius = (float) shapeLocator.path(RADIUS_ID).getNode(root).asDouble(resolution / 2);
            float thickness = radius * 2;
            String label = shapeLocator.path(LABEL_ID).getNode(root).asText(OBSTACLE_LABEL);
            shapeLocator.path(COMPONENTS_ID).elements(root).forEach(componentLocator -> {
                Locator singlesLocator = componentLocator.path(SINGLES_ID);
                Locator rectLocator = componentLocator.path(RECT_ID);
                Locator linesLocator = componentLocator.path(LINES_ID);
                if (!singlesLocator.getNode(root).isMissingNode()) {
                    singlesLocator.elements(root).forEach(ptsLocator -> {
                        float[] center = loadFloatArray(root, ptsLocator);
                        builder.addObstacles(label, circle(center[0], center[1], radius));
                    });
                } else if (!rectLocator.getNode(root).isMissingNode()) {
                    // Scan for rectangular component
                    float[] corner = loadFloatArray(root, rectLocator.path(CORNER_ID));
                    float[] sizes = loadFloatArray(root, rectLocator.path(SIZE_ID));
                    builder.addObstacles(label, GeometryPredicates.roundBox(corner[0], corner[1],
                            sizes[0], sizes[1], thickness));
                } else {
                    // Scan for lines components
                    Point2D.Float[] pts = linesLocator.elements(root)
                            .map(ptLocator ->
                                    loadFloatArray(root, ptLocator))
                            .map(c -> new Point2D.Float(c[0], c[1]))
                            .toArray(Point2D.Float[]::new);
                    builder.addObstacles(label, roundLine(thickness, pts));
                }
            });
        });
        return builder;
    }

    /**
     * Creates an empty {@code MapBuilder1} with all cells initially unoccupied ({@code null}).
     *
     * @param topology the square grid topology defining the map dimensions and resolution
     * @return a new, empty {@code MapBuilder1} instance
     */
    public static MapBuilder1 empty(SquareGridTopology topology) {
        String[] cells = new String[topology.numCells()];
        return new MapBuilder1(topology, cells);
    }

    /**
     * Validates the canonical constructor parameters.
     *
     * @param topology the square grid topology (must not be {@code null})
     * @param labels   the array of cell labels (must not be {@code null} and must match {@code topology.numCells()})
     * @throws NullPointerException if {@code topology} or {@code labels} is {@code null}
     * @throws AssertionError       if the length of {@code labels} does not match {@code topology.numCells()}
     */
    public MapBuilder1 {
        requireNonNull(topology);
        requireNonNull(labels);
        if (labels.length != topology.numCells()) {
            throw new AssertionError("number of labels must match the topology number of cells");
        }
    }
    /**
     * Places one or more obstacles at the grid cells containing the specified coordinate pairs.
     * <p>
     * Coordinates are processed in consecutive {@code (x, y)} pairs. If an odd number of values is
     * provided, the trailing coordinate is ignored. Any coordinates falling outside the grid bounds
     * are skipped. If {@code label} is {@code null}, {@value #OBSTACLE_LABEL} is assigned by default.
     * Existing labels on target cells will be overwritten.
     *
     * @param label  the label to assign to the cells, or {@code null} to use {@value #OBSTACLE_LABEL}
     * @param coords alternating x and y coordinates of the obstacles (e.g. {@code x1, y1, x2, y2, ...})
     * @return the current {@code MapBuilder1} instance to allow method chaining (fluent interface)
     */
    public MapBuilder1 addObstacle(String label, float... coords) {
        label = requireNonNullElse(label, OBSTACLE_LABEL);
        for (int i = 0; i < coords.length - 1; i += 2) {
            int idx = topology.indexOf(coords[i], coords[i + 1]);
            if (idx >= 0) {
                labels[idx] = label;
            }
        }
        return this;
    }

    /**
     * Assigns the given label to all grid cells whose centres satisfy the specified area predicate.
     * <p>
     * If {@code label} is {@code null}, {@value #OBSTACLE_LABEL} is assigned by default.
     * Existing labels on matching cells will be overwritten.
     *
     * @param label the label to assign to matching cells, or {@code null} to use {@value #OBSTACLE_LABEL}
     * @param area  a spatial predicate tested against the centre coordinates of each cell
     * @return the current {@code MapBuilder1} instance to allow method chaining (fluent interface)
     */
    public MapBuilder1 addObstacles(String label, Predicate<? super Point2D.Float> area) {
        String finalLabel = requireNonNullElse(label, OBSTACLE_LABEL);
        topology.findIndices(this, (map, i) -> area.test(map.topology.location(i)))
                .forEach(index -> labels[index] = finalLabel);
        return this;
    }

    /**
     * Builds and returns the final list of {@link Obstacle} objects from all occupied cells.
     * <p>
     * Each obstacle is positioned at its cell's centre with a radius equal to half the grid resolution.
     * Cells labelled with {@value #OBSTACLE_LABEL} are converted into obstacles with a {@code null} label.
     *
     * @return a list of constructed {@link Obstacle} instances
     */
    public List<Obstacle> build() {
        List<Obstacle> result = new ArrayList<>();
        float radius = topology.resolution() / 2;
        for (int i = 0; i < labels.length; i++) {
            String label = labels[i];
            if (label != null) {
                Point2D.Float p = topology.location(i);
                Obstacle o = new Obstacle(p, radius, OBSTACLE_LABEL.equals(label) ? null : label);
                result.add(o);
            }
        }
        return result;
    }

    /**
     * Randomly places a specified number of obstacles onto the map, associating them with a label.
     * <p>
     * Obstacles are assigned exclusively to currently unoccupied cells (labelled {@code null})
     * that lie outside the circular exclusion zone defined around {@code center}.
     * If fewer valid cells are available than {@code numObstacles}, all remaining eligible
     * cells are populated instead.
     *
     * @param random          the random number generator used to select the cells
     * @param label           the label to assign to the cells selected as obstacles
     * @param center          the centre point of the forbidden zone (e.g. the robot's starting position)
     * @param forbiddenRadius the radius of the circular area around {@code center} where obstacles cannot be placed
     * @param numObstacles    the maximum number of obstacles to add; if less than or equal to {@code 0}, the map remains unchanged
     * @return the current {@code MapBuilder1} instance to allow method chaining (fluent interface)
     */
    public MapBuilder1 rand(Random random, String label, Point2D.Float center, float forbiddenRadius, int numObstacles) {
        if (numObstacles <= 0) {
            return this;
        }
        Predicate<Point2D.Float> freeArea = circle(center, forbiddenRadius).negate();
        CellFilter<MapBuilder1> targetCellPred = (map, i) ->
                map.labels[i] == null && freeArea.test(map.topology.location(i));
        List<Integer> indices = topology.findIndices(this, targetCellPred)
                .boxed().collect(Collectors.toCollection(ArrayList::new));
        Collections.shuffle(indices, random);
        int n = min(numObstacles, indices.size());
        for (int i = 0; i < n; i++) {
            labels[indices.get(i)] = label;
        }
        return this;
    }

}
