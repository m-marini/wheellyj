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

import org.mmarini.wheelly.utils.Angle;

import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.util.Arrays;
import java.util.function.IntConsumer;
import java.util.stream.IntStream;

import static java.lang.Math.PI;
import static java.lang.Math.clamp;
import static org.mmarini.wheelly.utils.Geometry.arcPoints;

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
    /**
     * Default occupancy mapper configured with standard log-odds parameters for LiDAR
     * ({@code lidarLogOcc = 0.7f}, {@code lidarLogFree = -0.45f}, {@code lidarLogMin = -3.5f}, {@code lidarLogMax = 3.5f})
     * and bumper contacts
     * ({@code contactLogOcc = 2.5f}, {@code contactLogFree = -0.05f}, {@code contactLogMin = -3.5f}, {@code contactLogMax = 3.5f}).
     */
    public static final OccupancyMapper DEFAULT_OCCUPANCY_MAPPER = new OccupancyMapper(
            0.7f, -0.45f, -3.5f, 3.5f,
            2.5f, -0.05f, -3.5f, 3.5f);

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
    public OccupancyMap egocentricMap(OccupancyMap map, Point2D centre, Angle dir, GridTopology topology) {
        GridTopology mapTopology = map.topology();
        float[] mapLogOdds = map.lidarLogOdds();
        float[] mapContactLogOdds = map.contactsLogOdds();
        OccupancyMap result = OccupancyMap.empty(topology);
        float[] egoLogOdds = result.lidarLogOdds();
        float[] egoContactLogOdds = result.contactsLogOdds();
        AffineTransform tr = AffineTransform.getTranslateInstance(centre.getX(), centre.getY());
        tr.rotate(-dir.toRad());
        for (int i = 0; i < egoLogOdds.length; i++) {
            Point2D cellCenter = topology.location(i);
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
     * Updates the contact occupancy layer of a map based on front and rear bumper clearance states.
     * <p>
     * Evaluates semicircular arcs of radius {@code distance} centred at {@code centre} in the forward
     * ({@code dir}) and backward ({@code dir.opposite()}) directions. If a bumper indicates clearance
     * ({@code true}), the corresponding cells are adjusted by {@link #contactLogFree}; otherwise,
     * they are incremented by {@link #contactLogOcc}. Resulting values are clamped between
     * {@link #contactLogMin} and {@link #contactLogMax}.
     * </p>
     *
     * @param map            the initial occupancy map to update
     * @param centre         the centre coordinates of the robot in the global frame
     * @param dir            the forward orientation angle of the robot
     * @param distance       the radial distance from the centre to the front and rear bumper arcs
     * @param frontClearance {@code true} if the front bumper detects no obstacle; {@code false} if a contact occurred
     * @param rearClearance  {@code true} if the rear bumper detects no obstacle; {@code false} if a contact occurred
     * @return a new {@link OccupancyMap} containing the updated contact log-odds values
     */
    public OccupancyMap updateContacts(OccupancyMap map, Point2D centre, Angle dir, double distance, boolean frontClearance, boolean rearClearance) {
        GridTopology topology = map.topology();
        float[] contactsLogOdds = Arrays.copyOf(map.contactsLogOdds(), map.contactsLogOdds().length);
        IntStream frontCells = topology.indicesByPoints(arcPoints(centre, distance, dir, PI, topology.cellSize()));
        IntStream rearCells = topology.indicesByPoints(arcPoints(centre, distance, dir.opposite(), PI, topology.cellSize()));
        IntConsumer clearConsumer = i -> contactsLogOdds[i] += contactLogFree;
        IntConsumer contactConsumer = i -> contactsLogOdds[i] += contactLogOcc;
        frontCells.forEach(frontClearance ? clearConsumer : contactConsumer);
        rearCells.forEach(rearClearance ? clearConsumer : contactConsumer);
        for (int i = 0; i < contactsLogOdds.length; i++) {
            contactsLogOdds[i] = clamp(contactsLogOdds[i], contactLogMin, contactLogMax);
        }
        return new OccupancyMap(topology, map.lidarLogOdds(), contactsLogOdds);
    }

    /**
     * Updates an occupancy map by casting a single sensor ray and adjusting cell log-odds along its path.
     * <p>
     * Cells traversed along the ray are updated with {@link #lidarLogFree}. If {@code signal} is {@code true},
     * the terminal cell at the given {@code distance} is instead updated with {@link #lidarLogOcc}.
     * All updated values are clamped between {@link #lidarLogMin} and {@link #lidarLogMax}.
     * </p>
     *
     * @param map      the initial occupancy map to update
     * @param from     the starting coordinates of the sensor ray
     * @param dir      the direction angle of the sensor ray
     * @param distance the measured distance along the ray
     * @param signal   {@code true} if an obstacle hit was detected at the end of the ray; {@code false} otherwise
     * @return a new {@link OccupancyMap} containing the updated log-odds values
     */
    public OccupancyMap updateRay(OccupancyMap map, Point2D from, Angle dir, double distance, boolean signal) {
        Point2D to = dir.at(from, distance);
        int last = map.topology().indexOf(to);
        float[] oddCells = Arrays.copyOf(map.lidarLogOdds(), map.lidarLogOdds().length);
        map.topology().bresenham(from, to, i ->
                oddCells[i] = clamp(oddCells[i] + (i == last && signal
                                ? lidarLogOcc
                                : lidarLogFree),
                        lidarLogMin, lidarLogMax));
        return new OccupancyMap(map.topology(), oddCells, oddCells);
    }
}
