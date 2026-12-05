package starlightrescue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The Storm Ray (Expedition mode, see PlanetBoss): a great ray that flies over the
 * arena and never lands. Jump (or aim with the mouse) to hit it; between attacks it
 * glides low, and that is the time to strike. It is not very tough, but it hits hard.
 *
 *   STRIKE - calls lightning down: markers on the ground show where each bolt will land
 *   SWOOP  - dives at you and sweeps back up into the sky
 *   GUST   - beats its wings: a gale pushes you away while it fires darts
 *   DARTS  - a fan of darts from above
 */
final class StormRay extends PlanetBoss {

    enum Attack { STRIKE, SWOOP, GUST, DARTS }

    private static final int SCALE = 6;
    private static final double CRUISE = 226;       // the top of its body while it hovers
    private static final double LOW = 316;          // and while it rests

    private final BufferedImage[] frames;
    private final Attack[] order;
    private final Color bolt;
    private Attack current = Attack.STRIKE;
    private int moveIndex;
    private int gustDir;

    StormRay(Planet planet, double x, int blasterTotal) {

        super(Type.STORM_RAY, planet, x + 120, -160, 150, 46, blasterTotal);
        facingRight = false;
        Color body = Biome.turn(planet.creature(), 0.3);
        bolt = UI.mix(planet.hazard(), new Color(200, 235, 255), 0.6);
        frames = MonsterArt.frames("ray/" + planet.seed, MonsterArt.RAY_A, MonsterArt.RAY_B, body, bolt, bolt);

        List<Attack> all = new ArrayList<>(java.util.Arrays.asList(Attack.values()));
        Collections.shuffle(all, random);
        order = all.toArray(new Attack[0]);
    }

    /** It glides down out of the sky instead of dropping. */
    @Override
    protected void enter(PlanetLevel level) {
        vy = (CRUISE - y) * 0.05;
        vx = -1.2;
        x += vx;
        y += vy;
        if (Math.abs(CRUISE - y) < 4) {
            entered = true;
            vx = 0;
            vy = 0;
            level.sound(SoundManager.Sfx.WARNING);
            level.shake(10);
            state = REST;
            timer = 40;
        }
    }

    @Override
    String status() {
        if (state == REST) {
            return "LOW - STRIKE NOW";
        }
        return super.status();
    }

    /** Hovers at a height, drifting to stay above and a little to the side of you. */
    private void hover(PlanetLevel level, double height, double follow) {

        Explorer p = level.explorer;
        double targetY = height + Math.sin(tick * 0.04) * 16;
        vy += (targetY - y) * 0.02;
        vy *= 0.88;
        double side = (centerX() > p.centerX()) ? 1 : -1;
        double targetX = p.centerX() + side * 150 - w / 2.0;
        vx += Math.signum(targetX - x) * 0.09 * follow;
        vx = Math.max(-3, Math.min(3, vx * 0.96));
        x += vx;
        y += vy;
        if (Math.abs(vx) > 0.3) {
            facingRight = vx > 0;
        }
    }

    @Override
    protected void act(PlanetLevel level) {

        Explorer p = level.explorer;
        double dx = p.centerX() - centerX();

        switch (state) {

            case MOVE:
                hover(level, CRUISE, 1.0);
                if (--timer <= 0) {
                    current = order[moveIndex++ % order.length];
                    windUp(level, 40);
                }
                break;

            case WINDUP:
                hover(level, CRUISE, 0.2);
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
                // Resting, it glides low: the best time to hit it
                hover(level, LOW, 0.6);
                if (--timer <= 0) {
                    state = MOVE;
                    timer = enraged() ? 40 : 70;
                }
                break;
        }

        x = Math.max(arenaLeft(level), Math.min(arenaRight(level) - w, x));
        y = Math.max(40, Math.min(level.terrain.topAt(centerX()) - h - 6, y));
    }

