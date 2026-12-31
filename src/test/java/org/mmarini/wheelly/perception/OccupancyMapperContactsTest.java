package org.mmarini.wheelly.perception;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mmarini.wheelly.utils.Angle;

import java.awt.geom.Point2D;
import java.util.stream.Stream;

import static java.lang.Math.ceil;
import static java.lang.Math.max;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mmarini.wheelly.perception.OccupancyMapper.DEFAULT_OCCUPANCY_MAPPER;
import static org.mmarini.wheelly.perception.WorldModeller.DEFAULT_CONTACTS_LOG_ODD_SCALE;
import static org.mmarini.wheelly.perception.WorldModeller.DEFAULT_LIDAR_LOG_ODD_SCALE;

class OccupancyMapperContactsTest {

    public static final SquareGridTopology TOPOLOGY = SquareGridTopology.fromCentre(0, 0, 7, 0.2f);
    static final int i = DEFAULT_OCCUPANCY_MAPPER.contactLogFree();
    static final int I = DEFAULT_OCCUPANCY_MAPPER.contactLogMin();
    static final int x = DEFAULT_OCCUPANCY_MAPPER.contactLogOcc();
    static final int X = DEFAULT_OCCUPANCY_MAPPER.contactLogMax();

    public static Stream<Arguments> dataClampedUpdateContactsFront() {
        return Stream.of(
                Arguments.arguments(
                        // Case 1
                        new Point2D.Float(0, 0), 0, 0.4f, false, true,
                        new int[]{
                                0, 0, 0, 0, 0, 0, 0, // [0] -0.5
                                0, 0, I, I, I, 0, 0, // [7] -0.4
                                0, I, I, I, I, I, 0, // [14] -0.2
                                0, X, X, X, X, X, 0, // [21] 0.0
                                0, X, X, X, X, X, 0, // [28] 0.2
                                0, 0, X, X, X, 0, 0, // [35] 0.4
                                0, 0, 0, 0, 0, 0, 0  // [42] 0.5
                        })
        );
    }

    public static Stream<Arguments> dataDoubleUpdateContactsFront() {
        int i = OccupancyMapperContactsTest.i * 2;
        return Stream.of(
                Arguments.arguments(
                        // Case 1
                        new Point2D.Float(0, 0), 0, 0.4f, false, true,
                        new int[]{
                                0, 0, 0, 0, 0, 0, 0, // [0] -0.5
                                0, 0, i, i, i, 0, 0, // [7] -0.4
                                0, i, i, i, i, i, 0, // [14] -0.2
                                0, X, X, X, X, X, 0, // [21] 0.0
                                0, X, X, X, X, X, 0, // [28] 0.2
                                0, 0, X, X, X, 0, 0, // [35] 0.4
                                0, 0, 0, 0, 0, 0, 0  // [42] 0.5
                        })
        );
    }

