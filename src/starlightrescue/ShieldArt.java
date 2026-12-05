package starlightrescue;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;

/**
 * The ship's shield, drawn as a pixel-art force field to match the sprites.
 *
 * A honeycomb of energy hugs the ship, brighter towards its rim. The rim is thickest
 * and brightest at the front, where the shots come from. A band of light sweeps across
 * it from front to back, and sparks run round its edge. When the shield is about to
 * run out it flickers, faster and faster; when it stops a hit it shatters into pieces.
 * Overdrive's shield is gold.
 *
 * Each shield pixel is 2 x 2 screen pixels, like the ships, aliens and bosses.
 */
final class ShieldArt {

    private ShieldArt() { }

    static final int PX = 2;
    static final int WARN_TICKS = 150;        // the last 2.5 seconds: it flickers
    static final int BREAK_TICKS = 26;        // how long the pieces fly when it breaks
    static final int PAD_X = 16;              // how far the shield reaches past the ship's picture
    static final int PAD_Y = 12;

    private static final double CELL = 4.0;   // the honeycomb's cells, in shield pixels
    private static final BasicStroke RING = new BasicStroke(2f);

    /** The pictures of each shield size: [0] the force field, [1] its honeycomb lit up. */
    private static final Map<String, BufferedImage[]> CACHE = new HashMap<>();

    /** The shield's colours: dark rim, main, bright. Cyan, or gold for overdrive. */
    static Color[] colours(boolean gold) {
        return gold
            ? new Color[]{new Color(150, 90, 10), new Color(255, 196, 60), new Color(255, 246, 200)}
            : new Color[]{new Color(20, 80, 150), new Color(70, 210, 255), new Color(210, 250, 255)};
    }

    /**
     * Draws the shield round a ship centred on cx, cy whose picture is w x h (the shield
     * reaches a little past it). ticksLeft is how long a timed shield has left.
     */
    static void draw(Graphics2D g, int cx0, int cy0, int w, int h, int tick, int ticksLeft, boolean gold) {

        // Running out: it flickers, faster near the end
        if (!gold && ticksLeft > 0 && ticksLeft < WARN_TICKS) {
            int rate = (ticksLeft < 60) ? 3 : 6;
            if ((tick / rate) % 2 == 0) {
                return;
            }
        }

        BufferedImage[] pictures = pictures(w, h, gold);
        int sw = pictures[0].getWidth() * PX;
        int sh = pictures[0].getHeight() * PX;
        int sx = snap(cx0 - sw / 2.0);
        int sy = snap(cy0 - sh / 2.0);

        Graphics2D s = (Graphics2D) g.create();
        s.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);

