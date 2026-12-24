package org.mmarini.wheelly.perception;

public record GridCollisionChecker(
        int width,
        int height,
        float resolution, // es. 0.05 metri per cella
        float[][] distanceMap) {
    /**
     * Calcola la Distance Transform Euclidea esatta in tempo O(width * height)
     * (Algoritmo di Felzenszwalb & Huttenlocher)
     */
    private static float[][] computeEuclideanDistanceTransform(boolean[][] grid, float resolution) {
        int height = grid.length;
        int width = grid[0].length;
        float max = Float.MAX_VALUE;
        float[][] dt = new float[height][width];

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                dt[y][x] = grid[y][x] ? 0 : max;
            }
        }

        // Passata lungo le colonne
        float[] f = new float[Math.max(width, height)];
        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) f[y] = dt[y][x];
            float[] d = edt1D(f, height);
            for (int y = 0; y < height; y++) dt[y][x] = d[y];
        }

        // Passata lungo le righe e conversione in unità metriche
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) f[x] = dt[y][x];
            float[] d = edt1D(f, width);
            for (int x = 0; x < width; x++) {
                dt[y][x] = (float) (Math.sqrt(d[x]) * resolution);
            }
        }
        return dt;
    }

    /**
     * @param occupiedGrid Griglia booleana [y][x], true = ostacolo
     * @param resolution   Dimensione fisica di una cella (es. metri/cella)
     */
    public static GridCollisionChecker create(boolean[][] occupiedGrid, float resolution) {
        float[][] distanceMap = computeEuclideanDistanceTransform(occupiedGrid, resolution);
        return new GridCollisionChecker(occupiedGrid[0].length,
                occupiedGrid.length,
                resolution,
                distanceMap);
    }

    private static float[] edt1D(float[] f, int n) {
        float[] d = new float[n];
        int[] v = new int[n];
        double[] z = new double[n + 1];
        int k = 0;
        v[0] = 0;
        z[0] = Float.NEGATIVE_INFINITY;
        z[1] = Float.POSITIVE_INFINITY;

        for (int q = 1; q < n; q++) {
            double s = ((f[q] + q * q) - (f[v[k]] + v[k] * v[k])) / (2.0 * q - 2.0 * v[k]);
            while (s <= z[k]) {
                k--;
                s = ((f[q] + q * q) - (f[v[k]] + v[k] * v[k])) / (2.0 * q - 2.0 * v[k]);
            }
            k++;
            v[k] = q;
            z[k] = s;
            z[k + 1] = Float.POSITIVE_INFINITY;
        }

        k = 0;
        for (int q = 0; q < n; q++) {
            while (z[k + 1] < q) k++;
            float dx = q - v[k];
            d[q] = dx * dx + f[v[k]];
        }
        return d;
    }

    float[][] distance() {
        return distanceMap;
    }

    private boolean isCellBlocked(int x, int y, float margin) {
        // Considera fuori mappa come collisione
        if (x < 0 || x >= width || y < 0 || y >= height) {
            return true;
        }
        return distanceMap[y][x] <= margin;
    }

    /**
     * Verifica se il segmento tra (x0, y0) e (x1, y1) (in coordinate mondo)
     * passa a distanza <= margin da un ostacolo.
     */
    public boolean isTrajectoryColliding(double x0, double y0, double x1, double y1, float margin) {
        // Converti coordinate mondo in coordinate continue di griglia
        double gx0 = x0 / resolution;
        double gy0 = y0 / resolution;
        double gx1 = x1 / resolution;
        double gy1 = y1 / resolution;

        int x = (int) Math.floor(gx0);
        int y = (int) Math.floor(gy0);
        int endX = (int) Math.floor(gx1);
        int endY = (int) Math.floor(gy1);

        double dx = gx1 - gx0;
        double dy = gy1 - gy0;

        int stepX = Integer.compare((int) Math.signum(dx), 0);
        int stepY = Integer.compare((int) Math.signum(dy), 0);

        double tDeltaX = (stepX != 0) ? Math.abs(1.0 / dx) : Double.POSITIVE_INFINITY;
        double tDeltaY = (stepY != 0) ? Math.abs(1.0 / dy) : Double.POSITIVE_INFINITY;

        double tMaxX = (stepX > 0) ? (Math.floor(gx0) + 1.0 - gx0) * tDeltaX : (gx0 - Math.floor(gx0)) * tDeltaX;
        double tMaxY = (stepY > 0) ? (Math.floor(gy0) + 1.0 - gy0) * tDeltaY : (gy0 - Math.floor(gy0)) * tDeltaY;
        if (stepX == 0) tMaxX = Double.POSITIVE_INFINITY;
        if (stepY == 0) tMaxY = Double.POSITIVE_INFINITY;

        // Attraversamento Amanatides & Woo
        while (true) {
            if (isCellBlocked(x, y, margin)) {
                return true;
            }
            if (x == endX && y == endY) {
                break;
            }
            if (tMaxX < tMaxY) {
                tMaxX += tDeltaX;
                x += stepX;
            } else {
                tMaxY += tDeltaY;
                y += stepY;
            }
        }
        return false;
    }
}
