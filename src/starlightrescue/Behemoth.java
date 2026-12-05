package starlightrescue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The most common planet guardian (Expedition mode, see PlanetBoss). Its look is
 * made from the planet's seed (see CreatureArt), and so is its fighting style: three
 * of the six moves below, used in turn, each one shown coming first (it flashes and
 * winds up), so you can get ready. Below 40% health it is enraged: faster, and with
 * shorter rests.
 *
 *   STOMP  - leaps and lands, sending shockwaves along the ground both ways (jump them)
 *   SPIT   - a volley of goo blobs, lobbed at you
 *   CHARGE - rushes across the arena (jump over it, or dash through)
 *   SUMMON - calls up a pack of swarmers
 *   RAIN   - rocks fall from the sky (their shadows show where)
 *   BEAM   - fires a beam from its eye at the height you are at (jump, or dash through)
 */
final class Behemoth extends PlanetBoss {

    enum Attack { STOMP, SPIT, CHARGE, SUMMON, RAIN, BEAM }

    static final int SCALE = 7;
    private static final int GRID_W = 22;
    private static final int GRID_H = 16;

    final Attack[] moves;
    private final BufferedImage[] frames;       // 2 normal, 2 white
    private Attack current = Attack.STOMP;
    private int moveIndex;
    private double aimY;
    private boolean airborne;

    Behemoth(Planet planet, double x, int blasterTotal) {

        super(Type.BEHEMOTH, planet, x, -200, GRID_W * SCALE - 10, GRID_H * SCALE - 6, blasterTotal);

        List<Attack> all = new ArrayList<>(java.util.Arrays.asList(Attack.values()));
        Collections.shuffle(all, random);
        moves = all.subList(0, 3).toArray(new Attack[0]);

        Color body = Biome.turn(planet.creature(), 0.5 + (random.nextDouble() - 0.5) * 0.3);
        BufferedImage[] two = CreatureArt.generate(planet.monsterSeed, GRID_W, GRID_H, body, CreatureArt.Shape.MONSTER);
        frames = new BufferedImage[]{two[0], two[1], Critter.white(two[0]), Critter.white(two[1])};
    }

    Attack currentMove() {
        return current;
    }

    @Override
    double aimLineY() {
        return (state == WINDUP && current == Attack.BEAM) ? aimY : Double.NaN;
    }

    @Override
    protected void act(PlanetLevel level) {

        Terrain t = level.terrain;
        Explorer p = level.explorer;
        double dx = p.centerX() - centerX();
        int left = arenaLeft(level);
        int right = arenaRight(level);

        switch (state) {

            case MOVE: // walking towards you, between moves
                vx = Math.abs(dx) > 130 ? Math.signum(dx) * (enraged() ? 1.4 : 0.9) : 0;
                facingRight = dx > 0;
                moveOn(t);
                if (--timer <= 0) {
                    current = moves[moveIndex++ % moves.length];
                    state = WINDUP;
                    timer = enraged() ? 30 : 44;
                    level.sound(SoundManager.Sfx.WARNING);
                }
                break;

            case WINDUP: // winding up: it flashes, so you can see what is coming
                vx = 0;
                moveOn(t);
                aimY = p.centerY();
                facingRight = dx > 0;
                if (--timer <= 0) {
                    state = ATTACK;
                    step = 0;
                    timer = 0;
                }
                break;

            case ATTACK:
                attack(level, dx, left, right);
                break;

            default: // resting
                vx *= 0.8;
                moveOn(t);
                if (--timer <= 0) {
                    state = MOVE;
                    timer = enraged() ? 45 : 75;
                }
                break;
        }

        x = Math.max(left, Math.min(right - w, x));
    }

