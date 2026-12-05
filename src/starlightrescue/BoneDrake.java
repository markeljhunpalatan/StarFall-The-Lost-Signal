package starlightrescue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The Bone Drake (Expedition mode, see PlanetBoss): a great winged dragon with
 * horns and spines of bone. It prowls the arena on four legs and takes to the sky
 * to strike from above. It is very tough and hits very hard.
 *
 *   BREATH  - it rears back and breathes a long stream of the planet's hazard along
 *             the ground in front of it (get behind it, jump, or dash through)
 *   BUFFET  - it beats its wings: a gale pushes you away while shards of bone fly
 *   DIVE    - it flies up out of sight, its shadow hunting you across the ground, then
 *             dives down where the shadow stops, sending shockwaves both ways. It lies
 *             winded for a moment after: strike then (enraged, it dives twice)
 *   BARRAGE - it hovers above you and rains bone spears down
 *
 * Out of sight in the sky, shots can't reach it. Its colours come from the planet:
 * its hide from the planet's hills and creatures, its bones from the planet's surface,
 * and its eyes, chest and breath from the planet's hazard.
 */
final class BoneDrake extends PlanetBoss {

    enum Attack { BREATH, BUFFET, DIVE, BARRAGE }

    private static final int SCALE = 5;
    private static final int BODY_W = 130;
    private static final int BODY_H = 84;

    // Its pictures (see paint): standing and walking, three wing beats, breathing, roaring
    private static final int WALK_A = 0;
    private static final int WALK_B = 1;
    private static final int FLAP_UP = 2;
    private static final int FLAP_MID = 3;
    private static final int FLAP_DOWN = 4;
    private static final int BREATHE = 5;
    private static final int ROAR = 6;
    private static final int POSES = 7;

    private final BufferedImage[] frames;          // POSES pictures, then the same in white
    private final Color bone;
    private final Attack[] order;
    private Attack current = Attack.BREATH;
    private int moveIndex;
    private boolean airborne;                       // flying: no gravity, and it moves itself
    private boolean overhead;                       // up out of sight (shots can't reach it)
    private boolean winded;                         // just landed from a dive: strike now
    private double diveX;                           // where its shadow stopped
    private int dives;
    private int pushDir;

    BoneDrake(Planet planet, double x, int blasterTotal) {

        super(Type.BONE_DRAKE, planet, x + 160, -320, BODY_W, BODY_H, blasterTotal);
        facingRight = false;
        airborne = true;
        bone = boneColour(planet);
        frames = pictures(planet);

        List<Attack> all = new ArrayList<>(Arrays.asList(Attack.values()));
        Collections.shuffle(all, random);
        order = all.toArray(new Attack[0]);
    }

    /** Its hide: the planet's near hills, warmed toward the planet's creatures. */
    static Color hideColour(Planet planet) {
        return UI.mix(planet.nearHills(), planet.creature(), 0.4);
    }

    /** Its bones: ivory, tinted by the planet's surface. */
    static Color boneColour(Planet planet) {
        return UI.mix(planet.surface(), new Color(238, 230, 210), 0.62);
    }

    // ---------- What the level asks ----------

    @Override
    boolean vulnerable() {
        return entered && !overhead;
    }

    @Override
    boolean touches(java.awt.Rectangle r) {
        return entered && !overhead && bounds().intersects(r);
    }

    @Override
    double aimY() {
        return y + h * 0.35;
    }

    @Override
    String status() {
        if (overhead) {
            return "IN THE SKY";
        }
        if (winded) {
            return "WINDED - STRIKE NOW";
        }
        return super.status();
    }

    // ---------- The fight ----------

    /** It flies down out of the sky, lands with a crash and roars. */
    @Override
    protected void enter(PlanetLevel level) {
        vy = Math.min(7, vy + 0.25);
        x += (level.terrain.arenaX + 520 - x) * 0.02;
        y += vy;
        double floor = level.terrain.topAt(centerX()) - h;
        if (y >= floor) {
            y = floor;
            vy = 0;
            airborne = false;
            entered = true;
            onGround = true;
            level.shake(26);
            level.dust(centerX(), y + h, 24);
            level.sound(SoundManager.Sfx.BIG_EXPLODE);
            windUpRoar(level);
        }
    }

