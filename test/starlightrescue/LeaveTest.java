package starlightrescue;

import java.io.File;
import java.lang.reflect.Field;
import javax.imageio.ImageIO;

/** The background follows the last planet you reached, even if you left without landing. LeaveTest <dir> */
public class LeaveTest {
    static int failures = 0;
    static void check(boolean ok, String what) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (!ok) failures++;
    }
    static Object field(Object o, String name) throws Exception {
        Field f = SpaceBackground.class.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(o);
    }
    static void shot(GamePanel p, String dir, String name) throws Exception {
        ImageIO.write(ResultShots.paint(p), "png", new File(dir, name + ".png"));
    }
    /** Picks a radar planet that is not her ship (so LEAVE is offered). */
    static Planet pickNotHer(GamePanel p) {
        for (int i = 0; i < Expedition.CHOICES; i++) {
            p.expeditionFlow.selectRadarPlanet(i);
            if (!p.expedition.selectedPlanet().herShip) return p.expedition.selectedPlanet();
        }
        return null;
    }
    static void flyAndScan(GamePanel p) {
        p.expeditionFlow.launchFlight();
        p.skipTitleCard();
        for (int i = 0; i < 20; i++) p.step();
        p.continueAfterMission();
        for (int i = 0; i < ExpeditionScreens.SCAN_TICKS + 5; i++) p.step();
    }

    public static void main(String[] a) throws Exception {
        Shots.requireFolder(a);
        String dir = a[0];
        GamePanel p = new GamePanel();
        p.gameTimer.stop();
        p.expeditionFlow.startExpedition(false);
        check(p.currentState == GamePanel.GameState.UPGRADE, "an expedition starts at the upgrade station");
        p.station.finishUpgradeStation();
        for (int i = 0; i < 10; i++) p.step();

        check(field(p.background, "leftBehind") == null, "first radar: Earth behind it");

        Planet first = pickNotHer(p);
        flyAndScan(p);
        check(p.currentState == GamePanel.GameState.SCAN && p.expeditionFlow.scanDone(), "in orbit of " + first.name + ", scan done");
        check(p.expedition.planetsLanded == 0, "never landed");

        // LEAVE without landing
        p.mouse.handleClick(Layout.SCAN_LEAVE.x + 20, Layout.SCAN_LEAVE.y + 20);
        check(p.currentState == GamePanel.GameState.UPGRADE, "LEAVE: the upgrade station between sectors");
        p.station.finishUpgradeStation();
        check(p.currentState == GamePanel.GameState.RADAR, "SET COURSE: back to the radar");
        check(field(p.background, "leftBehind") == first, "radar shows " + first.name + " behind it, not Earth");
        for (int i = 0; i < 30; i++) p.step();
        shot(p, dir, "radar_after_leave");

        Planet second = pickNotHer(p);
        p.expeditionFlow.launchFlight();
        check(field(p.background, "leftBehind") == first, "flight: " + first.name + " falls behind");
        check(field(p.background, "ahead") == second, "flight: " + second.name + " ahead");
        p.skipTitleCard();
        for (int i = 0; i < 40; i++) { p.damageCooldown = 1_000_000; p.step(); }
        shot(p, dir, "flight2_start");
        for (int i = 0; i < 600; i++) { p.damageCooldown = 1_000_000; p.step(); }
        shot(p, dir, "flight2_later");

        // And the next one: leaving the second planet puts it behind you
        p.continueAfterMission();
        for (int i = 0; i < ExpeditionScreens.SCAN_TICKS + 5; i++) p.step();
        p.mouse.handleClick(Layout.SCAN_LEAVE.x + 20, Layout.SCAN_LEAVE.y + 20);
        p.station.finishUpgradeStation();
        check(field(p.background, "leftBehind") == second, "next radar: " + second.name + " behind it");

        System.out.println(failures == 0 ? "ALL PASSED" : failures + " FAILED");
    }
}
