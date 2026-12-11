package starlightrescue;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;

/** Fights each of the six planet guardians with a bot, checks each can be beaten, and saves screenshots. BossTest <dir> */
public class BossTest {

    static String dir;
    static int failures = 0;
    static List<BufferedImage> shots = new ArrayList<>();

    static void check(boolean ok, String what) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (!ok) failures++;
    }

    static void shot(GamePanel p, String name) throws Exception {
        BufferedImage img = ResultShots.paint(p);
        ImageIO.write(img, "png", new File(dir, "boss_" + name + ".png"));
        shots.add(img);
    }

    static Planet planetWith(PlanetBoss.Type type, int round, long from) {
        for (long s = from; ; s++) {
            Planet p = new Planet(s, round, false);
            if (p.monsterType == type) return p;
        }
    }

    static Planet planetWithCondition(Planet.Condition c, int round, long from) {
        for (long s = from; ; s++) {
            Planet p = new Planet(s, round, false);
            if (p.has(c)) return p;
        }
    }

    static void sheet(List<BufferedImage> imgs, String name, int cols) throws Exception {
        int rows = (imgs.size() + cols - 1) / cols;
        BufferedImage sheet = new BufferedImage(cols * 400, rows * 300, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = sheet.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        for (int i = 0; i < imgs.size(); i++) {
            g.drawImage(imgs.get(i), (i % cols) * 400, (i / cols) * 300, 400, 300, null);
        }
        g.dispose();
        ImageIO.write(sheet, "png", new File(dir, name));
    }

    static GamePanel land(Planet planet) {
        GamePanel p = new GamePanel();
        p.gameTimer.stop();
        p.expeditionFlow.startExpedition(false);
        p.expedition.current = planet;
        p.expeditionFlow.landOnPlanet();
        for (int i = 0; i < 200 && p.planetLevel.phase == PlanetLevel.Phase.LANDING; i++) p.step();
        return p;
    }

    public static void main(String[] a) throws Exception {
        Shots.requireFolder(a);
        dir = a[0];

        for (PlanetBoss.Type type : PlanetBoss.Type.values()) {
            if (type == PlanetBoss.Type.MIMIC) continue;        // never a random guardian (DecoyTest fights it)
            System.out.println("--- " + type);
            Planet planet = planetWith(type, 3, 1000 + type.ordinal() * 7919L);
            GamePanel p = land(planet);
            PlanetLevel lv = p.planetLevel;
            lv.explorer.x = lv.terrain.arenaX - 20;
            lv.explorer.y = lv.terrain.topAt(lv.explorer.x) - lv.explorer.h - 2;
            int hurtTaken = 0;
            int shotsTaken = 0;
            int lastHealth = lv.explorer.health();
            int ticks = 0;
            int nextShot = 200;
            boolean wasVulnerableOnce = false;
            boolean wasInvulnerableOnce = false;
            List<BufferedImage> mine = new ArrayList<>();
            for (int i = 0; i < 16000 && lv.phase != PlanetLevel.Phase.DONE; i++) {
                ExpeditionTest.bot(p, i, false);
                if (lv.explorer.health() < 40) lv.explorer.heal(100);
                p.step();
                if (lv.monster != null && lv.monster.alive()) {
                    ticks++;
                    if (lv.monster.vulnerable()) wasVulnerableOnce = true; else if (lv.monster.entered) wasInvulnerableOnce = true;
                    if (ticks == nextShot && mine.size() < 6) {
                        BufferedImage img = ResultShots.paint(p);
                        ImageIO.write(img, "png", new File(dir, "boss_" + type + "_" + mine.size() + ".png"));
                        mine.add(img);
                        nextShot += 260;
                    }
                }
                int hNow = lv.explorer.health();
                if (hNow < lastHealth) { hurtTaken += lastHealth - hNow; shotsTaken++; }
                lastHealth = hNow;
                if (lv.phase == PlanetLevel.Phase.DEAD) { check(false, type + ": pilot died despite heals"); break; }
            }
            check(lv.monsterSlain, type + " beaten in " + ticks + " ticks (" + (ticks / 60) + " s); health " + (lv.monster == null ? 0 : lv.monster.maxHealth())
                  + ", pilot took " + hurtTaken + " damage in " + shotsTaken + " hits");
            check(wasVulnerableOnce, type + " could be hit");
            if (type == PlanetBoss.Type.SAND_WYRM || type == PlanetBoss.Type.SHADE_STALKER) {
                check(wasInvulnerableOnce, type + " was out of reach at times");
            }
            shots.addAll(mine);
            sheet(mine, "boss_" + type + "_sheet.png", 3);
        }

        // --- Surface conditions ---
        List<BufferedImage> cond = new ArrayList<>();
        for (Planet.Condition c : Planet.Condition.values()) {
            Planet planet = planetWithCondition(c, 4, 50 + c.ordinal() * 131L);
            GamePanel p = land(planet);
            for (int i = 0; i < 700; i++) {
                ExpeditionTest.bot(p, i, true);
                p.step();
            }
            BufferedImage img = ResultShots.paint(p);
            ImageIO.write(img, "png", new File(dir, "cond_" + c + ".png"));
            cond.add(img);
            PlanetLevel lv = p.planetLevel;
            switch (c) {
                case LOW_GRAVITY: check(lv.terrain.gravity < GroundUnit.GRAVITY, "low gravity is lower"); break;
                case ELITES: {
                    int elites = 0;
                    for (Critter cr : lv.critters) if (cr.elite) elites++;
                    check(elites > 0 || lv.kills > 0, "elites on an elite world (" + elites + " left)");
                    break;
                }
                case NESTS: {
                    boolean nest = false;
                    for (Critter cr : lv.critters) if (cr.kind == Critter.Kind.NEST) nest = true;
                    check(nest || lv.kills > 0, "nests on a nest world");
                    break;
                }
                default: break;
            }
            System.out.println("  " + c + " on " + planet.name + ": " + planet.conditions);
        }
        sheet(cond, "cond_sheet.png", 3);

        // --- The radar and the scan show the new dangers ---
        GamePanel r = new GamePanel();
        r.gameTimer.stop();
        r.expeditionFlow.startExpedition(false);
        for (int k = 0; k < 4; k++) r.expedition.newRound();
        for (int i = 0; i < 60; i++) r.step();
        shot(r, "radar_late");
        Planet many = null;
        for (long s = 1; many == null; s++) {
            Planet pl = new Planet(s, 6, false);
            if (pl.conditions.size() == 3 && pl.monsterType != PlanetBoss.Type.BEHEMOTH) many = pl;
        }
        r.expedition.current = many;
        r.expeditionFlow.startScan();
        for (int i = 0; i < 200; i++) r.step();
        shot(r, "scan_late");

        // her location: moves on if missed
        Expedition ex = new Expedition(77);
        int first = ex.herRound;
        check(first >= 2 && first <= 6, "her sector is 2 - 6 (" + first + ")");
        while (ex.round < first) ex.newRound();
        int hers = 0;
        for (Planet pl : ex.choices) if (pl.herShip) hers++;
        check(hers == 1, "exactly one of her sector's planets is hers");
        ex.newRound();
        check(ex.herMoved && ex.herRound >= ex.round && ex.herRound <= ex.round + 2, "missed her: her signal moved on to sector " + ex.herRound);
        System.out.println("  hint: " + ex.radarHint());

        sheet(shots, "boss_all.png", 4);
        System.out.println(failures == 0 ? "ALL PASSED" : failures + " FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }
}
