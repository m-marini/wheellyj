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

package org.mmarini.wheelly.engines;

import org.mmarini.wheelly.perception.WorldModelBuilder;

import java.awt.geom.Point2D;

public class ProcessorContextBuilder extends WorldModelBuilder<ProcessorContextBuilder> {
    public static final int RADAR_WIDTH = 125;
    public static final int RADAR_HEIGHT = 125;
    public static final double RADAR_GRID = 0.1;

    public ProcessorContextBuilder() {
        radarSize(RADAR_WIDTH, RADAR_HEIGHT)
                .radarGridSize(RADAR_GRID);
    }

    public ProcessorContextBuilder(double robotX, double robotY, int robotDeg, int headDeg) {
        this();
        robotLocation(new Point2D.Double(robotX, robotY))
                .robotDir(robotDeg)
                .headAngle(headDeg);
    }


    public ProcessorContextApi build() {
        return new MockProcessorContext(buildWorldModel());
    }

    public ProcessorContextBuilder robotLocation(double robotX, double robotY) {
        return robotLocation(new Point2D.Double(robotX, robotY));
    }
}
