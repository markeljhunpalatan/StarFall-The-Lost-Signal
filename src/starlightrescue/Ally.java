package starlightrescue;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;

/**
 * A hired wingman. It flies just in front of the player, shoots at aliens and
 * can be shot down. It looks like the "Void - Main Ship" (see AllyArt): its hull
 * gets more battered as it is damaged, and its two wing cannons take turns firing.
 *
 * Allies are disposable:
 *   - they CANNOT be healed. Nothing in the game adds health to an ally: repair
 *     kits, repair pickups, boss supplies and nano-repair only touch the ship.
 *   - they never add lives to the player.
 *   - once an ally is destroyed it is gone. Hire a new one (the quick shop, key 5).
 *   - only one ally can be on your wing at a time (GamePanel holds at most one).
 *
 * THE ARRIVAL: a hired wingman doesn't just appear. A tear of light opens at the left
 * edge of the screen and it streaks out of hyperspace, curving in behind you with a
 * ribbon of light and fading copies of itself. It overshoots its spot, brakes, and
 * locks on to your wing with a burst of light, then does a victory roll while its
 * health bar fills up ("WINGMAN READY"). It can't shoot until it has arrived, nothing
 * collides with it on the way in, and it can't be hurt for a moment after.
 */
public class Ally {

    static final int MAX_HEALTH = 100;
    static final int WIDTH = (int) Math.round(26 * AllyArt.SCALE);     // the hull of its ship: 26 x 30 sheet pixels
    static final int HEIGHT = (int) Math.round(30 * AllyArt.SCALE);

    static final int SHOT_INTERVAL = 16;   // ticks between shots
    static final int SHOT_DAMAGE = 8;      // damage of each shot
    static final int HIT_COOLDOWN = 20;    // ticks of safety after a hit (stops one meteor hurting it every tick)

    private static final int FOLLOW_GAP = 80;   // how far in front of the player's centre it flies

    // THE ARRIVAL (see the class comment), in ticks since it was hired
    static final int FLY_IN = 26;                   // streaking in from the edge of the screen
    static final int ARRIVAL = 90;                  // the whole show, ending with the WINGMAN READY tag
    private static final int TEAR = 16;             // how long the tear of light stays open
    private static final int ROLL = 22;             // its victory roll, right after it arrives
    private static final int SHIELDED = FLY_IN + 18;        // it can't be hurt until then
    private static final int OVERSHOOT = 26;        // how far past its spot it flies before braking
    private static final Color WARP = new Color(143, 248, 226);     // the colour of its shield
    private static final Color SPARK = new Color(249, 194, 43);     // the colour of its engine flame

    private final double startX;        // where it comes out of hyperspace
    private final double startY;
    private double arriveX;             // where it locked on to your wing (its centre)
    private double arriveY;
    private final double[][] wake = new double[9][];        // its last spots while it streaked in (newest first)
    private boolean justArrived = false;

    private double x;
    private double y;
    private int health = MAX_HEALTH;
    private int shotCooldown = 0;
    private int hitCooldown = 0;
    private int tick = 0;
    private int sinceShot = 99;         // ticks since its cannons last fired (they kick back, then settle)
    private boolean topGun = false;     // which wing cannon fired last
    private boolean racing = false;     // true while it races to keep up (its engine roars)

    public Ally(int playerCenterX, int playerCenterY) {

        // It comes out of hyperspace off the left edge, above you (or below, near the top)
        double spotY = playerCenterY - HEIGHT / 2.0;
        startX = -WIDTH - 20;
        startY = (spotY - 130 > GamePanel.PLAY_TOP) ? spotY - 130 : Math.min(GamePanel.PLAY_BOTTOM - HEIGHT, spotY + 130);
        x = startX;
        y = startY;
    }

