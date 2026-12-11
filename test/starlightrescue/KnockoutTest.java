package starlightrescue;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/** The autopilot knocked out by hits and by damage, and coming back. KnockoutTest <dir> */
public class KnockoutTest {

    static void quiet(GamePanel b) {
        b.enemies.clear();
        b.hazards.clear();
        b.enemyBullets.clear();
        b.spawnCooldown = 9999;
    }

    static void calm(GamePanel b, int ticks) {
        for (int i = 0; i < ticks; i++) { quiet(b); b.step(); }
    }

    static void offline(GamePanel b, int part, double ticks) throws Exception {
        java.lang.reflect.Field f = FlareDirector.class.getDeclaredField("offline");
        f.setAccessible(true);
        ((double[]) f.get(b.flares))[part] = ticks;
    }

    public static void main(String[] a) throws Exception {
        Shots.requireFolder(a);
        String dir = a[0];
        GamePanel b = Shots.battle(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.MODERATE);
        AutopilotTest.maxShip(b.upgrades);
        b.upgrades.setCredits(b.upgrades.autopilotCost());
        b.upgrades.buyAutopilot();
        b.parts.restore(new double[]{100, 100, 100});
        b.lives = 6;
        AutopilotTest.key(b, "pressed T");
        quiet(b);
        Shots.check(b.autopilot.active(), "T switches it on");
        BufferedImage on = Shots.paint(b);

        // A shield soaks the hit: the autopilot keeps flying
        b.shieldTimer = 300;
        b.battle.hitPlayer();
        Shots.check(b.autopilot.active(), "a hit the shield soaks up leaves it flying");

        // A hit that costs a life knocks it out
        b.damageCooldown = 0;
        b.battle.hitPlayer();
        Shots.check(b.autopilot.engaged() && !b.autopilot.active(), "a hit that costs a life knocks it out");
        Shots.check("REBOOTING".equals(b.autopilot.fault()), "it is rebooting (" + b.autopilot.fault() + ")");
        Shots.check(b.pickupText.contains("KNOCKED OUT"), "it says so: " + b.pickupText);
        Shots.check(b.autopilot.rebootSeconds() == 5, "back in 5 seconds (" + b.autopilot.rebootSeconds() + ")");
        Shots.check(b.autopilotOn, "it is still switched on");
        b.parts.restore(new double[]{100, 100, 100});      // (the hit also damaged a part; keep that out of this check)
        calm(b, 60);
        BufferedImage rebooting = Shots.paint(b);
        Shots.check(!b.autopilot.active() && b.autopilot.rebootSeconds() == 4, "a second later it is still down (" + b.autopilot.rebootSeconds() + "s left)");

        // Switched off and on again while rebooting: it says when it will be back
        AutopilotTest.key(b, "pressed T");
        Shots.check(!b.autopilot.engaged(), "T switches it off");
        AutopilotTest.key(b, "pressed T");
        Shots.check(b.pickupText.contains("REBOOTING, BACK IN"), "on again mid-reboot: " + b.pickupText);

        calm(b, Autopilot.REBOOT_TICKS - 60);
        Shots.check(b.autopilot.active(), "after the reboot it flies again by itself");
        Shots.check(b.pickupText.contains("BACK ONLINE"), "and says so: " + b.pickupText);

        // Badly damaged parts keep it down until they are repaired
        b.parts.restore(new double[]{100, 100, 45});
        calm(b, 2);
        Shots.check(b.autopilot.active(), "a merely damaged part (45%) does not stop it");
        b.parts.restore(new double[]{100, 100, 20});
        calm(b, 2);
        Shots.check(!b.autopilot.active() && "ENGINES DAMAGED".equals(b.autopilot.fault()), "critical engines (20%) take it down (" + b.autopilot.fault() + ")");
        Shots.check(b.pickupText.startsWith("AUTOPILOT DOWN: ENGINES DAMAGED"), "it says so: " + b.pickupText);
        BufferedImage damaged = Shots.paint(b);
        calm(b, 120);
        Shots.check(!b.autopilot.active(), "it stays down while they are critical (2 s later)");
        int back = 0;
        while (!b.autopilot.active() && back < 1200) { calm(b, 1); back++; }
        Shots.check(b.autopilot.active() && b.parts.percent(ShipParts.ENGINES) >= 30,
                    "nano-repair mends the engines past 30% and it comes back by itself (" + back / 60 + " s)");
        b.parts.restore(new double[]{0, 100, 100});
        calm(b, 2);
        Shots.check("CANNONS DAMAGED".equals(b.autopilot.fault()), "broken cannons count too (" + b.autopilot.fault() + ")");
        b.parts.restore(new double[]{100, 100, 100});
        calm(b, 2);
        Shots.check(b.autopilot.active() && b.pickupText.contains("BACK ONLINE"), "repaired, it is back: " + b.pickupText);

        // A solar flare knocking a part offline takes it down until the part comes back
        offline(b, ShipParts.FEED, 90);
        calm(b, 2);
        Shots.check("AMMO FEED OFFLINE".equals(b.autopilot.fault()), "a flare's outage takes it down (" + b.autopilot.fault() + ")");
        BufferedImage flare = Shots.paint(b);
        calm(b, 200);
        Shots.check(b.autopilot.active(), "and it is back when the part is (" + b.autopilot.fault() + ")");

        // While it is switched off, hits don't start a reboot
        AutopilotTest.key(b, "pressed T");
        b.damageCooldown = 0;
        b.battle.hitPlayer();
        b.parts.restore(new double[]{100, 100, 100});
        AutopilotTest.key(b, "pressed T");
        Shots.check(b.autopilot.active(), "a hit while it is off leaves it ready to switch on");

        // A new battle starts it fresh
        b.damageCooldown = 0;
        b.battle.hitPlayer();
        b.parts.restore(new double[]{100, 100, 100});
        b.resetRunExtras();
        Shots.check(b.autopilot.fault() == null, "a new battle clears a reboot");

        // The chip, in each state
        int x = 800 - 230, y = GamePanel.PLAY_BOTTOM - 40, w = 230, h = 32;
        BufferedImage sheet = new BufferedImage(w * 2, h * 2 * 4, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = sheet.createGraphics();
        BufferedImage[] shots = {on, rebooting, damaged, flare};
        for (int i = 0; i < 4; i++) g.drawImage(Shots.zoom(shots[i], x, y, w, h, 2), 0, i * h * 2, null);
        g.dispose();
        Shots.save(sheet, dir + "/autopilot_chips.png");
        Shots.save(damaged, dir + "/autopilot_damaged.png");

        System.out.println(Shots.fails == 0 ? "ALL PASSED" : (Shots.fails + " FAILED"));
        System.exit(Shots.fails == 0 ? 0 : 1);
    }
}
