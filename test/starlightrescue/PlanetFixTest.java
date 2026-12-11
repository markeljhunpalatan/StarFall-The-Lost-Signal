package starlightrescue;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;

/** Planet creatures don't get stuck, and the blaster auto-aims. PlanetFixTest <dir> */
public class PlanetFixTest {

    static GamePanel land(int choice) {
        GamePanel s = new GamePanel();
        s.gameTimer.stop();
        s.expeditionFlow.startExpedition(false);
        s.expeditionFlow.openRadar();
        s.expedition.current = s.expedition.choices[choice];
        s.expeditionFlow.landOnPlanet();
        for (int i = 0; i < 600 && s.planetLevel.phase != PlanetLevel.Phase.EXPLORE; i++) s.step();
        s.planetLevel.explorer.health = 1_000_000;
        if (briefShot != null) {
            PlanetLevel pl = s.planetLevel;
            Shots.check(pl.briefing, "touching down opens the controls card");
            int tick0 = pl.tick;
            double x0 = pl.explorer.x;
            pl.explorer.right = true;
            for (int i = 0; i < 30; i++) s.step();
            pl.explorer.right = false;
            Shots.check(pl.tick == tick0 && pl.explorer.x == x0, "the planet waits while the card is up");
            try { Shots.save(Shots.paint(s), briefShot); } catch (Exception e) { throw new RuntimeException(e); }
            s.navigation.handleConfirm();
            Shots.check(!pl.briefing, "ENTER closes it");
            briefShot = null;
        }
        for (int i = 0; i < 20 && s.planetLevel.briefing; i++) s.step();
        s.planetLevel.closeBriefing();
        return s;
    }

    static String briefShot;

    static int dir(Critter c) throws Exception {
        Field f = Critter.class.getDeclaredField("dir");
        f.setAccessible(true);
        return f.getInt(c);
    }

    /** Puts the pilot at x on the ground, and the camera with them. */
    static void pilotAt(GamePanel s, double x) {
        PlanetLevel pl = s.planetLevel;
        pl.explorer.x = pl.terrain.safeSpot(x, pl.explorer.w);
        pl.explorer.y = pl.terrain.topAt(pl.explorer.centerX()) - pl.explorer.h;
    }

    static Critter only(GamePanel s, Critter.Kind kind, double x) {
        PlanetLevel pl = s.planetLevel;
        pl.critters.clear();
        pl.shots.clear();
        return pl.spawnCritter(kind, x);
    }

