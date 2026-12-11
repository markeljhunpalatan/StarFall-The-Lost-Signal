package starlightrescue;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Shared helpers for the change tests: start a battle, paint a frame, save it, crop and zoom. */
public class Shots {

    static int fails = 0;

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
