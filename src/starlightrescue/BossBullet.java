package starlightrescue;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.util.EnumMap;
import java.util.Map;

/**
 * An enemy shot. There are five kinds:
 *
 * BOSS    - a big crimson star that spins, with a fiery trail
 * ALIEN   - a small hot-pink plasma dart from an armed alien, pointing the way it flies
 * RING    - a violet crystal from the Mothership's energy ring, turning as it goes
 * MISSILE - a homing missile from the Warship. It steers toward you, but you
 *           can shoot it down. It fizzles out after a few seconds.
 * FIST    - the golem's rocket fist. It works exactly like a missile.
 * SCYTHE  - a spinning crescent blade from the executioner's scythe. Big, and it
 *           can't be shot down: dodge it.
 * SOUL    - a lost soul raised by the executioner. A slow missile: it drifts after
 *           you, and one hit destroys it.
 * BLADE   - a spinning blade from an Assault warship's BLADE STORM. It flies out to
 *           where you were, slows round you, and loops back to the ship: it passes
 *           you twice. It can't be shot down.
 * SHARD   - one of your own shots, bounced back by a Carrier's MIRROR SHIELD: a
 *           silver dart aimed at you.
 */
public class BossBullet {

    public enum Style { BOSS, ALIEN, RING, MISSILE, FIST, SCYTHE, SOUL, BLADE, SHARD }

    private double x;
    private double y;

    private double vx;          // horizontal speed (negative = moves left)
    private double vy;          // vertical speed

    private final int width;
    private final int height;
    private final Style style;

    // Homing missiles only
    private double angle;
    private double speed;
    private int life = 0;
    private int tick = 0;
    private boolean paced = false;      // sped up for how long the game has gone on (see pace)

    // Blades only: the loop they fly, out from home to the apex (near you) and back on the other side
    private double homeX;
    private double homeY;
    private double apexX;
    private double apexY;
    private double loop;                // how far to the side of the straight line the loop swings
    private double period;              // ticks for the whole trip out and back

    public BossBullet(int x, int y) {
        this(x, y, -7.0, 0.0, 1.0);
    }

    /** scale 1.0 = big boss shot, below 1.0 = small alien shot. */
    public BossBullet(double x, double y, double vx, double vy, double scale) {
        this(x, y, vx, vy, scale, scale < 1.0 ? Style.ALIEN : Style.BOSS);
    }

    /** Every enemy and boss shot flies at this share of the speed it is fired at, so there is time to dodge. */
    static final double PACE = 0.85;

    private BossBullet(double x, double y, double vx, double vy, double scale, Style style) {
        this.x = x;
        this.y = y;
        this.vx = vx * PACE;
        this.vy = vy * PACE;
        this.width = (int) Math.round(20 * scale);
        this.height = (int) Math.round(12 * scale);
        this.style = style;
    }

    /** One orb of the Mothership's ring attack. */
    public static BossBullet ring(double x, double y, double vx, double vy) {
        return new BossBullet(x - 7, y - 7, vx, vy, 0.7, Style.RING);
    }

    /** A homing missile. angle is its starting direction (Math.PI = straight left). */
    public static BossBullet missile(double x, double y, double angle) {
        return homing(x, y, angle, Style.MISSILE);
    }

    /** The golem's rocket fist, launched with its middle at (cx, cy). It homes in like a missile. */
    public static BossBullet rocketFist(double cx, double cy, double angle) {
        return homing(cx - 8, cy - 5, angle, Style.FIST);
    }

    /** A crescent blade from the executioner's scythe, with its middle at (cx, cy). */
    public static BossBullet scythe(double cx, double cy, double vx, double vy) {
        return new BossBullet(cx - 10, cy - 6, vx, vy, 1.0, Style.SCYTHE);
    }

    /** A lost soul, with its middle at (cx, cy): it drifts after you like a slow missile. */
    public static BossBullet soul(double cx, double cy, double angle) {

        BossBullet s = homing(cx - 8, cy - 5, angle, Style.SOUL);
        s.speed = 2.5 * PACE;
        s.life = 420;
        s.vx = Math.cos(angle) * s.speed;
        s.vy = Math.sin(angle) * s.speed;
        return s;
    }

