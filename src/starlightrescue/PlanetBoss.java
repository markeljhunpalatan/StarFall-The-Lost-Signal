package starlightrescue;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.Random;

/**
 * The giant that guards a planet's arena (Expedition mode). There are nine kinds, each
 * with its own way of fighting, its own toughness and its own power:
 *
 *   BEHEMOTH         - a different beast on every world (see Behemoth)
 *   BROOD_MOTHER     - very tough; lays eggs that hatch swarmers, spits acid (BroodMother)
 *   STORM_RAY        - flies over the arena: lightning, wind and swoops (StormRay)
 *   SAND_WYRM        - burrows where shots can't reach, bursts out under you (SandWyrm)
 *   CRYSTAL_COLOSSUS - crystal armour soaks up shots; break it to stun it (CrystalColossus)
 *   SHADE_STALKER    - fragile but deadly: blinks, lunges, sends shadow copies (ShadeStalker)
 *   COIL_SERPENT     - coiled on the arena floor: its head strikes and breathes, its tail
 *                      sweeps the ground, and only its head takes full damage (CoilSerpent)
 *   BONE_DRAKE       - a winged dragon: breath, wing gusts, and dives from the sky (BoneDrake)
 *   MIMIC            - a shapeshifter wearing her face, once in an expedition: it copies your
 *                      blaster and your dash, and sends copies of her at you (Mimic)
 *
 * This class holds what they all share: health and how hard they hit (from the planet's
 * danger, the blaster's upgrades and their kind), being enraged below 40% health,
 * dropping into the arena, and the questions the level asks them: can shots hurt it
 * now (vulnerable), does it touch you, is there a warning line to draw. Each kind fills
 * in how it fights (act) and how it looks (draw).
 */
abstract class PlanetBoss extends GroundUnit {

    enum Type {
        //                 name                 what it does                                                        toughness  power
        BEHEMOTH         ("Behemoth",         "A giant beast: it stomps, spits, charges and calls its pack",            1.00, 1.00),
        BROOD_MOTHER     ("Brood Mother",     "Lays eggs that hatch swarmers, and spits acid that burns the ground",     1.45, 0.80),
        STORM_RAY        ("Storm Ray",        "Flies over the arena: lightning strikes, gusts of wind and dives",        0.85, 1.10),
        SAND_WYRM        ("Sand Wyrm",        "Burrows where shots can't reach it, and bursts out beneath you",          1.10, 1.15),
        CRYSTAL_COLOSSUS ("Crystal Colossus", "Crystal armour soaks up shots: break it, then strike while it's stunned", 1.00, 1.30),
        SHADE_STALKER    ("Shade Stalker",    "Fragile but deadly: it blinks about, lunges, and sends shadow copies",     0.75, 1.35),
        COIL_SERPENT     ("Coil Serpent",     "Coiled on the floor: it strikes, breathes and sweeps its tail. Aim for its head", 1.20, 1.15),
        BONE_DRAKE       ("Bone Drake",       "A winged dragon: it breathes, buffets you with its wings and dives from the sky", 1.25, 1.25),
        MIMIC            ("Mimic",            "It wears her face: it copies your blaster and your dash, and sends copies of her at you", 0.95, 1.10);

        final String title;
        final String about;
        final double toughness;     // its health, times a behemoth's
        final double power;         // how hard it hits, times a behemoth's

        Type(String title, String about, double toughness, double power) {
            this.title = title;
            this.about = about;
            this.toughness = toughness;
            this.power = power;
        }

        /** Its health and power as 1 - 5 pips, for the orbit scan. */
        int healthPips() {
            return (int) Math.max(1, Math.min(5, Math.round((toughness - 0.55) * 5.5)));
        }

        int powerPips() {
            return (int) Math.max(1, Math.min(5, Math.round((power - 0.6) * 5.5)));
        }
    }

