package starlightrescue;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.util.Random;

/**
 * The flight through the wormhole, played when the Wormhole mission is won and
 * before the ending. About eight seconds, shot like a film (see Cinematic):
 *
 *   APPROACH  the letterbox bars slide in. The camera pushes in on the wormhole as its
 *             pull grows: starlight bends round it, rocks and dust spiral in, rays of
 *             light pour out. The ship (towing her escape pod) is stretched and split
 *             into red and blue as it crosses the edge...
 *   TUNNEL    ...a flash, a shockwave, and a tunnel of light. The camera rolls, rings
 *             and twisting ribbons rush past, lightning crawls along the walls and a
 *             distant galaxy flies by. Halfway, a jolt shakes everything.
 *   LIGHT     the light at the end swells, its rays and streak filling the screen
 *   HOME      the light fades: Earth rises with the sun flaring past its edge, and the
 *             ship glides in
 *
 * The pod is only towed when she is in it: in an Adventure where she was not found
 * the ship flies alone, and at the end of an Expedition she is aboard (and the flight
 * starts in the tunnel, after ExpeditionFinale).
 *
 * It can be skipped with ENTER, SPACE, ESC or a click.
 */
final class WormholeWarp {

    static final int APPROACH_END = 150;
    static final int TUNNEL_END = 380;
    static final int LIGHT_END = 420;
    static final int TOTAL = 500;

    static final int JOLT = APPROACH_END + 100;         // the jolt halfway through the tunnel
    private static final int JOLT_TICKS = 18;

    private static final int W = GamePanel.SCREEN_WIDTH;
    private static final int H = GamePanel.SCREEN_HEIGHT;

    // Where the wormhole is during the approach
    private static final double HOLE_X = 560;
    private static final double HOLE_Y = H / 2.0;

    private static final double[][] STARS = makeStars(140, 3);
    private static final double[][] STREAKS = makeStars(70, 11);
    private static final double[][] ROCKS = makeStars(7, 21);
    private static boolean pod = true;      // towing her pod (set at the start of each draw)
    private static boolean alone;

    /** Who is with him: her escape pod in tow, her aboard the ship, or no one. */
    enum Passenger { POD, ABOARD, ALONE }

    private WormholeWarp() { }

    /** Which part of the flight a tick is in. */
    static String part(int tick) {
        if (tick < APPROACH_END) {
            return "APPROACH";
        } else if (tick < TUNNEL_END) {
            return "TUNNEL";
        } else if (tick < LIGHT_END) {
            return "LIGHT";
        }
        return "HOME";
    }

    static void draw(Graphics2D g0, int tick, Player ship, SpaceBackground space) {
        draw(g0, tick, ship, space, Passenger.POD);
    }

    static void draw(Graphics2D g0, int tick, Player ship, SpaceBackground space, Passenger who) {
        pod = (who == Passenger.POD);
        alone = (who == Passenger.ALONE);

        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        if (tick < APPROACH_END) {
            drawApproach(g, tick, ship, space);
        } else if (tick < LIGHT_END) {
            drawTunnel(g, tick, ship);
            if (tick >= TUNNEL_END) {
                drawLight(g, tick, (tick - TUNNEL_END) / (double) (LIGHT_END - TUNNEL_END));
            }
        } else {
            drawHome(g, tick, ship, space);
        }

        // The letterbox bars slide in as the scene starts
        Cinematic.bars(g, Math.min(1.0, tick / 30.0));

        caption(g, alone ? "\"Here we go...\"" : "\"Hold on - we're going in!\"", tick, 10, APPROACH_END - 34);
        caption(g, "\"Almost there...\"", tick, JOLT + 24, JOLT + 110);

        g.setFont(UI.plain(11f));
        g.setColor(new Color(150, 160, 190, 160));
        UI.right(g, "ENTER to skip", W - 16, H - 18);

        g.dispose();
    }

    // ---------------------------------------------------------------
    // APPROACH
    // ---------------------------------------------------------------

