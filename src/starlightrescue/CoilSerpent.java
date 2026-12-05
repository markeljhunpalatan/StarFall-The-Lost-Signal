package starlightrescue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * The Coil Serpent (Expedition mode, see PlanetBoss): a great finned serpent lying
 * coiled on the arena floor, its head swaying high on a long neck. Its coiled body is
 * armoured: shots that hit it do less than half their damage, so aim for the head.
 * Touching the coil hurts.
 *
 *   STRIKE  - it draws its head back, then lunges at where you are. Its head stays
 *             down a moment after: the best time to hit it (enraged, it strikes twice)
 *   BREATH  - it rears up and breathes a stream of the planet's hazard (fire on an
 *             ember world, frost on a frost world...) that follows you
 *   SPINES  - its fins flare and it flings spines high into the air to rain down
 *             over the whole arena
 *   TAIL    - its tail sweeps out along the ground: jump over it
 *   SLITHER - after every few attacks it slides across to the other side of the arena
 *
 * It rises out of the ground when you enter the arena. Its colours come from the
 * planet: the body from the planet's creatures and hills, the fins and its breath
 * from the planet's hazard.
 */
final class CoilSerpent extends PlanetBoss {

    enum Attack { STRIKE, BREATH, SPINES, TAIL, SLITHER }

    private static final int COIL_W = 168;
    private static final int COIL_H = 66;
    private static final int SEGMENTS = 40;         // segments round the coil (packed close, so it reads as one body)
    private static final int HEAD_SCALE = 5;
    private static final double REACH = 420;        // how far its head can reach from its neck
    private static final int RISE_TICKS = 80;

    private final BufferedImage[] segment;          // near plain, near finned, far plain, far finned, then the same in white
    private final BufferedImage[] head;             // 0 shut, 1 open, 2 - 3 the same in white
    private final Color fin;
    private final Attack[] order;
    private Attack current = Attack.STRIKE;
    private int moveIndex;
    private int attacksDone;
    private int slitherAt = 4;                      // it slides across the arena after this many attacks
    private double headX;                           // the middle of its head
    private double headY;
    private double headVX;
    private double headVY;
    private double strikeX;                         // where a strike aims
    private double strikeY;
    private int strikes;
    private boolean headDown;                       // resting its head on the ground after a strike
    private double breathAngle;
    private int tailDir;
    private double tailLength;                      // how far its tail has swept out
    private int sweeps;
    private double slitherTo;
    private double phase;                           // the coil turns slowly as it breathes and slides
    private int rise;                               // rising out of the ground (0 - RISE_TICKS)
    private boolean lastHitHead;
    private int headFlash;                          // only the part that was hit flashes white
    private int coilFlash;

    CoilSerpent(Planet planet, double x, int blasterTotal) {

        super(Type.COIL_SERPENT, planet, x, Terrain.ARENA_FLOOR - COIL_H, COIL_W, COIL_H, blasterTotal);
        facingRight = false;
        Color body = bodyColour(planet);
        fin = UI.mix(planet.hazard(), Color.WHITE, 0.4);
        Color far = UI.mix(body, Color.BLACK, 0.32);
        Color farFin = UI.mix(fin, Color.BLACK, 0.3);
        BufferedImage nearPlain = MonsterArt.paint(MonsterArt.SERPENT_SEGMENT_PLAIN, body, glow, fin);
        BufferedImage nearFin = MonsterArt.paint(MonsterArt.SERPENT_SEGMENT, body, glow, fin);
        BufferedImage farPlain = MonsterArt.paint(MonsterArt.SERPENT_SEGMENT_PLAIN, far, glow, farFin);
        BufferedImage farFinned = MonsterArt.paint(MonsterArt.SERPENT_SEGMENT, far, glow, farFin);
        segment = new BufferedImage[]{nearPlain, nearFin, farPlain, farFinned,
                                      Critter.white(nearPlain), Critter.white(nearFin), Critter.white(farPlain), Critter.white(farFinned)};
        head = MonsterArt.frames("serpent/" + planet.seed, MonsterArt.SERPENT_HEAD_SHUT, MonsterArt.SERPENT_HEAD_OPEN,
                                 body, glow, fin);

        List<Attack> all = new ArrayList<>(Arrays.asList(Attack.STRIKE, Attack.BREATH, Attack.SPINES, Attack.TAIL));
        Collections.shuffle(all, random);
        order = all.toArray(new Attack[0]);
        double[] rest = restPosition();
        headX = rest[0];
        headY = rest[1];
    }

