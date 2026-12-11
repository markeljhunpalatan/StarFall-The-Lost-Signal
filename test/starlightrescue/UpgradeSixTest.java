package starlightrescue;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.File;
import java.util.Properties;
import java.util.Random;
import javax.imageio.ImageIO;
import javax.swing.JComponent;
import javax.swing.KeyStroke;

/**
 * The two new upgrades, TARGETING (critical hits) and TRACTOR BEAM (pulls pickups in,
 * then salvages extra credits): the upgrade maths, saving, the station's six cards and
 * keys 1 - 6, and what they do in battle. Pictures go to the folder given.
 */
public class UpgradeSixTest {

    static int fails = 0;
    static String dir;

    static void check(boolean ok, String what) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (!ok) fails++;
    }

    static boolean key(GamePanel p, int code, int mods, boolean release) {
        Object name = p.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(KeyStroke.getKeyStroke(code, mods, release));
        if (name == null) return false;
        p.getActionMap().get(name).actionPerformed(null);
        return true;
    }

    static void shot(GamePanel p, String name) throws Exception {
        ImageIO.write(ResultShots.paint(p), "png", new File(dir, name + ".png"));
    }

    /** A ship at the top player level with plenty of credits. */
    static void richAndSkilled(Upgrades u) {
        u.addCredits(100000);
        u.addXpSkippingQuests(100000);
    }

    static void buyTo(Upgrades u, int track, int level) {
        while (u.getLevel(track) < level && u.buy(track)) { }
    }

    public static void main(String[] a) throws Exception {
        Shots.requireFolder(a);

        dir = a[0];
        new File(dir).mkdirs();

        System.out.println("--- the upgrade maths");
        check(Upgrades.TRACKS == 6, "six upgrade tracks");
        check(Upgrades.totalSteps() == 31, "31 upgrade steps in all (was 22): " + Upgrades.totalSteps());

        Upgrades u = new Upgrades();
        check(u.getLevel(Upgrades.TARGETING) == 0 && u.getLevel(Upgrades.TRACTOR) == 0, "a brand new ship has neither");
        check(u.getCritChance() == 0 && u.getPullRange() == 0 && u.getSalvageBonus() == 0, "so no crits, no pull, no salvage");
        check(u.withSalvage(100) == 100, "credits unchanged without salvage");
        check(u.currentText(Upgrades.TARGETING).equals("No targeting computer"), "card says: " + u.currentText(Upgrades.TARGETING));
        check(u.nextText(Upgrades.TARGETING).startsWith("8%"), "next: " + u.nextText(Upgrades.TARGETING));
        check(u.nextText(Upgrades.TRACTOR).contains("150"), "next: " + u.nextText(Upgrades.TRACTOR));

        u.addCredits(5000);
        check(!u.buy(Upgrades.TARGETING), "TARGETING needs player level 2 first");
        check(u.buy(Upgrades.TRACTOR), "TRACTOR BEAM can be bought at level 1");
        check(u.getPullRange() == 150, "pull range 150");
        u.addXpSkippingQuests(Upgrades.LEVEL_XP[1]);
        check(u.playerLevel() == 2 && u.buy(Upgrades.TARGETING), "TARGETING bought at level 2");
        check(u.getCritChance() == 8 && u.getCritDamage() == 2.0, "8% crits for double damage");

        // A ship with no TARGETING draws no random numbers when it fires (other randomness stays the same)
        Upgrades plain = new Upgrades();
        Random r1 = new Random(7);
        Random r2 = new Random(7);
        for (int i = 0; i < 50; i++) plain.rollCritical(r1);
        check(r1.nextInt() == r2.nextInt(), "no TARGETING: rolling uses no random numbers");

        Upgrades top = new Upgrades();
        richAndSkilled(top);
        buyTo(top, Upgrades.TARGETING, 5);
        buyTo(top, Upgrades.TRACTOR, 4);
        check(top.isMaxed(Upgrades.TARGETING) && top.isMaxed(Upgrades.TRACTOR), "both can be maxed");
        check(top.getCritChance() == 22 && top.getCritDamage() == 3.0, "maxed: 22% crits at x3");
        check(top.getPullRange() == 260 && top.getSalvageBonus() == 30, "maxed: range 260, +30% salvage");
        // (this ship has star ranks too: each adds 2% more, see Upgrades.starCreditBonus)
        int stars = top.starCreditBonus();
        check(top.withSalvage(100) == 130 + stars && top.withSalvage(10) == 10 + Math.round((30 + stars) / 10f),
              "salvage adds 30% (plus " + stars + "% from the stars): 100 -> " + top.withSalvage(100));
        check(top.displayName(Upgrades.TRACTOR).equals("SALVAGE BEAM"), "TRACTOR BEAM MK II is the SALVAGE BEAM");
        System.out.println("       texts: " + top.currentText(Upgrades.TARGETING) + "  |  " + top.currentText(Upgrades.TRACTOR));

        int crits = 0;
        Random rr = new Random(3);
        for (int i = 0; i < 20000; i++) if (top.rollCritical(rr)) crits++;
        check(Math.abs(crits / 200.0 - 22) < 1.5, "about 22% of rolls crit: " + crits / 200.0 + "%");

        System.out.println("--- full power and the Q shockwave");
        Upgrades core = new Upgrades();
        richAndSkilled(core);
        for (int t = 0; t < Upgrades.CORE_TRACKS; t++) buyTo(core, t, core.getMaxLevel(t));
        check(core.coreMaxed() && !core.isFullyUpgraded(), "core four maxed: the shockwave is ready, but not every track");
        buyTo(core, Upgrades.TARGETING, 5);
        buyTo(core, Upgrades.TRACTOR, 4);
        check(core.isFullyUpgraded() && core.purchases() == 31, "all six maxed: fully upgraded, 31 purchases");
        check(core.getShipClass().equals("CELESTIAL"), "still the top class");

        System.out.println("--- refunds, undo and saving");
        int before = top.getCredits();
        int value = top.refundValue(Upgrades.TRACTOR);
        check(top.refund(Upgrades.TRACTOR) && top.getCredits() == before + value && top.getLevel(Upgrades.TRACTOR) == 3, "selling SALVAGE BEAM refunds " + value);
        int[] snap = top.levelsSnapshot();
        top.refund(Upgrades.TARGETING);
        top.restoreLevels(snap);
        check(top.getLevel(Upgrades.TARGETING) == 5, "undo puts TARGETING back");

        Properties data = new Properties();
        top.save(data, "adventure.");
        check("5".equals(data.getProperty("adventure.upgrade.targeting")) && "3".equals(data.getProperty("adventure.upgrade.tractor")), "saved under upgrade.targeting / upgrade.tractor");
        Upgrades back = new Upgrades();
        back.load(data, "adventure.");
        check(back.getLevel(Upgrades.TARGETING) == 5 && back.getLevel(Upgrades.TRACTOR) == 3, "and loaded back");

        Properties old = new Properties();
        old.setProperty("adventure.wallet", "900");
        old.setProperty("adventure.upgrade.cannons", "7");
        old.setProperty("adventure.upgrade.hull", "4");
        Upgrades oldShip = new Upgrades();
        oldShip.load(old, "adventure.");
        check(oldShip.getLevel(Upgrades.CANNONS) == 7 && oldShip.getLevel(Upgrades.HULL) == 4, "an old save keeps its upgrades");
        check(oldShip.getLevel(Upgrades.TARGETING) == 0 && oldShip.getLevel(Upgrades.TRACTOR) == 0, "and starts the new two at 0");
        Upgrades.forget(data, "adventure.");
        check(!data.containsKey("adventure.upgrade.targeting") && !data.containsKey("adventure.upgrade.tractor"), "forget removes the new keys too");

        System.out.println("--- Level and Expedition ships (their loadouts list only the four core tracks)");
        Upgrades lvl = Upgrades.levelShip(new int[]{3, 3, 2, 1}, 1.4);
        check(lvl.getLevel(Upgrades.CANNONS) == 3 && lvl.getLevel(Upgrades.TARGETING) == 0 && lvl.getLevel(Upgrades.TRACTOR) == 0, "a Level ship starts with no TARGETING or TRACTOR BEAM");
        check(lvl.nextCost(Upgrades.TRACTOR) == 170, "at its own prices: " + lvl.nextCost(Upgrades.TRACTOR));
        check(Expedition.newShip().getLevel(Upgrades.TARGETING) == 0, "the Expedition ship too");

        System.out.println("--- the station: keys 1 - 6 and the cards");
        GamePanel p = new GamePanel();
        p.gameTimer.stop();
        p.station.setHangarMode(GamePanel.GameMode.ADVENTURE);
        p.station.openHangarFromMenu();
        p.hangar.addCredits(600);
        shot(p, "station_new_ship");

        int credits = p.hangar.getCredits();
        key(p, KeyEvent.VK_5, 0, false);
        check(p.hangar.getLevel(Upgrades.TARGETING) == 0 && p.upgradeMessage.contains("LEVEL"), "key 5: TARGETING needs level 2 (" + p.upgradeMessage + ")");
        key(p, KeyEvent.VK_6, 0, false);
        check(p.hangar.getLevel(Upgrades.TRACTOR) == 1 && p.hangar.getCredits() == credits - 120, "key 6 buys TRACTOR BEAM for 120");
        key(p, KeyEvent.VK_6, InputEvent.SHIFT_DOWN_MASK, false);
        check(p.hangar.getLevel(Upgrades.TRACTOR) == 0, "Shift+6 sells it back");
        p.mouse.handleClick(Layout.BUY_BUTTONS[5].x + 20, Layout.BUY_BUTTONS[5].y + 10);
        check(p.hangar.getLevel(Upgrades.TRACTOR) == 1, "clicking its BUY button buys it");
        p.mouse.handleClick(Layout.SELL_BUTTONS[5].x + 20, Layout.SELL_BUTTONS[5].y + 10);
        check(p.hangar.getLevel(Upgrades.TRACTOR) == 0, "and its SELL button sells it");
        p.station.undoHangar();
        check(p.hangar.getLevel(Upgrades.TRACTOR) == 1, "undo brings it back");

        for (int i = 0; i < Upgrades.TRACKS; i++) {
            java.awt.Rectangle c = Layout.UPGRADE_CARDS[i];
            check(c.y + c.height <= 522 && c.x + c.width <= 790, "card " + (i + 1) + " fits the station: " + c);
            check(c.contains(Layout.BUY_BUTTONS[i]) && c.contains(Layout.SELL_BUTTONS[i]), "card " + (i + 1) + " holds its buttons");
            for (int j = i + 1; j < Upgrades.TRACKS; j++) {
                check(!c.intersects(Layout.UPGRADE_CARDS[j]), "cards " + (i + 1) + " and " + (j + 1) + " don't overlap");
            }
        }
        check(!Layout.UPGRADE_CARDS[4].intersects(Layout.LAUNCH_BUTTON) && !Layout.UPGRADE_CARDS[5].intersects(Layout.LAUNCH_BUTTON), "the bottom cards clear the launch button");

        // A well-upgraded Level ship between rounds, like the station after round 7
        GamePanel q = new GamePanel();
        q.gameTimer.stop();
        q.currentState = GamePanel.GameState.DIFFICULTY_SELECT;
        q.rounds.openLevelStation(GamePanel.Difficulty.MODERATE);
        Upgrades ship = q.hangar;
        richAndSkilled(ship);
        buyTo(ship, Upgrades.CANNONS, 7);
        buyTo(ship, Upgrades.AMMO, 6);
        buyTo(ship, Upgrades.ENGINES, 6);
        buyTo(ship, Upgrades.HULL, 4);
        buyTo(ship, Upgrades.TARGETING, 4);
        buyTo(ship, Upgrades.TRACTOR, 1);
        ship.setCredits(1240);
        q.previewPlayer.setLoadout(ship);
        q.levelStationMidRun = true;
        q.levelRound = 7;
        for (int i = 0; i < 90; i++) q.step();
        shot(q, "station_midrun");

        // Every card text fits its two lines (or is cut with "...")
        System.out.println("       now/next texts:");
        for (int t = 0; t < Upgrades.TRACKS; t++) {
            System.out.println("         " + ship.displayName(t) + ": " + ship.currentText(t) + "  ->  " + ship.nextText(t));
        }

        System.out.println("--- in battle");
        GamePanel b = ResultShots.battle(GamePanel.GameMode.ADVENTURE, GamePanel.Difficulty.MODERATE, 0);
        Upgrades fit = b.upgrades;
        richAndSkilled(fit);
        buyTo(fit, Upgrades.CANNONS, 3);
        buyTo(fit, Upgrades.TARGETING, 5);
        buyTo(fit, Upgrades.TRACTOR, 4);
        fit.setCredits(500);
        b.player.setLoadout(fit);

        int critShots = 0;
        int base = 20;
        boolean critDamageRight = true;
        for (int i = 0; i < 4000; i++) {
            Bullet s = b.weapons.shipShot(100, 100, 0, Weapon.PLASMA, base, 0);
            if (s.isCritical()) {
                critShots++;
                if (s.getDamage() != (int) Math.round(base * b.nebulae.damageFactor() * 3.0)) critDamageRight = false;
            } else if (s.getDamage() != (int) Math.round(base * b.nebulae.damageFactor())) {
                critDamageRight = false;
            }
        }
        check(Math.abs(critShots / 40.0 - 22) < 2.5, "about 22% of shots are crits: " + critShots / 40.0 + "%");
        check(critDamageRight, "a crit does x3 damage, other shots the usual");

        // Salvage on credits earned
        int wallet = b.hangar.getCredits();
        b.battle.earn(100, 300, 300);
        b.floatingTexts.clear();
        int starBonus = b.hangar.starCreditBonus();
        check(b.hangar.getCredits() == wallet + 130 + starBonus,
              "destroying something worth 100 pays " + (130 + starBonus) + " with the SALVAGE BEAM (and " + starBonus + "% from the stars)");

        // The tractor beam pulls a pickup in from 220 away and the ship collects it
        b.powerUps.clear();
        b.enemies.clear();
        b.enemyBullets.clear();
        b.player.placeAt(160, 300);
        PowerUp near = new PowerUp(b.player.getCenterX() + 200 - PowerUp.SIZE / 2.0, b.player.getCenterY() - 100 - PowerUp.SIZE / 2.0, PowerUp.Type.SHIELD);
        b.powerUps.add(near);
        int ticks = 0;
        while (b.powerUps.contains(near) && ticks < 200) {
            b.damageCooldown = 1000000;
            b.step();
            b.currentState = GamePanel.GameState.PLAYING;
            ticks++;
        }
        check(near.isPulled() && !b.powerUps.contains(near), "the beam caught it and the ship collected it in " + ticks + " ticks");

        // Without the beam a pickup that far away drifts off
        GamePanel n = ResultShots.battle(GamePanel.GameMode.ADVENTURE, GamePanel.Difficulty.MODERATE, 0);
        n.powerUps.clear();
        n.enemies.clear();
        n.player.placeAt(160, 300);
        PowerUp away = new PowerUp(n.player.getCenterX() + 200, n.player.getCenterY() - 100, PowerUp.Type.SHIELD);
        n.powerUps.add(away);
        for (int i = 0; i < 40; i++) { n.damageCooldown = 1000000; n.step(); n.currentState = GamePanel.GameState.PLAYING; }
        check(!away.isPulled() && n.powerUps.contains(away), "no TRACTOR BEAM: no pull");

        // The battle picture: the sight and dish on the ship, crit shots in gold, a pickup in the beam
        b.player.placeAt(150, 280);
        PowerUp caught = new PowerUp(b.player.getCenterX() + 120, b.player.getCenterY() + 40, PowerUp.Type.REPAIR);
        b.powerUps.add(caught);
        for (int i = 0; i < 4; i++) { b.damageCooldown = 1000000; b.step(); b.currentState = GamePanel.GameState.PLAYING; }
        b.bullets.clear();
        for (int i = 0; i < 4; i++) {
            Bullet s = new Bullet(260 + i * 90, 280 + (i % 2) * 30, 0, Weapon.ARC, 7, 0);
            s.setHue(b.player.getShotHue());
            s.setCritical(i % 2 == 0);
            b.bullets.add(s);
        }
        GamePanel.FloatingText crit = new GamePanel.FloatingText("CRIT!", 560, 262, SpaceBattle.CRIT_GOLD);
        crit.life = 30;
        b.floatingTexts.add(crit);
        b.damageCooldown = 0;
        b.player.setBlinking(false);
        shot(b, "battle_crit_tractor");

        System.out.println(fails == 0 ? "ALL PASSED" : fails + " FAILED");
        System.exit(fails == 0 ? 0 : 1);
    }
}
