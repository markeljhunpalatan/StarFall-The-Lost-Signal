package starlightrescue;

/** Enemy shots fly faster the longer a game goes on. ShotPaceTest <dir> */
public class ShotPaceTest {

    static final int MIN = 60 * GamePanel.TICKS_PER_SECOND;

    static boolean near(double a, double b) {
        return Math.abs(a - b) < 0.001;
    }

    static void quiet(GamePanel b) {
        b.enemies.clear();
        b.hazards.clear();
        b.spawnCooldown = 9999;
        b.damageCooldown = 999;
        b.boss = null;
    }

    /** How far a shot moves in one tick of the battle, fired now. */
    static double[] flight(GamePanel b, BossBullet shot) {
        quiet(b);
        b.enemyBullets.clear();
        b.enemyBullets.add(shot);
        double x0 = shot.getCenterX() * 1.0, y0 = shot.getCenterY() * 1.0;
        double vx0 = shot.getVx();
        b.step();
        double vx1 = shot.getVx();
        b.step();
        double vx2 = shot.getVx();
        return new double[]{vx0, vx1, vx2};
    }

    public static void main(String[] a) throws Exception {
        Shots.requireFolder(a);

        // ----- How fast, by mode -----
        GamePanel h = Shots.battle(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.MODERATE);
        h.hardcoreTicks = 0;
        h.hardcoreBossesDefeated = 0;
        Shots.check(near(h.spawner.shotPace(), 1.0), "a new Hardcore run: shots as fired (" + h.spawner.shotPace() + ")");
        h.hardcoreTicks = 2 * MIN;
        Shots.check(near(h.spawner.shotPace(), 1.10), "2 minutes in: 10% faster (" + h.spawner.shotPace() + ")");
        h.hardcoreTicks = 4 * MIN;
        h.hardcoreBossesDefeated = 2;
        Shots.check(near(h.spawner.shotPace(), 1.26), "4 minutes and 2 bosses: 26% faster (" + h.spawner.shotPace() + ")");
        h.hardcoreTicks = 60 * MIN;
        Shots.check(near(h.spawner.shotPace(), 1.40), "an hour in: capped at 40% faster (" + h.spawner.shotPace() + ")");

        GamePanel ad = Shots.battle(GamePanel.GameMode.ADVENTURE, GamePanel.Difficulty.MODERATE);
        ad.missionTicks = 0;
        ad.missionIndex = 0;
        Shots.check(near(ad.spawner.shotPace(), 1.0), "Adventure, mission 1, at the start: as fired");
        ad.missionIndex = 3;
        ad.missionTicks = 3 * MIN;
        Shots.check(near(ad.spawner.shotPace(), 1.24), "Adventure, mission 4, 3 minutes in: 24% faster (" + ad.spawner.shotPace() + ")");

        GamePanel lv = Shots.battle(GamePanel.GameMode.LEVEL, GamePanel.Difficulty.MODERATE);
        lv.missionTicks = 0;
        lv.levelRound = 4;
        Shots.check(near(lv.spawner.shotPace(), 1.12), "Level, round 5: 12% faster from the start (" + lv.spawner.shotPace() + ")");

        // ----- The shots really fly faster -----
        h = Shots.battle(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.MODERATE);
        h.hardcoreBossesDefeated = 0;
        h.hardcoreTicks = 0;
        double[] slow = flight(h, new BossBullet(700, 300, -6.0, 0, 0.6));
        h.hardcoreTicks = 6 * MIN;          // +30%
        double[] fast = flight(h, new BossBullet(700, 300, -6.0, 0, 0.6));
        System.out.println("  (at the start " + slow[1] + " px a tick, 6 minutes in " + fast[1] + ")");
        Shots.check(near(fast[1] / slow[1], h.spawner.shotPace() / 1.0 * (slow[1] / slow[1]) * (1.0)) || Math.abs(fast[1] / slow[1] - 1.30) < 0.02,
                    "6 minutes in, a shot flies 30% faster (" + String.format("%.2f", fast[1] / slow[1]) + "x)");
        Shots.check(near(fast[1], fast[2]), "it is sped up once, not again every tick");
        Shots.check(near(slow[0], fast[0]), "shots leave the gun at the same speed as before (the pace is added as they fly)");

        // Homing missiles too
        h.hardcoreTicks = 0;
        BossBullet m1 = BossBullet.missile(700, 300, Math.PI);
        flight(h, m1);
        double s1 = Math.hypot(m1.getVx(), m1.getVy());
        h.hardcoreTicks = 8 * MIN;          // +40%
        BossBullet m2 = BossBullet.missile(700, 300, Math.PI);
        flight(h, m2);
        double s2 = Math.hypot(m2.getVx(), m2.getVy());
        Shots.check(Math.abs(s2 / s1 - 1.4) < 0.03, "homing missiles speed up too (" + String.format("%.2f", s2 / s1) + "x)");

        // ----- No shot goes past the top speed, and fast ones stay as they are -----
        GamePanel cap = Shots.battle(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.MODERATE);
        cap.hardcoreBossesDefeated = 0;
        cap.hardcoreTicks = 8 * MIN;        // +40%
        // (a new BossBullet flies at BossBullet.PACE of the speed it is given)
        double[] ordinary = flight(cap, new BossBullet(700, 300, -4.4 / BossBullet.PACE, 0, 0.6));
        double[] quick = flight(cap, new BossBullet(700, 300, -5.8 / BossBullet.PACE, 0, 0.6));
        double[] bolt = flight(cap, new BossBullet(700, 300, -9.3 / BossBullet.PACE, 0, 0.6));
        Shots.check(Math.abs(Math.abs(ordinary[1]) - 4.4 * 1.4) < 0.05, "an ordinary shot gets the full +40% (" + String.format("%.2f", Math.abs(ordinary[1])) + " px a tick)");
        Shots.check(Math.abs(Math.abs(quick[1]) - GamePanel.SHOT_TOP_SPEED) < 0.05, "a quick one stops at the top speed (" + String.format("%.2f", Math.abs(quick[1])) + ")");
        Shots.check(Math.abs(Math.abs(bolt[1]) - 9.3) < 0.05, "a Watcher's bolt, already faster, keeps its speed (" + String.format("%.2f", Math.abs(bolt[1])) + ")");
        Enemy watcher = cap.spawner.makeAlien(Enemy.Type.WATCHER);
        cap.enemyBullets.clear();
        double fastest = 0;
        for (int i = 0; i < 600 && fastest == 0; i++) {
            cap.enemies.clear();
            cap.enemies.add(watcher);
            cap.spawnCooldown = 9999;
            cap.damageCooldown = 99;
            cap.step();
            for (BossBullet b : cap.enemyBullets) {
                fastest = Math.max(fastest, Math.hypot(b.getVx(), b.getVy()));
            }
        }
        // The speed it is fired at (see Enemy.fire): it grows a little as the aliens get angrier, but the shot pace adds nothing
        java.lang.reflect.Field shotSpeed = Enemy.class.getDeclaredField("SHOT_SPEED");
        shotSpeed.setAccessible(true);
        double fired = 10.5 * shotSpeed.getDouble(null) * (1.0 + 0.15 * (watcher.getAggression() - 1.0)) * BossBullet.PACE;
        Shots.check(fastest > 0 && Math.abs(fastest - fired) < 0.05, "a real Watcher's bolt at +40% flies as fired ("
                    + String.format("%.2f", fastest) + " px a tick, not " + String.format("%.1f", fired * 1.4) + ")");

        // ----- The autopilot still dodges at the top pace -----
        int hits = 0;
        GamePanel ap = Shots.battle(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.MODERATE);
        AutopilotTest.maxShip(ap.upgrades);
        ap.upgrades.setCredits(ap.upgrades.autopilotCost());
        ap.upgrades.buyAutopilot();
        AutopilotTest.key(ap, "pressed T");
        for (int volley = 0; volley < 12; volley++) {
            ap.hardcoreTicks = 10 * MIN;
            ap.hardcoreBossesDefeated = 0;
            ap.enemies.clear();
            ap.hazards.clear();
            ap.enemyBullets.clear();
            ap.damageCooldown = 0;
            ap.autopilot.reset();
            ap.parts.restore(new double[]{100, 100, 100});
            int lives = ap.lives;
            double py = ap.player.getCenterY();
            for (int k = -1; k <= 1; k++) {
                ap.enemyBullets.add(new BossBullet(ap.player.getCenterX() + 330, py - 6 + k * 10, -6.0, 0, 0.6));
            }
            for (int i = 0; i < 90; i++) {
                ap.spawnCooldown = 9999;
                ap.step();
            }
            if (ap.lives < lives || ap.damageCooldown > 0) {
                hits++;
            }
            ap.lives = 6;
        }
        Shots.check(hits <= 1, "the autopilot dodges shots at the top pace (" + hits + " of 12 volleys hit)");

        // ----- Each +10% is announced, not the pace a battle starts at -----
        GamePanel b = Shots.battle(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.MODERATE);
        b.hardcoreBossesDefeated = 0;
        b.hardcoreTicks = 5 * MIN;          // already +25% (a step of 2)
        b.resetRunExtras();
        b.pickupTimer = 0;
        b.pickupText = "";
        quiet(b);
        b.step();
        Shots.check(!b.pickupText.contains("FASTER"), "the pace a battle starts at is not announced");
        b.hardcoreTicks = 6 * MIN - 3;
        b.pickupTimer = 0;
        boolean said = false;
        for (int i = 0; i < 10 && !said; i++) { quiet(b); b.step(); said = b.pickupText.contains("FASTER"); }
        Shots.check(said && b.pickupText.contains("+30%"), "reaching +30% says so: " + b.pickupText);
        b.pickupTimer = 0;
        b.pickupText = "";
        for (int i = 0; i < 30; i++) { quiet(b); b.step(); }
        Shots.check(!b.pickupText.contains("FASTER"), "and only once");

        System.out.println(Shots.fails == 0 ? "ALL PASSED" : (Shots.fails + " FAILED"));
        System.exit(Shots.fails == 0 ? 0 : 1);
    }
}
