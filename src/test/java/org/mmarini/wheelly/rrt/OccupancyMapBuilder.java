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

package org.mmarini.wheelly.rrt;

import org.mmarini.Tuple2;
import org.mmarini.wheelly.perception.OccupancyMap;
import org.mmarini.wheelly.perception.OccupancyMapper;
import org.mmarini.wheelly.perception.SquareGridTopology;

import java.awt.*;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.mmarini.wheelly.perception.OccupancyMapper.*;
import static org.mmarini.wheelly.perception.WorldModeller.DEFAULT_CONTACTS_LOG_ODD_SCALE;
import static org.mmarini.wheelly.perception.WorldModeller.DEFAULT_LIDAR_LOG_ODD_SCALE;

public class OccupancyMapBuilder {
    public static final float RESOLUTION = 0.2f;
    public static final int DIMENSION = 51;
    public static final SquareGridTopology TOPOLOGY = SquareGridTopology.fromCentre(0, 0, DIMENSION, RESOLUTION);
    public static final String UNKNOWN_ID = ".";
    public static final String EMPTY_ID = "+";
    public static final String OBSTACLE_ID = "o";
    public static final String CONTACT_ID = "x";

    public static boolean isMarker(String id) {
        return !id.isEmpty() && Character.isDigit(id.charAt(0));
    }

    /**
     * Returns the list of location and labels from the given text map
     *
     * @param gridSize the grid size (m)
     * @param mapText  the map text
     */
    public static Stream<Tuple2<Point2D.Float, String>> parseMap(float gridSize, String mapText) {
        List<Tuple2<Point, String>> result = parseMap(mapText);
        int maxX = result.stream().mapToInt(t -> t.v1().x).max().orElse(0);
        int maxY = result.stream().mapToInt(t -> t.v1().y).max().orElse(0);
        Point2D.Float p0 = new Point2D.Float(
                -gridSize * maxX / 2,
                -gridSize * maxY / 2);
        return result.stream()
                .map(Tuple2.map1(p ->
                        new Point2D.Float(
                                p0.x + p.x * gridSize,
                                p0.y + p.y * gridSize
                        )));
    }

    /**
     * Returns the list of points and labels from the given text map
     *
     * @param mapText the map text
     */
    public static List<Tuple2<Point, String>> parseMap(String mapText) {
        List<Tuple2<Point, String>> result = new ArrayList<>();
        String[] lines = mapText.split("\\s");
        for (int j = lines.length - 1; j >= 0; j--) {
            String line = lines[j];
            for (int i = 0; i < line.length(); i++) {
                String ch = line.substring(i, i + 1);
                result.add(Tuple2.of(new Point(i, lines.length - 1 - j), ch));
            }
        }
        return result;
    }

    /**
     * Returns the list labels by cell index from the given text map
     *
     * @param topology the grid topology
     * @param mapText  the map text
     */
    public static Stream<Tuple2<Integer, String>> parseMapByIndices(SquareGridTopology topology, String mapText) {
        return parseMap(topology.resolution(), mapText)
                .map(t ->
                        t.v1(topology.indexOf(t.v1())))
                .filter(t -> t.v1() >= 0);
    }

    private OccupancyMap map;

    public OccupancyMapBuilder() {
        this(TOPOLOGY);
    }

    public OccupancyMapBuilder(SquareGridTopology topology) {
        map = OccupancyMap.create(topology,DEFAULT_LIDAR_LOG_ODD_SCALE,DEFAULT_CONTACTS_LOG_ODD_SCALE);
    }

    public OccupancyMap build() {
        return map;
    }

    public OccupancyMapBuilder loadMap(String map) {
        return parseMap(UNKNOWN_ID, EMPTY_ID, OBSTACLE_ID, CONTACT_ID, map);
    }

    public OccupancyMapBuilder mapContacts(CellMapper mapper) {
        int[] lidars = map.lidarLogOdds();
        int[] contacts = map.contactsLogOdds();
        for (int i = 0; i < lidars.length; i++) {
            Point2D.Float p = map.topology().location(i);
            contacts[i] = mapper.apply(p, lidars[i], contacts[i]);
        }
        return this;
    }

    public OccupancyMapBuilder mapLidars(CellMapper mapper) {
        int[] lidars = map.lidarLogOdds();
        int[] contacts = map.contactsLogOdds();
        for (int i = 0; i < lidars.length; i++) {
            Point2D.Float p = map.topology().location(i);
            lidars[i] = mapper.apply(p, lidars[i], contacts[i]);
        }
        return this;
    }

    public OccupancyMapBuilder parseMap(String unknown, String empty, String obstacle, String contact,
                                        String mapText) {
        // Creates the cell mapper by cell index
        SquareGridTopology topology1 = map.topology();
        int[] lidars = map.lidarLogOdds();
        int[] contacts = map.contactsLogOdds();
        parseMapByIndices(topology1, mapText)
                .forEach(t -> {
                    Integer idx = t.v1();
                    String code = t.v2();
                    switch (code) {
                        case String c when c.equals(empty) -> {
                            lidars[idx] = DEFAULT_LIDAR_LOG_MIN;
                            contacts[idx] = OccupancyMapper.DEFAULT_CONTACT_LOG_MIN;
                        }
                        case String c when c.equals(obstacle) -> {
                            lidars[idx] = DEFAULT_LIDAR_LOG_MAX;
                            contacts[idx] = 0;
                        }
                        case String c when c.equals(contact) -> {
                            lidars[idx] = 0;
                            contacts[idx] = DEFAULT_CONTACT_LOG_MAX;
                        }
                        case String c when c.equals(unknown) -> lidars[idx] = contacts[idx] = 0;
                        default -> {
                        }
                    }
                });
        return this;
    }

    public void setContactAt(Point2D.Float location) {
        int idx = map.topology().indexOf(location);
        if (idx >= 0) {
            map.contactsLogOdds()[idx] = DEFAULT_CONTACT_LOG_MAX;
        }
    }

    public OccupancyMapBuilder setDimension(int dimension) {
        SquareGridTopology t = map.topology();
        return setTopology(SquareGridTopology.fromCentre(t.center().x, t.center().y, dimension, t.resolution()));
    }

    public void setEmptyAt(Point2D.Float location) {
        int idx = map.topology().indexOf(location);
        if (idx >= 0) {
            map.contactsLogOdds()[idx] = DEFAULT_CONTACT_LOG_MIN;
            map.lidarLogOdds()[idx] = DEFAULT_LIDAR_LOG_MIN;
        }
    }

    public void setOccupiedAt(Point2D.Float location) {
        int idx = map.topology().indexOf(location);
        if (idx >= 0) {
            map.lidarLogOdds()[idx] = DEFAULT_LIDAR_LOG_MAX;
        }
    }

    public OccupancyMapBuilder setResolution(float resolution) {
        SquareGridTopology t = map.topology();
        return setTopology(SquareGridTopology.fromCentre(t.center().x, t.center().y, t.dimension(), resolution));
    }

    public OccupancyMapBuilder setTopology(SquareGridTopology topology) {
        map = OccupancyMap.create(topology, DEFAULT_LIDAR_LOG_ODD_SCALE, DEFAULT_CONTACTS_LOG_ODD_SCALE);
        return this;
    }

    public SquareGridTopology topology() {
        return map.topology();
    }

    @FunctionalInterface
    public interface CellMapper {
        int apply(Point2D.Float p, int lidarLogOdd, int contactsLogOdd);
    }
}