    /**
     * A blade of the BLADE STORM, thrown from (homeX, homeY). It flies out to (apexX, apexY),
     * slowing as it gets there, then swings back to where it was thrown on the other side of
     * its path ("loop" pixels out to the side; negative swings the other way). The trip takes
     * "period" ticks.
     */
    public static BossBullet blade(double homeX, double homeY, double apexX, double apexY, double loop, int period) {

        BossBullet b = new BossBullet(homeX - 10, homeY - 6, 0, 0, 1.0, Style.BLADE);
        b.homeX = homeX;
        b.homeY = homeY;
        b.apexX = apexX;
        b.apexY = apexY;
        b.loop = loop;
        b.period = period;
        b.life = period;
        return b;
    }

    /** One of the player's shots bounced back by a MIRROR SHIELD, from (cx, cy) at "angle". */
    public static BossBullet shard(double cx, double cy, double angle) {
        double speed = 5.6;
        return new BossBullet(cx - 8, cy - 5, Math.cos(angle) * speed, Math.sin(angle) * speed, 0.8, Style.SHARD);
    }

    /** Where a blade is, "age" ticks after it was thrown (its middle). */
    double[] bladeAt(double age) {

        double s = Math.max(0, Math.min(1, age / period));
        double out = Math.sin(Math.PI * s);                 // 0 -> 1 (at the apex) -> 0
        double side = Math.sin(2 * Math.PI * s) * loop;     // to one side going out, the other coming back
        double dx = apexX - homeX;
        double dy = apexY - homeY;
        double len = Math.max(1, Math.hypot(dx, dy));
        return new double[]{homeX + dx * out - dy / len * side, homeY + dy * out + dx / len * side};
    }

    private static BossBullet homing(double x, double y, double angle, Style style) {

        BossBullet m = new BossBullet(x, y, 0, 0, 0.8, style);
        m.angle = angle;
        m.speed = 3.4 * PACE;
        m.life = 330;
        m.vx = Math.cos(angle) * m.speed;
        m.vy = Math.sin(angle) * m.speed;
        return m;
    }

    public void update() {
        update(Double.NaN, Double.NaN);
    }

    /**
     * Speeds the shot up by this factor (1.0 = as fired), once, before its first move: enemy
     * fire gets faster the longer a game goes on (see SpawnDirector.shotPace). No shot is sped
     * up past GamePanel.SHOT_TOP_SPEED, and one already faster than that keeps its speed, so a
     * fast shot like the Watcher's bolt stays dodgeable.
     */
    public void pace(double factor) {

        if (paced) {
            return;
        }
        paced = true;

        // A blade flies a set loop: faster fire makes the trip shorter
        if (style == Style.BLADE) {
            period = Math.max(110, period / Math.min(factor, 1.3));
            life = (int) Math.round(period);
            return;
        }

        double now = Math.hypot(vx, vy);
        if (now <= 0) {
            return;
        }
        double wanted = Math.max(now, Math.min(now * factor, GamePanel.SHOT_TOP_SPEED));
        double scale = wanted / now;
        vx *= scale;
        vy *= scale;
        speed *= scale;
    }

    /** Takes back part of this tick's move, so the shot flies at this share of its speed (in a dust cloud, see NebulaDirector). */
    public void drag(double speedShare) {
        x -= vx * (1.0 - speedShare);
        y -= vy * (1.0 - speedShare);
    }

    /** Homing missiles steer toward (targetX, targetY). Other shots ignore it. */
    public void update(double targetX, double targetY) {

        tick++;

        // A blade follows its loop out and back; when it gets home it is caught
        if (style == Style.BLADE) {
            double[] at = bladeAt(tick);
            vx = at[0] - getCenterX();
            vy = at[1] - getCenterY();
            x = at[0] - width / 2.0;
            y = at[1] - height / 2.0;
            life--;
            return;
        }

        if (isMissile()) {

            life--;

            // Steer toward the target until the missile has flown past it
            if (!Double.isNaN(targetX) && x > targetX + 10 && life > 30) {

                double want = Math.atan2(targetY - (y + height / 2.0), targetX - (x + width / 2.0));
                double diff = Math.atan2(Math.sin(want - angle), Math.cos(want - angle));
                angle += Math.max(-0.042, Math.min(0.042, diff));
            }

            vx = Math.cos(angle) * speed;
            vy = Math.sin(angle) * speed;
        }

        x += vx;
        y += vy;
    }

    /** Homing missiles, the golem's rocket fists and the executioner's lost souls. */
    public boolean isMissile() {
        return style == Style.MISSILE || style == Style.FIST || style == Style.SOUL;
    }

    /** Missiles can be shot down by the player. */
    public boolean isDestroyable() {
        return isMissile();
    }

