package starlightrescue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;

/**
 * The Sand Wyrm (Expedition mode, see PlanetBoss): a long armoured worm that lives
 * under the arena floor. Underground, shots cannot reach it; a trail of dust shows
 * where it is tunnelling.
 *
 *   TUNNEL  - it burrows after you (when enraged, the ground quakes and rocks fall)
 *   RUMBLE  - the ground cracks and shakes where it is about to come out: move!
 *   ERUPT   - it bursts out in a great arc, rocks flying, and dives back in
 *   SURFACE - every other time it rears up out of the ground a little way off and
 *             stays, spitting rocks at you: your chance to hit it hard
 *
 * Its body follows the path its head took, so it curves like a real worm.
 */
final class SandWyrm extends PlanetBoss {

    private enum Phase { TUNNEL, RUMBLE, ERUPT, SURFACE, SINK }

    private static final int SCALE = 6;
    private static final int SEGMENTS = 8;
    private static final int GAP = 6;                   // ticks of the head's path between segments
    private static final int HISTORY = SEGMENTS * GAP + 1;

    private final BufferedImage[] head;
    private final BufferedImage[] segment;
    private final Color rock;
    private final double[] pathX = new double[HISTORY];  // where the head's centre has been (newest first)
    private final double[] pathY = new double[HISTORY];
    private Phase phase = Phase.RUMBLE;
    private int phaseTimer;
    private int dives;

    SandWyrm(Planet planet, double x, int blasterTotal) {

        super(Type.SAND_WYRM, planet, x, Terrain.ARENA_FLOOR + 70, 60, 54, blasterTotal);
        Color body = Biome.turn(planet.surface(), 0.15);
        Color glowing = planet.hazard();
        head = MonsterArt.frames("wyrmh/" + planet.seed, MonsterArt.WYRM_HEAD_A, MonsterArt.WYRM_HEAD_B, body, glowing, glowing);
        segment = MonsterArt.frames("wyrms/" + planet.seed, MonsterArt.WYRM_SEGMENT, MonsterArt.WYRM_SEGMENT, body, glowing, glowing);
        rock = planet.farHills();
        for (int i = 0; i < HISTORY; i++) {
            pathX[i] = centerX();
            pathY[i] = centerY();
        }
    }

    /** It arrives from below: the ground rumbles, then it bursts out. */
    @Override
    protected void enter(PlanetLevel level) {
        entered = true;
        phase = Phase.RUMBLE;
        phaseTimer = 0;
        level.shake(20);
    }

    @Override
    boolean vulnerable() {
        return entered && (phase == Phase.ERUPT || phase == Phase.SURFACE || phase == Phase.SINK);
    }

    @Override
    String status() {
        if (phase == Phase.TUNNEL || phase == Phase.RUMBLE) {
            return "BURROWED";
        }
        if (phase == Phase.SURFACE) {
            return "SURFACED - STRIKE NOW";
        }
        return super.status();
    }

