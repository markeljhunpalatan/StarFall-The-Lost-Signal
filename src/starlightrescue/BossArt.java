package starlightrescue;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The ship bosses, drawn with the ship pictures from the artwork pack. (The golem
 * has its own animations: see GolemArt.)
 *
 * Each boss design uses one pack ship (Vanguard = Ship3, Warship = Ship4,
 * Mothership = Ship6, Dreadnought = Ship1, Hive Queen = Ship2). The pictures face
 * right, so they are turned round to face the player. Each boss also:
 *   - keeps its exhaust flames, which flicker at the back of the hull
 *   - blinks three lights on the hull
 *   - gets its colour turned round the wheel, and more so for each repeat in Hardcore
 *   - smokes once it is below half health, and burns below a quarter
 *   - breaks apart with the pack's own explosion frames when it is destroyed
 *
 * The boss's box (width x height) is still its hitbox, so the fights play the same.
 */
final class BossArt {

    /** The pack ship used for each boss design (0 - 4). */
    private static final int[] SHIP_FOR_DESIGN = {3, 4, 6, 1, 2};

    /** How far each design's colours turn round the wheel. */
    private static final double[] DESIGN_HUE = {265, 185, 0, 0, 160};

    /** How many explosion frames each design's ship has in resources/sprites/boss. */
    private static final int[] BLAST_FRAMES = {11, 11, 11, 10, 12};

    /** The glow behind each design (its main colour). */
    private static final Color[] GLOW = {
        new Color(255, 150, 60), new Color(70, 150, 255), new Color(160, 80, 255),
        new Color(150, 150, 170), new Color(120, 230, 90)
    };

    private static final Map<Integer, BufferedImage> HULLS = new HashMap<>();

    private BossArt() { }

    /** The design's ship, cropped to what is drawn and coloured for its tier (made once). */
    private static BufferedImage hull(int design, int tier) {

        int key = design * 100 + Math.min(tier, 99);
        BufferedImage picture = HULLS.get(key);

        if (picture == null) {
            String path = "boss/ship" + SHIP_FOR_DESIGN[design] + ".png";
            double hue = DESIGN_HUE[design] + tier * 35;
            picture = Sprites.trim(Sprites.tinted(path, hue));
            HULLS.put(key, picture);
        }

        return picture;
    }

    /** The explosion frames for a design, played when that boss is destroyed. */
    static BufferedImage[] blastFrames(int design) {

        // The golem is stone, not a ship, so it gets bursts with no ship pieces in them
        if (design == Boss.GOLEM) {
            return GolemArt.blastFrames();
        }

        if (design == Boss.EXECUTIONER) {
            return ExecutionerArt.blastFrames();
        }

        return Sprites.range("boss/blast" + SHIP_FOR_DESIGN[design] + "_", 0, BLAST_FRAMES[design] - 1);
    }

