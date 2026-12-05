package starlightrescue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.HashSet;
import java.util.Set;

/**
 * A shot on a planet's surface (Expedition mode): the pilot's blaster bolts, the
 * allies' shots, and what the creatures and the giant monster throw back.
 *
 *   BOLT  - a blaster bolt (yours or an ally's): straight and fast
 *   GLOB  - a lobbed blob of goo: it arcs down under gravity and bursts on the ground
 *   SPIT  - a straight energy shot from a creature
 *   WAVE  - a shockwave that rolls along the ground (jump over it)
 *   ROCK  - a rock falling from the sky (its shadow shows where)
 *   BEAM  - the monster's eye beam: a long, fast streak at one height
 *   PUDDLE    - a pool of acid left on the ground: it burns for a few seconds
 *   LIGHTNING - a strike from the sky: a marker on the ground shows where, first
 *   SPIKE     - a crystal spike bursting from the ground (cracks glow there first)
 *   SLASH     - a crescent of shadow that flies along at one height
 *   LASER     - a Gazer's laser: a long, fast streak along the line it stared down
 *   COLUMN    - a Saucer's beam, straight down from its belly to the ground
 *   WEB       - a sticky web on the ground: it does no harm, but slows you down
 *   BREATH    - a puff of a serpent's or a drake's breath (fire, frost or acid: the
 *               planet's hazard), that spreads out and slows as it goes
 *   NEEDLE    - a spine or a shard of bone, thrown in an arc
 *
 * Some shots linger: they go on hurting what they pass through instead of bursting
 * (see lingers). Each still hits a target only once.
 */
final class PlanetShot {

    enum Kind { BOLT, GLOB, SPIT, WAVE, ROCK, BEAM, PUDDLE, LIGHTNING, SPIKE, SLASH, LASER, COLUMN, WEB, BREATH, NEEDLE }

    final Kind kind;
    final boolean friendly;         // fired by you or your allies
    double x;
    double y;
    double vx;
    double vy;
    final int damage;
    int pierceLeft;                 // how many more creatures a bolt can go through
    int life;
    int delay;                      // a falling rock waits this long (its shadow showing) before it drops
    final Color color;
    boolean dead;
    boolean leavesPuddle;           // a glob of acid: it leaves a PUDDLE where it lands
    boolean leavesWeb;              // a glob of web: it sticks to you, or leaves a WEB where it lands
    double drag = 0.955;            // how quickly a puff of BREATH slows (nearer 1 carries further)
    private final int fullLife;
    private final Set<Object> alreadyHit = new HashSet<>();

    PlanetShot(Kind kind, boolean friendly, double x, double y, double vx, double vy, int damage, Color color) {
        this.kind = kind;
        this.friendly = friendly;
        this.x = x;
        this.y = y;
        this.vx = vx;
        this.vy = vy;
        this.damage = damage;
        this.color = color;
        this.life = startLife(kind);
        this.fullLife = life;
    }

    private static int startLife(Kind kind) {
        switch (kind) {
            case WAVE:      return 150;
            case PUDDLE:    return 270;
            case LIGHTNING: return 16;
            case SPIKE:     return 40;
            case COLUMN:    return 20;
            case WEB:       return 300;
            case BREATH:    return 44;
            default:        return 200;
        }
    }

    /** It goes on through what it hits (a wave, a beam, a puddle...) instead of bursting. */
    boolean lingers() {
        switch (kind) {
            case WAVE:
            case BEAM:
            case PUDDLE:
            case LIGHTNING:
            case SPIKE:
            case SLASH:
            case COLUMN:
            case WEB:
            case BREATH:
                return true;
            default:
                return false;
        }
    }

    /** How far through its life it is (0 just made, 1 about to vanish). */
    private double age() {
        return 1 - life / (double) fullLife;
    }

    /** True the first time this shot meets that target (a piercing bolt hits each one only once). */
    boolean firstHitOn(Object target) {
        return alreadyHit.add(target);
    }

