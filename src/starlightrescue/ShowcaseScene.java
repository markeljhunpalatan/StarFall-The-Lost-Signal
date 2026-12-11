package starlightrescue;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The pictures of the fully-upgraded cinematic (see Showcase for when it plays). About
 * thirteen seconds, letterboxed, in the hangar, in four parts:
 *
 *   FINAL FITTING   the hangar is dark but for a work light on the ship; the robot arms
 *                   fold away into the ceiling
 *   SYSTEMS CHECK   one by one, a lock closes on each of the six systems and its card reads
 *                   MAX; then a gold shine runs over the ship: "all systems at maximum"
 *   POWER UP        the lights slam on bank by bank, the clamps let go, the engines light,
 *                   the ship lifts off its cradle, the bay doors roll open onto space and
 *                   "FULLY UPGRADED" comes down over it
 *   LAUNCH          the engines build up and it is gone through the doors; the screen goes dark
 *
 * Esc skips it: a note in the bottom bar says so.
 */
final class ShowcaseScene {

    private static final int W = GamePanel.SCREEN_WIDTH;
    private static final int H = GamePanel.SCREEN_HEIGHT;
    private static final double CX = 400;
    private static final double REST_Y = 318;                 // the ship's middle, in its cradle
    private static final double SCALE = 3.0;                   // the ship's size in the film
    private static final double PART_SCALE = SCALE / HangarBay.SHIP_SCALE;

    private static final int CEILING = 120;                    // the bottom of the ceiling
    private static final int FLOOR = 440;                      // the top of the deck
    private static final int DOOR_X = 612;                     // the bay doors, in the right of the back wall
    private static final int DOOR_TOP = 146;
    private static final int DOOR_BOTTOM = 434;
    private static final int[] BANK_X = {160, 400, 640};       // the three banks of ceiling lights

    private static final Color STEEL_TOP = new Color(30, 37, 58);
    private static final Color STEEL_BOTTOM = new Color(16, 20, 34);
    private static final Color SEAM = new Color(44, 54, 82);
    private static final Color LAMP = new Color(214, 236, 255);

    /** Where each system's part sits on the ship (from its middle, in the bay's pixels: see HangarBay.target). */
    private static final double[][] PART_AT = {
        {62, 2},        // CANNONS: the guns on the nose
        {8, -14},       // AMMO CORE: on top, in the middle
        {-66, 2},       // ENGINES: at the back
        {-8, 13},       // HULL ARMOR: the belly plates
        {50, -10},      // TARGETING: the sight on top of the nose
        {4, 18}         // TRACTOR BEAM: the dish under the belly
    };

    /** Where each system's card goes: {x, y} of its top left corner. Back systems on the left, front on the right. */
    private static final int CARD_W = 196;
    private static final int CARD_H = 62;
    private static final int[][] CARD_AT = {
        {W - 30 - CARD_W, 248},     // CANNONS
        {30, 132},                  // AMMO CORE
        {30, 248},                  // ENGINES
        {30, 364},                  // HULL ARMOR
        {W - 30 - CARD_W, 132},     // TARGETING
        {W - 30 - CARD_W, 364}      // TRACTOR BEAM
    };

    private static final double[][] STARS = makeStars(70, 23);

    private ShowcaseScene() { }

