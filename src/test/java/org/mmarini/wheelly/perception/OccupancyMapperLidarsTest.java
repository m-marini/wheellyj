package org.mmarini.wheelly.perception;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mmarini.wheelly.utils.Angle;

import java.awt.geom.Point2D;
import java.util.stream.Stream;

import static java.lang.Math.ceil;
import static java.lang.Math.max;
import static org.junit.jupiter.api.Assertions.*;
import static org.mmarini.wheelly.perception.OccupancyMapper1.DEFAULT_OCCUPANCY_MAPPER;
import static org.mmarini.wheelly.utils.Angle.*;

class OccupancyMapperLidarsTest {

    public static final SquareGridTopology TOPOLOGY = SquareGridTopology.fromCentre(0, 0, 5, 0.2f);
    public static final SquareGridTopology EGO_TOPOLOGY = SquareGridTopology.fromCentre(0, 0, 7, 0.2f);
    static final float i = DEFAULT_OCCUPANCY_MAPPER.lidarLogFree();
    static final float I = DEFAULT_OCCUPANCY_MAPPER.lidarLogMin();
    static final float x = DEFAULT_OCCUPANCY_MAPPER.lidarLogOcc();
    static final float X = DEFAULT_OCCUPANCY_MAPPER.lidarLogMax();

    public static Stream<Arguments> dataEgocentric() {
        OccupancyMap1 map = new OccupancyMap1(TOPOLOGY, new float[]{
                0, 0, x, 0, 0,
                0, 0, i, 0, 0,
                0, 0, i, 0, 0,
                0, 0, 0, 0, 0,
                0, 0, 0, 0, 0
        }, new float[]{
                0, 0, x, 0, 0,
                0, 0, i, 0, 0,
                0, 0, i, 0, 0,
                0, 0, 0, 0, 0,
                0, 0, 0, 0, 0
        });
        return Stream.of(Arguments.of(
                // Case 1
                map, new Point2D.Float(0, 0), DEG0,
                new float[]{
                        // -0.6 - X, X, X, X, X, X, X,  X, X, X, X, X, X, X,
                        // -0.4 - 0, 0, x, 0, 0, X, X,  0, 0, 0, x, 0, 0, X,
                        // -0.2 - X, 0, 0, i, 0, 0, X,  X, 0, 0, i, 0, 0, X,
                        //  0.0 - X, 0, 0, i, 0, 0, X,  X, 0, 0, i, 0, 0, X,
                        //  0.2 - X, 0, 0, 0, 0, 0, X,  X, 0, 0, 0, 0, 0, X,
                        //  0.4 - X, 0, 0, 0, 0, 0, X,  X, 0, 0, 0, 0, 0, X,
                        //  0.6 - X, X, X, X, X, X, X,  X, X, X, X, X, X, X,
                        X, X, X, X, X, X, X,
                        X, 0, 0, x, 0, 0, X,
                        X, 0, 0, i, 0, 0, X,
                        X, 0, 0, i, 0, 0, X,
                        X, 0, 0, 0, 0, 0, X,
                        X, 0, 0, 0, 0, 0, X,
                        X, X, X, X, X, X, X,
                }), Arguments.of(
                // Case 2
                map, new Point2D.Float(0.4f, -0.4f), DEG0,
                new float[]{
                        X, X, X, X, X, X, X,
                        X, X, X, X, X, X, X,
                        X, X, X, X, X, X, X,
                        0, x, 0, 0, X, X, X,
                        0, i, 0, 0, X, X, X,
                        0, i, 0, 0, X, X, X,
                        0, 0, 0, 0, X, X, X,
                }), Arguments.of(
                // Case 3
                map, new Point2D.Float(-0.4f, -0.2f), DEG90,
                new float[]{
                        // -0.6 - X, X, X, X, X, X, X,  X, X, X, X, X, X, X,
                        // -0.4 - X, 0, 0, x, 0, X, X,  X, X, X, X, X, X, X,
                        // -0.2 - X, >, 0, i, 0, 0, X,  X, X, X, X, X, X, X,
                        //  0.0 - X, 0, 0, i, 0, 0, X,  0, 0, 0, v, 0, X, X,
                        //  0.2 - X, 0, 0, 0, 0, 0, X,  0, 0, 0, 0, 0, X, X,
                        //  0.4 - X, 0, 0, 0, 0, 0, X,  0, 0, i, i, x, X, X,
                        //  0.6 - X, X, X, X, X, X, X,  0, 0, 0, 0, 0, X, X,
                        X, X, X, X, X, X, X,
                        X, X, X, X, X, X, X,
                        X, X, X, X, X, X, X,
                        0, 0, 0, 0, 0, X, X,
                        0, 0, 0, 0, 0, X, X,
                        0, 0, i, i, x, X, X,
                        0, 0, 0, 0, 0, X, X,
                }));
    }

