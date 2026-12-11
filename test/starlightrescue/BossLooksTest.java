package starlightrescue;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/**
 * The ship bosses' looks: the Assault's blades heat up only while it charges, the Battery's
 * turrets follow your ship and fire the way they point, and every ship boss draws without
 * trouble in each version, with and without an energy shield. BossLooksTest <dir>
 */
public class BossLooksTest {

    static final int ASSAULT = 0;
    static final int BATTERY = 1;
    static final int CARRIER = 2;

    /** A battle against a ship boss of this hull and version, waited out until it has flown in. */
    static GamePanel fight(int design, int version, double power) {

        GamePanel g = Shots.battle(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.MODERATE);
        g.enemies.clear();
        g.boss = new Boss(design, 100000, "TEST", 1, version);
        g.boss.scaleToShip(power);
        for (int i = 0; i < 600 && g.boss.isEntering(); i++) {
            quiet(g);
            g.step();
        }
        return g;
    }

    /** No aliens, no damage to the ship. */
    static void quiet(GamePanel g) {
        g.enemies.clear();
        g.spawnCooldown = 9999;
        g.damageCooldown = 99;
        g.lives = 9;
        g.shooting = false;
    }

    /** Puts the ship this many pixels above (or below, if negative) the boss's middle, and holds it there. */
    static void hold(GamePanel g, int above) {
        int y = (int) (g.boss.getBounds().getCenterY()) - above - g.player.getBounds().height / 2;
        y = Math.max(40, Math.min(GamePanel.SCREEN_HEIGHT - 80, y));
        g.player.placeAt(80, y);
    }

