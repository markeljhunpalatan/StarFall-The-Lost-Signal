package starlightrescue;

import java.lang.reflect.Field;
import java.util.EnumSet;

/** The Mimic: a world that sounds like her, "her" waving in the arena, and the shapeshifter fight. DecoyTest <dir> */
public class DecoyTest {

    public static void main(String[] a) throws Exception {
        Shots.requireFolder(a);
        String dir = a[0];

        // ----- The expedition places it once, before her sector -----
        int seen = 0;
        for (long seed = 1; seed <= 200; seed++) {
            Expedition ex = new Expedition(seed);
            int decoys = 0;
            boolean ok = ex.fakeRound >= 1 && ex.fakeRound < ex.herRound;
            for (int r = 0; r < 8; r++) {
                ex.newRound();
                for (Planet p : ex.choices) {
                    if (p.decoy) {
                        decoys++;
                        ok &= ex.round == ex.fakeRound && p.signal == 3 && p.monsterType == PlanetBoss.Type.MIMIC && !p.herShip;
                        ok &= ex.radarHint().contains("strange");
                    }
                }
            }
            if (!ok || decoys != 1) {
                Shots.check(false, "seed " + seed + ": one decoy before her sector (" + decoys + ")");
                break;
            }
            seen++;
        }
        Shots.check(seen == 200, "in 200 expeditions, exactly one Mimic world each, before her sector, looking as strong as her");

        Planet plain = new Planet(99, 2, false, false);
        Planet fake = new Planet(99, 2, false, true);
        Shots.check(plain.name.equals(fake.name) && plain.roster.equals(fake.roster) && plain.conditions.equals(fake.conditions),
                    "the same world either way, apart from what waits in the arena");
        Shots.check(fake.monsterName.equals("The Mimic"), "its guardian is The Mimic");

        // ----- The scan -----
        GamePanel s = Shots.battle(GamePanel.GameMode.EXPEDITION, GamePanel.Difficulty.MODERATE);
        s.expeditionFlow.openRadar();
        s.expedition.current = new Planet(1234, 1, false, true);
        s.expeditionFlow.startScan();
        s.scanTimer = ExpeditionScreens.SCAN_TICKS;
        s.currentState = GamePanel.GameState.SCAN;
        Shots.save(Shots.paint(s), dir + "/decoy_scan.png");

        // ----- Landing: "her", waving -----
        s.expeditionFlow.landOnPlanet();
        PlanetLevel lv = s.planetLevel;
        for (int i = 0; i < 2000 && !lv.briefing; i++) s.step();
        for (int i = 0; i < 20; i++) s.step();
        lv.closeBriefing();
        lv.explorer.x = lv.terrain.arenaX + 90;
        lv.explorer.y = Terrain.ARENA_FLOOR - 60;
        for (int i = 0; i < 40; i++) { s.step(); lv.explorer.heal(999); }
        Shots.check(lv.phase == PlanetLevel.Phase.ARENA && lv.fakeInArena && lv.monster == null, "in the arena: no monster, only her");
        Shots.check("IT'S HER!".equals(lv.banner), "the banner says it's her");
        Shots.save(Shots.paint(s), dir + "/decoy_waving.png");

        // ----- Walk up to her: the act drops -----
        lv.explorer.x = lv.fakeX - 140;
        for (int i = 0; i < 50; i++) { s.step(); lv.explorer.heal(999); }
        Shots.check(!lv.fakeInArena && lv.revealTimer > 0, "close to her, she freezes");
        Shots.check("IT'S NOT HER!".equals(lv.banner), "then: it's not her");
        Shots.save(Shots.paint(s), dir + "/decoy_reveal.png");
        for (int i = 0; i < 40; i++) { s.step(); lv.explorer.heal(999); }
        Shots.check(lv.monster instanceof Mimic && lv.monster.entered, "the Mimic is on its feet");

        // ----- The fight: every attack comes round, and nothing breaks -----
        Field cur = Mimic.class.getDeclaredField("current");
        cur.setAccessible(true);
        EnumSet<Mimic.Attack> used = EnumSet.noneOf(Mimic.Attack.class);
        boolean echoShot = false;
        int hurtYou = 0;
        for (int i = 0; i < 3000; i++) {
            int before = lv.explorer.health();
            s.step();
            if (lv.explorer.health() < before) hurtYou++;
            lv.explorer.heal(999);
            if (lv.monster.state == PlanetBoss.ATTACK) used.add((Mimic.Attack) cur.get(lv.monster));
            if (i == 1500) lv.monster.takeHit(lv.monster.health() - lv.monster.maxHealth() / 3);    // the disguise slips
            if (!echoShot && lv.monster.state == PlanetBoss.ATTACK && cur.get(lv.monster) == Mimic.Attack.ECHOES && lv.monster.timer == 20) {
                Shots.save(Shots.paint(s), dir + "/decoy_echoes.png");
                echoShot = true;
            }
            if (i == 2200) Shots.save(Shots.paint(s), dir + "/decoy_enraged.png");
        }
        Shots.check(used.size() == Mimic.Attack.values().length, "it uses all its attacks: " + used);
        Shots.check(hurtYou > 0, "and they can hurt you (" + hurtYou + " hits)");

        // ----- Beat it -----
        lv.monster.takeHit(99999);
        for (int i = 0; i < 5; i++) s.step();
        Shots.check(lv.monsterSlain && "IT WASN'T HER".equals(lv.banner), "beaten: it wasn't her");
        for (int i = 0; i < 600 && lv.phase != PlanetLevel.Phase.DONE; i++) { s.step(); lv.explorer.heal(999); }
        Shots.check(lv.phase == PlanetLevel.Phase.DONE && lv.clueFound, "its clue drifts to you, and the planet is done");
        int clues = s.expedition.clues;
        for (int i = 0; i < 5; i++) s.step();
        Shots.check(s.expedition.fakeUnmasked && s.expedition.clues >= 2, "two clues: what her real signal sounds like (" + s.expedition.clues + ")");
        s.expedition.round = s.expedition.unmaskedRound;
        s.expedition.herRound = 99;
        s.expeditionFlow.openRadar();
        Shots.check(s.expedition.radarHint().contains("still out there"), "next sector the radar says: " + s.expedition.radarHint());
        for (Planet p : s.expedition.choices) Shots.check(!p.decoy, "and there is no second Mimic");

        System.out.println("fails " + Shots.fails);
        System.exit(Shots.fails == 0 ? 0 : 1);
    }
}
