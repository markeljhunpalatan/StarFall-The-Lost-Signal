package starlightrescue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The Crystal Colossus (Expedition mode, see PlanetBoss): a slow stone giant covered in
 * crystal armour, and the hardest hitter of all.
 *
 * While its armour holds, shots chip the crystal and barely touch the giant. Break the
 * armour and it is stunned for a few seconds, taking extra damage; then the crystals
 * grow back (but not all the way).
 *
 *   SHARDS - throws fans of crystal shards at you
 *   SPIKES - a line of crystal spikes bursts from the ground towards you (both ways
 *            when enraged): the cracks glow first
 *   SLAM   - leaps and lands: shockwaves both ways, and spikes where it lands
 */
final class CrystalColossus extends PlanetBoss {

    enum Attack { SHARDS, SPIKES, SLAM }

    private static final int SCALE = 7;
    private static final int STUN_TICKS = 220;

    private final BufferedImage[] armoured;
    private final BufferedImage[] bare;
    private final Attack[] order;
    private final Color crystal;
    private final int maxArmor;
    private int armor;
    private int stunned;
    private boolean shattered;          // the armour just broke (handled on its next tick)
    private Attack current = Attack.SHARDS;
    private int moveIndex;

    CrystalColossus(Planet planet, double x, int blasterTotal) {

        super(Type.CRYSTAL_COLOSSUS, planet, x, -240, 18 * SCALE - 20, 18 * SCALE - 4, blasterTotal);
        Color stone = UI.mix(planet.farHills(), new Color(120, 118, 130), 0.55);
        crystal = UI.mix(planet.hazard(), new Color(170, 240, 255), 0.45);
        armoured = MonsterArt.frames("colossus/" + planet.seed, MonsterArt.COLOSSUS_A, MonsterArt.COLOSSUS_B,
                                     stone, planet.hazard(), crystal);
        bare = MonsterArt.frames("colossusb/" + planet.seed, MonsterArt.COLOSSUS_A, MonsterArt.COLOSSUS_B,
                                 stone, planet.hazard(), new Color(60, 58, 70));
        maxArmor = (int) Math.round(maxHealth * 0.35);
        armor = maxArmor;

        List<Attack> all = new ArrayList<>(java.util.Arrays.asList(Attack.values()));
        Collections.shuffle(all, random);
        order = all.toArray(new Attack[0]);
    }

    @Override
    int armor() {
        return armor;
    }

    @Override
    int maxArmor() {
        return maxArmor;
    }

    boolean stunned() {
        return stunned > 0;
    }

    @Override
    String status() {
        if (stunned > 0) {
            return "STUNNED - STRIKE NOW";
        }
        return super.status();
    }

    /** The armour soaks up shots (a fifth gets through); once it breaks, every hit lands - harder while stunned. */
    @Override
    void takeHit(int damage) {
        if (armor > 0) {
            armor -= damage;
            health -= Math.max(1, (int) Math.round(damage * 0.2));
            hurtFlash = Math.max(hurtFlash, 2);
            if (armor <= 0) {
                armor = 0;
                shattered = true;
            }
        } else {
            hurt(stunned > 0 ? (int) Math.round(damage * 1.5) : damage);
        }
    }

    @Override
    protected void act(PlanetLevel level) {

        Terrain t = level.terrain;
        double dx = level.explorer.centerX() - centerX();

        if (shattered) {
            shattered = false;
            stunned = STUN_TICKS;
            state = REST;
            vx = 0;
            level.sound(SoundManager.Sfx.SHIELD_BREAK);
            level.shake(22);
            level.burst(centerX(), centerY(), crystal, 40);
            level.announce("ARMOUR SHATTERED", "It's stunned - hit it now!", 120);
        }

        if (stunned > 0) {
            stunned--;
            vx = 0;
            moveOn(t);
            if (stunned == 0) {
                // The crystals grow back, but not all the way
                armor = (int) Math.round(maxArmor * (enraged() ? 0.6 : 0.5));
                level.burst(centerX(), y + 20, crystal, 16);
                level.sound(SoundManager.Sfx.UPGRADE);
                rest(30);
            }
            keepInArena(level);
            return;
        }

        switch (state) {

            case MOVE:
                vx = Math.abs(dx) > 160 ? Math.signum(dx) * (enraged() ? 0.85 : 0.55) : 0;
                facingRight = dx > 0;
                moveOn(t);
                if (--timer <= 0) {
                    current = order[moveIndex++ % order.length];
                    windUp(level, 44);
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
                    timer = enraged() ? 45 : 75;
                }
                break;
        }

        keepInArena(level);
    }

