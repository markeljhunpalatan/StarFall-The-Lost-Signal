package starlightrescue;

import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** The opening story: plays on the first launch only, again after a reset, and leads into the title screen. */
public class PrologueTest {

    static int fails = 0;

    static void check(boolean ok, String what) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (!ok) fails++;
    }

    static double brightness(BufferedImage img) {
        long sum = 0;
        for (int y = 0; y < img.getHeight(); y += 4) {
            for (int x = 0; x < img.getWidth(); x += 4) {
                int c = img.getRGB(x, y);
                sum += ((c >> 16) & 255) + ((c >> 8) & 255) + (c & 255);
            }
        }
        return sum / (3.0 * (img.getWidth() / 4) * (img.getHeight() / 4));
    }

    public static void main(String[] a) throws Exception {
        Shots.requireFolder(a);
        File dir = new File(a[0]);
        dir.mkdirs();

        // Tests (no saving) skip it unless asked
        GamePanel quiet = new GamePanel();
        quiet.gameTimer.stop();
        check(quiet.currentState == GamePanel.GameState.OPENING, "tests without -Dstarfall.prologue start on the title screen");

        System.setProperty("starfall.prologue", "true");

        // First launch: the opening story, then the title screen
        GamePanel p = new GamePanel();
        p.gameTimer.stop();
        check(p.currentState == GamePanel.GameState.STORY, "first launch opens on the story");
        check(p.storyPages == Story.PROLOGUE, "it is the prologue");
        check(!p.prologueSeen(), "not marked as seen yet");
        for (int page = 0; page < Story.PROLOGUE.length; page++) {
            for (int i = 0; i < 400 && p.storyChars < Story.PROLOGUE[page].text.length(); i++) p.step();
            for (int i = 0; i < 30; i++) p.step();
            ImageIO.write(ResultShots.paint(p), "png", new File(dir, "prologue_" + (page + 1) + ".png"));
            p.navigation.handleConfirm();
        }
        check(p.currentState == GamePanel.GameState.OPENING, "after the last page: the title screen");
        check(p.prologueSeen(), "marked as seen");
        check("yes".equals(p.saveData.getProperty(GamePanel.PROLOGUE_SEEN)), "the save data remembers it");
        check(p.openingStart == p.frame, "the title screen starts its animation now");
        check(Transition.forChange(GamePanel.GameState.STORY, GamePanel.GameState.OPENING) instanceof Transition.FadeOut,
              "the story fades out into the title");
        double dark = brightness(ResultShots.paint(p));
        for (int i = 0; i < 260; i++) p.step();
        BufferedImage title = ResultShots.paint(p);
        ImageIO.write(title, "png", new File(dir, "title_after.png"));
        double lit = brightness(title);
        System.out.printf("       title brightness: %.1f at its start, %.1f later%n", dark, lit);
        check(dark < 6 && lit > dark + 10, "the title screen fades up from black after the story");

        // Next launch: straight to the title screen
        GamePanel later = new GamePanel();
        later.gameTimer.stop();
        later.saveData.setProperty(GamePanel.PROLOGUE_SEEN, "yes");
        later.openGame();
        check(later.currentState == GamePanel.GameState.OPENING, "a later launch goes straight to the title screen");

        // Esc skips it, and that counts as seen
        GamePanel skip = new GamePanel();
        skip.gameTimer.stop();
        for (int i = 0; i < 20; i++) skip.step();
        skip.navigation.handleEscape();
        check(skip.currentState == GamePanel.GameState.OPENING, "Esc skips to the title screen");
        check(skip.prologueSeen(), "skipping counts as seen");

        // Enter on the title screen still launches into the lobby
        for (int i = 0; i < 230; i++) skip.step();
        skip.navigation.handleConfirm();
        check(skip.currentState == GamePanel.GameState.LAUNCH, "Enter on the title screen launches to the lobby");
        for (int i = 0; i < GamePanel.LAUNCH_TICKS + 5; i++) skip.step();
        check(skip.currentState == GamePanel.GameState.MENU, "and the launch ends in the lobby");

        // A reset clears it: the story plays again the next time
        skip.saves.resetSaveData();
        check(!skip.prologueSeen(), "a reset forgets it");
        skip.openGame();
        check(skip.currentState == GamePanel.GameState.STORY && skip.storyPages == Story.PROLOGUE, "so the next opening plays the story again");

        System.out.println(fails == 0 ? "ALL PASSED" : fails + " FAILED");
        System.exit(fails == 0 ? 0 : 1);
    }
}