    /**
     * Moves the ally to stay on the player's wing and counts down its gun.
     *
     * @return true on the ticks when the ally fires a shot
     */
    public boolean update(int playerCenterX, int playerCenterY) {

        tick++;
        sinceShot++;

        if (hitCooldown > 0) {
            hitCooldown--;
        }

        double oldX = x;
        double oldY = y;

        if (tick <= FLY_IN) {

            // Streaking in: a curve from the tear of light to just past its spot, slowing hard
            double p = 1 - Math.pow(1 - tick / (double) FLY_IN, 3);
            double endX = Math.min(GamePanel.SCREEN_WIDTH - WIDTH - 2, playerCenterX + FOLLOW_GAP + OVERSHOOT);
            double endY = Math.max(GamePanel.PLAY_TOP, Math.min(GamePanel.PLAY_BOTTOM - HEIGHT, playerCenterY - HEIGHT / 2.0));
            double bendX = (startX + endX) / 2;     // level with where it started, so it swoops into place
            x = (1 - p) * (1 - p) * startX + 2 * (1 - p) * p * bendX + p * p * endX;
            y = (1 - p) * (1 - p) * startY + 2 * (1 - p) * p * startY + p * p * endY;
            racing = true;
            pushWake(new double[]{x, y + HEIGHT / 2.0});
            if (tick == FLY_IN) {
                justArrived = true;
                arriveX = x + WIDTH / 2.0;
                arriveY = y + HEIGHT / 2.0;
            }
            return false;                           // no shooting on the way in
        }
        pushWake(null);                             // the ribbon it streaked in on fades away

        // Glide toward its spot, so it looks like it is flying alongside you
        x += (playerCenterX + FOLLOW_GAP - x) * 0.15;
        y += (playerCenterY - HEIGHT / 2.0 - y) * 0.12;
        y = Math.max(GamePanel.PLAY_TOP, Math.min(GamePanel.PLAY_BOTTOM - HEIGHT, y));

        // The ship can fly to the right edge, so the wingman must stay on screen too
        x = Math.min(GamePanel.SCREEN_WIDTH - WIDTH - 2, x);

        racing = Math.abs(x - oldX) > 1.6 || Math.abs(y - oldY) > 2.5;

        if (shotCooldown > 0) {
            shotCooldown--;
            return false;
        }

        // The two wing cannons take turns
        shotCooldown = SHOT_INTERVAL;
        topGun = !topGun;
        sinceShot = 0;
        return true;
    }

    /**
     * Something hit the ally. Returns false if the hit did not count (the ally
     * is still recovering from the last one).
     */
    public boolean takeHit(int damage) {

        if (hitCooldown > 0 || isDead() || tick < SHIELDED) {
            return false;
        }

        health = Math.max(0, health - damage);
        hitCooldown = HIT_COOLDOWN;
        return true;
    }

    public boolean isDead() {
        return health <= 0;
    }

    /** True while it is still streaking in: it can't be hit, and nothing collides with it. */
    public boolean isArriving() {
        return tick < FLY_IN;
    }

    /** True once, on the tick it locks on to your wing (the game plays a sound). */
    public boolean consumeArrived() {
        boolean arrived = justArrived;
        justArrived = false;
        return arrived;
    }

    private void pushWake(double[] spot) {
        System.arraycopy(wake, 0, wake, 1, wake.length - 1);
        wake[0] = spot;
    }

    /** How long the ally has been on the wing, in ticks. */
    public int ticksAlive() {
        return tick;
    }

    public int getHealth() {
        return health;
    }

    /** Where a shot leaves the wing cannon that just fired. */
    public int getGunX() {
        return (int) Math.round(x) + AllyArt.GUN_X;
    }

    public int getGunY() {
        return (int) Math.round(y) + (topGun ? AllyArt.TOP_GUN_Y : AllyArt.BOTTOM_GUN_Y);
    }

    /** True while it races to keep up with you (its engine roars). */
    public boolean isRacing() {
        return racing;
    }

    public int getCenterX() {
        return (int) Math.round(x) + WIDTH / 2;
    }

    public int getCenterY() {
        return (int) Math.round(y) + HEIGHT / 2;
    }

    /**
     * A smaller hitbox than the drawing, like the player's ship: the core of the hull
     * (the wing tips and cannons stick out past it), so it is about as easy to hit as before.
     */
    public Rectangle getBounds() {
        return new Rectangle((int) Math.round(x) + 5, (int) Math.round(y) + 9, WIDTH - 10, HEIGHT - 18);
    }

