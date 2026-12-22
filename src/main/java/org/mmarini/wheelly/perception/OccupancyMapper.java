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

import static java.lang.Math.clamp;


/**
 * Updates and transforms occupancy grid maps using log-odds probability representation.
 * <p>
 * This record encapsulates the log-odds parameters used to integrate sensor measurements
 * via ray casting and to extract local egocentric views from global maps.
 * </p>
 *
 * @param logOcc  the log-odds increment applied to a cell when an obstacle is detected
 * @param logFree the log-odds decrement applied to cells traversed by a free sensor ray
 * @param logMin  the minimum clamping threshold for log-odds values (representing maximum certainty of free space)
 * @param logMax  the maximum clamping threshold for log-odds values (representing maximum certainty of occupancy)
 */
public record OccupancyMapper(float logOcc, float logFree, float logMin, float logMax) {

    /**
     * Default occupancy mapper configured with standard log-odds parameters
     * ({@code logOcc = 0.7f}, {@code logFree = -0.45f}, {@code logMin = -3.5f}, {@code logMax = 3.5f}).
     */
    public static final OccupancyMapper DEFAULT_OCCUPANCY_MAPPER = new OccupancyMapper(0.7f, -0.45f, -3.5f, 3.5f);

    /**
     * Generates an egocentric occupancy map centred on a specific pose by sampling a global map.
     * <p>
     * Cells in the resulting egocentric grid that fall outside the bounds of the source global map
     * are assigned the {@link #logMax} value (assumed occupied).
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
        OccupancyMap result = OccupancyMap.empty(topology);
        float[] egoLogOdds = result.lidarLogOdds();
        AffineTransform tr = AffineTransform.getTranslateInstance(centre.getX(), centre.getY());
        tr.rotate(-dir.toRad());
        for (int i = 0; i < egoLogOdds.length; i++) {
            Point2D cellCenter = topology.location(i);
            tr.transform(cellCenter, cellCenter);
            int j = mapTopology.indexOf(cellCenter);
            egoLogOdds[i] = j >= 0
                    ? mapLogOdds[j] :
                    logMax;
        }
        return result;
    }

    /**
     * Updates an occupancy map by casting a single sensor ray and adjusting cell log-odds along its path.
     * <p>
     * Cells traversed along the ray are updated with {@link #logFree}. If {@code signal} is {@code true},
     * the terminal cell at the given {@code distance} is instead updated with {@link #logOcc}.
     * All updated values are clamped between {@link #logMin} and {@link #logMax}.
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
                                ? logOcc
                                : logFree),
                        logMin, logMax));
        return new OccupancyMap(map.topology(), oddCells);
    }
}
