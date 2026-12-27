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

package org.mmarini.wheelly.swing;

import org.mmarini.wheelly.perception.GridTopology;
import org.mmarini.wheelly.perception.OccupancyMap;
import org.mmarini.wheelly.perception.OccupancyMap1;
import org.mmarini.wheelly.perception.SquareGridTopology;

import javax.swing.*;
import java.awt.*;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.util.Collection;

import static java.lang.Math.min;
import static org.mmarini.wheelly.swing.BaseShape.*;
import static org.mmarini.wheelly.swing.EnvironmentPanel.DEFAULT_MARKER_SIZE;
import static org.mmarini.wheelly.swing.Utils.DEFAULT_WORLD_SIZE;
import static org.mmarini.wheelly.swing.Utils.GRID_SIZE;
import static org.mmarini.wheelly.utils.Angle.DEG0;

/**
 * The canvas with environment display
 */
public class GridPanel extends JComponent {
    public static final int DEFAULT_WINDOW_SIZE = 400;
    static final float DEFAULT_SCALE = DEFAULT_WINDOW_SIZE / DEFAULT_WORLD_SIZE / 2;

    /**
     * Return cell points with the colour
     *
     * @param map the grid map
     */
    private static BaseShape createMap(OccupancyMap map) {
        return map != null
                ? createMapShape(map)
                : null;
    }

    /**
     * Return cell points with the colour
     *
     * @param map the grid map
     */
    private static BaseShape createMap(OccupancyMap1 map) {
        return map != null
                ? createMapShape(map)
                : null;
    }

    private final float markerSize;
    private final Point2D centerLocation;
    private final BaseShape robotShape;
    private float scale;
    private BaseShape gridShape;
    private BaseShape map;
    private BaseShape markers;

    /**
     * Creates the radar panel
     */
    public GridPanel() {
        setBackground(Color.BLACK);
        setForeground(Color.WHITE);
        setFont(Font.decode("Monospaced"));
        scale = DEFAULT_SCALE;
        markerSize = DEFAULT_MARKER_SIZE;
        centerLocation = new Point2D.Float();
        setPreferredSize(new Dimension(DEFAULT_WINDOW_SIZE, DEFAULT_WINDOW_SIZE));
        this.robotShape = BaseShape.createRobotShape(new Point2D.Float(), DEG0);
    }

    /**
     * Returns the base transformation to apply to the graphic to draw a shape in world coordinate
     */
    protected AffineTransform createBaseTransform() {
        Dimension size = getSize();
        AffineTransform result = AffineTransform.getTranslateInstance((float) size.width / 2, (float) size.height / 2);
        double scale = min(size.height, size.width) / (3 + 0.2) / 2;
        result.scale(scale, -scale);
        result.translate(-centerLocation.getX(), -centerLocation.getY());
        return result;
    }

    /**
     * Returns the world coordinate graphics from awt graphics
     *
     * @param graphics the awt graphics
     */
    protected Graphics2D createWorldGraphics(Graphics graphics) {
        Graphics2D result = (Graphics2D) graphics.create();
        result.transform(createBaseTransform());
        return result;
    }

    /**
     * Returns the scale
     */
    public float getScale() {
        return scale;
    }

    /**
     * Sets the scale
     *
     * @param scale the scale
     */
    public void setScale(float scale) {
        this.scale = scale;
        repaint();
    }

    /**
     * Returns radar map
     */
    protected BaseShape map() {
        return map;
    }

    public void occupancyMap(OccupancyMap map) {
        setMap(createMap(map));
        GridTopology topology = map.topology();
        setGridShape(topology, GRID_SIZE);
        setPreferredSize(new Dimension(
                (int) (getScale() * topology.width() / topology.cellSize() / DEFAULT_WORLD_SIZE),
                (int) (getScale() * topology.height() / topology.cellSize() / DEFAULT_WORLD_SIZE)));
        repaint();
    }

    public void occupancyMap(OccupancyMap1 map) {
        setMap(createMap(map));
        SquareGridTopology topology = map.topology();
        setGridShape(topology, GRID_SIZE);
        int size = (int) (getScale() * topology.dimension() / topology.resolution() / DEFAULT_WORLD_SIZE);
        setPreferredSize(new Dimension(size, size));
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Dimension size = getSize();
        g.setColor(getBackground());
        g.fillRect(0, 0, size.width, size.height);
        Graphics2D gr = createWorldGraphics(g);
        AffineTransform base = gr.getTransform();
        if (gridShape != null) {
            gridShape.paint(gr);
        }
        gr.setTransform(base);
        if (map != null) {
            map.paint(gr);
        }
        if (markers != null) {
            markers.paint(gr);
        }
        if (robotShape != null) {
            robotShape.paint(gr);
        }
    }

    /**
     * Set the grid shape
     *
     * @param gridShape the grid shape
     */
    public void setGridShape(BaseShape gridShape) {
        this.gridShape = gridShape;
        repaint();
    }

    /**
     * Set the grid shape
     *
     * @param topology the topology
     */
    public void setGridShape(GridTopology topology, float gridSize) {
        setGridShape(BaseShape.createGridShape(topology, gridSize));
    }

    /**
     * Set the grid shape
     *
     * @param topology the topology
     */
    public void setGridShape(SquareGridTopology topology, float gridSize) {
        setGridShape(BaseShape.createGridShape(topology, gridSize));
    }

    /**
     * Sets the radar map
     *
     * @param map the map shape
     */
    protected void setMap(BaseShape map) {
        this.map = map;
        repaint();
    }

    /**
     * Sets the markers
     *
     * @param markers the markers
     */
    public void setMarkers(Collection<Point2D> markers) {
        this.markers = new CompositeShape(markers.stream()
                .map(marker -> createCircle(LABELED_COLOR, BORDER_STROKE, true, marker, markerSize / 2))
                .toArray(BaseShape[]::new));
        repaint();
    }
}

