package starlightrescue;

import java.awt.image.BufferedImage;

/**
 * A planet that turns on its axis: a flat map (longitude across, latitude down) wrapped
 * round a sphere of radius r, lit by a sun that stays put while the surface turns under it.
 *
 * Where each pixel of the disc lands on the map, and how brightly it is lit, is worked
 * out once. Turning the globe only slides the map under those pixels, so a new picture
 * costs one look-up per pixel, and it is only made when the map has moved by half a
 * column (see image).
 *
 * Used by the scenery behind the battles: the Earth, the Moon and the ringed giant.
 */
final class Globe {

    private final int[] map;
    private final int mapWidth;
    private final int size;                 // the picture is size x size (2r)

    // One entry for each pixel inside the disc
    private final int[] pixel;              // where it is in the picture
    private final int[] row;                // the map row it shows, times the map width
    private final int[] column;             // the map column it shows, in half columns
    private final int[] light;              // how lit it is, 0 - 256
    private final int[] alpha;              // 255, or less at a soft rim

    private final int[] pixels;
    private final BufferedImage image;
    private int shown = -1;                 // the turn (in half columns) the picture shows

    /**
     * @param map       the surface, mapWidth across and mapHeight down (0xRRGGBB colours)
     * @param r         the radius in pixels
     * @param lx,ly,lz  the sun's direction (x right, y down, z towards you)
     * @param ambient   how bright the night side is (0 - 1)
     * @param power     how the light falls off towards the edge of day (1 = evenly)
     * @param rimFade   how sharply the rim fades out (0 = a hard edge)
     */
    Globe(int[] map, int mapWidth, int mapHeight, int r,
          double lx, double ly, double lz, double ambient, double power, double rimFade) {

        this.map = map;
        this.mapWidth = mapWidth;
        this.size = 2 * r;

        double length = Math.sqrt(lx * lx + ly * ly + lz * lz);
        lx /= length;
        ly /= length;
        lz /= length;

        int[] p = new int[size * size];
        int[] rw = new int[size * size];
        int[] col = new int[size * size];
        int[] lit = new int[size * size];
        int[] al = new int[size * size];
        int n = 0;

        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                double dx = (x + 0.5 - r) / r;
                double dy = (y + 0.5 - r) / r;
                double d2 = dx * dx + dy * dy;
                if (d2 > 1) {
                    continue;
                }
                double dz = Math.sqrt(1 - d2);

                double longitude = Math.atan2(dx, dz);              // -pi/2 .. pi/2 on the side you see
                double latitude = Math.asin(dy);                    // -pi/2 (top) .. pi/2 (bottom)
                int mx = (int) Math.floor((longitude / (2 * Math.PI) + 0.5) * mapWidth * 2);
                int my = Math.min(mapHeight - 1, (int) ((latitude / Math.PI + 0.5) * mapHeight));

                double sun = Math.max(0, dx * lx + dy * ly + dz * lz);
                double shade = ambient + (1 - ambient) * Math.pow(sun, power);

                p[n] = y * size + x;
                rw[n] = my * mapWidth;
                col[n] = Math.floorMod(mx, mapWidth * 2);
                lit[n] = (int) Math.round(256 * Math.min(1.2, shade));
                al[n] = rimFade <= 0 ? 255 : (int) (255 * Math.min(1, (1 - d2) * rimFade));
                n++;
            }
        }

        pixel = java.util.Arrays.copyOf(p, n);
        row = java.util.Arrays.copyOf(rw, n);
        column = java.util.Arrays.copyOf(col, n);
        light = java.util.Arrays.copyOf(lit, n);
        alpha = java.util.Arrays.copyOf(al, n);

        pixels = new int[size * size];
        image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
    }

    /** The radius in pixels. */
    int radius() {
        return size / 2;
    }

    /**
     * The globe turned a share of the way round (0 - 1, wrapping), as a picture 2r across
     * with transparent corners. It is the same picture each time, redrawn only when it has moved.
     */
    BufferedImage image(double turn) {

        int halves = mapWidth * 2;
        int offset = Math.floorMod((int) Math.floor(turn * halves), halves);
        if (offset == shown) {
            return image;
        }
        shown = offset;

        for (int i = 0; i < pixel.length; i++) {
            int mx = ((column[i] - offset + halves) % halves) >> 1;      // the surface moves left to right, west to east
            int colour = map[row[i] + mx];
            int k = light[i];
            int red = Math.min(255, (((colour >> 16) & 255) * k) >> 8);
            int green = Math.min(255, (((colour >> 8) & 255) * k) >> 8);
            int blue = Math.min(255, ((colour & 255) * k) >> 8);
            pixels[pixel[i]] = (alpha[i] << 24) | (red << 16) | (green << 8) | blue;
        }
        image.getRaster().setDataElements(0, 0, size, size, pixels);
        return image;
    }

    /** How far round a globe has turned after this many ticks, turning once every period ticks. */
    static double turn(int tick, int period) {
        return Math.floorMod(tick, period) / (double) period;
    }
}