    /** A missile that ran out of fuel, or a blade back home (the game shows a small puff). */
    public boolean isExpired() {
        return (isMissile() || style == Style.BLADE) && life <= 0;
    }

    public Style getStyle() {
        return style;
    }

    /** How fast it is moving left (negative) or right (positive). */
    public double getVx() {
        return vx;
    }

    /** How fast it is moving up (negative) or down (positive). */
    public double getVy() {
        return vy;
    }

    public int getCenterX() {
        return (int) x + width / 2;
    }

    public int getCenterY() {
        return (int) y + height / 2;
    }

    // ---------- Pictures (the fire bullets in resources/sprites/enemy-bullets) ----------

    /** The missile's picture, or null if the art is missing (it is drawn with shapes instead). */
    private static BufferedImage missilePicture() {
        return Sprites.get("enemy-bullets/missile.png");
    }

    private static final int MISSILE_SIZE = 18;

    /** The burst played when a shot hits something or is shot down. */
    public static BufferedImage[] burstFrames() {
        BufferedImage burst = Sprites.get("enemy-bullets/burst.png");
        return burst == null ? new BufferedImage[0] : new BufferedImage[]{burst};
    }

    public void draw(Graphics2D g2) {

        if (style == Style.FIST && drawFist(g2)) {
            return;
        }

        if (style == Style.SCYTHE) {
            ExecutionerArt.drawScythe(g2, getCenterX(), getCenterY(), -tick * 0.35, 36);   // about as tall as its hitbox
            return;
        }

        if (style == Style.SOUL) {
            ExecutionerArt.drawSoul(g2, getCenterX(), getCenterY(), tick);
            return;
        }

        if (style == Style.BLADE) {
            drawBlade(g2);
            return;
        }

        if (isMissile()) {
            drawMissile(g2);
            return;
        }

        drawEnergyShot(g2);
    }

    // ---------- The energy shots (BOSS, ALIEN, RING): drawn once into small pictures, then reused ----------

    private static final int SHOT_FRAMES = 6;
    private static final Map<Style, BufferedImage[]> SHOT_ART = new EnumMap<>(Style.class);

    /** A kind of shot's colours: the glow around it, its body, and its white-hot core. */
    private static Color[] palette(Style style) {
        switch (style) {
            case ALIEN: return new Color[]{new Color(255, 50, 160), new Color(255, 110, 200), new Color(255, 240, 252)};
            case RING:  return new Color[]{new Color(140, 70, 255), new Color(185, 135, 255), new Color(246, 238, 255)};
            case SHARD: return new Color[]{new Color(120, 200, 255), new Color(215, 235, 250), new Color(255, 255, 255)};
            default:    return new Color[]{new Color(255, 40, 50), new Color(255, 120, 60), new Color(255, 246, 210)};
        }
    }

    /** One frame of a shot's picture. Alien darts point right (they are turned to face their way). */
    private static BufferedImage shotFrame(Style style, int frame) {

        BufferedImage[] frames = SHOT_ART.get(style);
        if (frames == null) {
            frames = new BufferedImage[SHOT_FRAMES];
            for (int f = 0; f < SHOT_FRAMES; f++) {
                frames[f] = makeShotFrame(style, f);
            }
            SHOT_ART.put(style, frames);
        }
        return frames[frame % SHOT_FRAMES];
    }

