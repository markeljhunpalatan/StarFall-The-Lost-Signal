package starlightrescue;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import javax.imageio.ImageIO;

/** Plays Expedition mode end to end through GamePanel, checks each step, and saves screenshots. ExpeditionTest <dir> */
public class ExpeditionTest {

    static String dir;
    static int failures = 0;
    static List<BufferedImage> shots = new ArrayList<>();
    static List<String> names = new ArrayList<>();

    static void check(boolean ok, String what) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (!ok) failures++;
    }

    static void shot(GamePanel p, String name) throws Exception {
        BufferedImage img = ResultShots.paint(p);
        ImageIO.write(img, "png", new File(dir, "exp_" + name + ".png"));
        shots.add(img);
        names.add(name);
    }

    static void key(GamePanel p, String stroke) {
        p.getActionMap().get(stroke).actionPerformed(new ActionEvent(p, 0, stroke));
    }

    static void steps(GamePanel p, int n) {
        for (int i = 0; i < n; i++) p.step();
    }

    /** One tick of a simple bot on the planet: run right, shoot what is near, jump now and then. */
    static void bot(GamePanel p, int i, boolean immortal) {
        PlanetLevel lv = p.planetLevel;
        Explorer e = lv.explorer;
        if (immortal) e.heal(100);
        e.right = lv.phase != PlanetLevel.Phase.ARENA || e.x < lv.terrain.arenaX + 200;
        e.left = false;
        e.fire = true;
        GroundUnit t = lv.nearestEnemy(e.centerX(), e.centerY(), 500);
        if (t != null) {
            e.aiming = true;
            p.planetMouseX = (int) t.aimX() - lv.camX;
            p.planetMouseY = (int) t.aimY();
        } else {
            e.aiming = false;
        }
        if (i % 40 == 0 || e.hitWall) e.pressJump(); else if (i % 40 == 12) e.releaseJump();
        if (lv.phase == PlanetLevel.Phase.AFTERMATH) { e.right = true; e.fire = false; }
    }

    /** Flies the space battle to the planet: the aliens are counted as beaten, so it completes. */
    static void winFlight(GamePanel p) {
        p.skipTitleCard();
        steps(p, 40);
        for (int i = 0; i < 400 && p.currentState != GamePanel.GameState.MISSION_COMPLETE; i++) {
            p.damageCooldown = 1_000_000;
            p.enemiesDefeated = p.missionTarget;
            p.step();
        }
    }

    public static void main(String[] a) throws Exception {
        Shots.requireFolder(a);
        dir = a[0];

        GamePanel p = new GamePanel();
        p.gameTimer.stop();

        // --- The mode select has a fourth card ---
        p.currentState = GamePanel.GameState.MODE_SELECT;
        steps(p, 30);
        shot(p, "modes");
        check(p.mouse.buttonsForCurrentState().length == 5, "mode select has 4 cards and BACK");
        p.mouse.handleClick(Layout.EXPEDITION_BUTTON.x + 40, Layout.EXPEDITION_BUTTON.y + 100);
        check(p.currentState == GamePanel.GameState.STORY, "clicking Expedition opens its story");
        check(p.selectedMode == GamePanel.GameMode.EXPEDITION, "mode is EXPEDITION");
        check(p.hangarMode == GamePanel.GameMode.EXPEDITION && p.hangar == p.profiles.get(GamePanel.GameMode.EXPEDITION),
              "flies the Expedition's own ship");
        steps(p, 220);
        shot(p, "story");
        p.finishStory();

        // --- The upgrade station before the first sector ---
        check(p.currentState == GamePanel.GameState.UPGRADE && !p.hangarFromMenu, "after the story: the upgrade station");
        steps(p, 60);
        shot(p, "station_first");
        p.mouse.handleClick(Layout.LAUNCH_BUTTON.x + 20, Layout.LAUNCH_BUTTON.y + 20);

        // --- The radar ---
        check(p.currentState == GamePanel.GameState.RADAR, "after the story: the radar");
        check(p.expedition.round == 1 && p.expedition.choices.length == 3, "sector 1, three planets");
        p.hangar.setCredits(2400);
        steps(p, 100);
        shot(p, "radar");
        key(p, "pressed S");
        check(p.expedition.selected == 1, "S picks the next planet on the radar");
        key(p, "pressed 3");
        check(p.expedition.selected == 2, "3 picks the third planet");
        p.mouse.handleClick(Layout.RADAR_CARDS[0].x + 50, Layout.RADAR_CARDS[0].y + 50);
        check(p.expedition.selected == 0, "clicking a card picks it");
        p.mouse.updateButtonHover(Layout.RADAR_CARDS[1].x + 50, Layout.RADAR_CARDS[1].y + 50);
        steps(p, 1);
        shot(p, "radar_hover");

        // --- Outfit ---
        p.mouse.handleClick(Layout.RADAR_OUTFIT.x + 20, Layout.RADAR_OUTFIT.y + 20);
        check(p.currentState == GamePanel.GameState.OUTFIT, "OUTFIT opens the outfit screen");
        shot(p, "outfit");
        int before = p.hangar.getCredits();
        p.mouse.handleClick(Layout.OUTFIT_BUY[0].x + 20, Layout.OUTFIT_BUY[0].y + 10);
        check(p.blaster.level(Blaster.POWER) == 2 && p.hangar.getCredits() == before - 150, "BUY power: level 2, -150 credits");
        key(p, "pressed 2");
        check(p.blaster.level(Blaster.RATE) == 2, "key 2 buys rate of fire");
        p.mouse.handleClick(Layout.OUTFIT_HIRE[0].x + 20, Layout.OUTFIT_HIRE[0].y + 10);
        check(p.expedition.hireDrone, "drone hired");
        int c2 = p.hangar.getCredits();
        p.mouse.handleClick(Layout.OUTFIT_HIRE[0].x + 20, Layout.OUTFIT_HIRE[0].y + 10);
        check(p.hangar.getCredits() == c2, "hiring twice costs nothing more");
        p.hangar.setCredits(40);
        p.mouse.handleClick(Layout.OUTFIT_BUY[3].x + 20, Layout.OUTFIT_BUY[3].y + 10);
        check(p.blaster.level(Blaster.PIERCE) == 1 && p.hangar.getCredits() == 40, "can't buy without the credits");
        p.hangar.setCredits(1640);
        shot(p, "outfit_bought");
        key(p, "pressed ESCAPE");
        check(p.currentState == GamePanel.GameState.RADAR, "ESC returns to the radar");

        // --- The flight ---
        Planet target = p.expedition.selectedPlanet();
        p.mouse.handleClick(Layout.RADAR_LAUNCH.x + 20, Layout.RADAR_LAUNCH.y + 20);
        check(p.currentState == GamePanel.GameState.TITLE_CARD, "LAUNCH: the flight's title card");
        check(p.mission != null && p.mission.name.contains(target.name.toUpperCase()), "the flight is to " + target.name);
        steps(p, 100);
        shot(p, "titlecard");
        winFlight(p);
        check(p.currentState == GamePanel.GameState.MISSION_COMPLETE, "the flight completes");
        steps(p, 80);
        shot(p, "flight_done");
        int aliensThisFlight = p.aliensDestroyed;
        p.mouse.handleClick(Layout.RESULTS_PRIMARY.x + 20, Layout.RESULTS_PRIMARY.y + 20);

        // --- The scan ---
        check(p.currentState == GamePanel.GameState.SCAN, "TO ORBIT: the scan");
        check(p.expedition.aliensDestroyed == aliensThisFlight, "flight aliens counted in the expedition totals");
        check(p.mouse.buttonsForCurrentState().length == 0, "no buttons while scanning");
        steps(p, 70);
        shot(p, "scanning");
        steps(p, 120);
        check(p.expeditionFlow.scanDone(), "the scan finishes");
        shot(p, "scan_result");

        // --- Landing ---
        Planet here = p.expedition.current;
        if (here.herShip) {
            p.mouse.handleClick(Layout.SCAN_LAND_ONLY.x + 20, Layout.SCAN_LAND_ONLY.y + 20);
        } else {
            p.mouse.handleClick(Layout.SCAN_LAND.x + 20, Layout.SCAN_LAND.y + 20);
        }
        check(p.currentState == GamePanel.GameState.PLANET, "LAND: on the planet");
        check(p.planetLevel.buddies.size() == 1, "the hired drone lands too");
        check(!p.expedition.hireDrone, "the drone's hire is used up");
        check(p.music.battleTrack() != SoundManager.Track.BOSS_FIGHT, "planet music before the monster: " + p.music.battleTrack());
        p.planetMouseX = 600;
        p.planetMouseY = 380;
        steps(p, 150);
        shot(p, "planet_landing");

        // keys on foot
        key(p, "pressed D");
        check(p.planetLevel.explorer.right, "D runs right");
        key(p, "released D");
        check(!p.planetLevel.explorer.right, "releasing D stops");
        key(p, "pressed SPACE");
        check(p.planetLevel.explorer.fire && !p.planetLevel.explorer.aiming, "SPACE fires straight ahead");
        key(p, "released SPACE");
        key(p, "pressed SHIFT");
        p.step();
        check(p.planetLevel.explorer.dashing(), "SHIFT dashes");

        // pause
        key(p, "pressed D");
        key(p, "pressed P");
        check(p.currentState == GamePanel.GameState.PAUSED, "P pauses on a planet");
        check(!p.planetLevel.explorer.right, "pausing lets go of held keys");
        shot(p, "planet_paused");
        int tickBefore = p.planetLevel.tick;
        steps(p, 10);
        check(p.planetLevel.tick == tickBefore, "nothing moves while paused");
        key(p, "pressed P");
        check(p.currentState == GamePanel.GameState.PLANET, "P resumes on the planet");

        boolean arenaShot = false;
        int creditsBefore = p.hangar.getCredits();
        for (int i = 0; i < 12000 && p.planetLevel.phase != PlanetLevel.Phase.DONE; i++) {
            bot(p, i, true);
            p.step();
            if (!arenaShot && p.planetLevel.monster != null && p.planetLevel.monster.alive() && p.planetLevel.tick % 400 == 300
                    && p.planetLevel.phase == PlanetLevel.Phase.ARENA) {
                check(p.music.battleTrack() == SoundManager.Track.BOSS_FIGHT, "monster up: boss fight music");
                shot(p, "planet_arena");
                arenaShot = true;
            }
            if (i == 900) shot(p, "planet_explore");
        }
        check(p.planetLevel.phase == PlanetLevel.Phase.DONE, "planet finished (" + p.planetLevel.tick + " ticks, " + p.planetLevel.kills + " kills)");
        steps(p, 2);
        if (p.planetLevel.rescued) {
            System.out.println("  (that was her planet)");
            steps(p, 120);
            check(p.currentState == GamePanel.GameState.STORY, "rescue: the reunion story");
        } else {
            check(p.expeditionFlow.planetCleared(), "planet cleared panel");
            check(p.hangar.getCredits() >= creditsBefore + here.salvage(), "salvage paid out");
            // A clue if he picked it up, and one more for beating a decoy's monster (see ExpeditionFlow.rewardPlanet)
            int clues = (p.planetLevel.clueFound ? 1 : 0) + (here.decoy && p.planetLevel.monsterSlain ? 1 : 0);
            check(p.expedition.clues == clues, "clues: " + p.expedition.clues + " (picked one up: " + p.planetLevel.clueFound
                  + (here.decoy ? ", beat the decoy" : "") + ")");
            check(p.expedition.monstersSlain == 1, "monster counted");
            steps(p, 30);
            shot(p, "planet_cleared");
            p.mouse.handleClick(Layout.PLANET_TAKEOFF.x + 20, Layout.PLANET_TAKEOFF.y + 20);
            check(p.currentState == GamePanel.GameState.TAKEOFF, "TAKE OFF: his ship comes for him");
            steps(p, PlanetTakeoff.BOARD_END - 10);
            check(p.planetLevel.explorer.hidden, "he is aboard before the engines light");
            shot(p, "takeoff_board");
            steps(p, 70);
            shot(p, "takeoff_liftoff");
            steps(p, PlanetTakeoff.TOTAL);
            check(p.currentState == GamePanel.GameState.UPGRADE, "after the take-off: the upgrade station");
            steps(p, 60);
            shot(p, "station_between_sectors");
            p.station.finishUpgradeStation();
            check(p.currentState == GamePanel.GameState.RADAR && p.expedition.round == 2, "SET COURSE: radar, sector 2");
            check(p.planetLevel == null, "planet left behind");
            check(p.expedition.lastVisited == here, "the planet you left hangs behind the radar");
            steps(p, 30);
            shot(p, "radar_after_landing");
            p.expeditionFlow.launchFlight();
            p.skipTitleCard();
            check(p.mission.scene == SpaceBackground.Scene.ALIEN_SPACE, "the flight is through uncharted space");
            for (int i = 0; i < 500; i++) { p.damageCooldown = 1_000_000; p.step(); }
            shot(p, "flight_from_planet");
        }

        // --- Spare suits and game over on a planet ---
        GamePanel d = new GamePanel();
        d.gameTimer.stop();
        d.expeditionFlow.startExpedition(false);
        d.station.finishUpgradeStation();
        d.expedition.current = d.expedition.choices[0];
        d.lives = 2;
        d.expeditionFlow.landOnPlanet();
        steps(d, 200);
        if (d.planetLevel.explorer.alive()) {
            d.planetLevel.explorer.health = 0;
            d.step();
        }
        check(d.planetLevel.phase == PlanetLevel.Phase.DEAD, "suit at zero: down");
        steps(d, 75);
        check(d.lives == 1 && d.planetLevel.phase != PlanetLevel.Phase.DEAD && d.planetLevel.explorer.alive(), "a spare suit: back in, one life left");
        steps(d, 20);
        shot(d, "planet_spare_suit");
        steps(d, 200);
        if (d.planetLevel.explorer.alive()) {
            d.planetLevel.explorer.health = 0;
            d.step();
        }
        steps(d, 75);
        check(d.currentState == GamePanel.GameState.GAME_OVER, "no spare left: game over");
        steps(d, 60);
        shot(d, "planet_dead_shatter");
        steps(d, 120);
        shot(d, "planet_dead_results");
        d.mouse.handleClick(Layout.RESULTS_PRIMARY.x + 20, Layout.RESULTS_PRIMARY.y + 20);
        check(d.currentState == GamePanel.GameState.UPGRADE, "NEW EXPEDITION: the upgrade station first");
        d.station.finishUpgradeStation();
        check(d.currentState == GamePanel.GameState.RADAR && d.expedition.round == 1, "...then a new radar");

        // --- Shot down in space ---
        d.expeditionFlow.launchFlight();
        d.skipTitleCard();
        steps(d, 120);
        d.battle.gameOver();
        steps(d, 200);
        shot(d, "space_dead_results");

        // --- Finding her ---
        GamePanel h = new GamePanel();
        h.gameTimer.stop();
        h.expeditionFlow.startExpedition(false);
        h.station.finishUpgradeStation();
        h.expedition.current = new Planet(4242, 4, true);
        h.expedition.hireBot = true;
        h.expeditionFlow.landOnPlanet();
        for (int i = 0; i < 14000 && h.currentState == GamePanel.GameState.PLANET; i++) {
            if (h.planetLevel.phase != PlanetLevel.Phase.DONE) bot(h, i, true);
            h.step();
            if (i == 500) shot(h, "her_planet");
        }
        check(h.currentState == GamePanel.GameState.STORY, "her ship: the reunion story plays");
        steps(h, 200);
        shot(h, "found_story");
        h.finishStory();
        check(h.currentState == GamePanel.GameState.FINALE, "then they take off together");
        h.mouse.handleClick(400, 300);
        check(h.currentState == GamePanel.GameState.WARP, "a click skips to the wormhole");
        h.finishWarp();
        h.finishStory();
        check(h.currentState == GamePanel.GameState.VICTORY, "then the ending");
        steps(h, 120);
        shot(h, "victory");
        h.returnToMenu();
        check(h.planetLevel == null && h.expedition == null, "menu clears the expedition");

        // --- The blaster is saved ---
        Blaster b = new Blaster();
        b.buy(0); b.buy(0); b.buy(3);
        Properties props = new Properties();
        b.save(props);
        Blaster loaded = new Blaster();
        loaded.load(props);
        check(loaded.level(0) == 3 && loaded.level(3) == 2 && loaded.total() == 7, "blaster levels save and load");

        // Contact sheet
        int cols = 4;
        int rows = (shots.size() + cols - 1) / cols;
        BufferedImage sheet = new BufferedImage(cols * 400, rows * 300, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = sheet.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        for (int i = 0; i < shots.size(); i++) {
            g.drawImage(shots.get(i), (i % cols) * 400, (i / cols) * 300, 400, 300, null);
        }
        g.dispose();
        ImageIO.write(sheet, "png", new File(dir, "exp_sheet.png"));

        System.out.println(failures == 0 ? "ALL PASSED" : failures + " FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }
}
