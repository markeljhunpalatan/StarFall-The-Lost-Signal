package starlightrescue;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;

/**
 * What the quick shop's purchases look like on the ship (see GamePanel.quickBuy). Each
 * one follows the ship as it moves, and lasts under a second:
 *
 *   SHIELD  a ring of light with six bright nodes spins in and closes on the ship; when
 *           it reaches it the force field snaps on with a flash, a pulse and sparks (the
 *           field only shows from then on: see shieldForming)
 *   AMMO    a stream of golden rounds flies out of the ammo gauge and arcs into the
 *           ship; when the last one is in, the magazine clacks home with a gold pulse
 *           and the gauge flashes
 *   REPAIR  a green scan sweeps over the hull from nose to tail, welding sparks burst
 *           from it, green crosses rise round it, and a heart floats up if it gained a life
 *   RAPID   orange sparks streak in from all round to the guns at the nose, which flare
 *           and fire three glowing chevrons ahead; lines of speed stream past the ship and
 *           the ammo gauge flashes orange (it reads "Unlimited" while rapid fire lasts)
 *
 * GamePanel starts them, ticks them (update) and plays their sounds; Screens draws them
 * behind the ship, in front of it, and over the HUD.
 */
final class ShopFx {

    enum Kind { SHIELD, AMMO, REPAIR, RAPID }

    static final int SHIELD_LOCK = 14;      // the ring reaches the ship: the field snaps on
    static final int SHIELD_TICKS = 36;
    static final int AMMO_ROUNDS = 10;
    static final int ROUND_GAP = 2;         // ticks between rounds leaving the gauge
    static final int ROUND_FLIGHT = 16;     // how long each round takes to reach the ship
    static final int AMMO_HOME = (AMMO_ROUNDS - 1) * ROUND_GAP + ROUND_FLIGHT;     // the last round is in
    static final int AMMO_TICKS = AMMO_HOME + 16;
    static final int REPAIR_SCAN = 28;      // how long the scan takes to cross the hull
    static final int REPAIR_TICKS = 56;
    static final int RAPID_FIRE = 16;       // the guns are charged: the chevrons fly
    static final int RAPID_TICKS = 50;

    private static final Color GOLD = new Color(255, 206, 84);
    private static final Color GREEN = UI.GREEN;
    private static final Color SPARK = new Color(255, 196, 110);
    private static final Color HOT = UI.ORANGE;

    // Where the ammo gauge is on the HUD (see BattleScreen.drawAmmo)
    private static final int GAUGE_X = 20;
    private static final int GAUGE_Y = 572;
    private static final int GAUGE_W = 148;
    private static final int GAUGE_H = 11;

    private final int[] age = {-1, -1, -1, -1};
    private boolean lifeGained;

    void start(Kind kind) {
        age[kind.ordinal()] = 0;
    }

    /** The repair kit: lifeGained shows a heart floating up. */
    void startRepair(boolean lifeGained) {
        this.lifeGained = lifeGained;
        start(Kind.REPAIR);
    }

    void clear() {
        java.util.Arrays.fill(age, -1);
    }

    /** How long ago a purchase started (-1 = not showing). */
    int age(Kind kind) {
        return age[kind.ordinal()];
    }

    /** True while the shield's ring is still closing in (the field isn't shown yet). */
    boolean shieldForming() {
        int a = age(Kind.SHIELD);
        return a >= 0 && a < SHIELD_LOCK;
    }

    void update() {
        int[] lengths = {SHIELD_TICKS, AMMO_TICKS, REPAIR_TICKS, RAPID_TICKS};
        for (int i = 0; i < age.length; i++) {
            if (age[i] >= 0 && ++age[i] > lengths[i]) {
                age[i] = -1;
            }
        }
    }

    // ---------------------------------------------------------------
    // DRAWING
    // ---------------------------------------------------------------

    /** Behind the ship: the repair's green glow. */
    void drawBehind(Graphics2D g, Player ship) {

        int a = age(Kind.REPAIR);
        if (a >= 0) {
            double k = Math.sin(Math.PI * a / (double) REPAIR_TICKS);
            int[] size = ship.shieldSize();
            double r = Math.max(size[0], size[1]) * 0.6;
            g.setPaint(new RadialGradientPaint(new Point2D.Double(ship.getCenterX(), ship.getCenterY()), (float) r,
                new float[]{0f, 1f}, new Color[]{UI.alpha(GREEN, (int) (110 * k)), UI.alpha(GREEN, 0)}));
            g.fill(new Ellipse2D.Double(ship.getCenterX() - r, ship.getCenterY() - r, r * 2, r * 2));
        }
    }