    void update(Terrain t) {

        if (delay > 0) {
            delay--;
            return;
        }

        life--;
        x += vx;
        y += vy;

        switch (kind) {
            case GLOB:
            case ROCK:
            case NEEDLE:
                vy += (kind == Kind.ROCK) ? 0.45 : 0.28;
                if (y + size() / 2.0 >= t.topAt(x)) {
                    dead = true;                     // it bursts on the ground
                }
                break;
            case BREATH: {
                // It slows and spreads, and rolls along the ground instead of going into it
                vx *= drag;
                vy *= drag;
                int floor = t.topAt(x) - size() / 2;
                if (y > floor) {
                    y = floor;
                    vy = Math.min(0, vy);
                }
                break;
            }
            case WAVE:
                // It rolls along the ground, and stops at a tall wall
                int top = t.topAt(x + (vx > 0 ? 10 : -10));
                if (top < y + 18 - Terrain.STEP) {
                    dead = true;
                }
                y = t.topAt(x) - 18;
                break;
            case PUDDLE:
            case LIGHTNING:
            case SPIKE:
            case COLUMN:
            case WEB:
                break;                               // they stay where they are
            case SLASH:
                if (x < t.leftLimit - 20) {
                    dead = true;
                }
                break;
            default:
                if (y > t.topAt(x)) {
                    dead = true;                     // into the ground
                }
                break;
        }

        if (life <= 0 || x < -40 || x > t.width + 40 || y > 640 || y < -400) {
            dead = true;
        }
    }

    private int size() {
        switch (kind) {
            case GLOB: return 12;
            case ROCK: return 16;
            case WAVE: return 18;
            case BEAM: return 6;
            case LASER: return 8;
            case NEEDLE: return 8;
            case BREATH: return 12 + (int) Math.round(age() * 26);
            default:   return 6;
        }
    }

    Rectangle bounds() {
        switch (kind) {
            case PUDDLE: return new Rectangle((int) x - 26, (int) y - 8, 52, 10);
            case LIGHTNING: return new Rectangle((int) x - 9, 0, 18, (int) groundShadowY);
            case SPIKE: {
                int ht = spikeHeight();
                return new Rectangle((int) x - 8, (int) groundShadowY - ht, 16, Math.max(1, ht));
            }
            case SLASH: return new Rectangle((int) x - 12, (int) y - 22, 24, 44);
            case COLUMN: return new Rectangle((int) x - 11, (int) y, 22, Math.max(1, (int) (groundShadowY - y)));
            case WEB: return new Rectangle((int) x - 28, (int) y - 12, 56, 12);
            case WAVE: return new Rectangle((int) x - 10, (int) y, 20, 18);
            case BEAM: return new Rectangle((int) x - 40, (int) y - 3, 80, 6);
            case BOLT: return new Rectangle((int) x - 5, (int) y - 2, 10, 4);
            default:   return new Rectangle((int) x - size() / 2, (int) y - size() / 2, size(), size());
        }
    }

    /** A spike shoots up, stands, then sinks back into the ground. */
    private int spikeHeight() {
        if (delay > 0) {
            return 0;
        }
        double a = age();
        double f = a < 0.15 ? a / 0.15 : (a > 0.8 ? (1 - a) / 0.2 : 1);
        return (int) Math.round(56 * f);
    }

