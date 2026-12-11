package starlightrescue;

import java.lang.reflect.Field;

/** Putting the laser away, and the solar flare forecast. LaserFlareTest <dir> */
public class LaserFlareTest {

    public static void main(String[] a) throws Exception {
        Shots.requireFolder(a);
        String dir = a[0];

        GamePanel p = Shots.battle(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.MODERATE);
        System.out.println("  state " + p.currentState);
        p.laserTimer = GamePanel.LASER_TICKS;
        AutopilotTest.key(p, "pressed C");
        Shots.check(p.laserTimer == 0, "C puts the laser away");
        p.ammo = 3;
        p.laserTimer = GamePanel.LASER_TICKS;
        AutopilotTest.key(p, "pressed R");
        Shots.check(p.laserTimer == 0 && p.reloadTimer == 0, "R puts the laser away (and does not reload)");
        AutopilotTest.key(p, "pressed R");
        Shots.check(p.reloadTimer > 0, "R reloads again once the laser is gone");

        // ----- The forecast -----
        GamePanel f = Shots.battle(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.HARD);
        f.enemies.clear();
        f.flares.flare = null;
        f.warningTimer = 0;
        Field next = FlareDirector.class.getDeclaredField("nextIn");
        next.setAccessible(true);
        next.setInt(f.flares, FlareDirector.FORECAST_TICKS + 1);
        f.flares.update();
        f.flares.update();
        Shots.check(f.flares.forecasting() && f.flares.nextStar != null, "five seconds ahead, the forecast shows");
        SolarFlare.Star star = f.flares.nextStar;
        Shots.check(f.flares.forecastSeconds() == 5, "it counts down from 5 (" + f.flares.forecastSeconds() + ")");
        Shots.save(Shots.paint(f), dir + "/flare_forecast.png");
        for (int i = 0; i < FlareDirector.FORECAST_TICKS + 5 && f.flares.flare == null; i++) f.flares.update();
        Shots.check(f.flares.flare != null && f.flares.flare.star == star, "the flare that comes is the forecast one");
        Shots.check(!f.flares.forecasting(), "the forecast gives way to the warning");
        for (int i = 0; i < 40; i++) f.flares.update();
        Shots.save(Shots.paint(f), dir + "/flare_warning.png");
        Shots.check(f.flares.counterTip().length() > 10, "the tip: " + f.flares.counterTip());
        f.upgrades.restoreLevels(new int[]{1, 1, 6, 0, 0, 0});
        Shots.check(f.flares.counterTip().contains("Boost"), "with a boost the tip says boost: " + f.flares.counterTip());

        System.out.println("fails " + Shots.fails);
        System.exit(Shots.fails == 0 ? 0 : 1);
    }
}
