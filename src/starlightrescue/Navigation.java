package starlightrescue;

import java.awt.event.KeyEvent;

/**
 * What ENTER, ESC and pausing do on each screen: confirm, go back, pause and resume.
 */
final class Navigation {

    private final GamePanel game;

    Navigation(GamePanel game) {
        this.game = game;
    }

    void handleConfirm() {

        if (game.currentState == GamePanel.GameState.WARP) {
            game.finishWarp();                   // skips the flight through the wormhole
            return;
        }
        if (game.currentState == GamePanel.GameState.FINALE) {
            game.expeditionFlow.finishFinale();
            return;
        }
        if (game.currentState == GamePanel.GameState.TAKEOFF) {
            game.expeditionFlow.finishTakeoff();
            return;
        }

        if (game.currentState == GamePanel.GameState.LAUNCH) {
            return;                         // the launch to the lobby always plays to the end
        }

        if (game.currentState != GamePanel.GameState.PLAYING && game.currentState != GamePanel.GameState.PAUSED && game.currentState != GamePanel.GameState.PLANET) {
            game.sound.play(SoundManager.Sfx.CLICK);
        }

        switch (game.currentState) {

            case OPENING:
                game.startLaunch();
                break;

            case MENU:
                game.currentState = GamePanel.GameState.MODE_SELECT;
                break;

            case MODE_SELECT:
                game.startGame(GamePanel.GameMode.ADVENTURE, GamePanel.Difficulty.MODERATE);
                break;

            case RADAR:
                game.expeditionFlow.launchFlight();
                break;

            case SCAN:
                if (game.expeditionFlow.scanDone()) {
                    game.expeditionFlow.landOnPlanet();
                }
                break;

            case OUTFIT:
                game.expeditionFlow.closeOutfit();
                break;

            case PLANET:
                if (game.planetLevel != null && game.planetLevel.closeBriefing()) {
                    game.sound.play(SoundManager.Sfx.CLICK);
                } else if (game.expeditionFlow.planetCleared()) {
                    game.expeditionFlow.takeOff();
                }
                break;

            case DIFFICULTY_SELECT:
                game.rounds.openLevelStation(GamePanel.Difficulty.MODERATE);
                break;

            case INSTRUCTIONS:
            case SETTINGS:
            case ACHIEVEMENTS:
                game.currentState = GamePanel.GameState.MENU;
                break;

            case PROGRESS:
                game.progression.closeProgress();
                break;

            case PAINT_SHOP:
                game.paintShop.chooseCursor();
                break;

            case TITLE_CARD:
                game.skipTitleCard();
                break;

            case STORY:
                game.advanceStory();
                break;

            case UPGRADE:
                game.station.finishUpgradeStation();
                break;

            case PAUSED:
                togglePause();
                break;

            case MISSION_COMPLETE:
                game.continueAfterMission();
                break;

            case GAME_OVER:
                if (game.battle.gameOverReady()) {
                    game.retry();
                } else {
                    game.battle.skipGameOverAnimation();
                }
                break;

            case VICTORY:
                if (game.expeditionFlow.lonelyEnding()) {
                    game.expeditionFlow.findHer();              // ENTER takes the offer; M goes to the menu
                } else {
                    game.returnToMenu();
                }
                break;

            default:
                break;
        }
    }

    void handleEscape() {

        if (game.currentState == GamePanel.GameState.WARP) {
            game.finishWarp();
            return;
        }
        if (game.currentState == GamePanel.GameState.FINALE) {
            game.expeditionFlow.finishFinale();
            return;
        }
        if (game.currentState == GamePanel.GameState.TAKEOFF) {
            game.expeditionFlow.finishTakeoff();
            return;
        }

        switch (game.currentState) {

            case OPENING:
                game.startLaunch();              // the way to the lobby is always the launch
                break;

            case LAUNCH:
                break;                      // and it always plays to the end

            case INSTRUCTIONS:
            case SETTINGS:
            case ACHIEVEMENTS:
            case MODE_SELECT:
                game.saves.saveProgress();
                game.currentState = GamePanel.GameState.MENU;
                break;

            case CONTROLS:
                if (game.rebindAction != null) {
                    game.keyboard.captureKey(KeyEvent.VK_ESCAPE);      // stop waiting for a key
                } else {
                    game.currentState = GamePanel.GameState.SETTINGS;
                }
                break;

            case PROGRESS:
                game.progression.closeProgress();
                break;

            case PAINT_SHOP:
                game.paintShop.close();
                break;

            case TITLE_CARD:
                game.skipTitleCard();
                break;

            case DIFFICULTY_SELECT:
                game.currentState = GamePanel.GameState.MODE_SELECT;
                break;

            case UPGRADE:
                if (game.hangarFromMenu) {
                    game.station.finishUpgradeStation();
                } else if (game.selectedMode == GamePanel.GameMode.LEVEL && !game.levelStationMidRun) {
                    // The station before a Level run: back to the difficulties (nothing is lost)
                    game.upgradeOnFinish = null;
                    game.undoStack.clear();
                    game.saves.saveProgress();
                    game.currentState = GamePanel.GameState.DIFFICULTY_SELECT;
                }
                break;

            case STORY:
                game.finishStory();          // skip the whole cutscene
                break;

            case OUTFIT:
                game.expeditionFlow.closeOutfit();
                break;

            case PLAYING:
            case PAUSED:
            case PLANET:
                togglePause();
                break;

            default:
                break;
        }
    }

    void togglePause() {

        if (game.currentState == GamePanel.GameState.PLAYING || game.currentState == GamePanel.GameState.PLANET) {
            pause();
        } else if (game.currentState == GamePanel.GameState.PAUSED) {
            game.currentState = game.pausedFrom;
        }
    }

    private void pause() {

        game.pausedFrom = game.currentState;
        game.shooting = false;
        if (game.planetLevel != null) {
            game.planetLevel.explorer.releaseAll();      // no key stays held down while paused
        }
        game.currentState = GamePanel.GameState.PAUSED;
    }

    /** Pauses a battle that is running, for example when the window loses focus. Other screens are left alone. */
    void pauseIfPlaying() {

        if (game.currentState == GamePanel.GameState.PLAYING || game.currentState == GamePanel.GameState.PLANET) {
            pause();
        }
    }
}
