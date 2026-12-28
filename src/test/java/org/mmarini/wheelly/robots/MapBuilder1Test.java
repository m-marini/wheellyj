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
import org.mmarini.yaml.Locator;

import java.awt.geom.Point2D;
import java.io.IOException;
import java.util.List;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mmarini.Matchers.pointCloseTo;
import static org.mmarini.wheelly.utils.Utils.MM;

class MapBuilder1Test {
    public static final float RADIUS = 0.1f;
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

    @Test
    void testCreateLabels() throws IOException {
        JsonNode node = org.mmarini.yaml.Utils.fromText(YAML_LABEL);
        List<Obstacle> map = MapBuilder1.create(node, Locator.root()).build();
        assertThat(map, hasSize(2));

        Obstacle obs = map.getFirst();
        assertThat(obs.centre(), pointCloseTo(-1, -1, MM));
        assertThat((double)obs.radius(), closeTo(RADIUS, MM));

        obs = map.get(1);
        assertThat(obs.centre(), pointCloseTo(1, 1, MM));
        assertThat((double)obs.radius(), closeTo(RADIUS, MM));
        for (int i = 0; i < map.size(); i++) {
            assertEquals("A", map.get(i).label(), "At index " + i);
        }
    }

    @Test
    void testCreateLines() throws IOException {
        JsonNode node = org.mmarini.yaml.Utils.fromText(YAML_LINES);
        List<Obstacle> map = MapBuilder1.create(node, Locator.root()).build();

        List<Point2D.Float> centres = map.stream()
                .map(Obstacle::centre)
                .toList();

        assertThat(centres, hasItem(pointCloseTo(1, 1, MM)));
        assertThat(centres, hasItem(pointCloseTo(1, 1.2, MM)));
        assertThat(centres, hasItem(pointCloseTo(1, 1.4, MM)));

        assertThat(centres, hasItem(pointCloseTo(1.2, 1.4, MM)));
        assertThat(centres, hasItem(pointCloseTo(1.4, 1.4, MM)));
        assertThat(centres, hasItem(pointCloseTo(1.6, 1.4, MM)));

        assertThat(centres, hasItem(pointCloseTo(1.6, 1.2, MM)));
        assertThat(centres, hasItem(pointCloseTo(1.6, 1, MM)));

        assertThat(map, hasSize(8));

        for (int i = 0; i < map.size(); i++) {
            assertNull(map.get(i).label(), "At index " + i);
        }
    }

    @Test
    void testCreateRect() throws IOException {
        JsonNode node = org.mmarini.yaml.Utils.fromText(YAML_RECT);
        List<Obstacle> map = MapBuilder1.create(node, Locator.root()).build();

        List<Point2D.Float> centres = map.stream()
                .map(Obstacle::centre)
                .toList();

        assertThat(centres, hasItem(pointCloseTo(1, 1, MM)));
        assertThat(centres, hasItem(pointCloseTo(1.2, 1, MM)));
        assertThat(centres, hasItem(pointCloseTo(1.4, 1, MM)));
        assertThat(centres, hasItem(pointCloseTo(1.6, 1, MM)));

        assertThat(centres, hasItem(pointCloseTo(1.6, 1.2, MM)));
        assertThat(centres, hasItem(pointCloseTo(1.6, 1.4, MM)));

        assertThat(centres, hasItem(pointCloseTo(1.4, 1.4, MM)));
        assertThat(centres, hasItem(pointCloseTo(1.2, 1.4, MM)));
        assertThat(centres, hasItem(pointCloseTo(1, 1.4, MM)));

        assertThat(centres, hasItem(pointCloseTo(1, 1.2, MM)));

        assertThat(map, hasSize(10));

        for (int i = 0; i < map.size(); i++) {
            assertNull(map.get(i).label(), "At index " + i);
        }
    }

    @Test
    void testCreateSingle() throws IOException {
        JsonNode node = org.mmarini.yaml.Utils.fromText(YAML_SINGLES);
        List<Obstacle> map = MapBuilder1.create(node, Locator.root()).build();
        assertThat(map, hasSize(2));

        Obstacle obs = map.getFirst();
        assertThat(obs.centre(), pointCloseTo(-1, -1, MM));
        assertThat((double) obs.radius(), closeTo(RADIUS, MM));

        obs = map.get(1);
        assertThat(obs.centre(), pointCloseTo(1, 1, MM));
        assertThat((double)obs.radius(), closeTo(RADIUS, MM));
        for (int i = 0; i < map.size(); i++) {
            assertNull(map.get(i).label(), "At index " + i);
        }
    }
}