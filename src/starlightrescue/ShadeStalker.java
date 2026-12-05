package starlightrescue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The Shade Stalker (Expedition mode, see PlanetBoss): a lean beast made of shadow. It
 * is the most fragile guardian, but the fastest and the deadliest: it prowls just out
 * of reach, and its hits hurt more than any other.
 *
 *   LUNGE  - crouches, then leaps at you (jump over it, or dash through)
 *   SLASH  - sends crescents of shadow at the height you are at (a line shows where)
 *   BLINK  - fades into shadow, where shots can't touch it, and comes out behind you
 *   DECOYS - splits off shadow copies of itself that rush at you, then blinks away
 */
final class ShadeStalker extends PlanetBoss {

    enum Attack { LUNGE, SLASH, BLINK, DECOYS }

    private static final int SCALE = 5;

    private final BufferedImage[] frames;
    private final Attack[] order;
    private final Color eyes;
    private Attack current = Attack.LUNGE;
    private int moveIndex;
    private boolean hidden;             // faded into shadow
    private double aimY;
    private final double[][] trail = new double[4][];   // where it was, for the afterimages of a lunge

    ShadeStalker(Planet planet, double x, int blasterTotal) {

        super(Type.SHADE_STALKER, planet, x, -200, 22 * SCALE - 20, 11 * SCALE - 6, blasterTotal);
        eyes = UI.mix(planet.hazard(), Color.WHITE, 0.2);
        frames = MonsterArt.frames("shade/" + planet.seed, MonsterArt.SHADE_A, MonsterArt.SHADE_B,
                                   MonsterArt.shadeBody(planet), eyes, eyes);

        List<Attack> all = new ArrayList<>(java.util.Arrays.asList(Attack.values()));
        Collections.shuffle(all, random);
        order = all.toArray(new Attack[0]);
    }

    @Override
    boolean vulnerable() {
        return entered && !hidden;
    }

    @Override
    boolean touches(java.awt.Rectangle r) {
        return entered && !hidden && bounds().intersects(r);
    }

    @Override
    double aimLineY() {
        return (state == WINDUP && current == Attack.SLASH) ? aimY : Double.NaN;
    }

    @Override
    String status() {
        if (hidden) {
            return "IN THE SHADOWS";
        }
        return super.status();
    }

    @Override
    protected void act(PlanetLevel level) {

        Terrain t = level.terrain;
        Explorer p = level.explorer;
        double dx = p.centerX() - centerX();

        if (tick % 5 == 0 && !hidden) {
            level.puff(centerX() + random.nextInt(w) - w / 2.0, y + 6, new Color(30, 16, 56), 1);     // wisps of shadow
        }

        switch (state) {

            case MOVE: {
                // Prowls just out of reach
                double side = (centerX() > p.centerX()) ? 1 : -1;
                double target = p.centerX() + side * 230;
                double speed = enraged() ? 2.9 : 2.2;
                vx = Math.abs(target - centerX()) > 20 ? Math.signum(target - centerX()) * speed : 0;
                moveOn(t);
                facingRight = dx > 0;
                if (--timer <= 0) {
                    current = order[moveIndex++ % order.length];
                    windUp(level, current == Attack.BLINK ? 22 : 34);
                }
                break;
            }

            case WINDUP:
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
                timer++;
                attack(level, dx);
                break;

            default:
                vx *= 0.8;
                moveOn(t);
                if (--timer <= 0) {
                    state = MOVE;
                    timer = enraged() ? 34 : 60;
                }
                break;
        }

        keepInArena(level);

        // Remember where it was (the afterimages of a lunge)
        System.arraycopy(trail, 0, trail, 1, trail.length - 1);
        trail[0] = new double[]{centerX(), y + h};
    }

    private void attack(PlanetLevel level, double dx) {

        Terrain t = level.terrain;
        Explorer p = level.explorer;

        switch (current) {

            case LUNGE:
                if (step == 0) {
                    facingRight = dx > 0;
                    vx = (facingRight ? 1 : -1) * (enraged() ? 11 : 9.5);
                    vy = -3.5;
                    step = 1;
                    level.sound(SoundManager.Sfx.BOOST);
                }
                moveOn(t);
                if (timer > 28 || hitWall || x <= arenaLeft(level) + 1 || x + w >= arenaRight(level) - 1) {
                    vx = 0;
                    rest(45);
                }
                break;

            case SLASH: {
                vx = 0;
                moveOn(t);
                int n = enraged() ? 3 : 2;
                if (timer % 16 == 1 && step < n) {
                    int dir = facingRight ? 1 : -1;
                    level.shots.add(new PlanetShot(PlanetShot.Kind.SLASH, false, centerX() + dir * w / 2.0, aimY,
                                                   dir * 7.5, 0, damage(18), eyes));
                    level.sound(SoundManager.Sfx.LASER);
                    step++;
                }
                if (step >= n && timer > n * 16 + 10) {
                    rest(45);
                }
                break;
            }

            case DECOYS:
                vx = 0;
                moveOn(t);
                if (timer == 8) {
                    int n = enraged() ? 3 : 2;
                    for (int k = 0; k < n; k++) {
                        level.spawnCritter(Critter.Kind.DECOY, centerX() + (k - (n - 1) / 2.0) * 50);
                    }
                    level.sound(SoundManager.Sfx.ALERT);
                }
                if (timer >= 22) {
                    current = Attack.BLINK;     // then it melts away
                    step = 0;
                    timer = 0;
                }
                break;

            case BLINK:
                if (step == 0) {
                    hidden = true;
                    vx = 0;
                    level.puff(centerX(), centerY(), new Color(30, 16, 56), 18);
                    level.sound(SoundManager.Sfx.TELEPORT);
                    step = 1;
                }
                moveOn(t);
                if (timer >= 30) {
                    // Out of the shadows, behind you - and it lunges
                    double behind = p.facingRight ? -170 : 170;
                    x = Math.max(arenaLeft(level), Math.min(arenaRight(level) - w, p.centerX() + behind - w / 2.0));
                    y = t.topAt(centerX()) - h;
                    hidden = false;
                    level.puff(centerX(), centerY(), new Color(30, 16, 56), 18);
                    level.sound(SoundManager.Sfx.TELEPORT);
                    current = Attack.LUNGE;
                    state = WINDUP;
                    timer = enraged() ? 14 : 20;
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

        if (hidden) {
            return;
        }
        boolean moving = Math.abs(vx) > 0.4 || !onGround;
        BufferedImage img = frames[frameIndex(moving, Math.abs(vx) > 5 ? 3 : 7)];
        int sw = img.getWidth() * SCALE;
        int sh = img.getHeight() * SCALE;

        // A lunge leaves afterimages
        if (state == ATTACK && current == Attack.LUNGE) {
            for (int k = trail.length - 1; k >= 1; k--) {
                if (trail[k] != null) {
                    drawSprite(g, img, SCALE, camX, trail[k][0], trail[k][1] + 2, 0.28f / k);
                }
            }
        }

        drawAura(g, camX, (int) Math.round(centerX()) - sw / 2, (int) Math.round(y + h) - sh, sw, sh);
        drawSprite(g, img, SCALE, camX, centerX(), y + h + 2, 0.92f);
    }
}