    private void attack(PlanetLevel level, double dx) {

        Explorer p = level.explorer;
        Terrain t = level.terrain;

        switch (current) {

            case STRIKE: {
                hover(level, CRUISE, 0.3);
                int count = enraged() ? 5 : 3;
                if (timer % 12 == 1 && step < count) {
                    double lx = (step == 0) ? p.centerX()
                              : arenaLeft(level) + 40 + random.nextDouble() * (Terrain.ARENA_WIDTH - 96);
                    PlanetShot s = new PlanetShot(PlanetShot.Kind.LIGHTNING, false, lx, 0, 0, 0, damage(24), bolt);
                    s.delay = enraged() ? 32 : 42;
                    s.groundShadowY = t.topAt(lx);
                    level.shots.add(s);
                    level.sound(SoundManager.Sfx.CHARGE);
                    step++;
                }
                if (step >= count && timer > count * 12 + 40) {
                    rest(55);
                }
                break;
            }

            case SWOOP: {
                double ground = t.topAt(centerX());
                if (step == 0) {
                    // It folds its wings and dives at where you are
                    double tx = p.centerX() - centerX();
                    double ty = (ground - h - 14) - y;
                    double len = Math.max(1, Math.hypot(tx, ty));
                    double speed = enraged() ? 9.5 : 8;
                    vx = tx / len * speed;
                    vy = ty / len * speed;
                    facingRight = vx > 0;
                    step = 1;
                    level.sound(SoundManager.Sfx.BOOST);
                }
                x += vx;
                y += vy;
                if (step == 1 && (y + h >= ground - 16 || timer > 70)) {
                    step = 2;                   // skims the ground and climbs away
                    vy = 0;
                    level.dust(centerX(), ground, 10);
                }
                if (step == 2) {
                    vy = Math.max(-6, vy - 0.3);
                    if (timer % 4 == 0 && y + h > ground - 40) {
                        level.dust(centerX(), ground, 2);
                    }
                    if (y <= CRUISE || timer > 160) {
                        rest(55);
                    }
                }
                break;
            }

            case GUST: {
                hover(level, CRUISE + 20, 0.1);
                if (step == 0) {
                    gustDir = dx > 0 ? 1 : -1;
                    facingRight = gustDir > 0;
                    step = 1;
                    level.sound(SoundManager.Sfx.BOOST);
                }
                level.gust(gustDir * (enraged() ? 3.0 : 2.4), 2);
                if (timer % 30 == 0 && timer <= 90) {
                    dart(level, 0);
                }
                if (timer > 110) {
                    rest(50);
                }
                break;
            }

            case DARTS: {
                hover(level, CRUISE, 0.2);
                if (timer == 6) {
                    int n = enraged() ? 7 : 5;
                    for (int k = 0; k < n; k++) {
                        dart(level, (k - (n - 1) / 2.0) * 0.13);
                    }
                    level.sound(SoundManager.Sfx.SHOOT);
                }
                if (timer > 30) {
                    rest(45);
                }
                break;
            }

            default:
                rest(40);
                break;
        }
    }

    /** A dart fired at you (turned by "spread" radians). */
    private void dart(PlanetLevel level, double spread) {
        Explorer p = level.explorer;
        double a = Math.atan2(p.centerY() - (y + h), p.centerX() - centerX()) + spread;
        level.shots.add(new PlanetShot(PlanetShot.Kind.SPIT, false, centerX(), y + h - 6,
                                       Math.cos(a) * 6, Math.sin(a) * 6, damage(13), bolt));
    }

    @Override
    BufferedImage portrait() {
        return frames[0];
    }

    @Override
    void draw(Graphics2D g, int camX, int tickNow) {

        // Its shadow on the ground shows where it is
        int ground = Terrain.ARENA_FLOOR;
        double height = Math.max(0, ground - (y + h));
        int sw0 = (int) Math.max(30, 140 - height * 0.35) / 4 * 4;
        g.setColor(new Color(0, 0, 0, (int) Math.max(30, 110 - height * 0.3)));
        g.fillRect((int) Math.round(centerX()) - camX - sw0 / 2, ground - 2, sw0, 4);

        boolean gusting = state == ATTACK && current == Attack.GUST;
        BufferedImage img = frames[frameIndex(true, gusting ? 4 : 10)];
        int sw = img.getWidth() * SCALE;
        int sh = img.getHeight() * SCALE;
        double foot = centerY() + sh / 2.0;

        // Its long tail, waving behind it
        int dir = facingRight ? -1 : 1;
        g.setColor(UI.mix(Biome.turn(planet.creature(), 0.3), Color.BLACK, 0.4));
        for (int k = 0; k < 16; k++) {
            int tx = (int) Math.round(centerX() + dir * (sw / 2.0 - 8 + k * 6)) - camX;
            int ty = (int) Math.round(centerY() + Math.sin(tick * 0.15 + k * 0.5) * (2 + k * 0.6));
            g.fillRect(tx - 2, ty - 2, 4, 4);
        }
        g.setColor(bolt);
        g.fillRect((int) Math.round(centerX() + dir * (sw / 2.0 + 90)) - camX - 3,
                   (int) Math.round(centerY() + Math.sin(tick * 0.15 + 8) * 11) - 3, 6, 6);

        drawAura(g, camX, (int) Math.round(centerX()) - sw / 2, (int) Math.round(foot) - sh, sw, sh);
        drawSprite(g, img, SCALE, camX, centerX(), foot, 1f);
    }
}