    private static BufferedImage makeShotFrame(Style style, int frame) {

        Color[] c = palette(style);
        double pulse = 0.5 + 0.5 * Math.sin(frame * 2 * Math.PI / SHOT_FRAMES);
        boolean dart = (style == Style.ALIEN || style == Style.SHARD);
        int size = dart ? 30 : (style == Style.RING) ? 26 : 36;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        double m = size / 2.0;

        // A soft glow that breathes in and out
        float glowR = (float) (m - 1);
        g.setPaint(new RadialGradientPaint((float) m, (float) m, glowR, new float[]{0f, 0.45f, 1f},
            new Color[]{UI.alpha(c[0], (int) (120 + 60 * pulse)), UI.alpha(c[0], (int) (45 + 25 * pulse)), UI.alpha(c[0], 0)}));
        if (dart) {
            g.fill(new Ellipse2D.Double(1, m - 7, size - 2, 14));
        } else {
            g.fill(new Ellipse2D.Double(m - glowR, m - glowR, glowR * 2, glowR * 2));
        }

        switch (style) {

            case ALIEN:
            case SHARD: {
                // A plasma dart: a sharp tip in front, a forked tail behind (a bounced shot: silver)
                Polygon body = new Polygon(new int[]{25, 15, 6, 10, 6, 15}, new int[]{15, 10, 11, 15, 19, 20}, 6);
                g.setColor(c[1]);
                g.fill(body);
                g.setColor(c[0].darker());
                g.setStroke(new BasicStroke(1f));
                g.draw(body);
                g.setColor(c[2]);
                g.fill(new Polygon(new int[]{23, 15, 11, 15}, new int[]{15, 12, 15, 18}, 4));
                break;
            }

            case RING: {
                // A turning hexagonal crystal
                Polygon hex = new Polygon();
                for (int i = 0; i < 6; i++) {
                    double a = i * Math.PI / 3 + frame * Math.PI / (3 * SHOT_FRAMES);
                    hex.addPoint((int) Math.round(m + Math.cos(a) * 8), (int) Math.round(m + Math.sin(a) * 8));
                }
                g.setColor(c[1]);
                g.fill(hex);
                g.setColor(c[0].darker());
                g.draw(hex);
                g.setColor(c[2]);
                g.fill(new Ellipse2D.Double(m - 3.5, m - 3.5, 7, 7));
                break;
            }

            default: {
                // A crimson star: four long points and four short ones, spinning, round a hot core
                Polygon star = new Polygon();
                double spin = frame * Math.PI / (2 * SHOT_FRAMES);
                for (int i = 0; i < 16; i++) {
                    double a = spin + i * Math.PI / 8;
                    double r = (i % 4 == 0) ? 15 : (i % 2 == 0) ? 10 : 6.5;
                    star.addPoint((int) Math.round(m + Math.cos(a) * r), (int) Math.round(m + Math.sin(a) * r));
                }
                g.setColor(c[0]);
                g.fill(star);
                g.setColor(c[1]);
                g.fill(new Ellipse2D.Double(m - 7.5, m - 7.5, 15, 15));
                g.setColor(c[2]);
                double core = 4 + pulse;
                g.fill(new Ellipse2D.Double(m - core, m - core, core * 2, core * 2));
                break;
            }
        }

        g.dispose();
        return img;
    }

    /** A boss, alien or ring shot: a fading trail behind, then the shot itself. */
    private void drawEnergyShot(Graphics2D g0) {

        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int cx = getCenterX();
        int cy = getCenterY();
        Color[] c = palette(style);

        // The trail: a few fading sparks along the way it came
        double speedNow = Math.hypot(vx, vy);
        if (speedNow > 0.1) {
            double ux = -vx / speedNow;
            double uy = -vy / speedNow;
            double gap = (style == Style.BOSS) ? 7 : 5;
            double r0 = (style == Style.BOSS) ? 6 : 3.5;
            for (int k = 1; k <= 3; k++) {
                double r = r0 * (1.0 - 0.22 * k);
                g.setColor(UI.alpha(k == 1 ? c[1] : c[0], 150 - 40 * k));
                g.fill(new Ellipse2D.Double(cx + ux * gap * k - r, cy + uy * gap * k - r, r * 2, r * 2));
            }
        }

        BufferedImage art = shotFrame(style, tick / 4);
        g.translate(cx, cy);
        if (style == Style.ALIEN || style == Style.SHARD) {
            g.rotate(Math.atan2(vy, vx));
        }
        g.drawImage(art, -art.getWidth() / 2, -art.getHeight() / 2, null);
        g.dispose();
    }

