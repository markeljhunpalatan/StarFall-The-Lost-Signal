package starlightrescue;

import java.util.EnumSet;
import java.util.Set;

/**
 * The warships' newer moves, one for each version: the Assault's BLADE STORM (blades that
 * fly out and loop back), the Battery's ARTILLERY (targets, then shells that land on them)
 * and the Carrier's MIRROR SHIELD (no damage gets through, and shots bounce back).
 * WarshipMovesTest <dir>
 */
public class WarshipMovesTest {

    static final int ASSAULT = BossLooksTest.ASSAULT;
    static final int BATTERY = BossLooksTest.BATTERY;
    static final int CARRIER = BossLooksTest.CARRIER;

    /** Every special move a lone boss of this hull and version uses in a long fight. */
    static Set<Boss.Move> movesOf(int design, int version) {
        Boss b = new Boss(design, 1_000_000, "TEST", 1, version);
        Set<Boss.Move> seen = EnumSet.noneOf(Boss.Move.class);
        for (int t = 0; t < 9000; t++) {
            b.update(GamePanel.PLAY_BOTTOM, 300);
            b.attack(120, 300);
            if (b.getMove() != Boss.Move.NONE) seen.add(b.getMove());
        }
        return seen;
    }

    static int count(GamePanel g, BossBullet.Style style) {
        int n = 0;
        for (BossBullet b : g.enemyBullets) if (b.getStyle() == style) n++;
        return n;
    }

    /** The ship's middle at (x, y). */
    static void placeShip(GamePanel g, int x, int y) {
        g.player.placeAt(x - g.player.getBounds().width / 2, y - g.player.getBounds().height / 2);
    }

