package starlightrescue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * A creature living on a planet (Expedition mode). Each planet has three or four kinds
 * (see Planet.roster), and their looks are made from the planet's seed (see
 * CreatureArt), so the same kind of creature looks different on every world.
 *
 *   CRAWLER - walks the ground and comes at you when it sees you
 *   HOPPER  - leaps at you in big arcs
 *   SPITTER - a rooted plant that lobs blobs of goo over the hills
 *   FLYER   - hovers in the sky and swoops down at you
 *   BRUTE   - big and slow, takes a lot of shots, and fires energy bolts
 *   SWARMER - tiny and fast, comes in packs
 *
 * Five more are drawn by hand (see CritterArt), each with a move of its own:
 *
 *   SCUTTLER - a crab: it raises its claws to guard, and shots from the front
 *              bounce off. Hit it from above or behind, or when it snaps at you
 *   SAUCER   - floats high up, drifts over you, then fires a beam straight down
 *              (a ring on the ground shows where: step out of it)
 *   GAZER    - one great eye: it stares you down (a line shows where it aims),
 *              holds still for a moment, then fires a laser along the line
 *   WEAVER   - a spider that keeps its distance and spits web: it slows you down
 *              and leaves sticky patches on the ground (dash to break free)
 *   SPLITTER - a bouncing blob that splits into two quick halves when shot down
 *
 * Four more never roam a planet on their own:
 *
 *   NEST      - a mound that hatches swarmers while you are near (worlds with nests)
 *   EGG       - laid by a Brood Mother: shoot it before it hatches into swarmers
 *   DECOY     - a Shade Stalker's shadow copy: it rushes at you, then fades away
 *   SPLITLING - one half of a Splitter
 *
 * Creatures are tougher and hit harder on more dangerous planets. On some worlds a
 * few are elite: glowing, twice as tough, and they hit harder (see makeElite).
 */
final class Critter extends GroundUnit {

    enum Kind {
        //        shape                       grid w, h  health  touch damage
        CRAWLER (CreatureArt.Shape.WALKER,  10, 7,   30,     12),
        HOPPER  (CreatureArt.Shape.HOPPER,   9, 7,   24,     12),
        SPITTER (CreatureArt.Shape.PLANT,    9, 10,  40,      8),
        FLYER   (CreatureArt.Shape.FLYER,   11, 6,   20,     10),
        BRUTE   (CreatureArt.Shape.BRUTE,   13, 11,  90,     20),
        SWARMER (CreatureArt.Shape.SWARM,    6, 4,    8,      6),
        SCUTTLER(null,                      13, 9,   46,     14, true),
        SAUCER  (null,                      15, 10,  30,     10, true),
        GAZER   (null,                      11, 11,  34,     10, true),
        WEAVER  (null,                      15, 7,   32,     10, true),
        SPLITTER(null,                      11, 8,   44,     12, true),
        NEST    (null,                      12, 8,   70,      0),
        EGG     (null,                       6, 7,   22,      0),
        DECOY   (null,                      22, 11,  12,     12),
        SPLITLING(null,                      7, 6,   14,      8);

        final CreatureArt.Shape shape;
        final int gridW;
        final int gridH;
        final int health;
        final int touch;
        final boolean handDrawnWild;    // drawn by hand (see CritterArt), and lives wild

        Kind(CreatureArt.Shape shape, int gridW, int gridH, int health, int touch) {
            this(shape, gridW, gridH, health, touch, false);
        }

        Kind(CreatureArt.Shape shape, int gridW, int gridH, int health, int touch, boolean handDrawnWild) {
            this.shape = shape;
            this.gridW = gridW;
            this.gridH = gridH;
            this.health = health;
            this.touch = touch;
            this.handDrawnWild = handDrawnWild;
        }

        int width()  { return gridW * SCALE; }
        int height() { return (gridH + 1) * SCALE; }

        /** It lives wild on planets (the others are made by nests and monsters). */
        boolean wild() {
            return shape != null || handDrawnWild;
        }

        /** Its pictures come from CritterArt. */
        boolean handDrawn() {
            return handDrawnWild || this == SPLITLING;
        }

        /** It flies (so it never falls into a pool). */
        boolean flies() {
            return this == FLYER || this == SAUCER;
        }
    }

    static final int SCALE = 4;
    private static final Map<String, BufferedImage[]> ART = new HashMap<>();