    /** A BLADE STORM blade: three curved red-hot blades round a hub, spinning, with a faint trail. */
    private void drawBlade(Graphics2D g0) {

        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int cx = getCenterX();
        int cy = getCenterY();

        // A smear of red behind it, the way it came
        double sp = Math.hypot(vx, vy);
        if (sp > 0.4) {
            for (int k = 1; k <= 3; k++) {
                double r = 9 - k * 2;
                g.setColor(new Color(255, 70, 40, 90 - 25 * k));
                g.fill(new Ellipse2D.Double(cx - vx / sp * 6 * k - r, cy - vy / sp * 6 * k - r, r * 2, r * 2));
            }
        }
        g.setColor(new Color(255, 90, 50, 70));
        g.fill(new Ellipse2D.Double(cx - 15, cy - 15, 30, 30));

        g.translate(cx, cy);
        g.rotate(-tick * 0.45);
        for (int b = 0; b < 3; b++) {
            java.awt.geom.Path2D blade = new java.awt.geom.Path2D.Double();
            blade.moveTo(2, -3);
            blade.quadTo(10, -9, 15, -1);           // the curved cutting edge
            blade.quadTo(9, -2, 3, 3);
            blade.closePath();
            g.setColor(new Color(150, 30, 30));
            g.fill(blade);
            g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(255, 200, 120));
            g.draw(new java.awt.geom.QuadCurve2D.Double(2, -3, 10, -9, 15, -1));
            g.rotate(Math.PI * 2 / 3);
        }
        g.setColor(new Color(70, 20, 20));
        g.fill(new Ellipse2D.Double(-4.5, -4.5, 9, 9));
        g.setColor(new Color(255, 240, 200));
        g.fill(new Ellipse2D.Double(-2, -2, 4, 4));
        g.dispose();
    }

    /** The golem's glowing rocket fist, pointing where it flies. False if its picture is missing. */
    private boolean drawFist(Graphics2D g0) {

        BufferedImage picture = GolemArt.armFrame(tick);

        if (picture == null) {
            return false;
        }

        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.translate(getCenterX(), getCenterY());
        g.rotate(angle);

        // The picture points right; flying left it would be upside down, so it is flipped back
        if (Math.cos(angle) < 0) {
            g.scale(1, -1);
        }

        int w = picture.getWidth() * 2;
        int h = picture.getHeight() * 2;
        g.drawImage(picture, -w / 2, -h / 2, w, h, null);
        g.dispose();
        return true;
    }

    private void drawMissile(Graphics2D g0) {

        BufferedImage picture = missilePicture();

        if (picture != null) {
            // The picture points up and to the right, so it is turned by a quarter more than its heading
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            g.translate(getCenterX(), getCenterY());
            g.rotate(angle + Math.PI / 4);
            g.drawImage(picture, -MISSILE_SIZE / 2, -MISSILE_SIZE / 2, MISSILE_SIZE, MISSILE_SIZE, null);
            g.dispose();
            return;
        }

        Graphics2D g2 = (Graphics2D) g0.create();
        g2.translate(x + width / 2.0, y + height / 2.0);
        g2.rotate(angle);

        // Flame (flickers)
        int flame = 8 + (tick % 3) * 3;
        g2.setColor(new Color(255, 150, 40, 200));
        g2.fillPolygon(new int[]{-9, -9 - flame, -9}, new int[]{-3, 0, 3}, 3);
        g2.setColor(new Color(255, 240, 180));
        g2.fillPolygon(new int[]{-9, -9 - flame / 2, -9}, new int[]{-2, 0, 2}, 3);

        // Fins
        g2.setColor(new Color(120, 125, 140));
        g2.fillPolygon(new int[]{-9, -4, -9}, new int[]{-7, -3, -3}, 3);
        g2.fillPolygon(new int[]{-9, -4, -9}, new int[]{7, 3, 3}, 3);

        // Body and red nose
        g2.setColor(new Color(210, 215, 225));
        g2.fillRoundRect(-9, -3, 16, 6, 4, 4);
        g2.setColor(new Color(235, 50, 50));
        g2.fillPolygon(new int[]{7, 12, 7}, new int[]{-3, 0, 3}, 3);

        // Blinking light
        if ((tick / 6) % 2 == 0) {
            g2.setColor(new Color(255, 60, 60, 200));
            g2.fillOval(-2, -6, 4, 4);
        }

        g2.dispose();
    }

    public boolean isOffScreen() {
        return x + width < 0
            || x > GamePanel.SCREEN_WIDTH + 40
            || y + height < 0
            || y > GamePanel.SCREEN_HEIGHT
            || isExpired();
    }

    public Rectangle getBounds() {

        if (style == Style.MISSILE) {
            return new Rectangle(getCenterX() - 6, getCenterY() - 6, 12, 12);
        }

        if (style == Style.FIST) {
            return new Rectangle(getCenterX() - 9, getCenterY() - 7, 18, 14);   // the fist is a bit bigger
        }

        if (style == Style.SCYTHE) {
            return new Rectangle(getCenterX() - 13, getCenterY() - 28, 26, 56);  // the blade is tall
        }

        if (style == Style.SOUL) {
            return new Rectangle(getCenterX() - 8, getCenterY() - 10, 16, 20);
        }

        if (style == Style.BLADE) {
            return new Rectangle(getCenterX() - 9, getCenterY() - 9, 18, 18);
        }

        return new Rectangle((int) x, (int) y, width, height);
    }
}
