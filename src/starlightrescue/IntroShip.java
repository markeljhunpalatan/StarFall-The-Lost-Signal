package starlightrescue;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.awt.image.RescaleOp;

/**
 * Your ship on the title screen, circling the Earth at dawn. Each lap has two passes:
 *
 *   the swoop   the ship comes round in front of the planet, big and close: it dips low
 *               over the night side, climbs past the rising sun (catching its light in a
 *               glint) and sails away to the right, getting smaller. It is lit gold along
 *               the edge that faces the sun, and leaves a ribbon of light that sheds
 *               falling stardust.
 *   the drift   far away now, it drifts slowly back the other way across the dawn, a
 *               small dark shape with a golden rim, glinting as it crosses the sun.
 *
 * It turns off screen between the two. A lap takes 14 seconds, and the first swoop comes
 * just after the title has landed. The trail takes the colour of the ship's class (the
 * colour its shots are).
 */
final class IntroShip {

    static final int PERIOD = 840;              // frames for one lap
    private static final int START = 156;       // the frame the first swoop starts on

    // The parts of a lap, in frames from its start
    private static final int SWOOP_END = 230;
    private static final int DRIFT_START = 330;
    private static final int DRIFT_END = 750;

    private static final int W = GamePanel.SCREEN_WIDTH;

    // The swoop's path: a curve from low on the left, past the sun, away to the right
    private static final double[][] SWOOP = {{-140, 455}, {140, 545}, {360, 320}, {880, 300}};

    // Where the sun rises (see OpeningScreen.drawIntroHorizon)
    private static final double SUN_X = W / 2.0;
    private static final double SUN_Y = 404;

    private static final int TRAIL = 44;                // trail samples
    private static final int TRAIL_STEP = 2;            // frames between samples
    private static final int DUST_EVERY = 3;            // a speck of stardust every few frames...
    private static final int DUST_LIFE = 96;            // ...lasting this long

    // The ship is drawn into a buffer first, so it can be lit and turned as one picture
    private static final int BUF_W = 220;
    private static final int BUF_H = 150;

    private final Player ship = new Player();
    private BufferedImage buffer;
    private BufferedImage rimBuffer;            // the ship in flat gold
    private BufferedImage shadeBuffer;          // and in shadow

    /** Where the ship is at a frame: its middle, how big it is drawn, which way it faces, and how near it is. */
    static final class Pose {
        final double x;
        final double y;
        final double scale;
        final int facing;           // 1 = flying right, -1 = flying left
        final double near;          // 0 = the far side of the orbit, 1 = the near side

        Pose(double x, double y, double scale, int facing, double near) {
            this.x = x;
            this.y = y;
            this.scale = scale;
            this.facing = facing;
            this.near = near;
        }

        boolean onScreen() {
            return x > -70 && x < W + 70;
        }
    }

    /** Where the ship is at a frame (see Pose). */
    static Pose pose(double frame) {

        double c = ((frame - START) % PERIOD + PERIOD) % PERIOD;

        if (c < SWOOP_END) {
            // Fast while it is close, slowing as it sails away
            double u = 1 - Math.pow(1 - c / SWOOP_END, 1.6);
            double m = 1 - u;
            double x = m * m * m * SWOOP[0][0] + 3 * m * m * u * SWOOP[1][0] + 3 * m * u * u * SWOOP[2][0] + u * u * u * SWOOP[3][0];
            double y = m * m * m * SWOOP[0][1] + 3 * m * m * u * SWOOP[1][1] + 3 * m * u * u * SWOOP[2][1] + u * u * u * SWOOP[3][1];
            return new Pose(x, y, 0.62 + 1.5 * Math.pow(m, 1.5), 1, 1 - 0.55 * u);
        }
        if (c < DRIFT_START) {
            // Turning, off to the right
            return new Pose(SWOOP[3][0] + (c - SWOOP_END) * 3, SWOOP[3][1], 0.62, 1, 0.45);
        }
        if (c < DRIFT_END) {
            // Drifting back across the dawn, far away
            double v = (c - DRIFT_START) / (DRIFT_END - DRIFT_START);
            double x = 870 - 940 * v;
            double y = 334 + 26 * v - 8 * Math.sin(Math.PI * v);
            double edge = (2 * v - 1) * (2 * v - 1);
            return new Pose(x, y, 0.6 + 0.16 * edge, -1, 0.2 * edge);
        }
        // Turning, off to the left
        return new Pose(-70 - (c - DRIFT_END) * 3, 360, 0.76, -1, 0.2);
    }

