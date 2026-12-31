/*
 * Copyright (c) 2025-2026 Marco Marini, marco.marini@mmarini.org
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

import org.mmarini.wheelly.robots.RobotSpec;

import java.util.Objects;

import static java.util.Objects.requireNonNull;

/**
 * Encapsulates the structural and scaling specifications of a world model.
 *
 * @param robotSpec           the physical and kinematic specification of the robot (may be {@code null})
 * @param mapTopology         the grid topology defining the global occupancy map
 * @param egocentricTopology  the grid topology defining the robot-relative egocentric occupancy map
 * @param lidarLogOddScale    the scaling factor converting LiDAR log-odds units to internal integer values
 * @param contactsLogOddScale the scaling factor converting contact-sensor log-odds units to internal integer values
 */
public record WorldModelSpec(RobotSpec robotSpec, SquareGridTopology mapTopology,
                             SquareGridTopology egocentricTopology, float lidarLogOddScale, float contactsLogOddScale) {

    /**
     * Compact constructor validating that the map and egocentric grid topologies are non-null.
     *
     * @throws NullPointerException if {@code mapTopology} or {@code egocentricTopology} is {@code null}
     */
    public WorldModelSpec {
        requireNonNull(mapTopology);
        requireNonNull(egocentricTopology);
    }

    /**
     * Returns a {@link WorldModelSpec} configured with the given robot specification.
     *
     * @param robotSpec the non-null robot specification to assign
     * @return this instance if {@code robotSpec} equals the current specification, or a new
     * {@link WorldModelSpec} instance otherwise
     * @throws NullPointerException if {@code robotSpec} is {@code null}
     */
    public WorldModelSpec setRobotSpec(RobotSpec robotSpec) {
        return Objects.equals(requireNonNull(robotSpec), this.robotSpec)
                ? this
                : new WorldModelSpec(robotSpec, mapTopology, egocentricTopology, lidarLogOddScale, contactsLogOddScale);
    }
}