    /** A roar as it lands: a short wind-up that leads straight into a rest. */
    private void windUpRoar(PlanetLevel level) {
        state = REST;
        timer = 60;
        level.sound(SoundManager.Sfx.WARNING);
    }

    @Override
    protected void act(PlanetLevel level) {

        Explorer p = level.explorer;
        double dx = p.centerX() - centerX();

        switch (state) {

            case MOVE:
                // Prowling toward you, stopping a little way off
                facingRight = dx > 0;
                vx = Math.abs(dx) > 230 ? Math.signum(dx) * (enraged() ? 1.5 : 1.0) : 0;
                moveOn(level.terrain);
                if (--timer <= 0) {
                    current = order[moveIndex++ % order.length];
                    windUp(level, current == Attack.BUFFET ? 30 : 40);
                }
                break;

            case WINDUP:
                vx = 0;
                facingRight = dx > 0;
                moveOn(level.terrain);
                if (--timer <= 0) {
                    state = ATTACK;
                    step = 0;
                    timer = 0;
                    dives = 0;
                }
                break;

            case ATTACK:
                timer++;
                attack(level, p, dx);
                break;

            default:
                vx *= 0.8;
                if (airborne) {
                    land(level);
                } else {
                    moveOn(level.terrain);
                }
                if (--timer <= 0 && !airborne) {
                    winded = false;
                    state = MOVE;
                    timer = enraged() ? 40 : 70;
                }
                break;
        }

        if (!overhead) {
            keepInArena(level);
        }
    }

    /** Glides back down to the ground. */
    private void land(PlanetLevel level) {
        vy = Math.min(5, vy + 0.3);
        y += vy;
        double floor = level.terrain.topAt(centerX()) - h;
        if (y >= floor) {
            y = floor;
            vy = 0;
            airborne = false;
            onGround = true;
            level.shake(10);
            level.dust(centerX(), y + h, 14);
            level.sound(SoundManager.Sfx.EXPLODE);
        }
    }

