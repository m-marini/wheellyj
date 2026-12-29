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
import org.mmarini.wheelly.perception.SquareGridTopology;
import org.mmarini.wheelly.perception.WithTopology;
import org.mmarini.wheelly.utils.GeometryPredicates;
import org.mmarini.wheelly.utils.WheellyJsonSchemas;
import org.mmarini.yaml.Locator;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Predicate;

import static java.util.Objects.requireNonNull;
import static org.mmarini.wheelly.utils.AppYaml.loadFloatArray;
import static org.mmarini.wheelly.utils.GeometryPredicates.circle;
import static org.mmarini.wheelly.utils.GeometryPredicates.roundLine;

/**
 * The builder of point Map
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
     * Returns the map builder from JSON
     *
     * @param root    the root document
     * @param locator the definition locator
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

    public static MapBuilder1 empty(SquareGridTopology topology) {
        String[] cells = new String[topology.numCells()];
        return new MapBuilder1(topology, cells);
    }

    public MapBuilder1 {
        requireNonNull(topology);
        requireNonNull(labels);
        if (labels.length != topology.numCells()) {
            throw new AssertionError("number of labels must match the topology number of cells");
        }
    }

    public MapBuilder1 addObstacles(String label, Predicate<? super Point2D.Float> area) {
        topology.findIndices(this, (map, i) -> area.test(map.topology.location(i)))
                .forEach(index -> labels[index] = label);
        return this;
    }

    /**
     * Returns the obstacles map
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

    public MapBuilder1 rand(Random random, String label, Point2D.Float center, double distance, int numObstacles) {
        return this;
    }

}
