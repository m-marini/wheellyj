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

package org.mmarini.wheelly.perception;

import com.fasterxml.jackson.databind.JsonNode;
import org.mmarini.wheelly.utils.Angle;
import org.mmarini.yaml.Locator;

import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.util.Arrays;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

import static java.lang.Math.PI;
import static java.lang.Math.clamp;
import static org.mmarini.wheelly.utils.Geometry.forEachSectorPoints;

/**
 * Updates and transforms occupancy grid maps using log-odds probability representation.
 * <p>
 * This record encapsulates the log-odds parameters used to integrate both LiDAR range
 * measurements via ray casting and physical bumper contact events, as well as to extract
 * local egocentric views from global maps.
 * </p>
 *
 * @param lidarLogOcc    the log-odds increment applied to a cell when a LiDAR obstacle is detected
 * @param lidarLogFree   the log-odds decrement applied to cells traversed by a free LiDAR ray
 * @param lidarLogMin    the minimum clamping threshold for LiDAR log-odds values (maximum certainty of free space)
 * @param lidarLogMax    the maximum clamping threshold for LiDAR log-odds values (maximum certainty of occupancy)
 * @param contactLogOcc  the log-odds increment applied to bumper arc cells when a physical contact is detected
 * @param contactLogFree the log-odds decrement applied to bumper arc cells when no contact is detected
 * @param contactLogMin  the minimum clamping threshold for contact log-odds values
 * @param contactLogMax  the maximum clamping threshold for contact log-odds values
 */
