package starlightrescue;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Properties;
import javax.imageio.ImageIO;

/** The Expedition's own ship: its wallet, saving, the station between sectors, the lobby, hangar and Quests tabs. ExpeditionShipTest <dir> */
public class ExpeditionShipTest {

    static int fails = 0;
    static File dir;

    static void check(boolean ok, String what) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (!ok) fails++;
    }

    static void shot(GamePanel p, String name) throws Exception {
        BufferedImage img = ResultShots.paint(p);
        ImageIO.write(img, "png", new File(dir, "ship_" + name + ".png"));
    }

    static void steps(GamePanel p, int n) {
        for (int i = 0; i < n; i++) p.step();
    }

    static void click(GamePanel p, Rectangle r) {
        p.mouse.handleClick(r.x + r.width / 2, r.y + r.height / 2);
    }

    static GamePanel fresh() {
        GamePanel p = new GamePanel();
        p.gameTimer.stop();
        return p;
    }

    public static void main(String[] a) throws Exception {
        Shots.requireFolder(a);
        dir = new File(a[0]);
        dir.mkdirs();

        // --- Its own profile ---
        GamePanel p = fresh();
        Upgrades exp = p.profiles.get(GamePanel.GameMode.EXPEDITION);
        Upgrades adv = p.profiles.get(GamePanel.GameMode.ADVENTURE);
        check(exp != null && exp != adv, "Expedition has its own ship, apart from Adventure's");
        check(p.profileFor(GamePanel.GameMode.EXPEDITION, GamePanel.Difficulty.EASY) == exp, "profileFor(EXPEDITION) is that ship");
        boolean fitted = true;
        for (int t = 0; t < Upgrades.TRACKS; t++) {
            int want = (t < Expedition.SHIP_LOADOUT.length) ? Expedition.SHIP_LOADOUT[t] : 0;    // Targeting and Tractor Beam start at 0
            fitted &= exp.getLevel(t) == want && exp.getBaseLevel(t) == want;
        }
        check(fitted, "it starts fitted out: 2, 2, 2, 1");
        check(exp.getCredits() == 0 && exp.playerLevel() == 1, "an empty wallet and level 1 to start");

        // --- A run uses it ---
        adv.setCredits(500);
        p.expeditionFlow.startExpedition(false);
        check(p.hangarMode == GamePanel.GameMode.EXPEDITION && p.hangar == exp, "an expedition flies it");
        check(p.currentState == GamePanel.GameState.UPGRADE && !p.hangarFromMenu, "the upgrade station opens before the first sector");
        check(p.upgradeOnFinish != null, "...and SET COURSE has somewhere to go");
        steps(p, 60);
        shot(p, "station_start");

        exp.setCredits(400);
        int cannons = exp.getLevel(Upgrades.CANNONS);
        p.station.buyUpgrade(Upgrades.CANNONS);
        check(exp.getLevel(Upgrades.CANNONS) == cannons + 1, "buying at the station upgrades the Expedition ship");
        check(exp.getCredits() < 400 && adv.getCredits() == 500, "...from the Expedition wallet; Adventure's is untouched");
        p.station.sellUpgrade(Upgrades.CANNONS);
        check(exp.getLevel(Upgrades.CANNONS) == cannons, "an upgrade bought can be sold back");
        p.station.sellUpgrade(Upgrades.CANNONS);
        check(exp.getLevel(Upgrades.CANNONS) == cannons, "the starting cannons can't be sold");

        click(p, Layout.LAUNCH_BUTTON);
        check(p.currentState == GamePanel.GameState.RADAR && p.expedition.round == 1, "SET COURSE: the radar, sector 1");

        // Credits from planets go to its wallet
        int before = exp.getCredits();
        p.expeditionFlow.planetHost.addCredits(75, 0, 0);
        check(exp.getCredits() == before + 75 && adv.getCredits() == 500, "planet credits go to the Expedition wallet");

        // XP goes to its own level bar
        int xp = exp.getXp();
        p.progression.gainXp(40);
        check(exp.getXp() == xp + 40, "XP fills the Expedition ship's own level bar");

        // --- Between sectors ---
        p.expedition.current = p.expedition.choices[0];
        p.expeditionFlow.startScan();
        steps(p, ExpeditionScreens.SCAN_TICKS + 5);
        if (!p.expedition.current.herShip) {
            click(p, Layout.SCAN_LEAVE);
            check(p.currentState == GamePanel.GameState.UPGRADE, "LEAVE: the upgrade station between sectors");
            steps(p, 60);
            shot(p, "station_sector");
            click(p, Layout.LAUNCH_BUTTON);
            check(p.currentState == GamePanel.GameState.RADAR && p.expedition.round == 2, "SET COURSE: sector 2");
        }

        // Taking off with no planet (a skip) still stops at the station
        p.planetLevel = null;
        p.expeditionFlow.takeOff();
        check(p.currentState == GamePanel.GameState.UPGRADE, "taking off: the upgrade station");
        p.station.finishUpgradeStation();
        check(p.currentState == GamePanel.GameState.RADAR, "...then the radar");

        // --- Saved like the others ---
        exp.setCredits(1234);
        exp.buy(Upgrades.AMMO);
        int ammo = exp.getLevel(Upgrades.AMMO);
        Properties data = new Properties();
        for (GamePanel.GameMode mode : GamePanel.SHIP_MODES) {
            p.profiles.get(mode).save(data, GamePanel.profilePrefix(mode));
        }
        check(String.valueOf(exp.getCredits()).equals(data.getProperty("expedition.wallet")),
              "it is saved under \"expedition.\" (wallet " + data.getProperty("expedition.wallet") + ")");
        GamePanel q = fresh();
        for (GamePanel.GameMode mode : GamePanel.SHIP_MODES) {
            q.profiles.get(mode).load(data, GamePanel.profilePrefix(mode));
        }
        Upgrades back = q.profiles.get(GamePanel.GameMode.EXPEDITION);
        check(back.getCredits() == exp.getCredits() && back.getLevel(Upgrades.AMMO) == ammo, "...and loads back the same");
        check(back.getBaseLevel(Upgrades.ENGINES) == 2, "...still fitted out underneath (base kept)");

        // An old save with no Expedition keys keeps the fitted-out ship
        GamePanel o = fresh();
        o.profiles.get(GamePanel.GameMode.EXPEDITION).load(new Properties(), "expedition.");
        check(o.profiles.get(GamePanel.GameMode.EXPEDITION).getLevel(Upgrades.ENGINES) == 2, "an old save without it: a new fitted-out ship");

        // Resetting the save makes it new again
        o.profiles.get(GamePanel.GameMode.EXPEDITION).setCredits(900);
        o.profiles.get(GamePanel.GameMode.EXPEDITION).reset();
        check(o.profiles.get(GamePanel.GameMode.EXPEDITION).getCredits() == 0
              && o.profiles.get(GamePanel.GameMode.EXPEDITION).getLevel(Upgrades.HULL) == 1, "a reset: back to the fitted-out ship");

        // --- Its pilot level counts ---
        GamePanel l = fresh();
        for (int i = 0; i < 4; i++) {
            l.profiles.get(GamePanel.GameMode.EXPEDITION).addXp(100000);
        }
        l.hangar = l.profiles.get(GamePanel.GameMode.EXPEDITION);
        l.profiles.get(GamePanel.GameMode.EXPEDITION).tryLevelUp();
        check(l.progression.pilotLevel() == l.profiles.get(GamePanel.GameMode.EXPEDITION).playerLevel(),
              "the pilot level counts the Expedition ship (" + l.progression.pilotLevel() + ")");

        // --- Locked until Expedition opens ---
        GamePanel k = fresh();
        k.currentState = GamePanel.GameState.MENU;
        check(!k.progression.modeUnlocked(GamePanel.GameMode.EXPEDITION), "a new pilot: Expedition is locked");
        check(!k.progression.shipOpen(GamePanel.GameMode.EXPEDITION), "...and so is its ship");
        check(k.progression.shipOpen(GamePanel.GameMode.HARDCORE) && k.progression.shipOpen(GamePanel.GameMode.LEVEL), "the other ships stay open");
        k.station.cycleLobbyShip(-1);
        check(k.hangarMode == GamePanel.GameMode.LEVEL && k.hangarDifficulty == GamePanel.Difficulty.HARD,
              "lobby: left of Adventure skips the Expedition ship to the Hard level");
        k.station.cycleLobbyShip(1);
        check(k.hangarMode == GamePanel.GameMode.ADVENTURE, "lobby: right of the Hard level skips it back to Adventure");
        boolean skipped = true;
        for (int i = 0; i < 12; i++) { k.station.cycleLobbyShip(1); skipped &= k.hangarMode != GamePanel.GameMode.EXPEDITION; }
        for (int i = 0; i < 12; i++) { k.station.cycleLobbyShip(-1); skipped &= k.hangarMode != GamePanel.GameMode.EXPEDITION; }
        check(skipped, "lobby: the arrows never land on it");
        steps(k, 60);
        shot(k, "lobby_locked");
        k.station.setHangarShip(GamePanel.GameMode.ADVENTURE, GamePanel.Difficulty.EASY);
        k.station.openHangarFromMenu();
        click(k, Layout.HANGAR_TABS[3]);
        check(k.hangarMode == GamePanel.GameMode.ADVENTURE, "hangar: the locked Expedition tab doesn't open its ship");
        check(k.upgradeMessage.contains("PILOT LEVEL 3") && k.upgradeMessage.contains("ADVENTURE"),
              "hangar: it says when it opens (" + k.upgradeMessage + ")");
        steps(k, 30);
        shot(k, "hangar_locked");
        k.station.finishUpgradeStation();
        k.progression.openProgress(GamePanel.GameState.MENU);
        click(k, Layout.PROGRESS_SHIP_TABS[5]);
        check(k.progressShip == 0, "Quests: the locked tab can't be picked");
        k.progressShip = 4;
        k.progression.stepProgressShip(1);
        check(k.progressShip == 0, "Quests: the arrow keys step over it");
        k.progression.stepProgressShip(-1);
        check(k.progressShip == 4, "...both ways");
        steps(k, 30);
        shot(k, "progress_locked");

        // Pilot level 3 opens it
        GamePanel lv = fresh();
        Upgrades easy = lv.levelProfiles.get(GamePanel.Difficulty.EASY);
        java.lang.reflect.Field f = Upgrades.class.getDeclaredField("playerLevel");
        f.setAccessible(true);
        f.setInt(easy, 3);
        check(lv.progression.shipOpen(GamePanel.GameMode.EXPEDITION), "pilot level 3 on any ship opens it");

        // A reset of all progress puts the lobby back on Adventure if the Expedition ship was on show
        GamePanel rs = fresh();
        rs.achievements.unlock(Achievements.Achievement.SIGNAL_FOUND);
        rs.station.setHangarShip(GamePanel.GameMode.EXPEDITION, GamePanel.Difficulty.EASY);
        rs.saves.resetSaveData();
        check(rs.hangarMode == GamePanel.GameMode.ADVENTURE, "reset all progress: back to the Adventure ship");

        // --- The lobby: six ships (Expedition open: Adventure finished) ---
        GamePanel m = fresh();
        m.achievements.unlock(Achievements.Achievement.SIGNAL_FOUND);
        m.currentState = GamePanel.GameState.MENU;
        check(m.progression.shipOpen(GamePanel.GameMode.EXPEDITION), "finishing Adventure opens the Expedition ship");
        check(GamePanel.SHIP_COUNT == 6, "six ships in all");
        m.station.cycleLobbyShip(-1);
        check(m.hangarMode == GamePanel.GameMode.EXPEDITION && "Expedition".equals(m.shipName()), "left of Adventure: the Expedition ship");
        steps(m, 60);
        shot(m, "lobby");
        m.station.cycleLobbyShip(1);
        check(m.hangarMode == GamePanel.GameMode.ADVENTURE, "right of it: back to Adventure");
        m.station.setHangarShip(GamePanel.GameMode.LEVEL, GamePanel.Difficulty.HARD);
        m.station.cycleLobbyShip(1);
        check(m.hangarMode == GamePanel.GameMode.EXPEDITION, "right of the Hard level: the Expedition ship");
        boolean round = true;
        GamePanel.GameMode start = m.hangarMode;
        for (int i = 0; i < 6; i++) m.station.cycleLobbyShip(1);
        round &= m.hangarMode == start;
        check(round, "six steps go all the way round");
        for (int i = 0; i < 6; i++) {
            check(GamePanel.shipIndex(GamePanel.shipModeAt(i), GamePanel.shipDifficultyAt(i, GamePanel.Difficulty.EASY)) == i,
                  "ship " + i + " (" + Progression.progressShipName(i) + ") maps both ways");
        }

        // --- The menu hangar: an Expedition tab ---
        m.currentState = GamePanel.GameState.MENU;
        m.station.setHangarShip(GamePanel.GameMode.ADVENTURE, GamePanel.Difficulty.EASY);
        m.station.openHangarFromMenu();
        check(Layout.HANGAR_TABS.length == 4 && Layout.HANGAR_TAB_MODES[3] == GamePanel.GameMode.EXPEDITION, "four hangar tabs, Expedition last");
        for (int i = 0; i < Layout.HANGAR_TABS.length; i++) {
            Rectangle r = Layout.HANGAR_TABS[i];
            check(r.x >= 16 && r.x + r.width <= 334, "tab " + i + " fits the left panel");
            if (i > 0) check(r.x > Layout.HANGAR_TABS[i - 1].x + Layout.HANGAR_TABS[i - 1].width, "tab " + i + " doesn't overlap the one before");
        }
        click(m, Layout.HANGAR_TABS[3]);
        check(m.hangarMode == GamePanel.GameMode.EXPEDITION && m.hangar == m.profiles.get(GamePanel.GameMode.EXPEDITION), "clicking it shows the Expedition ship");
        check(m.station.canResetShip(), "the Expedition ship can be reset from the menu hangar");
        boolean inFocus = false;
        for (Rectangle r : m.mouse.buttonsForCurrentState()) inFocus |= r == Layout.HANGAR_TABS[3];
        check(inFocus, "the Expedition tab can be reached with the keyboard");
        steps(m, 60);
        shot(m, "hangar_expedition");

        m.hangar.setCredits(1000);
        m.station.buyUpgrade(Upgrades.ENGINES);
        m.resetConfirmTimer = 0;
        m.station.resetAdventureUpgrades();
        m.station.resetAdventureUpgrades();
        check(m.hangar.getLevel(Upgrades.ENGINES) == 2 && m.hangar.getCredits() == 1000, "reset: back to the fitted-out ship, full refund");

        click(m, Layout.HANGAR_TABS[2]);
        check(m.hangarMode == GamePanel.GameMode.LEVEL, "the Level tab still works");
        steps(m, 30);
        shot(m, "hangar_level");
        click(m, Layout.HANGAR_TABS[0]);
        check(m.hangarMode == GamePanel.GameMode.ADVENTURE, "and the Adventure tab");

        // --- The Quests screen: a sixth tab ---
        GamePanel g = fresh();
        g.achievements.unlock(Achievements.Achievement.SIGNAL_FOUND);
        g.station.setHangarShip(GamePanel.GameMode.EXPEDITION, GamePanel.Difficulty.EASY);
        g.progression.openProgress(GamePanel.GameState.MENU);
        check(g.progressShip == 5 && g.progression.progressProfile() == g.profiles.get(GamePanel.GameMode.EXPEDITION),
              "Quests opens on the Expedition ship");
        check(Layout.PROGRESS_SHIP_TABS.length == 6, "six Quests tabs");
        Rectangle last = Layout.PROGRESS_SHIP_TABS[5];
        check(last.x + last.width <= 800 - 40, "the last tab is on screen");
        steps(g, 30);
        shot(g, "progress");
        click(g, Layout.PROGRESS_SHIP_TABS[2]);
        check(g.progressShip == 2 && g.progression.progressProfile() == g.levelProfiles.get(GamePanel.Difficulty.EASY), "clicking a tab shows that ship");

        System.out.println(fails == 0 ? "ALL PASSED" : fails + " FAILED");
        System.exit(fails == 0 ? 0 : 1);
    }
}