    /** The ship (with its trail and stardust) for this frame, built as the player has it in the hangar. */
    void draw(Graphics2D g0, int t, Upgrades loadout) {

        ship.setLoadout(loadout);
        ship.animate();

        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        float hue = ship.getShotHue();
        Color tint = Color.getHSBColor(hue, 0.45f, 1f);

        drawTrail(g, t, tint);
        drawDust(g, t, tint);

        Pose p = pose(t);
        if (p.onScreen()) {
            drawShip(g, t, p);
            drawGlint(g, p);
        }

        g.dispose();
    }

    // ---------------------------------------------------------------
    // THE TRAIL AND THE STARDUST
    // ---------------------------------------------------------------

    /** Where the engines are (the back of the ship) at a frame. */
    private static double[] engines(double frame) {

        Pose p = pose(frame);
        Pose ahead = pose(frame + 1);
        double dx = ahead.x - p.x;
        double dy = ahead.y - p.y;
        double len = Math.max(0.001, Math.hypot(dx, dy));
        double back = 30 * p.scale;
        return new double[]{p.x - dx / len * back, p.y - dy / len * back, p.scale, p.near};
    }

    /**
     * A ribbon of light behind the ship, along the curve of its path. It is drawn as a few
     * smooth strokes laid over each other - long thin faint ones and short wide bright
     * ones - so it tapers from white-hot at the engines to a thin thread, with no seams.
     */
    private static void drawTrail(Graphics2D g, int t, Color tint) {

        double[][] points = new double[TRAIL + 1][];
        boolean seen = false;
        for (int i = 0; i <= TRAIL; i++) {
            points[i] = engines(t - i * TRAIL_STEP);
            seen |= onScreen(points[i]);
        }
        if (!seen) {
            return;
        }

        ribbon(g, points, points[0][2], 0.45 + 0.55 * points[0][3], tint);
    }

