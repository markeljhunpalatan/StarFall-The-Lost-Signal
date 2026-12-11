package starlightrescue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/** The background planets turn and drift on loops, whatever the mission's progress. OrbitTest <dir> */
public class OrbitTest {

    static BufferedImage shot(SpaceBackground b, double progress) {
        BufferedImage img = new BufferedImage(800, 600, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        b.draw(g, progress);
        g.dispose();
        return img;
    }

    static int diff(BufferedImage a, BufferedImage b, int x0, int y0, int w, int h) {
        int n = 0;
        for (int y = y0; y < y0 + h; y++) for (int x = x0; x < x0 + w; x++) if (a.getRGB(x, y) != b.getRGB(x, y)) n++;
        return n;
    }

    static void advance(SpaceBackground b, int ticks) { for (int i = 0; i < ticks; i++) b.update(); }

    static void ready(SpaceBackground b) throws Exception {
        for (int i = 0; i < 400; i++) { b.update(); Thread.sleep(20); }
    }

    public static void main(String[] a) throws Exception {
        Shots.requireFolder(a);
        String dir = a[0];
        Planet[] worlds = {new Planet(11, 2, false), new Planet(23, 3, false), new Planet(37, 1, false)};

        BufferedImage sheet = new BufferedImage(800 * 3 / 2, 600 * 4 / 2, BufferedImage.TYPE_INT_RGB);
        Graphics2D sg = sheet.createGraphics();
        SpaceBackground.Scene[] scenes = {SpaceBackground.Scene.EARTH, SpaceBackground.Scene.DEEP_SPACE, SpaceBackground.Scene.ALIEN_SPACE, SpaceBackground.Scene.ALIEN_SPACE};
        for (int s = 0; s < scenes.length; s++) {
            SpaceBackground b = new SpaceBackground(800, 600);
            b.setScene(scenes[s]);
            if (s == 3) b.setWorlds(worlds[0], worlds[1]); else if (s == 2) b.setWorlds(null, worlds[2]);
            b.setSky(scenes[s] == SpaceBackground.Scene.ALIEN_SPACE ? SkyArt.Style.NEBULA : SkyArt.Style.LANDMARKS);
            ready(b);
            BufferedImage early = shot(b, 0.0);
            BufferedImage lateProgress = shot(b, 1.0);
            // The planets no longer slide with progress: away from the world ahead, nothing moves
            Shots.check(diff(early, lateProgress, 0, 300, 300, 300) == 0, scenes[s] + ": the bottom-left world is the same at any progress");
            for (int k = 0; k < 3; k++) {
                BufferedImage img = shot(b, 0.4);
                sg.drawImage(img, k * 400, s * 300, 400, 300, null);
                if (k == 0) {
                    BufferedImage later = null;
                    advance(b, 600);
                    later = shot(b, 0.4);
                    int moved = diff(img, later, 0, 300, 300, 300);
                    Shots.check(moved > 200, scenes[s] + ": ten seconds on, the world at the bottom left has turned or moved (" + moved + " px)");
                    advance(b, 2400);
                } else {
                    advance(b, 3000);
                }
            }
            if (s == 0) Shots.save(shot(b, 0.4), dir + "/orbit_earth_full.png");
            if (s == 1) Shots.save(shot(b, 0.4), dir + "/orbit_deep_full.png");
            if (s == 3) Shots.save(shot(b, 0.4), dir + "/orbit_alien_full.png");

            // Cost of a frame
            long t0 = System.nanoTime();
            for (int i = 0; i < 300; i++) { b.update(); shot(b, 0.4); }
            double ms = (System.nanoTime() - t0) / 300 / 1e6;
            System.out.printf("  %s: %.2f ms a frame (with the stars and sky)%n", scenes[s], ms);
        }
        sg.dispose();
        Shots.save(sheet, dir + "/orbit_sheet.png");
        System.out.println("fails " + Shots.fails);
        System.exit(Shots.fails == 0 ? 0 : 1);
    }
}