    private void attack(PlanetLevel level, Explorer p, double dx) {

        Terrain t = level.terrain;
        int d = facingRight ? 1 : -1;

        switch (current) {

            case BREATH: {
                // A stream of breath along the ground, sweeping from close in to far out
                vx = 0;
                moveOn(t);
                int length = enraged() ? 96 : 72;
                if (timer == 1) {
                    level.sound(SoundManager.Sfx.CHARGE);
                }
                if (timer % 3 == 0 && timer <= length) {
                    double sweep = timer / (double) length;
                    double down = 0.95 - sweep * 0.75 + Math.sin(timer * 0.3) * 0.06;
                    double speed = 7 + random.nextDouble() * 1.4;
                    double vxShot = Math.cos(down) * speed * d;
                    double vyShot = Math.sin(down) * speed;
                    level.shots.add(new PlanetShot(PlanetShot.Kind.BREATH, false, mouthX(), mouthY(),
                                                   vxShot, vyShot, damage(11), glow));
                }
                if (timer % 18 == 0 && timer <= length) {
                    level.sound(SoundManager.Sfx.BOOST);
                }
                if (timer > length + 16) {
                    rest(60);
                }
                break;
            }

            case BUFFET: {
                // Beating its wings: a gale pushes you away, and shards of bone fly with it
                vx = 0;
                moveOn(t);
                if (step == 0) {
                    pushDir = dx > 0 ? 1 : -1;
                    step = 1;
                    level.sound(SoundManager.Sfx.BOOST);
                }
                level.gust(pushDir * (enraged() ? 3.4 : 2.8), 2);
                if (timer % 6 == 0) {
                    level.dust(centerX() + pushDir * (w / 2.0 + random.nextInt(140)), t.topAt(centerX()), 2);
                }
                if (timer % 26 == 13 && timer < 100) {
                    for (int k = 0; k < 2; k++) {
                        double tx = p.centerX() + (k == 0 ? -20 : 40) * pushDir;
                        lobNeedle(level, centerX() + pushDir * 30, y + 10, tx, t.topAt(tx) - 10, 34 + k * 6);
                    }
                    level.sound(SoundManager.Sfx.SHOOT);
                }
                if (timer > 110) {
                    rest(50);
                }
                break;
            }

            case DIVE: {
                if (step == 0) {
                    // It leaps up and climbs out of sight
                    airborne = true;
                    vy = Math.max(-11, vy - 0.7);
                    y += vy;
                    if (timer == 1) {
                        level.dust(centerX(), y + h, 18);
                        level.sound(SoundManager.Sfx.BOOST);
                    }
                    if (y + h < -40) {
                        overhead = true;
                        step = 1;
                        timer = 0;
                    }
                } else if (step == 1) {
                    // Up in the sky: its shadow hunts you across the ground
                    double target = p.centerX() - w / 2.0;
                    x += Math.max(-6, Math.min(6, (target - x) * 0.08));
                    x = Math.max(arenaLeft(level), Math.min(arenaRight(level) - w, x));
                    if (timer > (enraged() ? 50 : 70)) {
                        diveX = x;
                        step = 2;
                        timer = 0;
                        level.sound(SoundManager.Sfx.WARNING);
                    }
                } else if (step == 2) {
                    // The shadow stops: it is about to come down
                    if (timer > 26) {
                        step = 3;
                        vy = 18;
                        y = -h - 60;
                        overhead = false;
                        facingRight = p.centerX() > centerX();
                    }
                } else if (step == 3) {
                    y += vy;
                    double floor = t.topAt(centerX()) - h;
                    if (y >= floor) {
                        // It crashes down: shockwaves roll out both ways
                        y = floor;
                        vy = 0;
                        airborne = false;
                        onGround = true;
                        level.shake(26);
                        level.dust(centerX(), y + h, 26);
                        level.sound(SoundManager.Sfx.BIG_EXPLODE);
                        for (int side = -1; side <= 1; side += 2) {
                            wave(level, centerX() + side * (w / 2.0), side, enraged() ? 6.5 : 5.4, damage(16));
                        }
                        step = 4;
                        timer = 0;
                        winded = true;
                        dives++;
                    }
                } else {
                    // Winded for a moment
                    vx = 0;
                    moveOn(t);
                    if (enraged() && dives < 2 && timer > 34) {
                        winded = false;
                        step = 0;                       // enraged: up it goes again
                        timer = 0;
                        vy = 0;
                    } else if (timer > (enraged() ? 34 : 60)) {
                        rest(30);
                    }
                }
                break;
            }

            default: { // BARRAGE
                if (step == 0) {
                    // It takes off to hover above you
                    airborne = true;
                    double hover = t.topAt(centerX()) - h - 170;
                    vy += (hover - y) * 0.03;
                    vy *= 0.86;
                    y += vy;
                    if (timer == 1) {
                        level.dust(centerX(), y + h, 14);
                        level.sound(SoundManager.Sfx.BOOST);
                    }
                    if (timer > 40) {
                        step = 1;
                        timer = 0;
                    }
                } else if (step == 1) {
                    double hover = t.topAt(centerX()) - h - 170 + Math.sin(timer * 0.08) * 10;
                    vy += (hover - y) * 0.03;
                    vy *= 0.86;
                    y += vy;
                    double target = p.centerX() - w / 2.0 + (centerX() > p.centerX() ? 90 : -90);
                    x += Math.max(-2.5, Math.min(2.5, (target - x) * 0.04));
                    facingRight = p.centerX() > centerX();
                    int volleys = enraged() ? 4 : 3;
                    if (timer % 32 == 16 && timer < volleys * 32) {
                        int n = enraged() ? 6 : 5;
                        double fx = centerX() + (facingRight ? 36 : -36);
                        double fy = y + h * 0.5;
                        double base = Math.atan2(p.centerY() - fy, p.centerX() - fx);
                        for (int k = 0; k < n; k++) {
                            double a = base + (k - (n - 1) / 2.0) * 0.16;
                            level.shots.add(new PlanetShot(PlanetShot.Kind.NEEDLE, false, fx, fy,
                                                           Math.cos(a) * 7.5, Math.sin(a) * 7.5 - 1.5, damage(12), bone));
                        }
                        level.sound(SoundManager.Sfx.SHOOT);
                    }
                    if (timer > volleys * 32 + 20) {
                        rest(50);                           // (it glides down while it rests)
                    }
                }
                break;
            }
        }
    }

    /** A shard of bone thrown in an arc to land at (toX, toY). */
    private void lobNeedle(PlanetLevel level, double fromX, double fromY, double toX, double toY, double ticks) {
        double vx = (toX - fromX) / ticks;
        double vy = ((toY - fromY) - 0.5 * 0.28 * ticks * ticks) / ticks;
        level.shots.add(new PlanetShot(PlanetShot.Kind.NEEDLE, false, fromX, fromY, vx, vy, damage(12), bone));
    }