    /** Its head and the parts of its body above the ground. */
    private boolean overlaps(Rectangle r) {
        int ground = Terrain.ARENA_FLOOR;
        Rectangle headBox = bounds();
        if (headBox.y < ground - 8 && headBox.intersects(r)) {
            return true;
        }
        for (int k = 1; k <= SEGMENTS; k++) {
            double sx = pathX[k * GAP];
            double sy = pathY[k * GAP];
            if (sy < ground - 8) {
                int size = segmentSize(k) - 10;
                if (new Rectangle((int) (sx - size / 2.0), (int) (sy - size / 2.0), size, size).intersects(r)) {
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    boolean hitBy(Rectangle shot) {
        return vulnerable() && overlaps(shot);
    }

    @Override
    boolean touches(Rectangle r) {
        return (phase == Phase.ERUPT || phase == Phase.SURFACE) && overlaps(r);
    }

    private static int segmentSize(int k) {
        return k > SEGMENTS - 2 ? 40 : 50;
    }

    @Override
    protected void act(PlanetLevel level) {

        Explorer p = level.explorer;
        int ground = level.terrain.topAt(centerX());
        double dx = p.centerX() - centerX();
        phaseTimer++;

        switch (phase) {

            case TUNNEL: {
                // Burrowing after you (a trail of dust on the surface). It bursts out under you,
                // but when it means to rear up and stay, it comes up a little way off
                if (dives % 2 == 1) {
                    double middle = level.terrain.arenaX + Terrain.ARENA_WIDTH / 2.0;
                    dx = (p.centerX() + (p.centerX() > middle ? -230 : 230)) - centerX();
                }
                vx = Math.abs(dx) < 8 ? 0 : Math.signum(dx) * (enraged() ? 4.2 : 3.2);
                x += vx;
                y += (ground + 70 - y) * 0.2;
                if (Math.abs(vx) > 0.5) {
                    facingRight = vx > 0;
                }
                if (tick % 3 == 0) {
                    level.dust(centerX(), ground, 2);
                }
                if (enraged() && phaseTimer % 90 == 45) {
                    quake(level);
                }
                if (phaseTimer > (enraged() ? 70 : 100) || (Math.abs(dx) < 16 && phaseTimer > 40)) {
                    phase = Phase.RUMBLE;
                    phaseTimer = 0;
                    level.sound(SoundManager.Sfx.WARNING);
                }
                break;
            }

            case RUMBLE:
                // The ground cracks and shakes where it will come out
                if (phaseTimer % 6 == 0) {
                    level.dust(centerX() + random.nextInt(40) - 20, ground, 3);
                    level.shake(4);
                }
                if (phaseTimer >= (enraged() ? 30 : 44)) {
                    level.sound(SoundManager.Sfx.BIG_EXPLODE);
                    level.shake(16);
                    spray(level, ground, enraged() ? 6 : 4);
                    phaseTimer = 0;
                    if (dives % 2 == 1) {
                        phase = Phase.SURFACE;      // every other time it stays up
                        y = ground + 10;
                        facingRight = dx > 0;
                    } else {
                        phase = Phase.ERUPT;
                        vy = -14.5;
                        vx = (dx >= 0 ? 1 : -1) * 2.6;
                        facingRight = vx > 0;
                        y = ground;
                    }
                }
                break;

            case ERUPT:
                vy += 0.42;
                x += vx;
                y += vy;
                if (vy > 0 && y > ground + 10) {
                    // Back into the ground
                    level.shake(10);
                    level.sound(SoundManager.Sfx.EXPLODE);
                    spray(level, ground, 3);
                    dives++;
                    phase = Phase.TUNNEL;
                    phaseTimer = 0;
                }
                break;

            case SURFACE: {
                // Reared up out of the ground, spitting rocks at you
                y += (ground - h - 100 - y) * 0.15;
                facingRight = dx > 0;
                int every = enraged() ? 44 : 60;
                if (phaseTimer > 24 && phaseTimer % every == 0) {
                    int n = enraged() ? 4 : 3;
                    for (int k = 0; k < n; k++) {
                        double tx = p.centerX() + (k - (n - 1) / 2.0) * 40;
                        lob(level, centerX() + (facingRight ? 24 : -24), y + 30, tx, level.terrain.topAt(tx) - 8,
                            40, damage(15), rock);
                    }
                    level.sound(SoundManager.Sfx.CHARGE);
                }
                if (phaseTimer > (enraged() ? 150 : 190)) {
                    phase = Phase.SINK;
                    phaseTimer = 0;
                }
                break;
            }

            default: // SINK
                y += 4;
                if (y > ground + 60) {
                    dives++;
                    phase = Phase.TUNNEL;
                    phaseTimer = 0;
                }
                break;
        }

        x = Math.max(arenaLeft(level), Math.min(arenaRight(level) - w, x));

        if (phase == Phase.SURFACE || phase == Phase.SINK) {
            // Reared up: its body stands in a swaying column down into the ground
            for (int i = 0; i < HISTORY; i++) {
                pathX[i] = centerX() + Math.sin(tick * 0.08 - i * 0.12) * (2 + i * 0.25);
                pathY[i] = centerY() + 16 + i * 36.0 / GAP;
            }
            return;
        }

        // The body follows where the head has been
        System.arraycopy(pathX, 0, pathX, 1, HISTORY - 1);
        System.arraycopy(pathY, 0, pathY, 1, HISTORY - 1);
        pathX[0] = centerX();
        pathY[0] = centerY();
    }

    /** Rocks thrown up out of the ground, both ways. */
    private void spray(PlanetLevel level, int ground, int count) {
        for (int k = 0; k < count; k++) {
            int dir = (k % 2 == 0) ? 1 : -1;
            double tx = centerX() + dir * (70 + random.nextInt(170));
            lob(level, centerX(), ground - 10, tx, level.terrain.topAt(tx) - 8, 34 + random.nextInt(14), damage(13), rock);
        }
        level.dust(centerX(), ground, 16);
    }

    /** The ground quakes: rocks fall from above (their shadows show where). */
    private void quake(PlanetLevel level) {
        for (int k = 0; k < 4; k++) {
            double rx = arenaLeft(level) + 40 + random.nextDouble() * (Terrain.ARENA_WIDTH - 96);
            if (k == 0) {
                rx = level.explorer.centerX();
            }
            PlanetShot r = new PlanetShot(PlanetShot.Kind.ROCK, false, rx, -30, 0, 2, damage(14), rock);
            r.delay = 34 + k * 8;
            r.groundShadowY = level.terrain.topAt(rx);
            level.shots.add(r);
        }
        level.shake(12);
    }

    @Override
    BufferedImage portrait() {
        return head[0];
    }

    @Override
    void draw(Graphics2D g0, int camX, int tickNow) {

        int ground = Terrain.ARENA_FLOOR;

        // Underground: a moving bump of earth, or cracks where it will burst out
        if (phase == Phase.TUNNEL || phase == Phase.RUMBLE) {
            int cx = (int) Math.round(centerX()) - camX;
            Color dirt = planet.surface();
            if (phase == Phase.TUNNEL) {
                g0.setColor(UI.mix(dirt, Color.BLACK, 0.2));
                g0.fillRect(cx - 20, ground - 8, 40, 8);
                g0.fillRect(cx - 12, ground - 12, 24, 4);
            } else {
                int alpha = (tick % 6 < 3) ? 230 : 140;
                g0.setColor(UI.alpha(glow, alpha));
                g0.fillRect(cx - 30, ground - 2, 60, 2);
                g0.fillRect(cx - 18, ground - 6, 4, 4);
                g0.fillRect(cx + 10, ground - 6, 4, 4);
                g0.fillRect(cx - 2, ground - 10, 4, 8);
            }
            return;
        }

        // Above ground: only what is above the surface shows
        Graphics2D g = (Graphics2D) g0.create();
        g.clipRect(0, -400, GamePanel.SCREEN_WIDTH, ground + 400 + 2);
        int flash = frameIndex(false, 10) >= 2 ? 2 : 0;
        for (int k = SEGMENTS; k >= 1; k--) {
            double sx = pathX[k * GAP];
            double sy = pathY[k * GAP];
            int size = segmentSize(k);
            BufferedImage img = segment[flash];
            int sc = size == 50 ? SCALE : SCALE - 1;
            drawSprite(g, img, sc, camX, sx, sy + img.getHeight() * sc / 2.0, 1f);
        }
        boolean open = phase == Phase.ERUPT || (phase == Phase.SURFACE && phaseTimer % 48 < 14);
        BufferedImage img = head[(open ? 0 : 1) + flash];
        int sw = img.getWidth() * SCALE;
        int sh = img.getHeight() * SCALE;
        drawAura(g, camX, (int) Math.round(centerX()) - sw / 2, (int) Math.round(centerY()) - sh / 2, sw, sh);
        drawSprite(g, img, SCALE, camX, centerX(), centerY() + sh / 2.0, 1f);
        g.dispose();

        // Earth broken open where it comes out of the ground
        g0.setColor(UI.mix(planet.surface(), Color.BLACK, 0.3));
        int hx = (int) Math.round(pathX[HISTORY - 1]) - camX;
        if (phase == Phase.SURFACE || phase == Phase.SINK) {
            hx = (int) Math.round(centerX()) - camX;
        }
        g0.fillRect(hx - 34, ground - 4, 68, 6);
    }
}