    void draw(Graphics2D g, int camX, int tick) {

        int sx = (int) Math.round(x) - camX;
        int sy = (int) Math.round(y);

        switch (kind) {

            case PUDDLE: {
                // A bubbling pool of acid, shrinking as it dries up
                int half = (int) Math.round(26 * Math.min(1, (1 - age()) * 3 + 0.2)) / 2 * 2;
                g.setColor(UI.mix(color, Color.BLACK, 0.35));
                g.fillRect(sx - half, sy - 4, half * 2, 6);
                g.setColor(color);
                g.fillRect(sx - half + 2, sy - 6, half * 2 - 4, 4);
                g.setColor(UI.mix(color, Color.WHITE, 0.5));
                int b = (tick / 5 + (int) x) % 7;
                if (b < 3) {
                    g.fillRect(sx - half + 4 + ((int) x * 7 + tick / 5) % Math.max(2, half * 2 - 10), sy - 10 + b * 2, 4, 4);
                }
                break;
            }

            case LIGHTNING: {
                int ground = (int) groundShadowY;
                if (delay > 0) {
                    // A crackling marker on the ground, and a faint line above it
                    int alpha = (tick % 6 < 3) ? 220 : 120;
                    g.setColor(UI.alpha(color, alpha));
                    g.fillRect(sx - 14, ground - 4, 28, 4);
                    g.fillRect(sx - 2, ground - 12, 4, 8);
                    g.setColor(UI.alpha(color, 50));
                    for (int yy = 60; yy < ground - 16; yy += 16) {
                        g.fillRect(sx - 1, yy, 2, 8);
                    }
                    return;
                }
                // The strike: a jagged bolt from the sky to the ground
                java.util.Random jag = new java.util.Random((long) x * 31 + tick / 2);
                int bx = sx;
                for (int yy = 0; yy < ground; yy += 12) {
                    int nx = sx + jag.nextInt(17) - 8;
                    g.setColor(UI.alpha(color, 140));
                    g.fillRect(Math.min(bx, nx) - 4, yy, Math.abs(nx - bx) + 8, 12);
                    g.setColor(Color.WHITE);
                    g.fillRect(Math.min(bx, nx) - 1, yy, Math.abs(nx - bx) + 2, 12);
                    bx = nx;
                }
                g.setColor(UI.alpha(Color.WHITE, 160));
                g.fillRect(sx - 18, ground - 6, 36, 6);
                break;
            }

            case SPIKE: {
                int ground = (int) groundShadowY;
                if (delay > 0) {
                    // Cracks glowing in the ground where it will burst out
                    int alpha = 90 + (30 - Math.min(30, delay)) * 5;
                    g.setColor(UI.alpha(color, Math.min(230, alpha)));
                    g.fillRect(sx - 12, ground - 2, 24, 2);
                    g.fillRect(sx - 6, ground - 4, 2, 2);
                    g.fillRect(sx + 4, ground - 4, 2, 2);
                    return;
                }
                int ht = spikeHeight();
                for (int k = 0; k < ht; k += 4) {
                    int half = Math.max(1, (int) Math.round(8 * (1 - k / 60.0))) ;
                    g.setColor(k > ht - 12 ? UI.mix(color, Color.WHITE, 0.55) : (k % 8 == 0 ? color : UI.mix(color, Color.BLACK, 0.2)));
                    g.fillRect(sx - half, ground - k - 4, half * 2, 4);
                }
                g.setColor(UI.alpha(Color.WHITE, 180));
                g.fillRect(sx - 2, ground - ht + 4, 2, Math.max(0, ht - 12));
                break;
            }

            case SLASH: {
                // A crescent of shadow, its bright edge leading
                int dir = vx >= 0 ? 1 : -1;
                for (int k = -5; k <= 5; k++) {
                    int bend = (25 - k * k) / 2;
                    int px = sx + dir * (bend - 6);
                    int py = sy + k * 4;
                    g.setColor(UI.alpha(new Color(20, 10, 40), 170));
                    g.fillRect(px - dir * 6 - 3, py - 2, 8, 4);
                    g.setColor(color);
                    g.fillRect(px - 2, py - 2, 4, 4);
                }
                break;
            }

            case LASER: {
                // A long, thin streak with a white-hot core
                double len = Math.max(0.01, Math.hypot(vx, vy));
                double ux = vx / len;
                double uy = vy / len;
                for (int k = 0; k < 9; k++) {
                    int px = sx - (int) Math.round(ux * k * 4);
                    int py = sy - (int) Math.round(uy * k * 4);
                    g.setColor(UI.alpha(color, 200 - k * 18));
                    g.fillRect(px - 3, py - 3, 6, 6);
                }
                g.setColor(Color.WHITE);
                for (int k = 0; k < 5; k++) {
                    g.fillRect(sx - (int) Math.round(ux * k * 4) - 1, sy - (int) Math.round(uy * k * 4) - 1, 2, 2);
                }
                break;
            }

            case COLUMN: {
                // A beam straight down, flickering, with a splash of light where it meets the ground
                int ground = (int) groundShadowY;
                int half = (life > 14 ? 4 : life < 5 ? 3 : 9) + (tick % 4 < 2 ? 1 : 0);
                g.setColor(UI.alpha(color, 90));
                g.fillRect(sx - half - 5, sy, (half + 5) * 2, ground - sy);
                g.setColor(color);
                g.fillRect(sx - half, sy, half * 2, ground - sy);
                g.setColor(UI.mix(color, Color.WHITE, 0.75));
                g.fillRect(sx - Math.max(1, half / 3), sy, Math.max(2, half * 2 / 3), ground - sy);
                g.setColor(UI.alpha(Color.WHITE, 170));
                g.fillRect(sx - 20, ground - 4, 40, 4);
                g.setColor(UI.alpha(color, 150));
                g.fillRect(sx - 28 - (tick % 3) * 2, ground - 2, 56 + (tick % 3) * 4, 2);
                break;
            }

            case WEB: {
                // A sticky net of strands on the ground, fading as it dries
                int alpha = (int) Math.round(230 * Math.min(1, (1 - age()) * 4));
                Color silk = UI.alpha(color, alpha);
                Color dim = UI.alpha(UI.mix(color, Color.BLACK, 0.3), alpha);
                g.setColor(dim);
                g.fillRect(sx - 26, sy - 2, 52, 2);
                g.setColor(silk);
                for (int k = -3; k <= 3; k++) {
                    int top = 10 - Math.abs(k) * 2;
                    g.fillRect(sx + k * 8 - 1, sy - top, 2, top);
                }
                for (int r = 0; r < 3; r++) {
                    int yy = sy - 3 - r * 3;
                    int half = 24 - r * 7;
                    g.fillRect(sx - half, yy, half * 2, 1);
                }
                g.fillRect(sx - 2, sy - 12, 4, 2);
                break;
            }

            case BREATH: {
                // A billowing puff: bright at the heart, fading at the edge
                int size = size();
                double a = age();
                int alpha = (int) Math.round(210 * (1 - a * a));
                int half = size / 2 / 2 * 2;
                g.setColor(UI.alpha(UI.mix(color, Color.BLACK, 0.25), alpha / 2));
                g.fillRect(sx - half - 2, sy - half + 2, half * 2 + 4, half * 2);
                g.setColor(UI.alpha(color, alpha));
                g.fillRect(sx - half, sy - half, half * 2, half * 2);
                int core = Math.max(2, (int) Math.round(half * (0.8 - a * 0.6))) / 2 * 2;
                g.setColor(UI.alpha(UI.mix(color, Color.WHITE, 0.6), alpha));
                g.fillRect(sx - core + 2, sy - core - 2, core * 2, core * 2);
                break;
            }

            case NEEDLE: {
                // A thin spine, pointing the way it flies
                double len = Math.max(0.01, Math.hypot(vx, vy));
                double ux = vx / len;
                double uy = vy / len;
                for (int k = 0; k < 5; k++) {
                    g.setColor(k == 0 ? UI.mix(color, Color.WHITE, 0.6) : (k < 3 ? color : UI.mix(color, Color.BLACK, 0.35)));
                    g.fillRect(sx - (int) Math.round(ux * k * 3) - 2, sy - (int) Math.round(uy * k * 3) - 2, 4, 4);
                }
                break;
            }

            case BOLT: {
                // A short streak in the direction it flies, with a bright core
                double len = Math.hypot(vx, vy);
                double ux = vx / len;
                double uy = vy / len;
                for (int k = 0; k < 4; k++) {
                    g.setColor(UI.alpha(color, 220 - k * 50));
                    g.fillRect(sx - (int) (ux * k * 3) - 2, sy - (int) (uy * k * 3) - 2, 4, 4);
                }
                g.setColor(Color.WHITE);
                g.fillRect(sx - 1, sy - 1, 2, 2);
                break;
            }

            case GLOB: {
                g.setColor(UI.alpha(color, 90));
                g.fillRect(sx - 8, sy - 8, 16, 16);
                g.setColor(color);
                g.fillRect(sx - 6, sy - 6, 12, 12);
                g.setColor(UI.mix(color, Color.WHITE, 0.5));
                g.fillRect(sx - 4, sy - 4, 4, 4);
                break;
            }

            case SPIT: {
                g.setColor(UI.alpha(color, 110));
                g.fillRect(sx - 7, sy - 4, 14, 8);
                g.setColor(color);
                g.fillRect(sx - 5, sy - 2, 10, 4);
                break;
            }

            case WAVE: {
                // A rolling crest of light along the ground
                int phase = (tick / 2) % 2;
                g.setColor(UI.alpha(color, 200));
                g.fillRect(sx - 10, sy + 6, 20, 12);
                g.setColor(UI.mix(color, Color.WHITE, 0.6));
                g.fillRect(sx - 6, sy + 2 + phase * 2, 12, 6);
                g.fillRect(sx - 2, sy - 2, 4, 4);
                break;
            }

            case ROCK: {
                if (delay > 0) {
                    // Its shadow on the ground shows where it will land
                    int alpha = 60 + (40 - Math.min(40, delay)) * 4;
                    g.setColor(new Color(0, 0, 0, Math.min(200, alpha)));
                    g.fillRect(sx - 10, (int) groundShadowY - 4, 20, 6);
                    return;
                }
                g.setColor(UI.mix(color, Color.BLACK, 0.45));
                g.fillRect(sx - 8, sy - 8, 16, 16);
                g.setColor(color);
                g.fillRect(sx - 8, sy - 8, 12, 12);
                g.setColor(UI.mix(color, Color.WHITE, 0.4));
                g.fillRect(sx - 6, sy - 6, 4, 4);
                break;
            }

            case BEAM: {
                g.setColor(UI.alpha(color, 120));
                g.fillRect(sx - 44, sy - 6, 88, 12);
                g.setColor(color);
                g.fillRect(sx - 40, sy - 3, 80, 6);
                g.setColor(Color.WHITE);
                g.fillRect(sx - 36, sy - 1, 72, 2);
                break;
            }

            default:
                break;
        }
    }

    /** Where a falling rock's shadow is drawn (the ground under it). */
    double groundShadowY;
}
