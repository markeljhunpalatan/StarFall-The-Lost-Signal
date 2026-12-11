package starlightrescue;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.util.List;

/** The "SIGNAL LOST" game-over animation, and the galaxy behind the mode and difficulty choices. */
public class GameOverTest {
    static int failures = 0;

    static void check(boolean ok, String what) {
        if (!ok) failures++;
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
    }

    static BufferedImage paint(GamePanel p) {
        BufferedImage img = new BufferedImage(800, 600, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        p.screens.paint(g);
        g.dispose();
        return img;
    }

    static int count(BufferedImage img, int x0, int y0, int x1, int y1, java.util.function.IntPredicate test) {
        int n = 0;
        for (int y = y0; y < y1; y++) for (int x = x0; x < x1; x++) if (test.test(img.getRGB(x, y))) n++;
        return n;
    }

    static boolean white(int c) { return ((c >> 16) & 255) > 220 && ((c >> 8) & 255) > 220 && (c & 255) > 220; }
    static boolean bright(int c) { return ((c >> 16) & 255) + ((c >> 8) & 255) + (c & 255) > 600; }
    static boolean warm(int c) { return ((c >> 16) & 255) > 200 && ((c >> 8) & 255) > 170; }

    static int shardCount(GamePanel p) throws Exception {
        Field f = GameOverScreen.class.getDeclaredField("shards");
        f.setAccessible(true);
        return ((List<?>) f.get(p.screens.gameOver)).size();
    }

    /** A Mission 1 battle that is running, ready for the ship to be destroyed. */
    static GamePanel battle() {
        GamePanel p = new GamePanel();
        p.gameTimer.stop();
        p.startGame(GamePanel.GameMode.ADVENTURE, GamePanel.Difficulty.MODERATE);
        p.startMission(0);
        p.currentState = GamePanel.GameState.PLAYING;
        for (int i = 0; i < 60; i++) { p.damageCooldown = 1_000_000; p.step(); p.currentState = GamePanel.GameState.PLAYING; }
        p.damageCooldown = 0;
        p.player.setBlinking(false);
        return p;
    }

    static void key(GamePanel p, String stroke) { p.getActionMap().get(stroke).actionPerformed(null); }

    public static void main(String[] args) throws Exception {
        Shots.requireFolder(args);

        // ---------- The ship shatters into pieces of itself ----------
        GamePanel a = battle();
        int deathsBefore = a.deaths;
        a.battle.gameOver();
        check(a.currentState == GamePanel.GameState.GAME_OVER && a.gameOverTimer == 0 && a.deaths == deathsBefore + 1,
              "start: the ship is destroyed and the game-over animation begins");
        BufferedImage flash = paint(a);
        check(shardCount(a) >= 8, "shatter: the ship breaks into " + shardCount(a) + " pieces of itself");
        check(count(flash, 0, 0, 800, 600, GameOverTest::bright) > 300_000, "shatter: a bright flash at the moment it breaks");

        GamePanel blink = battle();
        blink.damageCooldown = 60;                 // just hit: the ship is blinking
        blink.player.setBlinking(true);
        for (int i = 0; i < 4; i++) blink.player.animate();
        blink.battle.gameOver();
        paint(blink);
        check(shardCount(blink) >= 8, "shatter: it still breaks apart when the last hit left it blinking (" + shardCount(blink) + " pieces)");

        // ---------- "SIGNAL LOST", then the results ----------
        for (int i = 0; i < 70; i++) a.step();
        BufferedImage title = paint(a);
        check(count(title, 150, 230, 650, 295, GameOverTest::white) > 2500, "title: SIGNAL LOST is on screen");
        check(!a.battle.gameOverReady(), "title: the results are not ready yet");
        for (int i = 0; i < 90; i++) a.step();
        BufferedImage results = paint(a);
        check(a.battle.gameOverReady() && count(results, 200, 150, 600, 200, GameOverTest::bright) > 300,
              "results: the results panel is up (with its title) once the animation ends");
        check(count(results, 150, 230, 650, 295, GameOverTest::white) < count(title, 150, 230, 650, 295, GameOverTest::white),
              "results: the big title has made way for the panel");

        // ---------- Skipping, and the buttons only working once they show ----------
        GamePanel e = battle();
        e.battle.gameOver();
        for (int i = 0; i < 10; i++) e.step();
        e.navigation.handleConfirm();
        check(e.currentState == GamePanel.GameState.GAME_OVER && e.battle.gameOverReady(),
              "skip: Enter during the animation skips to the results (it does not retry by accident)");
        e.navigation.handleConfirm();
        check(e.currentState == GamePanel.GameState.TITLE_CARD || e.currentState == GamePanel.GameState.PLAYING,
              "skip: Enter again retries the mission");

        GamePanel r = battle();
        r.battle.gameOver();
        key(r, "pressed R");
        check(r.currentState == GamePanel.GameState.GAME_OVER && r.battle.gameOverReady(), "skip: R skips to the results first");
        key(r, "pressed R");
        check(r.currentState != GamePanel.GameState.GAME_OVER, "skip: then R retries");

        GamePanel c = battle();
        c.battle.gameOver();
        c.mouse.handleClick(Layout.RESULTS_SECONDARY.x + 20, Layout.RESULTS_SECONDARY.y + 20);
        check(c.currentState == GamePanel.GameState.GAME_OVER && c.battle.gameOverReady(),
              "skip: a click during the animation only skips (even on where MAIN MENU will be)");
        c.mouse.handleClick(Layout.RESULTS_SECONDARY.x + 20, Layout.RESULTS_SECONDARY.y + 20);
        check(c.currentState == GamePanel.GameState.MENU, "buttons: MAIN MENU works once the results show");

        GamePanel m = new GamePanel();
        m.gameTimer.stop();
        m.currentState = GamePanel.GameState.GAME_OVER;
        m.music.updateMusic();
        Field wanted = SoundManager.class.getDeclaredField("wantedTrack");
        wanted.setAccessible(true);
        check(wanted.get(m.sound) == SoundManager.Track.NONE, "music: the game over is quiet, as before");

        // ---------- It draws all the way through, everywhere ----------
        boolean drew = true;
        double total = 0;
        int frames = 0;
        try {
            int[][] spots = {{300, 280}, {10, 10}, {700, 500}, {0, 540}};
            for (int s = 0; s < spots.length; s++) {
                GamePanel d = battle();
                if (s == 1) {
                    d.startGame(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.HARD);
                    d.currentState = GamePanel.GameState.PLAYING;
                } else if (s == 2) {
                    d.startGame(GamePanel.GameMode.LEVEL, GamePanel.Difficulty.HARD);
                    d.currentState = GamePanel.GameState.PLAYING;
                    d.newHighScore = true;
                }
                d.player.placeAt(spots[s][0], spots[s][1]);
                d.score = 9_999 * (s + 1);
                d.battle.gameOver();
                for (int i = 0; i < 220; i++) {
                    long t0 = System.nanoTime();
                    paint(d);
                    if (s == 0) { total += (System.nanoTime() - t0) / 1e6; frames++; }
                    d.step();
                }
            }
        } catch (RuntimeException ex) {
            drew = false;
            ex.printStackTrace();
        }
        check(drew, "draw: the animation plays through in Adventure, Hardcore and a Level, with the ship anywhere on screen");
        check(total / frames < 12, "draw: it is smooth (" + String.format("%.1f", total / frames) + " ms a frame)");

        GamePanel twice = battle();
        twice.battle.gameOver();
        paint(twice);
        int first = shardCount(twice);
        twice.gameOverTimer = GamePanel.GAMEOVER_READY;
        twice.retry();
        twice.currentState = GamePanel.GameState.PLAYING;
        twice.player.placeAt(600, 200);
        twice.battle.gameOver();
        paint(twice);
        check(first > 0 && shardCount(twice) > 0, "draw: each new game over breaks the new ship apart");

        // ---------- The galaxy behind the mode and difficulty choices ----------
        for (GamePanel.GameState s : new GamePanel.GameState[]{
                GamePanel.GameState.MENU, GamePanel.GameState.MODE_SELECT, GamePanel.GameState.DIFFICULTY_SELECT}) {
            GamePanel g = new GamePanel();
            g.gameTimer.stop();
            g.currentState = s;
            for (int i = 0; i < 40; i++) g.step();
            int core = count(paint(g), 592, 76, 632, 116, GameOverTest::warm);
            check(core > 250, "galaxy: " + s + " shows the spiral galaxy (" + core + " warm pixels at its core)");
        }
        GamePanel set = new GamePanel();
        set.gameTimer.stop();
        set.currentState = GamePanel.GameState.SETTINGS;
        for (int i = 0; i < 40; i++) set.step();
        check(count(paint(set), 592, 76, 632, 116, GameOverTest::warm) < 100, "galaxy: other screens (like Settings) keep their own background");

        System.out.println(failures == 0 ? "ALL CHECKS PASSED" : (failures + " CHECK(S) FAILED"));
    }
}
