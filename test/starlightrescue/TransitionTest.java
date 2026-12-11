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

/** Plays each screen transition frame by frame, the way paintComponent does, checks the rules, and saves a contact sheet. TransitionTest <dir> */
public class TransitionTest {

    static int fails = 0;
    static BufferedImage frame = new BufferedImage(800, 600, BufferedImage.TYPE_INT_RGB);
    static List<BufferedImage> shots = new ArrayList<>();
    static List<String> labels = new ArrayList<>();

    static void check(boolean ok, String what) {
        System.out.println((ok ? "ok   " : "FAIL ") + what);
        if (!ok) fails++;
    }

    /** One tick and one painted frame, like the Swing timer + paintComponent. */
    static void tick(GamePanel p) {
        p.step();
        p.transitions.beforePaint(frame);
        Graphics2D g = frame.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        p.screens.paint(g);
        p.transitions.paintOver(g);
        g.dispose();
    }

    static void keep(String label) {
        BufferedImage copy = new BufferedImage(800, 600, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = copy.createGraphics();
        g.drawImage(frame, 0, 0, null);
        g.dispose();
        shots.add(copy);
        labels.add(label);
    }

    /** Ticks through a transition that has just been triggered, keeping the given ticks. */
    static void play(GamePanel p, String name, int total, int... keepTicks) {
        int k = 0;
        for (int t = 0; t < total; t++) {
            tick(p);
            if (k < keepTicks.length && keepTicks[k] == t) {
                keep(name + " t" + t);
                k++;
            }
        }
    }

    static GamePanel fresh(GamePanel.GameState s) {
        GamePanel p = new GamePanel();
        p.gameTimer.stop();
        p.currentState = s;
        for (int i = 0; i < 40; i++) tick(p);
        return p;
    }

    public static void main(String[] a) throws Exception {
        Shots.requireFolder(a);
        File dir = new File(a[0]);
        dir.mkdirs();

        // 1. Menu to menu: pixelate, nothing held
        GamePanel m = fresh(GamePanel.GameState.MENU);
        keep("lobby before");
        m.currentState = GamePanel.GameState.MODE_SELECT;
        tick(m);
        check(m.transitions.isPlaying(), "lobby -> modes starts a transition");
        check(!m.transitions.covering(), "the menu pixelate does not hold the new screen");
        keep("pixelate t0");
        play(m, "pixelate", 20, 2, 5, 9, 16);
        check(!m.transitions.isPlaying(), "the pixelate is over after 18 ticks");

        // 2. Start a run: a quick hyper jump that hides nothing (PLAY must never feel slow)
        GamePanel h = fresh(GamePanel.GameState.DIFFICULTY_SELECT);
        keep("difficulty before");
        h.startGame(GamePanel.GameMode.LEVEL, GamePanel.Difficulty.EASY);
        check(h.currentState == GamePanel.GameState.TITLE_CARD, "starting a Level run shows the title card");
        tick(h);
        check(h.transitions.isPlaying() && !h.transitions.covering(), "the hyper jump plays over the new screen without holding it");
        int cardAtStart = h.cardTimer;
        keep("hyper t0");
        play(h, "hyper", 26, 2, 5, 9, 14, 20);
        check(!h.transitions.isPlaying(), "the hyper jump is over after 24 ticks (0.4 s)");
        check(h.cardTimer - cardAtStart >= 24, "the title card ran all through the jump: no waiting (cardTimer " + cardAtStart + " -> " + h.cardTimer + ")");

        // Keys work straight away: Enter during the jump skips the title card
        GamePanel c = fresh(GamePanel.GameState.DIFFICULTY_SELECT);
        c.startGame(GamePanel.GameMode.LEVEL, GamePanel.Difficulty.EASY);
        tick(c);
        tick(c);
        check(c.transitions.isPlaying(), "still jumping");
        c.getActionMap().get("pressed ENTER").actionPerformed(new java.awt.event.ActionEvent(c, 0, "pressed ENTER"));
        check(c.cardTimer >= GamePanel.CARD_TICKS - GamePanel.CARD_OUT - 1, "Enter during the jump skips the card (cardTimer " + c.cardTimer + ")");

        // 3. Title card -> battle: no transition (the card opens into it)
        for (int i = 0; i < 400 && c.currentState != GamePanel.GameState.PLAYING; i++) tick(c);
        check(c.currentState == GamePanel.GameState.PLAYING, "the title card reaches the battle");
        check(!c.transitions.isPlaying(), "no transition from the title card into the battle");

        // 4. Pause is instant
        c.currentState = GamePanel.GameState.PAUSED;
        tick(c);
        check(!c.transitions.isPlaying(), "pausing has no transition");
        c.currentState = GamePanel.GameState.PLAYING;
        tick(c);
        check(!c.transitions.isPlaying(), "resuming has no transition");

        // 5. Results -> menu: diamond wipe
        GamePanel w = fresh(GamePanel.GameState.MENU);
        w.startGame(GamePanel.GameMode.LEVEL, GamePanel.Difficulty.EASY);
        for (int i = 0; i < 400 && w.currentState != GamePanel.GameState.PLAYING; i++) tick(w);
        for (int i = 0; i < 120; i++) tick(w);
        w.currentState = GamePanel.GameState.MISSION_COMPLETE;
        tick(w);
        check(!w.transitions.isPlaying(), "the battle -> mission complete has no transition (it has its own)");
        for (int i = 0; i < 90; i++) tick(w);
        keep("results before");
        w.returnToMenu();
        tick(w);
        check(w.transitions.covering(), "results -> lobby starts a covering diamond wipe");
        keep("diamond t0");
        play(w, "diamond", 42, 5, 11, 18, 21, 26, 32, 37);
        check(!w.transitions.isPlaying(), "the diamond wipe is over after 40 ticks");

        // 6. Cut scenes are left alone
        GamePanel o = fresh(GamePanel.GameState.OPENING);
        o.startLaunch();
        tick(o);
        check(!o.transitions.isPlaying(), "title screen -> launch has no transition");

        // Contact sheet
        int cols = 5, tw = 320, th = 240, rows = (shots.size() + cols - 1) / cols;
        BufferedImage sheet = new BufferedImage(cols * tw, rows * (th + 22), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = sheet.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
        for (int i = 0; i < shots.size(); i++) {
            int x = (i % cols) * tw, y = (i / cols) * (th + 22);
            g.drawImage(shots.get(i), x, y + 22, tw, th, null);
            g.setColor(Color.WHITE);
            g.drawString(labels.get(i), x + 6, y + 16);
            ImageIO.write(shots.get(i), "png", new File(dir, String.format("%02d_%s.png", i, labels.get(i).replace(' ', '_'))));
        }
        g.dispose();
        ImageIO.write(sheet, "png", new File(dir, "sheet.png"));
        System.out.println(fails == 0 ? "ALL PASSED" : fails + " FAILED");
        System.exit(fails == 0 ? 0 : 1);
    }
}