    /**
     * A ribbon of light through the points (from the engines back, each at least x and y),
     * "scale" wide and "strength" bright (0 - 1), tinted - see drawTrail. The launch into
     * the lobby uses it too.
     */
    static void ribbon(Graphics2D g, double[][] points, double scale, double strength, Color tint) {

        Color gold = new Color(255, 205, 130);
        int n = points.length - 1;

        // The soft glow round it
        for (int k = 0; k < 3; k++) {
            double f = k / 2.0;
            g.setStroke(new BasicStroke((float) (scale * (9 + 9 * f)), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(UI.alpha(UI.mix(tint, gold, 0.3), (int) (16 * strength)));
            g.draw(trailPath(points, (int) Math.round(n * (0.6 - 0.3 * f))));
        }

        // The ribbon itself: from the longest, thinnest layer to the shortest, brightest one
        int layers = 7;
        for (int k = 0; k < layers; k++) {
            double f = k / (double) (layers - 1);
            Color c = UI.mix(UI.mix(gold, tint, 0.35 + 0.65 * Math.min(1, f * 2)), Color.WHITE, f * f);
            g.setStroke(new BasicStroke((float) Math.max(0.8, scale * (0.9 + 3.6 * f)), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(UI.alpha(c, (int) ((34 + 46 * f) * strength)));
            g.draw(trailPath(points, (int) Math.round(n * (1 - 0.86 * f))));
        }
    }

    /** The trail's first n + 1 points (from the engines back) as one smooth line. */
    private static Path2D trailPath(double[][] points, int n) {

        Path2D path = new Path2D.Double();
        path.moveTo(points[0][0], points[0][1]);
        for (int i = 1; i <= Math.min(n, points.length - 1); i++) {
            path.lineTo(points[i][0], points[i][1]);
        }
        return path;
    }

    private static boolean onScreen(double[] point) {
        return point[0] > -40 && point[0] < W + 40;
    }

    /**
     * Stardust shed from the engines: small specks of gold, white and the ship's colour
     * that drift down slowly and twinkle out. The brightest twinkle with a little cross.
     */
    private static void drawDust(Graphics2D g, int t, Color tint) {

        int newest = t - Math.floorMod(t, DUST_EVERY);
        for (int born = newest; born > t - DUST_LIFE; born -= DUST_EVERY) {

            double[] at = engines(born);
            if (!onScreen(at)) {
                continue;
            }
            long seed = born * 2654435761L;
            double r1 = Math.floorMod(seed, 1000) / 1000.0;
            double r2 = Math.floorMod(seed >> 10, 1000) / 1000.0;
            double r3 = Math.floorMod(seed >> 20, 1000) / 1000.0;

            double age = t - born;
            double life = age / DUST_LIFE;
            double scale = at[2];
            double x = at[0] + (r1 - 0.5) * 18 * scale + (r2 - 0.5) * age * 0.35;
            double y = at[1] + (r2 - 0.5) * 12 * scale + age * (0.12 + r3 * 0.18);      // falling, slowly
            double twinkle = 0.55 + 0.45 * Math.sin(age * (0.25 + r1 * 0.3) + r2 * 6);
            double a = (1 - life) * twinkle * (0.35 + 0.65 * at[3]);
            if (a <= 0.03) {
                continue;
            }

            Color c = (r3 < 0.45) ? new Color(255, 214, 140) : (r3 < 0.75) ? Color.WHITE : tint;
            int size = (int) Math.max(1, Math.round((1 + r1 * 2.2) * scale * (1 - life * 0.5)));
            int alpha = (int) (255 * Math.min(1, a));
            g.setColor(UI.alpha(c, alpha));
            g.fillRect((int) Math.round(x - size / 2.0), (int) Math.round(y - size / 2.0), size, size);

            // The brightest specks twinkle with a little cross
            if (r1 > 0.82 && twinkle > 0.8) {
                int arm = size + 3;
                g.setColor(UI.alpha(c, alpha / 2));
                g.fillRect((int) Math.round(x - arm), (int) Math.round(y), arm * 2 + 1, 1);
                g.fillRect((int) Math.round(x), (int) Math.round(y - arm), 1, arm * 2 + 1);
            }
        }
    }

    // ---------------------------------------------------------------
    // THE SHIP
    // ---------------------------------------------------------------

    /**
     * The ship, turned along its path. The sunrise is behind it, so it is lit from the
     * sun's side with a gold rim; on the far side of the orbit it is a dark shape against
     * the dawn.
     */
    private void drawShip(Graphics2D g, int t, Pose p) {

        // The ship, into its buffer (centred)
        if (buffer == null) {
            buffer = new BufferedImage(BUF_W, BUF_H, BufferedImage.TYPE_INT_ARGB);
            rimBuffer = new BufferedImage(BUF_W, BUF_H, BufferedImage.TYPE_INT_ARGB);
            shadeBuffer = new BufferedImage(BUF_W, BUF_H, BufferedImage.TYPE_INT_ARGB);
        }
        Graphics2D b = buffer.createGraphics();
        b.setComposite(AlphaComposite.Clear);
        b.fillRect(0, 0, BUF_W, BUF_H);
        b.setComposite(AlphaComposite.SrcOver);
        ship.placeAt(BUF_W / 2 - ship.getHitWidth() / 2, BUF_H / 2 - ship.getHitHeight() / 2);
        ship.draw(b);
        b.dispose();

        // Turned to follow its path (mirrored when it flies left)
        Pose ahead = pose(t + 1);
        Pose behind = pose(t - 1);
        double dx = ahead.x - behind.x;
        double dy = ahead.y - behind.y;
        double angle = (p.facing > 0) ? Math.atan2(dy, dx) : Math.atan2(-dy, -dx);

        AffineTransform at = new AffineTransform();
        at.translate(p.x, p.y);
        at.rotate(angle);
        at.scale(p.facing * p.scale, p.scale);
        at.translate(-BUF_W / 2.0, -BUF_H / 2.0);

        Graphics2D sg = (Graphics2D) g.create();
        sg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);

        // A soft glow of dawn light round it, stronger the closer it is to the sun
        double sunDist = Math.hypot(p.x - SUN_X, p.y - SUN_Y);
        double sunlit = Math.max(0, 1 - sunDist / 420);
        Cinematic.glow(sg, p.x, p.y, 70 * p.scale, new Color(255, 196, 120), 0.10 + 0.22 * sunlit);

        // The rim: a gold copy of the ship, nudged towards the sun, peeking out round its edge
        double ux = (SUN_X - p.x) / Math.max(1, sunDist);
        double uy = (SUN_Y - p.y) / Math.max(1, sunDist);
        double nudge = 1.4 + 1.2 * p.scale;
        AffineTransform rimAt = AffineTransform.getTranslateInstance(ux * nudge, uy * nudge);
        rimAt.concatenate(at);
        float rim = (float) Math.min(1, 0.75 + 0.2 * (1 - p.near) + 0.35 * sunlit);
        sg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, rim));
        sg.drawImage(RIM.filter(buffer, rimBuffer), rimAt, null);

        // The ship itself, then darkened the further away it is (a shape against the dawn)
        sg.setComposite(AlphaComposite.SrcOver);
        sg.drawImage(buffer, at, null);
        float dark = (float) (0.88 * Math.pow(1 - p.near, 1.4));
        if (dark > 0.02) {
            sg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, dark));
            sg.drawImage(SHADE.filter(buffer, shadeBuffer), at, null);
        }

