package starlightrescue;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Solar flares: stars, the wave, systems going offline, reboots and auto-repair. SolarFlareTest <dir> */
public class SolarFlareTest {

    static int fails = 0;
    static final int SEC = GamePanel.TICKS_PER_SECOND;

    static void check(boolean ok, String what) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (!ok) fails++;
    }

    static GamePanel battle(GamePanel.GameMode mode, GamePanel.Difficulty difficulty) {
        GamePanel p = new GamePanel();
        p.gameTimer.stop();
        p.startGame(mode, difficulty);
        p.skipTitleCard();
        for (int i = 0; i < 200 && p.currentState != GamePanel.GameState.PLAYING; i++) p.step();
        p.hangar.setCredits(5000);
        return p;
    }

    static void hull(GamePanel p, int level) {
        int[] l = p.upgrades.levelsSnapshot();
        l[Upgrades.HULL] = level;
        p.upgrades.restoreLevels(l);
    }

    /** Clears the danger round the ship, so only the flare can touch it. */
    static void calm(GamePanel p) {
        p.enemies.clear();
        p.enemyBullets.clear();
        p.hazards.clear();
        p.damageCooldown = 0;
        p.shieldTimer = 0;
        p.overdriveTimer = 0;
    }

    /** Starts a flare of this star and runs it until its wave reaches the ship. */
    static void hit(GamePanel p, SolarFlare.Star star) {
        calm(p);
        p.flares.start(star);
        for (int i = 0; i < 400 && !p.flares.flare.struck; i++) {
            p.flares.update();
        }
    }

    static int speed(GamePanel p) {
        try {
            java.lang.reflect.Field f = Player.class.getDeclaredField("speed");
            f.setAccessible(true);
            return ((Number) f.get(p.player)).intValue();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    static void finishFlare(GamePanel p) {
        for (int i = 0; i < 400 && p.flares.flare != null; i++) p.flares.update();
    }

    public static void main(String[] a) throws Exception {
        Shots.requireFolder(a);
        File dir = new File(a[0]);
        dir.mkdirs();

        // ----- Which stars each mode gets -----
        check(battle(GamePanel.GameMode.LEVEL, GamePanel.Difficulty.EASY).flares.hottest() == SolarFlare.Star.ORANGE, "Level easy: up to orange stars");
        check(battle(GamePanel.GameMode.LEVEL, GamePanel.Difficulty.MODERATE).flares.hottest() == SolarFlare.Star.WHITE, "Level moderate: up to white stars");
        check(battle(GamePanel.GameMode.LEVEL, GamePanel.Difficulty.HARD).flares.hottest() == SolarFlare.Star.BLUE_GIANT, "Level hard: blue giants too");
        GamePanel adv = battle(GamePanel.GameMode.ADVENTURE, GamePanel.Difficulty.MODERATE);
        check(adv.flares.hottest() == SolarFlare.Star.RED_DWARF, "Adventure, first mission: red dwarfs only (" + adv.flares.hottest() + ")");
        GamePanel hc = battle(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.MODERATE);
        check(hc.flares.hottest() == SolarFlare.Star.BLUE_GIANT, "Hardcore: every kind");

        GamePanel easy = battle(GamePanel.GameMode.LEVEL, GamePanel.Difficulty.EASY);
        int[] count = new int[SolarFlare.Star.values().length];
        for (int i = 0; i < 3000; i++) count[easy.flares.pickStar().ordinal()]++;
        check(count[2] + count[3] + count[4] == 0, "Level easy never picks a star hotter than orange");
        check(count[0] > count[1] && count[1] > 0, "cool red dwarfs come more often than orange stars (" + count[0] + " / " + count[1] + ")");
        int[] all = new int[SolarFlare.Star.values().length];
        for (int i = 0; i < 6000; i++) all[hc.flares.pickStar().ordinal()]++;
        check(all[0] > all[2] && all[2] > all[4] && all[4] > 0, "hardcore: every kind comes, blue giants the rarest (" + java.util.Arrays.toString(all) + ")");

        // ----- They come by themselves, after a while -----
        GamePanel p = battle(GamePanel.GameMode.LEVEL, GamePanel.Difficulty.MODERATE);
        check(p.flares.flare == null && !p.flares.anyOffline(), "a new battle: no flare, every system working");
        int ticks = 0;
        while (p.flares.flare == null && ticks < 40 * SEC) { p.flares.update(); ticks++; }
        check(p.flares.flare != null && ticks >= 18 * SEC && ticks <= 28 * SEC, "the first flare starts 18-28 s in (" + ticks / SEC + " s)");
        finishFlare(p);
        p.flares.reset();

        // Not while a boss is making its entrance
        p.warningTimer = 200;
        for (int i = 0; i < 40 * SEC; i++) p.flares.update();
        check(p.flares.flare == null, "no flare starts during a boss warning");
        p.warningTimer = 0;

        // ----- A yellow star: the cannons go down, and take damage -----
        p = battle(GamePanel.GameMode.LEVEL, GamePanel.Difficulty.MODERATE);
        p.parts.repairAll(100);
        hit(p, SolarFlare.Star.YELLOW);
        check(p.flares.offline(ShipParts.CANNONS), "a yellow star's flare knocks the cannons offline");
        check(!p.flares.offline(ShipParts.FEED) && !p.flares.offline(ShipParts.ENGINES), "...and nothing else");
        check(p.parts.percent(ShipParts.CANNONS) == 90, "...and damages them 10% (" + p.parts.percent(ShipParts.CANNONS) + "%)");
        check(p.systemAlert.contains("SOLAR FLARE") && p.systemAlert.contains("CANNONS"), "the alert says so (" + p.systemAlert + ")");
        check(p.flares.flash > 0, "the screen lights up in the star's colour");

        // The guns can't fire
        calm(p);
        p.bullets.clear();
        p.ammo = p.upgrades.getAmmoMax();
        p.shotCooldown = 0;
        p.emptyClickTimer = 0;
        p.shooting = true;
        p.battle.updateGame();
        check(p.bullets.isEmpty() && p.ammo == p.upgrades.getAmmoMax(), "holding fire with the cannons offline: nothing fires");
        check(p.emptyClickTimer > 0, "...just a dry click");
        p.shooting = false;

        // It comes back by itself after 9 s
        finishFlare(p);
        hit(p, SolarFlare.Star.YELLOW);
        ticks = 0;
        while (p.flares.offline(ShipParts.CANNONS) && ticks < 60 * SEC) { p.flares.update(); ticks++; }
        check(Math.abs(ticks - 9 * SEC) <= 1, "with no auto-repair, the cannons reboot after 9 s (" + ticks + " ticks)");
        check(p.pickupText.contains("CANNONS BACK ONLINE"), "...and it says so (" + p.pickupText + ")");
        finishFlare(p);

        // ----- A red dwarf: the engines go down, no damage -----
        p.parts.repairAll(100);
        p.player.setSpeed(p.upgrades.getSpeed());
        hit(p, SolarFlare.Star.RED_DWARF);
        check(p.flares.offline(ShipParts.ENGINES) && p.parts.percent(ShipParts.ENGINES) == 100, "a red dwarf knocks the engines out, with no damage");
        p.battle.updateShipParts();
        check(speed(p) == SpaceBattle.DRIFT_SPEED, "the ship only drifts (speed " + speed(p) + ")");
        int[] lv = p.upgrades.levelsSnapshot();
        lv[Upgrades.ENGINES] = 4;                 // boost unlocked
        p.upgrades.restoreLevels(lv);
        p.boostCooldown = 0;
        p.systemAlert = "";
        p.weapons.tryBoost();
        check(!p.player.isBoosting() && p.systemAlert.contains("NO BOOST"), "boost refused (" + p.systemAlert + ")");
        p.flares.rebootAll();
        p.battle.updateShipParts();
        check(speed(p) > SpaceBattle.DRIFT_SPEED, "back online: full speed again (" + speed(p) + ")");
        finishFlare(p);

        // ----- An orange star: the ammo feed goes down, the reload stalls -----
        hit(p, SolarFlare.Star.ORANGE);
        check(p.flares.offline(ShipParts.FEED), "an orange star knocks the ammo feed out");
        calm(p);
        p.reloadTimer = 50;
        p.reloadTotal = 100;
        p.battle.updateGame();
        check(p.reloadTimer == 50, "the reload stalls while the feed is offline");
        p.reloadTimer = 0;
        p.ammo = 1;
        p.systemAlert = "";
        p.weapons.startManualReload();
        check(p.reloadTimer == 0 && p.systemAlert.contains("CAN'T RELOAD"), "a manual reload is refused (" + p.systemAlert + ")");
        p.flares.rebootAll();
        finishFlare(p);

        // ----- White and blue stars: two systems, then all three -----
        p.parts.repairAll(100);
        hit(p, SolarFlare.Star.WHITE);
        int down = 0;
        for (int part = 0; part < ShipParts.COUNT; part++) if (p.flares.offline(part)) down++;
        check(down == 2, "a white star knocks two systems out (" + down + ")");
        p.flares.rebootAll();
        finishFlare(p);
        p.parts.repairAll(100);
        hit(p, SolarFlare.Star.BLUE_GIANT);
        boolean allDown = p.flares.offline(ShipParts.CANNONS) && p.flares.offline(ShipParts.FEED) && p.flares.offline(ShipParts.ENGINES);
        check(allDown, "a blue giant knocks all three out");
        check(p.parts.percent(ShipParts.CANNONS) == 85 && p.parts.percent(ShipParts.ENGINES) == 85, "...and damages each 15%");

        // ----- Repairs reboot everything at once -----
        p.lives = GamePanel.MAX_LIVES;
        p.parts.repairAll(100);
        p.quickBuyCooldown = 0;
        int credits = p.hangar.getCredits();
        p.quickShop.quickBuy(2);
        check(p.hangar.getCredits() < credits, "the repair kit can be bought with a perfect ship while systems are offline");
        check(!p.flares.anyOffline(), "...and it reboots everything");
        check(p.pickupText.contains("SYSTEMS REBOOTED") && !p.pickupText.contains("+1 LIFE"), "...it says so, with no life it didn't give (" + p.pickupText + ")");
        finishFlare(p);

        p.quickCooldown[2] = 0;
        p.quickBuyCooldown = 0;
        p.quickShop.quickBuy(2);
        check(p.pickupText.contains("PERFECT SHAPE"), "with nothing offline and a perfect ship, the kit is refused as before");

        hit(p, SolarFlare.Star.YELLOW);
        p.battle.collectPowerUp(new PowerUp(100, 100, PowerUp.Type.REPAIR));
        check(!p.flares.anyOffline() && p.pickupText.startsWith("SYSTEMS REBOOTED"), "a green repair pickup reboots them too (" + p.pickupText + ")");
        finishFlare(p);

        hit(p, SolarFlare.Star.YELLOW);
        int repairs = 0;
        for (int i = 0; i < 4000; i++) if (p.battle.randomPowerUpType() == PowerUp.Type.REPAIR) repairs++;
        check(repairs > 1500, "while systems are offline, aliens drop repairs more often (" + repairs + " in 4000)");
        p.flares.rebootAll();
        finishFlare(p);

        // ----- Auto-repair from the hull upgrades -----
        hull(p, 1);
        check(p.flares.autoRepair() == 0, "hull armor level 1: no auto-repair");
        hull(p, 2);
        check(p.flares.autoRepair() == 1, "hull armor level 2: auto-repair");
        hit(p, SolarFlare.Star.RED_DWARF);
        ticks = 0;
        while (p.flares.offline(ShipParts.ENGINES) && ticks < 60 * SEC) { p.flares.update(); ticks++; }
        check(Math.abs(ticks - 3 * SEC) <= 1, "...a red dwarf's 6 s outage lasts 3 s (" + ticks + " ticks)");
        finishFlare(p);
        hull(p, 3);
        check(p.flares.autoRepair() == 2, "hull MK II: fast auto-repair");
        hit(p, SolarFlare.Star.RED_DWARF);
        ticks = 0;
        while (p.flares.offline(ShipParts.ENGINES) && ticks < 60 * SEC) { p.flares.update(); ticks++; }
        check(Math.abs(ticks - 90) <= 1, "...four times as fast: 1.5 s (" + ticks + " ticks)");
        finishFlare(p);
        check(p.upgrades.describe(Upgrades.HULL, 2).contains("auto-repair"), "the hangar says hull level 2 gives auto-repair (" + p.upgrades.describe(Upgrades.HULL, 2) + ")");
        check(p.upgrades.describe(Upgrades.HULL, 3).contains("auto-repair"), "...and MK II fast auto-repair (" + p.upgrades.describe(Upgrades.HULL, 3) + ")");
        check(!p.upgrades.describe(Upgrades.HULL, 1).contains("auto-repair"), "...but not level 1");
        hull(p, 0);

        // ----- A shield soaks it up; a boost or just being hit dodges it -----
        calm(p);
        p.shieldTimer = 300;
        p.flares.start(SolarFlare.Star.BLUE_GIANT);
        for (int i = 0; i < 400 && !p.flares.flare.struck; i++) p.flares.update();
        check(!p.flares.anyOffline() && p.shieldTimer == 0, "a shield soaks up the flare, and breaks");
        check(p.pickupText.contains("SHIELD"), "...it says so (" + p.pickupText + ")");
        finishFlare(p);
        calm(p);
        p.flares.start(SolarFlare.Star.BLUE_GIANT);
        for (int i = 0; i < 400 && !p.flares.flare.struck; i++) {
            p.damageCooldown = 40;
            p.flares.update();
        }
        check(!p.flares.anyOffline() && p.pickupText.contains("DODGED"), "invulnerable (boost, overdrive, just hit): the flare is dodged");
        finishFlare(p);

        // ----- A new mission starts clean -----
        hit(p, SolarFlare.Star.BLUE_GIANT);
        p.beginMission(Mission.LEVELS[0], 0);
        check(p.flares.flare == null && !p.flares.anyOffline(), "a new mission: no flare, nothing offline");

        // ----- Pictures -----
        GamePanel s = battle(GamePanel.GameMode.LEVEL, GamePanel.Difficulty.HARD);
        for (int i = 0; i < 300; i++) { s.step(); s.lives = 5; s.flares.reset(); }
        s.enemyBullets.clear();
        s.damageCooldown = 0;
        s.player.setBlinking(false);
        s.flares.start(SolarFlare.Star.YELLOW);
        for (int i = 0; i < 100; i++) s.flares.update();
        s.pickupText = "RAPID FIRE!";
        s.pickupTimer = 60;
        ImageIO.write(ResultShots.paint(s), "png", new File(dir, "flare_warning.png"));
        for (int i = 0; i < 70 && !s.flares.flare.struck; i++) s.flares.update();
        ImageIO.write(ResultShots.paint(s), "png", new File(dir, "flare_wave.png"));
        finishFlare(s);
        s.flares.rebootAll();

        calm(s);
        s.flares.start(SolarFlare.Star.BLUE_GIANT);
        for (int i = 0; i < 400 && !s.flares.flare.struck; i++) s.flares.update();
        for (int i = 0; i < 6; i++) s.flares.update();
        ImageIO.write(ResultShots.paint(s), "png", new File(dir, "flare_hit_blue.png"));
        for (int i = 0; i < 200; i++) s.flares.update();
        s.frame = 13;
        BufferedImage img = ResultShots.paint(s);
        ImageIO.write(img, "png", new File(dir, "flare_offline.png"));
        zoom(img, 0, 540, 344, 60, new File(dir, "flare_offline_hud.png"));
        finishFlare(s);
        s.flares.rebootAll();

        hull(s, 2);
        calm(s);
        s.flares.start(SolarFlare.Star.WHITE);
        for (int i = 0; i < 400 && !s.flares.flare.struck; i++) s.flares.update();
        for (int i = 0; i < 60; i++) s.flares.update();
        zoom(ResultShots.paint(s), 0, 540, 344, 60, new File(dir, "flare_auto_hud.png"));
        hull(s, 0);

        GamePanel h = new GamePanel();
        h.gameTimer.stop();
        h.currentState = GamePanel.GameState.INSTRUCTIONS;
        h.helpPage = 4;
        ImageIO.write(ResultShots.paint(h), "png", new File(dir, "help_flares.png"));

        System.out.println(fails == 0 ? "ALL PASSED" : fails + " FAILED");
        System.exit(fails == 0 ? 0 : 1);
    }

    static void zoom(BufferedImage img, int x, int y, int w, int h, File out) throws Exception {
        BufferedImage part = img.getSubimage(x, y, w, h);
        BufferedImage big = new BufferedImage(w * 2, h * 2, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = big.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.drawImage(part, 0, 0, w * 2, h * 2, null);
        g.dispose();
        ImageIO.write(big, "png", out);
    }
}