    /** Its body: the planet's creature colour, turned a little and shaded toward its hills. */
    static Color bodyColour(Planet planet) {
        return UI.mix(Biome.turn(planet.creature(), -0.07), planet.nearHills(), 0.2);
    }

    // ---------- Where its parts are ----------

    private int dir() {
        return facingRight ? 1 : -1;
    }

    /** The top of its coil, where its neck rises from. */
    private double neckX() {
        return centerX() + dir() * 18;
    }

    private double neckY() {
        return y + 8 + sunk();
    }

    /** How far below the ground it still is while it rises. */
    private double sunk() {
        double f = Math.min(1, rise / (double) RISE_TICKS);
        return (1 - f * f * (3 - 2 * f)) * 150;
    }

    /** Where its head sways when it is not attacking. */
    private double[] restPosition() {
        return new double[]{neckX() + dir() * 62, neckY() - 92};
    }

    private Rectangle headBox() {
        return new Rectangle((int) Math.round(headX - 30), (int) Math.round(headY - 22), 60, 44);
    }

    /** Its tail, swept out along the ground (null when it is coiled up). */
    private Rectangle tailBox() {
        if (tailLength < 8) {
            return null;
        }
        double from = tailDir > 0 ? x + w - 10 : x + 10;
        double to = from + tailDir * tailLength;
        int top = Terrain.ARENA_FLOOR - 24;
        return new Rectangle((int) Math.round(Math.min(from, to)), top, (int) Math.round(Math.abs(to - from)), 24);
    }

    /** Where its breath comes out: the front of its open mouth. */
    private double mouthX() {
        return headX + dir() * 22;
    }

    private double mouthY() {
        return headY + 14;
    }

    @Override
    double aimX() {
        return headX;
    }

    @Override
    double aimY() {
        return headY;
    }

    // ---------- What the level asks ----------

    @Override
    boolean vulnerable() {
        return entered;
    }

    @Override
    boolean hitBy(Rectangle shot) {
        if (!vulnerable()) {
            return false;
        }
        if (headBox().intersects(shot)) {
            lastHitHead = true;
            return true;
        }
        if (bounds().intersects(shot)) {
            lastHitHead = false;
            return true;
        }
        return false;
    }

    /** Its head takes full damage; its armoured coil, less than half. */
    @Override
    void takeHit(int damage) {
        hurt(lastHitHead ? damage : Math.max(1, (int) Math.round(damage * 0.4)));
        if (lastHitHead) {
            headFlash = 4;
        } else {
            coilFlash = 4;
        }
    }

    /** One of its pictures of a body segment: near or far side, with or without a fin, flashing or not. */
    private BufferedImage segmentImage(boolean far, boolean finned, boolean flash) {
        return segment[(far ? 2 : 0) + (finned ? 1 : 0) + (flash ? 4 : 0)];
    }

    @Override
    boolean touches(Rectangle r) {
        if (!entered) {
            return false;
        }
        if (bounds().intersects(r)) {
            return true;
        }
        Rectangle tail = tailBox();
        if (tail != null && tail.intersects(r)) {
            return true;
        }
        boolean lunging = state == ATTACK && current == Attack.STRIKE && step == 1;
        return lunging && headBox().intersects(r);
    }

    @Override
    String status() {
        if (headDown) {
            return "HEAD DOWN - STRIKE NOW";
        }
        if (enraged()) {
            return "ENRAGED";
        }
        return "AIM FOR THE HEAD";
    }

    // ---------- The fight ----------

