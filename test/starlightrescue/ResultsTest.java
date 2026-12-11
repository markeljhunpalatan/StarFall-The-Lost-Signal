package starlightrescue;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;

/** The new results after a game (game over, mission complete, the end) and the launch music. */
public class ResultsTest {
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
    static int bright(BufferedImage img, Rectangle r) {
        int n = 0;
        for (int y = r.y; y < r.y + r.height; y++) for (int x = r.x; x < r.x + r.width; x++) {
            int c = img.getRGB(x, y);
            if (((c >> 16) & 255) + ((c >> 8) & 255) + (c & 255) > 450) n++;
        }
        return n;
    }
    static GamePanel battle(GamePanel.GameMode mode, GamePanel.Difficulty d, int mission) {
        GamePanel p = new GamePanel();
        p.gameTimer.stop();
        if (mode == GamePanel.GameMode.LEVEL) {
            p.currentState = GamePanel.GameState.DIFFICULTY_SELECT;
            p.rounds.openLevelStation(d);
            p.station.finishUpgradeStation();
        } else {
            p.startGame(mode, d);
            if (mode == GamePanel.GameMode.ADVENTURE) p.startMission(mission);
        }
        p.currentState = GamePanel.GameState.PLAYING;
        for (int i = 0; i < 30; i++) { p.damageCooldown = 1_000_000; p.step(); p.currentState = GamePanel.GameState.PLAYING; }
        p.damageCooldown = 0;
        p.player.setBlinking(false);
        return p;
    }