    /** Where its breath comes out (the front of its open mouth in the BREATHE picture). */
    private double mouthX() {
        return centerX() + (facingRight ? 1 : -1) * (MOUTH[0] - CANVAS_W / 2.0) * SCALE;
    }

    private double mouthY() {
        return y + h - (CANVAS_H - 1 - MOUTH[1]) * SCALE;
    }

    // ---------- Drawing ----------

    @Override
    BufferedImage portrait() {
        return frames[FLAP_UP];
    }

    /** Which picture to show now. */
    private int pose() {
        if (!entered || airborne) {
            if (state == ATTACK && current == Attack.DIVE && step == 3) {
                return FLAP_UP;                         // wings swept back, diving
            }
            int[] beat = {FLAP_UP, FLAP_MID, FLAP_DOWN, FLAP_MID};
            return beat[(tick / 5) % 4];
        }
        if (state == ATTACK && current == Attack.BUFFET) {
            int[] beat = {FLAP_UP, FLAP_MID, FLAP_DOWN, FLAP_MID};
            return beat[(tick / 3) % 4];
        }
        if (state == ATTACK && current == Attack.BREATH) {
            return BREATHE;
        }
        if (state == WINDUP) {
            return current == Attack.BUFFET ? FLAP_UP : ROAR;
        }
        if (winded) {
            return FLAP_MID;                            // slumped on its belly, wings spread
        }
        if (Math.abs(vx) > 0.3) {
            return (tick / 12) % 2 == 0 ? WALK_A : WALK_B;
        }
        return WALK_A;
    }

    @Override
    void draw(Graphics2D g, int camX, int tickNow) {

        int ground = Terrain.ARENA_FLOOR;

        // Its shadow on the ground (from high up, a small dark patch that hunts you)
        double height = Math.max(0, ground - (y + h));
        int cx = (int) Math.round(centerX()) - camX;
        if (airborne || overhead) {
            int sw = (int) Math.max(40, 170 - Math.min(height, 400) * 0.3) / 4 * 4;
            int alpha = overhead ? 130 : (int) Math.max(40, 120 - height * 0.3);
            g.setColor(new Color(0, 0, 0, alpha));
            g.fillRect(cx - sw / 2, ground - 3, sw, 5);
        }
        if (overhead) {
            // Out of sight: brackets in the planet's hazard colour mark its shadow; when it is
            // about to dive they close in and flash, with an arrow pointing down
            boolean coming = state == ATTACK && current == Attack.DIVE && step == 2;
            int half = coming ? 44 - Math.min(20, timer) : 50;
            int alpha = coming ? (tick % 6 < 3 ? 240 : 140) : 110 + (int) (40 * Math.sin(tick * 0.15));
            g.setColor(UI.alpha(glow, alpha));
            for (int side = -1; side <= 1; side += 2) {
                int bx = cx + side * half;
                g.fillRect(bx - (side > 0 ? 4 : 0), ground - 14, 4, 12);
                g.fillRect(side > 0 ? bx - 12 : bx, ground - 14, 12, 4);
            }
            if (coming) {
                for (int k = 0; k < 3; k++) {
                    int ay = ground - 70 + k * 12 + (tick % 12);
                    g.fillRect(cx - 6 + k * 2, ay, 12 - k * 4, 4);
                }
            }
            return;
        }

        // Beating its wings: streaks of wind blow across the arena
        if (state == ATTACK && current == Attack.BUFFET) {
            g.setColor(new Color(255, 255, 255, 70));
            for (int k = 0; k < 9; k++) {
                int len = 30 + (k * 37) % 50;
                int wx = Math.floorMod(cx + pushDir * (tick * 14 + k * 97), GamePanel.SCREEN_WIDTH + 100) - 50;
                int wy = ground - 30 - (k * 53) % 200;
                g.fillRect(wx, wy, len, 2);
            }
        }

        int pose = pose();
        boolean flash = hurtFlash > 0 && tick % 4 < 2;
        BufferedImage img = frames[pose];
        double foot = y + h + SCALE;
        drawAura(g, camX, (int) Math.round(x) - 6, (int) Math.round(y) - 20, w + 12, h + 24);

        // While it breathes, a glow at its mouth
        if (state == ATTACK && current == Attack.BREATH) {
            int mx = (int) Math.round(mouthX()) - camX;
            int my = (int) Math.round(mouthY());
            g.setColor(UI.alpha(glow, 110 + (tick % 4) * 20));
            g.fillRect(mx - 10, my - 10, 20, 20);
        }
        drawSprite(g, img, SCALE, camX, centerX(), foot, 1f);
        if (flash) {
            drawSprite(g, frames[pose + POSES], SCALE, camX, centerX(), foot, 0.55f);    // a soft white flash when hit
        }
    }

