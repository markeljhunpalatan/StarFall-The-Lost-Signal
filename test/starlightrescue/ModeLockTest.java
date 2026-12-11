package starlightrescue;

import java.io.File;
import javax.imageio.ImageIO;

/** Modes open at a pilot level. ModeLockTest <dir> */
public class ModeLockTest {
    static int failures = 0;
    static void check(boolean ok, String what) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (!ok) failures++;
    }
    static void shot(GamePanel p, String dir, String name) throws Exception {
        ImageIO.write(ResultShots.paint(p), "png", new File(dir, name + ".png"));
    }
    static void click(GamePanel p, java.awt.Rectangle r) {
        p.mouse.handleClick(r.x + r.width / 2, r.y + r.height / 2);
    }
    static void toModeSelect(GamePanel p) {
        p.currentState = GamePanel.GameState.MODE_SELECT;
        for (int i = 0; i < 5; i++) p.step();
    }

    public static void main(String[] a) throws Exception {
        Shots.requireFolder(a);
        String dir = a[0];
        GamePanel p = new GamePanel();
        p.gameTimer.stop();

        check(p.progression.pilotLevel() == 1, "a new pilot is level 1");
        check(p.progression.modeUnlocked(GamePanel.GameMode.ADVENTURE), "Adventure is open from the start");
        check(!p.progression.modeUnlocked(GamePanel.GameMode.LEVEL), "Level is locked (needs " + GamePanel.GameMode.LEVEL.unlockLevel + ")");
        check(!p.progression.modeUnlocked(GamePanel.GameMode.EXPEDITION), "Expedition is locked (needs " + GamePanel.GameMode.EXPEDITION.unlockLevel + ")");
        check(!p.progression.modeUnlocked(GamePanel.GameMode.HARDCORE), "Hardcore is locked (needs " + GamePanel.GameMode.HARDCORE.unlockLevel + ")");

        toModeSelect(p);
        shot(p, dir, "modes_level1");
        click(p, Layout.EXPEDITION_BUTTON);
        check(p.currentState == GamePanel.GameState.MODE_SELECT, "clicking locked Expedition does nothing");
        check(p.lockedMode == GamePanel.GameMode.EXPEDITION, "...but the card is marked to shake");
        for (int i = 0; i < 3; i++) p.step();
        shot(p, dir, "modes_shake");
        click(p, Layout.LEVEL_BUTTON);
        check(p.currentState == GamePanel.GameState.MODE_SELECT, "clicking locked Level does nothing");
        click(p, Layout.HARDCORE_BUTTON);
        check(p.currentState == GamePanel.GameState.MODE_SELECT, "clicking locked Hardcore does nothing");

        // Level 2 on the Adventure ship: Level mode opens
        p.hangar.addXpSkippingQuests(Upgrades.LEVEL_XP[1]);
        check(p.progression.pilotLevel() == 2, "Adventure ship reaches level 2");
        check(p.progression.modeUnlocked(GamePanel.GameMode.LEVEL), "Level mode is now open");
        check(!p.progression.modeUnlocked(GamePanel.GameMode.EXPEDITION), "Expedition still locked");
        click(p, Layout.LEVEL_BUTTON);
        check(p.currentState == GamePanel.GameState.DIFFICULTY_SELECT, "Level opens the difficulty screen");

        // Reaching level 3 the normal way announces Expedition
        p.hangar.addXp(Upgrades.LEVEL_XP[2] - p.hangar.getXp());
        Quest q = p.hangar.currentQuest();
        p.hangar.questEvent(q.goal, q.target);
        check(p.progression.checkLevelUp(), "levels up to 3");
        check("EXPEDITION MODE UNLOCKED".equals(p.bannerSubtitle), "banner: " + p.bannerSubtitle);
        toModeSelect(p);
        shot(p, dir, "modes_level3");
        click(p, Layout.EXPEDITION_BUTTON);
        check(p.currentState != GamePanel.GameState.MODE_SELECT, "Expedition starts (" + p.currentState + ")");

        // Another ship's level counts too: a Level ship at 5 opens Hardcore
        GamePanel p2 = new GamePanel();
        p2.gameTimer.stop();
        p2.levelProfiles.get(GamePanel.Difficulty.EASY).addXpSkippingQuests(Upgrades.LEVEL_XP[4]);
        check(p2.progression.pilotLevel() == 5, "a Level ship at 5 makes the pilot level 5");
        check(p2.progression.modeUnlocked(GamePanel.GameMode.HARDCORE), "Hardcore opens");
        toModeSelect(p2);
        shot(p2, dir, "modes_all");
        click(p2, Layout.HARDCORE_BUTTON);
        check(p2.currentState != GamePanel.GameState.MODE_SELECT, "Hardcore starts (" + p2.currentState + ")");

        System.out.println(failures == 0 ? "ALL PASSED" : failures + " FAILED");
        System.exit(0);
    }
}