    /**
     * Draws a boss in its box (bx, by, w, h).
     *
     * @param phase    how angry the boss is (0 - 2): its flames and lights speed up
     * @param tier     which repeat this is in Hardcore (0 for the first)
     * @param hit      true for a few ticks after a hit (a white flash)
     * @param health   health as a fraction (0.0 - 1.0): below half it smokes, below a quarter it burns
     * @param boss     the boss itself, for what its version shows (the Assault's blade heat, the Battery's aim)
     */
    static void draw(Graphics2D g, int design, int version, int bx, int by, int w, int h, int tick,
                     int phase, int tier, boolean hit, double health, Boss boss) {

        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        BufferedImage hull = hull(design, tier);
        double cx = bx + w / 2.0;
        double cy = by + h / 2.0 + bob(tick);

        Color glow = GLOW[design];

        if (hull == null) {
            g2.setColor(new Color(glow.getRed(), glow.getGreen(), glow.getBlue(), 40));
            g2.fillOval(bx - 6, by + 4, w + 12, h - 8);
            drawFallback(g2, bx, by, w, h, design);
            g2.dispose();
            return;
        }

        // Fit the ship into the box, keeping its proportions
        double scale = fit(hull, w, h);
        double drawW = hull.getWidth() * scale;
        double drawH = hull.getHeight() * scale;

        // Lit from behind so the hull stands out from the sky: a soft glow the shape of the ship
        // (a Carrier's shield shell lights it instead)
        if (version != 2) {
            for (int i = 0; i < 3; i++) {
                double grow = 1.18 - i * 0.12;
                g2.setColor(new Color(glow.getRed(), glow.getGreen(), glow.getBlue(), 16 + i * 8));
                g2.fill(new Ellipse2D.Double(cx - drawW * grow / 2, cy - drawH * (grow + 0.1) / 2, drawW * grow, drawH * (grow + 0.1)));
            }
        }

        // Exhaust flames at the back (the right, once the ship is turned round)
        drawFlames(g2, design, cx + drawW / 2 - drawW * 0.06, cy, scale, tick, phase);

        // The hull, turned to face the player
        AffineTransform old = g2.getTransform();
        g2.translate(cx, cy);
        g2.scale(-scale, scale);
        g2.drawImage(hull, (int) Math.round(-hull.getWidth() / 2.0), (int) Math.round(-hull.getHeight() / 2.0), null);
        g2.setTransform(old);

        drawLights(g2, bx, by, w, h, tick, phase, design);
        double[] frame = {cx, cy, drawW, drawH};
        if (version == 0) {
            drawBlades(g2, frame, boss == null ? 0 : boss.bladeHeat(), tick);
        } else if (version == 1) {
            drawTurrets(g2, frame, boss, tick);
        } else {
            drawBarrier(g2, barrier(design, tier, bx, by, w, h, tick), cx, cy, drawW, drawH, tick, hit);
        }

        if (health < 0.5) {
            drawSmoke(g2, bx, by, w, h, tick, health);
        }

        // A hit flashes the hull white (a Carrier's shell lights up instead, see drawBarrier)
        if (hit && version != 2) {
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.45f));
            g2.setColor(Color.WHITE);
            g2.fillOval((int) (cx - drawW / 2), (int) (cy - drawH / 2), (int) drawW, (int) drawH);
        }

        g2.dispose();
    }

    /**
     * Where the ship picture is drawn for a boss in its box (bx, by, w, h) at this tick:
     * {centre x, centre y, width, height}. Null if the picture is missing.
     */
    static double[] frame(int design, int tier, int bx, int by, int w, int h, int tick) {

        BufferedImage hull = hull(design, tier);

        if (hull == null) {
            return null;
        }

        double scale = fit(hull, w, h);
        return new double[]{bx + w / 2.0, by + h / 2.0 + bob(tick), hull.getWidth() * scale, hull.getHeight() * scale};
    }

    /** How much the ship picture is scaled to fit the box (w x h), keeping its proportions. */
    private static double fit(BufferedImage hull, int w, int h) {
        return Math.min(w * 1.2 / hull.getWidth(), h * 0.9 / hull.getHeight());
    }

    /** How far the ship bobs up or down at this tick. */
    private static double bob(int tick) {
        return Math.sin(tick * 0.05) * 2.5;
    }

    /** The exhaust flames at the back of the boss. They change to turbo frames when the boss is angry. */
    private static void drawFlames(Graphics2D g, int design, double x, double y, double scale, int tick, int phase) {

        int ship = SHIP_FOR_DESIGN[design];
        boolean turbo = phase >= 2;
        String set = turbo ? "turbo" : "normal";
        int frame = (tick / (turbo ? 2 : 3)) % 4;

        BufferedImage flame = Sprites.get("boss/flame" + ship + "_" + set + "_" + frame + ".png");

        if (flame == null) {
            return;
        }

        double s = scale * 1.6;
        int fw = (int) Math.round(flame.getWidth() * s);
        int fh = (int) Math.round(flame.getHeight() * s);

        // (x, y) is where the exhaust leaves the hull: the flame is centred on it, and it
        // is drawn behind the hull, pointing to the right, away from the player
        g.drawImage(flame, (int) Math.round(x - fw / 2.0), (int) Math.round(y - fh / 2.0), fw, fh, null);
    }

    /** Three lights on the hull. Each blinks on its own rhythm, and faster when the boss is angry. */
    private static void drawLights(Graphics2D g, int bx, int by, int w, int h, int tick, int phase, int design) {

        double[][] spots = {{0.28, 0.32}, {0.44, 0.70}, {0.20, 0.55}};
        Color[] colours = {new Color(255, 70, 70), new Color(90, 255, 140), new Color(255, 240, 150)};
        int period = Math.max(16, 40 - phase * 8);

        for (int i = 0; i < spots.length; i++) {

            boolean on = ((tick + i * 13) % period) < period / 2;

            if (!on) {
                continue;
            }

            int lx = bx + (int) (w * spots[i][0]);
            int ly = by + (int) (h * spots[i][1]);
            Color c = colours[(i + design) % colours.length];

            g.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), 90));
            g.fillOval(lx - 7, ly - 7, 14, 14);
            g.setColor(c);
            g.fillOval(lx - 3, ly - 3, 6, 6);
        }
    }

    // ---------- What each version adds to the look (the look tells you how it fights) ----------

    private static final Color STEEL = new Color(84, 74, 82);
    private static final Color STEEL_DARK = new Color(26, 20, 28);
    private static final Color STEEL_LIGHT = new Color(160, 148, 158);

    /** The colour of a blade's edge as it heats up (0 = cool, 1 = blazing). */
    private static Color heatColor(double heat, int alpha) {
        int r = (int) (150 + 105 * heat);
        int gr = (int) (46 + 150 * heat * heat);
        int b = (int) (36 + 90 * heat * heat * heat);
        return new Color(Math.min(255, r), Math.min(255, gr), Math.min(255, b), Math.max(0, Math.min(255, alpha)));
    }

    /**
     * Assault: curved blades swept back along its back and belly, and a ram on its nose. Their
     * edges heat up as it winds up a charge (heat 0 - 1), so you can see the charge coming.
     */
    private static void drawBlades(Graphics2D g, double[] f, double heat, int tick) {

        double cx = f[0];
        double cy = f[1];
        double dw = f[2];
        double dh = f[3];
        double size = addOnSize(f);

        // {where along the hull (share of its width from the middle), up (-1) or down (1), length}
        double[][] blades = {{-0.20, -1, 24}, {0.02, -1, 29}, {0.24, -1, 22}, {-0.06, 1, 20}, {0.18, 1, 17}};

        for (int i = 0; i < blades.length; i++) {

            double side = blades[i][1];
            double bx = cx + dw * blades[i][0];
            double base = cy + side * dh * 0.30;
            double len = (blades[i][2] + Math.sin(tick * 0.12 + i * 1.7) * 1.5 + heat * 3) * size;

            double tipX = bx + 13 * size;
            double tipY = base + side * len;
            Path2D blade = new Path2D.Double();
            blade.moveTo(bx - 8 * size, base);
            blade.quadTo(bx - 4 * size, base + side * len * 0.78, tipX, tipY);         // the front edge, curving back to the tip
            blade.quadTo(bx + 7 * size, base + side * len * 0.36, bx + 10 * size, base);
            blade.closePath();

            Path2D edge = new Path2D.Double();
            edge.moveTo(bx - 8 * size, base);
            edge.quadTo(bx - 4 * size, base + side * len * 0.78, tipX, tipY);

            // Heat haze round a hot blade
            if (heat > 0.05) {
                g.setStroke(new BasicStroke((float) (6 + 5 * heat), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.setColor(heatColor(heat, (int) (110 * heat)));
                g.draw(edge);
            }

            g.setColor(STEEL);
            g.fill(blade);
            g.setStroke(new BasicStroke(1.4f));
            g.setColor(STEEL_DARK);
            g.draw(blade);

            // A shine along the flat of the blade
            g.setStroke(new BasicStroke(1.2f));
            g.setColor(new Color(STEEL_LIGHT.getRed(), STEEL_LIGHT.getGreen(), STEEL_LIGHT.getBlue(), 150));
            g.draw(new Line2D.Double(bx - 1 * size, base + side * 3, tipX - 4 * size, tipY - side * len * 0.18));

            // The cutting edge: dull red when cool, white-hot when it charges
            g.setStroke(new BasicStroke((float) (1.8 + 1.4 * heat), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(heatColor(heat, 170 + (int) (85 * heat)));
            g.draw(edge);

            if (heat > 0.6 && (tick + i * 3) % 5 == 0) {
                g.setColor(heatColor(1, 230));
                g.fill(new Ellipse2D.Double(tipX - 2, tipY - 2, 4, 4));
            }
        }

        // The ram on its nose
        double nose = cx - dw * 0.5 + 4;
        double ram = 20 * size;
        Path2D wedge = new Path2D.Double();
        wedge.moveTo(nose + 10 * size, cy - 9 * size);
        wedge.lineTo(nose - ram, cy);
        wedge.lineTo(nose + 10 * size, cy + 9 * size);
        wedge.quadTo(nose + 4 * size, cy, nose + 10 * size, cy - 9 * size);
        wedge.closePath();
        if (heat > 0.05) {
            g.setStroke(new BasicStroke((float) (6 + 6 * heat), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(heatColor(heat, (int) (120 * heat)));
            g.draw(new Line2D.Double(nose + 8 * size, cy - 7 * size, nose - ram, cy));
            g.draw(new Line2D.Double(nose - ram, cy, nose + 8 * size, cy + 7 * size));
        }
        g.setColor(STEEL);
        g.fill(wedge);
        g.setStroke(new BasicStroke(1.4f));
        g.setColor(STEEL_DARK);
        g.draw(wedge);
        g.setStroke(new BasicStroke((float) (1.8 + 1.4 * heat), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(heatColor(heat, 170 + (int) (85 * heat)));
        g.draw(new Line2D.Double(nose + 9 * size, cy - 8 * size, nose - ram, cy));
        g.draw(new Line2D.Double(nose - ram, cy, nose + 9 * size, cy + 8 * size));
        g.setStroke(new BasicStroke(1f));
    }

    /** How big a ship's add-ons (blades, turrets) are drawn, for the ship drawn at frame f. */
    private static double addOnSize(double[] f) {
        return Math.max(0.8, Math.min(1.3, f[3] / 80.0));
    }

    /** How long a Battery turret's barrel is (at add-on size 1). */
    static final double BARREL = 26;

    /** Battery: where a turret turns (0 = the one on top of the hull, 1 = underneath), for the ship drawn at frame f. */
    static double[] turretPivot(double[] f, int turret) {
        double side = (turret == 0) ? -1 : 1;
        return new double[]{f[0] - f[2] * 0.14, f[1] + side * (f[3] * 0.36 + 2)};
    }

    /** Battery: the tip of a turret's barrel, pointing at angle (radians), kicked back by recoil (0 - 1). */
    static double[] muzzle(double[] f, int turret, double angle, double recoil) {
        double[] p = turretPivot(f, turret);
        double reach = (BARREL - 7 * recoil) * addOnSize(f);
        return new double[]{p[0] + Math.cos(angle) * reach, p[1] + Math.sin(angle) * reach};
    }

    private static final Color GUN = new Color(132, 140, 160);
    private static final Color GUN_LIGHT = new Color(208, 214, 228);
    private static final Color GUN_DARK = new Color(22, 24, 34);
    private static final Color GUN_BAND = new Color(255, 140, 60);

    /**
     * Battery: two gun turrets, one on top of the hull and one underneath. Each turns to follow
     * the player, and kicks back with a flash at the muzzle when it fires.
     */
    private static void drawTurrets(Graphics2D g, double[] f, Boss boss, int tick) {

        double flash = (boss == null) ? 0 : boss.muzzleFlash();
        double size = addOnSize(f);

        for (int t = 0; t < 2; t++) {

            double side = (t == 0) ? -1 : 1;
            double angle = (boss == null) ? Math.PI : boss.turretAim(t);
            double[] p = turretPivot(f, t);
            double[] tip = muzzle(f, t, angle, flash);
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            double head = 11 * size;

            // The mount: a raised block on the hull, with a strut down into it
            Path2D mount = new Path2D.Double();
            mount.moveTo(p[0] - 15 * size, p[1] - side * 3 * size);
            mount.lineTo(p[0] + 15 * size, p[1] - side * 3 * size);
            mount.lineTo(p[0] + 10 * size, p[1] - side * 12 * size);
            mount.lineTo(p[0] - 10 * size, p[1] - side * 12 * size);
            mount.closePath();
            g.setColor(new Color(70, 74, 92));
            g.fill(mount);
            g.setStroke(new BasicStroke(1.4f));
            g.setColor(GUN_DARK);
            g.draw(mount);
            g.setColor(new Color(150, 156, 176));
            g.draw(new Line2D.Double(p[0] - 13 * size, p[1] - side * 4.5 * size, p[0] + 13 * size, p[1] - side * 4.5 * size));

            // The barrel: dark outline, gunmetal, a shine along it, and an orange band at the muzzle
            g.setStroke(new BasicStroke((float) (9 * size), BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
            g.setColor(GUN_DARK);
            g.draw(new Line2D.Double(p[0], p[1], tip[0] + cos * 1.5, tip[1] + sin * 1.5));
            g.setStroke(new BasicStroke((float) (6 * size), BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
            g.setColor(GUN);
            g.draw(new Line2D.Double(p[0], p[1], tip[0], tip[1]));
            g.setStroke(new BasicStroke((float) (1.6 * size)));
            g.setColor(GUN_LIGHT);
            g.draw(new Line2D.Double(p[0] + sin * 1.6 * size, p[1] - cos * 1.6 * size, tip[0] + sin * 1.6 * size, tip[1] - cos * 1.6 * size));
            g.setStroke(new BasicStroke((float) (7 * size), BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
            g.setColor(GUN_BAND);
            g.draw(new Line2D.Double(tip[0] - cos * 5 * size, tip[1] - sin * 5 * size, tip[0] - cos * 2 * size, tip[1] - sin * 2 * size));
            g.setColor(GUN_DARK);
            g.fill(new Ellipse2D.Double(tip[0] - 2.5 * size, tip[1] - 2.5 * size, 5 * size, 5 * size));

            // The turret head: a dome with a rim and a sight light that glows toward where it aims
            g.setPaint(new RadialGradientPaint(new Point2D.Double(p[0] - head * 0.35, p[1] - head * 0.4), (float) (head * 1.4),
                                               new float[]{0f, 1f}, new Color[]{GUN_LIGHT, new Color(78, 84, 104)}));
            g.fill(new Ellipse2D.Double(p[0] - head, p[1] - head, head * 2, head * 2));
            g.setStroke(new BasicStroke(1.6f));
            g.setColor(GUN_DARK);
            g.draw(new Ellipse2D.Double(p[0] - head, p[1] - head, head * 2, head * 2));
            g.draw(new Ellipse2D.Double(p[0] - head * 0.55, p[1] - head * 0.55, head * 1.1, head * 1.1));
            double ex = p[0] + cos * head * 0.45;
            double ey = p[1] + sin * head * 0.45;
            int sight = 170 + (int) (Math.sin(tick * 0.2 + t * 2) * 60);
            g.setColor(new Color(255, 110, 50, sight / 3));
            g.fill(new Ellipse2D.Double(ex - 5 * size, ey - 5 * size, 10 * size, 10 * size));
            g.setColor(new Color(255, 150, 80, sight));
            g.fill(new Ellipse2D.Double(ex - 2.5 * size, ey - 2.5 * size, 5 * size, 5 * size));

            // The flash as it fires
            if (flash > 0) {
                double r = (5 + 7 * flash) * size;
                g.setColor(new Color(255, 150, 50, (int) (130 * flash)));
                g.fill(new Ellipse2D.Double(tip[0] + cos * r * 0.6 - r * 1.2, tip[1] + sin * r * 0.6 - r * 1.2, r * 2.4, r * 2.4));
                g.setColor(new Color(255, 240, 170, (int) (235 * flash)));
                g.fill(new Ellipse2D.Double(tip[0] + cos * r * 0.4 - r * 0.55, tip[1] + sin * r * 0.4 - r * 0.55, r * 1.1, r * 1.1));
                g.setStroke(new BasicStroke((float) (1.8 * size), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                for (int k = -1; k <= 1; k++) {
                    double a = angle + k * 0.5;
                    double len = r * (k == 0 ? 2.4 : 1.6);
                    g.draw(new Line2D.Double(tip[0], tip[1], tip[0] + Math.cos(a) * len, tip[1] + Math.sin(a) * len));
                }
            }
        }

        g.setStroke(new BasicStroke(1f));
    }

    /**
     * Where the Carrier's shield shell sits round a boss in its box (bx, by, w, h): an ellipse
     * fitted to the ship's own outline, not the box, so the nose stays inside it. It bobs with
     * the ship. Null if the ship picture is missing.
     */
    static Ellipse2D barrier(int design, int tier, int bx, int by, int w, int h, int tick) {

        double[] f = frame(design, tier, bx, by, w, h, tick);

        if (f == null) {
            return null;
        }

        double rx = f[2] / 2 + 16;
        double ry = f[3] / 2 + 20;
        double cx = f[0] + f[2] * 0.03;

        return new Ellipse2D.Double(cx - rx, f[1] - ry, rx * 2, ry * 2);
    }

    private static final int CYAN_R = 120;
    private static final int CYAN_G = 228;
    private static final int CYAN_B = 255;

    private static Color cyan(int alpha) {
        return new Color(CYAN_R, CYAN_G, CYAN_B, Math.max(0, Math.min(255, alpha)));
    }

    private static Color pale(int alpha) {
        return new Color(205, 250, 255, Math.max(0, Math.min(255, alpha)));
    }

    /**
     * Carrier: a shield generator. Two pylons on the hull beam up to a curved energy shell
     * round the ship. Its honeycomb shows toward the rim, so the shell looks round; the
     * front, facing the player, is a bright deflector; a shimmer sweeps over it from front
     * to back; and the whole shell lights up when a shot hits it.
     */
    private static void drawBarrier(Graphics2D g, Ellipse2D shell, double cx, double cy, double drawW, double drawH,
                                    int tick, boolean hit) {

        if (shell == null) {
            return;
        }

        double ex = shell.getCenterX();
        double ey = shell.getCenterY();
        double rx = shell.getWidth() / 2;
        double ry = shell.getHeight() / 2;
        int flash = hit ? 1 : 0;

        // The shell's glow: strongest at the front, fading toward the back
        g.setPaint(new LinearGradientPaint((float) (ex - rx), (float) ey, (float) (ex + rx), (float) ey,
                new float[]{0f, 0.45f, 1f}, new Color[]{cyan(62 + 90 * flash), cyan(18 + 60 * flash), cyan(5 + 40 * flash)}));
        g.fill(shell);

        drawPylons(g, ex, ey, rx, ry, cx, cy, drawW, drawH, tick);

        // The honeycomb, clipped to the shell
        Shape clip = g.getClip();
        g.clip(shell);
        g.setStroke(new BasicStroke(1.1f));

        double r = 8.5;                                 // hex size
        double colW = r * 1.5;
        double rowH = r * Math.sqrt(3);
        double sweep = (tick % 150) / 150.0 * 2.8 - 1.4;   // where the shimmer is, front (-1) to back (1)

        for (int col = (int) Math.floor(-rx / colW) - 1; col * colW <= rx + colW; col++) {

            double hx = ex + col * colW;
            double offset = (col % 2 == 0) ? 0 : rowH / 2;

            for (int row = (int) Math.floor(-ry / rowH) - 1; row * rowH <= ry + rowH; row++) {

                double hy = ey + row * rowH + offset;
                double nx = (hx - ex) / rx;
                double ny = (hy - ey) / ry;
                double d = Math.sqrt(nx * nx + ny * ny);

                if (d < 0.6 || d > 1.1) {
                    continue;
                }

                double rim = Math.min(1, (d - 0.6) / 0.38);
                rim = rim * rim * (3 - 2 * rim);
                double front = 0.35 + 0.65 * Math.max(0, Math.min(1, 0.5 - nx * 0.5));
                double shimmer = Math.max(0, 1 - Math.abs(nx - sweep) / 0.22);
                int alpha = (int) (rim * (85 * front + 120 * shimmer + 130 * flash));

                if (alpha >= 8) {
                    g.setColor(pale(Math.min(225, alpha)));
                    g.draw(hex(hx, hy, r - 1.2));
                }
            }
        }

        g.setClip(clip);

        // The rim: a bright deflector across the front, and a thin line round the back
        Rectangle2D box = shell.getFrame();
        Arc2D front = new Arc2D.Double(box, 108, 144, Arc2D.OPEN);
        Arc2D back = new Arc2D.Double(box, 252, 216, Arc2D.OPEN);
        int pulse = (int) (Math.sin(tick * 0.1) * 30);

        g.setStroke(new BasicStroke(1.3f));
        g.setColor(cyan(80 + 90 * flash));
        g.draw(back);
        g.setStroke(new BasicStroke(8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(cyan(40 + 60 * flash));
        g.draw(front);
        g.setStroke(new BasicStroke(2.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(pale(190 + pulse + 60 * flash));
        g.draw(front);
        g.setStroke(new BasicStroke(1f));
    }

    /** The two shield pylons, one above the hull and one below, each beaming up to the shell. */
    private static void drawPylons(Graphics2D g, double ex, double ey, double rx, double ry,
                                   double cx, double cy, double drawW, double drawH, int tick) {

        double px = cx + drawW * 0.06;
        double across = (px - ex) / rx;
        double reach = ry * Math.sqrt(Math.max(0, 1 - across * across));

        for (int side = -1; side <= 1; side += 2) {

            double base = cy + side * drawH * 0.26;
            double tip = cy + side * (drawH * 0.26 + 19);
            double edge = ey + side * reach;
            double glow = 0.5 + 0.5 * Math.sin(tick * 0.15 + side);

            // The beam, with a spark running up it
            g.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(cyan(40 + (int) (40 * glow)));
            g.draw(new Line2D.Double(px, tip, px, edge));
            g.setStroke(new BasicStroke(1.4f));
            g.setColor(pale(130 + (int) (80 * glow)));
            g.draw(new Line2D.Double(px, tip, px, edge));
            double run = ((tick + (side + 1) * 11) % 24) / 24.0;
            double sy = tip + (edge - tip) * run;
            g.setColor(pale(230));
            g.fill(new Ellipse2D.Double(px - 2, sy - 2, 4, 4));

            // The mast: wide where it meets the hull, narrow at the emitter
            Path2D mast = new Path2D.Double();
            mast.moveTo(px - 11, base);
            mast.lineTo(px + 11, base);
            mast.lineTo(px + 4.5, tip);
            mast.lineTo(px - 4.5, tip);
            mast.closePath();
            g.setColor(new Color(62, 68, 86));
            g.fill(mast);
            g.setColor(new Color(22, 24, 34));
            g.setStroke(new BasicStroke(1.2f));
            g.draw(mast);
            g.setColor(new Color(118, 128, 150));
            g.draw(new Line2D.Double(px - 7, base + side * 5, px + 7, base + side * 5));
            g.setColor(cyan(150 + (int) (90 * glow)));
            g.fill(new Rectangle2D.Double(px - 1.5, base + side * 9 - 1.5, 3, 3));

            // The emitter at the top of the mast: a dish holding a glowing core
            g.setColor(new Color(40, 44, 58));
            g.fill(new Ellipse2D.Double(px - 7, tip - 4, 14, 8));
            double orb = 7 + 3 * glow;
            g.setColor(cyan(70 + (int) (60 * glow)));
            g.fill(new Ellipse2D.Double(px - orb, tip - orb, orb * 2, orb * 2));
            g.setColor(pale(245));
            g.fill(new Ellipse2D.Double(px - 3.6, tip - 3.6, 7.2, 7.2));
        }

        g.setStroke(new BasicStroke(1f));
    }

    /** A flat-topped hexagon of this size round (x, y). */
    private static Path2D hex(double x, double y, double r) {

        Path2D p = new Path2D.Double();

        for (int i = 0; i < 6; i++) {
            double a = Math.toRadians(60 * i);
            if (i == 0) {
                p.moveTo(x + r * Math.cos(a), y + r * Math.sin(a));
            } else {
                p.lineTo(x + r * Math.cos(a), y + r * Math.sin(a));
            }
        }

        p.closePath();
        return p;
    }

    /**
     * Battery, ARTILLERY: each target a red ring closing in with a crosshair (filled in once it
     * has locked), each shell a glowing round lobbed in an arc from a turret, and each landing
     * a burst of fire. The shells are {target x, target y, age, from x, from y} (see Boss).
     */
    static void drawArtillery(Graphics2D g, List<double[]> shells, int tick) {

        int r = Boss.SHELL_RADIUS;
        int land = Boss.SHELL_AIM + Boss.SHELL_FLIGHT;
        g.setStroke(new BasicStroke(2f));

        for (int i = 0; i < shells.size(); i++) {

            double[] s = shells.get(i);
            double age = s[2];
            if (age < 0) {
                continue;
            }
            double tx = s[0];
            double ty = s[1];

            if (age < land) {
                // The target: a ring closing in, blinking faster as the shell comes
                double closing = Math.min(1, age / (double) Boss.SHELL_AIM);
                double ring = r * (1.6 - 0.6 * closing);
                double speed = (age > Boss.SHELL_AIM) ? 0.9 : 0.35;
                int a = (int) (120 + 110 * (0.5 + 0.5 * Math.sin(tick * speed)));
                boolean locked = (i > 0) || age >= Boss.SHELL_LOCK;
                g.setColor(new Color(255, 60, 60, locked ? 45 : 22));
                g.fill(new Ellipse2D.Double(tx - r, ty - r, r * 2, r * 2));
                g.setColor(new Color(255, 70, 70, a));
                g.draw(new Ellipse2D.Double(tx - ring, ty - ring, ring * 2, ring * 2));
                for (int k = 0; k < 4; k++) {
                    double ang = k * Math.PI / 2 + Math.PI / 4;
                    double c = Math.cos(ang);
                    double sn = Math.sin(ang);
                    g.draw(new Line2D.Double(tx + c * (ring - 7), ty + sn * (ring - 7), tx + c * (ring + 6), ty + sn * (ring + 6)));
                }
                g.draw(new Line2D.Double(tx - 7, ty, tx + 7, ty));
                g.draw(new Line2D.Double(tx, ty - 7, tx, ty + 7));
            }

            if (age >= Boss.SHELL_AIM && age < land) {
                // The shell, lobbed high and dropping onto its target
                double t = (age - Boss.SHELL_AIM) / Boss.SHELL_FLIGHT;
                for (int k = 3; k >= 0; k--) {
                    double tk = Math.max(0, t - k * 0.05);
                    double px = s[3] + (tx - s[3]) * tk;
                    double py = s[4] + (ty - s[4]) * tk - Math.sin(Math.PI * tk) * 110;
                    double rad = 7 - k * 1.4;
                    g.setColor(k == 0 ? new Color(255, 240, 190) : new Color(255, 140, 50, 170 - k * 40));
                    g.fill(new Ellipse2D.Double(px - rad, py - rad, rad * 2, rad * 2));
                }
            } else if (age >= land) {
                // The blast
                double b = (age - land) / (double) Boss.SHELL_BLAST;
                double br = r * (0.65 + 0.55 * b);
                g.setColor(new Color(255, 120, 40, (int) (200 * (1 - b))));
                g.fill(new Ellipse2D.Double(tx - br, ty - br, br * 2, br * 2));
                g.setColor(new Color(255, 230, 160, (int) (230 * (1 - b) * (1 - b))));
                g.fill(new Ellipse2D.Double(tx - br * 0.55, ty - br * 0.55, br * 1.1, br * 1.1));
                g.setColor(new Color(255, 200, 120, (int) (180 * (1 - b))));
                g.draw(new Ellipse2D.Double(tx - br * 1.2, ty - br * 1.2, br * 2.4, br * 2.4));
            }
        }
        g.setStroke(new BasicStroke(1f));
    }

    /**
     * Carrier, MIRROR SHIELD: the shield shell turned to silver glass, with bright bands of light
     * sliding across it and a white rim. "share" is how far it has turned (0 - 1; it flickers
     * while it is still turning), and "ping" ripples it when a shot bounces off. If the ship
     * picture is missing, the shell is the box "fallback".
     */
    static void drawMirror(Graphics2D g0, Ellipse2D shell, Rectangle fallback, double share, double ping, int tick) {

        if (share <= 0.01) {
            return;
        }
        if (shell == null) {
            shell = new Ellipse2D.Double(fallback.x, fallback.y, fallback.width, fallback.height);
        }
        Graphics2D g = (Graphics2D) g0.create();
        double a = (share < 1) ? share * (0.6 + 0.4 * Math.sin(tick * 0.9)) : 1.0;
        Rectangle2D box = shell.getFrame();

        // Silver glass
        g.setPaint(new LinearGradientPaint((float) box.getMinX(), (float) box.getMinY(), (float) box.getMaxX(), (float) box.getMaxY(),
                new float[]{0f, 0.5f, 1f},
                new Color[]{new Color(240, 248, 255, (int) (120 * a)), new Color(150, 170, 200, (int) (70 * a)), new Color(235, 245, 255, (int) (110 * a))}));
        g.fill(shell);

        // Bands of light sliding across it
        Shape clip = g.getClip();
        g.clip(shell);
        double span = box.getWidth() + box.getHeight() + 80;
        for (int k = 0; k < 2; k++) {
            double off = ((tick * 4.5 + k * span / 2) % span) - box.getHeight() - 40;
            double x0 = box.getMinX() + off;
            Path2D band = new Path2D.Double();
            band.moveTo(x0, box.getMaxY());
            band.lineTo(x0 + 16 + k * 10, box.getMaxY());
            band.lineTo(x0 + 16 + k * 10 + box.getHeight(), box.getMinY());
            band.lineTo(x0 + box.getHeight(), box.getMinY());
            band.closePath();
            g.setColor(new Color(255, 255, 255, (int) (110 * a)));
            g.fill(band);
        }
        g.setClip(clip);

        // A white rim, and a ripple when a shot bounces off
        g.setStroke(new BasicStroke(6f));
        g.setColor(new Color(200, 230, 255, (int) (70 * a)));
        g.draw(shell);
        g.setStroke(new BasicStroke(2.2f));
        g.setColor(new Color(255, 255, 255, (int) (220 * a)));
        g.draw(shell);
        if (ping > 0) {
            double grow = 4 + (1 - ping) * 14;
            g.setStroke(new BasicStroke(2f));
            g.setColor(new Color(255, 255, 255, (int) (230 * ping)));
            g.draw(new Ellipse2D.Double(box.getMinX() - grow, box.getMinY() - grow, box.getWidth() + grow * 2, box.getHeight() + grow * 2));
        }
        g.dispose();
    }

    /** A faint field over a ship that has an energy shield but no shield shell (Assault, Battery). */
    static void drawShieldField(Graphics2D g, Ellipse2D shell, double full, boolean hit) {

        int alpha = (int) (10 + 22 * full) + (hit ? 45 : 0);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(shell.getCenterX(), shell.getCenterY()),
                                           (float) (shell.getWidth() / 2),
                                           new float[]{0f, 0.75f, 1f},
                                           new Color[]{cyan(0), cyan(alpha / 2), cyan(alpha)}));
        g.fill(shell);
        g.setStroke(new BasicStroke(1.2f));
        g.setColor(hit ? new Color(255, 255, 255, 150) : cyan(40 + (int) (50 * full)));
        g.draw(shell);
        g.setStroke(new BasicStroke(1f));
    }

    /**
     * A ship boss's energy shield (the one a strong ship faces, see Boss.scaleToShip): a ring of
     * segments turning round its outline (a Carrier's shell). The segments go out as the shield
     * wears down, and the ring flashes white when it is hit.
     */
    static void drawShieldRing(Graphics2D g, Ellipse2D shell, double full, int tick, boolean hit) {

        int segments = 12;
        int lit = (int) Math.ceil(full * segments);
        Rectangle2D ring = new Rectangle2D.Double(shell.getX() - 9, shell.getY() - 9, shell.getWidth() + 18, shell.getHeight() + 18);
        double turn = (tick * 0.8) % 360;

        for (int i = 0; i < segments; i++) {

            Arc2D arc = new Arc2D.Double(ring, turn + i * 30, 21, Arc2D.OPEN);

            if (i < lit) {
                g.setStroke(new BasicStroke(7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.setColor(hit ? new Color(255, 255, 255, 90) : cyan(55));
                g.draw(arc);
                g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.setColor(hit ? Color.WHITE : pale(215));
            } else {
                g.setStroke(new BasicStroke(1.4f));
                g.setColor(cyan(45));
            }
            g.draw(arc);
        }

        g.setStroke(new BasicStroke(1f));
    }

    /** Smoke rising from the damaged hull. The golem uses it too (as dust and embers). */
    static void drawSmoke(Graphics2D g, int bx, int by, int w, int h, int tick, double health) {

        int puffs = health < 0.25 ? 6 : 4;

        for (int i = 0; i < puffs; i++) {

            // Each puff rises from the hull, grows, and fades out
            int age = (tick * 2 + i * 17) % 70;
            int px = bx + (int) (w * (0.15 + 0.13 * i)) + (int) (Math.sin((tick + i * 9) * 0.1) * 5);
            int py = by + (int) (h * 0.3) - age;
            int size = 10 + age / 3;
            int alpha = Math.max(0, 185 - age * 3);

            g.setColor(new Color(90, 90, 100, alpha));
            g.fillOval(px - size / 2, py - size / 2, size, size);

            if (health < 0.25 && i % 2 == 0) {
                g.setColor(new Color(255, 150, 50, Math.max(0, 220 - age * 4)));
                g.fillOval(px - 4, py - 4, 8, 8);
            }
        }
    }

    /** Simple shapes, used only if the ship pictures are missing. */
    private static void drawFallback(Graphics2D g, int bx, int by, int w, int h, int design) {

        Color c = GLOW[design];
        g.setColor(c);
        g.fillOval(bx + 10, by + 20, w - 20, h - 40);
        g.setColor(Color.BLACK);
        g.fillOval(bx + w / 2 - 8, by + h / 2 - 8, 16, 16);
    }
}