    // ---------------------------------------------------------------
    // ITS PICTURES: drawn from shapes on a small grid, then shaded and outlined
    // ---------------------------------------------------------------

    private static final int CANVAS_W = 48;
    private static final int CANVAS_H = 32;
    private static final int[] MOUTH = {45, 14};    // the front of its open mouth, on the grid

    // What each grid cell is made of
    private static final int EMPTY = 0;
    private static final int HIDE = 1;
    private static final int BELLY = 2;
    private static final int WING = 3;
    private static final int BONE = 4;
    private static final int GLOW = 5;
    private static final int TOOTH = 6;
    private static final int FAR_HIDE = 7;
    private static final int FAR_WING = 8;
    private static final int FAR_BONE = 9;
    private static final int VEIN = 10;

    private static final Map<Long, BufferedImage[]> CACHE = new HashMap<>();

    /** Its pictures on this planet (kept, so each world's drake is drawn once). */
    static BufferedImage[] pictures(Planet planet) {
        if (CACHE.size() > 12) {
            CACHE.clear();
        }
        return CACHE.computeIfAbsent(planet.seed, s -> {
            Color hide = hideColour(planet);
            Color boneC = boneColour(planet);
            Color glowC = planet.hazard();
            BufferedImage[] out = new BufferedImage[POSES * 2];
            for (int pose = 0; pose < POSES; pose++) {
                out[pose] = paint(grid(pose), hide, boneC, glowC);
                out[pose + POSES] = Critter.white(out[pose]);
            }
            return out;
        });
    }

    /** The shapes of one pose, facing right, its feet on the bottom row. */
    private static int[][] grid(int pose) {

        int[][] g = new int[CANVAS_H][CANVAS_W];
        boolean flying = pose == FLAP_UP || pose == FLAP_MID || pose == FLAP_DOWN;
        double wing = pose == FLAP_MID ? 0.5 : pose == FLAP_DOWN ? 1.0 : (pose == WALK_A || pose == WALK_B) ? 0.32 : 0.0;
        boolean open = pose == BREATHE || pose == ROAR;

        // The far wing and far legs, behind everything, darker (the far wing beats a little behind)
        drawWing(g, Math.min(1, wing + 0.1), 5, -1, true);
        boolean wingBehind = wing > 0.75;           // swept down, the near wing shows behind the body
        if (wingBehind) {
            drawWing(g, wing, 0, 0, false);
        }
        if (flying) {
            legs(g, 2, true, FAR_HIDE, 2);
        } else {
            legs(g, pose == WALK_B ? 1 : 0, false, FAR_HIDE, 2);
        }

        // The tail, sweeping back and down to a spike of bone
        double[][] tail = {{16, 21}, {10, 23}, {5, 26}, {2, 25}};
        double[] width = {4.2, 3.2, 2.2, 1.4};
        for (int k = 0; k < tail.length - 1; k++) {
            thick(g, tail[k][0], tail[k][1], tail[k + 1][0], tail[k + 1][1], width[k], HIDE);
        }
        poly(g, new double[]{0, 2.6, 0.4}, new double[]{22.5, 24.5, 27.5}, BONE);
        spike(g, 12, 21, BONE);
        spike(g, 8, 23, BONE);

        // The body, its pale belly, and spines of bone along its back
        ellipse(g, 23, 20, 8.6, 5.2, HIDE);
        ellipse(g, 24, 22.6, 6, 2, BELLY);
        for (int sx = 17; sx <= 26; sx += 3) {
            spike(g, sx, 15.6, BONE);
        }

        // The neck and head: raised to roar, stretched forward and down to breathe
        double nx = pose == ROAR ? 33 : pose == BREATHE ? 36 : 34;
        double ny = pose == ROAR ? 8 : pose == BREATHE ? 12 : 10;
        thick(g, 28, 18, nx, ny, 4.2, HIDE);
        spike(g, 30, 14.6, BONE);
        spike(g, 32.4, 11.8, BONE);
        head(g, nx - 34, ny - 10, open);

        // A glow in its chest (the planet's hazard)
        ellipse(g, 29.4, 19.6, 1.5, 1.6, GLOW);

        // The near legs
        if (flying) {
            legs(g, 2, true, HIDE, 0);
        } else {
            legs(g, pose == WALK_B ? 1 : 0, false, HIDE, 0);
        }

        // The near wing, over the shoulder
        if (!wingBehind) {
            drawWing(g, wing, 0, 0, false);
        }
        return g;
    }

