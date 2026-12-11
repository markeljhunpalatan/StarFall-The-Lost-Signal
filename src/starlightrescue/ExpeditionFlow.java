package starlightrescue;

import java.awt.Color;

/**
 * Runs an Expedition from screen to screen: the radar, the flight, the orbit scan, landing,
 * the planet, taking off, the outfit screen, and the ending once you find her.
 */
final class ExpeditionFlow {

    private final GamePanel game;

    /** What a planet level adds to the game: credits to your wallet, points to your score, and sounds. */
    final PlanetLevel.Host planetHost = new PlanetLevel.Host() {

        @Override
        public void addCredits(int amount, double x, double y) {
            game.hangar.addCredits(amount);
            if (game.expedition != null) {
                game.expedition.creditsEarned += amount;
            }
        }

        @Override
        public void addScore(int points) {
            game.score += points;
        }

        @Override
        public void play(SoundManager.Sfx sfx) {
            game.sound.play(sfx);
        }
    };

    ExpeditionFlow(GamePanel game) {
        this.game = game;
    }

    /** A new expedition: a new random seed, so every search is different. */
    void startExpedition(boolean story) {
        startExpedition(story ? Story.EXPEDITION_INTRO : null);
    }

    /** Starts an Expedition, with these story pages first (or none). */
    void startExpedition(Story.Page[] intro) {

        game.selectedMode = GamePanel.GameMode.EXPEDITION;
        game.selectedDifficulty = GamePanel.Difficulty.MODERATE;
        game.station.setHangarShip(GamePanel.GameMode.EXPEDITION, game.hangarDifficulty);   // the Expedition's own ship and wallet
        game.initializeGameObjects();
        game.planetLevel = null;
        game.mission = null;
        game.expedition = new Expedition(System.nanoTime());

        // Fit out the ship before the first sector, as before a Level run
        if (intro != null) {
            game.showStory(intro, this::openSectorStation);
        } else {
            openSectorStation();
        }
    }

    /**
     * The upgrade station between sectors, like the one between Level rounds: spend the
     * credits from the flights and planets on the ship, and repair it. SET COURSE opens
     * the radar on the next sector.
     */
    void openSectorStation() {

        game.planetLevel = null;
        game.mission = null;
        game.boss = null;
        game.shooting = false;
        game.saves.saveProgress();
        game.station.openUpgradeStation(this::openRadar, false);
    }

    /** Adventure ended without her ("The End?"): he goes back out on an Expedition to find her. */
    boolean lonelyEnding() {
        return game.selectedMode == GamePanel.GameMode.ADVENTURE && !game.adventureFoundHer;
    }

    void findHer() {
        game.sound.play(SoundManager.Sfx.BOOST);
        startExpedition(Story.EXPEDITION_RETURN);
    }

    /** The radar sweeps a new sector and finds three planets. */
    void openRadar() {

        game.planetLevel = null;
        game.mission = null;
        game.boss = null;
        game.shooting = false;
        game.expedition.newRound();
        game.previewPlayer.setLoadout(game.hangar);
        game.background.setWorlds(game.expedition.lastVisited, null);     // the last world you reached (Earth at first)
        game.background.setScene(SpaceBackground.Scene.ALIEN_SPACE);
        game.background.setSky(SkyArt.Style.NEBULA);                      // the flight's sky, painted while you choose
        game.saves.saveProgress();
        game.currentState = GamePanel.GameState.RADAR;
    }

    void selectRadarPlanet(int index) {

        int i = Math.floorMod(index, Expedition.CHOICES);
        if (i != game.expedition.selected) {
            game.expedition.selected = i;
            game.sound.play(SoundManager.Sfx.CLICK);
        }
    }

    /** Sets course for the chosen planet: a space battle on the way there. */
    void launchFlight() {

        Planet p = game.expedition.selectedPlanet();
        game.expedition.current = p;
        game.missionNumber = game.expedition.round;
        game.background.setWorlds(game.expedition.lastVisited, p);        // behind you, and ahead
        game.beginMission(game.expedition.flightMission(p), 0);
    }

    /** In orbit: the scanner looks for starships. */
    void startScan() {

        game.scanTimer = 0;
        game.shooting = false;
        game.boss = null;
        game.expedition.lastVisited = game.expedition.current;        // you got here: it is behind you from now on, landing or not
        game.background.setScene(SpaceBackground.Scene.DEFAULT);
        game.sound.play(SoundManager.Sfx.CHARGE);
        game.currentState = GamePanel.GameState.SCAN;
    }

    void updateScan() {

        if (game.scanTimer >= ExpeditionScreens.SCAN_TICKS) {
            return;
        }
        game.scanTimer++;
        if (game.scanTimer == ExpeditionScreens.SCAN_TICKS) {
            Planet p = game.expedition.current;
            game.sound.play(p.herShip || p.decoy ? SoundManager.Sfx.VICTORY : SoundManager.Sfx.ALERT);
        } else if (game.scanTimer % 28 == 0) {
            game.sound.play(SoundManager.Sfx.CLICK);         // the scanner's ping
        }
    }