    /** It rises out of the ground, the earth shaking, then rears its head with a roar. */
    @Override
    protected void enter(PlanetLevel level) {
        rise++;
        if (rise % 5 == 0) {
            level.dust(centerX() + random.nextInt(COIL_W) - COIL_W / 2.0, Terrain.ARENA_FLOOR, 4);
            level.shake(6);
        }
        double[] rest = restPosition();
        headX = rest[0];
        headY = rest[1];
        if (rise >= RISE_TICKS) {
            entered = true;
            level.shake(20);
            level.sound(SoundManager.Sfx.BIG_EXPLODE);
            state = REST;
            timer = 40;
        }
    }

    @Override
    protected void act(PlanetLevel level) {

        Explorer p = level.explorer;
        phase += 0.004;
        if (headFlash > 0) {
            headFlash--;
        }
        if (coilFlash > 0) {
            coilFlash--;
        }

        switch (state) {

            case MOVE:
                facingRight = p.centerX() > centerX();
                sway(0.08);
                if (--timer <= 0) {
                    if (attacksDone >= slitherAt) {
                        current = Attack.SLITHER;
                        slitherAt = attacksDone + 4;
                    } else {
                        current = order[moveIndex++ % order.length];
                    }
                    windUp(level, current == Attack.SLITHER ? 20 : current == Attack.TAIL ? 32 : 40);
                    strikeX = p.centerX();
                    strikeY = p.centerY();
                }
                break;

            case WINDUP:
                windUpPose(p);
                if (--timer <= 0) {
                    state = ATTACK;
                    step = 0;
                    timer = 0;
                    strikes = 0;
                    sweeps = 0;
                }
                break;

            case ATTACK:
                timer++;
                attack(level, p);
                break;

            default:
                // Resting: its head comes back up to sway above its coil
                headDown = false;
                sway(0.06);
                if (--timer <= 0) {
                    state = MOVE;
                    timer = enraged() ? 30 : 50;
                }
                break;
        }

        // Its tail curls back in whenever it is not sweeping
        if (!(state == ATTACK && current == Attack.TAIL)) {
            tailLength = Math.max(0, tailLength - 9);
        }
        headX = Math.max(arenaLeft(level) + 20, Math.min(arenaRight(level) - 20, headX));
    }

    /** Eases its head toward a point. */
    private void moveHead(double tx, double ty, double ease) {
        headX += (tx - headX) * ease;
        headY += (ty - headY) * ease;
    }

    /** Its head sways gently above its coil. */
    private void sway(double ease) {
        double[] rest = restPosition();
        moveHead(rest[0] + Math.sin(tick * 0.045) * 12, rest[1] + Math.sin(tick * 0.07) * 8, ease);
    }

    /** How it shows what is coming: head drawn back to strike, reared up to breathe, low to sweep. */
    private void windUpPose(Explorer p) {
        int d = dir();
        switch (current) {
            case STRIKE:
                strikeX = p.centerX();
                strikeY = p.centerY();
                moveHead(neckX() - d * 20, neckY() - 124 + Math.sin(tick * 0.6) * 3, 0.12);
                break;
            case BREATH:
                moveHead(neckX() + d * 40, neckY() - 150, 0.1);
                break;
            case SPINES:
                moveHead(neckX() + d * 46, neckY() - 66 + Math.sin(tick * 0.8) * 2, 0.1);
                break;
            case TAIL:
                moveHead(neckX() + d * 70, neckY() - 56, 0.1);
                tailDir = p.centerX() > centerX() ? 1 : -1;
                break;
            default:
                moveHead(neckX() + d * 50, neckY() - 50, 0.1);
                break;
        }
    }