    private static void drawApproach(Graphics2D g, int tick, Player ship, SpaceBackground space) {

        double t = tick / (double) APPROACH_END;
        int radius = (int) (90 + Math.pow(t, 2.2) * 620);

        // The camera pushes in on the wormhole and tilts, shaking as the pull grows
        double shake = (t > 0.5) ? Math.pow((t - 0.5) / 0.5, 2) * 8 : 0;
        Graphics2D c = Cinematic.camera(g, 1 + 0.2 * ease(t), HOLE_X, HOLE_Y,
                                        Math.sin(tick * 0.02) * 0.012 + ease(t) * 0.06,
                                        Cinematic.shakeX(tick, shake), Cinematic.shakeY(tick, shake));

        c.setPaint(new GradientPaint(0, 0, new Color(8, 5, 30), 0, H, new Color(24, 8, 48)));
        c.fillRect(-120, -120, W + 240, H + 240);

        // Stars streak faster as the ship speeds up, and bend round the wormhole
        double pull = 1 + t * 10;
        double ring = radius * 1.25;
        for (double[] s : STARS) {
            double x = ((s[0] * W - tick * s[2] * pull) % W + W) % W;
            double y = s[1] * H;
            double dx = x - HOLE_X;
            double dy = y - HOLE_Y;
            double d = Math.max(1, Math.hypot(dx, dy));
            double bent = d + ring * ring / d * 0.55;         // starlight pushed out into a ring
            double bx = HOLE_X + dx / d * bent;
            double by = HOLE_Y + dy / d * bent;
            int len = (int) (1 + s[2] * pull * 3);
            int a = (int) Math.min(220, 120 + s[3] * 120);
            c.setColor(new Color(200, 210, 255, a));
            c.fillRect((int) bx - len, (int) by, len, s[3] > 0.8 ? 2 : 1);
        }

        // Rays of light pouring out of it
        Cinematic.rays(c, HOLE_X, HOLE_Y, radius * 2.8, 16, tick * 0.004, new Color(150, 120, 255), 0.18 + 0.4 * t);

        space.drawWormhole(c, (int) HOLE_X, (int) HOLE_Y, radius);

        // Rocks and dust pulled in past the ship
        for (double[] rock : ROCKS) {
            drawRock(c, rock, tick, radius);
        }

        // The ship and the pod fly in, smaller as they near the mouth. At the edge they are
        // stretched out and split into red and blue, then gone.
        double x = -80 + ease(t) * 560;
        double scale = 1.7 - 0.9 * Math.pow(t, 1.5);
        double y = H / 2.0 + Math.sin(tick * 0.08) * 6 * (1 - t);
        double edge = Math.max(0, (t - 0.72) / 0.28);
        double stretch = edge * edge * 1.4;
        double split = edge * 9 + shake * 0.3;
        double fade = 1 - Math.max(0, (t - 0.93) / 0.07);
        Cinematic.engineTrail(c, x - 26 * scale * (1 + stretch * 2.4), y, scale, 60 + t * 160, tick, new Color(120, 220, 255), fade);
        drawShipAndPod(c, ship, x, y, scale, tick, shake, stretch, split, fade);

        c.dispose();

        // The lens: the wormhole's flare, dark corners, and the light of the crossing
        Cinematic.flare(g, HOLE_X, HOLE_Y, 0.25 + 0.55 * t, new Color(140, 170, 255));
        Cinematic.vignette(g, (float) (0.55 + 0.35 * t));
        if (t > 0.86) {
            Cinematic.flash(g, Color.WHITE, Math.pow((t - 0.86) / 0.14, 2) * 0.95);
        }
    }

