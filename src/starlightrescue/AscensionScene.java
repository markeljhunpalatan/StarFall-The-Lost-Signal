package starlightrescue;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.util.Random;

/**
 * The pictures of the level 10 cinematic (see Ascension for when it plays). About fourteen
 * seconds, letterboxed, in four parts:
 *
 *   THE DRIFT    out of the dark, the ship glides into the middle of the screen
 *   THE CHARGE   ten sparks fly in from the edges, one for each level, and light a ring
 *                round the ship; the ring tightens and the camera pushes in
 *   THE BURST    a flash of gold: the ship glows gold, light pours out behind it and
 *                "MAX LEVEL" comes down over it
 *   NOW OPEN     the ship moves aside and what a top-level ship can now do is listed, one
 *                row at a time; then it fires its engines and is gone, and the screen goes dark
 *
 * Esc skips it: a note in the bottom bar says so.
 */
final class AscensionScene {

    private static final int W = GamePanel.SCREEN_WIDTH;
    private static final int H = GamePanel.SCREEN_HEIGHT;
    private static final double CX = W / 2.0;
    private static final double CY = H / 2.0 - 10;
    private static final double RING = 118;                    // the radius of the ring of ten sparks
    private static final double SCALE = 1.55;                  // the ship's size in the film
    static final Color GOLD_HOT = new Color(255, 236, 160);          // also the hangar's glow round a ship that has played it (see HangarBay)
    static final Color GOLD_DEEP = new Color(255, 160, 40);

    private static final double[][] STARS = makeStars(150, 41);

    private AscensionScene() { }

    static void draw(Graphics2D g0, Ascension a, Player ship) {

        int tick = a.tick;
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        double[] pos = shipAt(tick);
        double sx = pos[0];
        double sy = pos[1];

        // The camera: a slow push in as the ring tightens, a jolt at the burst, then back out
        double zoom = 1.0;
        if (tick < Ascension.BURST) {
            zoom = 1.0 + 0.22 * ease((tick - Ascension.DRIFT_END) / (double) (Ascension.BURST - Ascension.DRIFT_END));
        } else if (tick < Ascension.TITLE_END) {
            zoom = 1.0 + 0.22 * (1 - ease((tick - Ascension.BURST) / 70.0));
        }
        double shake = 0;
        if (tick > Ascension.BURST - 60 && tick < Ascension.BURST) {
            shake = Math.pow((tick - (Ascension.BURST - 60)) / 60.0, 2) * 5;
        } else if (tick >= Ascension.BURST && tick < Ascension.BURST + 40) {
            shake = (1 - (tick - Ascension.BURST) / 40.0) * 9;
        }
        Graphics2D c = Cinematic.camera(g, zoom, CX, CY, 0, Cinematic.shakeX(tick, shake), Cinematic.shakeY(tick, shake));

        drawSpace(c, tick);

        // Behind the ship: after the burst, light pours out of it
        double burst = since(tick, Ascension.BURST);
        if (tick >= Ascension.BURST && tick < Ascension.TOTAL - 20) {
            double glowIn = Math.min(1, burst / 20.0);
            double fade = (tick > Ascension.LEAVE) ? Math.max(0, 1 - (tick - Ascension.LEAVE) / 40.0) : 1;
            Cinematic.glow(c, sx, sy, 210 + 20 * Math.sin(tick * 0.05), GOLD_DEEP, 0.32 * glowIn * fade);
            Cinematic.rays(c, sx, sy, 380, 16, tick * 0.006, GOLD_HOT, 0.30 * glowIn * fade);
            Cinematic.rays(c, sx, sy, 260, 9, -tick * 0.011, Color.WHITE, 0.16 * glowIn * fade);
        }

        drawRing(c, tick, sx, sy);
        drawSparks(c, tick);

        // The ship (its engines burn gold once it has risen to the top level)
        if (tick >= Ascension.LEAVE) {
            double t = (tick - Ascension.LEAVE) / 80.0;
            Cinematic.engineTrail(c, sx - 34 * SCALE, sy + 2, SCALE, 90 + 520 * t, tick, GOLD_DEEP, 1.0);
            Cinematic.speedLines(c, sx, sy, tick, 26, 18 + t * 30, GOLD_HOT, Math.min(0.7, t * 2));
            Cinematic.ship(c, ship, sx, sy, SCALE, Math.min(0.8, t * t * 2.4), 0, 1);
        } else {
            Cinematic.ship(c, ship, sx, sy, SCALE, 0, 0, Math.min(1, tick / 50.0));
        }
        if (tick >= Ascension.BURST - 40) {
            double gold = (tick < Ascension.BURST) ? (tick - (Ascension.BURST - 40)) / 40.0 * 0.5
                        : 0.42 + 0.14 * Math.sin(tick * 0.09);
            if (tick > Ascension.LEAVE) {
                gold *= Math.max(0, 1 - (tick - Ascension.LEAVE) / 50.0);
            }
            Cinematic.goldShip(c, ship, sx, sy, SCALE, gold);
        }

        // The shockwaves of the burst
        if (tick >= Ascension.BURST && burst < 70) {
            Cinematic.shockwave(c, sx, sy, 20 + burst * 9, 0.55, GOLD_HOT, 1 - burst / 70.0);
            if (burst > 8) {
                Cinematic.shockwave(c, sx, sy, (burst - 8) * 6, 0.55, Color.WHITE, 0.7 * (1 - burst / 70.0));
            }
        }
        c.dispose();

        // The flash of the burst, over everything
        if (tick >= Ascension.BURST && burst < 36) {
            Cinematic.flash(g, new Color(255, 244, 210), 1 - burst / 36.0);
        }
        // The charge brightens the whole frame a little as it builds
        if (tick > Ascension.BURST - 30 && tick < Ascension.BURST) {
            Cinematic.flash(g, GOLD_HOT, (tick - (Ascension.BURST - 30)) / 30.0 * 0.22);
        }

        drawWords(g, a, tick);

        Cinematic.vignette(g, 0.8f);
        Cinematic.bars(g, Math.min(1.0, tick / 30.0));
        Cinematic.skipNote(g, tick, Ascension.TOTAL - 40);

        // In from black at the start, and out to black at the end
        if (tick < 40) {
            Cinematic.flash(g, Color.BLACK, 1 - tick / 40.0);
        } else if (tick > Ascension.TOTAL - 40) {
            Cinematic.flash(g, Color.BLACK, (tick - (Ascension.TOTAL - 40)) / 40.0);
        }

        g.dispose();
    }