    public static void main(String[] a) throws Exception {
        Shots.requireFolder(a);
        String dir = a[0];
        briefShot = dir + "/briefing.png";

        // ----- Spawning: never half in a pool -----
        int bad = 0, total = 0;
        for (int planet = 0; planet < 3; planet++) {
            GamePanel s = land(planet);
            PlanetLevel pl = s.planetLevel;
            for (int x = 300; x < pl.terrain.arenaX - 100; x += 37) {
                Critter c = pl.spawnCritter(Critter.Kind.BRUTE, x);
                total++;
                if (!pl.terrain.standable(c.x, c.w) || pl.terrain.inPool(c.bounds())) bad++;
            }
        }
        Shots.check(bad == 0, "creatures always spawn on solid ground (" + bad + " of " + total + " bad)");

        // ----- A crawler at a pool, with the pilot across it: it must not jitter at the edge -----
        GamePanel s = land(0);
        PlanetLevel pl = s.planetLevel;
        Terrain t = pl.terrain;
        int poolX = -1;
        for (int x = 600; x < t.arenaX - 300; x += Terrain.TILE) {
            if (t.poolAt(x) && !t.poolAt(x - Terrain.TILE)) { poolX = x; break; }
        }
        if (poolX < 0) {
            Shots.check(false, "found no pool on planet 0");
        } else {
            int poolEnd = poolX;
            while (t.poolAt(poolEnd)) poolEnd += Terrain.TILE;
            Critter c = only(s, Critter.Kind.CRAWLER, poolX - 60);
            pilotAt(s, poolEnd + 60);
            int flips = 0, last = dir(c);
            double minX = c.x, maxX = c.x;
            for (int i = 0; i < 600; i++) {
                pl.explorer.x = t.safeSpot(poolEnd + 60, pl.explorer.w);     // the pilot stays put across the pool
                s.step();
                if (!pl.critters.contains(c)) break;
                if (dir(c) != last) { flips++; last = dir(c); }
                minX = Math.min(minX, c.x); maxX = Math.max(maxX, c.x);
            }
            Shots.check(flips < 30, "crawler at a pool edge turns a few times, not every tick (" + flips + " turns in 10 s)");
            Shots.check(maxX - minX > 40, "and it keeps moving about (" + (int) (maxX - minX) + " px)");
            Shots.check(!t.inPool(c.bounds()), "and it is not in the pool");
        }

        // ----- A crawler on a ledge, nobody near: it walks along it -----
        s = land(1);
        pl = s.planetLevel;
        t = pl.terrain;
        Rectangle ledge = null;
        for (Rectangle r : t.platforms) if (r.x > 500 && r.width >= 64) { ledge = r; break; }
        if (ledge == null) {
            Shots.check(true, "no wide ledge on planet 1 (skipped)");
        } else {
            Critter c = only(s, Critter.Kind.CRAWLER, ledge.x + ledge.width / 2.0);
            c.y = ledge.y - c.h;
            pilotAt(s, ledge.x + ledge.width / 2.0 - 470);
            int flips = 0, last = dir(c);
            double minX = c.x, maxX = c.x;
            for (int i = 0; i < 400; i++) {
                s.step();
                if (dir(c) != last) { flips++; last = dir(c); }
                minX = Math.min(minX, c.x); maxX = Math.max(maxX, c.x);
            }
            double room = Math.min(30, ledge.width - c.w - 16);
            Shots.check(flips < 40, "crawler on a ledge does not flip back and forth every tick (" + flips + " turns in 400 ticks)");
            Shots.check(maxX - minX >= room, "and it walks along the ledge (" + (int) (maxX - minX) + " of " + (int) room + " px)");
        }

        // ----- A crawler dropped in a pool scrambles out to the bank -----
        s = land(0);
        pl = s.planetLevel;
        t = pl.terrain;
        if (poolX > 0) {
            Critter c = only(s, Critter.Kind.BRUTE, 0);
            c.x = poolX + 4;
            c.y = t.topAt(poolX + 4) - c.h;
            c.health = 100000;
            pilotAt(s, poolX - 200);
            boolean out = false;
            for (int i = 0; i < 180 && !out; i++) {
                s.step();
                out = !t.inPool(c.bounds()) && c.onGround;
            }
            Shots.check(out, "a creature in a pool climbs out within 3 s");
        }

        // ----- Auto-aim: the blaster locks on to the creature in front -----
        s = land(2);
        pl = s.planetLevel;
        t = pl.terrain;
        pilotAt(s, 700);
        Critter target = only(s, Critter.Kind.BRUTE, pl.explorer.x + 220);
        target.health = 100000;
        pl.explorer.facingRight = true;
        pl.explorer.aiming = false;
        for (int i = 0; i < 20; i++) s.step();
        Shots.check(pl.explorer.autoTarget() == target, "auto-aim locks on to the creature ahead");
        double want = Math.atan2(target.aimY() - pl.explorer.gunY(), target.aimX() - pl.explorer.gunX());
        Shots.check(Math.abs(pl.explorer.aimAngle() - want) < 0.15, "and the blaster points at it");
        int before = target.health;
        pl.explorer.fire = true;
        for (int i = 0; i < 90; i++) s.step();
        pl.explorer.fire = false;
        Shots.check(target.health < before, "shots fired without the mouse hit it (" + (before - target.health) + " damage)");
        BufferedImage img = Shots.paint(s);
        Shots.save(img, dir + "/autoaim.png");
        int ex = (int) Math.round(pl.explorer.centerX() - pl.camX);
        Shots.save(Shots.zoom(img, Math.max(0, ex - 60), Math.max(0, (int) pl.explorer.y - 120), 360, 200, 2), dir + "/autoaim_zoom.png");

        pl.explorer.aiming = true;
        pl.explorer.aimX = pl.explorer.centerX() + 100;
        pl.explorer.aimY = pl.explorer.y - 200;
        s.step();
        Shots.check(pl.explorer.autoTarget() == null, "the mouse takes over the aim");

        System.out.println("fails " + Shots.fails);
        System.exit(Shots.fails == 0 ? 0 : 1);
    }
}