    /** In front of the ship: the shield forming, and the repair. */
    void drawFront(Graphics2D g, Player ship) {

        if (age(Kind.SHIELD) >= 0) {
            drawShield(g, ship, age(Kind.SHIELD));
        }
        if (age(Kind.REPAIR) >= 0) {
            drawRepair(g, ship, age(Kind.REPAIR));
        }
        if (age(Kind.RAPID) >= 0) {
            drawRapid(g, ship, age(Kind.RAPID));
        }
        g.setStroke(new BasicStroke(1f));
    }

    /** Over the HUD: the rounds flying out of the ammo gauge into the ship, and the gauge flashing. */
    void drawHud(Graphics2D g, Player ship) {

        if (age(Kind.AMMO) >= 0) {
            drawAmmo(g, ship, age(Kind.AMMO));
        }
        int rapid = age(Kind.RAPID) - RAPID_FIRE;
        if (rapid >= 0) {
            flashGauge(g, HOT, Math.min(1, rapid / (double) (RAPID_TICKS - RAPID_FIRE)));
        }
        g.setStroke(new BasicStroke(1f));
    }

    /** The ammo gauge lights up and a frame round it grows and fades (f: 0 - 1). */
    private static void flashGauge(Graphics2D g, Color c, double f) {
        g.setColor(UI.alpha(Color.WHITE, (int) (170 * (1 - f))));
        g.fillRect(GAUGE_X, GAUGE_Y, GAUGE_W, GAUGE_H);
        g.setStroke(new BasicStroke(2f));
        g.setColor(UI.alpha(c, (int) (220 * (1 - f))));
        int grow = (int) Math.round(4 * f);
        g.drawRect(GAUGE_X - 2 - grow, GAUGE_Y - 2 - grow, GAUGE_W + 4 + grow * 2, GAUGE_H + 4 + grow * 2);
    }

    // ---------- Shield ----------

    private void drawShield(Graphics2D g, Player ship, int a) {

        Color[] c = ShieldArt.colours(false);
        int[] size = ship.shieldSize();
        double cx = ship.getCenterX();
        double cy = ship.getCenterY();
        double rx = size[0] / 2.0;
        double ry = size[1] / 2.0;

        if (a < SHIELD_LOCK) {
            // The ring closes in, spinning, its six nodes trailing light
            double q = a / (double) SHIELD_LOCK;
            double k = 1 + 2.2 * (1 - Math.pow(q, 1.5));
            double alpha = 0.35 + 0.65 * q;
            g.setStroke(new BasicStroke((float) (1.5 + 2 * q)));
            g.setColor(UI.alpha(c[1], (int) (200 * alpha)));
            g.draw(new Ellipse2D.Double(cx - rx * k, cy - ry * k, rx * k * 2, ry * k * 2));
            double spin = a * 0.16;
            for (int n = 0; n < 6; n++) {
                for (int trail = 3; trail >= 0; trail--) {
                    double at = spin + n * Math.PI / 3 - trail * 0.1;
                    double kt = k + trail * 0.06;
                    int px = (int) Math.round(cx + Math.cos(at) * rx * kt);
                    int py = (int) Math.round(cy + Math.sin(at) * ry * kt);
                    int s = (trail == 0) ? 6 : 4;
                    g.setColor(trail == 0 ? Color.WHITE : UI.alpha(c[2], (int) (200 * alpha) - trail * 45));
                    g.fillRect(px - s / 2, py - s / 2, s, s);
                }
            }
            return;
        }

        int since = a - SHIELD_LOCK;

        // The field snaps on: a white flash over it
        if (since < 10) {
            double u = since / 10.0;
            g.setColor(UI.alpha(Color.WHITE, (int) (190 * (1 - u))));
            g.fill(new Ellipse2D.Double(cx - rx, cy - ry, rx * 2, ry * 2));
        }
        // A pulse rippling outward, and sparks thrown off the rim
        double u = Math.min(1, since / 20.0);
        double k = 1 + 0.9 * (1 - Math.pow(1 - u, 2));
        g.setStroke(new BasicStroke((float) (1 + 3 * (1 - u))));
        g.setColor(UI.alpha(UI.mix(Color.WHITE, c[1], u), (int) (230 * (1 - u))));
        g.draw(new Ellipse2D.Double(cx - rx * k, cy - ry * k, rx * k * 2, ry * k * 2));
        for (int n = 0; n < 12; n++) {
            double at = n * Math.PI / 6 + 0.2;
            double far = 1 + 0.7 * u * (0.7 + 0.3 * ((n * 0.37) % 1.0));
            int px = (int) Math.round(cx + Math.cos(at) * rx * far);
            int py = (int) Math.round(cy + Math.sin(at) * ry * far);
            g.setColor(UI.alpha(n % 2 == 0 ? Color.WHITE : c[2], (int) (255 * (1 - u))));
            g.fillRect(px - 2, py - 2, 4, 4);
        }
    }

