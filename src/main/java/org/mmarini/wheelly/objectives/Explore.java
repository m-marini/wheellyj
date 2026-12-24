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

package org.mmarini.wheelly.objectives;

import com.fasterxml.jackson.databind.JsonNode;
import org.mmarini.wheelly.gyms.RewardFunction;
import org.mmarini.wheelly.perception.OccupancyMap;
import org.mmarini.wheelly.utils.WheellyJsonSchemas;
import org.mmarini.yaml.Locator;

/**
 * The explore objective returns
 * a negative reward (-1) if the robot comes into contact with obstacles
 * otherwise returns a positive reward (0 ... 1)
 * the higher the number of known cells of the radar view
 * and whether it is moving forward
 * and whether the position of the proximity sensor is frontal in a given angle range
 */
public interface Explore {

    String SCHEMA_NAME = "https://mmarini.org/wheelly/objective-explore-schema-0.2";

    /**
     * Returns the function that fuzzy rewards explore behavior from configuration
     *
     * @param root    the root json document
     * @param locator the locator
     */
    static RewardFunction create(JsonNode root, Locator locator) {
        WheellyJsonSchemas.instance().validateOrThrow(locator.getNode(root), SCHEMA_NAME);
        double reward = locator.path("reward").getNode(root).asDouble(1d);
        return explore(reward);
    }

    /**
     * Creates a {@link RewardFunction} that incentivises exploring previously unknown areas
     * of the LiDAR occupancy grid.
     * <p>
     * The function compares the number of known cells (cells whose log-odds fall outside
     * the unknown threshold range) in the LiDAR occupancy map before and after a transition.
     * If the transition increases the total count of known cells, the specified positive
     * reward is granted; otherwise, {@code 0} is returned.
     * </p>
     *
     * @param reward the reward value granted when at least one new grid cell is discovered
     * @return a {@link RewardFunction} rewarding map exploration
     */
    static RewardFunction explore(double reward) {
        return (s0, a, s1) -> {
            OccupancyMap map0 = s0.worldModel().occupancyMap();
            OccupancyMap map1 = s0.worldModel().occupancyMap();
            int knownCell0Number = map0.countLidarCells((p, l) ->
                    !OccupancyMap.unknownCell(p, l));
            int knownCell1Number = map1.countLidarCells((p, l) ->
                    !OccupancyMap.unknownCell(p, l));
            return knownCell1Number > knownCell0Number
                    ? reward : 0;
        };
    }

}