    public static void main(String[] a) throws Exception {
        Shots.requireFolder(a);

        // ----- Battery: the turrets follow the ship -----
        GamePanel up = fight(1, BATTERY, 0.3);
        for (int i = 0; i < 90; i++) {
            quiet(up);
            hold(up, 220);
            up.enemyBullets.clear();
            up.step();
        }
        Shots.check(up.boss.turretAim(0) > Math.PI + 0.1 && up.boss.turretAim(1) > Math.PI + 0.1,
                    "with the ship above it, both turrets turn up toward it (" + aim(up.boss) + ")");
        Shots.check(up.boss.turretAim(0) <= Math.PI + Boss.TURRET_ARC + 1e-9,
                    "but no further than their arc (" + String.format("%.2f", Boss.TURRET_ARC) + " either way)");

        GamePanel down = fight(1, BATTERY, 0.3);
        for (int i = 0; i < 90; i++) {
            quiet(down);
            hold(down, -220);
            down.enemyBullets.clear();
            down.step();
        }
        Shots.check(down.boss.turretAim(0) < up.boss.turretAim(0) - 0.2 && down.boss.turretAim(1) < up.boss.turretAim(1) - 0.2,
                    "with the ship below it, both turn further down (" + aim(down.boss) + ")");
        for (GamePanel g : new GamePanel[]{up, down}) {
            for (int t = 0; t < 2; t++) {
                double want = wanted(g, t);
                Shots.check(Math.abs(g.boss.turretAim(t) - want) < 0.08, (t == 0 ? "the top" : "the bottom") + " turret points at the ship"
                            + (g == up ? " above" : " below") + " (" + String.format("%.2f, the ship is at %.2f", g.boss.turretAim(t), want) + ")");
            }
        }

        double most = 0;
        for (int i = 0; i < 6; i++) {
            double before = down.boss.turretAim(0);
            quiet(down);
            hold(down, 220);
            down.step();
            most = Math.max(most, Math.abs(down.boss.turretAim(0) - before));
        }
        Shots.check(most > 0.01 && most <= 0.051, "they turn at their own pace, not in one jump (at most "
                    + String.format("%.3f", most) + " a tick)");

        // ----- Battery: they flash and fire the way they point -----
        int volleys = 0;
        int wrongWay = 0;
        Set<BossBullet> known = Collections.newSetFromMap(new IdentityHashMap<>());
        for (int i = 0; i < 900 && volleys < 4; i++) {
            quiet(up);
            hold(up, 180);
            known.addAll(up.enemyBullets);
            up.step();
            if (up.boss.muzzleFlash() >= 0.99) {
                List<BossBullet> fresh = new ArrayList<>();
                for (BossBullet b : up.enemyBullets) {
                    if (!known.contains(b)) {
                        fresh.add(b);
                    }
                }
                volleys++;
                int upward = 0;
                for (BossBullet b : fresh) {
                    if (b.getVy() < -0.2) {
                        upward++;
                    }
                }
                if (upward < 2) {
                    wrongWay++;
                    System.out.println("    a volley with " + fresh.size() + " new shots, " + upward + " going up");
                }
            }
        }
        Shots.check(volleys >= 3, "the turrets fire (with a muzzle flash) every other volley (" + volleys + " seen)");
        Shots.check(wrongWay == 0, "and their shots fly up toward the ship, the way the barrels point (" + wrongWay + " volleys didn't)");

        // ----- Assault: the blades glow only for a charge -----
        GamePanel as = fight(1, ASSAULT, 0.3);
        double idle = as.boss.bladeHeat();
        double peak = 0;
        double rising = -1;
        boolean steady = true;
        double last = 0;
        boolean charged = false;
        for (int i = 0; i < 2400 && !(charged && as.boss.bladeHeat() == 0); i++) {
            quiet(as);
            hold(as, 0);
            as.enemyBullets.clear();
            as.step();
            double h = as.boss.bladeHeat();
            if (h > 0 && !charged) {
                charged = true;
            }
            if (charged && rising < 0 && h > 0.45 && h < 0.55) {
                rising = h;
            }
            if (charged && h < last - 0.2 && last < 1.0) {
                steady = false;                   // it should only cool after blazing, not flicker
            }
            peak = Math.max(peak, h);
            last = h;
        }
        Shots.check(idle == 0, "an Assault's blades are cool before it charges");
        Shots.check(charged && rising > 0, "they heat up as it winds up a charge (half hot at " + String.format("%.2f", rising) + ")");
        Shots.check(peak >= 0.99, "and blaze as it charges (" + String.format("%.2f", peak) + ")");
        Shots.check(steady && as.boss.bladeHeat() == 0, "then cool off again");

        GamePanel other = fight(1, BATTERY, 0.3);
        boolean cold = true;
        for (int i = 0; i < 1200; i++) {
            quiet(other);
            other.enemyBullets.clear();
            other.step();
            cold &= other.boss.bladeHeat() == 0;
        }
        Shots.check(cold, "a Battery's moves never heat blades it doesn't have");

        // ----- Every ship boss draws in every version, shielded or not, through its moves -----
        BufferedImage img = new BufferedImage(GamePanel.SCREEN_WIDTH, GamePanel.SCREEN_HEIGHT, BufferedImage.TYPE_INT_ARGB);
        int drawn = 0;
        String broke = null;
        for (int design = 0; design < 5 && broke == null; design++) {
            for (int version = 0; version < 3 && broke == null; version++) {
                for (double power : new double[]{0.3, 0.95}) {
                    GamePanel g = fight(design, version, power);
                    try {
                        for (int i = 0; i < 700; i++) {
                            quiet(g);
                            g.enemyBullets.clear();
                            g.step();
                            if (i % 7 == 0) {
                                Graphics2D gr = img.createGraphics();
                                g.boss.draw(gr);
                                gr.dispose();
                                drawn++;
                            }
                        }
                    } catch (RuntimeException e) {
                        broke = "hull " + design + ", version " + version + ": " + e;
                        e.printStackTrace(System.out);
                        break;
                    }
                }
            }
        }
        Shots.check(broke == null, "all 5 hulls x 3 versions draw through their moves, with and without a shield ("
                    + drawn + " pictures" + (broke == null ? "" : "; " + broke) + ")");

        // A picture of each new look in a real battle
        if (a.length > 0) {
            new java.io.File(a[0]).mkdirs();
            Shots.save(Shots.paint(up), a[0] + "/battery.png");
            Shots.save(Shots.paint(fight(1, ASSAULT, 0.95)), a[0] + "/assault-shielded.png");
        }

        System.out.println(Shots.fails == 0 ? "ALL PASSED" : (Shots.fails + " FAILED"));
        System.exit(Shots.fails == 0 ? 0 : 1);
    }

    /** Where a turret should point to face the ship (within its arc), worked out from the real positions. */
    static double wanted(GamePanel g, int turret) throws Exception {

        java.lang.reflect.Field tier = Boss.class.getDeclaredField("tier");
        java.lang.reflect.Field tick = Boss.class.getDeclaredField("tick");
        tier.setAccessible(true);
        tick.setAccessible(true);
        java.awt.Rectangle r = g.boss.getBounds();
        double[] frame = BossArt.frame(1, tier.getInt(g.boss), r.x, r.y, r.width, r.height, tick.getInt(g.boss));
        double[] pivot = BossArt.turretPivot(frame, turret);
        double want = Math.atan2(g.player.getCenterY() - pivot[1], g.player.getBounds().x + 20 - pivot[0]);
        if (want < 0) {
            want += Math.PI * 2;
        }
        return Math.max(Math.PI - Boss.TURRET_ARC, Math.min(Math.PI + Boss.TURRET_ARC, want));
    }

    static String aim(Boss b) {
        return String.format("%.2f and %.2f, straight ahead is %.2f", b.turretAim(0), b.turretAim(1), Math.PI);
    }
}