    public void draw(Graphics2D g0) {

        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        int ix = (int) Math.round(x);
        int iy = (int) Math.round(y);
        boolean flashing = hitCooldown > 0;
        double fraction = health / (double) MAX_HEALTH;

        if (tick < ARRIVAL) {
            drawArrivalBehind(g);
        }

        // The ship from the "Void - Main Ship" parts; the plain shapes below are only for missing art
        int cannonFrame = (sinceShot < AllyArt.CANNON_FRAMES * 2) ? sinceShot / 2 : 0;
        if (AllyArt.hasArt()) {
            Graphics2D ship = (Graphics2D) g.create();
            if (tick >= FLY_IN && tick < FLY_IN + ROLL) {
                // The victory roll: it turns over once along its length
                double roll = Math.cos(2 * Math.PI * (tick - FLY_IN) / (double) ROLL);
                double cy = iy + HEIGHT / 2.0;
                ship.translate(0, cy);
                ship.scale(1, Math.abs(roll) < 0.12 ? Math.copySign(0.12, roll) : roll);
                ship.translate(0, -cy);
            }
            AllyArt.draw(ship, ix, iy, tick, fraction, cannonFrame, racing, hitCooldown,
                         hitCooldown > HIT_COOLDOWN - 4 || (tick >= FLY_IN && tick < FLY_IN + 4));
            ship.dispose();
            if (tick < ARRIVAL) {
                drawArrivalFront(g, ix, iy);
            }
            drawHealthBar(g, ix, iy, fraction * barFill());
            g.dispose();
            return;
        }

        // Engine flame, flickering behind the ship
        int flame = 6 + (tick / 2) % 3 * 3;
        g.setColor(new Color(90, 255, 190, 170));
        g.fillPolygon(new int[]{ix - 1, ix - 1 - flame, ix - 1},
                      new int[]{iy + 8, iy + HEIGHT / 2, iy + 18}, 3);

        // Soft glow
        g.setColor(new Color(72, 236, 152, 40));
        g.fillOval(ix - 6, iy - 4, WIDTH + 12, HEIGHT + 8);

        // Wings
        g.setColor(flashing ? new Color(255, 200, 200) : new Color(40, 150, 105));
        g.fillPolygon(new int[]{ix + 8, ix + 18, ix + 26}, new int[]{iy + 11, iy - 1, iy + 11}, 3);
        g.fillPolygon(new int[]{ix + 8, ix + 18, ix + 26}, new int[]{iy + 15, iy + 27, iy + 15}, 3);

        // Diamond-shaped body, like the player's ship
        Polygon body = new Polygon(
            new int[]{ix, ix + 20, ix + WIDTH, ix + 20},
            new int[]{iy + HEIGHT / 2, iy, iy + HEIGHT / 2, iy + HEIGHT},
            4
        );
        g.setColor(flashing ? Color.WHITE : new Color(96, 240, 170));
        g.fillPolygon(body);

        // Cockpit and gun tip
        g.setColor(new Color(235, 255, 245));
        g.fillOval(ix + 21, iy + 8, 9, 8);
        g.setColor(Color.WHITE);
        g.fillRect(ix + WIDTH - 2, iy + HEIGHT / 2 - 1, 3, 3);

        drawHealthBar(g, ix, iy, fraction * barFill());
        g.dispose();
    }

    // ---------- The arrival ----------

    /** How full its health bar is drawn: empty on the way in, filling up once it arrives. */
    private double barFill() {
        return Math.max(0, Math.min(1, (tick - FLY_IN) / 24.0));
    }