    private void attack(PlanetLevel level, double dx, int left, int right) {

        Terrain t = level.terrain;
        timer++;

        switch (current) {

            case STOMP:
                if (step == 0) {
                    vy = -11;
                    vx = Math.signum(dx) * 2.2;
                    airborne = true;
                    step = 1;
                }
                moveOn(t);
                if (airborne && onGround && timer > 4) {
                    airborne = false;
                    for (int dir = -1; dir <= 1; dir += 2) {
                        level.shots.add(new PlanetShot(PlanetShot.Kind.WAVE, false, centerX() + dir * (w / 2.0),
                            t.topAt(centerX()) - 18, dir * (enraged() ? 6.5 : 5.2), 0, touchDamage, glow));
                    }
                    level.shake(18);
                    level.dust(centerX(), y + h, 18);
                    level.sound(SoundManager.Sfx.BIG_EXPLODE);
                    step++;
                    if (enraged() && step < 3) {
                        vy = -10;                   // enraged: it stomps twice
                        airborne = true;
                        timer = 0;
                    } else {
                        rest(60);
                    }
                }
                break;

            case SPIT: {
                vx = 0;
                moveOn(t);
                int volley = enraged() ? 7 : 5;
                if (timer % 8 == 1 && step < volley) {
                    double ticks = 46;
                    double tx = level.explorer.centerX() + (step - volley / 2) * 30;
                    double vxShot = (tx - centerX()) / ticks;
                    double vyShot = ((level.explorer.centerY() - (y + 20)) - 0.5 * 0.28 * ticks * ticks) / ticks;
                    level.shots.add(new PlanetShot(PlanetShot.Kind.GLOB, false, centerX(), y + 20,
                        vxShot, vyShot, touchDamage - 4, glow));
                    step++;
                }
                if (step >= volley && timer > volley * 8 + 10) {
                    rest(50);
                }
                break;
            }

            case CHARGE:
                if (step == 0) {
                    facingRight = dx > 0;
                    step = 1;
                }
                vx = (facingRight ? 1 : -1) * (enraged() ? 8 : 6.5);
                moveOn(t);
                if (timer % 6 == 0) {
                    level.dust(centerX() - vx * 4, y + h, 3);
                }
                if (x <= left + 1 || x + w >= right - 1 || hitWall || timer > 140) {
                    vx = 0;
                    level.shake(14);
                    level.sound(SoundManager.Sfx.EXPLODE);
                    rest(70);
                }
                break;

            case SUMMON:
                vx = 0;
                moveOn(t);
                if (timer == 10) {
                    int pack = enraged() ? 4 : 3;
                    for (int k = 0; k < pack; k++) {
                        level.spawnCritter(Critter.Kind.SWARMER, centerX() + (k - pack / 2.0) * 26);
                    }
                    level.sound(SoundManager.Sfx.ALERT);
                    level.dust(centerX(), y + h, 12);
                }
                if (timer > 30) {
                    rest(70);
                }
                break;

            case RAIN:
                vx = 0;
                moveOn(t);
                if (timer == 1) {
                    int rocks = enraged() ? 9 : 6;
                    for (int k = 0; k < rocks; k++) {
                        double rx = left + 40 + random.nextDouble() * (right - left - 80);
                        if (k == 0) {
                            rx = level.explorer.centerX();      // one always falls where you are
                        }
                        PlanetShot rock = new PlanetShot(PlanetShot.Kind.ROCK, false, rx, -30, 0, 2, touchDamage, level.planet.farHills());
                        rock.delay = 30 + k * 7;
                        rock.groundShadowY = t.topAt(rx);
                        level.shots.add(rock);
                    }
                    level.sound(SoundManager.Sfx.WARNING);
                }
                if (timer > 40) {
                    rest(60);
                }
                break;

            case BEAM:
                vx = 0;
                moveOn(t);
                int beams = enraged() ? 3 : 2;
                if (timer % 16 == 1 && step < beams) {
                    double dir = facingRight ? 1 : -1;
                    level.shots.add(new PlanetShot(PlanetShot.Kind.BEAM, false, centerX() + dir * w / 2.0,
                        aimY, dir * 12, 0, touchDamage, glow));
                    level.sound(SoundManager.Sfx.LASER);
                    step++;
                }
                if (step >= beams && timer > beams * 16 + 8) {
                    rest(55);
                }
                break;

            default:
                rest(40);
                break;
        }
    }

    @Override
    BufferedImage portrait() {
        return frames[0];
    }

    @Override
    void draw(Graphics2D g, int camX, int tickNow) {

        boolean walking = Math.abs(vx) > 0.3 || !onGround;
        BufferedImage img = frames[frameIndex(walking, 12)];
        int sw = img.getWidth() * SCALE;
        int sh = img.getHeight() * SCALE;
        int sx = (int) Math.round(centerX()) - sw / 2;
        int sy = (int) Math.round(y + h) - sh + SCALE;

        // Winding up a move it glows in its planet's hazard colour, so you can see it coming.
        // Enraged: a red glow pulses round it all the time.
        drawAura(g, camX, sx, sy, sw, sh);
        drawSprite(g, img, SCALE, camX, centerX(), y + h + SCALE, 1f);
    }
}