    // ---------- Ammo ----------

    private void drawAmmo(Graphics2D g, Player ship, int a) {

        double tx = ship.getCenterX();
        double ty = ship.getCenterY();

        for (int i = 0; i < AMMO_ROUNDS; i++) {
            int start = i * ROUND_GAP;
            double t = (a - start) / (double) ROUND_FLIGHT;
            double sx = GAUGE_X + 6 + (GAUGE_W - 12) * i / (double) (AMMO_ROUNDS - 1);
            double sy = GAUGE_Y + GAUGE_H / 2.0;
            double bx = sx + (tx - sx) * 0.35;
            double by = Math.min(sy, ty) - 120 - 12 * (i % 3);
            if (t >= 0 && t < 1) {
                // A round in flight, speeding up as it goes, with a short trail
                for (int trail = 3; trail >= 0; trail--) {
                    double tt = Math.max(0, t - trail * 0.05);
                    double e = Math.pow(tt, 1.6);
                    double px = (1 - e) * (1 - e) * sx + 2 * (1 - e) * e * bx + e * e * tx;
                    double py = (1 - e) * (1 - e) * sy + 2 * (1 - e) * e * by + e * e * ty;
                    if (trail == 0) {
                        double e2 = Math.pow(Math.min(1, t + 0.04), 1.6);
                        double nx = (1 - e2) * (1 - e2) * sx + 2 * (1 - e2) * e2 * bx + e2 * e2 * tx;
                        double ny = (1 - e2) * (1 - e2) * sy + 2 * (1 - e2) * e2 * by + e2 * e2 * ty;
                        Graphics2D r = (Graphics2D) g.create();
                        r.translate(px, py);
                        r.rotate(Math.atan2(ny - py, nx - px));
                        r.setColor(new Color(150, 96, 30));
                        r.fillRect(-8, -3, 12, 6);
                        r.setColor(GOLD);
                        r.fillRect(-7, -3, 11, 4);
                        r.setColor(Color.WHITE);
                        r.fillRect(4, -2, 4, 4);
                        r.dispose();
                    } else {
                        g.setColor(UI.alpha(GOLD, 150 - trail * 40));
                        g.fillRect((int) Math.round(px) - 2, (int) Math.round(py) - 2, 4, 4);
                    }
                }
            } else if (t >= 1 && t < 1 + 5.0 / ROUND_FLIGHT) {
                // In: a little gold spark where it entered
                double q = (t - 1) * ROUND_FLIGHT / 5.0;
                for (int k = 0; k < 4; k++) {
                    double at = k * Math.PI / 2 + i;
                    double d = 4 + 10 * q;
                    g.setColor(UI.alpha(k % 2 == 0 ? Color.WHITE : GOLD, (int) (230 * (1 - q))));
                    g.fillRect((int) Math.round(tx + Math.cos(at) * d) - 1, (int) Math.round(ty + Math.sin(at) * d) - 1, 3, 3);
                }
            }
        }

        // The magazine clacks home: a gold pulse round the ship, and the gauge flashes
        int since = a - AMMO_HOME;
        if (since >= 0) {
            double u = Math.min(1, since / 14.0);
            int[] size = ship.shieldSize();
            double rx = size[0] / 2.0 * (0.7 + 0.6 * u);
            double ry = size[1] / 2.0 * (0.7 + 0.6 * u);
            g.setStroke(new BasicStroke((float) (1 + 3 * (1 - u))));
            g.setColor(UI.alpha(UI.mix(Color.WHITE, GOLD, u), (int) (230 * (1 - u))));
            g.draw(new Ellipse2D.Double(tx - rx, ty - ry, rx * 2, ry * 2));

            flashGauge(g, GOLD, Math.min(1, since / (double) (AMMO_TICKS - AMMO_HOME)));
        }
    }

    // ---------- Rapid fire ----------