    /** The guardian of a planet, of the planet's kind. */
    static PlanetBoss create(Planet planet, double x, int blasterTotal) {
        switch (planet.monsterType) {
            case BROOD_MOTHER:     return new BroodMother(planet, x, blasterTotal);
            case STORM_RAY:        return new StormRay(planet, x, blasterTotal);
            case SAND_WYRM:        return new SandWyrm(planet, x, blasterTotal);
            case CRYSTAL_COLOSSUS: return new CrystalColossus(planet, x, blasterTotal);
            case SHADE_STALKER:    return new ShadeStalker(planet, x, blasterTotal);
            case COIL_SERPENT:     return new CoilSerpent(planet, x, blasterTotal);
            case BONE_DRAKE:       return new BoneDrake(planet, x, blasterTotal);
            case MIMIC:            return new Mimic(planet, x, blasterTotal);
            default:               return new Behemoth(planet, x, blasterTotal);
        }
    }

    /** Health grows with the planet's danger, and with the blaster's upgrades so the fight stays a fight. */
    static int healthFor(Planet planet, int blasterTotal, Type type) {
        return (int) Math.round((420 + 150 * planet.danger) * (1 + 0.15 * (blasterTotal - 4)) * type.toughness * GamePanel.EASE_BOSS_HEALTH);
    }

    // The usual rhythm of a fight: move, wind up (glowing, so you can see it coming), attack, rest
    protected static final int MOVE = 0;
    protected static final int WINDUP = 1;
    protected static final int ATTACK = 2;
    protected static final int REST = 3;

    final Type type;
    final String name;
    final int touchDamage;
    protected final Planet planet;
    protected final Random random;
    protected final Color glow;
    protected int tick;
    protected boolean entered;          // it has arrived in the arena
    protected int state = REST;
    protected int timer = 50;
    protected int step;

    protected PlanetBoss(Type type, Planet planet, double x, double y, int w, int h, int blasterTotal) {
        super(x, y, w, h, healthFor(planet, blasterTotal, type));
        this.type = type;
        this.planet = planet;
        this.name = planet.monsterName;
        this.random = new Random(planet.monsterSeed);
        this.glow = planet.hazard();
        this.touchDamage = scaled(22, planet);
    }

    /** A hit's damage, scaled by the planet's danger and this kind's power. */
    protected final int scaled(int base, Planet p) {
        return (int) Math.round(base * (1 + 0.1 * (p.danger - 1)) * type.power);
    }

    protected final int damage(int base) {
        return scaled(base, planet);
    }

    boolean enraged() {
        return health < maxHealth * 0.4;
    }

    boolean windingUp() {
        return state == WINDUP;
    }

    /** Can shots hurt it right now? (Not while it is underground, or a shadow.) */
    boolean vulnerable() {
        return entered;
    }

    /** Does this shot's box hit it? */
    boolean hitBy(Rectangle shot) {
        return vulnerable() && bounds().intersects(shot);
    }

    /** Does it touch you (and hurt you)? */
    boolean touches(Rectangle r) {
        return entered && bounds().intersects(r);
    }

    /** A shot hits it. */
    void takeHit(int damage) {
        hurt(damage);
    }

    /** While it winds up an attack at one height, the level draws a line there (NaN for none). */
    double aimLineY() {
        return Double.NaN;
    }

    /** Armour that soaks up shots before its health (only the Crystal Colossus has any). */
    int armor() {
        return 0;
    }

    int maxArmor() {
        return 0;
    }

    /** A word for the HUD about what it is doing ("ENRAGED", "BURROWED"...), or null. */
    String status() {
        return enraged() ? "ENRAGED" : null;
    }

    @Override
    final void update(PlanetLevel level) {
        tick++;
        if (hurtFlash > 0) {
            hurtFlash--;
        }
        if (!entered) {
            enter(level);
            return;
        }
        act(level);
    }

    /** How it arrives: it drops into the arena from the sky and lands with a crash. */
    protected void enter(PlanetLevel level) {
        moveOn(level.terrain);
        if (onGround) {
            entered = true;
            level.shake(26);
            level.sound(SoundManager.Sfx.BIG_EXPLODE);
            level.dust(centerX(), y + h, 24);
            state = REST;
            timer = 50;
        }
    }