    public static void main(String[] a) throws Exception {
        Shots.requireFolder(a);

        // ---------- What a run counts ----------
        GamePanel c = battle(GamePanel.GameMode.ADVENTURE, GamePanel.Difficulty.MODERATE, 0);
        int xp0 = c.xpEarned;
        c.progression.gainXp(40);
        c.progression.gainXp(15);
        check(c.xpEarned == xp0 + 55, "counts: the XP earned this run adds up (" + c.xpEarned + ")");
        c.startMission(1);
        check(c.xpEarned == 0 && c.bossesDestroyed == 0, "counts: a new mission starts from zero");

        // A boss destroyed counts
        GamePanel b = battle(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.MODERATE, 0);
        b.currentState = GamePanel.GameState.PLAYING;
        for (int i = 0; i < 4000 && b.boss == null; i++) {
            b.enemiesSinceBoss = 1000;
            b.damageCooldown = 1_000_000;
            b.step();
            b.currentState = GamePanel.GameState.PLAYING;
        }
        check(b.boss != null, "counts: a Hardcore boss arrives");
        if (b.boss != null) {
            b.bosses.startBossDeath();
            for (int i = 0; i < 200 && b.boss != null; i++) { b.damageCooldown = 1_000_000; b.step(); b.currentState = GamePanel.GameState.PLAYING; }
        }
        check(b.bossesDestroyed == 1 && b.hardcoreBossesDefeated == 1, "counts: destroying it counts one boss (" + b.bossesDestroyed + ")");
        b.startGame(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.MODERATE);
        check(b.bossesDestroyed == 0 && b.xpEarned == 0, "counts: a new game starts from zero");

        // ---------- Game over: the panel builds up in order ----------
        GamePanel go = battle(GamePanel.GameMode.LEVEL, GamePanel.Difficulty.EASY, 0);
        go.score = 54_321; go.creditsEarned = 900; go.aliensDestroyed = 77; go.bossesDestroyed = 2; go.xpEarned = 310;
        go.battle.gameOver();
        Rectangle tiles = new Rectangle(126, 286, 548, 94);
        Rectangle pilot = new Rectangle(126, 392, 548, 58);
        Rectangle buttons = new Rectangle(215, 474, 370, 46);
        for (int i = 0; i < 96 + 10; i++) go.step();          // the panel is only just coming up
        BufferedImage early = paint(go);
        for (int i = 0; i < 80; i++) go.step();               // everything is in
        BufferedImage done = paint(go);
        System.out.printf("bright pixels early/done: tiles %d/%d, pilot %d/%d, buttons %d/%d%n",
            bright(early, tiles), bright(done, tiles), bright(early, pilot), bright(done, pilot), bright(early, buttons), bright(done, buttons));
        check(bright(early, tiles) < 200 && bright(done, tiles) > 1500, "game over: the stat tiles pop in after the score");
        check(bright(early, pilot) < 100 && bright(done, pilot) > 400, "game over: then the pilot's XP strip");
        check(bright(early, buttons) == 0 && bright(done, buttons) > 600, "game over: the buttons are there at the end");

        // The buttons are where they are drawn, and they work
        check(go.battle.gameOverReady(), "game over: ready");
        Rectangle[] hot = go.mouse.buttonsForCurrentState();
        check(hot.length == 2 && hot[0] == Layout.RESULTS_PRIMARY && hot[1] == Layout.RESULTS_SECONDARY,
              "buttons: the game over's buttons are the results buttons");
        check(Layout.RESULTS_PRIMARY.y >= pilot.y + pilot.height + 10 && Layout.RESULTS_PRIMARY.y + 46 <= 40 + 500,
              "buttons: below the XP strip and inside the panel");
        go.mouse.handleClick(Layout.RESULTS_PRIMARY.x + 20, Layout.RESULTS_PRIMARY.y + 20);
        check(go.currentState != GamePanel.GameState.GAME_OVER, "buttons: PLAY AGAIN plays again");

        // ---------- Mission complete ----------
        GamePanel mc = battle(GamePanel.GameMode.ADVENTURE, GamePanel.Difficulty.MODERATE, 0);
        mc.completeMission("ALIENS DEFEATED: 15 / 15");
        check(mc.completeTimer == 0 && mc.currentState == GamePanel.GameState.MISSION_COMPLETE, "mission complete: its timer starts");
        mc.step();
        mc.step();
        check(mc.completeTimer == 2, "mission complete: and counts up");
        BufferedImage mcEarly = paint(mc);
        for (int i = 0; i < 100; i++) mc.step();
        BufferedImage mcDone = paint(mc);
        check(bright(mcEarly, tiles) < 200 && bright(mcDone, tiles) > 1500, "mission complete: the tiles pop in");
        check(mc.mouse.buttonsForCurrentState()[0] == Layout.RESULTS_PRIMARY, "mission complete: uses the results buttons");
        mc.mouse.handleClick(Layout.RESULTS_SECONDARY.x + 20, Layout.RESULTS_SECONDARY.y + 20);
        check(mc.currentState == GamePanel.GameState.MENU, "mission complete: MAIN MENU goes to the lobby");

        GamePanel mc2 = battle(GamePanel.GameMode.ADVENTURE, GamePanel.Difficulty.MODERATE, 0);
        mc2.completeMission("ALIENS DEFEATED: 15 / 15");
        for (int i = 0; i < 60; i++) mc2.step();
        mc2.mouse.handleClick(Layout.RESULTS_PRIMARY.x + 20, Layout.RESULTS_PRIMARY.y + 20);
        check(mc2.currentState != GamePanel.GameState.MISSION_COMPLETE, "mission complete: CONTINUE continues");

        // ---------- Every kind of result draws, all the way through, quickly ----------
        boolean drew = true;
        double total = 0; int frames = 0; double worst = 0;
        try {
            Object[][] runs = {
                {GamePanel.GameMode.ADVENTURE, 0}, {GamePanel.GameMode.ADVENTURE, 2}, {GamePanel.GameMode.HARDCORE, 0},
                {GamePanel.GameMode.LEVEL, 0}
            };
            for (Object[] r : runs) {
                GamePanel p = battle((GamePanel.GameMode) r[0], GamePanel.Difficulty.HARD, (Integer) r[1]);
                p.score = 1_234_567_890; p.creditsEarned = 999_999; p.aliensDestroyed = 99_999; p.xpEarned = 999_999;
                p.battle.gameOver();
                for (int i = 0; i < 260; i++) {
                    long t0 = System.nanoTime();
                    paint(p);
                    double ms = (System.nanoTime() - t0) / 1e6;
                    if (i > 5) { total += ms; frames++; worst = Math.max(worst, ms); }
                    p.step();
                }
            }
            // A boss on screen when the ship goes
            GamePanel hb = battle(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.HARD, 0);
            for (int i = 0; i < 4000 && hb.boss == null; i++) { hb.enemiesSinceBoss = 1000; hb.damageCooldown = 1_000_000; hb.step(); hb.currentState = GamePanel.GameState.PLAYING; }
            hb.selectedMode = GamePanel.GameMode.ADVENTURE;
            hb.battle.gameOver();
            for (int i = 0; i < 230; i++) { paint(hb); hb.step(); }
            // The end
            GamePanel v = battle(GamePanel.GameMode.ADVENTURE, GamePanel.Difficulty.MODERATE, 3);
            v.showVictory();
            for (int i = 0; i < 30; i++) { paint(v); v.step(); }
        } catch (RuntimeException ex) {
            drew = false;
            ex.printStackTrace();
        }
        check(drew, "draw: every kind of result (and huge numbers, and a boss on screen) draws without errors");
        check(total / frames < 10, String.format("draw: smooth (%.1f ms a frame on average, slowest %.1f ms)", total / frames, worst));

        // ---------- The launch takes the music to the lobby ----------
        GamePanel l = new GamePanel();
        l.gameTimer.stop();
        Field wanted = SoundManager.class.getDeclaredField("wantedTrack");
        wanted.setAccessible(true);
        l.currentState = GamePanel.GameState.OPENING;
        l.music.updateMusic();
        check(wanted.get(l.sound) == SoundManager.Track.INTRO, "music: the intro plays its theme");
        l.startLaunch();
        check(wanted.get(l.sound) == SoundManager.Track.MENU, "music: Enter starts the lobby theme on its way in");
        boolean steady = true;
        for (int i = 0; i < GamePanel.LAUNCH_TICKS + 5; i++) {
            l.step();
            l.music.updateMusic();
            if (wanted.get(l.sound) != SoundManager.Track.MENU) steady = false;
        }
        check(steady && l.currentState == GamePanel.GameState.MENU, "music: nothing switches it back during the launch, and the lobby keeps it");

        System.out.println(failures == 0 ? "ALL CHECKS PASSED" : (failures + " CHECK(S) FAILED"));
    }
}
