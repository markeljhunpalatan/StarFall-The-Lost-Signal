package starlightrescue;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * The Mimic (Expedition mode, see PlanetBoss): a shapeshifter that copies her signal and
 * wears her face. Once in an expedition it waits on a world the radar says is hers,
 * waving from the far side of the arena; get close and it drops the act (see PlanetLevel).
 * Her real signal is still out there.
 *
 * It looks like her, a head taller, with eyes that glow. The more it is hurt, the more its
 * disguise slips (below 40% it shows its true colours, and glitches more often). It fights
 * with copies of what you have:
 *
 *   BLASTER - fires bolts at the height you are at, like your blaster (a line shows where)
 *   DASH    - dashes across the arena, like your dash (jump over it)
 *   ECHOES  - sends copies of her running at you (one shot pops one), then blinks away
 *   LEAP    - leaps over you and fires a fan of bolts down at you; enraged, it lands with a shockwave
 */
final class Mimic extends PlanetBoss {

    enum Attack { BLASTER, DASH, ECHOES, LEAP }

    static final String NAME = "The Mimic";
    private static final int SCALE = 3;
    private static final Color BOLT = new Color(255, 120, 170);            // the pink of her blaster
    private static final Color SHADOW = new Color(60, 30, 96);

    // A copy of her, running at you
    private static final class Echo {
        double x;
        final int dir;
        int age;
        boolean alive = true;

        Echo(double x, int dir) {
            this.x = x;
            this.dir = dir;
        }

        Rectangle box() {
            return new Rectangle((int) x - 12, Terrain.ARENA_FLOOR - 42, 24, 42);
        }
    }

    private final Attack[] order = {Attack.BLASTER, Attack.DASH, Attack.ECHOES, Attack.BLASTER, Attack.LEAP};
    private final List<Echo> echoes = new ArrayList<>();
    private final Color eyes;
    private Attack current = Attack.BLASTER;
    private int moveIndex;
    private double aimY;
    private boolean echoHit;                // the shot that just hit popped an echo, not the Mimic
    private int glitch;                     // ticks left of a glitch (its picture tears)
    private final double[][] trail = new double[4][];

    Mimic(Planet planet, double x, int blasterTotal) {
        super(Type.MIMIC, planet, x, Terrain.ARENA_FLOOR - 62, 34, 62, blasterTotal);
        eyes = UI.mix(planet.hazard(), Color.WHITE, 0.25);
    }

    // ---------------------------------------------------------------
    // ITS PICTURES: hers, with glowing eyes; its true colours show through when it is hurt
    // ---------------------------------------------------------------

    private static BufferedImage[][] art;      // [disguised, true colours, white flash][her frame]

    private static synchronized BufferedImage[][] art() {
        if (art == null) {
            BufferedImage[] her = PlanetLevel.herFrames();
            art = new BufferedImage[3][her.length];
            for (int i = 0; i < her.length; i++) {
                art[0][i] = recolour(her[i], false);
                art[1][i] = recolour(her[i], true);
                art[2][i] = white(her[i]);
            }
        }
        return art;
    }

