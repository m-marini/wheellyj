/*
 * Copyright (c) 2026 Marco Marini, marco.marini@mmarini.org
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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mmarini.wheelly.perception.SquareGridTopology;
import org.mmarini.wheelly.utils.Angle;
import org.mmarini.wheelly.utils.GeometryPredicates;
import org.mmarini.yaml.Locator;

import java.awt.geom.Point2D;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.Stream;

import static org.hamcrest.Matchers.*;
import static org.mmarini.Matchers.closeTo;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mmarini.Matchers.pointCloseTo;
import static org.mmarini.wheelly.robots.MapBuilder.OBSTACLE_LABEL;
import static org.mmarini.wheelly.robots.SimRobotObstacleTest.GRID_SIZE;
import static org.mmarini.wheelly.utils.Utils.MM;

class MapBuilderTest {
    public static final float RADIUS = 0.1f;
    public static final int SEED = 1234;
    static final String YAML_HEADER = """
            ---
            $schema:""" + " " + MapBuilder.SCHEMA_NAME + "\n" +
            "class: " + MapBuilder.class.getName() + "\n" + """
            size: 41
            resolution: 0.2
            """;
    static final String YAML_SINGLES = YAML_HEADER + """
            shapes:
              - components:
                - singles:
                  - [-1, -1]
                  - [1, 1]
            """;
    static final String YAML_LINES = YAML_HEADER + """
            shapes:
              - components:
                - lines:
                  - [1, 1]
                  - [1, 1.4]
                  - [1.6, 1.4]
                  - [1.6, 1]
            """;
    static final String YAML_RECT = YAML_HEADER + """
            shapes:
              - components:
                - rect:
                    corner: [1, 1]
                    size: [0.6, 0.4]
            """;
    static final String YAML_LABEL = YAML_HEADER + """
            shapes:
              - label: A
                components:
                  - singles:
                    - [-1, -1]
                    - [1, 1]
            """;
    static final String YAML_MISSING_COORDINATE0 = YAML_HEADER + """
            shapes:
              - radius: 0.02
                components:
                  - singles:
                    - []
            """;
    static final String YAML_MISSING_COORDINATE1 = YAML_HEADER + """
            shapes:
              - radius: 0.02
                components:
                - singles:
                  - [1]
            """;
    static final String YAML_MISSING_COORDINATE3 = YAML_HEADER + """
            shapes:
              - radius: 0.02
                components:
                  - singles:
                    - [1,2,3]
            """;
    static final String YAML_MISSING_CORNER = YAML_HEADER + """
            shapes:
              - radius: 0.02
                components:
                  - rect:
                      size: [1,2]
            """;
    static final String YAML_MISSING_SIZE = YAML_HEADER + """
            shapes:
              - radius: 0.02
                components:
                  - rect:
                      corner: [1,2]
            """;
    static final String YAML_MISSING_LINES0 = YAML_HEADER + """
            shapes:
              - radius: 0.02
                components:
                  - lines: []
            """;
    static final String YAML_MISSING_LINES1 = YAML_HEADER + """
            shapes:
              - radius: 0.02
                components:
                  - lines:
                    - [1, 2]
            """;
    static final String YAML_WRONG_OBSTACLE = YAML_HEADER + """
            shapes:
              - radius: 0.02
                components:
                  - bad: bad
            """;

    static Stream<Arguments> dataCreateErrors() {
        return Stream.of(
                Arguments.of(YAML_MISSING_LINES0, "$.shapes[0].components[0].lines: there must be a minimum of 2 items in the array"),
                Arguments.of(YAML_MISSING_LINES1, "$.shapes[0].components[0].lines: there must be a minimum of 2 items in the array"),
                Arguments.of(YAML_MISSING_SIZE, "$.shapes[0].components[0].rect.size: is missing but it is required"),
                Arguments.of(YAML_MISSING_CORNER, "$.shapes[0].components[0].rect.corner: is missing but it is required"),
                Arguments.of(YAML_WRONG_OBSTACLE, "$.shapes[0].components[0].singles: is missing but it is required"),
                Arguments.of(YAML_MISSING_COORDINATE0, "there must be a minimum of 2 items in the array"),
                Arguments.of(YAML_MISSING_COORDINATE1, "there must be a minimum of 2 items in the array"),
                Arguments.of(YAML_MISSING_COORDINATE3, "there must be a maximum of 2 items in the array")
        );
    }

    @ParameterizedTest(name = "[{index}] {1}")
    @MethodSource("dataCreateErrors")
    void testCreateErrors(String text, String message) {
        Throwable ex = assertThrows(Throwable.class, () -> MapBuilder.create(org.mmarini.yaml.Utils.fromText(text), Locator.root()));
        assertThat(ex.getMessage(), containsString(message));
    }

    @Test
    void testCreateLabels() throws IOException {
        JsonNode node = org.mmarini.yaml.Utils.fromText(YAML_LABEL);
        List<Obstacle> map = MapBuilder.create(node, Locator.root()).build();
        assertThat(map, hasSize(2));

        Obstacle obs = map.getFirst();
        assertThat(obs.centre(), pointCloseTo(-1, -1, MM));
        assertThat(obs.radius(), closeTo(RADIUS, MM));

        obs = map.get(1);
        assertThat(obs.centre(), pointCloseTo(1, 1, MM));
        assertThat(obs.radius(), closeTo(RADIUS, MM));
        for (int i = 0; i < map.size(); i++) {
            assertEquals("A", map.get(i).label(), "At index " + i);
        }
    }

    @Test
    void testCreateLines() throws IOException {
        JsonNode node = org.mmarini.yaml.Utils.fromText(YAML_LINES);
        List<Obstacle> map = MapBuilder.create(node, Locator.root()).build();

        List<Point2D.Float> centres = map.stream()
                .map(Obstacle::centre)
                .toList();

        assertThat(centres, hasItem(pointCloseTo(1, 1, MM)));
        assertThat(centres, hasItem(pointCloseTo(1, 1.2f, MM)));
        assertThat(centres, hasItem(pointCloseTo(1, 1.4f, MM)));

        assertThat(centres, hasItem(pointCloseTo(1.2f, 1.4f, MM)));
        assertThat(centres, hasItem(pointCloseTo(1.4f, 1.4f, MM)));
        assertThat(centres, hasItem(pointCloseTo(1.6f, 1.4f, MM)));

        assertThat(centres, hasItem(pointCloseTo(1.6f, 1.2f, MM)));
        assertThat(centres, hasItem(pointCloseTo(1.6f, 1, MM)));

        assertThat(map, hasSize(8));

        for (int i = 0; i < map.size(); i++) {
            assertNull(map.get(i).label(), "At index " + i);
        }
    }

    @Test
    void testCreateRect() throws IOException {
        JsonNode node = org.mmarini.yaml.Utils.fromText(YAML_RECT);
        List<Obstacle> map = MapBuilder.create(node, Locator.root()).build();

        List<Point2D.Float> centres = map.stream()
                .map(Obstacle::centre)
                .toList();

        assertThat(centres, hasItem(pointCloseTo(1, 1, MM)));
        assertThat(centres, hasItem(pointCloseTo(1.2f, 1, MM)));
        assertThat(centres, hasItem(pointCloseTo(1.4f, 1, MM)));
        assertThat(centres, hasItem(pointCloseTo(1.6f, 1, MM)));

        assertThat(centres, hasItem(pointCloseTo(1.6f, 1.2f, MM)));
        assertThat(centres, hasItem(pointCloseTo(1.6f, 1.4f, MM)));

        assertThat(centres, hasItem(pointCloseTo(1.4f, 1.4f, MM)));
        assertThat(centres, hasItem(pointCloseTo(1.2f, 1.4f, MM)));
        assertThat(centres, hasItem(pointCloseTo(1, 1.4f, MM)));

        assertThat(centres, hasItem(pointCloseTo(1, 1.2f, MM)));

        assertThat(map, hasSize(10));

        for (int i = 0; i < map.size(); i++) {
            assertNull(map.get(i).label(), "At index " + i);
        }
    }

    @Test
    void testCreateSingle() throws IOException {
        JsonNode node = org.mmarini.yaml.Utils.fromText(YAML_SINGLES);
        List<Obstacle> map = MapBuilder.create(node, Locator.root()).build();
        assertThat(map, hasSize(2));

        Obstacle obs = map.getFirst();
        assertThat(obs.centre(), pointCloseTo(-1, -1, MM));
        assertThat(obs.radius(), closeTo(RADIUS, MM));

        obs = map.get(1);
        assertThat(obs.centre(), pointCloseTo(1, 1, MM));
        assertThat(obs.radius(), closeTo(RADIUS, MM));
        for (int i = 0; i < map.size(); i++) {
            assertNull(map.get(i).label(), "At index " + i);
        }
    }

    @Test
    void testRandomLabels() {
        SquareGridTopology topology = SquareGridTopology.fromCentre(0, 0, 7, GRID_SIZE);
        MapBuilder builder = MapBuilder.empty(topology)
                .addObstacles(OBSTACLE_LABEL, GeometryPredicates.halfPlane(0, 0, Angle.DEG180))
                .rand(new Random(SEED), "A", new Point2D.Float(), 0.4f, 2);
        List<Obstacle> map = builder.build();

        List<Obstacle> wrong = map.stream().filter(o -> o.radius() != RADIUS).toList();
        assertThat(wrong, empty());

        assertEquals(RADIUS, map.getFirst().radius());
        assertEquals(RADIUS, map.getLast().radius());

        List<Obstacle> labels = new ArrayList<>(map.stream().filter(o -> "A".equals(o.label())).toList());
        assertThat(labels, hasSize(2));
    }

    @Test
    void testRandomObstacles() {
        SquareGridTopology topology = SquareGridTopology.fromCentre(0, 0, 7, GRID_SIZE);
        MapBuilder builder = MapBuilder.empty(topology)
                .rand(new Random(SEED), OBSTACLE_LABEL, new Point2D.Float(), 0.4f, 2);
        List<Obstacle> map = builder.build();
        assertThat(map, hasSize(2));
        assertTrue(map.stream().allMatch(obs -> obs.label() == null));
        assertTrue(map.stream().allMatch(obs -> obs.radius() == RADIUS));
    }
}