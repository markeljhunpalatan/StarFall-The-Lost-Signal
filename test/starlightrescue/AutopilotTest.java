package starlightrescue;

import java.util.Properties;

/** Recommended upgrades, and the AUTOPILOT: locked, bought, undone, saved, and flying. AutopilotTest <dir> */
public class AutopilotTest {

    static void maxShip(Upgrades u) {
        int[] l = u.levelsSnapshot();
        for (int t = 0; t < Upgrades.TRACKS; t++) l[t] = u.getMaxLevel(t);
        u.restoreLevels(l);
        for (int i = 0; i < 200 && !u.isTopLevel(); i++) u.addXpSkippingQuests(5000);
        u.ascended = true;          // its level 10 cinematic has already played (see AscensionTest)
        u.showcased = true;         // and so has its fully-upgraded one (see ShowcaseTest)
    }

    static void key(GamePanel p, String stroke) {
        javax.swing.KeyStroke ks = javax.swing.KeyStroke.getKeyStroke(stroke);
        Object name = p.getInputMap(javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW).get(ks);
        p.getActionMap().get(name).actionPerformed(new java.awt.event.ActionEvent(p, 0, ""));
    }

    public static void main(String[] a) throws Exception {
        Shots.requireFolder(a);
        String dir = a[0];

        // ----- The station: a thumbs up on the recommended cards, the autopilot locked -----
        GamePanel p = new GamePanel();
        p.gameTimer.stop();
        p.currentState = GamePanel.GameState.DIFFICULTY_SELECT;
        p.rounds.openLevelStation(GamePanel.Difficulty.MODERATE);
        p.hangar.setCredits(900);
        for (int i = 0; i < 30; i++) p.step();
        int[] picks = p.hangar.recommended(false);
        Shots.check(picks.length >= 1 && picks.length <= 2, "one or two upgrades are recommended (" + java.util.Arrays.toString(picks) + ")");
        for (int t : picks) Shots.check(!p.hangar.isMaxed(t) && p.hangar.levelMet(t), "a recommended upgrade can be bought: " + Upgrades.NAMES[t]);
        Shots.save(Shots.paint(p), dir + "/station_tips.png");
        Shots.check(!p.hangar.autopilotUnlocked(), "the autopilot is locked on a new ship");
        int credits = p.hangar.getCredits();
        key(p, "pressed 7");
        Shots.check(!p.hangar.hasAutopilot() && p.hangar.getCredits() == credits, "key 7 can't buy it while locked");

        // ----- Unlocked once every track is maxed at the top level -----
        maxShip(p.hangar);
        Shots.check(p.hangar.recommended(false).length == 0, "nothing to recommend on a maxed ship");
        Shots.check(p.hangar.autopilotUnlocked(), "maxed ship at the top level: the autopilot unlocks");
        p.hangar.setCredits(p.hangar.autopilotCost() - 1);
        key(p, "pressed 7");
        Shots.check(!p.hangar.hasAutopilot(), "not without the credits");
        p.hangar.setCredits(p.hangar.autopilotCost() + 500);
        for (int i = 0; i < 5; i++) p.step();
        Shots.save(Shots.paint(p), dir + "/station_autopilot_ready.png");
        key(p, "pressed 7");
        Shots.check(p.hangar.hasAutopilot() && p.hangar.getCredits() == 500, "key 7 buys it (" + p.hangar.getCredits() + " left)");
        for (int i = 0; i < 200; i++) p.step();
        Shots.save(Shots.paint(p), dir + "/station_autopilot_owned.png");
        p.station.undoHangar();
        Shots.check(!p.hangar.hasAutopilot() && p.hangar.getCredits() == p.hangar.autopilotCost() + 500, "undo gives it back with a full refund");
        p.station.buyAutopilot();
        Properties props = new Properties();
        p.hangar.save(props, "t.");
        Upgrades copy = Upgrades.levelShip(new int[]{1, 1, 1, 0}, p.hangar.getPriceScale());
        copy.load(props, "t.");
        Shots.check(copy.hasAutopilot(), "it is saved and loaded");
        key(p, "shift pressed 7");
        Shots.check(!p.hangar.hasAutopilot(), "shift + 7 sells it");

        // ----- In battle: it dodges a shot that would hit -----
        int hitsWith = 0, hitsWithout = 0;
        for (int run = 0; run < 2; run++) {
            boolean on = run == 0;
            GamePanel b = Shots.battle(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.MODERATE);
            maxShip(b.upgrades);
            if (on) {
                b.upgrades.setCredits(b.upgrades.autopilotCost());
                b.upgrades.buyAutopilot();
                key(b, "pressed T");
                Shots.check(b.autopilot.active(), "T switches it on");
            }
            for (int volley = 0; volley < 8; volley++) {
                b.enemies.clear();
                b.hazards.clear();
                b.enemyBullets.clear();
                b.damageCooldown = 0;
                b.spawnCooldown = 9999;
                b.autopilot.reset();                              // (a hit knocks it out; this measures the dodging alone)
                b.parts.restore(new double[]{100, 100, 100});
                int livesBefore = b.lives;
                double py = b.player.getCenterY();
                // A wall of three shots at the ship's height
                for (int k = -1; k <= 1; k++) {
                    b.enemyBullets.add(new BossBullet(b.player.getCenterX() + 330, py - 6 + k * 10, -6.0, 0, 0.6));
                }
                for (int i = 0; i < 90; i++) { b.spawnCooldown = 9999; b.step(); }
                if (b.lives < livesBefore || b.damageCooldown > 0) { if (on) hitsWith++; else hitsWithout++; }
            }
            if (on) {
                b.enemyBullets.clear();
                for (int i = 0; i < 4; i++) b.enemies.add(b.spawner.makeAlien(Enemy.Type.GUNNER));
                for (int i = 0; i < 20; i++) b.step();
                Shots.save(Shots.paint(b), dir + "/autopilot_battle.png");
                key(b, "pressed T");
                Shots.check(!b.autopilot.active(), "T switches it off again");
            }
        }
        Shots.check(hitsWith <= 1, "with the autopilot the ship dodges the shots (" + hitsWith + " of 8 volleys hit)");
        Shots.check(hitsWithout > hitsWith, "without it, sitting still, more of them hit (" + hitsWithout + " of 8)");

        GamePanel c = Shots.battle(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.MODERATE);
        key(c, "pressed T");
        Shots.check(!c.autopilotOn && c.pickupText.contains("AUTOPILOT"), "T without the autopilot says where to get it");

        System.out.println("fails " + Shots.fails);
        System.exit(Shots.fails == 0 ? 0 : 1);
    }
}