    /** Its head (closed or open), moved by (ox, oy) from where it sits on a resting neck. */
    private static void head(int[][] g, double ox, double oy, boolean open) {

        // Horns of bone sweeping back
        thick(g, 35 + ox, 7 + oy, 31 + ox, 4 + oy, 1.4, BONE);
        thick(g, 31 + ox, 4 + oy, 28 + ox, 3.4 + oy, 1.0, BONE);
        thick(g, 36.5 + ox, 6.5 + oy, 35 + ox, 3 + oy, 1.2, BONE);
        thick(g, 35 + ox, 3 + oy, 33 + ox, 1.4 + oy, 0.9, BONE);

        // The skull, with a long snout
        poly(g, new double[]{31.5, 35, 40, 45, 45, 39, 33}, new double[]{8.5, 6.2, 7, 9.2, 11.2, 12.2, 12.2}, HIDE, ox, oy);
        set(g, 39 + ox, 8.4 + oy, GLOW);                     // its eye
        set(g, 40 + ox, 8.4 + oy, GLOW);
        if (open) {
            // Jaw dropped, its mouth glowing, teeth bared
            poly(g, new double[]{35, 42, 44.6, 36}, new double[]{11.4, 13.2, 15.6, 14.4}, HIDE, ox, oy);
            poly(g, new double[]{37, 44.6, 43.6, 37}, new double[]{12, 12, 13.6, 13}, GLOW, ox, oy);
            set(g, 40 + ox, 11.4 + oy, TOOTH);
            set(g, 42 + ox, 11.4 + oy, TOOTH);
            set(g, 44 + ox, 11.4 + oy, TOOTH);
            set(g, 41 + ox, 14.2 + oy, TOOTH);
            set(g, 43 + ox, 14.8 + oy, TOOTH);
        } else {
            for (int tx = 39; tx <= 44; tx += 2) {
                set(g, tx + ox, 11.6 + oy, TOOTH);
            }
        }
    }

    /**
     * A wing: a bony arm from the shoulder to the wrist, three long fingers, and the
     * skin stretched between them. "beat" 0 is raised high, 0.5 spread out, 1 swept down.
     */
    private static void drawWing(int[][] g, double beat, double ox, double oy, boolean far) {

        double[][] up   = {{24, 14}, {20, 6}, {15, 1}, {4, 2}, {5, 9}, {12, 12}, {18, 15}};
        double[][] mid  = {{24, 14}, {17, 10}, {10, 7}, {0, 9}, {2, 15}, {10, 17}, {18, 16}};
        double[][] down = {{24, 15}, {20, 21}, {15, 26}, {5, 29}, {10, 30}, {17, 30}, {26, 21}};
        double[][] pts = new double[7][2];
        for (int i = 0; i < 7; i++) {
            double[] a = beat <= 0.5 ? up[i] : mid[i];
            double[] b = beat <= 0.5 ? mid[i] : down[i];
            double f = beat <= 0.5 ? beat / 0.5 : (beat - 0.5) / 0.5;
            pts[i][0] = a[0] + (b[0] - a[0]) * f + ox;
            pts[i][1] = a[1] + (b[1] - a[1]) * f + oy;
        }
        double[] s = pts[0];
        double[] e = pts[1];
        double[] w = pts[2];
        int skin = far ? FAR_WING : WING;
        int bones = far ? FAR_BONE : BONE;

        // The skin, in three panels between the fingers
        poly(g, new double[]{s[0], e[0], w[0], pts[3][0], pts[4][0]}, new double[]{s[1], e[1], w[1], pts[3][1], pts[4][1]}, skin);
        poly(g, new double[]{s[0], w[0], pts[4][0], pts[5][0]}, new double[]{s[1], w[1], pts[4][1], pts[5][1]}, skin);
        poly(g, new double[]{s[0], w[0], pts[5][0], pts[6][0]}, new double[]{s[1], w[1], pts[5][1], pts[6][1]}, skin);
        if (!far) {
            // Veins glowing faintly in the skin
            thick(g, w[0], w[1], (pts[3][0] + pts[4][0]) / 2, (pts[3][1] + pts[4][1]) / 2, 0.6, VEIN);
            thick(g, w[0], w[1], (pts[4][0] + pts[5][0]) / 2, (pts[4][1] + pts[5][1]) / 2, 0.6, VEIN);
        }

        // The bones: arm, forearm and three fingers, and a claw at the wrist
        thick(g, s[0], s[1], e[0], e[1], 2.0, bones);
        thick(g, e[0], e[1], w[0], w[1], 1.5, bones);
        for (int f = 3; f <= 5; f++) {
            thick(g, w[0], w[1], pts[f][0], pts[f][1], 0.8, bones);
        }
        set(g, w[0], w[1] - 1, far ? FAR_BONE : TOOTH);
    }

