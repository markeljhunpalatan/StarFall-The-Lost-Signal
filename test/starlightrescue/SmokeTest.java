package starlightrescue;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Random;

/**
 * A broad smoke test: plays through the whole game the way a player would (intro, launch,
 * lobby, every menu, every mode and difficulty, battles with random input, game overs,
 * retries, the hangar, pausing), painting as it goes, and fails on any exception.
 */
public class SmokeTest {
    static int failures = 0;
    static int paints = 0;

    static void check(boolean ok, String what) {
        if (!ok) failures++;
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
    }

    static final BufferedImage IMG = new BufferedImage(800, 600, BufferedImage.TYPE_INT_RGB);

    static void paint(GamePanel p) {
        Graphics2D g = IMG.createGraphics();
        p.screens.paint(g);
        g.dispose();
        paints++;
    }

    static void run(GamePanel p, int ticks, Random r, boolean fight) {
        for (int i = 0; i < ticks; i++) {
            if (fight && p.currentState == GamePanel.GameState.PLAYING) {
                p.shooting = r.nextInt(10) < 8;
                p.player.setMovingUp(r.nextInt(8) == 0);
                p.player.setMovingDown(r.nextInt(8) == 0);
                if (r.nextInt(400) == 0) p.quickShop.quickBuy(r.nextInt(5));
            }
            p.step();
            if (i % 5 == 0) paint(p);
        }
    }

    static void key(GamePanel p, String stroke) {
        javax.swing.Action a = p.getActionMap().get(stroke);
        if (a != null) a.actionPerformed(null);
    }

    public static void main(String[] args) {
        Shots.requireFolder(args);

        Random r = new Random(2026);
        String step = "start";
        try {
            GamePanel p = new GamePanel();
            p.gameTimer.stop();

            step = "intro and launch";
            run(p, 200, r, false);
            p.navigation.handleConfirm();
            run(p, 200, r, false);
            check(p.currentState == GamePanel.GameState.MENU, "flow: intro -> launch -> lobby");

            step = "menus";
            for (int s = 0; s < 5; s++) { p.station.cycleLobbyShip(1); paint(p); }
            p.mouse.handleClick(Layout.QUESTS_BUTTON.x + 5, Layout.QUESTS_BUTTON.y + 5); run(p, 20, r, false); p.navigation.handleEscape();
            p.mouse.handleClick(Layout.ACHIEVEMENTS_BUTTON.x + 5, Layout.ACHIEVEMENTS_BUTTON.y + 5); run(p, 20, r, false); p.navigation.handleEscape();
            p.mouse.handleClick(Layout.SETTINGS_BUTTON.x + 5, Layout.SETTINGS_BUTTON.y + 5); run(p, 20, r, false); p.navigation.handleEscape();
            p.mouse.handleClick(Layout.HOWTO_BUTTON.x + 5, Layout.HOWTO_BUTTON.y + 5); run(p, 20, r, false); p.navigation.handleEscape();
            p.mouse.handleClick(Layout.HANGAR_BUTTON.x + 5, Layout.HANGAR_BUTTON.y + 5); run(p, 20, r, false);
            p.hangar.setCredits(100_000);
            p.hangar.addXpSkippingQuests(100_000);
            for (int k = 0; k < 30; k++) { p.station.buyUpgrade(r.nextInt(4)); run(p, 3, r, false); }
            p.station.finishUpgradeStation();
            check(p.currentState == GamePanel.GameState.MENU, "flow: quests, medals, settings, help and the hangar open and close");

            step = "every mode";
            int games = 0;
            for (int round = 0; round < 3; round++) {
                for (int mode = 0; mode < 5; mode++) {
                    GamePanel g = new GamePanel();
                    g.gameTimer.stop();
                    g.currentState = GamePanel.GameState.MENU;
                    step = "mode " + mode + " round " + round;
                    if (mode == 0) {
                        g.startGame(GamePanel.GameMode.ADVENTURE, GamePanel.Difficulty.MODERATE);
                        while (g.currentState == GamePanel.GameState.STORY) { g.navigation.handleConfirm(); paint(g); }
                        g.startMission(round % Mission.CAMPAIGN.length);
                    } else if (mode == 1) {
                        g.startGame(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.HARD);
                    } else {
                        g.currentState = GamePanel.GameState.DIFFICULTY_SELECT;
                        g.rounds.openLevelStation(GamePanel.Difficulty.values()[mode - 2]);
                        run(g, 10, r, false);
                        g.station.finishUpgradeStation();
                    }
                    run(g, 60, r, false);                       // the title card
                    g.navigation.handleConfirm();
                    run(g, 900, r, true);                       // fight
                    key(g, "pressed P"); run(g, 10, r, false); key(g, "pressed P");
                    run(g, 600, r, true);
                    if (g.currentState == GamePanel.GameState.PLAYING) g.battle.gameOver();
                    run(g, 200, r, false);
                    if (g.currentState == GamePanel.GameState.GAME_OVER) {
                        g.navigation.handleConfirm();                      // retry
                        run(g, 300, r, true);
                    }
                    if (g.currentState == GamePanel.GameState.UPGRADE) g.station.finishUpgradeStation();
                    if (g.currentState == GamePanel.GameState.MISSION_COMPLETE) g.continueAfterMission();
                    run(g, 100, r, true);
                    games++;
                }
            }
            check(games == 15, "flow: 15 games across the Adventure, Hardcore and all three Levels, with fights, pauses, game overs and retries");
        } catch (Throwable t) {
            failures++;
            System.out.println("FAIL  crashed during " + step + ": " + t);
            t.printStackTrace(System.out);
        }

        check(failures == 0, "smoke: nothing crashed (" + paints + " frames drawn)");
        System.out.println(failures == 0 ? "ALL CHECKS PASSED" : (failures + " CHECK(S) FAILED"));
    }
}
