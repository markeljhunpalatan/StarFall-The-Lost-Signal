package starlightrescue;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Shared helpers for the change tests: start a battle, paint a frame, save it, crop and zoom. */
public class Shots {

    static int fails = 0;

    /**
     * Every test is started by RunTests (test/run-tests.sh), which gives it a folder for its
     * pictures and switches saving and sound off. Started any other way (the Run button in an
     * editor, for example) it would have no folder, and could save over your real progress:
     * so it says how to play the game or run the tests instead, and stops.
     */
    static void requireFolder(String[] args) {
        if (args.length == 0) {
            System.out.println("This is one of the game's tests, not the game itself.");
            System.out.println("  To play: run starlightrescue.SpaceShooter (in VS Code: Run and Debug > \"Play StarFall\", or F5).");
            System.out.println("  To run the tests: test/run-tests.sh from the project folder (test\\run-tests.bat on Windows).");
            System.exit(1);
        }
    }

    static void check(boolean ok, String what) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (!ok) fails++;
    }

    static GamePanel battle(GamePanel.GameMode mode, GamePanel.Difficulty difficulty) {
        GamePanel p = new GamePanel();
        p.gameTimer.stop();
        p.startGame(mode, difficulty);
        p.skipTitleCard();
        for (int i = 0; i < 300 && p.currentState != GamePanel.GameState.PLAYING; i++) p.step();
        return p;
    }

    static BufferedImage paint(GamePanel p) {
        BufferedImage img = new BufferedImage(GamePanel.SCREEN_WIDTH, GamePanel.SCREEN_HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        p.screens.paint(g);
        g.dispose();
        return img;
    }

    static void save(BufferedImage img, String file) throws Exception {
        ImageIO.write(img, "png", new File(file));
    }

    static BufferedImage zoom(BufferedImage src, int x, int y, int w, int h, int scale) {
        BufferedImage out = new BufferedImage(w * scale, h * scale, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.drawImage(src.getSubimage(x, y, w, h), 0, 0, w * scale, h * scale, null);
        g.dispose();
        return out;
    }
}
