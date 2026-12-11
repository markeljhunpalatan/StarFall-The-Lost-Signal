package starlightrescue;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.util.Random;

/**
 * The max weapons' effects that are not shots: the Tempest Chain's lightning and the
 * Starfall Lance's beam and charge. They are drawn here so the battle and the hangar's
 * previews (see UpgradePreview) look the same.
 */
final class WeaponArt {

    private WeaponArt() {
    }

    /** The lightning's colour for a ship colour (0 - 1), or a pale electric blue for none (below 0). */
    static Color boltColor(float hue) {
        return hue < 0 ? new Color(140, 205, 255) : Sprites.vivid(hue, 0.5f);
    }

    /**
     * One bolt of the Tempest Chain: a jagged line from where it leapt to what it struck,
     * flickering into a new shape every couple of ticks as it fades: a wide glow, a bright
     * stroke in the ship's colour (gold for a critical hit) and a white-hot core, with a
     * short fork or two. bolt = x1, y1, x2, y2, age, seed, critical (1 or 0).
     */
    static void drawBolt(Graphics2D d, double[] bolt, Color ship) {

        double fade = Math.max(0, 1.0 - bolt[4] / GamePanel.TEMPEST_FLASH);
        Color c = bolt[6] > 0 ? new Color(255, 214, 100) : ship;
        long seed = (long) bolt[5] * 31 + (long) (bolt[4] / 2);
        Path2D path = jagged(bolt[0], bolt[1], bolt[2], bolt[3], seed);

        d.setStroke(new BasicStroke(9f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        d.setColor(UI.alpha(c, (int) (60 * fade)));
        d.draw(path);
        d.setStroke(new BasicStroke(3.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        d.setColor(UI.alpha(c, (int) (220 * fade)));
        d.draw(path);
        d.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        d.setColor(UI.alpha(Color.WHITE, (int) (255 * fade)));
        d.draw(path);

        // A fork or two off the bolt
        Random r = new Random(seed ^ 0x5DEECE66DL);
        for (int k = 0; k < 2; k++) {
            double t = 0.3 + r.nextDouble() * 0.4;
            double fx = bolt[0] + (bolt[2] - bolt[0]) * t;
            double fy = bolt[1] + (bolt[3] - bolt[1]) * t;
            double a = Math.atan2(bolt[3] - bolt[1], bolt[2] - bolt[0]) + (r.nextBoolean() ? 0.8 : -0.8);
            double len = 14 + r.nextDouble() * 18;
            Path2D fork = jagged(fx, fy, fx + Math.cos(a) * len, fy + Math.sin(a) * len, seed + k + 7);
            d.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            d.setColor(UI.alpha(c, (int) (170 * fade)));
            d.draw(fork);
        }
        d.setStroke(new BasicStroke(1f));
    }

    /** A jagged line from (x1, y1) to (x2, y2): its middle points pushed sideways at random (from seed). */
    private static Path2D jagged(double x1, double y1, double x2, double y2, long seed) {

        Random r = new Random(seed);
        double dx = x2 - x1;
        double dy = y2 - y1;
        double length = Math.max(1, Math.hypot(dx, dy));
        double nx = -dy / length;
        double ny = dx / length;
        int steps = Math.max(2, (int) (length / 16));
        double reach = Math.min(13, length * 0.12);

        Path2D path = new Path2D.Double();
        path.moveTo(x1, y1);
        for (int i = 1; i < steps; i++) {
            double t = i / (double) steps;
            double push = (r.nextDouble() - 0.5) * 2 * reach;
            path.lineTo(x1 + dx * t + nx * push, y1 + dy * t + ny * push);
        }
        path.lineTo(x2, y2);
        return path;
    }

    /** The Starfall Lance's beam from x0 to x1 along y, half as thick as given, fading (fade 1 - 0). */
    static void drawLanceBeam(Graphics2D g, int x0, int x1, int y, int half, double fade) {
        drawLanceBeam(g, x0, x1, y, half, fade, false);
    }

    /** The beam; a mastered one (see Mastery) is white-hot, with bright edges and sparks along them. */
    static void drawLanceBeam(Graphics2D g, int x0, int x1, int y, int half, double fade, boolean mastered) {

        int w = x1 - x0;

        if (mastered) {
            g.setColor(new Color(255, 250, 225, (int) (90 * fade)));
            g.fillRect(x0, y - (int) (half * 2.3), w, (int) (half * 4.6));
            g.setColor(new Color(255, 255, 255, (int) (230 * fade)));
            g.fillRect(x0, y - half - 3, w, 2);
            g.fillRect(x0, y + half + 1, w, 2);
            for (int sx = x0 + 18; sx < x1; sx += 37) {
                int side = ((sx / 37) % 2 == 0) ? -1 : 1;
                int sy = y + side * (half + 4 + (sx * 7) % 9);
                g.fillRect(sx, sy - 1, 6, 2);
                g.fillRect(sx + 2, sy - 3, 2, 6);
            }
        }

        g.setColor(new Color(255, 180, 60, (int) (110 * fade)));
        g.fillRect(x0, y - (int) (half * 1.9), w, (int) (half * 3.8));
        g.setPaint(new GradientPaint(x0, 0, new Color(255, 225, 120, (int) (235 * fade)), x1, 0, new Color(255, 200, 90, (int) (170 * fade))));
        g.fillRect(x0, y - half, w, half * 2);
        g.setColor(new Color(255, 255, 240, (int) (255 * fade)));
        int core = Math.max(3, (int) (half * (mastered ? 0.65 : 0.4)));
        g.fillRect(x0, y - core, w, core * 2);

        float flare = (float) (half * 1.8 + 10);
        g.setPaint(new RadialGradientPaint(new Point2D.Float(x0, y), flare, new float[]{0f, 1f},
            new Color[]{new Color(255, 255, 255, (int) (240 * fade)), new Color(255, 230, 150, 0)}));
        g.fill(new Ellipse2D.Float(x0 - flare, y - flare, flare * 2, flare * 2));
    }

    /** The Starfall Lance charging at the ship's nose (nx, ny): a light that grows with power (0 - 1), and sparks drawn into it. */
    static void drawLanceCharge(Graphics2D g, int nx, int ny, double power, int frame) {

        float r = (float) (6 + 18 * power);
        boolean full = power >= 1.0;

        g.setPaint(new RadialGradientPaint(new Point2D.Float(nx, ny), r * 2.2f, new float[]{0f, 1f},
            new Color[]{new Color(255, 215, 90, full ? 230 : 180), new Color(255, 215, 90, 0)}));
        g.fill(new Ellipse2D.Float(nx - r * 2.2f, ny - r * 2.2f, r * 4.4f, r * 4.4f));
        g.setColor(new Color(255, 250, 225));
        g.fill(new Ellipse2D.Float(nx - r * 0.45f, ny - r * 0.45f, r * 0.9f, r * 0.9f));

        g.setStroke(new BasicStroke(1.5f));
        for (int k = 0; k < 10; k++) {
            double a = k * Math.PI / 5 + frame * 0.15;
            double pull = (frame * 3 + k * 7) % 30 / 30.0;
            double outer = 46 - pull * 26;
            g.setColor(new Color(255, 220, 120, (int) (200 * (1 - pull))));
            g.drawLine((int) (nx + Math.cos(a) * outer), (int) (ny + Math.sin(a) * outer * 0.75),
                       (int) (nx + Math.cos(a) * (outer - 10)), (int) (ny + Math.sin(a) * (outer - 10) * 0.75));
        }
        g.setStroke(new BasicStroke(1f));
    }
}
