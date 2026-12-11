package starlightrescue;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.File;
import java.lang.reflect.Field;
import java.util.Properties;
import javax.imageio.ImageIO;
import javax.swing.JComponent;
import javax.swing.KeyStroke;

/** Changeable keys, and the lonely ending's way into Expedition. ControlsTest <dir> */
public class ControlsTest {
    static int failures = 0;
    static String dir;
    static void check(boolean ok, String what) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (!ok) failures++;
    }
    static void shot(GamePanel p, String name) throws Exception {
        ImageIO.write(ResultShots.paint(p), "png", new File(dir, name + ".png"));
    }
    /** Presses (or releases) a key the way Swing would: through the panel's key map. */
    static boolean key(GamePanel p, int code, int mods, boolean release) {
        Object name = p.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(KeyStroke.getKeyStroke(code, mods, release));
        if (name == null) return false;
        p.getActionMap().get(name).actionPerformed(null);
        return true;
    }
    static void press(GamePanel p, int code) { key(p, code, 0, false); }
    static void release(GamePanel p, int code) { key(p, code, 0, true); }
    static boolean movingUp(Player pl) throws Exception {
        Field f = Player.class.getDeclaredField("movingUp");
        f.setAccessible(true);
        return f.getBoolean(pl);
    }
    static void click(GamePanel p, java.awt.Rectangle r) { p.mouse.handleClick(r.x + r.width / 2, r.y + r.height / 2); }
    static void steps(GamePanel p, int n) { for (int i = 0; i < n; i++) p.step(); }

    public static void main(String[] a) throws Exception {
        Shots.requireFolder(a);
        dir = a[0];
        GamePanel p = new GamePanel();
        p.gameTimer.stop();
        Controls c = p.controls;

        System.out.println("--- defaults");
        check(c.isDefault(), "a new game has the usual keys");
        check(c.keysText(Controls.Action.UP).equals("W / Up"), "up: " + c.keysText(Controls.Action.UP));
        p.startGame(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.HARD);
        p.skipTitleCard();
        steps(p, 80);
        check(p.currentState == GamePanel.GameState.PLAYING, "in battle");
        press(p, KeyEvent.VK_SPACE);
        check(p.shooting, "Space shoots");
        release(p, KeyEvent.VK_SPACE);
        check(!p.shooting, "letting go stops");
        key(p, KeyEvent.VK_W, InputEvent.SHIFT_DOWN_MASK, false);
        check(movingUp(p.player), "W with Shift held still moves (boosting doesn't break moving)");
        key(p, KeyEvent.VK_W, InputEvent.SHIFT_DOWN_MASK, true);
        check(!movingUp(p.player), "and stops");

        System.out.println("--- the Controls screen");
        p.returnToMenu();
        p.currentState = GamePanel.GameState.SETTINGS;
        steps(p, 5);
        click(p, Layout.CHANGE_CONTROLS_BUTTON);
        check(p.currentState == GamePanel.GameState.CONTROLS, "Settings > CHANGE CONTROLS opens it");
        click(p, Layout.CONTROLS_CELLS[Controls.Action.FIRE.ordinal()][0]);
        check(p.rebindAction == Controls.Action.FIRE, "clicking Shoot's key waits for a new one");
        steps(p, 4);
        shot(p, "controls_waiting");
        p.keyboard.captureKey(KeyEvent.VK_F);
        check(c.key(Controls.Action.FIRE, 0) == KeyEvent.VK_F, "Shoot is now F: " + p.controlsMessage);
        check(p.rebindAction == null, "done waiting");

        // A key another action has: they swap
        p.keyboard.startRebind(Controls.Action.NOVA, 0);
        p.keyboard.captureKey(KeyEvent.VK_F);
        check(c.key(Controls.Action.NOVA, 0) == KeyEvent.VK_F && c.key(Controls.Action.FIRE, 0) == KeyEvent.VK_Q,
              "F given to Nova: Shoot gets Q in swap (" + p.controlsMessage + ")");
        p.keyboard.startRebind(Controls.Action.FIRE, 0);
        p.keyboard.captureKey(KeyEvent.VK_J);
        p.keyboard.startRebind(Controls.Action.NOVA, 0);
        p.keyboard.captureKey(KeyEvent.VK_Q);
        check(c.key(Controls.Action.FIRE, 0) == KeyEvent.VK_J && c.key(Controls.Action.NOVA, 0) == KeyEvent.VK_Q,
              "Shoot J, Nova back on Q");

        // Fixed keys can't be taken, and an action keeps at least one key
        p.keyboard.startRebind(Controls.Action.PAUSE, 0);
        p.keyboard.captureKey(KeyEvent.VK_ENTER);
        check(c.key(Controls.Action.PAUSE, 0) == KeyEvent.VK_P && !p.controlsMessageGood, "Enter is kept for menus: " + p.controlsMessage);
        p.keyboard.startRebind(Controls.Action.FIRE, 0);
        p.keyboard.captureKey(KeyEvent.VK_BACK_SPACE);
        check(c.key(Controls.Action.FIRE, 0) == KeyEvent.VK_J, "Shoot's only key can't be cleared: " + p.controlsMessage);
        p.keyboard.startRebind(Controls.Action.UP, 1);
        p.keyboard.captureKey(KeyEvent.VK_BACK_SPACE);
        check(c.keysText(Controls.Action.UP).equals("W"), "Up's alternate cleared: " + c.keysText(Controls.Action.UP));
        p.keyboard.startRebind(Controls.Action.BOOST, 0);
        p.keyboard.captureKey(KeyEvent.VK_CONTROL);
        check(c.key(Controls.Action.BOOST, 0) == KeyEvent.VK_CONTROL, "Boost is now Ctrl");
        p.keyboard.startRebind(Controls.Action.RELOAD, 0);
        p.keyboard.captureKey(KeyEvent.VK_ESCAPE);
        check(c.key(Controls.Action.RELOAD, 0) == KeyEvent.VK_R, "Esc cancels: " + p.controlsMessage);
        p.keyboard.startRebind(Controls.Action.MUTE, 1);
        steps(p, 3);
        shot(p, "controls_changed");
        p.navigation.handleEscape();
        check(p.rebindAction == null && p.currentState == GamePanel.GameState.CONTROLS, "Esc while waiting just stops waiting");
        p.navigation.handleEscape();
        check(p.currentState == GamePanel.GameState.SETTINGS, "Esc again: back to Settings");
        steps(p, 3);
        shot(p, "settings_your_keys");
        p.currentState = GamePanel.GameState.INSTRUCTIONS;
        p.helpPage = 0;
        steps(p, 3);
        shot(p, "help_your_keys");

        System.out.println("--- the new keys in play");
        p.startGame(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.HARD);
        p.skipTitleCard();
        steps(p, 80);
        check(p.currentState == GamePanel.GameState.PLAYING, "in battle again");
        press(p, KeyEvent.VK_SPACE);
        check(!p.shooting, "Space no longer shoots");
        press(p, KeyEvent.VK_J);
        check(p.shooting, "J shoots");
        release(p, KeyEvent.VK_J);
        check(!p.shooting, "letting go of J stops");
        key(p, KeyEvent.VK_W, InputEvent.CTRL_DOWN_MASK, false);
        check(movingUp(p.player), "W with Ctrl (the boost key) held still moves");
        key(p, KeyEvent.VK_W, 0, true);
        press(p, KeyEvent.VK_UP);
        check(!movingUp(p.player), "the Up arrow no longer flies up (its key was cleared)");
        press(p, KeyEvent.VK_P);
        check(p.currentState == GamePanel.GameState.PAUSED, "P pauses");
        press(p, KeyEvent.VK_P);
        check(p.currentState == GamePanel.GameState.PLAYING, "P resumes");

        // SPACE still skips story pages; the arrows still work in menus
        p.startGame(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.HARD);
        check(p.currentState == GamePanel.GameState.TITLE_CARD, "title card");
        press(p, KeyEvent.VK_SPACE);
        steps(p, 80);
        check(p.currentState == GamePanel.GameState.PLAYING, "Space still skips it");
        p.returnToMenu();
        p.currentState = GamePanel.GameState.INSTRUCTIONS;
        p.helpPage = 2;
        press(p, KeyEvent.VK_LEFT);
        check(p.helpPage == 1, "Left arrow turns one help page (not two)");
        press(p, KeyEvent.VK_UP);
        p.currentState = GamePanel.GameState.RADAR;
        p.expeditionFlow.startExpedition(false);
        p.station.finishUpgradeStation();
        int sel = p.expedition.selected;
        press(p, KeyEvent.VK_DOWN);
        check(p.expedition.selected == (sel + 1) % Expedition.CHOICES, "Down arrow picks the next radar planet");
        press(p, KeyEvent.VK_UP);
        check(p.expedition.selected == sel, "Up arrow picks it back, though Up isn't a flying key now");

        System.out.println("--- saving");
        Properties props = new Properties();
        c.save(props);
        Controls loaded = new Controls();
        loaded.load(props);
        boolean same = true;
        for (Controls.Action act : Controls.Action.values())
            for (int s = 0; s < Controls.SLOTS; s++) same &= loaded.key(act, s) == c.key(act, s);
        check(same, "the keys save and load");
        props.setProperty("keys.fire", KeyEvent.VK_W + ",0");
        Controls broken = new Controls();
        broken.load(props);
        check(broken.isDefault(), "a save with a key used twice goes back to the defaults");
        Controls none = new Controls();
        none.load(new Properties());
        check(none.isDefault(), "an old save without keys: the defaults");

        p.currentState = GamePanel.GameState.CONTROLS;
        click(p, Layout.CONTROLS_RESET);
        check(c.isDefault(), "RESET TO DEFAULT");
        press(p, KeyEvent.VK_UP);

        System.out.println("--- Adventure's lonely ending: find her");
        GamePanel q = new GamePanel();
        q.gameTimer.stop();
        check(!q.progression.modeUnlocked(GamePanel.GameMode.EXPEDITION), "a new pilot: Expedition locked");
        q.startGame(GamePanel.GameMode.ADVENTURE, GamePanel.Difficulty.MODERATE);
        q.finishStory();
        q.adventureFoundHer = false;
        q.showVictory();
        steps(q, 100);
        check(q.currentState == GamePanel.GameState.VICTORY && q.expeditionFlow.lonelyEnding(), "the lonely ending");
        check(q.progression.modeUnlocked(GamePanel.GameMode.EXPEDITION), "finishing Adventure opens Expedition (pilot level " + q.progression.pilotLevel() + ")");
        shot(q, "lonely_ending_find_her");
        click(q, Layout.VICTORY_FIND_BUTTON);
        check(q.currentState == GamePanel.GameState.STORY && q.storyPages == Story.EXPEDITION_RETURN, "FIND HER: his story goes on");
        check(q.selectedMode == GamePanel.GameMode.EXPEDITION, "...into an Expedition");
        steps(q, 200);
        shot(q, "find_her_story");
        q.finishStory();
        check(q.currentState == GamePanel.GameState.UPGRADE, "then the upgrade station");
        q.station.finishUpgradeStation();
        check(q.currentState == GamePanel.GameState.RADAR, "then the radar");

        GamePanel r = new GamePanel();
        r.gameTimer.stop();
        r.startGame(GamePanel.GameMode.ADVENTURE, GamePanel.Difficulty.MODERATE);
        r.finishStory();
        r.adventureFoundHer = false;
        r.showVictory();
        r.navigation.handleConfirm();
        check(r.selectedMode == GamePanel.GameMode.EXPEDITION && r.storyPages == Story.EXPEDITION_RETURN, "Enter takes the offer too");
        r.startGame(GamePanel.GameMode.ADVENTURE, GamePanel.Difficulty.MODERATE);
        r.finishStory();
        r.adventureFoundHer = false;
        r.showVictory();
        click(r, Layout.VICTORY_MENU_SIDE);
        check(r.currentState == GamePanel.GameState.MENU, "MAIN MENU still there");
        r.startGame(GamePanel.GameMode.ADVENTURE, GamePanel.Difficulty.MODERATE);
        r.finishStory();
        r.showVictory();
        check(!r.expeditionFlow.lonelyEnding(), "she was found: the usual ending");
        r.navigation.handleConfirm();
        check(r.currentState == GamePanel.GameState.MENU, "...whose Enter goes to the menu");

        System.out.println(failures == 0 ? "ALL PASSED" : failures + " FAILED");
        System.exit(0);
    }
}