    boolean scanDone() {
        return game.currentState == GamePanel.GameState.SCAN && game.scanTimer >= ExpeditionScreens.SCAN_TICKS;
    }

    /** Lands on the planet in orbit, with the allies hired for this landing. */
    void landOnPlanet() {

        Planet p = game.expedition.current;
        game.planetLevel = new PlanetLevel(p, game.blaster, suitColor(), game.expedition.hireDrone, game.expedition.hireBot, planetHost);
        game.expedition.hireDrone = false;
        game.expedition.hireBot = false;
        game.expedition.planetsLanded++;
        game.expedition.lastVisited = p;
        game.planetEndTimer = 0;
        game.planetRewarded = false;
        game.shooting = false;
        game.sound.play(SoundManager.Sfx.BOOST);
        game.currentState = GamePanel.GameState.PLANET;
    }

    /** The pilot's suit is the colour of their ship. */
    Color suitColor() {

        float hue = (game.player != null) ? game.player.getShotHue() : -1f;
        if (hue < 0) {
            hue = game.previewPlayer.getShotHue();
        }
        return (hue < 0) ? new Color(90, 200, 255) : Color.getHSBColor(hue, 0.62f, 0.92f);
    }

    void updatePlanet() {

        PlanetLevel lv = game.planetLevel;
        lv.explorer.aimX = game.planetMouseX + lv.camX;          // the mouse stays on the same spot of the screen
        lv.explorer.aimY = game.planetMouseY;                    // as the camera moves
        lv.update();

        if (lv.phase == PlanetLevel.Phase.DONE) {

            game.planetEndTimer++;
            if (!game.planetRewarded) {
                game.planetRewarded = true;
                rewardPlanet(lv);
            }
            if (lv.rescued && game.planetEndTimer == 110) {
                game.expedition.found = true;
                game.showStory(Story.EXPEDITION_FOUND, this::startFinale);
            }

        } else if (lv.phase == PlanetLevel.Phase.DEAD) {

            game.planetEndTimer++;
            if (game.planetEndTimer == 70) {
                game.planetEndTimer = 0;
                if (game.lives > 1) {
                    game.lives--;                                // a spare suit: back into it
                    lv.revive(game.lives - 1);
                    game.sound.play(SoundManager.Sfx.TELEPORT);
                } else {
                    planetGameOver();
                }
            }
        }
    }

    /** They take off from her planet and find a wormhole (see ExpeditionFinale), then fly home through it. */
    void startFinale() {

        if (game.planetLevel == null) {
            flyHome();
            return;
        }
        game.planetLevel.cinematic = true;
        game.planetLevel.camX = game.planetLevel.terrain.arenaX;
        game.previewPlayer.setLoadout(game.hangar);
        game.finaleTick = 0;
        game.shooting = false;
        game.currentState = GamePanel.GameState.FINALE;
        game.sound.play(SoundManager.Sfx.BOOST);
    }

    void updateFinale() {

        game.finaleTick++;
        game.previewPlayer.animate();
        if (game.finaleTick < ExpeditionFinale.PLANET_END && game.planetLevel != null) {
            ExpeditionFinale.update(game.finaleTick, game.planetLevel);
        }
        if (game.finaleTick == ExpeditionFinale.BOARD_END) {
            game.sound.play(SoundManager.Sfx.BOOST);             // lift off
        } else if (game.finaleTick == ExpeditionFinale.DETECT) {
            game.sound.play(SoundManager.Sfx.ALERT);             // the radar finds the wormhole
        } else if (game.finaleTick == ExpeditionFinale.DETECT + 50) {
            game.sound.play(SoundManager.Sfx.CLICK);             // and locks on
        } else if (game.finaleTick == ExpeditionFinale.ENTER - 40) {
            game.sound.play(SoundManager.Sfx.CHARGE);            // its pull takes hold
        } else if (game.finaleTick == ExpeditionFinale.ENTER) {
            game.sound.play(SoundManager.Sfx.TELEPORT);
        } else if (game.finaleTick == ExpeditionFinale.ENTER + 30) {
            game.sound.play(SoundManager.Sfx.BIG_EXPLODE);       // through the edge in a burst of light
        }
        if (game.finaleTick >= ExpeditionFinale.TOTAL) {
            finishFinale();
        }
    }

    /** Ends the scene (at its end, or skipped): into the wormhole's tunnel, she is aboard, and home. */
    void finishFinale() {

        if (game.currentState == GamePanel.GameState.FINALE) {
            flyHome();
        }
    }

    private void flyHome() {
        game.startWarp(() -> game.showStory(Story.EXPEDITION_HOME, game::showVictory),
                  WormholeWarp.APPROACH_END, WormholeWarp.Passenger.ABOARD);
    }