    public static void main(String[] a) throws Exception {
        Shots.requireFolder(a);
        String dir = a[0];

        // ----- Each version uses its new move, as well as its old ones -----
        for (int design = 0; design < Boss.GOLEM; design++) {
            Set<Boss.Move> as = movesOf(design, ASSAULT);
            Set<Boss.Move> ba = movesOf(design, BATTERY);
            Set<Boss.Move> ca = movesOf(design, CARRIER);
            Shots.check(as.containsAll(EnumSet.of(Boss.Move.CHARGE, Boss.Move.BLADES, Boss.Move.MISSILES))
                     && ba.containsAll(EnumSet.of(Boss.Move.RING, Boss.Move.ARTILLERY, Boss.Move.LASER))
                     && ca.containsAll(EnumSet.of(Boss.Move.DRONES, Boss.Move.MIRROR, Boss.Move.SWARM, Boss.Move.BLINK)),
                     Boss.defaultName(design) + ": Assault " + as + ", Battery " + ba + ", Carrier " + ca);
        }
        Set<Boss.Move> golem = movesOf(Boss.GOLEM, 0);
        Shots.check(!golem.contains(Boss.Move.BLADES) && !golem.contains(Boss.Move.ARTILLERY) && !golem.contains(Boss.Move.MIRROR),
                    "the golem keeps its own four moves " + golem);

        // ----- BLADE STORM: a blade flies out to the apex and loops back home -----
        BossBullet blade = BossBullet.blade(620, 300, 150, 260, 70, Boss.BLADE_TRIP);
        double minX = 9999;
        double farY = 0;
        int life = 0;
        while (!blade.isExpired() && life < 400) {
            blade.update(Double.NaN, Double.NaN);
            if (blade.getCenterX() < minX) { minX = blade.getCenterX(); farY = blade.getCenterY(); }
            life++;
        }
        Shots.check(Math.abs(minX - 150) < 6 && Math.abs(farY - 260) < 6, "a blade reaches the spot it was aimed at (" + (int) minX + "," + (int) farY + ")");
        Shots.check(Math.abs(blade.getCenterX() - 620) < 6 && Math.abs(blade.getCenterY() - 300) < 6 && life == Boss.BLADE_TRIP,
                    "then loops back to the ship and is caught (" + blade.getCenterX() + "," + blade.getCenterY() + " after " + life + " ticks)");
        double[] out = blade.bladeAt(Boss.BLADE_TRIP * 0.25);
        double[] back = blade.bladeAt(Boss.BLADE_TRIP * 0.75);
        Shots.check(Math.abs(out[0] - back[0]) < 20 && Math.abs(out[1] - back[1]) > 60,
                    "going out and coming back it passes on different sides (" + (int) out[1] + " vs " + (int) back[1] + ")");
        Shots.check(!blade.isDestroyable(), "blades can't be shot down");

        GamePanel as = BossLooksTest.fight(1, ASSAULT, 0.3);
        placeShip(as, 160, 300);
        as.boss.startMoveNow(Boss.Move.BLADES);
        as.bosses.updateBoss();
        Shots.check("BLADE STORM - THEY COME BACK!".equals(as.moveWarning), "the warning: " + as.moveWarning);
        double heat = 0;
        for (int i = 0; i < 200 && count(as, BossBullet.Style.BLADE) == 0; i++) {
            BossLooksTest.quiet(as);
            placeShip(as, 160, 300);
            heat = Math.max(heat, as.boss.bladeHeat());
            as.step();
        }
        Shots.check(heat > 0.9, "its blades glow white-hot before it throws them (" + String.format("%.2f", heat) + ")");
        Shots.check(count(as, BossBullet.Style.BLADE) == 3 + as.boss.getPhase(), "it throws " + count(as, BossBullet.Style.BLADE) + " blades (phase " + as.boss.getPhase() + ")");
        int reach = 9999;
        for (int i = 0; i < 90; i++) {
            BossLooksTest.quiet(as);
            placeShip(as, 160, 300);
            as.step();
            for (BossBullet b : as.enemyBullets) if (b.getStyle() == BossBullet.Style.BLADE) reach = Math.min(reach, b.getCenterX());
        }
        Shots.check(reach < 260, "they fly out to where the ship is (nearest x " + reach + ")");
        Shots.save(Shots.paint(as), dir + "/blades.png");

        // ----- ARTILLERY: targets, the first following the ship until it locks; then shells land -----
        GamePanel ba = BossLooksTest.fight(1, BATTERY, 0.3);
        BossLooksTest.quiet(ba);
        placeShip(ba, 200, 220);
        ba.boss.startMoveNow(Boss.Move.ARTILLERY);
        ba.bosses.updateBoss();
        Shots.check("ARTILLERY - GET OUT OF THE TARGETS!".equals(ba.moveWarning), "the warning: " + ba.moveWarning);
        for (int i = 0; i < 40 && ba.boss.shells().isEmpty(); i++) { BossLooksTest.quiet(ba); placeShip(ba, 200, 220); ba.step(); }
        Shots.check(ba.boss.shells().size() == 3, "a volley of " + ba.boss.shells().size() + " targets (phase 1)");
        double[] first = ba.boss.shells().get(0);
        Shots.check(Math.abs(first[0] - ba.player.getCenterX()) < 30 && Math.abs(first[1] - ba.player.getCenterY()) < 4,
                    "the first is on the ship (" + (int) first[0] + "," + (int) first[1] + ")");
        for (int i = 0; i < 10; i++) { BossLooksTest.quiet(ba); placeShip(ba, 200, 300); ba.step(); }
        Shots.check(Math.abs(first[1] - ba.player.getCenterY()) < 1 && first[1] > 280, "it follows the ship while it moves (" + (int) first[1] + ")");
        while (first[2] < Boss.SHELL_LOCK + 2) { BossLooksTest.quiet(ba); placeShip(ba, 200, 300); ba.step(); }
        double lockedY = first[1];
        for (int i = 0; i < 8; i++) { BossLooksTest.quiet(ba); placeShip(ba, 200, 460); ba.step(); }
        Shots.check(Math.abs(first[1] - lockedY) < 1, "then it locks: moving away leaves it behind");
        Shots.save(Shots.paint(ba), dir + "/artillery-targets.png");
        while (first[2] < Boss.SHELL_AIM + 12) { BossLooksTest.quiet(ba); placeShip(ba, 200, 460); ba.step(); }
        Shots.save(Shots.paint(ba), dir + "/artillery-shells.png");

        // Dodged: the ship is away from every target when they land
        int livesBefore = 9;
        boolean zoneSeen = false;
        boolean shook = false;
        for (int i = 0; i < 80 && ba.boss.getMove() == Boss.Move.ARTILLERY; i++) {
            ba.enemies.clear();
            ba.spawnCooldown = 9999;
            ba.damageCooldown = 0;
            ba.lives = livesBefore;
            ba.enemyBullets.clear();
            placeShip(ba, 60, GamePanel.PLAY_BOTTOM - 40);
            ba.step();
            if (!ba.boss.getDangerZones().isEmpty()) zoneSeen = true;
            if (ba.shakeTimer > 0) shook = true;
            if (first[2] == Boss.SHELL_AIM + Boss.SHELL_FLIGHT + 3) Shots.save(Shots.paint(ba), dir + "/artillery-blast.png");
        }
        Shots.check(zoneSeen && shook, "shells land with a blast that hurts, and shake the screen");
        Shots.check(ba.lives == livesBefore, "a ship away from the targets is not hit");

        // Caught: the ship stays on the first target
        GamePanel hit = BossLooksTest.fight(1, BATTERY, 0.3);
        hit.boss.startMoveNow(Boss.Move.ARTILLERY);
        int lost = 0;
        for (int i = 0; i < 200 && (hit.boss.getMove() == Boss.Move.ARTILLERY || i < 30); i++) {
            hit.enemies.clear();
            hit.spawnCooldown = 9999;
            hit.enemyBullets.clear();
            hit.damageCooldown = Math.min(hit.damageCooldown, 1);
            int before = hit.lives = Math.max(hit.lives, 5);
            placeShip(hit, 220, 260);
            hit.step();
            if (hit.lives < before) lost++;
        }
        Shots.check(lost >= 1, "a ship that stays on its target is hit (" + lost + " hit)");

        // Later phases: three volleys of four
        GamePanel late = BossLooksTest.fight(1, BATTERY, 0.3);
        late.boss.takeDamage((int) (late.boss.getMaxHealth() * 0.8));
        Shots.check(late.boss.getPhase() == 3, "a badly hurt boss is in phase 3");
        late.boss.startMoveNow(Boss.Move.ARTILLERY);
        int volleys = 0;
        int biggest = 0;
        double[] lastFirst = null;
        for (int i = 0; i < 900 && (late.boss.getMove() == Boss.Move.ARTILLERY || i < 30); i++) {
            BossLooksTest.quiet(late);
            late.enemyBullets.clear();
            placeShip(late, 200, 300);
            late.step();
            int size = late.boss.shells().size();
            if (size > 0 && late.boss.shells().get(0) != lastFirst && late.boss.shells().get(0)[2] == 0) {
                volleys++;                          // a new volley: a new first target, just aimed
                lastFirst = late.boss.shells().get(0);
            }
            biggest = Math.max(biggest, size);
        }
        Shots.check(volleys == 3 && biggest == 4, "in phase 3: " + volleys + " volleys of " + biggest);

        // ----- MIRROR SHIELD: nothing gets through, and shots bounce back -----
        GamePanel ca = BossLooksTest.fight(1, CARRIER, 0.3);
        ca.boss.startMoveNow(Boss.Move.MIRROR);
        ca.bosses.updateBoss();
        Shots.check("MIRROR SHIELD - HOLD YOUR FIRE!".equals(ca.moveWarning), "the warning: " + ca.moveWarning);
        Shots.check(!ca.boss.reflecting(), "it shimmers first: not a mirror yet");
        for (int i = 0; i < Boss.MIRROR_WARN + 2; i++) { BossLooksTest.quiet(ca); ca.step(); }
        Shots.check(ca.boss.reflecting(), "then the shell turns to a mirror");
        int health = ca.boss.getHealth();
        ca.boss.takeDamage(500);
        Shots.check(ca.boss.getHealth() == health, "lightning, beams and the like do nothing to it");
        int fired = 0;
        for (int i = 0; i < 90; i++) {
            BossLooksTest.quiet(ca);
            BossLooksTest.hold(ca, 0);
            ca.ammo = 30;
            ca.shooting = true;
            int shots = ca.bullets.size();
            ca.step();
            if (ca.bullets.size() > shots) fired++;
            if (i == 40) Shots.save(Shots.paint(ca), dir + "/mirror.png");
        }
        int shards = count(ca, BossBullet.Style.SHARD);
        Shots.check(ca.boss.getHealth() == health, "shots do no damage while it is up (health " + ca.boss.getHealth() + " of " + health + ")");
        Shots.check(shards > 0 && shards <= 90 / Boss.REFLECT_GAP + 1, shards + " shots bounced back at the ship (" + fired + " volleys fired)");
        for (BossBullet b : ca.enemyBullets) {
            if (b.getStyle() == BossBullet.Style.SHARD) {
                Shots.check(b.getVx() < 0, "a bounced shot flies back toward the ship");
                break;
            }
        }
        for (int i = 0; i < 400 && ca.boss.getMove() == Boss.Move.MIRROR; i++) { BossLooksTest.quiet(ca); ca.step(); }
        ca.boss.takeDamage(500);
        Shots.check(ca.boss.getHealth() < health, "once it fades, the boss can be hurt again");

        // The autopilot holds its fire at the mirror
        GamePanel ap = BossLooksTest.fight(1, CARRIER, 0.3);
        AutopilotTest.maxShip(ap.upgrades);
        ap.upgrades.setCredits(ap.upgrades.autopilotCost());
        ap.upgrades.buyAutopilot();
        ap.parts.restore(new double[]{100, 100, 100});
        AutopilotTest.key(ap, "pressed T");
        Shots.check(ap.autopilot.active(), "(the autopilot is flying)");
        ap.boss.startMoveNow(Boss.Move.MIRROR);
        for (int i = 0; i < Boss.MIRROR_WARN + 2; i++) { BossLooksTest.quiet(ap); ap.step(); }
        ap.enemies.clear();
        ap.autopilot.update();
        Shots.check(!ap.shooting, "the autopilot holds its fire while the mirror is up");

        // ----- Every ship hull draws each new move -----
        int drawn = 0;
        for (int design = 0; design < Boss.GOLEM; design++) {
            for (int v = 0; v < 3; v++) {
                GamePanel g = BossLooksTest.fight(design, v, 0.9);
                g.boss.startMoveNow(v == ASSAULT ? Boss.Move.BLADES : v == BATTERY ? Boss.Move.ARTILLERY : Boss.Move.MIRROR);
                for (int i = 0; i < 100; i++) { BossLooksTest.quiet(g); g.step(); }
                Shots.paint(g);
                drawn++;
            }
        }
        Shots.check(drawn == 15, "all 5 hulls draw their new move in all 3 versions, shielded");

        System.out.println(Shots.fails == 0 ? "ALL PASSED" : (Shots.fails + " FAILED"));
        System.exit(Shots.fails == 0 ? 0 : 1);
    }
}