    private OccupancyMap1 map;
    private OccupancyMapper1 mapper;

    @BeforeEach
    void setUp() {
        this.map = OccupancyMap1.create(TOPOLOGY);
        this.mapper = DEFAULT_OCCUPANCY_MAPPER;
    }

    @Test
    void testDoubleUpdateLidarSignal0() {
        OccupancyMap1 updated = mapper.updateLidars(map, DEG0,
                new Point2D.Float(), 0.4f, true,
                new Point2D.Float(), 0.2f, true);

        updated = mapper.updateLidars(updated, DEG0,
                new Point2D.Float(), 0.4f, true,
                new Point2D.Float(), 0.2f, true);
        assertNotNull(updated);
        float i = mapper.lidarLogFree() * 2;
        float x = mapper.lidarLogOcc() * 2;
        assertArrayEquals(new float[]{
                0, 0, 0, 0, 0,
                0, 0, x, 0, 0,
                0, 0, i, 0, 0,
                0, 0, i, 0, 0,
                0, 0, x, 0, 0,
        }, updated.lidarLogOdds());
    }

    @ParameterizedTest
    @MethodSource("dataEgocentric")
    void testEgocentric(OccupancyMap1 map, Point2D.Float centre, Angle dir, float[] expected) {
        OccupancyMap1 egoMap = mapper.egocentricMap(map, centre, dir, EGO_TOPOLOGY);
        assertEquals(EGO_TOPOLOGY, egoMap.topology());
        assertArrayEquals(expected, egoMap.lidarLogOdds());
    }

    @Test
    void testUpdateLidarClamped() {
        OccupancyMap1 updated = map;
        int n = (int) ceil(max(mapper.lidarLogMin() / mapper.lidarLogFree(),
                mapper.lidarLogMax() / mapper.lidarLogOcc()));
        for (int i = 0; i < n; i++) {
            updated = mapper.updateLidars(updated, DEG0,
                    new Point2D.Float(), 0.4f, true,
                    new Point2D.Float(), 0.2f, true);
        }
        assertNotNull(updated);
        assertArrayEquals(new float[]{
                0, 0, 0, 0, 0,
                0, 0, X, 0, 0,
                0, 0, I, 0, 0,
                0, 0, I, 0, 0,
                0, 0, X, 0, 0,
        }, updated.lidarLogOdds());
    }

    @Test
    void testUpdateLidarDiagonal() {
        Point2D.Float from = new Point2D.Float(-0.4f, -0.4f);
        Point2D.Float to = new Point2D.Float(0.4f, 0);
        Angle a = direction(from, to);
        float d = (float) from.distance(to);
        OccupancyMap1 updated = mapper.updateLidars(map, a,
                from, d, true,
                from, 1, false);
        assertNotNull(updated);
        assertArrayEquals(new float[]{
                i, i, 0, 0, 0,
                0, 0, i, i, 0,
                0, 0, 0, 0, x,
                0, 0, 0, 0, 0,
                0, 0, 0, 0, 0,
        }, updated.lidarLogOdds());
    }

    @Test
    void testUpdateLidarDiagonal1() {
        Point2D.Float from = new Point2D.Float(-0.4f, -0.4f);
        Point2D.Float to = new Point2D.Float(0, 0.4f);
        Angle a = direction(from, to);
        float d = (float) from.distance(to);
        OccupancyMap1 updated = mapper.updateLidars(map, a,
                from, d, true,
                from, 1, false);
        assertNotNull(updated);
        assertArrayEquals(new float[]{
                i, 0, 0, 0, 0,
                i, 0, 0, 0, 0,
                0, i, 0, 0, 0,
                0, i, 0, 0, 0,
                0, 0, x, 0, 0,
        }, updated.lidarLogOdds());
    }

    @Test
    void testUpdateLidarNoSignal0() {
        OccupancyMap1 updated = mapper.updateLidars(map, DEG0,
                new Point2D.Float(), 0.4f, false,
                new Point2D.Float(), 0.2f, false);
        assertNotNull(updated);
        assertArrayEquals(new float[]{
                0, 0, 0, 0, 0,
                0, 0, i, 0, 0,
                0, 0, i, 0, 0,
                0, 0, i, 0, 0,
                0, 0, i, 0, 0,
        }, updated.lidarLogOdds());
    }