    private void attack(PlanetLevel level, Explorer p) {

        int d = dir();
        switch (current) {

            case STRIKE: {
                if (step == 0) {
                    // It lunges at where you were when it struck
                    double len = Math.max(1, Math.hypot(strikeX - headX, strikeY - headY));
                    double speed = enraged() ? 16 : 14;
                    headVX = (strikeX - headX) / len * speed;
                    headVY = (strikeY - headY) / len * speed;
                    facingRight = headVX > 0 || (headVX == 0 && facingRight);
                    step = 1;
                    level.sound(SoundManager.Sfx.BOOST);
                }
                if (step == 1) {
                    headX += headVX;
                    headY += headVY;
                    double floor = Terrain.ARENA_FLOOR - 20;
                    boolean far = Math.hypot(headX - neckX(), headY - neckY()) > REACH;
                    if (headY >= floor || far || timer > 32 || Math.hypot(strikeX - headX, strikeY - headY) < 14) {
                        headY = Math.min(headY, floor);
                        step = 2;
                        timer = 0;
                        headDown = true;
                        level.shake(10);
                        level.dust(headX, Terrain.ARENA_FLOOR, 12);
                        level.sound(SoundManager.Sfx.EXPLODE);
                    }
                } else if (step == 2) {
                    // Its head lies on the ground a moment: strike it now
                    headY = Math.min(Terrain.ARENA_FLOOR - 20, headY + 2);
                    int down = enraged() ? 30 : 52;
                    if (timer > down) {
                        headDown = false;
                        strikes++;
                        if (enraged() && strikes < 2) {
                            step = 3;                       // enraged: it pulls back and strikes again
                            timer = 0;
                        } else {
                            rest(46);
                        }
                    }
                } else {
                    strikeX = p.centerX();
                    strikeY = p.centerY();
                    moveHead(neckX() - d * 10, neckY() - 116, 0.14);
                    if (timer > 24) {
                        step = 0;
                        timer = 0;
                    }
                }
                break;
            }

            case BREATH: {
                // A stream of breath that slowly follows you (its head leans out toward you)
                double lean = Math.max(-170, Math.min(170, (p.centerX() - neckX()) * 0.45));
                moveHead(neckX() + lean, neckY() - 136 + Math.sin(timer * 0.1) * 6, 0.06);
                double want = Math.atan2(p.centerY() - mouthY(), p.centerX() - mouthX());
                if (timer == 1) {
                    breathAngle = want;
                    level.sound(SoundManager.Sfx.CHARGE);
                }
                double turn = Math.atan2(Math.sin(want - breathAngle), Math.cos(want - breathAngle));
                breathAngle += Math.max(-0.025, Math.min(0.025, turn));
                facingRight = Math.cos(breathAngle) > 0;
                int length = enraged() ? 96 : 72;
                if (timer % 3 == 0 && timer <= length) {
                    double a = breathAngle + (random.nextDouble() - 0.5) * 0.16;
                    double speed = 8.4 + random.nextDouble() * 1.4;
                    PlanetShot puff = new PlanetShot(PlanetShot.Kind.BREATH, false, mouthX(), mouthY(),
                                                     Math.cos(a) * speed, Math.sin(a) * speed, damage(11), glow);
                    puff.drag = 0.978;                  // it carries a long way
                    level.shots.add(puff);
                }
                if (timer % 18 == 0 && timer <= length) {
                    level.sound(SoundManager.Sfx.BOOST);
                }
                if (timer > length + 20) {
                    rest(56);
                }
                break;
            }

            case SPINES: {
                // Its fins flare and fling spines high, to rain down over the arena
                moveHead(neckX() + d * 50, neckY() - 70, 0.1);
                if (timer == 1 || (enraged() && timer == 34)) {
                    int n = enraged() ? 11 : 8;
                    int left = arenaLeft(level) + 40;
                    int span = Terrain.ARENA_WIDTH - 96;
                    for (int k = 0; k < n; k++) {
                        double tx = (k == 0) ? p.centerX() : left + (k - 0.5 + random.nextDouble()) * span / (n - 1);
                        double fx = centerX() + (random.nextDouble() - 0.5) * 60;
                        double fy = y + 10;
                        double ticks = 52 + random.nextInt(16);
                        double vx = (tx - fx) / ticks;
                        double vy = ((Terrain.ARENA_FLOOR - 8 - fy) - 0.5 * 0.28 * ticks * ticks) / ticks;
                        level.shots.add(new PlanetShot(PlanetShot.Kind.NEEDLE, false, fx, fy, vx, vy, damage(12), fin));
                    }
                    level.sound(SoundManager.Sfx.SHOOT);
                    level.shake(6);
                }
                if (timer > (enraged() ? 80 : 56)) {
                    rest(50);
                }
                break;
            }

            case TAIL: {
                // Its tail sweeps out along the ground, then curls back
                moveHead(neckX() + d * 70, neckY() - 60, 0.1);
                double reach = tailDir > 0 ? arenaRight(level) - (x + w) : x - arenaLeft(level);
                if (step == 0) {
                    tailLength = Math.min(reach, tailLength + (enraged() ? 12 : 10));
                    if (timer % 4 == 0) {
                        double tip = (tailDir > 0 ? x + w : x) + tailDir * tailLength;
                        level.dust(tip, Terrain.ARENA_FLOOR, 2);
                    }
                    if (timer == 1) {
                        level.sound(SoundManager.Sfx.BOOST);
                    }
                    if (tailLength >= reach - 1) {
                        step = 1;
                        timer = 0;
                        level.shake(8);
                    }
                } else if (step == 1) {
                    if (timer > 10) {
                        step = 2;
                    }
                } else {
                    tailLength = Math.max(0, tailLength - 8);
                    if (tailLength == 0) {
                        sweeps++;
                        if (enraged() && sweeps < 2) {
                            step = 0;
                            timer = 0;
                            tailDir = p.centerX() > centerX() ? 1 : -1;
                        } else {
                            attacksDone++;
                            rest(44);
                            return;
                        }
                    }
                }
                return;
            }

            default: { // SLITHER
                if (step == 0) {
                    double middle = level.terrain.arenaX + Terrain.ARENA_WIDTH / 2.0;
                    slitherTo = p.centerX() < middle ? arenaRight(level) - w - 30 : arenaLeft(level) + 30;
                    step = 1;
                    level.sound(SoundManager.Sfx.WARNING);
                }
                double speed = enraged() ? 4.6 : 3.6;
                double move = Math.max(-speed, Math.min(speed, slitherTo - x));
                x += move;
                phase += move * 0.012;
                facingRight = move > 0;
                sway(0.12);
                if (timer % 4 == 0) {
                    level.dust(centerX() - Math.signum(move) * w / 2.0, Terrain.ARENA_FLOOR, 3);
                }
                keepInArena(level);
                if (Math.abs(slitherTo - x) < 2 || timer > 260) {
                    facingRight = p.centerX() > centerX();
                    rest(30);
                }
                return;
            }
        }
        if (state == REST) {
            attacksDone++;
        }
    }

