package starlightrescue;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

/** A screenshot of every screen, plus a contact sheet. AllScreensTest <dir> <prefix> */
public class AllScreensTest {
    static String dir, pre;
    static List<BufferedImage> shots = new ArrayList<>();
    static List<String> names = new ArrayList<>();

    static void shot(GamePanel p, String name) throws Exception {
        BufferedImage img = ResultShots.paint(p);
        ImageIO.write(img, "png", new File(dir, pre + "_" + name + ".png"));
        shots.add(img);
        names.add(name);
    }
    static GamePanel fresh(GamePanel.GameState s, int ticks) {
        GamePanel p = new GamePanel();
        p.gameTimer.stop();
        p.currentState = s;
        for (int i = 0; i < ticks; i++) p.step();
        return p;
    }

    public static void main(String[] a) throws Exception {
        Shots.requireFolder(a);
        dir = a[0]; pre = a[1];

        shot(fresh(GamePanel.GameState.OPENING, 240), "intro");
        GamePanel l = fresh(GamePanel.GameState.OPENING, 60);
        l.startLaunch();
        for (int i = 0; i < 110; i++) l.step();
        shot(l, "launch");
        shot(fresh(GamePanel.GameState.MENU, 60), "lobby");
        shot(fresh(GamePanel.GameState.MODE_SELECT, 60), "modes");
        shot(fresh(GamePanel.GameState.DIFFICULTY_SELECT, 60), "difficulty");
        shot(fresh(GamePanel.GameState.SETTINGS, 30), "settings");
        for (int h = 0; h < Layout.HELP_TABS.length; h++) {
            GamePanel hp = fresh(GamePanel.GameState.INSTRUCTIONS, 30);
            hp.helpPage = h;
            hp.step();
            shot(hp, "help" + h);
        }
        shot(fresh(GamePanel.GameState.ACHIEVEMENTS, 30), "medals");
        GamePanel pr = fresh(GamePanel.GameState.MENU, 10);
        pr.progression.openProgress(GamePanel.GameState.MENU);
        for (int i = 0; i < 30; i++) pr.step();
        shot(pr, "progress");
        GamePanel hg = fresh(GamePanel.GameState.MENU, 10);
        hg.station.openHangarFromMenu();
        for (int i = 0; i < 40; i++) hg.step();
        shot(hg, "hangar");
        GamePanel st = new GamePanel();
        st.gameTimer.stop();
        st.startGame(GamePanel.GameMode.ADVENTURE, GamePanel.Difficulty.MODERATE);
        for (int i = 0; i < 200; i++) st.step();
        shot(st, "story");
        GamePanel tc = ResultShots.battle(GamePanel.GameMode.LEVEL, GamePanel.Difficulty.HARD, 0);
        tc.showTitleCard();
        for (int i = 0; i < 90; i++) tc.step();
        shot(tc, "titlecard");
        GamePanel pl = ResultShots.battle(GamePanel.GameMode.ADVENTURE, GamePanel.Difficulty.MODERATE, 1);
        for (int i = 0; i < 300; i++) { pl.shooting = true; pl.damageCooldown = 1_000_000; pl.step(); pl.currentState = GamePanel.GameState.PLAYING; }
        shot(pl, "battle");
        pl.navigation.togglePause();
        pl.step();
        shot(pl, "paused");
        GamePanel go = ResultShots.battle(GamePanel.GameMode.LEVEL, GamePanel.Difficulty.MODERATE, 0);
        go.score = 48_250; go.creditsEarned = 1_180; go.aliensDestroyed = 142; go.bossesDestroyed = 3; go.levelRound = 3;
        go.progression.gainXp(420);
        go.battle.gameOver();
        for (int i = 0; i < 70; i++) go.step();
        shot(go, "signal_lost");
        for (int i = 0; i < 120; i++) go.step();
        shot(go, "gameover");
        GamePanel mc = ResultShots.battle(GamePanel.GameMode.ADVENTURE, GamePanel.Difficulty.MODERATE, 0);
        mc.score = 8_300; mc.creditsEarned = 290; mc.aliensDestroyed = 31;
        mc.completeMission("ALIENS DEFEATED: 30 / 30");
        for (int i = 0; i < 120; i++) mc.step();
        shot(mc, "complete");
        GamePanel v = ResultShots.battle(GamePanel.GameMode.ADVENTURE, GamePanel.Difficulty.MODERATE, 3);
        v.score = 64_000;
        v.showVictory();
        for (int i = 0; i < 400; i++) v.step();
        shot(v, "victory");

        int cols = 4, w = 400, h = 300;
        int rows = (shots.size() + cols - 1) / cols;
        BufferedImage sheet = new BufferedImage(cols * w, rows * h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = sheet.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        for (int i = 0; i < shots.size(); i++) {
            int x = (i % cols) * w, y = (i / cols) * h;
            g.drawImage(shots.get(i), x, y, w, h, null);
            g.setColor(Color.YELLOW);
            g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 13));
            g.drawString(names.get(i), x + 6, y + 16);
        }
        g.dispose();
        ImageIO.write(sheet, "png", new File(dir, pre + "_sheet.png"));
        System.out.println("ok " + shots.size());
    }
}