        sg.dispose();
    }

    /** Turns the ship flat gold (keeping its outline), for its rim of sunlight. */
    private static final RescaleOp RIM = new RescaleOp(new float[]{0, 0, 0, 1}, new float[]{255, 214, 150, 0}, null);

    /** Turns the ship into a cool dark blue shape, for the far side of the orbit. */
    private static final RescaleOp SHADE = new RescaleOp(new float[]{0.14f, 0.16f, 0.26f, 1}, new float[]{6, 8, 20, 0}, null);

    /**
     * Sunlight catching the hull: as the ship passes in front of the sun, a four-pointed
     * glint flares on its sunward edge, with a thin streak across it.
     */
    private static void drawGlint(Graphics2D g, Pose p) {

        double line = Math.max(0, 1 - Math.abs(p.x - SUN_X) / 120);
        double glint = line * line * line;
        if (glint < 0.02) {
            return;
        }

        // On the edge of the ship that faces the sun
        double side = (SUN_Y > p.y) ? 1 : -1;
        double gx = p.x + 6 * p.scale;
        double gy = p.y + side * 9 * p.scale;
        double len = (14 + 34 * glint) * Math.max(0.7, p.scale);
        int a = (int) (240 * glint);

        Cinematic.glow(g, gx, gy, len * 0.6, new Color(255, 236, 200), glint * 0.8);
        Cinematic.streak(g, gx, gy, len * 3.2, 1.6 + 2 * glint, new Color(255, 220, 170), glint * 0.7);

        g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        ray(g, gx, gy, gx + len, gy, a);
        ray(g, gx, gy, gx - len, gy, a);
        ray(g, gx, gy, gx, gy - len * 0.6, a);
        ray(g, gx, gy, gx, gy + len * 0.6, a);
        g.setColor(new Color(255, 255, 255, a));
        g.fillRect((int) Math.round(gx) - 1, (int) Math.round(gy) - 1, 3, 3);
    }

    private static void ray(Graphics2D g, double x0, double y0, double x1, double y1, int a) {
        g.setPaint(new GradientPaint((float) x0, (float) y0, new Color(255, 250, 235, a),
                                     (float) x1, (float) y1, new Color(255, 220, 160, 0)));
        g.draw(new Line2D.Double(x0, y0, x1, y1));
    }
}