    /** Where the ship is (its middle) at a tick. */
    static double[] shipAt(int tick) {

        double bob = Math.sin(tick * 0.045) * 4;
        if (tick < Ascension.DRIFT_END) {
            double t = ease(tick / (double) Ascension.DRIFT_END);
            return new double[]{-90 + (CX + 90) * t, CY + 30 * (1 - t) + bob};
        }
        if (tick < Ascension.TITLE_END) {
            return new double[]{CX, CY + bob};
        }
        double aside = ease((tick - Ascension.TITLE_END) / 50.0);
        double x = CX - 175 * aside;
        double y = CY + 30 * aside + bob;
        if (tick > Ascension.LEAVE) {
            double t = (tick - Ascension.LEAVE) / 80.0;
            x += Math.pow(t, 2.3) * 1100;
        }
        return new double[]{x, y};
    }

    // ---------------------------------------------------------------
    // SPACE
    // ---------------------------------------------------------------

    private static void drawSpace(Graphics2D g, int tick) {

        double warm = (tick >= Ascension.BURST) ? Math.min(1, since(tick, Ascension.BURST) / 60.0) : 0;
        Color top = UI.mix(new Color(6, 5, 22), new Color(26, 14, 8), warm);
        Color bottom = UI.mix(new Color(20, 10, 44), new Color(52, 26, 10), warm);
        g.setPaint(new GradientPaint(0, 0, top, 0, H, bottom));
        g.fillRect(-160, -160, W + 320, H + 320);

        // Stars drift past; they streak as the ship leaves
        double rush = (tick > Ascension.LEAVE) ? 1 + Math.pow((tick - Ascension.LEAVE) / 80.0, 2) * 30 : 1;
        for (double[] s : STARS) {
            double x = ((s[0] * W - tick * s[2] * 0.6 * rush) % W + W) % W;
            double y = s[1] * H;
            int a = (int) Math.min(230, 90 + s[3] * 140 * (0.7 + 0.3 * Math.sin(tick * 0.05 + s[0] * 40)));
            g.setColor(new Color(215, 220, 255, a));
            int len = (int) Math.max(1, s[2] * rush * 1.4);
            g.fillRect((int) x - len + 1, (int) y, len, s[3] > 0.85 ? 2 : 1);
        }
    }

    // ---------------------------------------------------------------
    // THE CHARGE: ten sparks and the ring they light
    // ---------------------------------------------------------------

    /** Where spark i sits on the ring round the ship (the ring turns slowly). */
    private static double[] pipAt(int i, int tick, double radius) {
        double angle = -Math.PI / 2 + i * Math.PI * 2 / Ascension.PIPS + tick * 0.004;
        return new double[]{CX + Math.cos(angle) * radius, CY + Math.sin(angle) * radius * 0.82};
    }

    /** How far the ring has tightened (1 = full size), as the burst comes. */
    private static double ringSize(int tick) {
        if (tick < Ascension.BURST - 34) {
            return 1;
        }
        return Math.max(0, 1 - ease((tick - (Ascension.BURST - 34)) / 34.0));
    }