    /** A rock tumbling in towards the wormhole along a spiral, shrinking into it. */
    private static void drawRock(Graphics2D g, double[] rock, int tick, int radius) {

        double p = (rock[0] + tick * (0.004 + rock[2] * 0.003)) % 1.0;
        double ang = rock[1] * Math.PI * 2 + p * 2.6;
        double dist = (1 - p) * 820 + radius * 0.4;
        double x = HOLE_X + Math.cos(ang) * dist;
        double y = HOLE_Y + Math.sin(ang) * dist * 0.75;
        double size = (6 + rock[3] * 16) * (0.3 + (1 - p) * 0.9);
        double a = Math.min(1, p * 4) * (1 - Math.max(0, p - 0.8) / 0.2);
        if (a <= 0.02) {
            return;
        }

        Path2D shape = new Path2D.Double();
        Random r = new Random((long) (rock[1] * 1000));
        double spin = tick * (0.03 + rock[2] * 0.05);
        for (int k = 0; k < 7; k++) {
            double ka = spin + k * Math.PI * 2 / 7;
            double kr = size * (0.7 + r.nextDouble() * 0.45);
            if (k == 0) {
                shape.moveTo(x + Math.cos(ka) * kr, y + Math.sin(ka) * kr);
            } else {
                shape.lineTo(x + Math.cos(ka) * kr, y + Math.sin(ka) * kr);
            }
        }
        shape.closePath();
        int alpha = (int) (255 * a);
        g.setColor(new Color(46, 40, 66, alpha));
        g.fill(shape);
        // Lit by the wormhole on the side facing it
        g.setStroke(new BasicStroke(2f));
        g.setColor(new Color(190, 170, 255, alpha * 3 / 4));
        g.draw(shape);
        // A tail of dust behind it
        g.setColor(new Color(170, 150, 255, alpha / 3));
        double tx = x - Math.cos(ang) * size * 3;
        double ty = y - Math.sin(ang) * size * 2.2;
        g.setStroke(new BasicStroke((float) Math.max(1, size * 0.6), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new java.awt.geom.Line2D.Double(x, y, tx, ty));
    }

    // ---------------------------------------------------------------
    // TUNNEL
    // ---------------------------------------------------------------

    private static void drawTunnel(Graphics2D g, int tick, Player ship) {

        int local = tick - APPROACH_END;
        double t = local / (double) (TUNNEL_END - APPROACH_END);
        double jolt = (tick >= JOLT && tick < JOLT + JOLT_TICKS) ? 1 - (tick - JOLT) / (double) JOLT_TICKS : 0;

        // The tunnel's far end, wandering a little
        double vx = W - 70;
        double vy = H / 2.0 + Math.sin(local * 0.03) * 24;

        // The colours drift as they go: violet, then teal, then gold near the end
        Color deep = mix3(new Color(40, 12, 80), new Color(10, 50, 80), new Color(80, 50, 20), t);
        Color tint = mix3(new Color(170, 120, 255), new Color(90, 230, 255), new Color(255, 210, 140), t);

        // The camera rolls with the tunnel and shakes, hard at the jolt
        double shake = 1.5 + t * 3 + jolt * 14;
        Graphics2D c = Cinematic.camera(g, 1.06, vx, vy, Math.sin(local * 0.025) * 0.05,
                                        Cinematic.shakeX(tick, shake), Cinematic.shakeY(tick, shake));

        c.setPaint(new GradientPaint(0, 0, new Color(10, 4, 34), (float) vx, 0, deep));
        c.fillRect(-120, -120, W + 240, H + 240);

        // Light pouring from the far end, and its rays
        c.setPaint(new RadialGradientPaint(new Point2D.Double(vx, vy), 280,
            new float[]{0f, 0.3f, 1f},
            new Color[]{new Color(230, 245, 255, 230), UI.alpha(tint, 120), UI.alpha(deep, 0)}));
        c.fill(new Ellipse2D.Double(vx - 280, vy - 280, 560, 560));
        Cinematic.rays(c, vx, vy, 900, 18, local * 0.006, tint, 0.22);

        // Ribbons twisting along the walls
        for (int k = 0; k < 4; k++) {
            Path2D ribbon = new Path2D.Double();
            for (int i = 0; i <= 26; i++) {
                double p = i / 26.0;
                double near = Math.pow(p, 2.2);
                double rx = vx - near * 1050;
                double half = (16 + near * 980) / 2;
                double ry = vy + Math.sin(k * Math.PI / 2 + p * 7 - local * 0.08) * half;
                if (i == 0) {
                    ribbon.moveTo(rx, ry);
                } else {
                    ribbon.lineTo(rx, ry);
                }
            }
            c.setStroke(new BasicStroke(6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            c.setColor(UI.alpha(tint, 40));
            c.draw(ribbon);
            c.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            c.setColor(UI.alpha(Color.WHITE, 90));
            c.draw(ribbon);
        }

        // Rings rushing past: they start small at the far end and sweep out past the ship
        int rings = 18;
        double speed = 0.010 + 0.006 * t;
        for (int i = rings - 1; i >= 0; i--) {
            double p = ((i / (double) rings) + local * speed) % 1.0;
            double near = Math.pow(p, 2.2);
            double rx = vx - near * 1050;
            double rh = 16 + near * 980;
            double rw = rh * 0.26;
            float hue = (float) (Color.RGBtoHSB(tint.getRed(), tint.getGreen(), tint.getBlue(), null)[0]
                                 + 0.08 * Math.sin(p * 6 + local * 0.05));
            Color rc = Color.getHSBColor(hue, 0.6f, 1f);
            int alpha = (int) (40 + 190 * Math.min(1.0, p * 1.6) * (1 - Math.max(0, p - 0.85) / 0.15));
            alpha = Math.max(0, Math.min(255, alpha));
            Ellipse2D ringShape = new Ellipse2D.Double(rx - rw / 2, vy - rh / 2, rw, rh);
            c.setStroke(new BasicStroke((float) (4 + near * 22)));
            c.setColor(UI.alpha(rc, alpha / 5));
            c.draw(ringShape);
            c.setStroke(new BasicStroke((float) (1.5 + near * 7)));
            c.setColor(UI.alpha(rc, alpha));
            c.draw(ringShape);
        }

        // A distant galaxy flies by, twice
        drawGlimpse(c, local, 40, vx, vy, new Color(255, 190, 230));
        drawGlimpse(c, local, 150, vx, vy, new Color(160, 230, 255));

        // Streaks of light flying past
        for (double[] s : STREAKS) {
            double p = (s[0] + local * (0.012 + s[2] * 0.02)) % 1.0;
            double near = Math.pow(p, 2.4);
            double sx = vx - near * 1100;
            double sy = vy + (s[1] - 0.5) * near * 900;
            double len = 6 + near * 140;
            c.setStroke(new BasicStroke((float) (1 + near * 2.4)));
            c.setColor(new Color(220, 240, 255, (int) (60 + 180 * Math.min(1.0, p * 1.5))));
            c.drawLine((int) sx, (int) sy, (int) (sx - len), (int) (sy + (s[1] - 0.5) * len * 0.8));
        }

        // Lightning crawling along the walls (and a burst of it at the jolt)
        int seedTick = local / 5;
        Random crackle = new Random(seedTick * 7919L);
        if (crackle.nextInt(3) == 0 || jolt > 0) {
            double bx = 80 + crackle.nextInt(520);
            boolean top = crackle.nextBoolean();
            double by = top ? 60 : H - 60;
            Cinematic.bolt(c, bx, by, bx + 140 + crackle.nextInt(120), by + (top ? 1 : -1) * (40 + crackle.nextInt(80)),
                           seedTick, tint, 0.9);
        }

        // The ship holds on inside its shimmering field, shaking harder as the tunnel speeds up
        double x = 230 + Math.sin(local * 0.9) * (1.5 + t * 4);
        double y = H / 2.0 + Math.sin(local * 0.07) * 18 + Math.cos(local * 1.3) * (1.5 + t * 4);
        drawWarpField(c, x, y, local, tint);
        Cinematic.engineTrail(c, x - 26 * 1.6, y, 1.6, 170, tick, tint, 0.9);
        drawShipAndPod(c, ship, x, y, 1.6, tick, shake, 0, 1.2 + jolt * 9, 1);

        // Speed lines rushing out of the far end
        Cinematic.speedLines(c, vx, vy, local, 26, 0.02, Color.WHITE, 0.45);

        c.dispose();

        Cinematic.vignette(g, 0.85f);

        // Coming through the edge: a flash and a shockwave
        if (local < 16) {
            Cinematic.flash(g, Color.WHITE, 1 - local / 16.0);
        }
        if (local < 48) {
            double sp = local / 48.0;
            Cinematic.shockwave(g, x, y, 30 + sp * 620, 0.8, tint, 1 - sp);
        }

        // The jolt: a hit of light and colour
        if (jolt > 0) {
            Cinematic.flash(g, new Color(255, 120, 160), jolt * 0.28);
        }
    }

    /** A galaxy seen far off, flying from the tunnel's end past the camera ("at" = when, in ticks). */
    private static void drawGlimpse(Graphics2D g, int local, int at, double vx, double vy, Color c) {

        double p = (local - at) / 70.0;
        if (p <= 0 || p >= 1) {
            return;
        }
        double near = Math.pow(p, 2.2);
        double x = vx - near * 1150;
        double y = vy - 60 - near * 260;
        double size = 10 + near * 220;
        double a = Math.min(1, p * 3) * (1 - Math.max(0, p - 0.7) / 0.3);

        Cinematic.glow(g, x, y, size, c, a * 0.8);
        Graphics2D r = (Graphics2D) g.create();
        r.translate(x, y);
        r.rotate(-0.4 + p);
        r.setStroke(new BasicStroke((float) Math.max(1, size * 0.05)));
        r.setColor(UI.alpha(Color.WHITE, (int) (150 * a)));
        r.draw(new Ellipse2D.Double(-size * 0.8, -size * 0.25, size * 1.6, size * 0.5));
        r.setColor(UI.alpha(c, (int) (120 * a)));
        r.drawArc((int) (-size * 0.55), (int) (-size * 0.18), (int) (size * 1.1), (int) (size * 0.36), 20, 140);
        r.drawArc((int) (-size * 0.55), (int) (-size * 0.18), (int) (size * 1.1), (int) (size * 0.36), 200, 140);
        r.dispose();
        Cinematic.glow(g, x, y, size * 0.18, Color.WHITE, a);
    }

    /** The field round the ship that keeps it whole in the tunnel: a shimmering bubble. */
    private static void drawWarpField(Graphics2D g, double x, double y, int local, Color tint) {

        double w = pod ? 190 : 130;
        double h = 92;
        double cx = x - (pod ? 40 : 6);
        Ellipse2D bubble = new Ellipse2D.Double(cx - w / 2, y - h / 2, w, h);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, y), (float) (w / 2),
            new float[]{0f, 0.75f, 1f},
            new Color[]{UI.alpha(tint, 0), UI.alpha(tint, 26), UI.alpha(tint, 90)}));
        g.fill(bubble);
        g.setStroke(new BasicStroke(1.4f));
        g.setColor(UI.alpha(Color.WHITE, 70));
        g.draw(bubble);
        // Highlights running round it
        g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(UI.alpha(Color.WHITE, 160));
        int start = (local * 9) % 360;
        g.draw(new java.awt.geom.Arc2D.Double(cx - w / 2, y - h / 2, w, h, start, 40, java.awt.geom.Arc2D.OPEN));
        g.draw(new java.awt.geom.Arc2D.Double(cx - w / 2, y - h / 2, w, h, start + 180, 25, java.awt.geom.Arc2D.OPEN));
    }

