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

public record OccupancyMapper(float logOcc, float logFree, float logMin, float logMax) {
    public static final OccupancyMapper DEFAULT_OCCUPANCY_MAPPER = new OccupancyMapper(0.7f, -0.45f, -3.5f, 3.5f);

    public OccupancyMap egocentricMap(OccupancyMap map, Point2D centre, Angle dir, GridTopology topology) {
        GridTopology mapTopology = map.topology();
        float[] mapLogOdds = map.logOdds();
        OccupancyMap result = OccupancyMap.empty(topology);
        float[] egoLogOdds = result.logOdds();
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

    public OccupancyMap updateRay(OccupancyMap map, Point2D from, Angle dir, double distance, boolean signal) {
        Point2D to = dir.at(from, distance);
        int last = map.topology().indexOf(to);
        float[] oddCells = Arrays.copyOf(map.logOdds(), map.logOdds().length);
        map.topology().bresenham(from, to, i ->
                oddCells[i] = clamp(oddCells[i] + (i == last && signal
                                ? logOcc
                                : logFree),
                        logMin, logMax));
        return new OccupancyMap(map.topology(), oddCells);
    }
}