    static void draw(Graphics2D g0, Showcase s, Player ship) {

        int tick = s.tick;
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        double[] pos = shipAt(tick);
        double sx = pos[0];
        double sy = pos[1];

        // The camera: a slow push in on the ship while its systems are checked, back out as it powers up
        double zoom = 1.0;
        if (tick < Showcase.CHECKED) {
            zoom = 1.0 + 0.06 * ease((tick - Showcase.CHECK_FIRST) / (double) (Showcase.CHECKED - Showcase.CHECK_FIRST));
        } else if (tick < Showcase.RELEASE + 40) {
            zoom = 1.0 + 0.06 * (1 - ease((tick - Showcase.CHECKED) / (double) (Showcase.RELEASE + 40 - Showcase.CHECKED)));
        }
        double shake = 0;
        if (tick > Showcase.LAUNCH - 30 && tick < Showcase.LAUNCH) {
            shake = (tick - (Showcase.LAUNCH - 30)) / 30.0 * 2.5;
        } else if (tick >= Showcase.LAUNCH && tick < Showcase.LAUNCH + 40) {
            shake = (1 - (tick - Showcase.LAUNCH) / 40.0) * 7;
        } else if (tick >= Showcase.RELEASE && tick < Showcase.RELEASE + 14) {
            shake = (1 - (tick - Showcase.RELEASE) / 14.0) * 2.5;
        }
        Graphics2D c = Cinematic.camera(g, zoom, CX, REST_Y, 0, Cinematic.shakeX(tick, shake), Cinematic.shakeY(tick, shake));

        drawRoom(c, tick);
        drawArms(c, tick);
        drawCradle(c, tick);

        // The ship: its engines light once the clamps let go, and roar as it leaves
        if (tick >= Showcase.RELEASE) {
            double length = 30 + 50 * Math.min(1, (tick - Showcase.RELEASE) / 40.0);
            Color flame = new Color(120, 210, 255);
            if (tick > Showcase.LAUNCH - 30) {
                double t = Math.min(1, (tick - (Showcase.LAUNCH - 30)) / 30.0);
                length += 50 * t + (tick > Showcase.LAUNCH ? (tick - Showcase.LAUNCH) * 9 : 0);
                flame = UI.mix(flame, Color.WHITE, t * 0.5);
            }
            Cinematic.engineTrail(c, sx - 31 * SCALE, sy + 2, SCALE, length, tick, flame, 1.0);
            Cinematic.glow(c, sx - 36 * SCALE, sy + 2, 60, flame, 0.35);
        }
        if (tick >= Showcase.LAUNCH) {
            double t = (tick - Showcase.LAUNCH) / 70.0;
            Cinematic.speedLines(c, sx, sy, tick, 22, 16 + t * 30, new Color(190, 225, 255), Math.min(0.6, t * 2));
            Cinematic.ship(c, ship, sx, sy, SCALE, Math.min(0.7, t * t * 2.2), 0, 1);
        } else {
            Cinematic.ship(c, ship, sx, sy, SCALE, 0, 0, 1);
        }

        // A gold shine runs over it once every system reads MAX, and again with the title
        Cinematic.goldShine(c, ship, sx, sy, SCALE, (tick - Showcase.CHECKED - 4) / 40.0);
        Cinematic.goldShine(c, ship, sx, sy, SCALE, (tick - Showcase.TITLE) / 40.0);

        c.dispose();

        // The room's own darkness, before the lights come on (the work light keeps the ship clear)
        double dark = darkness(tick);
        if (dark > 0.01) {
            Composite old = g.getComposite();
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) dark));
            g.setPaint(new java.awt.RadialGradientPaint(new java.awt.geom.Point2D.Double(sx, sy), 260,
                new float[]{0f, 0.45f, 1f}, new Color[]{new Color(0, 0, 0, 0), new Color(2, 3, 10, 150), new Color(2, 3, 10, 255)}));
            g.fillRect(0, 0, W, H);
            g.setComposite(old);
        }
        // The flash of each bank of lights slamming on
        for (int b = 0; b < Showcase.LIGHT_BANKS; b++) {
            int on = Showcase.LIGHTS + b * Showcase.LIGHT_GAP;
            if (tick >= on && tick < on + 10) {
                Cinematic.flash(g, LAMP, 0.16 * (1 - (tick - on) / 10.0));
            }
        }

        // The systems check's cards, over the darkness so they can be read
        Graphics2D top = Cinematic.camera(g, zoom, CX, REST_Y, 0, Cinematic.shakeX(tick, shake), Cinematic.shakeY(tick, shake));
        drawChecks(top, s, tick, sx, sy);
        top.dispose();

        drawWords(g, s, tick);

        Cinematic.vignette(g, 0.7f);
        Cinematic.bars(g, Math.min(1.0, tick / 30.0));

        Cinematic.skipNote(g, tick, Showcase.TOTAL - 50);

        // In from black at the start, and out to black at the end
        if (tick < 40) {
            Cinematic.flash(g, Color.BLACK, 1 - tick / 40.0);
        } else if (tick > Showcase.TOTAL - 50) {
            Cinematic.flash(g, Color.BLACK, Math.min(1, (tick - (Showcase.TOTAL - 50)) / 50.0));
        }

        g.dispose();
    }

    /** Where the ship is (its middle) at a tick. */
    static double[] shipAt(int tick) {

        double y = REST_Y;
        double x = CX;
        if (tick > Showcase.RELEASE + 6) {
            double rise = ease((tick - Showcase.RELEASE - 6) / 50.0);
            y -= 34 * rise;
            y += Math.sin((tick - Showcase.RELEASE) * 0.05) * 3 * rise;
        }
        if (tick > Showcase.LAUNCH - 30 && tick < Showcase.LAUNCH) {
            x -= 10 * ease((tick - (Showcase.LAUNCH - 30)) / 30.0);         // it settles back on its engines...
        } else if (tick >= Showcase.LAUNCH) {
            double t = (tick - Showcase.LAUNCH) / 70.0;
            x += -10 + Math.pow(t, 2.3) * 900;                               // ...and is gone
        }
        return new double[]{x, y};
    }

    /** How dark the room is (0 - 0.75): dark until the lights come on, bank by bank. */
    static double darkness(int tick) {
        int on = banksOn(tick);
        return 0.72 * (1 - on / (double) Showcase.LIGHT_BANKS);
    }

    /** How many banks of lights are on (each flickers a moment as it comes on). */
    static int banksOn(int tick) {
        int on = 0;
        for (int b = 0; b < Showcase.LIGHT_BANKS; b++) {
            int start = Showcase.LIGHTS + b * Showcase.LIGHT_GAP;
            if (tick >= start && !(tick < start + 8 && (tick - start) % 3 == 1)) {
                on++;
            }
        }
        return on;
    }

    // ---------------------------------------------------------------
    // THE HANGAR
    // ---------------------------------------------------------------

    private static void drawRoom(Graphics2D g, int tick) {

        // The back wall: steel panels
        g.setPaint(new GradientPaint(0, CEILING, STEEL_TOP, 0, FLOOR, STEEL_BOTTOM));
        g.fillRect(-60, CEILING - 10, W + 120, FLOOR - CEILING + 20);
        g.setColor(SEAM);
        g.setStroke(new BasicStroke(2f));
        for (int x = 40; x < DOOR_X; x += 96) {
            g.drawLine(x, CEILING, x, FLOOR);
        }
        g.drawLine(-60, 230, DOOR_X, 230);
        g.drawLine(-60, 340, DOOR_X, 340);
        // Little status lights along the wall: they turn green as the systems pass
        int passed = 0;
        for (int t = 0; t < Showcase.SYSTEMS; t++) {
            if (tick >= Showcase.checkAt(t) + 12) {
                passed++;
            }
        }
        for (int i = 0; i < Showcase.SYSTEMS; i++) {
            Color lamp = i < passed ? UI.GREEN : new Color(150, 40, 50);
            g.setColor(UI.alpha(lamp, 220));
            g.fillRect(70 + i * 16, 206, 8, 5);
        }
        g.setFont(UI.bold(12f));
        g.setColor(new Color(64, 78, 112));
        g.drawString("BAY 07", 70, 196);

        drawDoors(g, tick);

        // The ceiling and its three banks of lights
        g.setColor(new Color(9, 11, 20));
        g.fillRect(-60, -60, W + 120, CEILING + 60);
        g.setColor(new Color(26, 32, 50));
        g.fillRect(-60, CEILING - 14, W + 120, 14);
        g.setColor(new Color(46, 56, 84));
        g.fillRect(-60, CEILING - 14, W + 120, 2);
        int on = banksOn(tick);
        for (int b = 0; b < BANK_X.length; b++) {
            boolean lit = b < on;
            int bx = BANK_X[b];
            g.setColor(lit ? LAMP : new Color(40, 46, 64));
            g.fillRect(bx - 70, CEILING - 10, 140, 7);
            if (lit) {
                // A cone of light down to the deck
                Polygon cone = new Polygon(new int[]{bx - 70, bx + 70, bx + 150, bx - 150},
                                           new int[]{CEILING - 3, CEILING - 3, FLOOR + 60, FLOOR + 60}, 4);
                g.setPaint(new GradientPaint(0, CEILING, UI.alpha(LAMP, 46), 0, FLOOR + 60, UI.alpha(LAMP, 0)));
                g.fill(cone);
                Cinematic.glow(g, bx, CEILING - 6, 90, LAMP, 0.25);
            }
        }
        // Before the lights: one work light on the ship
        double work = Math.max(0, 1 - on / 2.0);
        if (work > 0) {
            Polygon beam = new Polygon(new int[]{(int) CX - 20, (int) CX + 20, (int) CX + 170, (int) CX - 170},
                                       new int[]{CEILING - 3, CEILING - 3, FLOOR + 20, FLOOR + 20}, 4);
            g.setPaint(new GradientPaint(0, CEILING, new Color(170, 210, 255, (int) (70 * work)), 0, FLOOR + 20, new Color(170, 210, 255, 0)));
            g.fill(beam);
        }

        // The deck
        g.setPaint(new GradientPaint(0, FLOOR, new Color(26, 30, 46), 0, H, new Color(10, 12, 20)));
        g.fillRect(-60, FLOOR, W + 120, H - FLOOR + 60);
        g.setColor(new Color(50, 60, 88));
        g.fillRect(-60, FLOOR, W + 120, 3);
        for (int x = -40; x < W + 60; x += 28) {                 // the hazard stripe along the deck's edge
            g.setColor(new Color(170, 130, 30));
            g.fillPolygon(new int[]{x, x + 14, x + 8, x - 6}, new int[]{FLOOR + 6, FLOOR + 6, FLOOR + 14, FLOOR + 14}, 4);
        }
        g.setColor(new Color(36, 44, 66));
        for (int x = -40; x < W + 60; x += 120) {
            g.drawLine(x, FLOOR + 18, x - 60, H);
        }
        // Light from the open doors, across the deck
        double open = doorsOpen(tick);
        if (open > 0) {
            Polygon spill = new Polygon(new int[]{DOOR_X, W + 60, W + 60, DOOR_X - 260},
                                        new int[]{FLOOR, FLOOR, H, H}, 4);
            g.setPaint(new GradientPaint(DOOR_X, 0, new Color(120, 170, 255, (int) (60 * open)), DOOR_X - 260, 0, new Color(120, 170, 255, 0)));
            g.fill(spill);
        }
    }

    /** How far open the bay doors are (0 - 1). */
    static double doorsOpen(int tick) {
        return ease((tick - Showcase.DOORS) / (double) (Showcase.DOORS_OPEN - Showcase.DOORS));
    }

    private static void drawDoors(Graphics2D g, int tick) {

        Shape old = g.getClip();
        Rectangle2D frame = new Rectangle2D.Double(DOOR_X, DOOR_TOP, W + 60 - DOOR_X, DOOR_BOTTOM - DOOR_TOP);
        g.clip(frame);

        // Space beyond, with a planet's edge
        g.setPaint(new GradientPaint(0, DOOR_TOP, new Color(4, 6, 20), 0, DOOR_BOTTOM, new Color(16, 12, 40)));
        g.fill(frame);
        for (double[] st : STARS) {
            double x = DOOR_X + ((st[0] * 260 - tick * st[2] * 0.15) % 260 + 260) % 260;
            double y = DOOR_TOP + st[1] * (DOOR_BOTTOM - DOOR_TOP);
            g.setColor(new Color(215, 225, 255, (int) (120 + 120 * st[3])));
            g.fillRect((int) x, (int) y, st[3] > 0.8 ? 2 : 1, st[3] > 0.8 ? 2 : 1);
        }
        g.setPaint(new java.awt.RadialGradientPaint(new java.awt.geom.Point2D.Double(W + 40, DOOR_BOTTOM + 170), 260,
            new float[]{0f, 0.82f, 0.9f, 1f}, new Color[]{new Color(40, 90, 170), new Color(30, 70, 150), new Color(120, 190, 255), new Color(120, 190, 255, 0)}));
        g.fill(new Ellipse2D.Double(W + 40 - 260, DOOR_BOTTOM + 170 - 260, 520, 520));

        // The two doors: the top one rolls up, the bottom one down
        double open = doorsOpen(tick);
        double half = (DOOR_BOTTOM - DOOR_TOP) / 2.0;
        double topEdge = DOOR_TOP + half * (1 - open);
        double bottomEdge = DOOR_TOP + half + half * open;
        drawDoorHalf(g, DOOR_TOP - half * open, topEdge, true);
        drawDoorHalf(g, bottomEdge, DOOR_BOTTOM + half * open, false);
        g.setClip(old);

        // The frame round the doors
        g.setColor(new Color(52, 62, 92));
        g.setStroke(new BasicStroke(6f));
        g.drawLine(DOOR_X - 3, DOOR_TOP - 3, DOOR_X - 3, DOOR_BOTTOM + 3);
        g.drawLine(DOOR_X - 3, DOOR_TOP - 3, W + 60, DOOR_TOP - 3);
        g.drawLine(DOOR_X - 3, DOOR_BOTTOM + 3, W + 60, DOOR_BOTTOM + 3);
        // A warning light that turns while the doors move
        if (tick >= Showcase.DOORS - 10 && tick < Showcase.DOORS_OPEN + 20) {
            double turn = Math.sin(tick * 0.35);
            Cinematic.glow(g, DOOR_X - 3, DOOR_TOP - 16, 22, UI.ORANGE, 0.5 + 0.4 * turn);
            g.setColor(UI.ORANGE);
            g.fillRect(DOOR_X - 8, DOOR_TOP - 20, 10, 7);
        }
    }

    private static void drawDoorHalf(Graphics2D g, double top, double bottom, boolean upper) {

        if (bottom - top < 1) {
            return;
        }
        g.setPaint(new GradientPaint(0, (float) top, new Color(40, 48, 72), 0, (float) bottom, new Color(28, 34, 52)));
        g.fill(new Rectangle2D.Double(DOOR_X, top, W + 60 - DOOR_X, bottom - top));
        g.setColor(new Color(54, 64, 94));
        g.setStroke(new BasicStroke(1.5f));
        for (double y = top + 22; y < bottom - 6; y += 30) {
            g.draw(new Line2D.Double(DOOR_X, y, W + 60, y));
        }
        // Hazard stripes along the edge where the doors meet
        double edge = upper ? bottom - 12 : top;
        for (int x = DOOR_X - 10; x < W + 60; x += 22) {
            g.setColor(new Color(190, 140, 30));
            g.fillPolygon(new int[]{x, x + 11, x + 23, x + 12}, new int[]{(int) edge, (int) edge, (int) edge + 12, (int) edge + 12}, 4);
        }
        g.setFont(UI.bold(26f));
        g.setColor(new Color(60, 72, 104));
        g.drawString("07", DOOR_X + 70, (float) (upper ? bottom - 26 : top + 50));
    }

    // ---------------------------------------------------------------
    // THE ROBOT ARMS AND THE CRADLE
    // ---------------------------------------------------------------

    /** The two robot arms folding away into the ceiling, their work done. */
    private static void drawArms(Graphics2D g, int tick) {

        if (tick >= Showcase.ARMS_UP + 10) {
            return;
        }
        double t = ease(tick / (double) Showcase.ARMS_UP);
        double[][] base = {{CX - 120, CEILING - 8}, {CX + 120, CEILING - 8}};
        double[][] start = {{CX - 40, REST_Y - 30}, {CX + 60, REST_Y - 26}};
        for (int a = 0; a < 2; a++) {
            double tipX = start[a][0] + (base[a][0] - start[a][0]) * t;
            double tipY = start[a][1] + (CEILING - 60 - start[a][1]) * t;
            double midX = (base[a][0] + tipX) / 2 + (a == 0 ? -50 : 50) * (1 - t);
            double midY = (base[a][1] + tipY) / 2 + 10;
            g.setStroke(new BasicStroke(12f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(150, 110, 30));
            g.draw(new Line2D.Double(base[a][0], base[a][1], midX, midY));
            g.draw(new Line2D.Double(midX, midY, tipX, tipY));
            g.setStroke(new BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(220, 170, 60));
            g.draw(new Line2D.Double(base[a][0], base[a][1], midX, midY));
            g.draw(new Line2D.Double(midX, midY, tipX, tipY));
            g.setColor(new Color(60, 66, 90));
            g.fill(new Ellipse2D.Double(midX - 7, midY - 7, 14, 14));
            g.fill(new Ellipse2D.Double(tipX - 6, tipY - 6, 12, 12));
            Cinematic.glow(g, tipX, tipY, 12, UI.CYAN, 0.6 * (1 - t));
        }
    }

    /** The pad the ship sits on, and the two clamps that hold it until it is released. */
    private static void drawCradle(Graphics2D g, int tick) {

        double release = ease((tick - Showcase.RELEASE) / 24.0);
        // The pad
        g.setPaint(new GradientPaint(0, FLOOR - 34, new Color(48, 56, 82), 0, FLOOR, new Color(26, 30, 46)));
        g.fillRect((int) CX - 120, FLOOR - 30, 240, 30);
        g.setColor(new Color(70, 82, 118));
        g.fillRect((int) CX - 120, FLOOR - 30, 240, 3);
        for (int i = 0; i < 6; i++) {                             // its lights run outward once the ship lifts
            boolean lit = tick > Showcase.RELEASE && ((tick - Showcase.RELEASE) / 6 + i) % 6 == 0;
            g.setColor(lit ? UI.CYAN : new Color(40, 60, 90));
            g.fillRect((int) CX - 105 + i * 40, FLOOR - 18, 14, 4);
        }
        // The clamps: posts with hooks under the ship's belly, that drop and swing open
        for (int side = -1; side <= 1; side += 2) {
            double px = CX + side * 52;
            double top = REST_Y + 50 + release * 18;
            g.setColor(new Color(60, 70, 100));
            g.fill(new Rectangle2D.Double(px - 6, top, 12, FLOOR - 30 - top));
            Graphics2D h = (Graphics2D) g.create();
            h.translate(px, top);
            h.rotate(side * release * 1.1);
            h.setColor(new Color(200, 150, 40));
            h.fill(new Rectangle2D.Double(-side * 2 - 4, -12, 8, 14));
            h.fill(new Rectangle2D.Double(side > 0 ? -12 : 0, -14, 12, 5));
            h.dispose();
        }
        // Vapour as the clamps let go
        if (tick >= Showcase.RELEASE && tick < Showcase.RELEASE + 50) {
            double t = (tick - Showcase.RELEASE) / 50.0;
            Random r = new Random(7);
            for (int i = 0; i < 14; i++) {
                double dir = (i % 2 == 0) ? -1 : 1;
                double px = CX + dir * (40 + r.nextDouble() * 40) + dir * t * (60 + r.nextDouble() * 80);
                double py = FLOOR - 34 - t * (10 + r.nextDouble() * 30);
                double rad = 8 + t * 22;
                g.setColor(new Color(200, 215, 240, (int) (90 * (1 - t))));
                g.fill(new Ellipse2D.Double(px - rad, py - rad * 0.6, rad * 2, rad * 1.2));
            }
        }
    }

    // ---------------------------------------------------------------
    // THE SYSTEMS CHECK
    // ---------------------------------------------------------------

    /** Where system t's part is on the screen, with the ship at (sx, sy). */
    static double[] partAt(int t, double sx, double sy) {
        return new double[]{sx + PART_AT[t][0] * PART_SCALE, sy + PART_AT[t][1] * PART_SCALE};
    }

    private static void drawChecks(Graphics2D g, Showcase s, int tick, double sx, double sy) {

        // The cards clear away as the ship powers up
        double out = (tick > Showcase.RELEASE - 24) ? Math.max(0, 1 - (tick - (Showcase.RELEASE - 24)) / 24.0) : 1;
        if (out <= 0) {
            return;
        }

        for (int t = 0; t < Showcase.SYSTEMS; t++) {

            int since = tick - Showcase.checkAt(t);
            if (since < 0) {
                continue;
            }
            boolean max = since >= 12;
            Color accent = max ? UI.GOLD : UI.CYAN;
            double[] spot = partAt(t, sx, sy);
            int[] card = CARD_AT[t];
            boolean left = card[0] < CX;
            double edgeX = left ? card[0] + CARD_W : card[0];
            double edgeY = card[1] + CARD_H / 2.0;

            // A lock closes on the part
            double size = 34 - 22 * ease(since / 12.0);
            Cinematic.lockOn(g, spot[0], spot[1], size, accent, out, null);
            if (max && since < 30) {
                Cinematic.glow(g, spot[0], spot[1], 30, UI.GOLD, 0.5 * (1 - (since - 12) / 18.0) * out);
            }

            // A line out to its card
            double reach = Math.min(1, Math.max(0, (since - 4) / 10.0));
            if (reach > 0) {
                double ex = spot[0] + (edgeX - spot[0]) * reach;
                double ey = spot[1] + (edgeY - spot[1]) * reach;
                g.setStroke(new BasicStroke(1.5f));
                g.setColor(UI.alpha(accent, (int) (200 * out)));
                g.draw(new Line2D.Double(spot[0], spot[1], ex, ey));
                g.fill(new Ellipse2D.Double(spot[0] - 3, spot[1] - 3, 6, 6));
            }

            // The card: the system, what it now does, and a full bar that reads MAX
            double show = Math.min(1, Math.max(0, (since - 10) / 10.0)) * out;
            if (show > 0) {
                drawCard(g, card[0], card[1], Upgrades.NAMES[t], s.parts[t], max, show);
            }
        }
    }

    private static void drawCard(Graphics2D g0, int x, int y, String name, String text, boolean max, double alpha) {

        Graphics2D g = (Graphics2D) g0.create();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Math.min(1, alpha)));
        g.setColor(new Color(8, 12, 30, 215));
        g.fillRect(x, y, CARD_W, CARD_H);
        g.setColor(max ? UI.GOLD : UI.CYAN);
        g.setStroke(new BasicStroke(1.5f));
        g.drawRect(x, y, CARD_W, CARD_H);
        g.fillRect(x, y, 3, CARD_H);

        g.setFont(UI.bold(12f));
        g.drawString(name, x + 10, y + 16);
        if (max) {
            UI.badge(g, "MAX", x + CARD_W - 44, y + 5, UI.GOLD);
        }
        g.setFont(UI.plain(10f));
        g.setColor(UI.TEXT);
        List<String> lines = wrap(g, text == null ? "" : text, CARD_W - 18, 2);
        for (int i = 0; i < lines.size(); i++) {
            g.drawString(lines.get(i), x + 10, y + 31 + i * 12);
        }
        UI.segments(g, x + 10, y + CARD_H - 9, CARD_W - 20, 4, 5, 5, max ? UI.GOLD : UI.CYAN);
        g.dispose();
    }

    /** Splits text into at most "most" lines that fit "width" (the last one ends in "..." if it is cut). */
    private static List<String> wrap(Graphics2D g, String text, int width, int most) {

        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        String[] words = text.split(" ");
        for (int i = 0; i < words.length; i++) {
            String next = line.length() == 0 ? words[i] : line + " " + words[i];
            if (UI.width(g, next) <= width || line.length() == 0) {
                line.setLength(0);
                line.append(next);
                continue;
            }
            if (lines.size() == most - 1) {
                String cut = line.toString();
                while (cut.length() > 1 && UI.width(g, cut + "...") > width) {
                    cut = cut.substring(0, cut.length() - 1);
                }
                lines.add(cut.trim() + "...");
                return lines;
            }
            lines.add(line.toString());
            line.setLength(0);
            line.append(words[i]);
        }
        if (line.length() > 0) {
            lines.add(line.toString());
        }
        return lines;
    }

    // ---------------------------------------------------------------
    // THE WORDS
    // ---------------------------------------------------------------

    private static void drawWords(Graphics2D g, Showcase s, int tick) {

        // The start: which ship this is
        if (tick > 30 && tick < Showcase.CHECK_FIRST + 20) {
            double alpha = Math.min(1, Math.min((tick - 30) / 25.0, (Showcase.CHECK_FIRST + 20 - tick) / 25.0));
            Composite old = g.getComposite();
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Math.max(0, alpha)));
            g.setFont(UI.bold(13f));
            g.setColor(UI.MUTED);
            UI.tracked(g, (s.shipName + " ship  ·  " + s.shipClass + " class").toUpperCase(), W / 2, 82, 3f);
            g.setFont(UI.bold(18f));
            g.setColor(UI.TEXT);
            UI.tracked(g, "FINAL FITTING COMPLETE", W / 2, H - 68, 4f);
            g.setComposite(old);
        }

        // The check: which system, then "all systems at maximum"
        if (tick >= Showcase.CHECK_FIRST && tick < Showcase.CHECKED) {
            int t = Math.min(Showcase.SYSTEMS - 1, (tick - Showcase.CHECK_FIRST) / Showcase.CHECK_GAP);
            g.setFont(UI.bold(15f));
            g.setColor(UI.TEXT);
            UI.tracked(g, "SYSTEMS CHECK  " + (t + 1) + " / " + Showcase.SYSTEMS, W / 2, H - 68, 3f);
        } else if (tick >= Showcase.CHECKED && tick < Showcase.TITLE - 10) {
            double alpha = Math.min(1, Math.min((tick - Showcase.CHECKED) / 12.0, (Showcase.TITLE - 10 - tick) / 20.0));
            g.setFont(UI.bold(18f));
            g.setColor(UI.alpha(UI.GOLD, (int) (255 * Math.max(0, alpha))));
            UI.tracked(g, "ALL SYSTEMS AT MAXIMUM", W / 2, H - 68, 4f);
        }

        // The title: FULLY UPGRADED, coming down from a little too big
        if (tick >= Showcase.TITLE && tick < Showcase.LAUNCH + 50) {
            double t = Math.min(1, (tick - Showcase.TITLE) / 24.0);
            double out = (tick > Showcase.LAUNCH + 10) ? Math.max(0, 1 - (tick - (Showcase.LAUNCH + 10)) / 40.0) : 1;
            float size = (float) (44 * (1.5 - 0.5 * ease(t)));
            int alpha = (int) (255 * Math.min(1, t * 1.6) * out);
            g.setFont(UI.bold(size));
            UI.title(g, "FULLY UPGRADED", W / 2, 108, 6f, UI.alpha(AscensionScene.GOLD_HOT, alpha), UI.alpha(AscensionScene.GOLD_DEEP, alpha), 2);
            g.setFont(UI.bold(14f));
            g.setColor(UI.alpha(UI.TEXT, (int) (alpha * Math.min(1, Math.max(0, tick - Showcase.TITLE - 30) / 20.0))));
            UI.tracked(g, ("Your " + s.shipName + " ship  ·  every system at its top level").toUpperCase(), W / 2, H - 68, 2f);
        }
    }

    // ---------------------------------------------------------------

    private static double ease(double t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    private static double[][] makeStars(int count, long seed) {
        Random r = new Random(seed);
        double[][] stars = new double[count][];
        for (int i = 0; i < count; i++) {
            stars[i] = new double[]{r.nextDouble(), r.nextDouble(), 0.3 + r.nextDouble() * 1.4, r.nextDouble()};
        }
        return stars;
    }
}
