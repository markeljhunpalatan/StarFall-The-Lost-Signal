package starlightrescue;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/**
 * Plays a transition (see Transition) whenever the game changes screen.
 *
 * Nothing has to ask for one: just before each frame is painted, this compares the game's
 * state with the state it painted last time. When they differ, it keeps a copy of the last
 * picture of the old screen, picks the transition for that change, and draws it over the
 * new screen until it ends.
 *
 * Tests can switch transitions off with  -Dstarfall.notransitions=true
 */
final class Transitions {

    static final boolean OFF = Boolean.getBoolean("starfall.notransitions");

    private final GamePanel game;

    private BufferedImage before;                // the last picture of the screen that was left
    private GamePanel.GameState shown;           // the state painted last frame
    private Transition playing;                  // the transition on screen, or null
    private int startFrame;                      // the game's frame count when it started

    Transitions(GamePanel game) {
        this.game = game;
    }

    /** Called just before a frame is painted, while the picture still holds the last frame. */
    void beforePaint(BufferedImage lastFrame) {

        GamePanel.GameState now = game.currentState;

        if (!OFF && shown != null && now != shown && lastFrame != null) {
            Transition next = Transition.forChange(shown, now, game.background.scene());
            if (next != null) {
                if (before == null) {
                    before = new BufferedImage(Transition.W, Transition.H, BufferedImage.TYPE_INT_RGB);
                }
                Graphics2D g = before.createGraphics();
                g.drawImage(lastFrame, 0, 0, null);
                g.dispose();

                playing = next;
                startFrame = game.frame;
                if (next.sound() != null) {
                    game.sound.play(next.sound());
                }
            }
        }
        shown = now;

        if (playing != null && tick() >= playing.length) {
            playing = null;
        }
    }

    /** Draws the transition (if one is playing) over the frame that has just been painted. */
    void paintOver(Graphics2D g) {
        if (playing != null) {
            playing.draw(g, before, Math.max(0, Math.min(tick(), playing.length - 1)));
        }
    }

    /** True while the old screen is still being covered: the new screen waits, and input is ignored. */
    boolean covering() {
        return playing != null && tick() < playing.coverTicks;
    }

    /** True while any transition is on screen. */
    boolean isPlaying() {
        return playing != null;
    }

    private int tick() {
        return game.frame - startFrame;
    }
}