    final Kind kind;
    int touchDamage;
    boolean elite;                  // glowing, twice as tough, and it hits harder
    boolean expired;                // gone without being shot (hatched, or faded away): no kill, no drop
    private final BufferedImage[] frames;
    private final Planet world;     // the world it lives on (its warnings take the world's colours)
    private final Random random;
    private final double speed;
    private int dir;
    private int cooldown;
    private int tick;
    private double hoverY;          // a flyer's cruising height
    private int swoop;              // a flyer diving at you (ticks left)
    private int age;
    private boolean guard;          // a Scuttler with its claws up: shots from the front bounce off
    private int snap;               // a Scuttler lunging at you (ticks left)
    private int glint;              // a shot just bounced off its claws
    private int charge;             // a Saucer charging its beam (ticks left)
    private int beam;               // a Saucer firing its beam (ticks left)
    private int sink;               // a Saucer drifting low after firing (ticks left)
    private int stare;              // a Gazer staring you down (ticks left)
    private double aimX;            // where a Gazer aims
    private double aimY;
    private int scurry;             // a Weaver's dash and pause
    private int rear;               // a Weaver rearing up to spit (ticks left)
    private double groundBelow;     // the ground under it (a Saucer's beam lands there)

    // So it never gets stuck (see unstick): after turning back from a pool or a drop it keeps
    // going that way for a while instead of turning straight back toward you
    private int chaseLock;          // ticks before it may turn toward you again
    private int edgeWait;           // a Scuttler waiting at a pool's edge
    private double stuckX;          // where it was at the last check
    private int stuckTries;         // checks in a row it had not moved
    private double travelled;       // how far it has walked since the last check (back and forth counts)
    private double lastX;

    Critter(Kind kind, Planet planet, double x, long seed) {

        super(x, 0, kind.width(), kind.height(), scaled(kind.health, planet.danger));
        this.kind = kind;
        this.touchDamage = (int) Math.round(kind.touch * (1 + 0.12 * (planet.danger - 1)));
        this.random = new Random(seed);
        this.frames = art(planet, kind);
        this.world = planet;
        this.speed = (kind == Kind.SWARMER ? 2.4 : kind == Kind.BRUTE ? 0.7 : kind == Kind.SAUCER ? 1.6 : 1.2)
                   + random.nextDouble() * 0.4;
        this.dir = random.nextBoolean() ? 1 : -1;
        this.cooldown = 40 + random.nextInt(60);
        this.tick = random.nextInt(100);
    }

    private static int scaled(int health, int danger) {
        return (int) Math.max(1, Math.round(health * (1 + 0.25 * (danger - 1)) * GamePanel.EASE_TOUGHNESS));
    }

    /** The creature's two frames (and the same two flashing white), made from the planet's seed and coloured by its biome. */
    private static BufferedImage[] art(Planet planet, Kind kind) {
        String key = planet.seed + "/" + kind;
        if (ART.size() > 120) {
            ART.clear();
        }
        if (kind == Kind.DECOY) {
            return ART.computeIfAbsent(key, k -> MonsterArt.stalkerShadow(planet));
        }
        if (kind.handDrawn()) {
            return CritterArt.frames(planet, kind);
        }
        if (!kind.wild()) {
            return ART.computeIfAbsent(key, k -> {
                String[][] grids = (kind == Kind.NEST) ? NEST_ART : EGG_ART;
                Color body = Biome.turn(planet.creature(), 0.35);
                Color glow = planet.hazard();
                BufferedImage a = MonsterArt.paint(grids[0], body, glow);
                BufferedImage b = MonsterArt.paint(grids[1], body, glow);
                return new BufferedImage[]{a, b, white(a), white(b)};
            });
        }
        return ART.computeIfAbsent(key, k -> {
            Color body = Biome.turn(planet.creature(), (kind.ordinal() - 2) * 0.07);
            BufferedImage[] two = CreatureArt.generate(planet.seed * 31 + kind.ordinal() * 7919L, kind.gridW, kind.gridH, body, kind.shape);
            return new BufferedImage[]{two[0], two[1], white(two[0]), white(two[1])};
        });
    }

    // A nest: a lumpy mound with glowing holes; the second frame, the holes pulse
    private static final String[][] NEST_ART = {
        {
            "....kkkk....",
            "..kkbbbbkk..",
            ".kbbgbblbbk.",
            ".kbbbbbbgbk.",
            "kbglbbbbbbbk",
            "kbbbbgbblbbk",
            "kdbbbbbbbbdk",
            "kddddddddddk",
        },
        {
            "....kkkk....",
            "..kkbbbbkk..",
            ".kbbhbblbbk.",
            ".kbbbbbbhbk.",
            "kbhlbbbbbbbk",
            "kbbbbhbblbbk",
            "kdbbbbbbbbdk",
            "kddddddddddk",
        }
    };

