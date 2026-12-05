package starlightrescue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The Brood Mother (Expedition mode, see PlanetBoss): a huge, slow creature carrying a
 * sac of glowing eggs. It is the toughest guardian but hits the softest itself: the
 * danger is what it leaves behind.
 *
 *   LAY     - lays eggs on the ground: shoot them before they hatch into swarmers
 *   ACID    - lobs globs of acid that leave burning puddles where they land
 *   SLAM    - rears up and slams down, sending shockwaves both ways (twice when enraged)
 *   SKITTER - scuttles across the arena, dripping acid behind it
 */
final class BroodMother extends PlanetBoss {

    enum Attack { LAY, ACID, SLAM, SKITTER }

    private static final int SCALE = 7;
    private static final int MAX_EGGS = 4;

    private final BufferedImage[] frames;
    private final Attack[] order;
    private final Color acid;
    private Attack current = Attack.LAY;
    private int moveIndex;

    BroodMother(Planet planet, double x, int blasterTotal) {

        super(Type.BROOD_MOTHER, planet, x, -220, 24 * SCALE - 14, 15 * SCALE - 8, blasterTotal);
        Color body = Biome.turn(planet.creature(), 0.45);
        acid = UI.mix(planet.hazard(), new Color(150, 255, 90), 0.5);
        frames = MonsterArt.frames("brood/" + planet.seed, MonsterArt.BROOD_A, MonsterArt.BROOD_B, body, acid, acid);

        List<Attack> all = new ArrayList<>(java.util.Arrays.asList(Attack.values()));
        Collections.shuffle(all, random);
        order = all.toArray(new Attack[0]);
    }

    private static int eggs(PlanetLevel level) {
        int n = 0;
        for (Critter c : level.critters) {
            if (c.kind == Critter.Kind.EGG) {
                n++;
            }
        }
        return n;
    }

    @Override
    protected void act(PlanetLevel level) {

        Terrain t = level.terrain;
        double dx = level.explorer.centerX() - centerX();

        switch (state) {

            case MOVE:
                vx = Math.abs(dx) > 150 ? Math.signum(dx) * (enraged() ? 1.0 : 0.6) : 0;
                facingRight = dx > 0;
                moveOn(t);
                if (--timer <= 0) {
                    current = order[moveIndex++ % order.length];
                    if (current == Attack.LAY && eggs(level) >= MAX_EGGS) {
                        current = Attack.ACID;
                    }
                    windUp(level, 46);
                }
                break;

            case WINDUP:
                vx = 0;
                moveOn(t);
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
                    timer = enraged() ? 40 : 70;
                }
                break;
        }

        keepInArena(level);
    }

    private void attack(PlanetLevel level, double dx) {

        Terrain t = level.terrain;

        switch (current) {

            case LAY:
                vx = 0;
                moveOn(t);
                if (timer == 12) {
                    // Eggs drop from the sac behind it
                    int count = enraged() ? 3 : 2;
                    for (int k = 0; k < count; k++) {
                        double ex = centerX() + (facingRight ? -1 : 1) * (60 + k * 40);
                        ex = Math.max(arenaLeft(level) + 20, Math.min(arenaRight(level) - 40, ex));
                        level.spawnCritter(Critter.Kind.EGG, ex);
                    }
                    level.sound(SoundManager.Sfx.ALERT);
                    level.puff(centerX(), y + h - 10, acid, 14);
                }
                if (timer > 34) {
                    rest(60);
                }
                break;

            case ACID: {
                vx = 0;
                moveOn(t);
                int volley = enraged() ? 5 : 3;
                if (timer % 12 == 1 && step < volley) {
                    double tx = level.explorer.centerX() + (step - volley / 2) * 46;
                    PlanetShot s = lob(level, centerX() + (facingRight ? 50 : -50), y + 30, tx, t.topAt(tx) - 8, 50, damage(14), acid);
                    s.leavesPuddle = true;
                    level.sound(SoundManager.Sfx.CHARGE);
                    step++;
                }
                if (step >= volley && timer > volley * 12 + 14) {
                    rest(55);
                }
                break;
            }

            case SLAM:
                vx = 0;
                if (step == 0 || (step == 2 && enraged())) {
                    vy = -9;                    // it rears up...
                    step++;
                    timer = 0;
                }
                moveOn(t);
                if ((step == 1 || step == 3) && onGround && timer > 4) {
                    // ...and slams down
                    for (int dir = -1; dir <= 1; dir += 2) {
                        wave(level, centerX() + dir * (w / 2.0), dir, enraged() ? 6.0 : 5.0, damage(20));
                    }
                    level.shake(18);
                    level.dust(centerX(), y + h, 18);
                    level.sound(SoundManager.Sfx.BIG_EXPLODE);
                    step++;
                    if (step == 4 || !enraged()) {
                        rest(60);
                    }
                }
                break;

            case SKITTER:
                if (step == 0) {
                    facingRight = dx > 0;
                    step = 1;
                }
                vx = (facingRight ? 1 : -1) * (enraged() ? 5.5 : 4.5);
                moveOn(t);
                if (timer % 18 == 0) {
                    level.puddle(centerX() - vx * 8, acid, damage(10));
                }
                if (timer % 6 == 0) {
                    level.dust(centerX() - vx * 4, y + h, 3);
                }
                if (x <= arenaLeft(level) + 1 || x + w >= arenaRight(level) - 1 || hitWall || timer > 150) {
                    vx = 0;
                    level.shake(10);
                    rest(60);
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

        boolean moving = Math.abs(vx) > 0.3 || !onGround;
        BufferedImage img = frames[frameIndex(true, moving ? (Math.abs(vx) > 3 ? 5 : 10) : 24)];
        int sw = img.getWidth() * SCALE;
        int sh = img.getHeight() * SCALE;
        drawAura(g, camX, (int) Math.round(centerX()) - sw / 2, (int) Math.round(y + h) - sh, sw, sh);
        drawSprite(g, img, SCALE, camX, centerX(), y + h + 3, 1f);
    }
}