    /** Four legs' worth: a back leg and a front leg (stance 0 or 1 when walking; tucked up in flight). */
    private static void legs(int[][] g, int stance, boolean tucked, int material, double ox) {
        if (tucked) {
            thick(g, 18 + ox, 22, 15 + ox, 25, 2.6, material);
            thick(g, 15 + ox, 25, 17 + ox, 27, 1.8, material);
            thick(g, 28 + ox, 22, 27 + ox, 25, 2.2, material);
            thick(g, 27 + ox, 25, 29 + ox, 26.4, 1.6, material);
            return;
        }
        double backFoot = stance == 0 ? 18 : 15;
        double frontFoot = stance == 0 ? 27 : 30;
        thick(g, 18 + ox, 22, 15.6 + ox, 26, 3.0, material);
        thick(g, 15.6 + ox, 26, backFoot + ox, 29.6, 2.0, material);
        thick(g, 28 + ox, 22, 29 + ox, 26, 2.6, material);
        thick(g, 29 + ox, 26, frontFoot + ox, 29.6, 2.0, material);
        int claw = material == HIDE ? TOOTH : FAR_BONE;
        set(g, backFoot + 1.6 + ox, 30, claw);
        set(g, frontFoot + 1.6 + ox, 30, claw);
    }

    // ---------- Drawing shapes on the grid ----------

    private static void set(int[][] g, double x, double y, int m) {
        int ix = (int) Math.round(x);
        int iy = (int) Math.round(y);
        if (iy >= 1 && iy < CANVAS_H - 1 && ix >= 1 && ix < CANVAS_W - 1) {
            g[iy][ix] = m;
        }
    }

    private static void poly(int[][] g, double[] xs, double[] ys, int m) {
        poly(g, xs, ys, m, 0, 0);
    }

    /** A filled shape (every cell whose middle is inside it). */
    private static void poly(int[][] g, double[] xs, double[] ys, int m, double ox, double oy) {
        int n = xs.length;
        int[] px = new int[n];
        int[] py = new int[n];
        for (int i = 0; i < n; i++) {
            px[i] = (int) Math.round((xs[i] + ox) * 16);
            py[i] = (int) Math.round((ys[i] + oy) * 16);
        }
        Polygon shape = new Polygon(px, py, n);
        for (int y = 1; y < CANVAS_H - 1; y++) {
            for (int x = 1; x < CANVAS_W - 1; x++) {
                if (shape.contains(x * 16, y * 16)) {
                    g[y][x] = m;
                }
            }
        }
    }

    private static void ellipse(int[][] g, double cx, double cy, double rx, double ry, int m) {
        for (int y = 1; y < CANVAS_H - 1; y++) {
            for (int x = 1; x < CANVAS_W - 1; x++) {
                double dx = (x - cx) / rx;
                double dy = (y - cy) / ry;
                if (dx * dx + dy * dy <= 1.0) {
                    g[y][x] = m;
                }
            }
        }
    }

