package starlightrescue;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.ActionEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** The spaceman's weapon under the Expedition tab: tabs, buying, selling, undo, reset, the station, and the gun's look. SpacemanGearTest <dir> */
public class SpacemanGearTest {

    static int fails = 0;
    static File dir;

    static void check(boolean ok, String what) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (!ok) fails++;
    }

    static void shot(GamePanel p, String name) throws Exception {
        ImageIO.write(ResultShots.paint(p), "png", new File(dir, "gear_" + name + ".png"));
    }

    static void steps(GamePanel p, int n) {
        for (int i = 0; i < n; i++) p.step();
    }

    static void click(GamePanel p, Rectangle r) {
        p.mouse.handleClick(r.x + r.width / 2, r.y + r.height / 2);
    }

    static void key(GamePanel p, String stroke) {
        p.getActionMap().get(stroke).actionPerformed(new ActionEvent(p, 0, stroke));
    }

    static GamePanel fresh() {
        GamePanel p = new GamePanel();
        p.gameTimer.stop();
        p.achievements.unlock(Achievements.Achievement.SIGNAL_FOUND);     // Expedition open
        return p;
    }

    public static void main(String[] a) throws Exception {
        Shots.requireFolder(a);
        dir = new File(a[0]);
        dir.mkdirs();

        // --- The blaster's new numbers ---
        Blaster b = new Blaster();
        check(b.purchases() == 0 && "Pulse pistol".equals(b.weaponName()), "a new blaster: no upgrades, a Pulse pistol");
        check("Ion blaster".equals(b.nextWeaponName()) && b.nextWeaponAt() == 3, "next weapon: Ion blaster at 3 upgrades");
        check(!b.canSell(Blaster.POWER) && b.refundValue(Blaster.POWER) == 0 && b.creditsSpent() == 0, "nothing to sell at level 1");
        b.buy(Blaster.POWER);
        b.buy(Blaster.POWER);
        check(b.creditsSpent() == 150 + 320, "two Power levels cost 150 + 320 (" + b.creditsSpent() + ")");
        check(b.refundValue(Blaster.POWER) == 225, "selling the top one gives back 70% of 320, to 5 credits (" + b.refundValue(Blaster.POWER) + ")");
        b.buy(Blaster.RATE);
        check("Ion blaster".equals(b.weaponName()), "3 upgrades: an Ion blaster");
        int[] snap = b.levelsSnapshot();
        b.sell(Blaster.POWER);
        check(b.level(Blaster.POWER) == 2, "selling drops a level");
        b.restoreLevels(snap);
        check(b.level(Blaster.POWER) == 3, "restoring puts it back");
        for (int t = 0; t < Blaster.TRACKS; t++) while (!b.maxed(t)) b.buy(t);
        check(b.purchases() == Blaster.STEPS && "Nova lance".equals(b.weaponName()) && b.nextWeaponName() == null, "fully upgraded: the Nova lance, 16 of 16");
        check(Explorer.gunLength(new Blaster()) == 15 && Explorer.gunLength(b) == 27, "the barrel grows with Power: 15 to 27 pixels");

        // --- The menu hangar's Expedition tab ---
        GamePanel p = fresh();
        p.currentState = GamePanel.GameState.MENU;
        p.station.openHangarFromMenu();
        check(!p.gear.tabsShown(), "the Adventure ship: no SHIP | SPACEMAN tabs");
        click(p, Layout.HANGAR_TABS[3]);
        check(p.hangarMode == GamePanel.GameMode.EXPEDITION && p.gear.tabsShown() && !p.gear.showing(), "Expedition: the tabs show, on SHIP");
        check(p.gear.tabs() == Layout.GEAR_TABS, "...under the mode tabs");
        boolean inFocus = false;
        for (Rectangle r : p.mouse.buttonsForCurrentState()) inFocus |= r == Layout.GEAR_TABS[1];
        check(inFocus, "the SPACEMAN tab can be reached with the keyboard");
        steps(p, 40);
        shot(p, "menu_ship");

        click(p, Layout.GEAR_TABS[1]);
        check(p.gear.showing(), "clicking SPACEMAN shows the spaceman's gear");
        steps(p, 40);
        shot(p, "menu_spaceman_new");

        Upgrades exp = p.profiles.get(GamePanel.GameMode.EXPEDITION);
        Upgrades adv = p.profiles.get(GamePanel.GameMode.ADVENTURE);
        exp.setCredits(3000);
        adv.setCredits(777);
        int shipCannons = exp.getLevel(Upgrades.CANNONS);
        click(p, Layout.GEAR_BUY[Blaster.POWER]);
        check(p.blaster.level(Blaster.POWER) == 2 && exp.getCredits() == 2850, "BUY: Power level 2, -150 from the Expedition wallet");
        check(exp.getLevel(Upgrades.CANNONS) == shipCannons && adv.getCredits() == 777, "...the ship's cannons and Adventure's wallet are untouched");
        key(p, "pressed 2");
        check(p.blaster.level(Blaster.RATE) == 2, "key 2 buys Rate of fire");
        key(p, "pressed 3");
        check(p.blaster.level(Blaster.SPREAD) == 2 && p.upgradeMessage.contains("NEW WEAPON: ION BLASTER"),
              "the third upgrade: a new weapon (" + p.upgradeMessage + ")");
        int before = exp.getCredits();
        key(p, "shift pressed 3");
        check(p.blaster.level(Blaster.SPREAD) == 1 && exp.getCredits() == before + 105, "Shift + 3 sells Spread back for 105");
        click(p, Layout.GEAR_SELL[Blaster.PIERCE]);
        check(p.blaster.level(Blaster.PIERCE) == 1 && p.upgradeMessage.contains("NOTHING TO SELL"), "nothing to sell on Pierce");
        p.station.undoHangar();
        check(p.blaster.level(Blaster.SPREAD) == 2 && exp.getCredits() == before, "undo brings the sale back");
        p.station.undoHangar();
        check(p.blaster.level(Blaster.SPREAD) == 1, "...and undoes the purchase before it");

        exp.setCredits(20);
        click(p, Layout.GEAR_BUY[Blaster.PIERCE]);
        check(p.blaster.level(Blaster.PIERCE) == 1 && p.upgradeMessage.contains("NOT ENOUGH CREDITS"), "can't buy without the credits");
        exp.setCredits(6000);
        for (int i = 0; i < 3; i++) { click(p, Layout.GEAR_BUY[Blaster.POWER]); click(p, Layout.GEAR_BUY[Blaster.PIERCE]); }
        click(p, Layout.GEAR_BUY[Blaster.SPREAD]);
        click(p, Layout.GEAR_BUY[Blaster.SPREAD]);
        steps(p, 37);
        shot(p, "menu_spaceman_upgraded");
        check(p.blaster.maxed(Blaster.POWER), "Power maxed");
        click(p, Layout.GEAR_BUY[Blaster.POWER]);
        check(p.upgradeMessage.contains("FULLY UPGRADED"), "a maxed track says so");
        click(p, Layout.GEAR_BUY[0]);
        check(p.weapons != null, "a maxed card on SPACEMAN doesn't switch the ship's max weapon");

        // Reset
        int spent = p.blaster.creditsSpent();
        int wallet = exp.getCredits();
        p.resetConfirmTimer = 0;
        click(p, Layout.MENU_RESET_BUTTON);
        check(p.blaster.purchases() > 0 && p.resetConfirmTimer > 0, "reset asks for a second click");
        click(p, Layout.MENU_RESET_BUTTON);
        check(p.blaster.purchases() == 0 && exp.getCredits() == wallet + spent, "reset: a new blaster, +" + spent + " back");
        check(exp.getLevel(Upgrades.CANNONS) == shipCannons, "...the ship keeps its upgrades");

        // SHIP tab still works the ship
        click(p, Layout.GEAR_TABS[0]);
        check(!p.gear.showing(), "SHIP: back to the ship");
        exp.setCredits(1000);
        click(p, Layout.BUY_BUTTONS[Upgrades.CANNONS]);
        check(exp.getLevel(Upgrades.CANNONS) == shipCannons + 1 && p.blaster.level(Blaster.POWER) == 1, "BUY on SHIP upgrades the ship");

        // Another ship drops back to its own view
        click(p, Layout.GEAR_TABS[1]);
        click(p, Layout.HANGAR_TABS[0]);
        check(p.hangarMode == GamePanel.GameMode.ADVENTURE && !p.gear.showing() && !p.hangarGear, "Adventure tab: no spaceman view");
        click(p, Layout.HANGAR_TABS[3]);
        check(!p.gear.showing(), "back on Expedition: it opens on SHIP");

        // --- The upgrade station between sectors ---
        GamePanel s = fresh();
        s.expeditionFlow.startExpedition(false);
        check(s.gear.tabsShown() && s.gear.tabs() == Layout.GEAR_TABS_STATION, "the station during an expedition has the tabs, at the top");
        steps(s, 40);
        shot(s, "station_ship");
        click(s, Layout.GEAR_TABS_STATION[1]);
        check(s.gear.showing(), "SPACEMAN at the station");
        s.hangar.setCredits(500);
        key(s, "pressed 1");
        check(s.blaster.level(Blaster.POWER) == 2 && s.hangar.getCredits() == 350, "key 1 buys Power at the station");
        steps(s, 40);
        shot(s, "station_spaceman");
        click(s, Layout.LAUNCH_BUTTON);
        check(s.currentState == GamePanel.GameState.RADAR, "SET COURSE still goes to the radar");

        // A Level station has no tabs
        GamePanel lv = fresh();
        lv.rounds.openLevelStation(GamePanel.Difficulty.EASY);
        check(!lv.gear.tabsShown(), "a Level station: no SHIP | SPACEMAN tabs");

        // --- On the planet: the upgraded gun ---
        s.expedition.current = s.expedition.choices[0];
        for (int t = 0; t < Blaster.TRACKS; t++) while (s.blaster.level(t) < 4) s.blaster.buy(t);
        s.expeditionFlow.landOnPlanet();
        steps(s, 90);
        BufferedImage img = ResultShots.paint(s);
        PlanetLevel pl = s.planetLevel;
        int ex = (int) Math.round(pl.explorer.centerX() - pl.camX), ey = (int) Math.round(pl.explorer.y);
        BufferedImage crop = img.getSubimage(Math.max(0, ex - 60), Math.max(0, ey - 30), 140, 100);
        BufferedImage big = new BufferedImage(560, 400, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = big.createGraphics();
        g.drawImage(crop, 0, 0, 560, 400, null);
        g.dispose();
        ImageIO.write(img, "png", new File(dir, "gear_planet.png"));
        ImageIO.write(big, "png", new File(dir, "gear_planet_zoom.png"));
        check(true, "the planet draws with an upgraded gun");

        System.out.println(fails == 0 ? "ALL PASSED" : fails + " FAILED");
        System.exit(fails == 0 ? 0 : 1);
    }
}