    /** How many sparks have reached the ring. */
    static int lit(int tick) {
        int arrived = (tick - Ascension.PIP_FIRST - Ascension.PIP_FLIGHT) / Ascension.PIP_GAP + 1;
        return (tick < Ascension.PIP_FIRST + Ascension.PIP_FLIGHT) ? 0 : Math.min(Ascension.PIPS, arrived);
    }

    private static void drawRing(Graphics2D g, int tick, double sx, double sy) {

        if (tick < Ascension.PIP_FIRST || tick >= Ascension.BURST + 4) {
            return;
        }
        double size = ringSize(tick);
        double r = RING * size;
        int on = lit(tick);

        // The ring itself: a thin ellipse that brightens as it fills
        double fill = on / (double) Ascension.PIPS;
        g.setStroke(new BasicStroke(1.6f));
        g.setColor(UI.alpha(UI.mix(UI.VIOLET, UI.GOLD, fill), (int) (60 + 120 * fill)));
        g.draw(new Ellipse2D.Double(sx - r, sy - r * 0.82, r * 2, r * 1.64));

        // Its ten points: dim until a spark lights them, then gold with a glow
        for (int i = 0; i < Ascension.PIPS; i++) {
            double[] p = pipAt(i, tick, r);
            p[0] += sx - CX;
            p[1] += sy - CY;
            if (i < on) {
                Cinematic.glow(g, p[0], p[1], 16, UI.GOLD, 0.55);
                g.setColor(GOLD_HOT);
                g.fill(new Ellipse2D.Double(p[0] - 4, p[1] - 4, 8, 8));
            } else {
                g.setColor(UI.alpha(UI.MUTED, 140));
                g.draw(new Ellipse2D.Double(p[0] - 3.5, p[1] - 3.5, 7, 7));
            }
        }
    }

    /** The ten sparks, each flying in from the edge on a curve to its point on the ring. */
    private static void drawSparks(Graphics2D g, int tick) {

        for (int i = 0; i < Ascension.PIPS; i++) {
            int start = Ascension.PIP_FIRST + i * Ascension.PIP_GAP;
            double t = (tick - start) / (double) Ascension.PIP_FLIGHT;
            if (t < 0 || t >= 1) {
                continue;
            }
            double[] to = pipAt(i, tick, RING);
            double outAngle = -Math.PI / 2 + i * Math.PI * 2 / Ascension.PIPS + 0.9;
            double fx = CX + Math.cos(outAngle) * 520;
            double fy = CY + Math.sin(outAngle) * 420;
            for (int k = 0; k < 6; k++) {                      // a short fading tail
                double tk = Math.max(0, t - k * 0.04);
                double e = ease(tk);
                double bend = Math.sin(tk * Math.PI) * 70;     // a curve, not a straight line
                double px = fx + (to[0] - fx) * e + Math.cos(outAngle + Math.PI / 2) * bend;
                double py = fy + (to[1] - fy) * e + Math.sin(outAngle + Math.PI / 2) * bend;
                double rad = 5 - k * 0.7;
                g.setColor(UI.alpha(k == 0 ? Color.WHITE : UI.GOLD, (int) (230 * (1 - k / 6.0))));
                g.fill(new Ellipse2D.Double(px - rad, py - rad, rad * 2, rad * 2));
                if (k == 0) {
                    Cinematic.glow(g, px, py, 18, UI.GOLD, 0.6);
                }
            }
        }
    }

    // ---------------------------------------------------------------
    // WORDS
    // ---------------------------------------------------------------

