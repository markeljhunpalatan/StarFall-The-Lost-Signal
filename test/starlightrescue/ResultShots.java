package starlightrescue;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

/** Test helpers: paint the game into a picture, and start a battle in any mode. */
public class ResultShots {

    /** The whole screen as the player would see it now. */
    static BufferedImage paint(GamePanel p) {
        BufferedImage img = new BufferedImage(800, 600, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        p.screens.paint(g);
        g.dispose();
        return img;
    }

    /** A battle under way in this mode (mission is the Adventure mission to play), with the ship settled in. */
    static GamePanel battle(GamePanel.GameMode mode, GamePanel.Difficulty d, int mission) {
        GamePanel p = new GamePanel();
        p.gameTimer.stop();
        if (mode == GamePanel.GameMode.LEVEL) {
            p.currentState = GamePanel.GameState.DIFFICULTY_SELECT;
            p.rounds.openLevelStation(d);
            p.station.finishUpgradeStation();
        } else {
            p.startGame(mode, d);
            if (mode == GamePanel.GameMode.ADVENTURE) {
                p.startMission(mission);
            }
        }
        p.currentState = GamePanel.GameState.PLAYING;
        for (int i = 0; i < 200; i++) {
            p.damageCooldown = 1_000_000;
            p.step();
            p.currentState = GamePanel.GameState.PLAYING;
        }
        p.damageCooldown = 0;
        p.player.setBlinking(false);
        return p;
    }
}
