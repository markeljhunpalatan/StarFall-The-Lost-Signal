package starlightrescue;

/**
 * Leaving a planet: the pilot always reaches his ship before its engines light, however hard
 * the wind blows, even caught in a web, wherever he stands. TakeoffTest <dir>
 */
public class TakeoffTest {

    static int fails = 0;

    static void check(boolean ok, String what) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (!ok) {
            fails++;
        }
    }

    /** A game on a planet that isn't hers, with the pilot down on the ground. */
    static GamePanel onPlanet() {

        GamePanel g = new GamePanel();
        g.gameTimer.stop();
        g.expeditionFlow.startExpedition(false);
        g.station.finishUpgradeStation();
        for (int i = 0; i < Expedition.CHOICES; i++) {
            g.expeditionFlow.selectRadarPlanet(i);
            if (!g.expedition.selectedPlanet().herShip) {
                break;
            }
        }
        g.expedition.current = g.expedition.selectedPlanet();
        g.expeditionFlow.landOnPlanet();
        for (int i = 0; i < 240; i++) {
            g.step();
        }
        return g;
    }

    /** The tick he climbs aboard (or -1 if he never does before the engines light). */
    static int boardingTick(double screenX, double wind, boolean webbed) {

        GamePanel g = onPlanet();
        PlanetLevel lv = g.planetLevel;
        Explorer e = lv.explorer;
        e.x = lv.camX + screenX - (e.centerX() - e.x);
        e.vx = 0;
        if (webbed) {
            e.entangle(10_000);
        }

        g.expeditionFlow.takeOff();
        lv.wind = wind;
        for (int i = 0; i < PlanetTakeoff.BOARD_END; i++) {
            boolean before = e.hidden;
            g.step();
            if (!before && e.hidden) {
                check(Math.abs(lv.wind - wind) < 1e-9, "  (the weather keeps its wind: " + lv.wind + ")");
                return g.takeoffTick;
            }
        }
        return -1;
    }

    public static void main(String[] a) {
        Shots.requireFolder(a);

        int latest = 0;
        for (double x : new double[]{140, 400, 660}) {
            for (double wind : new double[]{-2.5, 0, 2.5}) {
                for (boolean webbed : new boolean[]{false, true}) {
                    int t = boardingTick(x, wind, webbed);
                    String what = "standing at " + (int) x + ", wind " + wind + (webbed ? ", in a web" : "");
                    check(t > 0 && t < PlanetTakeoff.BOARD_END - 10, what + ": aboard at tick " + t
                          + " (the engines light at " + PlanetTakeoff.BOARD_END + ")");
                    latest = Math.max(latest, t);
                }
            }
        }
        System.out.println("  (the latest boarding: tick " + latest + ")");

        System.out.println(fails == 0 ? "ALL PASSED" : fails + " FAILED");
        System.exit(fails == 0 ? 0 : 1);
    }
}