    /** A thick line: every cell within half the width of the segment. */
    private static void thick(int[][] g, double x0, double y0, double x1, double y1, double width, int m) {
        double half = width / 2.0;
        double len2 = (x1 - x0) * (x1 - x0) + (y1 - y0) * (y1 - y0);
        int minX = (int) Math.floor(Math.min(x0, x1) - half);
        int maxX = (int) Math.ceil(Math.max(x0, x1) + half);
        int minY = (int) Math.floor(Math.min(y0, y1) - half);
        int maxY = (int) Math.ceil(Math.max(y0, y1) + half);
        for (int y = Math.max(1, minY); y <= Math.min(CANVAS_H - 2, maxY); y++) {
            for (int x = Math.max(1, minX); x <= Math.min(CANVAS_W - 2, maxX); x++) {
                double t = len2 == 0 ? 0 : ((x - x0) * (x1 - x0) + (y - y0) * (y1 - y0)) / len2;
                t = Math.max(0, Math.min(1, t));
                double px = x0 + (x1 - x0) * t;
                double py = y0 + (y1 - y0) * t;
                if ((x - px) * (x - px) + (y - py) * (y - py) <= half * half + 0.15) {
                    g[y][x] = m;
                }
            }
        }
    }

    /** A spine of bone pointing up and back from (x, y). */
    private static void spike(int[][] g, double x, double y, int m) {
        poly(g, new double[]{x - 0.8, x + 1.6, x - 2.0}, new double[]{y + 0.8, y + 0.8, y - 3.2}, m);
    }

    /** The grid as a picture: hide lit from above and shaded below, bone and glow, and a dark outline. */
    private static BufferedImage paint(int[][] g, Color hide, Color boneC, Color glowC) {

        Color hideLight = UI.mix(hide, Color.WHITE, 0.25);
        Color hideDark = UI.mix(hide, Color.BLACK, 0.35);
        Color belly = UI.mix(hide, boneC, 0.45);
        Color wing = UI.mix(hide, Color.BLACK, 0.45);
        Color wingEdge = UI.mix(hide, Color.BLACK, 0.25);
        Color farHide = UI.mix(hide, Color.BLACK, 0.5);
        Color farWing = UI.mix(hide, Color.BLACK, 0.62);
        Color farBone = UI.mix(boneC, Color.BLACK, 0.5);
        Color boneLight = UI.mix(boneC, Color.WHITE, 0.4);
        Color boneDark = UI.mix(boneC, Color.BLACK, 0.3);
        Color vein = UI.mix(glowC, wing, 0.45);
        Color glowHot = UI.mix(glowC, Color.WHITE, 0.45);
        Color tooth = new Color(240, 236, 222);
        Color outline = UI.mix(hide, new Color(8, 6, 16), 0.85);

        BufferedImage img = new BufferedImage(CANVAS_W, CANVAS_H, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < CANVAS_H; y++) {
            for (int x = 0; x < CANVAS_W; x++) {
                int m = g[y][x];
                Color c = null;
                if (m == EMPTY) {
                    if (at(g, x - 1, y) != EMPTY || at(g, x + 1, y) != EMPTY || at(g, x, y - 1) != EMPTY || at(g, x, y + 1) != EMPTY) {
                        c = outline;
                    }
                } else {
                    boolean top = at(g, x, y - 1) == EMPTY;
                    boolean bottom = at(g, x, y + 1) == EMPTY;
                    switch (m) {
                        case HIDE:     c = top ? hideLight : (bottom ? hideDark : hide); break;
                        case BELLY:    c = belly; break;
                        case WING:     c = bottom ? wingEdge : wing; break;
                        case BONE:     c = top ? boneLight : (bottom ? boneDark : boneC); break;
                        case GLOW:     c = (x + y) % 3 == 0 ? glowHot : glowC; break;
                        case TOOTH:    c = tooth; break;
                        case FAR_HIDE: c = farHide; break;
                        case FAR_WING: c = farWing; break;
                        case FAR_BONE: c = farBone; break;
                        case VEIN:     c = vein; break;
                        default:       c = hide; break;
                    }
                }
                if (c != null) {
                    img.setRGB(x, y, c.getRGB());
                }
            }
        }
        return img;
    }

    private static int at(int[][] g, int x, int y) {
        return (y < 0 || y >= g.length || x < 0 || x >= g[0].length) ? EMPTY : g[y][x];
    }
}