    // ---------- Drawing ----------

    @Override
    BufferedImage portrait() {

        // Its coil, neck and head in one picture for the orbit scan, drawn the way it looks
        // in the arena but at two-fifths the size (the scan shows it pixel for pixel)
        BufferedImage img = new BufferedImage(112, 84, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        double zoom = 0.4;
        double cx = 44;
        double base = 72;
        Integer[] drawOrder = new Integer[SEGMENTS];
        double[][] seg = new double[SEGMENTS][];
        for (int i = 0; i < SEGMENTS; i++) {
            double t = i / (double) (SEGMENTS - 1);
            double a = t * Math.PI * 4 + Math.PI * 0.5;
            seg[i] = new double[]{cx + Math.cos(a) * (70 - 30 * t) * zoom, base - t * 36 * zoom + Math.sin(a) * (13 - 4 * t) * zoom,
                                  Math.sin(a) + t * 0.9, t, Math.sin(a)};
            drawOrder[i] = i;
        }
        Arrays.sort(drawOrder, (p1, p2) -> Double.compare(seg[p1][2], seg[p2][2]));
        for (Integer i : drawOrder) {
            int size = seg[i][3] > 0.55 ? 16 : 20;
            BufferedImage s = segmentImage(seg[i][4] < -0.15, i % 4 == 0, false);
            g.drawImage(s, (int) Math.round(seg[i][0] - size / 2.0), (int) Math.round(seg[i][1] - size / 2.0), size, size, null);
        }
        double nx = cx + 7;
        double ny = base - 36 * zoom - 2;
        double hx = cx + 42;
        double hy = 20;
        for (int k = 0; k < 12; k++) {
            double t = k / 12.0;
            double u = 1 - t;
            double px = u * u * nx + 2 * u * t * (nx + 2) + t * t * hx;
            double py = u * u * ny + 2 * u * t * (hy - 12) + t * t * hy;
            int size = t < 0.5 ? 16 : 12;
            g.drawImage(segmentImage(false, k % 3 == 0, false), (int) Math.round(px - size / 2.0), (int) Math.round(py - size / 2.0), size, size, null);
        }
        BufferedImage hd = head[1];
        g.drawImage(hd, (int) Math.round(hx - hd.getWidth()), (int) Math.round(hy - hd.getHeight()), hd.getWidth() * 2, hd.getHeight() * 2, null);
        g.dispose();
        return img;
    }

    @Override
    void draw(Graphics2D g0, int camX, int tickNow) {

        int ground = Terrain.ARENA_FLOOR;
        boolean flash = coilFlash > 0 && tick % 4 < 2;
        boolean headFlashing = headFlash > 0 && tick % 4 < 2;
        Graphics2D g = (Graphics2D) g0.create();
        g.clipRect(0, -400, GamePanel.SCREEN_WIDTH, ground + 400 + 2);

        double sunk = sunk();
        double cx = centerX();
        double baseY = ground - 18 + sunk;

        // The coil: a spiral of segments, the far side first (darker), then the near side
        double[][] seg = new double[SEGMENTS][];
        for (int i = 0; i < SEGMENTS; i++) {
            double t = i / (double) (SEGMENTS - 1);
            double a = phase * 6 + t * Math.PI * 4 + Math.PI * 0.5;
            double breathe = Math.sin(tick * 0.05 + t * 3) * 2;
            double rx = 70 - 30 * t + breathe;
            double ry = 13 - 4 * t;
            double sx = cx + Math.cos(a) * rx;
            double sy = baseY - t * 36 + Math.sin(a) * ry;
            seg[i] = new double[]{sx, sy, Math.sin(a) + t * 0.9, t};
        }
        Integer[] drawOrder = new Integer[SEGMENTS];
        for (int i = 0; i < SEGMENTS; i++) {
            drawOrder[i] = i;
        }
        Arrays.sort(drawOrder, (p1, p2) -> Double.compare(seg[p1][2], seg[p2][2]));

        int dir = dir();
        drawAura(g, camX, (int) Math.round(x) - 6, (int) Math.round(y + sunk) - 30, w + 12, h + 30);

        // Its tail sweeping out along the ground, behind everything else
        if (tailLength > 0) {
            double from = tailDir > 0 ? x + w - 16 : x + 16;
            int n = (int) Math.max(2, tailLength / 11);
            for (int k = 0; k <= n; k++) {
                double f = k / (double) n;
                double tx = from + tailDir * tailLength * f;
                double ty = ground - 14 + Math.sin(tick * 0.5 + k) * 1.5;
                int sc = f > 0.7 ? 2 : 3;
                drawSprite(g, segmentImage(false, k % 3 == 1, false), sc, camX, tx, ty + 5 * sc, 1f);
            }
            double tip = from + tailDir * tailLength;
            int tipX = (int) Math.round(tip) - camX;
            g.setColor(fin);
            g.fillRect(tipX + (tailDir > 0 ? 6 : -18), ground - 20, 12, 4);
            g.fillRect(tipX + (tailDir > 0 ? 14 : -22), ground - 24, 8, 4);
            g.setColor(UI.mix(fin, Color.WHITE, 0.5));
            g.fillRect(tipX + (tailDir > 0 ? 18 : -22), ground - 26, 4, 2);
        }

        // About to sweep: the tip of its tail slides out past the coil on that side and rattles
        if (state == WINDUP && current == Attack.TAIL) {
            double base = cx + tailDir * 92;
            for (int k = 0; k < 3; k++) {
                double bob = Math.sin(tick * 0.9 + k * 1.3) * (1 + k);
                drawSprite(g, segmentImage(false, k == 1, false), k == 2 ? 2 : 3, camX,
                           base + tailDir * k * 14, ground - 2 + bob, 1f);
            }
            int tipX = (int) Math.round(base + tailDir * 40) - camX;
            int shake = (tick % 4 < 2) ? -3 : 3;
            int top = ground - 30 + shake;
            g.setColor(UI.mix(fin, new Color(8, 6, 16), 0.82));
            g.fillRect(tipX - 6, top - 2, 12, 22);
            g.setColor(fin);
            g.fillRect(tipX - 4, top, 8, 18);
            g.setColor(UI.mix(fin, Color.WHITE, 0.55));
            g.fillRect(tipX - 4, top, 8, 4);
            g.fillRect(tipX - 4, top + 8, 8, 2);
            // Dust kicked up where it scrapes the ground
            g.setColor(UI.alpha(UI.mix(planet.surface(), Color.WHITE, 0.3), 170));
            for (int k = 0; k < 3; k++) {
                int puffX = tipX + tailDir * (8 + k * 7) + ((tick / 3 + k) % 3) * 2;
                g.fillRect(puffX, ground - 6 - ((tick + k * 5) % 9), 4, 4);
            }
        }

        for (Integer i : drawOrder) {
            boolean back = Math.sin(phase * 6 + seg[i][3] * Math.PI * 4 + Math.PI * 0.5) < -0.15;
            BufferedImage img = segmentImage(back, i % 4 == 0, false);
            int sc = seg[i][3] > 0.55 ? 4 : 5;
            double foot = seg[i][1] + img.getHeight() * sc / 2.0;
            drawSprite(g, img, sc, camX, seg[i][0], foot, 1f);
            if (flash) {
                drawSprite(g, segmentImage(back, i % 4 == 0, true), sc, camX, seg[i][0], foot, 0.5f);   // a soft flash when hit
            }
        }

        // The neck: from the top of the coil up to its head, in a curve
        double nx = neckX();
        double ny = neckY();
        double ctrlX = nx + dir * 6;
        double ctrlY = Math.min(ny, headY) - 30;
        double len = Math.hypot(headX - nx, headY - ny);
        int n = (int) Math.max(8, len / 9);
        for (int k = 0; k < n; k++) {
            double t = k / (double) n;
            double u = 1 - t;
            double px = u * u * nx + 2 * u * t * ctrlX + t * t * headX;
            double py = u * u * ny + 2 * u * t * ctrlY + t * t * headY;
            int sc = t < 0.5 ? 4 : 3;
            drawSprite(g, segmentImage(false, k % 3 == 0, false), sc, camX, px, py + 5 * sc, 1f);
        }

        // Its head: mouth open to strike and breathe, and to roar while winding up
        boolean open = state == WINDUP || (state == ATTACK && current != Attack.TAIL && current != Attack.SLITHER)
                     || headDown || !entered;
        BufferedImage hd = head[open ? 1 : 0];
        int hw = hd.getWidth() * HEAD_SCALE;
        int hh = hd.getHeight() * HEAD_SCALE;
        if (state == WINDUP && current == Attack.SPINES) {
            // Its fins flare: a glow round its head
            int pulse = 90 + (int) (70 * Math.sin(tick * 0.6));
            g.setColor(UI.alpha(fin, pulse));
            UI.pixelOval(g, (int) Math.round(headX) - camX - hw / 2 - 10, (int) Math.round(headY) - hh / 2 - 10, hw + 20, hh + 20, true);
        }
        drawSprite(g, hd, HEAD_SCALE, camX, headX, headY + hh / 2.0, 1f);
        if (headFlashing) {
            drawSprite(g, head[(open ? 1 : 0) + 2], HEAD_SCALE, camX, headX, headY + hh / 2.0, 0.55f);
        }
        if (headDown && tick % 30 < 15) {
            // Stars over its stunned head
            g.setColor(UI.GOLD);
            int sx = (int) Math.round(headX) - camX;
            int sy = (int) Math.round(headY) - hh / 2 - 10;
            g.fillRect(sx - 14, sy, 4, 4);
            g.fillRect(sx + 2, sy - 6, 4, 4);
            g.fillRect(sx + 16, sy, 4, 4);
        }
        g.dispose();

        // Earth broken open round its coil while it rises
        if (!entered) {
            g0.setColor(UI.mix(planet.surface(), Color.BLACK, 0.3));
            int left = (int) Math.round(x) - camX;
            g0.fillRect(left - 10, ground - 4, w + 20, 6);
        }
    }
}
