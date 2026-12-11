package starlightrescue;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/** The newer invaders: health, movement, skills, where they turn up, and drawing. */
public class InvaderTest {
    static int failures = 0;
    static void check(boolean ok, String what) {
        if (!ok) failures++;
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
    }
    static int state(Enemy e) throws Exception {
        Field f = Enemy.class.getDeclaredField("state");
        f.setAccessible(true);
        return (int) f.get(e);
    }
    static Enemy at(Enemy.Type t, double x, double y) {
        Enemy e = new Enemy(t, 1.0);
        e.placeAt(x, y);
        return e;
    }

    public static void main(String[] a) throws Exception {
        Shots.requireFolder(a);
        int py = 300;

        // ---------- Health and rank ----------
        int[][] expect = {{6, 1}, {14, 2}, {18, 2}, {10, 2}, {16, 2}, {14, 2}, {22, 3}, {34, 3}};
        boolean hpOk = true;
        for (int i = 0; i < Enemy.INVADERS.length; i++) {
            Enemy e = new Enemy(Enemy.INVADERS[i], 1.0);
            if (e.getHealth() != expect[i][0] || e.getRank() != expect[i][1]) {
                hpOk = false;
                System.out.println("      " + Enemy.INVADERS[i] + " hp " + e.getHealth() + " rank " + e.getRank());
            }
        }
        check(hpOk, "health: each invader has its own health and rank (trooper 6 ... carrier 34)");
        Enemy tough = new Enemy(Enemy.Type.CARRIER, 1.0);
        tough.setToughness(1.5);
        check(tough.getHealth() == 51 && tough.getMaxHealth() == 51, "health: later missions make them tougher too");

        // ---------- None of them stays on screen for ever ----------
        boolean leave = true;
        for (Enemy.Type t : Enemy.Type.values()) {
            Enemy e = new Enemy(t, 1.0);
            int ticks = 0;
            while (!e.isOffScreen() && ticks < 4000) {
                e.update(py);
                e.fire(100, py);
                e.takeSpawns();
                e.takeHealPulse();
                ticks++;
            }
            if (ticks >= 4000) { leave = false; System.out.println("      " + t + " never left"); }
        }
        check(leave, "movement: every alien eventually leaves the screen (none blocks a mission)");

        // ---------- Jet trooper: hops, fires bursts of three ----------
        Enemy tr = at(Enemy.Type.TROOPER, 600, 300);
        List<Integer> shotTicks = new ArrayList<>();
        double minY = 999, maxY = -999;
        for (int i = 0; i < 260; i++) {
            tr.update(py);
            minY = Math.min(minY, tr.getCenterY()); maxY = Math.max(maxY, tr.getCenterY());
            if (!tr.fire(100, py).isEmpty()) shotTicks.add(i);
        }
        boolean bursts = shotTicks.size() >= 3 && shotTicks.get(1) - shotTicks.get(0) == 7 && shotTicks.get(2) - shotTicks.get(1) == 7;
        check(bursts, "trooper: fires bursts of three shots, 7 ticks apart " + shotTicks);
        check(maxY - minY > 25, "trooper: hops up and down on its jetpack (" + (int) (maxY - minY) + " px)");

        // ---------- Saucer: flies in, hovers and fires a spread, then leaves ----------
        Enemy sa = new Enemy(Enemy.Type.SAUCER, 1.0);
        boolean firedFlying = false, spread = false;
        int hoverStart = -1;
        for (int i = 0; i < 900; i++) {
            sa.update(py);
            List<BossBullet> s = sa.fire(100, py);
            int st = state(sa);
            if (st == 1 && hoverStart < 0) hoverStart = i;
            if (!s.isEmpty() && st != 1) firedFlying = true;
            if (s.size() == 3) spread = true;
        }
        check(hoverStart > 0 && spread && !firedFlying, "saucer: stops to hover, fires spreads of three only while hovering");
        check(state(sa) == 2, "saucer: then flies off");

        // ---------- Top spinner: shrugs off shots while spinning ----------
        Enemy sp = at(Enemy.Type.SPINNER, 600, 300);
        sp.takeDamage(10);
        int afterSpin = sp.getHealth();
        int sparks = 0;
        while (state(sp) == 0) { sp.update(py); sparks += sp.fire(100, py).size(); }
        sp.update(py);
        sparks += sp.fire(100, py).size();
        int before = sp.getHealth();
        sp.takeDamage(10);
        check(afterSpin == 14 && before - sp.getHealth() == 10,
              "spinner: a 10-damage shot only does 2 while it spins, the full 10 while it wobbles");
        check(sparks == 2, "spinner: throws off two sparks as it slows (" + sparks + ")");

        // ---------- Watcher: locks on, fires a fast bolt, three times, then leaves ----------
        Enemy wa = new Enemy(Enemy.Type.WATCHER, 1.0);
        int bolts = 0; boolean aimedFirst = false; double boltSpeed = 0;
        int lastState = 0;
        for (int i = 0; i < 1200 && state(wa) != 3; i++) {
            wa.update(py);
            int st = state(wa);
            List<BossBullet> s = wa.fire(100, py);
            if (!s.isEmpty()) {
                bolts++;
                if (lastState == 2) aimedFirst = true;
                Field vx = BossBullet.class.getDeclaredField("vx");
                vx.setAccessible(true);
                boltSpeed = Math.abs((double) vx.get(s.get(0)));
            }
            lastState = st;
        }
        check(bolts == 3 && aimedFirst && state(wa) == 3, "watcher: aims (red line) before each of its three bolts, then leaves");
        check(boltSpeed > 8.5, "watcher: its bolt is fast (" + String.format("%.1f", boltSpeed) + " px a tick)");

        // ---------- Phantom: fades out (shots pass through), comes back firing ----------
        Enemy ph = at(Enemy.Type.PHANTOM, 650, 300);
        while (!ph.isPhased()) ph.update(py);
        int hp = ph.getHealth();
        ph.takeDamage(10);
        boolean through = ph.getHealth() == hp && ph.getBounds().width == 0;
        boolean firedBack = false;
        for (int i = 0; i < 80 && !firedBack; i++) { ph.update(py); if (!ph.isPhased() && !ph.fire(100, py).isEmpty()) firedBack = true; }
        check(through, "phantom: while faded it can't be hit (shots pass through)");
        check(firedBack, "phantom: it fires the moment it comes back");

        // ---------- The game: jelly splits, medic heals, carrier launches drones ----------
        GamePanel g = ResultShots.battle(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.MODERATE, 0);
        g.enemies.clear();
        Enemy jelly = g.spawner.makeAlien(Enemy.Type.JELLY);
        jelly.placeAt(500, 250);
        g.enemies.add(jelly);
        int defeated = g.enemiesDefeated;
        jelly.takeDamage(999);
        g.battle.destroyEnemy(jelly, 0);
        check(g.pendingAliens.size() == 2 && g.pendingAliens.stream().allMatch(e -> e.getType() == Enemy.Type.JELLET),
              "jelly: splits into two jellets when destroyed");
        g.enemiesSinceBoss = 0;
        g.damageCooldown = 1_000_000;
        g.step(); g.currentState = GamePanel.GameState.PLAYING;
        long jellets = g.enemies.stream().filter(e -> e.getType() == Enemy.Type.JELLET).count();
        check(jellets == 2, "jelly: the jellets join the battle next tick");
        Enemy jl = g.enemies.get(0);
        g.battle.destroyEnemy(jl, 0);
        check(g.enemiesDefeated == defeated + 1, "jelly: its jellets don't count towards a mission's target");

        g.enemies.clear();
        Enemy medic = g.spawner.makeAlien(Enemy.Type.MEDIC);
        medic.placeAt(600, 250);
        Enemy near = g.spawner.makeAlien(Enemy.Type.GUNNER);
        near.placeAt(640, 280);
        Enemy far = g.spawner.makeAlien(Enemy.Type.GUNNER);
        far.placeAt(250, 480);
        g.enemies.add(medic); g.enemies.add(near); g.enemies.add(far);
        near.takeDamage(8); far.takeDamage(8);
        int nearHurt = near.getHealth(), farHurt = far.getHealth();
        for (int i = 0; i < 130; i++) { g.damageCooldown = 1_000_000; g.enemiesSinceBoss = 0; g.step(); g.currentState = GamePanel.GameState.PLAYING; }
        check(near.getHealth() > nearHurt && far.getHealth() == farHurt,
              "medic: heals the aliens near it (" + nearHurt + " -> " + near.getHealth() + "), not the ones far away");

        g.enemies.clear();
        g.pendingAliens.clear();
        Enemy carrier = g.spawner.makeAlien(Enemy.Type.CARRIER);
        g.enemies.add(carrier);
        int dronesSeen = 0;
        java.util.Set<Enemy> counted = new java.util.HashSet<>();
        for (int i = 0; i < 1400 && g.enemies.contains(carrier); i++) {
            g.damageCooldown = 1_000_000; g.enemiesSinceBoss = 0; g.shooting = false;
            g.step(); g.currentState = GamePanel.GameState.PLAYING;
            for (Enemy e : g.enemies) if (e.getType() == Enemy.Type.DRONE && counted.add(e)) dronesSeen++;
        }
        check(dronesSeen == 6, "carrier: launches six drones, two at a time (" + dronesSeen + ")");
        check(!g.enemies.contains(carrier), "carrier: then flies away");

        // ---------- Where they turn up ----------
        GamePanel m = ResultShots.battle(GamePanel.GameMode.ADVENTURE, GamePanel.Difficulty.MODERATE, 0);
        m.enemiesDefeated = 0;
        boolean earlyNone = m.spawner.invadersNow().isEmpty();
        m.enemiesDefeated = m.missionTarget / 2 + 1;
        List<Enemy.Type> mid = m.spawner.invadersNow();
        check(earlyNone && mid.contains(Enemy.Type.TROOPER) && !mid.contains(Enemy.Type.CARRIER),
              "spawns: Mission 1 brings in troopers and jellies as it goes on " + mid);
        GamePanel w = ResultShots.battle(GamePanel.GameMode.ADVENTURE, GamePanel.Difficulty.MODERATE, 3);
        w.missionTicks = 60 * 60;
        check(w.spawner.invadersNow().size() == 8, "spawns: by the end of Mission 4 all eight are in");
        GamePanel h = ResultShots.battle(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.MODERATE, 0);
        h.hardcoreTicks = 0;
        int startH = h.spawner.invadersNow().size();
        h.hardcoreTicks = 12000;
        check(startH == 0 && h.spawner.invadersNow().size() == 8, "spawns: Hardcore brings them all in over its first few minutes");
        GamePanel lv = ResultShots.battle(GamePanel.GameMode.LEVEL, GamePanel.Difficulty.EASY, 0);
        lv.levelRound = 0; lv.enemiesDefeated = 0;
        int round1 = lv.spawner.invadersNow().size();
        lv.levelRound = 5;
        int round6 = lv.spawner.invadersNow().size();
        lv.levelRound = 6;
        int round7 = lv.spawner.invadersNow().size();
        check(round1 == 0 && round6 == 7 && round7 == 8,
              "spawns: an Easy level starts without them, round 6 has seven kinds, round 7 all eight (" + round1 + ", " + round6 + ", " + round7 + ")");
        int invaders = 0, total = 3000;
        for (int i = 0; i < total; i++) {
            Enemy e = h.spawner.createEnemy();
            for (Enemy.Type t : Enemy.INVADERS) if (e.getType() == t) invaders++;
        }
        double share = invaders / (double) total;
        check(share > 0.25 && share < 0.5, String.format("spawns: they make up a share of the aliens, not all of them (%.0f%%)", share * 100));

        // ---------- Smart (evasive) ones, and drawing every state ----------
        boolean ok = true;
        try {
            BufferedImage img = new BufferedImage(800, 600, BufferedImage.TYPE_INT_RGB);
            Graphics2D gg = img.createGraphics();
            List<Bullet> shots = new ArrayList<>();
            for (int i = 0; i < 8; i++) shots.add(new Bullet(200, 120 + i * 50, 0, Weapon.PLASMA, 10, 0));
            for (Enemy.Type t : Enemy.Type.values()) {
                Enemy e = new Enemy(t, 1.3);
                e.setEvasion(1.0);
                for (int i = 0; i < 700; i++) {
                    e.update(py);
                    e.evade(shots);
                    e.fire(100, py);
                    e.takeSpawns();
                    if (e.takeHealPulse()) e.heal(3);
                    if (i % 3 == 0) e.draw(gg);
                }
            }
            gg.dispose();
        } catch (RuntimeException ex) {
            ok = false;
            ex.printStackTrace();
        }
        check(ok, "every alien moves, dodges, shoots and draws in every state without errors");

        System.out.println(failures == 0 ? "ALL CHECKS PASSED" : (failures + " CHECK(S) FAILED"));
    }
}