public record OccupancyMapper(float lidarLogOcc, float lidarLogFree, float lidarLogMin, float lidarLogMax,
                              float contactLogOcc, float contactLogFree, float contactLogMin, float contactLogMax) {
    public static final float DEFAULT_LIDAR_LOG_OCC = 0.7f;
    public static final float DEFAULT_LIDAR_LOG_FREE = -0.2f;
    public static final float DEFAULT_LIDAR_LOG_MIN = -3.5f;
    public static final float DEFAULT_LIDAR_LOG_MAX = 3.5f;
    public static final float DEFAULT_CONTACT_LOG_OCC = 2.5f;
    public static final float DEFAULT_CONTACT_LOG_FREE = -0.05f;
    public static final float DEFAULT_CONTACT_LOG_MIN = -3.5f;
    public static final float DEFAULT_CONTACT_LOG_MAX = 3.5f;

    /**
     * Default occupancy mapper configured with standard log-odds parameters for LiDAR
     * ({@code lidarLogOcc = 0.7f}, {@code lidarLogFree = -0.2f}, {@code lidarLogMin = -3.5f}, {@code lidarLogMax = 3.5f})
     * and bumper contacts
     * ({@code contactLogOcc = 2.5f}, {@code contactLogFree = -0.05f}, {@code contactLogMin = -3.5f}, {@code contactLogMax = 3.5f}).
     */
    public static final OccupancyMapper DEFAULT_OCCUPANCY_MAPPER = new OccupancyMapper(
            DEFAULT_LIDAR_LOG_OCC, DEFAULT_LIDAR_LOG_FREE, DEFAULT_LIDAR_LOG_MIN, DEFAULT_LIDAR_LOG_MAX,
            DEFAULT_CONTACT_LOG_OCC, DEFAULT_CONTACT_LOG_FREE, DEFAULT_CONTACT_LOG_MIN, DEFAULT_CONTACT_LOG_MAX);

    public static final String LIDAR_LOG_OCC_ID = "lidarLogOcc";
    public static final String LIDAR_LOG_FREE_ID = "lidarLogFree";
    public static final String LIDAR_LOG_MIN_ID = "lidarLogMin";
    public static final String LIDAR_LOG_MAX_ID = "lidarLogMax";
    public static final String CONTACT_LOG_OCC_ID = "contactLogOcc";
    public static final String CONTACT_LOG_FREE_ID = "contactLogFree";
    public static final String CONTACT_LOG_MIN_ID = "contactLogMin";
    public static final String CONTACT_LOG_MAX_ID = "contactLogMax";

    /**
     * Creates an {@code OccupancyMapper} instance from a JSON configuration node.
     * <p>
     * Reads the log-odds update parameters and clamping thresholds for both LiDAR and contact
     * sensors, falling back to the class default constants if any field is omitted.
     *
     * @param root    the root JSON document
     * @param locator the locator pointing to the mapper configuration within the document
     * @return a configured {@code OccupancyMapper} instance
     */
    public static OccupancyMapper create(JsonNode root, Locator locator) {
        float lidarLogOcc = (float) locator.path(LIDAR_LOG_OCC_ID).getNode(root).asDouble(DEFAULT_LIDAR_LOG_OCC);
        float lidarLogFree = (float) locator.path(LIDAR_LOG_FREE_ID).getNode(root).asDouble(DEFAULT_LIDAR_LOG_FREE);
        float lidarLogMin = (float) locator.path(LIDAR_LOG_MIN_ID).getNode(root).asDouble(DEFAULT_LIDAR_LOG_MIN);
        float lidarLogMax = (float) locator.path(LIDAR_LOG_MAX_ID).getNode(root).asDouble(DEFAULT_LIDAR_LOG_MAX);
        float contactLogOcc = (float) locator.path(CONTACT_LOG_OCC_ID).getNode(root).asDouble(DEFAULT_CONTACT_LOG_OCC);
        float contactLogFree = (float) locator.path(CONTACT_LOG_FREE_ID).getNode(root).asDouble(DEFAULT_CONTACT_LOG_FREE);
        float contactLogMin = (float) locator.path(CONTACT_LOG_MIN_ID).getNode(root).asDouble(DEFAULT_CONTACT_LOG_MIN);
        float contactLogMax = (float) locator.path(CONTACT_LOG_MAX_ID).getNode(root).asDouble(DEFAULT_CONTACT_LOG_MAX);
        return new OccupancyMapper(lidarLogOcc, lidarLogFree, lidarLogMin, lidarLogMax,
                contactLogOcc, contactLogFree, contactLogMin, contactLogMax);
    }

    /**
     * Generates an egocentric occupancy map centred on a specific pose by sampling a global map.
     * <p>
     * Cells in the resulting egocentric grid that fall outside the bounds of the source global map
     * are assigned the {@link #lidarLogMax} value (assumed occupied).
     * </p>
     *
     * @param map      the source global occupancy map
     * @param centre   the centre coordinates of the egocentric frame within the global map
     * @param dir      the orientation angle of the egocentric frame
     * @param topology the grid topology defining the layout and resolution of the resulting egocentric map
     * @return a new {@link OccupancyMap} aligned with the specified egocentric frame
     */
    public OccupancyMap egocentricMap(OccupancyMap map, Point2D.Float centre, Angle dir, SquareGridTopology topology) {
        SquareGridTopology mapTopology = map.topology();
        float[] mapLogOdds = map.lidarLogOdds();
        float[] mapContactLogOdds = map.contactsLogOdds();
        OccupancyMap result = OccupancyMap.create(topology);
        float[] egoLogOdds = result.lidarLogOdds();
        float[] egoContactLogOdds = result.contactsLogOdds();
        AffineTransform tr = AffineTransform.getTranslateInstance(centre.getX(), centre.getY());
        tr.rotate(-dir.toRad());
        for (int i = 0; i < egoLogOdds.length; i++) {
            Point2D.Float cellCenter = topology.location(i);
            assert cellCenter != null;
            tr.transform(cellCenter, cellCenter);
            int j = mapTopology.indexOf(cellCenter);
            egoLogOdds[i] = j >= 0
                    ? mapLogOdds[j] :
                    lidarLogMax;
            egoContactLogOdds[i] = j >= 0
                    ? mapContactLogOdds[j] :
                    contactLogMax;
        }
        return result;
    }

    /**
     * Updates the occupancy map by processing contact sensor readings (front and rear bumpers)
     * around a specified position.
     * <p>
     * The method evaluates two semicircular sectors (angular width of {@code PI}) centred at
     * {@code centre} with a radius of {@code distance}, oriented along {@code dir} (front sector)
     * and {@code dir.opposite()} (rear sector), respectively. Depending on the clearance flags,
     * it updates the contact log-odds values by adding {@code contactLogFree} for clear cells or
     * {@code contactLogOcc} for occupied cells. Each grid cell is updated at most once per call,
     * giving priority to front occupied cells if boundary cells overlap.
     *
     * @param map            the current occupancy map to update (remains unmodified)
     * @param centre         the central point from which the detection sectors are calculated
     * @param dir            the angle indicating the current forward heading
     * @param distance       the detection radius of the contact sensors
     * @param frontClearance {@code true} if the front sector is clear of obstacles,
     *                       {@code false} if a contact has been detected
     * @param rearClearance  {@code true} if the rear sector is clear of obstacles,
     *                       {@code false} if a contact has been detected
     * @return a new {@link OccupancyMap} instance containing the updated contact log-odds
     * and unchanged LiDAR log-odds
     */
    public OccupancyMap updateContacts(OccupancyMap map, Point2D.Float centre, Angle dir, float distance, boolean frontClearance, boolean rearClearance) {
        SquareGridTopology topology = map.topology();
        float[] contactsLogOdds = Arrays.copyOf(map.contactsLogOdds(), map.contactsLogOdds().length);
        boolean[] visited = new boolean[topology.numCells()];
        Consumer<Point2D.Float> clearConsumer = p -> {
            int i = topology.indexOf(p);
            if (i >= 0 && !visited[i]) {
                contactsLogOdds[i] = clamp(contactsLogOdds[i] + contactLogFree, contactLogMin, contactLogMax);
                visited[i] = true;
            }
        };
        Consumer<Point2D.Float> contactConsumer = p -> {
            int i = topology.indexOf(p);
            if (i >= 0 && !visited[i]) {
                contactsLogOdds[i] = clamp(contactsLogOdds[i] + contactLogOcc, contactLogMin, contactLogMax);
                visited[i] = true;
            }
        };

        if (!frontClearance) {
            forEachSectorPoints(centre, distance, dir, (float) PI, topology.resolution(), contactConsumer);
        }
        forEachSectorPoints(centre, distance, dir.opposite(), (float) PI, topology.resolution(),
                rearClearance ? clearConsumer : contactConsumer);
        if (frontClearance) {
            forEachSectorPoints(centre, distance, dir, (float) PI, topology.resolution(), clearConsumer);
        }
        return new OccupancyMap(topology, map.lidarLogOdds(), contactsLogOdds);
    }

    /**
     * Updates the LiDAR log-odds occupancy grid using new measurements from both front and rear LiDAR sensors.
     * <p>
     * For each sensor, a ray is traced along the beam trajectory using Bresenham's line algorithm.
     * Cells along the free path have their occupancy log-odds decreased by {@code lidarLogFree}, whereas
     * the terminal target cell has its log-odds increased by {@code lidarLogOcc} if an obstacle echo
     * ({@code frontSignal} or {@code rearSignal}) was detected. When both beams intersect the same cell,
     * the update is applied only once. All resulting log-odds values are clamped within
     * {@code [lidarLogMin, lidarLogMax]}.
     * </p>
     *
     * @param map           the current {@link OccupancyMap} to update
     * @param dir           the heading {@link Angle} of the robot (forward direction)
     * @param frontLocation the world coordinates of the front LiDAR sensor
     * @param frontDistance the measured distance along the front LiDAR beam
     * @param frontSignal   {@code true} if the front LiDAR detected an obstacle echo at {@code frontDistance};
     *                      {@code false} if the beam reached maximum range without a hit
     * @param rearLocation  the world coordinates of the rear LiDAR sensor
     * @param rearDistance  the measured distance along the rear LiDAR beam
     * @param rearSignal    {@code true} if the rear LiDAR detected an obstacle echo at {@code rearDistance};
     *                      {@code false} if the beam reached maximum range without a hit
     * @return a new {@link OccupancyMap} containing the updated LiDAR log-odds values and unchanged contact log-odds
     * @throws NullPointerException if {@code map}, {@code dir}, {@code frontLocation}, or {@code rearLocation} is null
     */
    public OccupancyMap updateLidars(OccupancyMap map, Angle dir,
                                     Point2D.Float frontLocation, float frontDistance, boolean frontSignal,
                                     Point2D.Float rearLocation, float rearDistance, boolean rearSignal) {
        float[] oddCells = Arrays.copyOf(map.lidarLogOdds(), map.lidarLogOdds().length);

        Point2D.Float frontTo = dir.at(frontLocation, frontDistance);
        int frontTarget = map.topology().indexOf(frontTo);

        boolean[] visited = new boolean[map.topology().numCells()];

        Point2D.Float rearTo = dir.opposite().at(rearLocation, rearDistance);
        int rearTarget = map.topology().indexOf(rearTo);
        IntConsumer consumer = i -> {
            if (!visited[i]) {
                float deltaLog = (i == frontTarget && frontSignal)
                        || (i == rearTarget && rearSignal)
                        ? lidarLogOcc
                        : lidarLogFree;
                oddCells[i] = clamp(oddCells[i] + deltaLog, lidarLogMin, lidarLogMax);
                visited[i] = true;
            }
        };
        map.topology().bresenham(frontLocation, frontTo, consumer);
        map.topology().bresenham(rearLocation, rearTo, consumer);

        return new OccupancyMap(map.topology(), oddCells, map.contactsLogOdds());
    }
}