    public static Stream<Arguments> dataUpdateContactsFront() {
        return Stream.of(
                Arguments.arguments(
                        // Case 1
                        new Point2D.Float(0, 0), 0, 0.4f, false, true,
                        new int[]{
                                0, 0, 0, 0, 0, 0, 0, // [0] -0.5
                                0, 0, i, i, i, 0, 0, // [7] -0.4
                                0, i, i, i, i, i, 0, // [14] -0.2
                                0, x, x, x, x, x, 0, // [21] 0.0
                                0, x, x, x, x, x, 0, // [28] 0.2
                                0, 0, x, x, x, 0, 0, // [35] 0.4
                                0, 0, 0, 0, 0, 0, 0  // [42] 0.5
                        }),
                Arguments.arguments(
                        // Case 2
                        new Point2D.Float(0, 0), 90, 0.4f, false, true,
                        new int[]{
                                0, 0, 0, 0, 0, 0, 0, // [0] -0.5
                                0, 0, i, x, x, 0, 0, // [7] -0.4
                                0, i, i, x, x, x, 0, // [14] -0.2
                                0, i, i, x, x, x, 0, // [21] 0.0
                                0, i, i, x, x, x, 0, // [28] 0.2
                                0, 0, i, x, x, 0, 0, // [35] 0.4
                                0, 0, 0, 0, 0, 0, 0  // [42] 0.5
                        }),
                Arguments.arguments(
                        // Case 3
                        new Point2D.Float(0, 0), 180, 0.4f, false, true,
                        new int[]{
                                0, 0, 0, 0, 0, 0, 0, // [0] -0.5
                                0, 0, x, x, x, 0, 0, // [7] -0.4
                                0, x, x, x, x, x, 0, // [14] -0.2
                                0, x, x, x, x, x, 0, // [21] 0.0
                                0, i, i, i, i, i, 0, // [28] 0.2
                                0, 0, i, i, i, 0, 0, // [35] 0.4
                                0, 0, 0, 0, 0, 0, 0  // [42] 0.5
                        }),
                Arguments.arguments(
                        // Case 4
                        new Point2D.Float(-0.4f, 0.2f), 180, 0.4f, false, true,
                        new int[]{
                                0, 0, 0, 0, 0, 0, 0, // [0] -0.5
                                0, 0, 0, 0, 0, 0, 0, // [7] -0.4
                                x, x, x, 0, 0, 0, 0, // [14] -0.2
                                x, x, x, x, 0, 0, 0, // [21] 0.0
                                x, x, x, x, 0, 0, 0, // [28] 0.2
                                i, i, i, i, 0, 0, 0, // [35] 0.4
                                i, i, i, 0, 0, 0, 0  // [42] 0.5
                        }),
                Arguments.arguments(
                        // Case 5
                        new Point2D.Float(-0.4f, 0.2f), 45, 0.4f, false, true,
                        new int[]{
                                0, 0, 0, 0, 0, 0, 0, // [0] -0.5
                                0, 0, 0, 0, 0, 0, 0, // [7] -0.4
                                i, i, i, 0, 0, 0, 0, // [14] -0.2
                                i, i, x, x, 0, 0, 0, // [21] 0.0
                                i, x, x, x, 0, 0, 0, // [28] 0.2
                                x, x, x, x, 0, 0, 0, // [35] 0.4
                                x, x, x, 0, 0, 0, 0  // [42] 0.5
                        }),
                Arguments.arguments(
                        // Case 6
                        new Point2D.Float(), 0, 0.4f, true, true,
                        new int[]{
                                0, 0, 0, 0, 0, 0, 0, // [0] -0.5
                                0, 0, i, i, i, 0, 0, // [7] -0.4
                                0, i, i, i, i, i, 0, // [14] -0.2
                                0, i, i, i, i, i, 0, // [21] 0.0
                                0, i, i, i, i, i, 0, // [28] 0.2
                                0, 0, i, i, i, 0, 0, // [35] 0.4
                                0, 0, 0, 0, 0, 0, 0  // [42] 0.5
                        }),
                Arguments.arguments(
                        // Case 7
                        new Point2D.Float(), 0, 0.4f, true, false,
                        new int[]{
                                0, 0, 0, 0, 0, 0, 0, // [0] -0.5
                                0, 0, x, x, x, 0, 0, // [7] -0.4
                                0, x, x, x, x, x, 0, // [14] -0.2
                                0, x, x, x, x, x, 0, // [21] 0.0
                                0, i, i, i, i, i, 0, // [28] 0.2
                                0, 0, i, i, i, 0, 0, // [35] 0.4
                                0, 0, 0, 0, 0, 0, 0  // [42] 0.5
                        }),
                Arguments.arguments(
                        // Case 8
                        new Point2D.Float(), 0, 0.4f, false, false,
                        new int[]{
                                0, 0, 0, 0, 0, 0, 0, // [0] -0.5
                                0, 0, x, x, x, 0, 0, // [7] -0.4
                                0, x, x, x, x, x, 0, // [14] -0.2
                                0, x, x, x, x, x, 0, // [21] 0.0
                                0, x, x, x, x, x, 0, // [28] 0.2
                                0, 0, x, x, x, 0, 0, // [35] 0.4
                                0, 0, 0, 0, 0, 0, 0  // [42] 0.5
                        })
        );
    }

    private OccupancyMap map;
    private OccupancyMapper mapper;

    @BeforeEach
    void setUp() {
        this.map = OccupancyMap.create(TOPOLOGY, DEFAULT_LIDAR_LOG_ODD_SCALE, DEFAULT_CONTACTS_LOG_ODD_SCALE);
        this.mapper = DEFAULT_OCCUPANCY_MAPPER;
    }

    @ParameterizedTest
    @MethodSource("dataClampedUpdateContactsFront")
    void testClampedUpdateContacts(Point2D.Float centre, int dirDeg, float distance, boolean frontClearance, boolean rearClearance, int[] expected) {
        Angle dir = Angle.fromDeg(dirDeg);
        int n = max((int) ceil((float)mapper.contactLogMax() / mapper.contactLogOcc()),
                (int) ceil((float)mapper.contactLogMin() / mapper.contactLogFree())) + 1;
        OccupancyMap updated = map;
        for (int i = 0; i < n; i++) {
            updated = mapper.updateContacts(updated, centre, dir, distance, frontClearance, rearClearance);
        }
        assertNotNull(updated);
        assertArrayEquals(expected, updated.contactsLogOdds());
    }

    @ParameterizedTest
    @MethodSource("dataDoubleUpdateContactsFront")
    void testDoubleUpdateContacts(Point2D.Float centre, int dirDeg, float distance, boolean frontClearance, boolean rearClearance, int[] expected) {
        Angle dir = Angle.fromDeg(dirDeg);
        OccupancyMap updated = mapper.updateContacts(map, centre, dir, distance, frontClearance, rearClearance);
        updated = mapper.updateContacts(updated, centre, dir, distance, frontClearance, rearClearance);
        assertNotNull(updated);
        assertArrayEquals(expected, updated.contactsLogOdds());
    }

    @ParameterizedTest
    @MethodSource("dataUpdateContactsFront")
    void testUpdateContacts(Point2D.Float centre, int dirDeg, float distance, boolean frontClearance, boolean rearClearance, int[] expected) {
        Angle dir = Angle.fromDeg(dirDeg);
        OccupancyMap updated = mapper.updateContacts(map, centre, dir, distance, frontClearance, rearClearance);
        assertNotNull(updated);
        assertArrayEquals(expected, updated.contactsLogOdds());
    }
}