    @Test
    void testUpdateLidarNoSignal180() {
        OccupancyMap1 updated = mapper.updateLidars(map, DEG180,
                new Point2D.Float(), 0.4f, false,
                new Point2D.Float(), 0.2f, false);
        assertNotNull(updated);
        assertArrayEquals(new float[]{
                0, 0, i, 0, 0,
                0, 0, i, 0, 0,
                0, 0, i, 0, 0,
                0, 0, i, 0, 0,
                0, 0, 0, 0, 0,
        }, updated.lidarLogOdds());
    }

    @Test
    void testUpdateLidarNoSignal270() {
        OccupancyMap1 updated = mapper.updateLidars(map, DEG270,
                new Point2D.Float(), 0.4f, false,
                new Point2D.Float(), 0.2f, false);
        assertNotNull(updated);
        assertArrayEquals(new float[]{
                0, 0, 0, 0, 0,
                0, 0, 0, 0, 0,
                i, i, i, i, 0,
                0, 0, 0, 0, 0,
                0, 0, 0, 0, 0,
        }, updated.lidarLogOdds());
    }

    @Test
    void testUpdateLidarNoSignal90() {
        OccupancyMap1 updated = mapper.updateLidars(map, DEG90,
                new Point2D.Float(), 0.4f, false,
                new Point2D.Float(), 0.2f, false);
        assertNotNull(updated);
        assertArrayEquals(new float[]{
                0, 0, 0, 0, 0,
                0, 0, 0, 0, 0,
                0, i, i, i, i,
                0, 0, 0, 0, 0,
                0, 0, 0, 0, 0,
        }, updated.lidarLogOdds());
    }

    @Test
    void testUpdateLidarSignal0() {
        OccupancyMap1 updated = mapper.updateLidars(map, DEG0,
                new Point2D.Float(), 0.4f, true,
                new Point2D.Float(), 0.2f, true);
        assertNotNull(updated);
        assertArrayEquals(new float[]{
                0, 0, 0, 0, 0,
                0, 0, x, 0, 0,
                0, 0, i, 0, 0,
                0, 0, i, 0, 0,
                0, 0, x, 0, 0,
        }, updated.lidarLogOdds());
    }

    @Test
    void testUpdateLidarSignal180() {
        OccupancyMap1 updated = mapper.updateLidars(map, DEG180,
                new Point2D.Float(), 0.4f, true,
                new Point2D.Float(), 0.2f, true);
        assertNotNull(updated);
        assertArrayEquals(new float[]{
                0, 0, x, 0, 0,
                0, 0, i, 0, 0,
                0, 0, i, 0, 0,
                0, 0, x, 0, 0,
                0, 0, 0, 0, 0,
        }, updated.lidarLogOdds());
    }

    @Test
    void testUpdateLidarSignal270() {
        OccupancyMap1 updated = mapper.updateLidars(map, DEG270,
                new Point2D.Float(), 0.4f, true,
                new Point2D.Float(), 0.2f, true);
        assertNotNull(updated);
        assertArrayEquals(new float[]{
                0, 0, 0, 0, 0,
                0, 0, 0, 0, 0,
                x, i, i, x, 0,
                0, 0, 0, 0, 0,
                0, 0, 0, 0, 0,
        }, updated.lidarLogOdds());
    }

    @Test
    void testUpdateLidarSignal90() {
        OccupancyMap1 updated = mapper.updateLidars(map, DEG90,
                new Point2D.Float(), 0.4f, true,
                new Point2D.Float(), 0.2f, true);
        assertNotNull(updated);
        assertArrayEquals(new float[]{
                0, 0, 0, 0, 0,
                0, 0, 0, 0, 0,
                0, x, i, i, x,
                0, 0, 0, 0, 0,
                0, 0, 0, 0, 0,
        }, updated.lidarLogOdds());
    }

    @Test
    void testUpdateLidarSignalOutOfRange() {
        OccupancyMap1 updated = mapper.updateLidars(map, DEG90,
                new Point2D.Float(-1, 0), 2, true,
                new Point2D.Float(-1, 0), 2, true);
        assertNotNull(updated);
        assertArrayEquals(new float[]{
                0, 0, 0, 0, 0,
                0, 0, 0, 0, 0,
                i, i, i, i, i,
                0, 0, 0, 0, 0,
                0, 0, 0, 0, 0,
        }, updated.lidarLogOdds());
    }
}