    /** Her picture as the Mimic wears it: her colours with green-white eyes, or its own colours showing through. */
    private static BufferedImage recolour(BufferedImage src, boolean trueColours) {

        BufferedImage img = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < src.getHeight(); y++) {
            for (int x = 0; x < src.getWidth(); x++) {
                int argb = src.getRGB(x, y);
                if ((argb >>> 24) == 0) {
                    continue;
                }
                Color c = new Color(argb, true);
                Color out;
                if (c.equals(new Color(20, 16, 30)) && isEye(src, x, y)) {
                    out = new Color(170, 255, 190);                        // the eyes give it away
                } else if (c.equals(new Color(250, 250, 250))) {
                    out = new Color(230, 255, 236);
                } else if (!trueColours) {
                    out = UI.mix(c, new Color(150, 130, 190), 0.12);       // a little too pale, a little too violet
                } else {
                    float[] hsb = Color.RGBtoHSB(c.getRed(), c.getGreen(), c.getBlue(), null);
                    float hue = 0.74f + (hsb[0] - 0.5f) * 0.08f;           // everything turns violet
                    out = Color.getHSBColor(hue, Math.min(1f, hsb[1] * 0.8f + 0.15f), hsb[2] * 0.75f);
                }
                img.setRGB(x, y, out.getRGB());
            }
        }
        return img;
    }

    /** True for the dark pixels of her eyes (columns 11 - 12 of rows 6 - 7 in every one of her pictures), not the outline. */
    private static boolean isEye(BufferedImage src, int x, int y) {
        return (y == 6 || y == 7) && (x == 11 || x == 12);
    }

    private static BufferedImage white(BufferedImage src) {
        BufferedImage img = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < src.getHeight(); y++) {
            for (int x = 0; x < src.getWidth(); x++) {
                if ((src.getRGB(x, y) >>> 24) != 0) {
                    img.setRGB(x, y, 0xFFFFFFFF);
                }
            }
        }
        return img;
    }

    // ---------------------------------------------------------------
    // WHAT THE LEVEL ASKS IT
    // ---------------------------------------------------------------

    @Override
    boolean hitBy(Rectangle shot) {
        for (Echo e : echoes) {
            if (e.alive && e.box().intersects(shot)) {
                e.alive = false;
                echoHit = true;
                return true;
            }
        }
        return super.hitBy(shot);
    }

    @Override
    void takeHit(int damage) {
        if (echoHit) {
            echoHit = false;                    // an echo took it, and popped
            return;
        }
        super.takeHit(damage);
        if (glitch == 0 && random.nextInt(enraged() ? 3 : 6) == 0) {
            glitch = 6;
        }
    }

    @Override
    boolean touches(Rectangle r) {
        if (!entered) {
            return false;
        }
        for (Echo e : echoes) {
            if (e.alive && e.box().intersects(r)) {
                e.alive = false;                // an echo bursts on you
                return true;
            }
        }
        return bounds().intersects(r);
    }

    @Override
    double aimLineY() {
        return (state == WINDUP && current == Attack.BLASTER) ? aimY : Double.NaN;
    }

    @Override
    String status() {
        return enraged() ? "DISGUISE SLIPPING" : null;
    }

    /** It is already standing where she stood, so it doesn't drop from the sky. */
    @Override
    protected void enter(PlanetLevel level) {
        moveOn(level.terrain);
        if (onGround) {
            entered = true;
            state = REST;
            timer = 40;
        }
    }

    // ---------------------------------------------------------------
    // HOW IT FIGHTS
    // ---------------------------------------------------------------

    @Override
    protected void act(PlanetLevel level) {

        Terrain t = level.terrain;
        Explorer p = level.explorer;
        double dx = p.centerX() - centerX();
        echoHit = false;

        if (glitch > 0) {
            glitch--;
        } else if (random.nextInt(enraged() ? 70 : 200) == 0) {
            glitch = 5 + random.nextInt(5);
            level.puff(centerX(), centerY(), SHADOW, 4);
        }

        updateEchoes(level);

        switch (state) {

            case MOVE: {
                // Keeps its distance, the way you would
                double side = (centerX() > p.centerX()) ? 1 : -1;
                double target = p.centerX() + side * 260;
                double speed = enraged() ? 2.6 : 2.0;
                vx = Math.abs(target - centerX()) > 24 ? Math.signum(target - centerX()) * speed : 0;
                moveOn(t);
                facingRight = dx > 0;
                if (--timer <= 0) {
                    current = order[moveIndex++ % order.length];
                    windUp(level, current == Attack.BLASTER ? 32 : 26);
                }
                break;
            }

            case WINDUP:
                vx = 0;
                moveOn(t);
                aimY = Math.max(Terrain.ARENA_FLOOR - 120, Math.min(Terrain.ARENA_FLOOR - 14, p.centerY()));
                facingRight = dx > 0;
                if (--timer <= 0) {
                    state = ATTACK;
                    step = 0;
                    timer = 0;
                }
                break;

            case ATTACK:
                timer++;
                attack(level, dx);
                break;

            default:
                vx *= 0.8;
                moveOn(t);
                if (--timer <= 0) {
                    state = MOVE;
                    timer = enraged() ? 36 : 64;
                }
                break;
        }

        keepInArena(level);

        System.arraycopy(trail, 0, trail, 1, trail.length - 1);
        trail[0] = new double[]{centerX(), y + h};
    }

    private void attack(PlanetLevel level, double dx) {

        Terrain t = level.terrain;
        Explorer p = level.explorer;
        int dir = facingRight ? 1 : -1;

        switch (current) {

            case BLASTER: {
                vx = 0;
                moveOn(t);
                int n = enraged() ? 5 : 3;
                if (timer % 10 == 1 && step < n) {
                    level.shots.add(new PlanetShot(PlanetShot.Kind.BOLT, false, centerX() + dir * w / 2.0, aimY,
                                                   dir * 7.0, 0, damage(12), BOLT));
                    level.sound(SoundManager.Sfx.SHOOT);
                    step++;
                }
                if (step >= n && timer > n * 10 + 8) {
                    rest(44);
                }
                break;
            }

            case DASH:
                if (step == 0) {
                    vx = dir * (enraged() ? 10.5 : 9.0);
                    step = 1;
                    level.sound(SoundManager.Sfx.BOOST);
                }
                moveOn(t);
                if (timer % 3 == 0) {
                    level.puff(centerX() - dir * w / 2.0, y + h - 6, BOLT, 1);
                }
                if (timer > 34 || hitWall || x <= arenaLeft(level) + 1 || x + w >= arenaRight(level) - 1) {
                    vx = 0;
                    rest(44);
                }
                break;

            case ECHOES:
                vx = 0;
                moveOn(t);
                if (timer == 10) {
                    int n = enraged() ? 3 : 2;
                    for (int k = 0; k < n; k++) {
                        echoes.add(new Echo(centerX() + (k - (n - 1) / 2.0) * 34, dx > 0 ? 1 : -1));
                    }
                    level.puff(centerX(), centerY(), SHADOW, 14);
                    level.sound(SoundManager.Sfx.TELEPORT);
                }
                if (timer == 34) {
                    // Then it blinks to the far side of the arena
                    level.puff(centerX(), centerY(), SHADOW, 16);
                    double far = (p.centerX() < level.terrain.arenaX + Terrain.ARENA_WIDTH / 2.0)
                               ? arenaRight(level) - w - 30 : arenaLeft(level) + 30;
                    x = far;
                    glitch = 8;
                    level.puff(centerX(), centerY(), SHADOW, 16);
                    level.sound(SoundManager.Sfx.TELEPORT);
                    rest(40);
                }
                break;

            case LEAP:
                if (step == 0) {
                    // Up and over towards you
                    vx = Math.max(-6, Math.min(6, dx / 40.0));
                    vy = -11;
                    step = 1;
                    level.sound(SoundManager.Sfx.BOOST);
                }
                moveOn(t);
                if (step == 1 && vy >= 0) {
                    // At the top: a fan of bolts down at you
                    step = 2;
                    double ax = p.centerX() - centerX();
                    double ay = p.centerY() - centerY();
                    double base = Math.atan2(ay, ax);
                    int n = enraged() ? 5 : 3;
                    for (int k = 0; k < n; k++) {
                        double a = base + (k - (n - 1) / 2.0) * 0.22;
                        level.shots.add(new PlanetShot(PlanetShot.Kind.BOLT, false, centerX(), centerY(),
                                                       Math.cos(a) * 6.5, Math.sin(a) * 6.5, damage(12), BOLT));
                    }
                    level.sound(SoundManager.Sfx.SHOOT);
                }
                if (step == 2 && onGround) {
                    vx = 0;
                    level.dust(centerX(), y + h, 12);
                    if (enraged()) {
                        wave(level, centerX(), 1, 5.5, damage(14));
                        wave(level, centerX(), -1, 5.5, damage(14));
                        level.shake(10);
                    }
                    rest(46);
                }
                if (timer > 140) {
                    rest(30);                   // (in case it never comes down)
                }
                break;

            default:
                rest(40);
                break;
        }
    }

    /** The copies of her run at you, and fade if they miss. */
    private void updateEchoes(PlanetLevel level) {
        for (Echo e : echoes) {
            if (!e.alive) {
                continue;
            }
            e.age++;
            e.x += e.dir * (enraged() ? 3.9 : 3.3);
            if (e.age > 260 || e.x < arenaLeft(level) || e.x > arenaRight(level)) {
                e.alive = false;
            }
        }
        for (Echo e : echoes) {
            if (!e.alive && e.age >= 0) {
                level.puff(e.x, Terrain.ARENA_FLOOR - 22, SHADOW, 8);
                e.age = -1;                     // (burst once)
            }
        }
        echoes.removeIf(e -> !e.alive && e.age < 0);
    }

    // ---------------------------------------------------------------
    // DRAWING
    // ---------------------------------------------------------------

    @Override
    BufferedImage portrait() {
        return art()[0][0];
    }

    /** Its picture this tick: her frame (walking, or standing), its colours, the white flash. */
    private BufferedImage picture() {
        boolean moving = Math.abs(vx) > 0.4;
        int frame = !onGround ? 1 : moving ? 1 + (tick / (Math.abs(vx) > 5 ? 3 : 7)) % 2 : 0;
        int set = (hurtFlash > 0 && tick % 4 < 2) ? 2 : (enraged() || glitch > 0 && tick % 2 == 0) ? 1 : 0;
        return art()[set][frame];
    }

    @Override
    void draw(Graphics2D g, int camX, int tickNow) {

        BufferedImage img = picture();
        int sw = img.getWidth() * SCALE;
        int sh = img.getHeight() * SCALE;

        // The copies of her
        for (Echo e : echoes) {
            if (e.alive) {
                BufferedImage eimg = art()[1][1 + (e.age / 6) % 2];
                drawFigure(g, eimg, 2, (int) Math.round(e.x) - camX, Terrain.ARENA_FLOOR, e.dir > 0, 0.7f, false, e.age);
            }
        }

        // A dash or a leap leaves afterimages
        if (state == ATTACK && (current == Attack.DASH || current == Attack.LEAP)) {
            for (int k = trail.length - 1; k >= 1; k--) {
                if (trail[k] != null) {
                    drawFigure(g, img, SCALE, (int) Math.round(trail[k][0]) - camX, trail[k][1] + 2, facingRight, 0.25f / k, false, tick);
                }
            }
        }

        drawAura(g, camX, (int) Math.round(centerX()) - sw / 2, (int) Math.round(y + h) - sh, sw, sh);
        drawFigure(g, img, SCALE, (int) Math.round(centerX()) - camX, y + h + 2, facingRight, 1f, glitch > 0, tick);
    }

    /**
     * Draws a figure with its feet at (screen x, footY). A glitch tears it into bands
     * pushed this way and that, with a violet ghost beside it.
     */
    static void drawFigure(Graphics2D g, BufferedImage img, int scale, int cx, double footY,
                           boolean faceRight, float alpha, boolean glitching, int t) {

        int sw = img.getWidth() * scale;
        int sh = img.getHeight() * scale;
        int sx = cx - sw / 2;
        int sy = (int) Math.round(footY) - sh;

        Graphics2D d = (Graphics2D) g.create();
        d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        if (alpha < 1f) {
            d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0f, alpha)));
        }

        if (!glitching) {
            if (faceRight) {
                d.drawImage(img, sx, sy, sw, sh, null);
            } else {
                d.drawImage(img, sx + sw, sy, -sw, sh, null);
            }
            d.dispose();
            return;
        }

        // Torn into bands, each pushed sideways; a violet ghost a few pixels off
        int bands = 4;
        int rows = img.getHeight();
        for (int b = 0; b < bands; b++) {
            int r0 = rows * b / bands;
            int r1 = rows * (b + 1) / bands;
            int shift = (int) Math.round(Math.sin(t * 1.7 + b * 2.3) * 3) * scale;
            int y0 = sy + r0 * scale;
            int y1 = sy + r1 * scale;
            if (faceRight) {
                d.drawImage(img, sx + shift, y0, sx + shift + sw, y1, 0, r0, img.getWidth(), r1, null);
            } else {
                d.drawImage(img, sx + shift + sw, y0, sx + shift, y1, 0, r0, img.getWidth(), r1, null);
            }
        }
        d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.35f * alpha));
        d.setColor(new Color(150, 90, 230));
        d.fillRect(sx - 2 * scale, sy + sh / 3, sw + 4 * scale, scale * 2);
        d.dispose();
    }
}
