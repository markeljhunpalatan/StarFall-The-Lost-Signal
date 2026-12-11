package starlightrescue;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

/** The Expedition's ending (take-off, wormhole, home) and the Adventure ending where she is not in the pod. FinaleTest <dir> */
public class FinaleTest {

    static String dir;
    static int failures = 0;
    static List<BufferedImage> shots = new ArrayList<>();

    static void check(boolean ok, String what) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (!ok) failures++;
    }

    static void shot(GamePanel p, String name) throws Exception {
        BufferedImage img = ResultShots.paint(p);
        ImageIO.write(img, "png", new File(dir, "fin_" + name + ".png"));
        shots.add(img);
    }

    static void steps(GamePanel p, int n) {
        for (int i = 0; i < n; i++) p.step();
    }

    public static void main(String[] a) throws Exception {
        Shots.requireFolder(a);
        dir = a[0];

        // --- Expedition: find her, then the ending ---
        GamePanel h = new GamePanel();
        h.gameTimer.stop();
        h.expeditionFlow.startExpedition(false);
        h.expedition.lastVisited = new Planet(99, 2, false);
        h.expedition.current = new Planet(4242, 4, true);
        h.expeditionFlow.landOnPlanet();
        for (int i = 0; i < 16000 && h.currentState == GamePanel.GameState.PLANET; i++) {
            if (h.planetLevel.phase != PlanetLevel.Phase.DONE) ExpeditionTest.bot(h, i, true);
            h.step();
        }
        check(h.currentState == GamePanel.GameState.STORY, "her ship: the reunion story");
        check(h.storyPages == Story.EXPEDITION_FOUND, "it is the EXPEDITION_FOUND story");
        h.finishStory();
        check(h.currentState == GamePanel.GameState.FINALE, "then the take-off scene");
        check(h.planetLevel.cinematic, "the planet is in cinematic mode");
        int[] at = {40, 100, 150, 185, 240, 300, 360, 450, 500, 560};
        int done = 0;
        for (int t : at) {
            steps(h, t - done);
            done = t;
            shot(h, "finale_" + t + "_" + ExpeditionFinale.part(h.finaleTick).replace(' ', '_'));
            if (t == 240) check(h.planetLevel.explorer.hidden, "the pilot is aboard by lift-off");
        }
        steps(h, ExpeditionFinale.TOTAL - done + 2);
        check(h.currentState == GamePanel.GameState.WARP, "then into the wormhole's tunnel");
        check(h.warpPassenger == WormholeWarp.Passenger.ABOARD, "she is aboard (no pod in tow)");
        check(h.warpTick >= WormholeWarp.APPROACH_END, "the warp starts in the tunnel");
        steps(h, 60);
        shot(h, "warp_tunnel_aboard");
        steps(h, WormholeWarp.TOTAL - h.warpTick - 30);
        shot(h, "warp_home_aboard");
        steps(h, 40);
        check(h.currentState == GamePanel.GameState.STORY && h.storyPages == Story.EXPEDITION_HOME, "home: the last pages");
        steps(h, 200);
        shot(h, "home_story");
        h.finishStory();
        check(h.currentState == GamePanel.GameState.VICTORY, "the end");
        steps(h, 100);
        shot(h, "expedition_victory");

        // skipping the ending
        GamePanel k = new GamePanel();
        k.gameTimer.stop();
        k.expeditionFlow.startExpedition(false);
        k.expedition.current = new Planet(4242, 4, true);
        k.expeditionFlow.landOnPlanet();
        k.expeditionFlow.startFinale();
        steps(k, 20);
        k.mouse.handleClick(400, 300);
        check(k.currentState == GamePanel.GameState.WARP, "a click skips the take-off scene");

        // --- Adventure: she is not in the pod ---
        GamePanel p = new GamePanel();
        p.gameTimer.stop();
        p.startGame(GamePanel.GameMode.ADVENTURE, GamePanel.Difficulty.MODERATE);
        p.finishStory();
        check(p.adventureFoundHer, "a new adventure: she is to be found");
        p.herMissingChance = 100;
        p.startMission(2);
        p.continueAfterMission();
        check(!p.adventureFoundHer, "chance 100%: the pod is empty");
        check(p.storyPages == Story.AFTER_MISSION_ALONE[2], "the empty-pod story plays");
        p.storyPageIndex = 1;
        steps(p, 260);
        shot(p, "adventure_empty_pod");
        p.finishStory();
        check(p.currentState == GamePanel.GameState.UPGRADE, "then the upgrade station as usual");
        p.startMission(3);
        p.skipTitleCard();
        String said = null;
        for (int i = 0; i < 200 && said == null; i++) {
            p.step();
            if (p.radioTimer > 0) said = p.radioText;
        }
        check(said != null && said.contains("only way home"), "the wormhole radio line changes: " + said);
        p.continueAfterMission();
        check(p.currentState == GamePanel.GameState.WARP && p.warpPassenger == WormholeWarp.Passenger.ALONE, "the warp: alone, no pod");
        steps(p, 70);
        shot(p, "warp_alone");
        p.finishWarp();
        check(p.storyPages == Story.AFTER_MISSION_ALONE[3], "the alone ending story");
        p.storyPageIndex = 2;
        steps(p, 260);
        shot(p, "adventure_alone_end_page");
        p.finishStory();
        steps(p, 100);
        shot(p, "adventure_alone_victory");

        // --- Adventure: she is in the pod (chance 0) ---
        GamePanel q = new GamePanel();
        q.gameTimer.stop();
        q.startGame(GamePanel.GameMode.ADVENTURE, GamePanel.Difficulty.MODERATE);
        q.finishStory();
        q.herMissingChance = 0;
        q.startMission(2);
        q.continueAfterMission();
        check(q.adventureFoundHer && q.storyPages == Story.AFTER_MISSION[2], "chance 0%: she is in the pod, the usual story");
        q.finishStory();
        q.startMission(3);
        q.continueAfterMission();
        check(q.warpPassenger == WormholeWarp.Passenger.POD, "the usual warp, towing her pod");

        // The chance really is a chance
        int missing = 0;
        for (int i = 0; i < 400; i++) {
            GamePanel r = q;
            r.herMissingChance = 30;
            r.adventureFoundHer = true;
            r.selectedMode = GamePanel.GameMode.ADVENTURE;
            r.startMission(2);
            r.continueAfterMission();
            if (!r.adventureFoundHer) missing++;
        }
        check(missing > 70 && missing < 170, "about 30% of the time she is missing (" + missing + " / 400)");

        int cols = 4;
        int rows = (shots.size() + cols - 1) / cols;
        BufferedImage sheet = new BufferedImage(cols * 400, rows * 300, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = sheet.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        for (int i = 0; i < shots.size(); i++) g.drawImage(shots.get(i), (i % cols) * 400, (i / cols) * 300, 400, 300, null);
        g.dispose();
        ImageIO.write(sheet, "png", new File(dir, "fin_sheet.png"));

        System.out.println(failures == 0 ? "ALL PASSED" : failures + " FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }
}
