package starlightrescue;

import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.util.Properties;
import javax.swing.JComponent;
import javax.swing.KeyStroke;

/**
 * The level 10 cinematic (see Ascension): it plays the first time a ship is flown at the top
 * level, or just after the battle in which it got there; Esc skips it, and no other key or click does; and it
 * plays only once for each ship, which the save remembers.
 * AscensionTest <dir>
 */
public class AscensionTest {

    static GamePanel panel() {
        GamePanel p = new GamePanel();
        p.gameTimer.stop();
        return p;
    }

    /** The ship at the top level, without having played its cinematic yet. */
    static void topLevel(Upgrades u) {
        AutopilotTest.maxShip(u);
        u.ascended = false;
    }

    /** Presses every key the game knows (each pressed key stroke in its key map) once. */
    static int pressEveryKey(GamePanel p) {
        int pressed = 0;
        KeyStroke[] keys = p.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).allKeys();
        for (KeyStroke k : keys) {
            if (k.isOnKeyRelease()) {
                continue;
            }
            Object name = p.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(k);
            p.getActionMap().get(name).actionPerformed(new java.awt.event.ActionEvent(p, 0, ""));
            pressed++;
        }
        return pressed;
    }

    /** Clicks all over the screen, through the real mouse listener and straight to the click handler. */
    static void clickEverywhere(GamePanel p) {
        for (int x = 40; x < GamePanel.SCREEN_WIDTH; x += 120) {
            for (int y = 40; y < GamePanel.SCREEN_HEIGHT; y += 110) {
                for (MouseListener l : p.getMouseListeners()) {
                    l.mousePressed(new MouseEvent(p, MouseEvent.MOUSE_PRESSED, 0, 0, x, y, 1, false, MouseEvent.BUTTON1));
                }
                p.mouse.handleClick(x, y);
            }
        }
    }

    /** Steps until the cinematic has started (a fade to black comes first). */
    static void untilStarted(GamePanel p) {
        for (int i = 0; i < 120 && p.ascension.tick == 0; i++) {
            p.step();
        }
    }

    public static void main(String[] a) throws Exception {
        Shots.requireFolder(a);
        String dir = a[0];

        // ----- Below level 10: a battle starts as always -----
        GamePanel low = panel();
        low.startGame(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.MODERATE);
        Shots.check(low.currentState == GamePanel.GameState.TITLE_CARD, "below level 10 a battle opens with its title card");

        // ----- A top-level ship that has not played it: it is the battle's intro -----
        GamePanel p = panel();
        p.station.setHangarShip(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.MODERATE);
        topLevel(p.hangar);
        p.startGame(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.MODERATE);
        Shots.check(p.currentState == GamePanel.GameState.ASCENSION, "a level 10 ship's first battle opens with the cinematic");
        untilStarted(p);
        Shots.check(p.ascension.tick > 0, "it plays once the screen has faded to black");
        Shots.check(p.ascension.shipName.equals("Hardcore"), "it names the ship (" + p.ascension.shipName + ")");

        // Nothing but Esc skips it: every other key, clicks all over, and switching to another window
        for (int round = 0; round < 3; round++) {
            for (int i = 0; i < 100; i++) p.step();
            int before = p.ascension.tick;
            int keys = ShowcaseTest.pressEveryKeyButEsc(p);
            clickEverywhere(p);
            p.navigation.handleConfirm();
            p.navigation.pauseIfPlaying();
            if (round == 0) System.out.println("  (pressed " + keys + " keys and clicked 42 spots at tick " + before + ")");
            Shots.check(p.currentState == GamePanel.GameState.ASCENSION && p.ascension.tick == before,
                        "keys and clicks at tick " + before + " do nothing: still playing, not moved on");
        }

        // It runs to its end, then the battle goes on
        int ticks = p.ascension.tick;
        for (int i = 0; i < 2000 && p.currentState == GamePanel.GameState.ASCENSION; i++) {
            p.step();
            ticks++;
        }
        Shots.check(ticks >= Ascension.TOTAL && ticks < Ascension.TOTAL + 10, "it lasts the whole film (" + ticks + " ticks, about " + Math.round(ticks / 60.0) + " s)");
        Shots.check(p.currentState == GamePanel.GameState.TITLE_CARD, "then the battle's title card comes (" + p.currentState + ")");
        Shots.check(p.hangar.ascended, "the ship remembers it has played it");
        for (int i = 0; i < 400 && p.currentState != GamePanel.GameState.PLAYING; i++) p.step();
        Shots.check(p.currentState == GamePanel.GameState.PLAYING, "and the battle begins");

        // The save remembers it, and an old save (no key) has not played it
        Properties data = new Properties();
        p.hangar.save(data, "test.");
        Shots.check("1".equals(data.getProperty("test.ascended")), "it is saved");
        Upgrades loaded = p.profileFor(GamePanel.GameMode.ADVENTURE, GamePanel.Difficulty.MODERATE);
        loaded.load(data, "test.");
        Shots.check(loaded.ascended && !loaded.ascensionDue(), "and loaded back");
        data.remove("test.ascended");
        loaded.load(data, "test.");
        Shots.check(loaded.ascensionDue(), "a level 10 ship from an older save will still see it once");
        loaded.reset();
        Shots.check(!loaded.ascended, "a reset ship starts again from nothing");

        // Only once: the next battle in that ship opens straight with its title card
        p.returnToMenu();
        for (int i = 0; i < 60; i++) p.step();
        p.startGame(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.MODERATE);
        Shots.check(p.currentState == GamePanel.GameState.TITLE_CARD, "the next battle does not play it again");

        // ----- Esc skips it: the battle goes on, and it still counts as played -----
        GamePanel esc = panel();
        esc.station.setHangarShip(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.MODERATE);
        topLevel(esc.hangar);
        esc.startGame(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.MODERATE);
        untilStarted(esc);
        for (int i = 0; i < 150; i++) esc.step();
        int skippedAt = esc.ascension.tick;
        java.awt.image.BufferedImage note = Shots.paint(esc);
        int lit = 0;
        for (int y = 560; y < 592; y++) for (int x = 20; x < 110; x++) if ((note.getRGB(x, y) & 0xFFFFFF) != 0) lit++;
        Shots.check(lit > 80, "a note in the bottom bar says Esc skips it (" + lit + " pixels)");
        AutopilotTest.key(esc, "pressed ESCAPE");
        Shots.check(esc.currentState == GamePanel.GameState.TITLE_CARD && skippedAt < Ascension.TOTAL,
                    "Esc skips it at tick " + skippedAt + ": straight on to the battle's title card");
        Shots.check(esc.hangar.ascended, "a skipped film still counts as played");
        for (int i = 0; i < 400 && esc.currentState != GamePanel.GameState.PLAYING; i++) esc.step();
        Shots.check(esc.currentState == GamePanel.GameState.PLAYING, "and the battle begins (Esc did not pause it)");

        // Skipped after a game over: back to the game over screen
        GamePanel over = Shots.battle(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.MODERATE);
        topLevel(over.hangar);
        over.currentState = GamePanel.GameState.GAME_OVER;
        for (int i = 0; i < 200 && over.currentState != GamePanel.GameState.ASCENSION; i++) over.step();
        for (int i = 0; i < 120 && over.ascension.tick < 60; i++) over.step();
        AutopilotTest.key(over, "pressed ESCAPE");
        Shots.check(over.currentState == GamePanel.GameState.GAME_OVER && over.hangar.ascended,
                    "skipped after a game over: back to the game over screen (" + over.currentState + ")");

        // ----- Reaching level 10 during a battle: it waits for the battle to end -----
        GamePanel q = Shots.battle(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.MODERATE);
        topLevel(q.hangar);
        for (int i = 0; i < 180; i++) { q.lives = 5; q.step(); }
        Shots.check(q.currentState == GamePanel.GameState.PLAYING, "it never interrupts a fight");
        q.currentState = GamePanel.GameState.GAME_OVER;
        for (int i = 0; i < 50; i++) q.step();
        Shots.check(q.currentState == GamePanel.GameState.GAME_OVER, "the game over screen shows first");
        for (int i = 0; i < 30; i++) q.step();
        Shots.check(q.currentState == GamePanel.GameState.ASCENSION, "a second later the cinematic plays");
        for (int i = 0; i < 2000 && q.currentState == GamePanel.GameState.ASCENSION; i++) q.step();
        Shots.check(q.currentState == GamePanel.GameState.GAME_OVER && q.hangar.ascended, "then back to the game over screen");
        for (int i = 0; i < 120; i++) q.step();
        Shots.check(q.currentState == GamePanel.GameState.GAME_OVER, "and it does not come back");

        // The same after a mission complete
        GamePanel m = Shots.battle(GamePanel.GameMode.ADVENTURE, GamePanel.Difficulty.MODERATE);
        topLevel(m.hangar);
        m.currentState = GamePanel.GameState.MISSION_COMPLETE;
        for (int i = 0; i < 120 && m.currentState != GamePanel.GameState.ASCENSION; i++) m.step();
        Shots.check(m.currentState == GamePanel.GameState.ASCENSION, "after a mission complete too");

        // ----- In the hangar, a ship that has played it keeps the film's gold look -----
        GamePanel h = PreviewTest.hangar();
        topLevel(h.hangar);
        h.previewPlayer.setLoadout(h.hangar);
        h.pointerX = -1;
        h.pointerY = -1;
        for (int i = 0; i < 40; i++) h.step();
        java.awt.image.BufferedImage plain = Shots.paint(h);
        h.hangar.ascended = true;
        java.awt.image.BufferedImage gold = Shots.paint(h);
        int top = h.bay.getTop();
        int warmer = 0;
        int changedOutside = 0;
        for (int y = 0; y < GamePanel.SCREEN_HEIGHT; y++) {
            for (int x = 0; x < GamePanel.SCREEN_WIDTH; x++) {
                int p0 = plain.getRGB(x, y);
                int p1 = gold.getRGB(x, y);
                boolean inBay = x >= HangarBay.LEFT && x < HangarBay.LEFT + HangarBay.WIDTH && y >= top && y < HangarBay.BAY_BOTTOM;
                if (inBay) {
                    int dr = ((p1 >> 16) & 255) - ((p0 >> 16) & 255);
                    int db = (p1 & 255) - (p0 & 255);
                    if (dr > 12 && dr > db) warmer++;
                } else if (p0 != p1) {
                    changedOutside++;
                }
            }
        }
        Shots.check(warmer > 3000, "a level 10 ship that has played it glows gold in the hangar bay (" + warmer + " pixels warmer)");
        Shots.check(changedOutside == 0, "and nothing else on the hangar screen changes (" + changedOutside + " pixels)");
        Shots.save(plain.getSubimage(0, 0, 350, 300), dir + "/hangar-before.png");
        Shots.save(gold.getSubimage(0, 0, 350, 300), dir + "/hangar-after.png");

        // Every few seconds a band of gold light sweeps over it: find the brightest moment
        java.awt.image.BufferedImage brightest = gold;
        long best = -1;
        long dullest = Long.MAX_VALUE;
        for (int t = 0; t < 210; t++) {
            h.step();
            java.awt.image.BufferedImage f = Shots.paint(h);
            long sum = 0;
            for (int y = top; y < HangarBay.BAY_BOTTOM; y += 2) {
                for (int x = 110; x < 250; x += 2) sum += (f.getRGB(x, y) >> 8) & 255;
            }
            if (sum > best) { best = sum; brightest = f; }
            dullest = Math.min(dullest, sum);
        }
        Shots.check(best > dullest * 1.04, "a gold shine sweeps over it now and then (" + best + " at its brightest, " + dullest + " between)");
        Shots.save(brightest.getSubimage(0, 0, 350, 300), dir + "/hangar-shine.png");

        // ----- The film's frames -----
        GamePanel f = panel();
        f.station.setHangarShip(GamePanel.GameMode.ADVENTURE, GamePanel.Difficulty.MODERATE);
        topLevel(f.hangar);
        f.ascension.start(GamePanel.GameState.MENU);
        int[] frames = {60, 150, 260, 325, 352, 420, 560, 700, 780};
        for (int t : frames) {
            f.ascension.tick = t;
            Shots.save(Shots.paint(f), dir + "/ascension-" + t + ".png");
        }
        Shots.check(AscensionScene.lit(Ascension.PIP_FIRST) == 0 && AscensionScene.lit(Ascension.BURST - 1) == Ascension.PIPS,
                    "the ring starts dark and has all ten levels lit by the burst");
        System.out.println("  (frames drawn: " + frames.length + ")");

        System.out.println(Shots.fails == 0 ? "ALL PASSED" : (Shots.fails + " FAILED"));
        System.exit(Shots.fails == 0 ? 0 : 1);
    }
}