    private void attack(PlanetLevel level, double dx) {

        Terrain t = level.terrain;
        Explorer p = level.explorer;

        switch (current) {

            case SHARDS: {
                vx = 0;
                moveOn(t);
                if (timer == 1 || timer == 22) {
                    int n = enraged() ? 7 : 5;
                    double base = Math.atan2(p.centerY() - (y + 40), p.centerX() - centerX());
                    for (int k = 0; k < n; k++) {
                        double a = base + (k - (n - 1) / 2.0) * 0.14;
                        level.shots.add(new PlanetShot(PlanetShot.Kind.SPIT, false, centerX(), y + 40,
                                                       Math.cos(a) * 6.5, Math.sin(a) * 6.5, damage(15), crystal));
                    }
                    level.sound(SoundManager.Sfx.LASER);
                }
                if (timer > 40) {
                    rest(55);
                }
                break;
            }

            case SPIKES: {
                vx = 0;
                moveOn(t);
                if (timer == 1) {
                    int dirs = enraged() ? 2 : 1;
                    int toward = dx >= 0 ? 1 : -1;
                    for (int d = 0; d < dirs; d++) {
                        int dir = (d == 0) ? toward : -toward;
                        for (int k = 0; k < 7; k++) {
                            double sx = centerX() + dir * (w / 2.0 + 30 + k * 54);
                            if (sx < arenaLeft(level) + 10 || sx > arenaRight(level) - 10) {
                                break;
                            }
                            spike(level, sx, 24 + k * 7);
                        }
                    }
                    level.sound(SoundManager.Sfx.CHARGE);
                }
                if (timer > 80) {
                    rest(55);
                }
                break;
            }

            case SLAM:
                vx = 0;
                if (step == 0) {
                    vy = -10;
                    vx = 0;
                    step = 1;
                    timer = 0;
                }
                moveOn(t);
                if (step == 1 && onGround && timer > 4) {
                    for (int dir = -1; dir <= 1; dir += 2) {
                        wave(level, centerX() + dir * (w / 2.0), dir, enraged() ? 6.5 : 5.4, damage(20));
                        spike(level, centerX() + dir * (w / 2.0 + 40), 16);
                    }
                    level.shake(22);
                    level.dust(centerX(), y + h, 20);
                    level.sound(SoundManager.Sfx.BIG_EXPLODE);
                    step = 2;
                    rest(65);
                }
                break;

            default:
                rest(40);
                break;
        }
    }

    private void spike(PlanetLevel level, double sx, int delay) {
        PlanetShot s = new PlanetShot(PlanetShot.Kind.SPIKE, false, sx, level.terrain.topAt(sx), 0, 0, damage(20), crystal);
        s.delay = delay;
        s.groundShadowY = level.terrain.topAt(sx);
        level.shots.add(s);
    }

    @Override
    BufferedImage portrait() {
        return armoured[0];
    }

    @Override
    void draw(Graphics2D g, int camX, int tickNow) {

        boolean walking = Math.abs(vx) > 0.2 || !onGround;
        BufferedImage[] set = armor > 0 ? armoured : bare;
        BufferedImage img = set[frameIndex(walking, 14)];
        int sw = img.getWidth() * SCALE;
        int sh = img.getHeight() * SCALE;
        int sx = (int) Math.round(centerX()) - sw / 2;
        int sy = (int) Math.round(y + h) - sh;
        drawAura(g, camX, sx, sy, sw, sh);
        drawSprite(g, img, SCALE, camX, centerX(), y + h + 2, 1f);

        // Stunned: sparks circle its head
        if (stunned > 0) {
            for (int k = 0; k < 3; k++) {
                double a = tick * 0.12 + k * Math.PI * 2 / 3;
                int px = (int) Math.round(centerX() + Math.cos(a) * 40) - camX;
                int py = (int) Math.round(y - 4 + Math.sin(a) * 8);
                g.setColor(UI.GOLD);
                g.fillRect(px - 3, py - 1, 6, 2);
                g.fillRect(px - 1, py - 3, 2, 6);
            }
        }
    }
}