    /** One tick of its fight. */
    protected abstract void act(PlanetLevel level);

    /** Its picture (facing right), for the orbit scan. */
    abstract BufferedImage portrait();

    /** Rests for a while after an attack (less when enraged). */
    protected void rest(int ticks) {
        state = REST;
        timer = enraged() ? ticks * 2 / 3 : ticks;
    }

    /** Starts winding up an attack: it glows and roars. */
    protected void windUp(PlanetLevel level, int ticks) {
        state = WINDUP;
        timer = enraged() ? ticks * 3 / 4 : ticks;
        level.sound(SoundManager.Sfx.WARNING);
    }

    protected static int arenaLeft(PlanetLevel level) {
        return level.terrain.arenaX + 8;
    }

    protected static int arenaRight(PlanetLevel level) {
        return level.terrain.arenaX + Terrain.ARENA_WIDTH - 8;
    }

    protected void keepInArena(PlanetLevel level) {
        x = Math.max(arenaLeft(level), Math.min(arenaRight(level) - w, x));
    }

    /** A shockwave rolling along the ground from x. */
    protected void wave(PlanetLevel level, double fromX, int dir, double speed, int damage) {
        level.shots.add(new PlanetShot(PlanetShot.Kind.WAVE, false, fromX, level.terrain.topAt(fromX) - 18,
                                       dir * speed, 0, damage, glow));
    }

    /** A lobbed shot that lands where the target is, in about "ticks" ticks. */
    protected PlanetShot lob(PlanetLevel level, double fromX, double fromY, double toX, double toY, double ticks, int damage, Color c) {
        double vx = (toX - fromX) / ticks;
        double vy = ((toY - fromY) - 0.5 * 0.28 * ticks * ticks) / ticks;
        PlanetShot s = new PlanetShot(PlanetShot.Kind.GLOB, false, fromX, fromY, vx, vy, damage, c);
        level.shots.add(s);
        return s;
    }

    // ---------- Drawing helpers ----------

    /** Draws a picture with its feet at (centre x, footY), flipped to face the way it faces. */
    protected void drawSprite(Graphics2D g, BufferedImage img, int scale, int camX, double cx, double footY, float alpha) {

        int sw = img.getWidth() * scale;
        int sh = img.getHeight() * scale;
        int sx = (int) Math.round(cx) - camX - sw / 2;
        int sy = (int) Math.round(footY) - sh;

        Graphics2D d = (Graphics2D) g.create();
        d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        if (alpha < 1f) {
            d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0f, alpha)));
        }
        if (facingRight) {
            d.drawImage(img, sx, sy, sw, sh, null);
        } else {
            d.drawImage(img, sx + sw, sy, -sw, sh, null);
        }
        d.dispose();
    }

    /** The glow round it while it winds up (in its planet's hazard colour), or a red pulse when enraged. */
    protected void drawAura(Graphics2D g, int camX, int sx, int sy, int sw, int sh) {
        if (state == WINDUP) {
            int pulse = 90 + (int) (70 * Math.sin(tick * 0.5));
            g.setColor(UI.alpha(glow, pulse));
            UI.pixelOval(g, sx - 16 - camX, sy - 10, sw + 32, sh + 20, true);
        } else if (enraged() && entered) {
            int pulse = 50 + (int) (40 * Math.sin(tick * 0.2));
            g.setColor(new Color(255, 60, 60, pulse));
            UI.pixelOval(g, sx - 10 - camX, sy - 6, sw + 20, sh + 12, true);
        }
    }

    /** Which of its two frames (plus 2 for the white flash when hit). */
    protected int frameIndex(boolean moving, int speed) {
        boolean flash = hurtFlash > 0 && tick % 4 < 2;
        return (moving ? (tick / speed) % 2 : 0) + (flash ? 2 : 0);
    }
}