        // The field, gently pulsing
        float pulse = 0.78f + 0.22f * (float) Math.sin(tick * 0.12);
        s.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, pulse));
        s.drawImage(pictures[0], sx, sy, sw, sh, null);

        // A band of light sweeping across the honeycomb, from the front to the back
        int band = sx + sw - ((tick * 3) % (sw + 40));
        s.setComposite(AlphaComposite.SrcOver);
        s.clipRect(band, sy, 12, sh);
        s.drawImage(pictures[1], sx, sy, sw, sh, null);
        s.dispose();

        // Sparks running round the rim, each with a short trail
        Color[] c = colours(gold);
        double cx = sx + sw / 2.0;
        double cy = sy + sh / 2.0;
        double rx = sw / 2.0 - PX;
        double ry = sh / 2.0 - PX;
        for (int k = 0; k < 4; k++) {
            double a = tick * 0.07 + k * Math.PI / 2;
            for (int trail = 2; trail >= 0; trail--) {
                double at = a - trail * 0.12;
                int px = snap(cx + Math.cos(at) * rx);
                int py = snap(cy + Math.sin(at) * ry);
                int size = (trail == 0) ? PX * 2 : PX;
                g.setColor(trail == 0 ? c[2] : UI.alpha(c[1], 170 - trail * 50));
                g.fillRect(px - size / 2, py - size / 2, size, size);
            }
        }
    }

    /** The shield breaking after stopping a hit: a ring bursting outward and pieces flying off. age counts up from 0. */
    static void drawBreak(Graphics2D g, int cx0, int cy0, int w, int h, int age, boolean gold) {

        if (age < 0 || age >= BREAK_TICKS) {
            return;
        }

        Color[] c = colours(gold);
        double t = age / (double) BREAK_TICKS;
        double cx = cx0;
        double cy = cy0;
        double rx = w / 2.0 + PAD_X;
        double ry = h / 2.0 + PAD_Y;

        // A ring of light bursting outward
        double grow = 1 + t * 0.6;
        g.setStroke(RING);
        g.setColor(UI.alpha(c[2], (int) (210 * (1 - t))));
        UI.pixelOval(g, (int) (cx - rx * grow), (int) (cy - ry * grow), (int) (rx * 2 * grow), (int) (ry * 2 * grow), false);

        // Pieces of the honeycomb flying out, falling a little, shrinking and fading
        int alpha = (int) (255 * (1 - t));
        for (int k = 0; k < 16; k++) {
            double a = k * Math.PI * 2 / 16 + (k % 3) * 0.13;
            double dist = 1 + t * (0.5 + (k % 4) * 0.18);
            double px = cx + Math.cos(a) * rx * dist;
            double py = cy + Math.sin(a) * ry * dist + t * t * 10;
            int size = Math.max(PX, (int) Math.round((k % 2 == 0 ? 3 : 2) * PX * (1 - t * 0.5)) / PX * PX);
            g.setColor(UI.alpha(k % 3 == 0 ? c[2] : c[1], alpha));
            g.fillRect(snap(px) - size / 2, snap(py) - size / 2, size, size);
        }
    }

    /** A screen position, lined up with the 2 x 2 pixel grid. */
    private static int snap(double v) {
        return (int) Math.round(v / PX) * PX;
    }

    /** How big the field is drawn round a ship of w x h (screen pixels): {width, height}. */
    static int[] fieldSize(int w, int h) {
        return new int[]{(w + PAD_X * 2) / PX * PX, (h + PAD_Y * 2) / PX * PX};
    }

    /** The two pictures for a ship this size, painted once and kept. */
    private static BufferedImage[] pictures(int w, int h, boolean gold) {

        String key = w + "x" + h + (gold ? "/gold" : "/cyan");
        BufferedImage[] pictures = CACHE.get(key);

        if (pictures != null) {
            return pictures;
        }
        if (CACHE.size() > 40) {
            CACHE.clear();
        }

        int lw = (w + PAD_X * 2) / PX;
        int lh = (h + PAD_Y * 2) / PX;
        Color[] c = colours(gold);
        BufferedImage field = new BufferedImage(lw, lh, BufferedImage.TYPE_INT_ARGB);
        BufferedImage lit = new BufferedImage(lw, lh, BufferedImage.TYPE_INT_ARGB);
        double cx = (lw - 1) / 2.0;
        double cy = (lh - 1) / 2.0;
        double rx = lw / 2.0;
        double ry = lh / 2.0;

        for (int y = 0; y < lh; y++) {
            for (int x = 0; x < lw; x++) {

                double nx = (x - cx) / rx;
                double ny = (y - cy) / ry;
                double d = Math.sqrt(nx * nx + ny * ny);        // 0 in the middle, 1 at the edge
                if (d > 1.0) {
                    continue;
                }

                double front = Math.max(0, nx);                 // 0 at the back half, 1 at the very front
                if (d > 0.94) {
                    field.setRGB(x, y, argb(c[0], 200));         // the outer rim, dark
                } else if (d > 0.87 - 0.07 * front) {
                    // The bright rim, thicker and brighter towards the front, where shots come from
                    field.setRGB(x, y, argb(front > 0.6 ? c[2] : c[1], (int) (170 + 70 * front)));
                } else {
                    double glow = Math.max(0, (d - 0.45) / 0.4);          // brighter towards the rim
                    if (onCellEdge(x, y)) {
                        field.setRGB(x, y, argb(c[1], (int) (35 + 85 * glow)));
                        lit.setRGB(x, y, argb(c[2], 220));
                    } else if (((x + y) & 1) == 0) {
                        field.setRGB(x, y, argb(c[1], (int) (8 + 30 * glow)));    // a faint shimmer
                    }
                }
            }
        }

        pictures = new BufferedImage[]{field, lit};
        CACHE.put(key, pictures);
        return pictures;
    }

    /** True for a pixel on the edge of a honeycomb cell (pointy-topped hexagons). */
    private static boolean onCellEdge(int x, int y) {

        double px = x + 0.5;
        double py = y + 0.5;

        // Which cell the pixel is in (hexagon grid coordinates, rounded to the nearest cell)
        double q = (Math.sqrt(3) / 3 * px - py / 3) / CELL;
        double r = (2.0 / 3 * py) / CELL;
        double s = -q - r;
        long rq = Math.round(q);
        long rr = Math.round(r);
        long rs = Math.round(s);
        double dq = Math.abs(rq - q);
        double dr = Math.abs(rr - r);
        double ds = Math.abs(rs - s);
        if (dq > dr && dq > ds) {
            rq = -rr - rs;
        } else if (dr > ds) {
            rr = -rq - rs;
        }

        // How far from that cell's middle, where 1 cell size = on its edge
        double hx = CELL * Math.sqrt(3) * (rq + rr / 2.0);
        double hy = CELL * 1.5 * rr;
        double ax = Math.abs(px - hx);
        double ay = Math.abs(py - hy);
        double edge = Math.max(ax * 2 / Math.sqrt(3), ax / Math.sqrt(3) + ay);
        return edge > CELL - 0.9;
    }

    private static int argb(Color c, int alpha) {
        return (Math.max(0, Math.min(255, alpha)) << 24) | (c.getRGB() & 0xFFFFFF);
    }
}
