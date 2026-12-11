package starlightrescue;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.awt.image.RescaleOp;
import java.util.Random;

/**
 * Film effects for the cut scenes (the flight through the wormhole, see WormholeWarp,
 * and the end of an Expedition, see ExpeditionFinale): a camera that pushes in, rolls
 * and shakes, letterbox bars, light rays, lens flares, shockwaves, a vignette, and the
 * colour split of a ship caught in the wormhole's pull.
 *
 * Everything is drawn with a handful of shapes and gradients, so the scenes stay smooth.
 */
final class Cinematic {

    static final int W = GamePanel.SCREEN_WIDTH;
    static final int H = GamePanel.SCREEN_HEIGHT;
    static final int BAR = 46;                  // the letterbox bars, top and bottom

    private static BufferedImage vignette;

    private Cinematic() { }

    // ---------------------------------------------------------------
    // THE CAMERA
    // ---------------------------------------------------------------

    /**
     * A copy of g that sees the scene through a camera: zoomed in on (fx, fy), rolled by
     * "roll" radians and shaken by (sx, sy) pixels. Dispose it when the scene is drawn.
     */
    static Graphics2D camera(Graphics2D g, double zoom, double fx, double fy, double roll, double sx, double sy) {

        Graphics2D c = (Graphics2D) g.create();
        AffineTransform t = new AffineTransform();
        t.translate(W / 2.0 + sx, H / 2.0 + sy);
        t.rotate(roll);
        t.scale(zoom, zoom);
        t.translate(-(W / 2.0 + (fx - W / 2.0) * (1 - 1 / zoom)), -(H / 2.0 + (fy - H / 2.0) * (1 - 1 / zoom)));
        c.transform(t);
        return c;
    }

    /** A camera shake: a smooth, jittery offset that grows with "amount" (pixels). */
    static double shakeX(int tick, double amount) {
        return (Math.sin(tick * 1.7) * 0.6 + Math.sin(tick * 3.1 + 1.3) * 0.4) * amount;
    }

    static double shakeY(int tick, double amount) {
        return (Math.cos(tick * 1.9 + 0.4) * 0.6 + Math.sin(tick * 2.7) * 0.4) * amount;
    }

    // ---------------------------------------------------------------
    // FRAMING
    // ---------------------------------------------------------------

    /** The letterbox bars; amount 0 - 1 slides them in. */
    static void bars(Graphics2D g, double amount) {
        int h = (int) Math.round(BAR * Math.max(0, Math.min(1, amount)));
        if (h <= 0) {
            return;
        }
        g.setColor(Color.BLACK);
        g.fillRect(0, 0, W, h);
        g.fillRect(0, H - h, W, h);
    }

    /** "Esc  Skip" in the bottom bar, once the bars are in (from tick 30) until the film starts fading out ("until"). */
    static void skipNote(Graphics2D g, int tick, int until) {
        if (tick < 30 || tick >= until) {
            return;
        }
        UI.keycap(g, "Esc", 24, 567);
        g.setFont(UI.plain(12f));
        g.setColor(UI.MUTED);
        g.drawString("Skip", 70, 583);
    }