    private void drawRapid(Graphics2D g, Player ship, int a) {

        int[] size = ship.shieldSize();
        double cx = ship.getCenterX();
        double cy = ship.getCenterY();
        double w = size[0] - ShieldArt.PAD_X * 2;
        double nx = cx + w / 2 - 2;             // the guns, at the nose
        double ny = cy;

        if (a < RAPID_FIRE) {
            // Charging: sparks rush in to the nose from all round, and it glows hotter and hotter
            double q = a / (double) RAPID_FIRE;
            for (int i = 0; i < 10; i++) {
                double at = i * Math.PI * 2 / 10 + 0.3;
                double start = (i % 3) * 0.12;
                double t = Math.max(0, Math.min(1, (q - start) / (1 - start)));
                if (t >= 1) {
                    continue;
                }
                double e = t * t;
                double d = (70 + 14 * (i % 2)) * (1 - e);
                double px = nx + Math.cos(at) * d;
                double py = ny + Math.sin(at) * d * 0.8;
                double tx = nx + Math.cos(at) * (d + 10 * (1 - e));
                double ty = ny + Math.sin(at) * (d + 10 * (1 - e)) * 0.8;
                g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.setColor(UI.alpha(HOT, (int) (120 + 135 * t)));
                g.draw(new java.awt.geom.Line2D.Double(tx, ty, px, py));
                g.setColor(i % 2 == 0 ? Color.WHITE : GOLD);
                g.fillRect((int) Math.round(px) - 2, (int) Math.round(py) - 2, 4, 4);
            }
            Cinematic.glow(g, nx, ny, 10 + 22 * q, UI.mix(HOT, Color.WHITE, 0.4), 0.4 + 0.6 * q);
            return;
        }

        int since = a - RAPID_FIRE;

        // The guns flare
        if (since < 10) {
            double u = since / 10.0;
            Cinematic.glow(g, nx, ny, 34 + 20 * u, UI.mix(HOT, Color.WHITE, 0.5), 1 - u);
            Cinematic.streak(g, nx + 10, ny, 90 * (1 - u * 0.5), 3 * (1 - u) + 1, UI.mix(HOT, Color.WHITE, 0.4), 1 - u);
        }

        // Three chevrons shooting ahead, one after another
        for (int k = 0; k < 3; k++) {
            int s = since - k * 5;
            if (s < 0 || s >= 22) {
                continue;
            }
            double u = s / 22.0;
            double x = nx + 10 + 170 * (1 - Math.pow(1 - u, 2));
            double arm = 9 + 9 * u;
            int alpha = (int) (255 * (1 - u));
            for (int layer = 0; layer < 2; layer++) {
                g.setStroke(new BasicStroke(layer == 0 ? 6f : 2.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.setColor(layer == 0 ? UI.alpha(HOT, alpha * 2 / 3) : UI.alpha(Color.WHITE, alpha));
                java.awt.geom.Path2D chevron = new java.awt.geom.Path2D.Double();
                chevron.moveTo(x - arm * 0.7, ny - arm);
                chevron.lineTo(x, ny);
                chevron.lineTo(x - arm * 0.7, ny + arm);
                g.draw(chevron);
            }
        }

        // Lines of speed streaming back past the ship
        double fade = 1 - since / (double) (RAPID_TICKS - RAPID_FIRE);
        g.setStroke(new BasicStroke(1.5f));
        for (int k = 0; k < 7; k++) {
            double ly = cy + (k - 3) * (size[1] / 7.0) + ((k * 0.37) % 1.0) * 4;
            double run = ((since * 9 + k * 37) % 120);
            double lx = nx - run;
            double len = 18 + 16 * ((k * 0.61) % 1.0);
            g.setColor(UI.alpha(k % 2 == 0 ? HOT : Color.WHITE, (int) (170 * fade)));
            g.draw(new java.awt.geom.Line2D.Double(lx, ly, lx - len, ly));
        }
    }

    // ---------- Repair ----------

    private void drawRepair(Graphics2D g, Player ship, int a) {

        int[] size = ship.shieldSize();
        double cx = ship.getCenterX();
        double cy = ship.getCenterY();
        double w = size[0] - ShieldArt.PAD_X * 2;
        double h = size[1] - ShieldArt.PAD_Y * 2;

        // The scan: a line of green light sweeping from nose to tail, the hull it has passed glowing
        if (a < REPAIR_SCAN + 6) {
            double q = Math.min(1, a / (double) REPAIR_SCAN);
            double fade = (a < REPAIR_SCAN) ? 1 : 1 - (a - REPAIR_SCAN) / 6.0;
            double front = cx + w / 2 + 8;
            double lx = front - (w + 16) * ExpeditionFinale.ease(q);
            int top = (int) Math.round(cy - h / 2 - 8);
            int ht = (int) Math.round(h + 16);
            for (int k = 0; k < 6; k++) {
                g.setColor(UI.alpha(GREEN, (int) ((70 - k * 11) * fade)));
                g.fillRect((int) Math.round(lx) + 2 + k * 4, top, 4, ht);
            }
            g.setColor(UI.alpha(UI.mix(GREEN, Color.WHITE, 0.6), (int) (240 * fade)));
            g.fillRect((int) Math.round(lx) - 1, top, 3, ht);
            g.setColor(UI.alpha(Color.WHITE, (int) (255 * fade)));
            g.fillRect((int) Math.round(lx) - 3, top - 2, 7, 3);
            g.fillRect((int) Math.round(lx) - 3, top + ht - 1, 7, 3);
        }

        // Welding sparks, in three bursts along the hull
        double[][] welds = {{0.28, -0.18, 5}, {-0.05, 0.22, 13}, {-0.3, -0.12, 21}};
        for (double[] wd : welds) {
            int s = a - (int) wd[2];
            if (s < 0 || s >= 16) {
                continue;
            }
            double wx = cx + wd[0] * w;
            double wy = cy + wd[1] * h;
            if (s < 6 && s % 2 == 0) {
                g.setColor(Color.WHITE);
                g.fillRect((int) Math.round(wx) - 2, (int) Math.round(wy) - 2, 5, 5);
            }
            for (int k = 0; k < 9; k++) {
                double at = -Math.PI / 2 + ((k * 0.618034) % 1.0 - 0.5) * 2.6;
                double speed = 1.6 + (k * 0.41 % 1.0) * 1.8;
                double px = wx + Math.cos(at) * speed * s;
                double py = wy + Math.sin(at) * speed * s + 0.12 * s * s;
                g.setColor(UI.alpha(k % 3 == 0 ? Color.WHITE : SPARK, (int) (255 * (1 - s / 16.0))));
                g.fillRect((int) Math.round(px) - 1, (int) Math.round(py) - 1, 2, 2);
            }
        }

        // Green crosses rising round the ship
        for (int i = 0; i < 6; i++) {
            int s = a - i * 5;
            if (s < 0 || s >= 26) {
                continue;
            }
            double q = s / 26.0;
            double px = cx + (((i * 0.61) % 1.0) - 0.5) * (w + 24);
            double py = cy + ((i % 2 == 0) ? -0.15 : 0.25) * h - 30 * q;
            int alpha = (int) (255 * Math.min(1, Math.min(s / 4.0, (1 - q) * 2)));
            int arm = (i % 3 == 0) ? 5 : 4;
            g.setColor(UI.alpha(UI.mix(GREEN, Color.BLACK, 0.4), alpha));
            g.fillRect((int) px - arm - 1, (int) py - 2, arm * 2 + 3, 5);
            g.fillRect((int) px - 2, (int) py - arm - 1, 5, arm * 2 + 3);
            g.setColor(UI.alpha(GREEN, alpha));
            g.fillRect((int) px - arm, (int) py - 1, arm * 2 + 1, 3);
            g.fillRect((int) px - 1, (int) py - arm, 3, arm * 2 + 1);
        }

        // An extra life: a heart pops up and floats away
        if (lifeGained && a >= 16) {
            int s = a - 16;
            double q = s / (double) (REPAIR_TICKS - 16);
            double pop = (s < 6) ? 1.5 - 0.5 * (s / 6.0) : 1;
            int alpha = (int) (255 * Math.min(1, (1 - q) * 3));
            int hy = (int) Math.round(cy - h / 2 - 16 - 22 * q);
            int size2 = (int) Math.round(14 * pop);
            Graphics2D hg = (Graphics2D) g.create();
            hg.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER, Math.max(0f, alpha / 255f)));
            int hx = (int) Math.round(cx) - 34;         // left of the price, which floats up on the right
            UI.icon(hg, UI.Icon.HEART, hx, hy, size2, UI.RED);
            hg.setFont(UI.bold(12f));
            hg.setColor(Color.BLACK);
            hg.drawString("+1", hx + 11, hy + 5);
            hg.setColor(Color.WHITE);
            hg.drawString("+1", hx + 10, hy + 4);
            hg.dispose();
        }
    }
}
