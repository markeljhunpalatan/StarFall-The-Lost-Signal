package starlightrescue;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/** The previews in the shortest bay (the Level tab's two rows of tabs) and the tallest (the station between battles). PreviewHeightsTest <dir> */
public class PreviewHeightsTest {
    public static void main(String[] a) throws Exception {
        Shots.requireFolder(a);
        // Level tab: two rows of tabs over the bay; switching to it while pointing restarts the preview at the new size
        GamePanel p = PreviewTest.hangar();
        PreviewTest.point(p, Upgrades.HULL);
        PreviewTest.steps(p, 30);
        p.station.setHangarShip(GamePanel.GameMode.LEVEL, GamePanel.Difficulty.MODERATE);
        PreviewTest.levels(p.hangar, 4, 1, 1, 3, 0, 0);
        Shots.paint(p);
        PreviewTest.steps(p, 150);
        BufferedImage level = Shots.paint(p);
        Shots.check(p.bay.getTop() == HangarBay.TWO_ROWS_TOP, "the Level tab's bay is under two rows of tabs");
        Shots.check(p.preview.showing(), "the preview carries on after the tab switch");

        // The station between battles: no tabs, so the bay is taller
        GamePanel q = new GamePanel();
        q.gameTimer.stop();
        AutopilotTest.maxShip(q.hangar);
        q.hangar.setMaxWeapon(MaxWeapon.NOVA_SWARM);
        q.station.openUpgradeStation(() -> {}, false);
        Shots.paint(q);
        PreviewTest.point(q, Upgrades.CANNONS);
        PreviewTest.steps(q, 90);
        BufferedImage station = Shots.paint(q);
        Shots.check(q.bay.getTop() == HangarBay.BAY_TOP && q.preview.showing(), "the station's taller bay has the preview too");

        BufferedImage both = new BufferedImage(1600, 600, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = both.createGraphics();
        g.drawImage(level, 0, 0, null);
        g.drawImage(station, 800, 0, null);
        g.dispose();
        Shots.save(both.getSubimage(0, 0, 1600, 300), a[0] + "/preview_heights.png");
        System.out.println(Shots.fails == 0 ? "ALL PASSED" : (Shots.fails + " FAILED"));
        System.exit(Shots.fails == 0 ? 0 : 1);
    }
}