    // An egg: speckled, with a glowing heart; the second frame, it twitches
    private static final String[][] EGG_ART = {
        {
            "..kk..",
            ".kllk.",
            "kblbbk",
            "kbbgbk",
            "kbgbbk",
            "kbbbdk",
            ".kddk.",
        },
        {
            "..kk..",
            ".kllk.",
            "kblbbk",
            "kbbhbk",
            "kbhbbk",
            "kbbbdk",
            ".kddk.",
        }
    };

    /** Makes it elite: twice as tough, and it hits harder. */
    void makeElite() {
        elite = true;
        maxHealth *= 2;
        health = maxHealth;
        touchDamage = (int) Math.round(touchDamage * 1.4);
    }

    /** The same picture, every pixel white (for the flash when it is hit). */
    static BufferedImage white(BufferedImage img) {
        BufferedImage out = new BufferedImage(img.getWidth(), img.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                int a = img.getRGB(x, y) >>> 24;
                if (a > 0) {
                    out.setRGB(x, y, (a << 24) | 0xFFFFFF);
                }
            }
        }
        return out;
    }

    /** Puts it on the ground (or, for a flyer, in the sky above it). */
    void settle(Terrain t) {
        y = t.topAt(centerX()) - h;
        hoverY = y - 120 - random.nextInt(60);
        if (kind == Kind.SAUCER) {
            hoverY = y - 130 - random.nextInt(36);
        }
        if (kind.flies()) {
            y = hoverY;
        }
        groundBelow = t.topAt(centerX());
    }

    /** Thrown out at this speed from where its bottom is at footY (a Splitter's halves fly apart). */
    void fling(double footY, double speedX, double speedY) {
        y = footY - h;
        vx = speedX;
        vy = speedY;
        dir = speedX >= 0 ? 1 : -1;
        cooldown = 20;
    }

    /** Does this shot bounce off it? (A guarding Scuttler's claws stop shots from the front, but not from above.) */
    boolean deflects(PlanetShot s) {
        if (kind != Kind.SCUTTLER || !guard || snap > 0) {
            return false;
        }
        boolean fromFront = facingRight ? s.vx < 0 : s.vx > 0;
        boolean steep = Math.abs(s.vy) > Math.abs(s.vx) * 1.2;
        return fromFront && !steep;
    }

    /** A shot has just bounced off its claws. */
    void deflected() {
        glint = 8;
    }

    @Override
    void update(PlanetLevel level) {

        Terrain t = level.terrain;
        Explorer p = level.explorer;
        tick++;
        if (hurtFlash > 0) {
            hurtFlash--;
        }
        if (cooldown > 0) {
            cooldown--;
        }

        age++;
        if (chaseLock > 0) {
            chaseLock--;
        }
        double dx = p.centerX() - centerX();
        double dist = Math.abs(dx);
        boolean sees = dist < 440 && Math.abs(p.centerY() - centerY()) < 220;

        switch (kind) {

            case NEST: {
                vx = 0;
                moveOn(t);
                // While you are near, it hatches a swarmer every few seconds (but only a few at once)
                if (cooldown == 0 && dist < 520) {
                    int near = 0;
                    for (Critter c : level.critters) {
                        if (c.kind == Kind.SWARMER && Math.abs(c.centerX() - centerX()) < 400) {
                            near++;
                        }
                    }
                    if (near < 5) {
                        level.spawnCritter(Kind.SWARMER, centerX());
                        level.puff(centerX(), y + 8, level.planet.hazard(), 8);
                    }
                    cooldown = 170 + random.nextInt(70);
                }
                break;
            }

            case EGG: {
                vx = 0;
                moveOn(t);
                if (age >= 200) {
                    // It hatches
                    for (int k = 0; k < 2; k++) {
                        level.spawnCritter(Kind.SWARMER, centerX() + (k == 0 ? -10 : 10));
                    }
                    level.puff(centerX(), centerY(), level.planet.creature(), 12);
                    expired = true;
                }
                break;
            }

            case DECOY: {
                // It rushes straight at you, hopping over anything in the way, then fades
                dir = dx > 0 ? 1 : -1;
                vx = dir * 3.4;
                moveOn(t);
                if ((hitWall || poolAhead(t, centerX() + dir * (w / 2.0 + 6))) && onGround) {
                    vy = -8;
                }
                facingRight = dir > 0;
                if (age > 330) {
                    level.puff(centerX(), centerY(), new Color(40, 20, 70), 10);
                    expired = true;
                }
                break;
            }

            case CRAWLER:
            case BRUTE:
            case SWARMER: {
                double reach = (kind == Kind.BRUTE) ? 480 : 420;
                if (dist < reach && dist > 10 && sees && chaseLock == 0) {
                    dir = dx > 0 ? 1 : -1;              // (right on top of you, it doesn't twitch round every tick)
                }
                vx = dir * speed;
                double ahead = centerX() + dir * (w / 2.0 + 6);
                double fall = dropAhead(t, ahead);
                // It steps off a ledge after you if you are below, but not off a cliff
                boolean followDown = sees && p.centerY() > y + h + 10 && fall < 260;
                boolean drop = fall > 40 && !followDown;
                if (onGround && (poolAhead(t, ahead) || drop)) {      // (in the air, everything below looks like a drop)
                    if (kind == Kind.SWARMER && onGround && sees) {
                        vy = -7.5;                          // swarmers hop over
                    } else {
                        turnBack();
                        vx = dir * speed;
                    }
                }
                moveOn(t);
                if (hitWall) {
                    if (kind == Kind.SWARMER && onGround) {
                        vy = -7.5;
                    } else {
                        turnBack();
                    }
                }
                if (kind == Kind.BRUTE && sees && cooldown == 0 && (dx > 0) == (dir > 0)) {
                    level.shots.add(new PlanetShot(PlanetShot.Kind.SPIT, false, centerX() + dir * w / 2.0, y + h * 0.4,
                        dir * 5.0, 0, (int) Math.round(touchDamage * 0.8), Biome.turn(level.planet.hazard(), 0.5)));
                    cooldown = 110 + random.nextInt(40);
                    level.sound(SoundManager.Sfx.CHARGE);
                }
                facingRight = dir > 0;
                break;
            }

            case HOPPER: {
                if (onGround) {
                    vx *= 0.7;
                    if (cooldown == 0 && sees) {
                        vy = -8.2;
                        vx = Math.signum(dx) * (2.2 + random.nextDouble() * 1.4);
                        cooldown = 55 + random.nextInt(30);
                    }
                }
                moveOn(t);
                facingRight = dx > 0;
                break;
            }

            case SPITTER: {
                vx = 0;
                moveOn(t);
                if (cooldown == 0 && dist < 500 && dist > 40) {
                    // A lob that lands where you stand
                    double ticks = Math.max(30, Math.min(70, dist / 5));
                    double vxShot = dx / ticks;
                    double vyShot = ((p.centerY() - (y + 6)) - 0.5 * 0.28 * ticks * ticks) / ticks;
                    level.shots.add(new PlanetShot(PlanetShot.Kind.GLOB, false, centerX(), y + 6,
                        vxShot, vyShot, touchDamage + 6, level.planet.hazard()));
                    cooldown = 95 + random.nextInt(40);
                }
                facingRight = dx > 0;
                break;
            }

            case SCUTTLER: {
                // It sidles at you with its claws up, and snaps forward when you come close
                if (glint > 0) {
                    glint--;
                }
                if (snap > 0) {
                    snap--;
                    guard = false;
                    vx = dir * 6.4;
                    moveOn(t);
                    if (hitWall || poolAhead(t, centerX() + dir * (w / 2.0 + 6))) {
                        snap = 0;
                    }
                    if (snap == 0) {
                        cooldown = 70 + random.nextInt(40);
                    }
                    break;
                }
                if (sees && chaseLock == 0) {
                    dir = dx > 0 ? 1 : -1;
                }
                // It holds its guard most of the time, but has to lower it every few seconds
                guard = sees && dist < 340 && (age % 170) < 125;
                double pace = guard ? speed * 0.45 : speed;
                vx = dir * pace;
                double ahead = centerX() + dir * (w / 2.0 + 6);
                if (poolAhead(t, ahead) || dropAhead(t, ahead) > 40) {
                    vx = 0;
                    // It waits at the edge for a moment, then gives up and goes another way
                    if (!sees || ++edgeWait > 100) {
                        turnBack();
                        edgeWait = 0;
                    }
                } else {
                    edgeWait = 0;
                }
                moveOn(t);
                if (hitWall) {
                    turnBack();
                }
                if (cooldown == 0 && sees && dist < 140 && onGround) {
                    snap = 16;                              // claws open, it lunges
                    vy = -3.5;
                    level.sound(SoundManager.Sfx.BOOST);
                }
                facingRight = dir > 0;
                break;
            }

            case SAUCER: {
                // It floats high, drifts over you, stops, and fires a beam straight down
                groundBelow = t.topAt(centerX());
                if (beam > 0) {
                    beam--;
                    vx = 0;
                    vy = 0;
                    if (beam == 0) {
                        sink = 70;
                        cooldown = 150 + random.nextInt(60);
                    }
                } else if (charge > 0) {
                    charge--;
                    vx *= 0.8;
                    vy *= 0.8;
                    if (charge == 0) {
                        PlanetShot b = new PlanetShot(PlanetShot.Kind.COLUMN, false, centerX(), y + h - 6, 0, 0,
                                                      touchDamage + 4, level.planet.hazard());
                        b.groundShadowY = groundBelow;
                        level.shots.add(b);
                        level.sound(SoundManager.Sfx.LASER);
                        beam = 20;
                    }
                } else {
                    if (sink > 0) {
                        sink--;                             // low after firing: a chance to hit it
                    }
                    double targetY = hoverY + Math.sin(tick * 0.06) * 8 + (sink > 0 ? 70 : 0);
                    vy += (targetY - y) * 0.03;
                    vy *= 0.88;
                    if (dist < 480) {
                        vx += Math.signum(dx) * 0.09;
                    }
                    vx = Math.max(-speed, Math.min(speed, vx * 0.97));
                    if (cooldown == 0 && sink == 0 && sees && Math.abs(dx) < 24 && p.onGround) {
                        charge = 42;
                        level.sound(SoundManager.Sfx.CHARGE);
                    }
                }
                x = Math.max(t.leftLimit, Math.min(t.width - w, x + vx));
                y = Math.min(y + vy, t.topAt(centerX()) - h - 60);
                if (Math.abs(vx) > 0.2) {
                    facingRight = vx > 0;
                }
                break;
            }

            case GAZER: {
                // It stares you down (tracking you, then holding still), and fires a laser along its stare
                if (stare > 0) {
                    stare--;
                    vx = 0;
                    moveOn(t);
                    if (stare > 18) {
                        aimX = p.centerX();
                        aimY = p.centerY();
                    }
                    facingRight = aimX > centerX();
                    if (stare == 0) {
                        double ex = eyeX();
                        double ey = eyeY();
                        double len = Math.max(1, Math.hypot(aimX - ex, aimY - ey));
                        level.shots.add(new PlanetShot(PlanetShot.Kind.LASER, false, ex, ey,
                            (aimX - ex) / len * 12, (aimY - ey) / len * 12, touchDamage + 6, laserColour(level.planet)));
                        level.sound(SoundManager.Sfx.LASER);
                        cooldown = 120 + random.nextInt(50);
                    }
                    break;
                }
                // It keeps its distance: closer if you are far, back off if you are near
                int move = 0;
                if (sees) {
                    move = dist < 170 ? (dx > 0 ? -1 : 1) : (dist > 320 ? (dx > 0 ? 1 : -1) : 0);
                } else {
                    move = dir;
                }
                vx = move * speed * 0.6;
                double ahead = centerX() + Math.signum(vx) * (w / 2.0 + 6);
                if (move != 0 && (poolAhead(t, ahead) || dropAhead(t, ahead) > 40)) {
                    vx = 0;
                    dir = -dir;
                }
                moveOn(t);
                if (hitWall) {
                    dir = -dir;
                }
                facingRight = sees ? dx > 0 : dir > 0;
                if (cooldown == 0 && sees && dist < 430 && onGround) {
                    stare = 56;
                    aimX = p.centerX();
                    aimY = p.centerY();
                    level.sound(SoundManager.Sfx.CHARGE);
                }
                break;
            }

            case WEAVER: {
                // It scurries in short dashes, keeps its distance, and spits web at you
                if (rear > 0) {
                    rear--;
                }
                scurry = (scurry + 1) % 44;
                int move = 0;
                if (rear == 0 && scurry < 22) {
                    if (sees) {
                        move = dist < 210 ? (dx > 0 ? -1 : 1) : (dist > 330 ? (dx > 0 ? 1 : -1) : (scurry < 8 ? dir : 0));
                    } else {
                        move = dir;
                    }
                }
                if (onGround) {
                    vx = move * speed * 1.9;
                }
                double ahead = centerX() + Math.signum(vx) * (w / 2.0 + 6);
                if (move != 0 && (poolAhead(t, ahead) || dropAhead(t, ahead) > 40)) {
                    vx = 0;
                    dir = -dir;
                }
                moveOn(t);
                if (hitWall) {
                    if (onGround && sees) {
                        vy = -7;
                    } else {
                        dir = -dir;
                    }
                }
                facingRight = sees ? dx > 0 : dir > 0;
                if (rear == 6) {
                    // A glob of web, lobbed to land where you stand
                    double ticks = Math.max(30, Math.min(64, dist / 5.5));
                    double vxShot = dx / ticks;
                    double vyShot = ((p.centerY() - (y + 6)) - 0.5 * 0.28 * ticks * ticks) / ticks;
                    PlanetShot web = new PlanetShot(PlanetShot.Kind.GLOB, false, centerX(), y + h - 6,
                                                    vxShot, vyShot, Math.max(3, touchDamage / 3), CritterArt.silk(level.planet));
                    web.leavesWeb = true;
                    level.shots.add(web);
                    level.sound(SoundManager.Sfx.SHOOT);
                }
                if (cooldown == 0 && sees && dist < 470 && dist > 60 && onGround) {
                    rear = 22;
                    cooldown = 120 + random.nextInt(50);
                }
                break;
            }

            case SPLITTER:
            case SPLITLING: {
                // It bounces at you in squishy hops (the halves quicker and lower)
                boolean small = kind == Kind.SPLITLING;
                if (onGround) {
                    vx *= 0.6;
                    if (cooldown == 0 && (sees || small)) {
                        vy = small ? -6.6 : -7.4;
                        vx = Math.signum(dx == 0 ? 1 : dx) * (small ? 3.0 : 1.9 + random.nextDouble() * 0.6);
                        cooldown = small ? 26 + random.nextInt(14) : 44 + random.nextInt(24);
                    }
                }
                moveOn(t);
                facingRight = dx > 0;
                break;
            }

            case FLYER: {
                if (swoop > 0) {
                    swoop--;
                    if (swoop < 16) {
                        vy = Math.max(vy - 0.5, -4);        // climbing back up
                    }
                } else {
                    double targetY = hoverY + Math.sin(tick * 0.05) * 14;
                    vy += (targetY - y) * 0.02;
                    vy *= 0.9;
                    if (dist < 320) {
                        vx += Math.signum(dx) * 0.06;
                    }
                    if (cooldown == 0 && sees && dist < 340) {
                        double len = Math.max(1, Math.hypot(dx, p.centerY() - centerY()));
                        vx = dx / len * 4.2;
                        vy = (p.centerY() - centerY()) / len * 4.2;
                        swoop = 44;
                        cooldown = 110 + random.nextInt(50);
                    }
                }
                vx = Math.max(-4.5, Math.min(4.5, vx * 0.99));
                x = Math.max(t.leftLimit, Math.min(t.width - w, x + vx));
                y = Math.min(y + vy, t.topAt(centerX()) - h - 4);
                facingRight = vx > 0;
                break;
            }

            default:
                break;
        }

        // Fallen into a pool: it scrambles out toward the nearest bank, hurt
        if (!kind.flies() && t.inPool(bounds())) {
            int bank = t.safeSpot(x, w);
            dir = (bank + w / 2.0 > centerX()) ? 1 : -1;
            chaseLock = 60;
            vx = dir * Math.max(speed, 2.4);
            if (vy >= 0) {
                vy = -8.6;
            }
            health -= 2;
        }

        unstick(level);
    }

    /** Turns round, and keeps going this way for a while before it turns toward you again. */
    private void turnBack() {
        dir = -dir;
        chaseLock = 70 + random.nextInt(40);
    }

    /**
     * How far below its feet the footing is just ahead at x: the ground, or a ledge it can
     * walk onto. (The ground alone would make one standing on a ledge think every step is a cliff.)
     */
    private double dropAhead(Terrain t, double ahead) {
        return footing(t, ahead) - (y + h);
    }

    /** The height of the footing just ahead at x: a ledge it can walk onto, or else the ground. */
    private double footing(Terrain t, double ahead) {
        double feet = y + h;
        double top = t.topAt(ahead);
        for (Rectangle ledge : t.platforms) {
            if (ahead >= ledge.x && ahead < ledge.x + ledge.width && ledge.y >= feet - Terrain.STEP && ledge.y < top) {
                top = ledge.y;
            }
        }
        return top;
    }

    /**
     * True if its next step at x would be into a pool. A pool on the ground under the ledge
     * it is walking along doesn't count (it used to turn round on the spot over one, every tick).
     */
    private boolean poolAhead(Terrain t, double ahead) {
        return t.poolAt(ahead) && footing(t, ahead) >= t.topAt(ahead);
    }

    /** True for the kinds that should always be getting somewhere (the rest stand still on purpose). */
    private boolean walker() {
        switch (kind) {
            case CRAWLER:
            case BRUTE:
            case SWARMER:
            case DECOY:
                return true;
            case SCUTTLER:
                return snap == 0;
            default:
                return false;
        }
    }

    /**
     * Every two seconds a walker checks it has got somewhere. If it has not, it turns back
     * and hops; if it is still stuck after that, it burrows out to solid ground nearby.
     */
    private void unstick(PlanetLevel level) {

        travelled += Math.abs(x - lastX);
        lastX = x;
        if (age % 120 != 0) {
            return;
        }
        // Pacing a narrow ledge is not being stuck: it has to have hardly moved at all
        boolean moved = Math.abs(x - stuckX) >= 10 || travelled >= 40;
        travelled = 0;
        if (!walker() || moved) {
            stuckTries = 0;
            stuckX = x;
            return;
        }

        stuckTries++;
        Terrain t = level.terrain;
        if (stuckTries < 3) {
            turnBack();
            if (onGround) {
                vy = -8;
            }
        } else {
            level.puff(centerX(), y + h - 4, level.planet.creature(), 10);
            x = t.safeSpot(x + dir * 96, w);
            y = t.topAt(centerX()) - h;
            vx = 0;
            vy = 0;
            level.puff(centerX(), y + h - 4, level.planet.creature(), 10);
            stuckTries = 0;
        }
        stuckX = x;
    }

    /** Where a Gazer's eye is (its laser starts there). */
    private double eyeX() {
        return centerX() + (facingRight ? 2 : -2);
    }

    private double eyeY() {
        return y + 6 * SCALE;
    }

    /** A Gazer's laser: the planet's hazard colour, burning toward red. */
    private static Color laserColour(Planet planet) {
        return UI.mix(planet.hazard(), new Color(255, 60, 70), 0.35);
    }

    /** In its special pose (claws raised, charging, staring, rearing)? */
    private boolean specialPose() {
        switch (kind) {
            case SCUTTLER: return guard && snap == 0;
            case SAUCER:   return charge > 0 || beam > 0;
            case GAZER:    return stare > 0;
            case WEAVER:   return rear > 0;
            default:       return false;
        }
    }

    @Override
    void draw(Graphics2D g, int camX, int tickNow) {

        int speed = kind == Kind.FLYER ? 6 : (kind == Kind.NEST ? 18 : kind == Kind.SAUCER ? 14 : kind == Kind.WEAVER ? 5 : 10);
        int frame = (tick / speed) % 2;
        if (kind == Kind.EGG) {
            frame = (age > 130 && (age / 4) % 2 == 0) ? 1 : 0;     // it twitches when about to hatch
        }
        if (kind == Kind.SPLITTER || kind == Kind.SPLITLING) {
            frame = onGround ? 0 : 1;                               // squat on the ground, stretched in the air
        }
        if (kind == Kind.WEAVER && Math.abs(vx) < 0.2) {
            frame = 0;                                              // standing still between dashes
        }
        boolean special = kind.handDrawn() && specialPose();
        int base = special ? 4 : frame;
        int white = special ? 5 : frame + 2;
        drawWarnings(g, camX);
        BufferedImage img = frames[hurtFlash > 0 ? white : base];
        int sw = img.getWidth() * SCALE;
        int sh = img.getHeight() * SCALE;
        int sx = (int) Math.round(centerX()) - camX - sw / 2;
        int sy = (int) Math.round(y + h) - sh + SCALE;
        if (kind == Kind.EGG && frame == 1) {
            sx += (age / 2) % 2 == 0 ? -2 : 2;
        }

        Graphics2D d = (Graphics2D) g.create();
        d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);

        // An elite glows: a pulsing outline in the planet's hazard colour
        if (elite) {
            BufferedImage outline = frames[white];
            int pulse = 120 + (int) (80 * Math.sin(tick * 0.15));
            d.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER, pulse / 255f));
            BufferedImage tinted = tint(outline, Biome.turn(UI.GOLD, 0.0));
            for (int[] o : new int[][]{{-SCALE, 0}, {SCALE, 0}, {0, -SCALE}, {0, SCALE}}) {
                drawFlipped(d, tinted, sx + o[0], sy + o[1], sw, sh);
            }
            d.setComposite(java.awt.AlphaComposite.SrcOver);
        }
        if (kind == Kind.DECOY) {
            float fade = (float) Math.max(0.25, Math.min(0.8, (330 - age) / 60.0));
            d.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER, fade));
        }
        drawFlipped(d, img, sx, sy, sw, sh);
        d.dispose();
        drawExtras(g, camX, sx, sy, sw, sh);

        // An elite wears a little gold crown of light
        if (elite) {
            int cx = (int) Math.round(centerX()) - camX;
            g.setColor(UI.GOLD);
            g.fillRect(cx - 6, sy - 12, 12, 2);
            g.fillRect(cx - 6, sy - 16, 2, 4);
            g.fillRect(cx - 1, sy - 18, 2, 6);
            g.fillRect(cx + 4, sy - 16, 2, 4);
        }

        // A small health bar once it has been hurt
        if (health < maxHealth && health > 0) {
            int bw = Math.max(16, w);
            int bx = (int) Math.round(centerX()) - camX - bw / 2;
            int by = sy - 6;
            g.setColor(new Color(0, 0, 0, 160));
            g.fillRect(bx, by, bw, 4);
            g.setColor(UI.RED);
            g.fillRect(bx, by, (int) Math.round(bw * health / (double) maxHealth), 4);
        }
    }

    /** What shows a special move coming: a Gazer's line of sight, the ring under a Saucer. */
    private void drawWarnings(Graphics2D g, int camX) {

        if (kind == Kind.GAZER && stare > 0) {
            // A dotted line from its eye along where it will fire: it tracks you, then locks (and blinks)
            boolean locked = stare <= 18;
            Color c = laserColour(world);
            int alpha = locked ? ((tick % 4 < 2) ? 230 : 120) : 90 + (56 - stare) * 2;
            double ex = eyeX();
            double ey = eyeY();
            double len = Math.max(1, Math.hypot(aimX - ex, aimY - ey));
            double ux = (aimX - ex) / len;
            double uy = (aimY - ey) / len;
            g.setColor(UI.alpha(c, Math.min(230, alpha)));
            int dot = locked ? 6 : 4;
            for (int k = 14; k < 520; k += 12) {
                int px = (int) Math.round(ex + ux * k) - camX;
                int py = (int) Math.round(ey + uy * k);
                if (py > 600 || py < -20) {
                    break;
                }
                g.fillRect(px - dot / 2, py - dot / 2, dot, dot);
            }
        }

        if (kind == Kind.SAUCER && charge > 0) {
            // A flickering column down to the ground, and a ring there that tightens
            int cx = (int) Math.round(centerX()) - camX;
            Color c = world.hazard();
            double f = 1 - charge / 42.0;
            int alpha = (tick % 6 < 3) ? 70 + (int) (f * 120) : 40 + (int) (f * 80);
            g.setColor(UI.alpha(c, alpha));
            for (int yy = (int) Math.round(y + h); yy < groundBelow - 8; yy += 14) {
                g.fillRect(cx - 9, yy, 2, 8);
                g.fillRect(cx + 7, yy, 2, 8);
            }
            int half = (int) Math.round(34 - f * 18) / 2 * 2;
            int gy = (int) Math.round(groundBelow);
            g.setColor(UI.alpha(c, Math.min(230, alpha + 40)));
            g.fillRect(cx - half, gy - 2, half * 2, 2);
            g.fillRect(cx - half, gy - 6, 4, 4);
            g.fillRect(cx + half - 4, gy - 6, 4, 4);
        }
    }

    /** Touches on top of its picture: glints off a Scuttler's claws, a Saucer's glow while it charges. */
    private void drawExtras(Graphics2D g, int camX, int sx, int sy, int sw, int sh) {

        if (kind == Kind.SCUTTLER && (glint > 0 || (guard && snap == 0 && tick % 50 < 4))) {
            // A bright glint where a shot bounced off (or now and then, on its raised claws)
            int gx = sx + sw / 2 + (facingRight ? 10 : -14);
            g.setColor(UI.alpha(Color.WHITE, glint > 0 ? 240 : 170));
            g.fillRect(gx, sy + 4, 4, 12);
            g.fillRect(gx - 4, sy + 8, 12, 4);
        }
        if (kind == Kind.SAUCER && (charge > 0 || beam > 0)) {
            int alpha = beam > 0 ? 150 : 60 + (42 - charge) * 3;
            g.setColor(UI.alpha(world.hazard(), Math.min(200, alpha)));
            g.fillRect(sx + sw / 2 - 16, sy + sh - 10, 32, 6);
        }
    }

    private void drawFlipped(Graphics2D d, BufferedImage img, int sx, int sy, int sw, int sh) {
        if (facingRight) {
            d.drawImage(img, sx, sy, sw, sh, null);
        } else {
            d.drawImage(img, sx + sw, sy, -sw, sh, null);
        }
    }

    private static final Map<String, BufferedImage> TINTS = new HashMap<>();

    /** A white picture recoloured (kept, so each frame only copies it). */
    private static BufferedImage tint(BufferedImage white, Color c) {
        if (TINTS.size() > 200) {
            TINTS.clear();
        }
        String key = System.identityHashCode(white) + "/" + c.getRGB();
        return TINTS.computeIfAbsent(key, k -> {
            BufferedImage out = new BufferedImage(white.getWidth(), white.getHeight(), BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < white.getHeight(); y++) {
                for (int x = 0; x < white.getWidth(); x++) {
                    int a = white.getRGB(x, y) >>> 24;
                    if (a > 0) {
                        out.setRGB(x, y, (a << 24) | (c.getRGB() & 0xFFFFFF));
                    }
                }
            }
            return out;
        });
    }
}