    /** The planet is cleared: its salvage, the clue, experience. Finding her ends the expedition. */
    void rewardPlanet(PlanetLevel lv) {

        game.expedition.creaturesKilled += lv.kills;
        if (lv.monsterSlain) {
            game.expedition.monstersSlain++;
        }

        if (lv.rescued) {
            game.score += 5000;
            game.progression.gainXp(300);
            game.saves.saveProgress();
            return;
        }

        int salvage = lv.planet.salvage();
        game.hangar.addCredits(salvage);
        game.expedition.creditsEarned += salvage;
        if (lv.clueFound) {
            game.expedition.addClue();
        }
        if (lv.planet.decoy && lv.monsterSlain) {
            // It was copying her signal: beating it tells the radar what hers really sounds like
            game.expedition.fakeUnmasked = true;
            game.expedition.unmaskedRound = game.expedition.round;
            game.expedition.addClue();
        }
        game.progression.gainXp(100 + 20 * lv.planet.danger);
        game.sound.play(SoundManager.Sfx.COIN);
        game.saves.saveProgress();
    }

    boolean planetCleared() {
        return game.planetLevel != null && game.planetLevel.phase == PlanetLevel.Phase.DONE && !game.planetLevel.rescued;
    }

    /** Back to the ship, and on to the next sector: his ship picks him up first (see PlanetTakeoff). */
    void takeOff() {

        if (game.planetLevel == null) {
            openSectorStation();
            return;
        }
        game.planetLevel.cinematic = true;
        game.takeoffLandX = PlanetTakeoff.landingX(game.planetLevel);
        PlanetTakeoff.prepare(game.planetLevel.planet);
        game.previewPlayer.setLoadout(game.hangar);
        game.background.setScene(SpaceBackground.Scene.ALIEN_SPACE);
        game.background.setWorlds(game.planetLevel.planet, null);    // the sky in orbit takes its colours
        game.background.setSky(SkyArt.Style.NEBULA);
        game.takeoffTick = 0;
        game.shooting = false;
        game.currentState = GamePanel.GameState.TAKEOFF;
        game.sound.play(SoundManager.Sfx.BOOST);                 // the ship coming down
    }

    void updateTakeoff() {

        game.takeoffTick++;
        game.previewPlayer.animate();
        if (game.takeoffTick < PlanetTakeoff.PLANET_END && game.planetLevel != null) {
            boolean wasAboard = game.planetLevel.explorer.hidden;
            PlanetTakeoff.update(game.takeoffTick, game.planetLevel, game.takeoffLandX);
            if (PlanetTakeoff.boardedNow(game.planetLevel, wasAboard)) {
                game.sound.play(SoundManager.Sfx.CLICK);         // the hatch
            }
        }
        if (game.takeoffTick == PlanetTakeoff.DESCEND_END) {
            game.sound.play(SoundManager.Sfx.BAY_CLUNK);         // touchdown
        } else if (game.takeoffTick == PlanetTakeoff.BOARD_END) {
            game.sound.play(SoundManager.Sfx.BOOST);             // lift off
        } else if (game.takeoffTick == PlanetTakeoff.PUNCH) {
            game.sound.play(SoundManager.Sfx.BOOST);             // away to the next sector
        }
        if (game.takeoffTick >= PlanetTakeoff.TOTAL) {
            finishTakeoff();
        }
    }

    /** Ends the take-off (at its end, or skipped): the upgrade station, then the next sector. */
    void finishTakeoff() {

        if (game.currentState == GamePanel.GameState.TAKEOFF) {
            openSectorStation();
        }
    }

    /** The pilot has fallen on a planet with no spare suit left: the expedition is over. */
    void planetGameOver() {

        game.lives = 0;
        game.shooting = false;
        game.gameOverTimer = 0;
        game.deaths++;
        game.shakeTimer = 24;
        game.sound.play(SoundManager.Sfx.GAME_OVER);
        game.saves.recordScore();
        game.currentState = GamePanel.GameState.GAME_OVER;
    }

    void openOutfit(GamePanel.GameState returnTo) {
        game.outfitReturn = returnTo;
        game.currentState = GamePanel.GameState.OUTFIT;
    }

    void closeOutfit() {
        game.saves.saveProgress();
        game.currentState = game.outfitReturn;
    }

    void buyBlaster(int track) {

        if (game.blaster.maxed(track)) {
            return;
        }
        int cost = game.blaster.nextCost(track);
        if (game.hangar.getCredits() < cost) {
            game.sound.play(SoundManager.Sfx.EMPTY);
            return;
        }
        game.hangar.addCredits(-cost);
        game.blaster.buy(track);
        game.sound.play(SoundManager.Sfx.UPGRADE);
        game.saves.saveProgress();
    }

    /** Hires an ally for the next landing: 0 the scout drone, 1 the battle bot. */
    void hireAlly(int which) {

        boolean hired = (which == 0) ? game.expedition.hireDrone : game.expedition.hireBot;
        int cost = (which == 0) ? Expedition.DRONE_COST : Expedition.BOT_COST;
        if (hired) {
            return;
        }
        if (game.hangar.getCredits() < cost) {
            game.sound.play(SoundManager.Sfx.EMPTY);
            return;
        }
        game.hangar.addCredits(-cost);
        if (which == 0) {
            game.expedition.hireDrone = true;
        } else {
            game.expedition.hireBot = true;
        }
        game.sound.play(SoundManager.Sfx.UPGRADE);
        game.saves.saveProgress();
    }
}
