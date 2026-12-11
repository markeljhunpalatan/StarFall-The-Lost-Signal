package starlightrescue;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Cooldowns on the quick shop: each item restocks after it is bought. QuickShopCooldownTest <dir> */
public class QuickShopCooldownTest {

    static int fails = 0;

    static void check(boolean ok, String what) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (!ok) fails++;
    }

    static GamePanel battle() {
        GamePanel p = new GamePanel();
        p.gameTimer.stop();
        p.startGame(GamePanel.GameMode.LEVEL, GamePanel.Difficulty.EASY);
        p.skipTitleCard();
        for (int i = 0; i < 200 && p.currentState != GamePanel.GameState.PLAYING; i++) p.step();
        p.hangar.setCredits(5000);
        return p;
    }

    /** Lets the double-press guard pass without running the battle. */
    static void unguard(GamePanel p) {
        p.quickBuyCooldown = 0;
    }

    public static void main(String[] a) throws Exception {
        Shots.requireFolder(a);
        File dir = new File(a[0]);
        dir.mkdirs();
        int sec = GamePanel.TICKS_PER_SECOND;

        GamePanel p = battle();
        check(p.currentState == GamePanel.GameState.PLAYING, "in battle");
        for (int i = 0; i < 5; i++) check(!p.quickShop.coolingDown(i), QuickShop.QUICK_NAMES[i] + ": ready at the start");

        // Buy rapid fire, then try again at once
        int credits = p.hangar.getCredits();
        p.quickShop.quickBuy(0);
        check(p.rapidTimer > 0 && p.hangar.getCredits() == credits - 75, "rapid fire bought (-75)");
        check(p.quickShop.cooldownSeconds(0) == 20, "...and restocks for 20 s");
        unguard(p);
        int timer = p.rapidTimer;
        credits = p.hangar.getCredits();
        p.quickShop.quickBuy(0);
        check(p.hangar.getCredits() == credits && p.rapidTimer == timer, "buying it again at once does nothing, and costs nothing");
        check(p.pickupText.contains("RAPID FIRE RESTOCKING - READY IN 20s"), "...it says when it is ready (" + p.pickupText + ")");

        // The others are still for sale
        unguard(p);
        p.quickShop.quickBuy(1);
        check(p.shieldTimer > 0 && p.quickShop.cooldownSeconds(1) == 30, "the shield can still be bought (30 s restock)");
        unguard(p);
        p.ammo = 0;
        p.quickShop.quickBuy(3);
        check(p.ammo == p.upgrades.getAmmoMax() && p.quickShop.cooldownSeconds(3) == 12, "ammo too (12 s restock)");
        unguard(p);
        p.lives = 1;
        p.quickShop.quickBuy(2);
        check(p.lives == 2 && p.quickShop.cooldownSeconds(2) == 30, "the repair kit too (30 s restock)");
        unguard(p);
        p.quickShop.quickBuy(4);
        check(p.ally != null && p.quickShop.cooldownSeconds(4) == 45, "hiring an ally too (45 s restock)");

        // "Already" comes before the cooldown
        unguard(p);
        p.quickShop.quickBuy(1);
        check(p.pickupText.contains("ALREADY ACTIVE"), "the shield while it is up: it says it is already active (" + p.pickupText + ")");

        // It counts down in battle, not while paused
        int before = p.quickCooldown[0];
        for (int i = 0; i < 30; i++) p.step();
        check(p.quickCooldown[0] == before - 30, "it counts down in battle (" + before + " -> " + p.quickCooldown[0] + ")");
        p.currentState = GamePanel.GameState.PAUSED;
        for (int i = 0; i < 60; i++) p.step();
        check(p.quickCooldown[0] == before - 30, "...and waits while the game is paused");
        p.currentState = GamePanel.GameState.PLAYING;

        // A picture partway: shade drains on each button
        p.quickCooldown[0] = (int) (0.7 * 20 * sec);
        p.quickCooldown[1] = (int) (0.3 * 30 * sec);
        p.quickCooldown[2] = 0;
        p.quickCooldown[3] = (int) (0.5 * 12 * sec);
        p.quickFlash[0] = p.quickFlash[1] = p.quickFlash[2] = p.quickFlash[3] = p.quickFlash[4] = 0;
        p.shieldTimer = 0;
        p.rapidTimer = 0;
        BufferedImage img = ResultShots.paint(p);
        ImageIO.write(img, "png", new File(dir, "shop_battle.png"));
        BufferedImage bar = img.getSubimage(344, 540, 456, 60);
        BufferedImage big = new BufferedImage(456 * 2, 120, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = big.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.drawImage(bar, 0, 0, 912, 120, null);
        g.dispose();
        ImageIO.write(big, "png", new File(dir, "shop_bar_zoom.png"));

        // Ready again: it flashes, and can be bought
        p.quickCooldown[0] = 1;
        p.quickFlash[0] = 0;
        p.quickShop.updateCooldowns();
        check(!p.quickShop.coolingDown(0) && p.quickFlash[0] > 0, "ready again: the button flashes");
        unguard(p);
        credits = p.hangar.getCredits();
        p.quickShop.quickBuy(0);
        check(p.hangar.getCredits() == credits - 75 && p.quickShop.cooldownSeconds(0) == 20, "...and it can be bought again");

        // A whole cooldown, tick by tick
        p.quickCooldown[3] = 12 * sec;
        int ticks = 0;
        while (p.quickShop.coolingDown(3)) { p.quickShop.updateCooldowns(); ticks++; }
        check(ticks == 12 * sec, "ammo's restock takes 12 s (" + ticks + " ticks)");

        // A new battle starts with everything ready
        p.beginMission(Mission.LEVELS[0], 0);
        boolean allReady = true;
        for (int i = 0; i < 5; i++) allReady &= !p.quickShop.coolingDown(i);
        check(allReady, "a new mission: everything ready again");

        // The keys go through the same rules
        GamePanel k = battle();
        k.getActionMap().get("pressed 4").actionPerformed(new java.awt.event.ActionEvent(k, 0, "pressed 4"));
        boolean firstKey = k.quickShop.coolingDown(3) || k.ammo == k.upgrades.getAmmoMax();
        k.ammo = 0;
        unguard(k);
        k.quickCooldown[3] = 5 * sec;
        k.getActionMap().get("pressed 4").actionPerformed(new java.awt.event.ActionEvent(k, 0, "pressed 4"));
        check(firstKey && k.ammo == 0 && k.pickupText.contains("RESTOCKING"), "key 4 while ammo restocks: refused (" + k.pickupText + ")");

        // The help page mentions it
        GamePanel h = new GamePanel();
        h.gameTimer.stop();
        h.currentState = GamePanel.GameState.INSTRUCTIONS;
        h.helpPage = 3;
        ImageIO.write(ResultShots.paint(h), "png", new File(dir, "help_ship.png"));

        System.out.println(fails == 0 ? "ALL PASSED" : fails + " FAILED");
        System.exit(fails == 0 ? 0 : 1);
    }
}
