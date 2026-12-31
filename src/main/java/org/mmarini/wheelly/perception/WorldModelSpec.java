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
 * World model specifications.
 *
 * @param robotSpec          the robot specification (may be null)
 * @param mapTopology        the map grid topology
 * @param egocentricTopology the egocentric grid topology
 */
public record WorldModelSpec(RobotSpec robotSpec, SquareGridTopology mapTopology,
                             SquareGridTopology egocentricTopology) {

    /**
     * Creates a {@link WorldModelSpec} instance validating non-null topologies.
     *
     * @param robotSpec          the robot specification (may be null)
     * @param mapTopology        the map grid topology
     * @param egocentricTopology the egocentric grid topology
     * @throws NullPointerException if {@code mapTopology} or {@code egocentricTopology} is null
     */
    public WorldModelSpec {
        requireNonNull(mapTopology);
        requireNonNull(egocentricTopology);
    }

    /**
     * Returns the world model specification with the given robot specification.
     *
     * @param robotSpec the robot specification
     * @return the updated world model specification
     */
    public WorldModelSpec setRobotSpec(RobotSpec robotSpec) {
        return Objects.equals(requireNonNull(robotSpec), this.robotSpec)
                ? this
                : new WorldModelSpec(robotSpec, mapTopology, egocentricTopology);
    }
}