    /** The light at the end of the tunnel, swelling until the screen is white. */
    private static void drawLight(Graphics2D g, int tick, double t) {

        float cx = W - 70;
        float cy = H / 2f;
        Cinematic.rays(g, cx, cy, 300 + t * 900, 22, tick * 0.01, new Color(255, 240, 200), 0.4 + t * 0.6);
        Cinematic.streak(g, cx, cy, 200 + t * 700, 10 + t * 30, new Color(170, 220, 255), 0.5 + t * 0.5);

        double r = 40 + Math.pow(t, 1.6) * 900;
        g.setPaint(new RadialGradientPaint(new Point2D.Float(cx, cy), (float) r,
            new float[]{0f, 0.7f, 1f},
            new Color[]{Color.WHITE, new Color(255, 255, 255, 230), new Color(255, 255, 255, 0)}));
        g.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));

        Cinematic.flash(g, Color.WHITE, t * t);
    }

    // ---------------------------------------------------------------
    // HOME
    // ---------------------------------------------------------------

    private static void drawHome(Graphics2D g, int tick, Player ship, SpaceBackground space) {

        int local = tick - LIGHT_END;
        double t = local / (double) (TOTAL - LIGHT_END);

        // The camera settles: a slow drift back out
        Graphics2D c = Cinematic.camera(g, 1.08 - 0.08 * ease(t), 600, 300, 0, 0, 0);

        c.setPaint(new GradientPaint(0, 0, new Color(4, 8, 26), 0, H, new Color(10, 20, 50)));
        c.fillRect(-60, -60, W + 120, H + 120);
        c.setColor(new Color(210, 220, 255, 170));
        for (double[] s : STARS) {
            c.fillRect((int) (s[0] * W), (int) (s[1] * H), s[3] > 0.8 ? 2 : 1, s[3] > 0.8 ? 2 : 1);
        }

        // The sun, just off the top of the frame
        double sun = Math.min(1, t * 1.6);
        Cinematic.glow(c, 140, 40, 220, new Color(255, 220, 170), 0.5 * sun);
        Cinematic.rays(c, 140, 40, 520, 14, tick * 0.002, new Color(255, 230, 190), 0.13 * sun);

        // Earth, rising into view, its edge lit by the sun
        int ey = (int) (840 - ease(t) * 120);
        space.drawEarth(c, 600, ey, 430);
        c.setStroke(new BasicStroke(5f));
        c.setColor(new Color(140, 220, 255, (int) (140 * sun)));
        c.draw(new java.awt.geom.Arc2D.Double(600 - 432, ey - 432, 864, 864, 105, 55, java.awt.geom.Arc2D.OPEN));
        c.setStroke(new BasicStroke(14f));
        c.setColor(new Color(140, 220, 255, (int) (40 * sun)));
        c.draw(new java.awt.geom.Arc2D.Double(600 - 436, ey - 436, 872, 872, 100, 65, java.awt.geom.Arc2D.OPEN));

        // The ship and the pod glide in and slow down
        double x = -60 + (1 - Math.pow(1 - Math.min(1.0, t * 1.4), 3)) * 330;
        double y = 250 + Math.sin(local * 0.05) * 4;
        Cinematic.engineTrail(c, x - 26 * 1.5, y, 1.5, 120 * (1 - t * 0.6), tick, new Color(120, 220, 255), 0.8);
        drawShipAndPod(c, ship, x, y, 1.5, tick, 0, 0, 0, 1);

        c.dispose();

        // The sun's flare across the lens
        Cinematic.flare(g, 140, 40, 0.65 * sun, new Color(255, 210, 150));
        Cinematic.vignette(g, 0.5f);

        // "HOME", its letters drawing together
        if (local > 30) {
            float a = (float) Math.min(1.0, (local - 30) / 30.0);
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, a));
            g.setFont(UI.bold(34f));
            g.setColor(Color.WHITE);
            UI.tracked(g, "HOME", W / 2, 150, 14 + 26 * (1 - a));
            g.setComposite(AlphaComposite.SrcOver);
        }

        // Fading in from the white light
        Cinematic.flash(g, Color.WHITE, Math.max(0, 1 - t * 2.2));
    }

    // ---------------------------------------------------------------
    // THE SHIP AND HER ESCAPE POD
    // ---------------------------------------------------------------

    /**
     * The ship at (x, y) facing right, towing the escape pod on a glowing tether behind
     * it. Near the wormhole's edge both are stretched and split into red and blue (see
     * Cinematic.ship) and fade away.
     */
    private static void drawShipAndPod(Graphics2D g, Player ship, double x, double y, double scale, int tick,
                                       double shake, double stretch, double split, double alpha) {

        if (pod && alpha > 0.01) {
            // The pod, behind and a little below, swinging on its tether
            double sx = scale * (1 + stretch * 2.4);
            double sy = scale * (1 - Math.min(0.8, stretch * 0.55));
            double podX = x - 70 * sx;
            double podY = y + 10 * sy + Math.sin(tick * 0.06) * 4 * sy + Math.cos(tick * 1.1) * shake * 0.5;

            Graphics2D pg = (Graphics2D) g.create();
            pg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Math.min(1, alpha)));
            pg.setStroke(new BasicStroke((float) Math.max(1, scale)));
            pg.setColor(new Color(120, 220, 255, 140));
            pg.drawLine((int) (x - 26 * sx), (int) y, (int) (podX + 9 * sx), (int) podY);

            AffineTransform t = new AffineTransform();
            t.translate(podX, podY);
            t.scale(sx, sy);
            pg.transform(t);
            pg.setPaint(new RadialGradientPaint(new Point2D.Double(0, 0), 16f,
                new float[]{0f, 1f}, new Color[]{new Color(120, 220, 255, 110), new Color(120, 220, 255, 0)}));
            pg.fill(new Ellipse2D.Double(-16, -16, 32, 32));
            if (split > 0.3) {
                pg.setColor(new Color(255, 80, 110, 90));
                pg.fill(new Ellipse2D.Double(-10 - split / sx, -6, 20, 12));
                pg.setColor(new Color(80, 200, 255, 90));
                pg.fill(new Ellipse2D.Double(-10 + split / sx, -6, 20, 12));
            }
            pg.setColor(new Color(200, 205, 220));
            pg.fill(new Ellipse2D.Double(-10, -6, 20, 12));
            pg.setColor(new Color(110, 220, 255));
            pg.fill(new Ellipse2D.Double(-3, -3.5, 8, 7));
            pg.dispose();
        }

        Cinematic.ship(g, ship, x, y, scale, stretch, split, alpha);
    }

    // ---------------------------------------------------------------
    // SMALL HELPERS
    // ---------------------------------------------------------------

    /** A line of the pilot's speech in the bottom bar, fading in and out between two ticks. */
    private static void caption(Graphics2D g, String text, int tick, int from, int to) {

        if (tick < from || tick > to) {
            return;
        }

        float a = (float) Math.min(1.0, Math.min(tick - from, to - tick) / 15.0);
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0f, a)));
        g.setFont(UI.bold(15f));
        g.setColor(UI.GOLD);
        UI.center(g, text, W / 2, H - 70);
        g.setComposite(AlphaComposite.SrcOver);
    }

    private static double ease(double t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    /** Three colours in turn as t goes from 0 to 1. */
    private static Color mix3(Color a, Color b, Color c, double t) {
        return (t < 0.5) ? UI.mix(a, b, t * 2) : UI.mix(b, c, (t - 0.5) * 2);
    }

    /** Random points (x, y as 0 - 1), each with a speed and a brightness. */
    private static double[][] makeStars(int count, long seed) {

        Random r = new Random(seed);
        double[][] stars = new double[count][];
        for (int i = 0; i < count; i++) {
            stars[i] = new double[]{r.nextDouble(), r.nextDouble(), 0.3 + r.nextDouble() * 1.4, r.nextDouble()};
        }
        return stars;
    }
}
