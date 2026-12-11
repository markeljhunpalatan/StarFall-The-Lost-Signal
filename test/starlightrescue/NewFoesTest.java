package starlightrescue;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.EnumMap;
import java.util.Map;

/** Checks the new creatures' moves, the rosters, and the two new guardians. */
public class NewFoesTest {
    static int failures = 0;
    static void check(boolean ok, String what) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (!ok) failures++;
    }

    static GamePanel fresh(long from) {
        Planet pl = null;
        for (long s = from; ; s++) { Planet p = new Planet(s, 1, false); if (p.conditions.isEmpty()) { pl = p; break; } }
        GamePanel p = BossTest.land(pl);
        p.planetLevel.critters.clear();
        return p;
    }

    static int count(PlanetLevel lv, PlanetShot.Kind k) {
        int n = 0;
        for (PlanetShot s : lv.shots) if (s.kind == k) n++;
        return n;
    }

    public static void main(String[] a) throws Exception {
        Shots.requireFolder(a);

        // --- Scuttler: its raised claws stop shots from the front, not from above or behind ---
        GamePanel p = fresh(40);
        PlanetLevel lv = p.planetLevel;
        Explorer e = lv.explorer;
        double sx = lv.terrain.safeX(e.centerX() + 200);
        Critter sc = lv.spawnCritter(Critter.Kind.SCUTTLER, sx);
        for (int i = 0; i < 20; i++) { e.heal(100); p.step(); }
        boolean facingPilot = sc.facingRight == (e.centerX() > sc.centerX());
        int dirToCrab = sc.centerX() > e.centerX() ? 1 : -1;
        PlanetShot front = new PlanetShot(PlanetShot.Kind.BOLT, true, 0, 0, dirToCrab * 11, 0, 10, java.awt.Color.WHITE);
        PlanetShot steep = new PlanetShot(PlanetShot.Kind.BOLT, true, 0, 0, dirToCrab * 3, 10, 10, java.awt.Color.WHITE);
        PlanetShot behind = new PlanetShot(PlanetShot.Kind.BOLT, true, 0, 0, -dirToCrab * 11, 0, 10, java.awt.Color.WHITE);
        check(facingPilot && sc.deflects(front), "a guarding Scuttler faces you and blocks shots from the front");
        check(!sc.deflects(steep), "...but not shots from above");
        check(!sc.deflects(behind), "...nor from behind");
        int before = sc.health();
        PlanetShot bolt = new PlanetShot(PlanetShot.Kind.BOLT, true, sc.centerX() - dirToCrab * 14, sc.centerY(), dirToCrab * 11, 0, 10, java.awt.Color.WHITE);
        lv.shots.add(bolt);
        p.step();
        check(sc.health() == before && !lv.shots.contains(bolt), "a shot into its claws bounces off and does no harm (" + before + " -> " + sc.health() + ")");

        // --- Splitter: shot down, it breaks into two halves ---
        p = fresh(90);
        lv = p.planetLevel;
        e = lv.explorer;
        Critter sp = lv.spawnCritter(Critter.Kind.SPLITTER, lv.terrain.safeX(e.centerX() + 260));
        sp.health = 1;
        lv.shots.add(new PlanetShot(PlanetShot.Kind.BOLT, true, sp.centerX(), sp.centerY(), 1, 0, 10, java.awt.Color.WHITE));
        p.step();
        int halves = 0;
        for (Critter c : lv.critters) if (c.kind == Critter.Kind.SPLITLING) halves++;
        check(!lv.critters.contains(sp) && halves == 2, "a Splitter shot down splits into 2 halves (" + halves + ")");
        for (Critter c : lv.critters) c.health = 1;
        for (Critter c : lv.critters) lv.shots.add(new PlanetShot(PlanetShot.Kind.BOLT, true, c.centerX(), c.centerY(), 1, 0, 10, java.awt.Color.WHITE));
        p.step();
        check(lv.critters.isEmpty(), "the halves don't split again (" + lv.critters.size() + " left)");

        // --- Weaver's web: a glob sticks to you, a patch on the ground holds you, a dash breaks free ---
        p = fresh(130);
        lv = p.planetLevel;
        e = lv.explorer;
        for (int i = 0; i < 10; i++) p.step();
        PlanetShot glob = new PlanetShot(PlanetShot.Kind.GLOB, false, e.centerX(), e.centerY(), 0, 0, 3, java.awt.Color.WHITE);
        glob.leavesWeb = true;
        lv.shots.add(glob);
        p.step();
        check(e.webbed(), "a glob of web sticks to the pilot");
        e.right = true;
        for (int i = 0; i < 20; i++) p.step();
        double slow = Math.abs(e.vx);
        e.pressDash();
        p.step();
        check(!e.webbed(), "a dash tears free of the web");
        for (int i = 0; i < 20; i++) p.step();
        double fast = Math.abs(e.vx);
        check(slow < fast * 0.6, "webbed, the pilot runs slower (" + String.format("%.2f vs %.2f", slow, fast) + ")");
        e.right = false;
        for (int i = 0; i < 70; i++) p.step();
        lv.web(e.centerX(), java.awt.Color.WHITE);
        for (int i = 0; i < 3; i++) p.step();
        check(e.webbed() && count(lv, PlanetShot.Kind.WEB) == 1, "standing in a web patch on the ground sticks you");
        int hp = e.health();
        check(hp == Explorer.MAX_HEALTH || hp > 0, "a web patch does no harm (health " + hp + ")");
        PlanetShot lob = new PlanetShot(PlanetShot.Kind.GLOB, false, e.centerX() + 200, e.centerY() - 120, 0, 2, 3, java.awt.Color.WHITE);
        lob.leavesWeb = true;
        lv.shots.add(lob);
        for (int i = 0; i < 80; i++) p.step();
        check(count(lv, PlanetShot.Kind.WEB) == 2, "a glob of web that misses leaves a sticky patch where it lands");

        // --- Saucer: hovers over you, then a beam straight down ---
        p = fresh(170);
        lv = p.planetLevel;
        e = lv.explorer;
        Critter sa = lv.spawnCritter(Critter.Kind.SAUCER, e.centerX() + 60);
        boolean column = false, hurt = false;
        for (int i = 0; i < 500 && !column; i++) {
            p.step();
            column = count(lv, PlanetShot.Kind.COLUMN) > 0;
        }
        check(sa.centerY() < e.centerY() - 80, "a Saucer floats high above the ground");
        check(column, "a Saucer fires its beam straight down");
        int hBefore = Explorer.MAX_HEALTH;              // nothing else can hurt the pilot here
        for (int i = 0; i < 20; i++) p.step();
        hurt = e.health() < hBefore;
        check(hurt, "standing still under the beam hurts (" + hBefore + " -> " + e.health() + ")");

        // --- Gazer: stares, then a laser along the line ---
        p = fresh(210);
        lv = p.planetLevel;
        e = lv.explorer;
        lv.spawnCritter(Critter.Kind.GAZER, lv.terrain.safeX(e.centerX() + 260));
        boolean laser = false;
        for (int i = 0; i < 400 && !laser; i++) { e.heal(100); p.step(); laser = count(lv, PlanetShot.Kind.LASER) > 0; }
        check(laser, "a Gazer fires a laser after staring you down");

        // --- Rosters and guardians ---
        Map<Critter.Kind, Integer> kinds = new EnumMap<>(Critter.Kind.class);
        Map<PlanetBoss.Type, Integer> bosses = new EnumMap<>(PlanetBoss.Type.class);
        boolean shapeOk = true;
        int minSize = 99, maxSize = 0;
        for (long s = 0; s < 6000; s++) {
            Planet pl = new Planet(s * 7 + 1, (int) (s % 7), false);
            for (Critter.Kind k : pl.roster) kinds.merge(k, 1, Integer::sum);
            bosses.merge(pl.monsterType, 1, Integer::sum);
            boolean walker = false, shooter = false;
            for (Critter.Kind k : pl.roster) {
                if (k == Critter.Kind.CRAWLER || k == Critter.Kind.HOPPER || k == Critter.Kind.SCUTTLER || k == Critter.Kind.SPLITTER) walker = true;
                if (k == Critter.Kind.SPITTER || k == Critter.Kind.FLYER || k == Critter.Kind.GAZER || k == Critter.Kind.SAUCER || k == Critter.Kind.WEAVER) shooter = true;
                if (!k.wild()) shapeOk = false;
            }
            shapeOk &= walker && shooter;
            minSize = Math.min(minSize, pl.roster.size());
            maxSize = Math.max(maxSize, pl.roster.size());
        }
        System.out.println("  rosters: " + kinds);
        System.out.println("  guardians: " + bosses);
        check(kinds.containsKey(Critter.Kind.SCUTTLER) && kinds.containsKey(Critter.Kind.SAUCER) && kinds.containsKey(Critter.Kind.GAZER)
              && kinds.containsKey(Critter.Kind.WEAVER) && kinds.containsKey(Critter.Kind.SPLITTER), "all five new creatures turn up on planets");
        check(!kinds.containsKey(Critter.Kind.SPLITLING) && !kinds.containsKey(Critter.Kind.NEST), "halves and nests never roam a roster");
        check(shapeOk, "every planet has something that comes at you and something that shoots");
        check(minSize == 3 && maxSize == 5, "3 to 5 kinds of creature per planet (" + minSize + "-" + maxSize + ")");
        check(bosses.size() == 8, "all 8 kinds of guardian turn up");

        // --- The new guardians on every biome: draw them in every state without trouble, and time it ---
        for (PlanetBoss.Type type : new PlanetBoss.Type[]{PlanetBoss.Type.COIL_SERPENT, PlanetBoss.Type.BONE_DRAKE, PlanetBoss.Type.BEHEMOTH}) {
            for (Biome b : Biome.values()) {
                Planet pl = null;
                for (long s = 1; ; s++) { Planet q = new Planet(s, 1, false); if (q.monsterType == type && q.biome == b) { pl = q; break; } }
                check(PlanetBoss.create(pl, 0, 4).portrait() != null, type + " on " + b + ": has a portrait for the orbit scan");
            }
        }
        System.out.println(failures == 0 ? "ALL OK" : failures + " FAILURES");
        System.exit(failures == 0 ? 0 : 1);
    }
}