    private static void drawWords(Graphics2D g, Ascension a, int tick) {

        // The drift: which ship this is
        if (tick > 40 && tick < Ascension.DRIFT_END + 30) {
            double alpha = Math.min(1, Math.min((tick - 40) / 25.0, (Ascension.DRIFT_END + 30 - tick) / 25.0));
            Composite old = g.getComposite();
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Math.max(0, alpha)));
            g.setFont(UI.bold(13f));
            g.setColor(UI.MUTED);
            UI.tracked(g, (a.shipName + " ship  ·  " + a.shipClass + " class").toUpperCase(), W / 2, 112, 3f);
            g.setFont(UI.bold(20f));
            g.setColor(UI.TEXT);
            UI.tracked(g, "THE LAST LEVEL IS IN REACH", W / 2, 142, 4f);
            g.setComposite(old);
        }

        // The charge: the level counting up under the ship
        if (tick >= Ascension.PIP_FIRST && tick < Ascension.BURST) {
            int on = lit(tick);
            g.setFont(UI.bold(18f));
            g.setColor(on >= Ascension.PIPS ? UI.GOLD : UI.TEXT);
            UI.tracked(g, "LEVEL " + Math.max(1, on), W / 2, H - 92, 4f);
        }

        // The burst: MAX LEVEL, coming down from a little too big
        if (tick >= Ascension.BURST + 6 && tick < Ascension.TITLE_END + 20) {
            double t = Math.min(1, since(tick, Ascension.BURST + 6) / 24.0);
            double out = (tick > Ascension.TITLE_END - 10) ? Math.max(0, 1 - (tick - (Ascension.TITLE_END - 10)) / 30.0) : 1;
            float size = (float) (50 * (1.5 - 0.5 * ease(t)));
            int alpha = (int) (255 * Math.min(1, t * 1.6) * out);
            g.setFont(UI.bold(size));
            UI.title(g, "MAX LEVEL", W / 2, 128, 6f, UI.alpha(GOLD_HOT, alpha), UI.alpha(GOLD_DEEP, alpha), 2);
            g.setFont(UI.bold(15f));
            g.setColor(UI.alpha(UI.TEXT, (int) (alpha * Math.min(1, since(tick, Ascension.BURST + 40) / 20.0))));
            UI.tracked(g, ("YOUR " + a.shipName + " ship has reached level 10").toUpperCase(), W / 2, H - 92, 2f);
        }

        // Now open: one row at a time on the right
        if (tick >= Ascension.TITLE_END + 6) {
            double out = (tick > Ascension.LEAVE - 24) ? Math.max(0, 1 - (tick - (Ascension.LEAVE - 24)) / 24.0) : 1;   // gone before the ship flies off
            int x = 432;
            g.setFont(UI.bold(13f));
            g.setColor(UI.alpha(UI.GOLD, (int) (255 * Math.min(1, since(tick, Ascension.TITLE_END + 6) / 20.0) * out)));
            UI.trackedLeft(g, "NOW OPEN TO THIS SHIP", x, 106, 3f);

            UI.Icon[] icons = {UI.Icon.STAR, null, UI.Icon.COIN, UI.Icon.CANNON, UI.Icon.SKULL, UI.Icon.BOLT};
            for (int i = 0; i < Ascension.UNLOCKS.length; i++) {
                int at = Ascension.ROW_FIRST + i * Ascension.ROW_GAP;
                if (tick < at) {
                    break;
                }
                double t = Math.min(1, (tick - at) / 18.0);
                int dx = (int) Math.round((1 - ease(t)) * 60);
                int alpha = (int) (255 * t * out);
                int y = 132 + i * 56;

                g.setColor(UI.alpha(new Color(30, 22, 12), (int) (alpha * 0.7)));
                g.fillRoundRect(x - 8 + dx, y, 340, 46, 10, 10);
                g.setColor(UI.alpha(UI.GOLD, (int) (alpha * 0.55)));
                g.drawRoundRect(x - 8 + dx, y, 340, 46, 10, 10);

                int ix = x + 14 + dx;
                int iy = y + 23;
                if (icons[i] == null) {
                    drawSwatches(g, ix, iy, alpha);
                } else {
                    Composite old = g.getComposite();
                    g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha / 255f));
                    UI.icon(g, icons[i], ix, iy, 18, UI.GOLD);
                    g.setComposite(old);
                }
                g.setFont(UI.bold(14f));
                g.setColor(UI.alpha(GOLD_HOT, alpha));
                g.drawString(Ascension.UNLOCKS[i][0], x + 34 + dx, y + 20);
                g.setFont(UI.plain(11f));
                g.setColor(UI.alpha(UI.TEXT, (int) (alpha * 0.85)));
                g.drawString(Ascension.UNLOCKS[i][1], x + 34 + dx, y + 37);
            }

            int last = Ascension.ROW_FIRST + (Ascension.UNLOCKS.length - 1) * Ascension.ROW_GAP + 20;
            if (tick > last) {
                g.setFont(UI.plain(12f));
                g.setColor(UI.alpha(UI.MUTED, (int) (255 * Math.min(1, (tick - last) / 20.0) * out)));
                UI.center(g, "Find them on the Pilot level screen", W / 2, H - 70);
            }
        }
    }

    /** The paint shop's mark: three little paint swatches. */
    private static void drawSwatches(Graphics2D g, int cx, int cy, int alpha) {
        Color[] cols = {UI.RED, UI.CYAN, UI.GOLD};
        for (int k = 0; k < 3; k++) {
            g.setColor(UI.alpha(cols[k], alpha));
            g.fillRect(cx - 9 + k * 6, cy - 8 + (k % 2) * 3, 6, 13);
        }
    }

    // ---------------------------------------------------------------

    private static double since(int tick, int from) {
        return Math.max(0, tick - from);
    }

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