    /** Darkened corners, like an old lens (strength 0 - 1). */
    static void vignette(Graphics2D g, float strength) {

        if (strength <= 0) {
            return;
        }
        if (vignette == null) {
            vignette = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
            Graphics2D v = vignette.createGraphics();
            float r = (float) Math.hypot(W / 2.0, H / 2.0);
            v.setPaint(new RadialGradientPaint(new Point2D.Float(W / 2f, H / 2f), r,
                new float[]{0f, 0.55f, 0.82f, 1f},
                new Color[]{new Color(0, 0, 0, 0), new Color(0, 0, 0, 0), new Color(0, 0, 0, 120), new Color(0, 0, 0, 235)}));
            v.fillRect(0, 0, W, H);
            v.dispose();
        }
        Composite old = g.getComposite();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.min(1f, strength)));
        g.drawImage(vignette, 0, 0, null);
        g.setComposite(old);
    }

    /** The whole frame washed with a colour (a flash of light). */
    static void flash(Graphics2D g, Color c, double alpha) {
        if (alpha <= 0) {
            return;
        }
        Composite old = g.getComposite();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Math.min(1, alpha)));
        g.setColor(c);
        g.fillRect(-W, -H, W * 3, H * 3);
        g.setComposite(old);
    }

    // ---------------------------------------------------------------
    // LIGHT
    // ---------------------------------------------------------------

    /**
     * Rays of light from a bright source: "count" thin beams turning slowly ("spin" in
     * radians), fading out over "length" pixels. Drawn as one shape with one gradient.
     */
    static void rays(Graphics2D g, double cx, double cy, double length, int count, double spin, Color c, double alpha) {

        if (alpha <= 0.01 || length < 4) {
            return;
        }
        Path2D beams = new Path2D.Double();
        Random r = new Random(count * 31L);
        for (int i = 0; i < count; i++) {
            double a = spin + i * Math.PI * 2 / count + r.nextDouble() * 0.25;
            double width = 0.025 + r.nextDouble() * 0.05;
            double len = length * (0.55 + r.nextDouble() * 0.45);
            beams.moveTo(cx, cy);
            beams.lineTo(cx + Math.cos(a - width) * len, cy + Math.sin(a - width) * len);
            beams.lineTo(cx + Math.cos(a + width) * len, cy + Math.sin(a + width) * len);
            beams.closePath();
        }
        int a = (int) Math.round(255 * Math.min(1, alpha));
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), (float) length,
            new float[]{0f, 0.25f, 1f},
            new Color[]{UI.alpha(Color.WHITE, a), UI.alpha(c, a * 2 / 3), UI.alpha(c, 0)}));
        g.fill(beams);
    }

    /** A soft glow: a round gradient from a colour to nothing. */
    static void glow(Graphics2D g, double cx, double cy, double radius, Color c, double alpha) {
        if (alpha <= 0.01 || radius < 1) {
            return;
        }
        int a = (int) Math.round(255 * Math.min(1, alpha));
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), (float) radius,
            new float[]{0f, 0.35f, 1f},
            new Color[]{UI.alpha(c, a), UI.alpha(c, a / 3), UI.alpha(c, 0)}));
        g.fill(new Ellipse2D.Double(cx - radius, cy - radius, radius * 2, radius * 2));
    }

    /** The long horizontal streak a film lens draws through a bright light. */
    static void streak(Graphics2D g, double cx, double cy, double halfWidth, double thickness, Color c, double alpha) {

        if (alpha <= 0.01 || halfWidth < 2) {
            return;
        }
        int a = (int) Math.round(255 * Math.min(1, alpha));
        float x0 = (float) (cx - halfWidth);
        float x1 = (float) (cx + halfWidth);
        LinearGradientPaint wide = new LinearGradientPaint(x0, 0, x1, 0,
            new float[]{0f, 0.5f, 1f},
            new Color[]{UI.alpha(c, 0), UI.alpha(c, a / 2), UI.alpha(c, 0)});
        g.setPaint(wide);
        g.fill(new Ellipse2D.Double(x0, cy - thickness, halfWidth * 2, thickness * 2));

        LinearGradientPaint core = new LinearGradientPaint(x0, 0, x1, 0,
            new float[]{0f, 0.5f, 1f},
            new Color[]{UI.alpha(Color.WHITE, 0), UI.alpha(Color.WHITE, a), UI.alpha(Color.WHITE, 0)});
        g.setPaint(core);
        g.fill(new Ellipse2D.Double(x0 + halfWidth * 0.3, cy - Math.max(1, thickness * 0.18),
                                    halfWidth * 1.4, Math.max(2, thickness * 0.36)));
    }

    /**
     * A lens flare from a bright light at (sx, sy): the streak, and ghosts - rings and
     * discs of coloured light - along the line through the middle of the frame.
     */
    static void flare(Graphics2D g, double sx, double sy, double intensity, Color tint) {

        if (intensity <= 0.02) {
            return;
        }
        double dx = W / 2.0 - sx;
        double dy = H / 2.0 - sy;
        double[][] ghosts = {
            // where along the line, size, how bright
            {0.35, 14, 0.55}, {0.62, 34, 0.25}, {0.9, 8, 0.6}, {1.25, 58, 0.16}, {1.55, 22, 0.32}, {1.9, 90, 0.1}
        };
        Color[] colours = {tint, new Color(120, 255, 200), new Color(255, 210, 140), new Color(160, 140, 255), tint, new Color(255, 150, 200)};

        for (int i = 0; i < ghosts.length; i++) {
            double gx = sx + dx * ghosts[i][0];
            double gy = sy + dy * ghosts[i][0];
            double size = ghosts[i][1];
            double a = intensity * ghosts[i][2];
            if (i % 2 == 1) {
                // A ring
                g.setStroke(new BasicStroke((float) Math.max(1.5, size * 0.08)));
                g.setColor(UI.alpha(colours[i], (int) (255 * Math.min(1, a))));
                g.draw(new Ellipse2D.Double(gx - size, gy - size, size * 2, size * 2));
            } else {
                glow(g, gx, gy, size, colours[i], a);
            }
        }
        streak(g, sx, sy, 260 * Math.min(1.4, intensity + 0.3), 7, tint, intensity * 0.8);
    }

    /** A ring of force spreading out (radius r), bright at its edge. */
    static void shockwave(Graphics2D g, double cx, double cy, double r, double squash, Color c, double alpha) {

        if (alpha <= 0.01 || r < 2) {
            return;
        }
        int a = (int) Math.round(255 * Math.min(1, alpha));
        double rh = r * squash;
        g.setStroke(new BasicStroke((float) (6 + r * 0.05)));
        g.setColor(UI.alpha(c, a / 3));
        g.draw(new Ellipse2D.Double(cx - r, cy - rh, r * 2, rh * 2));
        g.setStroke(new BasicStroke(2f));
        g.setColor(UI.alpha(Color.WHITE, a));
        g.draw(new Ellipse2D.Double(cx - r, cy - rh, r * 2, rh * 2));
    }

    // ---------------------------------------------------------------
    // MOTION
    // ---------------------------------------------------------------

    /** Lines of speed streaming away from a point (the way the ship is flying). */
    static void speedLines(Graphics2D g, double fromX, double fromY, int tick, int count, double speed, Color c, double alpha) {

        if (alpha <= 0.01) {
            return;
        }
        Random r = new Random(77);
        for (int i = 0; i < count; i++) {
            double angle = r.nextDouble() * Math.PI * 2;
            double phase = r.nextDouble();
            double p = (phase + tick * speed * (0.6 + r.nextDouble() * 0.8)) % 1.0;
            double d0 = 60 + p * p * 700;
            double len = 20 + p * p * 220;
            double x0 = fromX + Math.cos(angle) * d0;
            double y0 = fromY + Math.sin(angle) * d0;
            double x1 = fromX + Math.cos(angle) * (d0 + len);
            double y1 = fromY + Math.sin(angle) * (d0 + len);
            g.setStroke(new BasicStroke((float) (1 + p * 2.5)));
            g.setColor(UI.alpha(c, (int) (255 * Math.min(1, alpha * p * 1.4))));
            g.draw(new java.awt.geom.Line2D.Double(x0, y0, x1, y1));
        }
    }

    /** A forked bolt of lightning from (x0, y0) towards (x1, y1), with a glow. */
    static void bolt(Graphics2D g, double x0, double y0, double x1, double y1, long seed, Color c, double alpha) {

        Random r = new Random(seed);
        Path2D path = new Path2D.Double();
        path.moveTo(x0, y0);
        int steps = 9;
        double nx = -(y1 - y0);
        double ny = x1 - x0;
        double len = Math.max(1, Math.hypot(nx, ny));
        nx /= len;
        ny /= len;
        double bx = x0;
        double by = y0;
        for (int k = 1; k <= steps; k++) {
            double f = k / (double) steps;
            double off = (k == steps) ? 0 : (r.nextDouble() - 0.5) * 46;
            bx = x0 + (x1 - x0) * f + nx * off;
            by = y0 + (y1 - y0) * f + ny * off;
            path.lineTo(bx, by);
            if (k == 4 || k == 6) {
                // A fork
                path.moveTo(bx, by);
                path.lineTo(bx + (r.nextDouble() - 0.3) * 60, by + (r.nextDouble() - 0.5) * 60);
                path.moveTo(bx, by);
            }
        }
        int a = (int) Math.round(255 * Math.min(1, alpha));
        g.setStroke(new BasicStroke(7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(UI.alpha(c, a / 4));
        g.draw(path);
        g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(UI.alpha(Color.WHITE, a));
        g.draw(path);
    }

    // ---------------------------------------------------------------
    // THE SHIP IN THE WORMHOLE'S PULL
    // ---------------------------------------------------------------

    private static BufferedImage shipBuffer;                     // the ship, drawn by paintShip...
    private static int res = 1;                                  // ...at this many pixels to one of the film's, so it stays sharp when shown large
    private static final BufferedImage[] BUFFERS = new BufferedImage[5];
    private static BufferedImage auraBuffer;                     // the gold glow round the ship, laid out by goldAura

    /**
     * The ship at (x, y) facing right, at a scale, stretched along its flight ("stretch",
     * 0 = not at all) and split into red and blue ghosts ("split", in pixels) - how it
     * looks as the wormhole pulls on it. alpha fades it out.
     */
    static void ship(Graphics2D g, Player ship, double x, double y, double scale, double stretch, double split, double alpha) {

        if (alpha <= 0.01 || scale <= 0.02) {
            return;
        }

        // The ship, drawn once into a buffer...
        paintShip(ship, Math.max(sx(scale, stretch), scale));

        // ...then placed: stretched, split and faded
        double sx = sx(scale, stretch);
        double sy = scale * (1 - Math.min(0.8, stretch * 0.55));
        Graphics2D sg = (Graphics2D) g.create();
        sg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);

        if (split > 0.3) {
            BufferedImage red = tinted(1.3f, 0.25f, 0.35f);
            BufferedImage blue = tinted(0.25f, 0.85f, 1.4f);
            sg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Math.min(1, alpha * 0.6)));
            place(sg, red, x - split, y, sx, sy);
            place(sg, blue, x + split, y, sx, sy);
        }
        sg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Math.min(1, alpha)));
        place(sg, shipBuffer, x, y, sx, sy);
        sg.dispose();
    }

    private static double sx(double scale, double stretch) {
        return scale * (1 + stretch * 2.4);
    }

    /**
     * Draws the ship into the buffer, centred on (80, 55) in the film's pixels. The buffer has
     * as many pixels as the ship will be shown at ("scale", up to 4), so a ship shown large is
     * drawn at that size (in HD, see Player.draw) instead of being blown up.
     */
    private static void paintShip(Player ship, double scale) {

        res = Math.max(1, Math.min(4, (int) Math.ceil(scale - 0.05)));
        if (BUFFERS[res] == null) {
            BUFFERS[res] = new BufferedImage(160 * res, 110 * res, BufferedImage.TYPE_INT_ARGB);
        }
        shipBuffer = BUFFERS[res];
        Graphics2D b = shipBuffer.createGraphics();
        b.setComposite(AlphaComposite.Clear);
        b.fillRect(0, 0, shipBuffer.getWidth(), shipBuffer.getHeight());
        b.setComposite(AlphaComposite.SrcOver);
        b.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        b.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        b.scale(res, res);
        b.translate(80, 55);
        ship.placeAt(-30, -20);
        ship.draw(b);
        b.dispose();
    }

    /**
     * The ship at (x, y), turned to "angle" (radians, 0 = flying right) and scaled.
     * "flip" squeezes it sideways: 1 is as normal, -1 mirrored (flying left), and values
     * in between show it turning round.
     */
    static void turnedShip(Graphics2D g, Player ship, double x, double y, double scale, double angle, double flip) {

        if (scale <= 0.02) {
            return;
        }
        paintShip(ship, scale);
        AffineTransform t = new AffineTransform();
        t.translate(x, y);
        t.rotate(angle);
        t.scale(scale * flip / res, scale / res);
        t.translate(-80 * res, -55 * res);
        Graphics2D sg = (Graphics2D) g.create();
        sg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        sg.drawImage(shipBuffer, t, null);
        sg.dispose();
    }

    /**
     * The ship at (x, y) turned to gold and laid over it at "alpha": how it glows once it has
     * risen to the top level (see AscensionScene). Dark parts turn to bronze, light parts to
     * bright gold, and its outline is kept.
     */
    static void goldShip(Graphics2D g, Player ship, double x, double y, double scale, double alpha) {

        if (alpha <= 0.01 || scale <= 0.02) {
            return;
        }
        paintShip(ship, scale);
        RescaleOp gold = new RescaleOp(new float[]{0.55f, 0.45f, 0.15f, 1f}, new float[]{120f, 90f, 10f, 0f}, null);
        Graphics2D sg = (Graphics2D) g.create();
        sg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        sg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Math.min(1, alpha)));
        place(sg, gold.filter(shipBuffer, null), x, y, scale, scale);
        sg.dispose();
    }

    /**
     * A gold outline glowing round the ship at (x, y): its silhouette in gold, drawn a little
     * out in every direction behind it. Draw it before the ship, which then sits inside it.
     */
    static void goldAura(Graphics2D g, Player ship, double x, double y, double scale, double alpha) {

        if (alpha <= 0.01 || scale <= 0.02) {
            return;
        }
        paintShip(ship, 1);                 // a soft glow needs no HD
        BufferedImage shape = silhouette(new Color(255, 196, 70));

        // The outline is laid out at the ship's own size (16 copies, a little out in every
        // direction), then the whole glow is drawn once at the scale it is shown
        if (auraBuffer == null) {
            auraBuffer = new BufferedImage(shape.getWidth(), shape.getHeight(), BufferedImage.TYPE_INT_ARGB);
        }
        Graphics2D ag = auraBuffer.createGraphics();
        ag.setComposite(AlphaComposite.Clear);
        ag.fillRect(0, 0, auraBuffer.getWidth(), auraBuffer.getHeight());
        ag.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        for (int ring = 2; ring >= 1; ring--) {
            ag.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Math.min(1, alpha * (ring == 1 ? 0.8 : 0.45))));
            for (int k = 0; k < 8; k++) {
                double a = k * Math.PI / 4;
                ag.drawImage(shape, AffineTransform.getTranslateInstance(Math.cos(a) * ring * 1.6, Math.sin(a) * ring * 1.6), null);
            }
        }
        ag.dispose();
        Graphics2D sg = (Graphics2D) g.create();
        sg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        place(sg, auraBuffer, x, y, scale, scale);
        sg.dispose();
    }

    /**
     * A band of gold light sweeping across the ship at (x, y), front to back: "sweep" 0 - 1 is
     * where the band is (outside that, nothing is drawn). Draw it after the ship.
     */
    static void goldShine(Graphics2D g, Player ship, double x, double y, double scale, double sweep) {

        if (sweep <= 0 || sweep >= 1 || scale <= 0.02) {
            return;
        }
        paintShip(ship, Math.min(scale, 2));        // twice the detail is plenty for a passing shine, and quicker
        RescaleOp gold = new RescaleOp(new float[]{0.5f, 0.42f, 0.12f, 1f}, new float[]{140f, 105f, 20f, 0f}, null);
        BufferedImage shine = gold.filter(shipBuffer, null);
        Graphics2D b = shine.createGraphics();
        b.setComposite(AlphaComposite.DstIn);         // keep the gold only inside the band
        float cx = (float) (shine.getWidth() * (1.2 - 1.4 * sweep));
        b.setPaint(new LinearGradientPaint(cx - 26 * res, 0, cx + 26 * res, 30 * res, new float[]{0f, 0.5f, 1f},
            new Color[]{new Color(0, 0, 0, 0), new Color(0, 0, 0, 255), new Color(0, 0, 0, 0)}));
        b.fillRect(0, 0, shine.getWidth(), shine.getHeight());
        b.dispose();
        Graphics2D sg = (Graphics2D) g.create();
        sg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        sg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.85f));
        place(sg, shine, x, y, scale, scale);
        sg.dispose();
    }

    /** The ship's shape (from the buffer) filled with one colour. */
    private static BufferedImage silhouette(Color c) {
        BufferedImage out = new BufferedImage(shipBuffer.getWidth(), shipBuffer.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D o = out.createGraphics();
        o.drawImage(shipBuffer, 0, 0, null);
        o.setComposite(AlphaComposite.SrcIn);
        o.setColor(c);
        o.fillRect(0, 0, out.getWidth(), out.getHeight());
        o.dispose();
        return out;
    }

    private static void place(Graphics2D g, BufferedImage img, double x, double y, double sx, double sy) {
        AffineTransform t = new AffineTransform();
        t.translate(x, y);
        t.scale(sx / res, sy / res);
        t.translate(-80 * res, -55 * res);
        g.drawImage(img, t, null);
    }

    private static BufferedImage tinted(float r, float gr, float b) {
        RescaleOp op = new RescaleOp(new float[]{r, gr, b, 1f}, new float[]{0, 0, 0, 0}, null);
        return op.filter(shipBuffer, null);
    }

    /** The glowing trail behind a ship's engines (its rear at x, y), "length" pixels long, waving. */
    static void engineTrail(Graphics2D g, double x, double y, double scale, double length, int tick, Color c, double alpha) {

        if (alpha <= 0.01 || length < 4) {
            return;
        }
        int puffs = 14;
        for (int i = puffs - 1; i >= 0; i--) {
            double f = i / (double) puffs;
            double px = x - f * length;
            double py = y + Math.sin(tick * 0.2 - f * 5) * f * 6 * scale;
            double r = (7 - f * 5) * scale;
            int a = (int) (255 * Math.min(1, alpha) * (1 - f) * 0.7);
            g.setColor(UI.alpha(i < 2 ? Color.WHITE : c, Math.max(0, a)));
            g.fill(new Ellipse2D.Double(px - r, py - r * 0.6, r * 2, r * 1.2));
        }
    }

    /** A target lock closing in on (cx, cy): four corner brackets and a label. */
    static void lockOn(Graphics2D g, double cx, double cy, double size, Color c, double alpha, String label) {

        if (alpha <= 0.01) {
            return;
        }
        int a = (int) Math.round(255 * Math.min(1, alpha));
        g.setStroke(new BasicStroke(2f));
        g.setColor(UI.alpha(c, a));
        double arm = Math.max(8, size * 0.22);
        for (int sxn = -1; sxn <= 1; sxn += 2) {
            for (int syn = -1; syn <= 1; syn += 2) {
                double px = cx + sxn * size;
                double py = cy + syn * size;
                g.draw(new java.awt.geom.Line2D.Double(px, py, px - sxn * arm, py));
                g.draw(new java.awt.geom.Line2D.Double(px, py, px, py - syn * arm));
            }
        }
        if (label != null) {
            g.setFont(UI.bold(11f));
            g.drawString(label, (float) (cx - size), (float) (cy - size - 8));
        }
    }
}