    /** Behind the ship: the tear of light it comes out of, the ribbon it streaks in on, and its fading copies. */
    private void drawArrivalBehind(Graphics2D g) {

        // The tear of light at the edge of the screen
        if (tick < TEAR) {
            double open = Math.sin(Math.PI * Math.min(1, (tick + 1) / (double) TEAR));
            double tx = 4;
            double ty = startY + HEIGHT / 2.0;
            double h = 92 * open;
            double r = h * 0.9;
            g.setPaint(new RadialGradientPaint(new Point2D.Double(tx, ty), (float) Math.max(1, r),
                new float[]{0f, 1f}, new Color[]{UI.alpha(WARP, (int) (150 * open)), UI.alpha(WARP, 0)}));
            g.fill(new Ellipse2D.Double(tx - r, ty - r, r * 2, r * 2));
            g.setColor(UI.alpha(WARP, (int) (230 * open)));
            g.fill(new Ellipse2D.Double(tx - 7 * open, ty - h / 2, 14 * open, h));
            g.setColor(UI.alpha(Color.WHITE, (int) (255 * open)));
            g.fill(new Ellipse2D.Double(tx - 3 * open, ty - h * 0.42, 6 * open, h * 0.84));
            g.setStroke(new BasicStroke(1.5f));
            for (int k = 0; k < 5; k++) {
                double sy = ty + (k - 2) * h * 0.16;
                double len = (30 + 26 * ((k * 0.61) % 1.0)) * open;
                g.setColor(UI.alpha(k % 2 == 0 ? Color.WHITE : WARP, (int) (170 * open)));
                g.draw(new Line2D.Double(tx, sy, tx + len, sy));
            }
        }

        // The ribbon of light it streaks in on (from its engine back along its path)
        int count = 0;
        while (count < wake.length && wake[count] != null) {
            count++;
        }
        int start = 0;
        while (start < wake.length && wake[start] == null) {
            start++;
        }
        if (start < wake.length) {
            int end = start;
            while (end < wake.length && wake[end] != null) {
                end++;
            }
            if (end - start >= 2) {
                double[][] points = new double[end - start + (start == 0 ? 1 : 0)][];
                int n = 0;
                if (start == 0) {
                    points[n++] = new double[]{x + 4, y + HEIGHT / 2.0};
                }
                for (int i = start; i < end; i++) {
                    points[n++] = wake[i];
                }
                double strength = (start == 0) ? 1.4 : 1.4 * (1 - start / (double) wake.length);
                IntroShip.ribbon(g, points, 1.5, strength, WARP);
            }
        }

        // Fading copies of itself along the way
        if (count > 0) {
            for (int i = 2; i < count; i += 3) {
                Graphics2D ghost = (Graphics2D) g.create();
                ghost.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) (0.5 * (1 - i / (double) wake.length))));
                AllyArt.draw(ghost, (int) Math.round(wake[i][0]), (int) Math.round(wake[i][1] - HEIGHT / 2.0), tick, 1, 0, true, 0, false);
                ghost.dispose();
            }
        }

        // Locking on: a ring of light and a burst of sparks where it arrived
        int since = tick - FLY_IN;
        if (since >= 0 && since < 18) {
            double q = since / 18.0;
            double r = 16 + 50 * (1 - Math.pow(1 - q, 2));
            g.setStroke(new BasicStroke((float) (1 + 3.5 * (1 - q))));
            g.setColor(UI.alpha(UI.mix(Color.WHITE, WARP, q), (int) (235 * (1 - q))));
            g.draw(new Ellipse2D.Double(arriveX - r, arriveY - r, r * 2, r * 2));
            if (since >= 3) {
                double r2 = r * 0.7;
                g.setStroke(new BasicStroke(1.2f));
                g.setColor(UI.alpha(WARP, (int) (150 * (1 - q))));
                g.draw(new Ellipse2D.Double(arriveX - r2, arriveY - r2, r2 * 2, r2 * 2));
            }
            g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            for (int k = 0; k < 12; k++) {
                double a = k * Math.PI * 2 / 12 + 0.26;
                double far = 10 + 58 * (1 - Math.pow(1 - q, 2)) * (0.7 + 0.3 * ((k * 0.37) % 1.0));
                double near = far * 0.62;
                g.setColor(UI.alpha(k % 3 == 0 ? SPARK : (k % 3 == 1 ? Color.WHITE : WARP), (int) (255 * (1 - q))));
                g.draw(new Line2D.Double(arriveX + Math.cos(a) * near, arriveY + Math.sin(a) * near,
                                         arriveX + Math.cos(a) * far, arriveY + Math.sin(a) * far));
            }
        }
        g.setStroke(new BasicStroke(1f));
    }

    /** In front of the ship: the flash as it locks on, and the WINGMAN READY tag. */
    private void drawArrivalFront(Graphics2D g, int ix, int iy) {

        int since = tick - FLY_IN;
        if (since >= 0 && since < 9) {
            double q = since / 9.0;
            double r = 30 + 24 * q;
            double cx = ix + WIDTH / 2.0;
            double cy = iy + HEIGHT / 2.0;
            g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), (float) r, new float[]{0f, 0.35f, 1f},
                new Color[]{UI.alpha(Color.WHITE, (int) (230 * (1 - q))), UI.alpha(WARP, (int) (140 * (1 - q))), UI.alpha(WARP, 0)}));
            g.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        }

        if (since >= 6) {
            double in = Math.min(1, (since - 6) / 6.0);
            double out = Math.min(1, (ARRIVAL - tick) / 14.0);
            int a = (int) (255 * Math.max(0, Math.min(in, out)));
            int rise = (int) Math.round(6 * (1 - in));
            g.setFont(UI.bold(11f));
            int cx = ix + WIDTH / 2;
            int base = iy - 13 + rise;
            g.setColor(UI.alpha(Color.BLACK, a * 3 / 4));
            UI.tracked(g, "WINGMAN READY", cx + 1, base + 1, 1.5f);
            g.setColor(UI.alpha(UI.mix(WARP, Color.WHITE, 0.25), a));
            UI.tracked(g, "WINGMAN READY", cx, base, 1.5f);
        }
    }

    /** Its health bar, above the ship (it never refills). */
    private void drawHealthBar(Graphics2D g, int ix, int iy, double fraction) {

        if (tick < FLY_IN) {
            return;
        }

        Color bar = (fraction > 0.5) ? UI.GREEN : (fraction > 0.25 ? UI.GOLD : UI.RED);

        g.setColor(new Color(0, 0, 0, 150));
        g.fillRect(ix, iy - 8, WIDTH, 4);
        g.setColor(bar);
        g.fillRect(ix, iy - 8, (int) Math.round(WIDTH * fraction), 4);
    }
}
