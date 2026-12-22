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

package org.mmarini.wheelly.perception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static java.util.Objects.requireNonNull;

public record OccupancyMap(GridTopology topology, float[] logOdds) {
    private static final Logger logger = LoggerFactory.getLogger(OccupancyMap.class);

    /**
     * Returns the empty radar map
     *
     * @param topology the grid topology
     */
    public static OccupancyMap empty(GridTopology topology) {
        float[] logOdds = new float[topology.width() * topology.height()];
        return new OccupancyMap(topology, logOdds);
    }

    public OccupancyMap {
        requireNonNull(topology);
        requireNonNull(logOdds);
    }

    public float[] prob() {
        float[] p = new float[logOdds.length];
        for (int i = 0; i < p.length; i++) {
            p[i] = 1.0f / (1.0f + (float) Math.exp(-logOdds[i]));
        }
        return p;
    }
}
