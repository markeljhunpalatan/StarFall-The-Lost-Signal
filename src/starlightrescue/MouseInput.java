package starlightrescue;

import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Arrays;

/**
 * The mouse: turns window positions into picture positions (the picture is scaled to fit),
 * handles clicks and hovering on every screen, and aims the blaster on a planet.
 */
final class MouseInput {

    private final GamePanel game;

    MouseInput(GamePanel game) {
        this.game = game;
    }

    /** How much the picture is enlarged to fit the window (1 when the window is the picture's own size). */
    double pictureScale() {

        if (game.getWidth() <= 0 || game.getHeight() <= 0) {
            return 1.0;
        }

        return Math.min(game.getWidth() / (double) GamePanel.SCREEN_WIDTH, game.getHeight() / (double) GamePanel.SCREEN_HEIGHT);
    }

    /** Where the picture's top left corner is in the window (centred, so the bars are even). */
    int pictureX() {
        return (game.getWidth() <= 0) ? 0 : (int) Math.round((game.getWidth() - GamePanel.SCREEN_WIDTH * pictureScale()) / 2.0);
    }

    int pictureY() {
        return (game.getHeight() <= 0) ? 0 : (int) Math.round((game.getHeight() - GamePanel.SCREEN_HEIGHT * pictureScale()) / 2.0);
    }

    /** A mouse position in the window, turned into a position on the 800 x 600 picture. */
    int toPictureX(int x) {
        return (int) Math.round((x - pictureX()) / pictureScale());
    }

    int toPictureY(int y) {
        return (int) Math.round((y - pictureY()) / pictureScale());
    }

    void setupMouseControls() {

        MouseAdapter mouseHandler = new MouseAdapter() {

            @Override
            public void mouseMoved(MouseEvent e) {
                game.pointerX = toPictureX(e.getX());
                game.pointerY = toPictureY(e.getY());
                updateButtonHover(game.pointerX, game.pointerY);
                aimAt(e);
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                aimAt(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                if (game.planetLevel != null && e.getButton() == MouseEvent.BUTTON1) {
                    game.planetLevel.explorer.fire = false;
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                game.hoveredButton = null;
                game.pointerX = -1;
                game.pointerY = -1;
            }

            @Override
            public void mousePressed(MouseEvent e) {

                if (game.transitions.covering() || game.ascension.playing()) {
                    return;             // the new screen is not shown yet (see Transitions), or the level 10 cinematic is playing
                }

                if (e.getButton() == MouseEvent.BUTTON1 && game.currentState == GamePanel.GameState.PLANET && game.planetLevel.briefing) {
                    if (game.planetLevel.closeBriefing()) {
                        game.sound.play(SoundManager.Sfx.CLICK);    // a click closes the controls card
                    }
                } else if (e.getButton() == MouseEvent.BUTTON1 && game.currentState == GamePanel.GameState.PLANET && !game.expeditionFlow.planetCleared()) {
                    aimAt(e);
                    game.planetLevel.explorer.fire = true;          // on a planet the mouse fires the blaster
                } else if (e.getButton() == MouseEvent.BUTTON1) {
                    handleClick(toPictureX(e.getX()), toPictureY(e.getY()));
                }

                game.hoveredButton = null;
                game.requestFocusInWindow();
            }
        };

        game.addMouseListener(mouseHandler);
        game.addMouseMotionListener(mouseHandler);
    }

    void handleClick(int x, int y) {

        // The level 10 cinematic cannot be skipped: a click does nothing while it plays
        if (game.ascension.playing()) {
            return;
        }

        // A click skips the flight through the wormhole, and the Expedition's ending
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

        // A click on the title screen launches the ship to the lobby (the launch always plays to the end)
        if (game.currentState == GamePanel.GameState.OPENING) {
            game.startLaunch();
            return;
        }
        if (game.currentState == GamePanel.GameState.LAUNCH) {
            return;
        }

        // A little click sound whenever a menu button is pressed
        if (game.currentState != GamePanel.GameState.UPGRADE && game.currentState != GamePanel.GameState.PLAYING) {
            for (Rectangle button : buttonsForCurrentState()) {
                if (button.contains(x, y)) {
                    game.sound.play(SoundManager.Sfx.CLICK);
                    break;
                }
            }
        }

        switch (game.currentState) {

            case MENU:
                if (Layout.PLAY_BUTTON.contains(x, y)) {
                    game.currentState = GamePanel.GameState.MODE_SELECT;
                } else if (Layout.HANGAR_BUTTON.contains(x, y)) {
                    game.station.openHangarFromMenu();
                } else if (Layout.QUESTS_BUTTON.contains(x, y)) {
                    game.progression.openProgress(GamePanel.GameState.MENU);
                } else if (Layout.LOBBY_SHIP_PREV.contains(x, y)) {
                    game.station.cycleLobbyShip(-1);
                } else if (Layout.LOBBY_SHIP_NEXT.contains(x, y)) {
                    game.station.cycleLobbyShip(1);
                } else if (Layout.ACHIEVEMENTS_BUTTON.contains(x, y)) {
                    game.currentState = GamePanel.GameState.ACHIEVEMENTS;
                } else if (Layout.SETTINGS_BUTTON.contains(x, y)) {
                    game.resetConfirmTimer = 0;
                    game.currentState = GamePanel.GameState.SETTINGS;
                } else if (Layout.HOWTO_BUTTON.contains(x, y)) {
                    game.helpPage = 0;
                    game.currentState = GamePanel.GameState.INSTRUCTIONS;
                }
                break;

            case MODE_SELECT:
                if (Layout.HARDCORE_BUTTON.contains(x, y)) {
                    if (game.progression.canPlay(GamePanel.GameMode.HARDCORE)) {
                        game.startGame(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.HARD);
                    }
                } else if (Layout.ADVENTURE_BUTTON.contains(x, y)) {
                    if (game.progression.canPlay(GamePanel.GameMode.ADVENTURE)) {
                        game.startGame(GamePanel.GameMode.ADVENTURE, GamePanel.Difficulty.MODERATE);
                    }
                } else if (Layout.LEVEL_BUTTON.contains(x, y)) {
                    if (game.progression.canPlay(GamePanel.GameMode.LEVEL)) {
                        game.currentState = GamePanel.GameState.DIFFICULTY_SELECT;
                    }
                } else if (Layout.EXPEDITION_BUTTON.contains(x, y)) {
                    if (game.progression.canPlay(GamePanel.GameMode.EXPEDITION)) {
                        game.startGame(GamePanel.GameMode.EXPEDITION, GamePanel.Difficulty.MODERATE);
                    }
                } else if (Layout.SELECT_BACK_BUTTON.contains(x, y)) {
                    game.currentState = GamePanel.GameState.MENU;
                }
                break;

            case RADAR:
                for (int i = 0; i < Layout.RADAR_CARDS.length; i++) {
                    if (Layout.RADAR_CARDS[i].contains(x, y)) {
                        game.expeditionFlow.selectRadarPlanet(i);
                    }
                }
                if (Layout.RADAR_LAUNCH.contains(x, y)) {
                    game.expeditionFlow.launchFlight();
                } else if (Layout.RADAR_OUTFIT.contains(x, y)) {
                    game.expeditionFlow.openOutfit(GamePanel.GameState.RADAR);
                } else if (Layout.RADAR_MENU.contains(x, y)) {
                    game.returnToMenu();
                }
                break;

            case SCAN:
                if (!game.expeditionFlow.scanDone()) {
                    game.scanTimer = ExpeditionScreens.SCAN_TICKS - 1;      // a click finishes the scan
                } else if (Layout.SCAN_LAND.contains(x, y) && !game.expedition.current.herShip) {
                    game.expeditionFlow.landOnPlanet();
                } else if (Layout.SCAN_LAND_ONLY.contains(x, y) && game.expedition.current.herShip) {
                    game.expeditionFlow.landOnPlanet();
                } else if (Layout.SCAN_LEAVE.contains(x, y) && !game.expedition.current.herShip) {
                    game.sound.play(SoundManager.Sfx.BOOST);
                    game.expeditionFlow.openSectorStation();
                } else if (Layout.SCAN_OUTFIT.contains(x, y)) {
                    game.expeditionFlow.openOutfit(GamePanel.GameState.SCAN);
                }
                break;

            case OUTFIT:
                for (int i = 0; i < Blaster.TRACKS; i++) {
                    if (Layout.OUTFIT_BUY[i].contains(x, y)) {
                        game.expeditionFlow.buyBlaster(i);
                    }
                }
                for (int i = 0; i < Layout.OUTFIT_HIRE.length; i++) {
                    if (Layout.OUTFIT_HIRE[i].contains(x, y)) {
                        game.expeditionFlow.hireAlly(i);
                    }
                }
                if (Layout.OUTFIT_BACK.contains(x, y)) {
                    game.expeditionFlow.closeOutfit();
                }
                break;

            case PLANET:
                if (game.expeditionFlow.planetCleared() && Layout.PLANET_TAKEOFF.contains(x, y)) {
                    game.expeditionFlow.takeOff();
                }
                break;

            case DIFFICULTY_SELECT:
                if (Layout.EASY_BUTTON.contains(x, y)) {
                    game.rounds.openLevelStation(GamePanel.Difficulty.EASY);
                } else if (Layout.MODERATE_BUTTON.contains(x, y)) {
                    game.rounds.openLevelStation(GamePanel.Difficulty.MODERATE);
                } else if (Layout.HARD_BUTTON.contains(x, y)) {
                    game.rounds.openLevelStation(GamePanel.Difficulty.HARD);
                } else if (Layout.SELECT_BACK_BUTTON.contains(x, y)) {
                    game.currentState = GamePanel.GameState.MODE_SELECT;
                }
                break;

            case SETTINGS:
                if (Layout.SPAWN_BUTTON.contains(x, y)) {
                    // Click FEW, NORMAL or MANY to pick it
                    for (int i = 0; i < Layout.SPAWN_SEGMENTS.length; i++) {
                        if (Layout.SPAWN_SEGMENTS[i].contains(x, y)) {
                            game.spawnRate = GamePanel.SpawnRate.values()[i];
                            game.saves.saveProgress();
                        }
                    }
                } else if (Layout.SOUND_BUTTON.contains(x, y)) {
                    game.sound.setSoundOn(!game.sound.isSoundOn());
                } else if (Layout.MUSIC_BUTTON.contains(x, y)) {
                    game.sound.setMusicOn(!game.sound.isMusicOn());
                } else if (Layout.RESET_BUTTON.contains(x, y)) {

                    // Two clicks in a row (within 3 seconds) erase the save data
                    if (game.resetConfirmTimer > 0) {
                        game.saves.resetSaveData();
                        game.resetConfirmTimer = 0;
                        game.sound.play(SoundManager.Sfx.BIG_EXPLODE);
                    } else {
                        game.resetConfirmTimer = 180;
                    }

                } else if (Layout.CHANGE_CONTROLS_BUTTON.contains(x, y)) {
                    game.keyboard.openControls();
                } else if (Layout.BACK_BUTTON.contains(x, y)) {
                    game.saves.saveProgress();
                    game.currentState = GamePanel.GameState.MENU;
                }
                break;

            case CONTROLS:
                if (Layout.CONTROLS_RESET.contains(x, y)) {
                    game.keyboard.resetControls();
                } else if (Layout.CONTROLS_BACK.contains(x, y)) {
                    game.rebindAction = null;
                    game.currentState = GamePanel.GameState.SETTINGS;
                } else {
                    boolean hit = false;
                    for (int i = 0; i < Layout.CONTROLS_CELLS.length; i++) {
                        for (int s = 0; s < Controls.SLOTS; s++) {
                            if (Layout.CONTROLS_CELLS[i][s].contains(x, y)) {
                                game.keyboard.startRebind(Controls.Action.values()[i], s);
                                hit = true;
                            }
                        }
                    }
                    if (!hit) {
                        game.rebindAction = null;        // a click anywhere else stops waiting
                    }
                }
                break;

            case INSTRUCTIONS:
                for (int i = 0; i < Layout.HELP_TABS.length; i++) {
                    if (Layout.HELP_TABS[i].contains(x, y)) {
                        game.helpPage = i;
                    }
                }

                if (Layout.HELP_BACK_BUTTON.contains(x, y)) {
                    game.currentState = GamePanel.GameState.MENU;
                }
                break;

            case STORY:
                game.sound.play(SoundManager.Sfx.CLICK);
                game.advanceStory();         // click anywhere to continue
                break;

            case ACHIEVEMENTS:
                if (Layout.HELP_BACK_BUTTON.contains(x, y)) {
                    game.currentState = GamePanel.GameState.MENU;
                }
                break;

            case TITLE_CARD:
                game.skipTitleCard();            // click anywhere to start now
                break;

            case PAINT_SHOP:
                game.paintShop.click(x, y);
                break;

            case PROGRESS:
                for (int i = 0; i < Layout.PROGRESS_SHIP_TABS.length; i++) {
                    if (Layout.PROGRESS_SHIP_TABS[i].contains(x, y)) {
                        game.progression.showProgressShip(i);
                    }
                }
                if (Layout.HELP_BACK_BUTTON.contains(x, y)) {
                    game.progression.closeProgress();
                } else if (game.screens.progress.hubButtonsShown() && Layout.HUB_PAINT_BUTTON.contains(x, y)) {
                    // The paint shop paints this tab's ship
                    int ship = game.progressShip;
                    game.station.setHangarShip(GamePanel.shipModeAt(ship), GamePanel.shipDifficultyAt(ship, game.hangarDifficulty));
                    game.paintShop.open(GamePanel.GameState.PROGRESS);
                } else if (game.screens.progress.hubButtonsShown() && Layout.HUB_RUSH_BUTTON.contains(x, y)) {
                    game.sound.play(SoundManager.Sfx.CLICK);
                    game.bossRush.start(game.progressShip);
                }
                break;

            case UPGRADE:
                Rectangle[] buyButtons = game.station.buyButtons();
                Rectangle[] sellButtons = game.station.sellButtons();

                for (int i = 0; i < buyButtons.length; i++) {
                    if (buyButtons[i].contains(x, y) && i == Upgrades.CANNONS && game.hangar.isMaxed(i) && !game.gear.showing()) {
                        game.weapons.cycleMaxWeapon();                    // a maxed Cannons card switches the max weapon
                    } else if (buyButtons[i].contains(x, y)) {
                        game.station.buyUpgrade(i);
                    } else if (sellButtons[i].contains(x, y)) {
                        game.station.sellUpgrade(i);
                    }
                }

                if (Layout.UNDO_BUTTON.contains(x, y)) {
                    game.station.undoHangar();
                } else if (Layout.AUTOPILOT_BUY.contains(x, y) && !game.gear.showing()) {
                    game.station.buyAutopilot();
                } else if (Layout.REPAIR_BUTTON.contains(x, y) && !game.hangarFromMenu) {
                    game.station.repairAllParts();
                } else if (game.hangarFromMenu && paintButtonShown() && Layout.MENU_PAINT_BUTTON.contains(x, y)) {
                    game.paintShop.open(GamePanel.GameState.UPGRADE);
                } else if (game.hangarFromMenu && (paintButtonShown() ? Layout.MENU_RESET_SHORT : Layout.MENU_RESET_BUTTON).contains(x, y)) {
                    game.station.resetAdventureUpgrades();
                } else if (game.gear.tabsShown() && game.gear.tabAt(x, y) >= 0) {
                    game.gear.show(game.gear.tabAt(x, y) == 1);
                } else if (game.hangarFromMenu && UpgradeStation.hangarTabAt(x, y) >= 0) {
                    game.station.switchHangarShip(Layout.HANGAR_TAB_MODES[UpgradeStation.hangarTabAt(x, y)], game.hangarDifficulty);
                } else if (game.hangarFromMenu && game.hangarMode == GamePanel.GameMode.LEVEL && UpgradeStation.levelShipTabAt(x, y) >= 0) {
                    game.station.switchHangarShip(GamePanel.GameMode.LEVEL, GamePanel.Difficulty.values()[UpgradeStation.levelShipTabAt(x, y)]);
                } else if (Layout.LAUNCH_BUTTON.contains(x, y)) {
                    game.sound.play(SoundManager.Sfx.CLICK);
                    game.station.finishUpgradeStation();
                }
                break;

            case PLAYING:
                for (int i = 0; i < Layout.QUICK_SLOTS.length; i++) {
                    if (Layout.QUICK_SLOTS[i].contains(x, y)) {
                        game.quickShop.quickBuy(i);
                    }
                }

                if (Layout.ABILITY_SLOTS[0].contains(x, y)) {
                    game.weapons.useNova();
                } else if (Layout.ABILITY_SLOTS[1].contains(x, y)) {
                    game.weapons.useOverdrive();
                }
                break;

            case PAUSED:
                if (Layout.MODAL_PRIMARY.contains(x, y)) {
                    game.navigation.togglePause();
                } else if (Layout.MODAL_SECONDARY.contains(x, y)) {
                    game.returnToMenu();
                } else if (Layout.PAUSE_QUESTS_BUTTON.contains(x, y)) {
                    game.progression.openProgress(GamePanel.GameState.PAUSED);
                }
                break;

            case MISSION_COMPLETE:
                if (Layout.RESULTS_PRIMARY.contains(x, y)) {
                    game.continueAfterMission();
                } else if (Layout.RESULTS_SECONDARY.contains(x, y)) {
                    game.returnToMenu();
                }
                break;

            case GAME_OVER:
                if (!game.battle.gameOverReady()) {
                    game.battle.skipGameOverAnimation();        // a click during the animation skips to the results
                } else if (Layout.RESULTS_PRIMARY.contains(x, y)) {
                    game.retry();
                } else if (Layout.RESULTS_SECONDARY.contains(x, y)) {
                    game.returnToMenu();
                }
                break;

            case VICTORY:
                if (game.expeditionFlow.lonelyEnding()) {
                    if (Layout.VICTORY_FIND_BUTTON.contains(x, y)) {
                        game.expeditionFlow.findHer();
                    } else if (Layout.VICTORY_MENU_SIDE.contains(x, y)) {
                        game.returnToMenu();
                    }
                } else if (Layout.VICTORY_BUTTON.contains(x, y)) {
                    game.returnToMenu();
                }
                break;

            default:
                break;
        }
    }

    Rectangle[] buttonsForCurrentState() {

        switch (game.currentState) {
            case MENU:
                return new Rectangle[]{Layout.PLAY_BUTTON, Layout.HANGAR_BUTTON, Layout.QUESTS_BUTTON, Layout.ACHIEVEMENTS_BUTTON, Layout.SETTINGS_BUTTON, Layout.HOWTO_BUTTON,
                                       Layout.LOBBY_SHIP_PREV, Layout.LOBBY_SHIP_NEXT};
            case ACHIEVEMENTS: {
                Rectangle[] list = Arrays.copyOf(Layout.ACHIEVEMENT_TILES, Layout.ACHIEVEMENT_TILES.length + 1);
                list[Layout.ACHIEVEMENT_TILES.length] = Layout.HELP_BACK_BUTTON;
                return list;
            }
            case PAINT_SHOP:
                return game.paintShop.buttons();
            case PROGRESS: {
                boolean hub = game.screens.progress.hubButtonsShown();
                Rectangle[] list = Arrays.copyOf(Layout.PROGRESS_SHIP_TABS, Layout.PROGRESS_SHIP_TABS.length + (hub ? 3 : 1));
                list[Layout.PROGRESS_SHIP_TABS.length] = Layout.HELP_BACK_BUTTON;
                if (hub) {
                    list[Layout.PROGRESS_SHIP_TABS.length + 1] = Layout.HUB_PAINT_BUTTON;
                    list[Layout.PROGRESS_SHIP_TABS.length + 2] = Layout.HUB_RUSH_BUTTON;
                }
                return list;
            }
            case MODE_SELECT:
                return new Rectangle[]{Layout.HARDCORE_BUTTON, Layout.ADVENTURE_BUTTON, Layout.LEVEL_BUTTON, Layout.EXPEDITION_BUTTON, Layout.SELECT_BACK_BUTTON};
            case RADAR:
                return new Rectangle[]{Layout.RADAR_CARDS[0], Layout.RADAR_CARDS[1], Layout.RADAR_CARDS[2], Layout.RADAR_LAUNCH, Layout.RADAR_OUTFIT, Layout.RADAR_MENU};
            case SCAN:
                if (!game.expeditionFlow.scanDone()) {
                    return new Rectangle[0];
                }
                return game.expedition.current.herShip
                    ? new Rectangle[]{Layout.SCAN_LAND_ONLY, Layout.SCAN_OUTFIT}
                    : new Rectangle[]{Layout.SCAN_LAND, Layout.SCAN_LEAVE, Layout.SCAN_OUTFIT};
            case OUTFIT: {
                ArrayList<Rectangle> list = new ArrayList<>(java.util.Arrays.asList(Layout.OUTFIT_BUY));
                list.addAll(java.util.Arrays.asList(Layout.OUTFIT_HIRE));
                list.add(Layout.OUTFIT_BACK);
                return list.toArray(new Rectangle[0]);
            }
            case PLANET:
                return game.expeditionFlow.planetCleared() ? new Rectangle[]{Layout.PLANET_TAKEOFF} : new Rectangle[0];
            case DIFFICULTY_SELECT:
                return new Rectangle[]{Layout.EASY_BUTTON, Layout.MODERATE_BUTTON, Layout.HARD_BUTTON, Layout.SELECT_BACK_BUTTON};
            case SETTINGS:
                return new Rectangle[]{Layout.SPAWN_SEGMENTS[0], Layout.SPAWN_SEGMENTS[1], Layout.SPAWN_SEGMENTS[2],
                                       Layout.SOUND_BUTTON, Layout.MUSIC_BUTTON, Layout.RESET_BUTTON, Layout.CHANGE_CONTROLS_BUTTON, Layout.BACK_BUTTON};
            case CONTROLS: {
                ArrayList<Rectangle> list = new ArrayList<>();
                for (Rectangle[] row : Layout.CONTROLS_CELLS) {
                    list.addAll(java.util.Arrays.asList(row));
                }
                list.add(Layout.CONTROLS_RESET);
                list.add(Layout.CONTROLS_BACK);
                return list.toArray(new Rectangle[0]);
            }
            case INSTRUCTIONS: {
                ArrayList<Rectangle> list = new ArrayList<>(Arrays.asList(Layout.HELP_TABS));
                list.add(Layout.HELP_BACK_BUTTON);
                return list.toArray(new Rectangle[0]);
            }
            case UPGRADE: {
                ArrayList<Rectangle> list = new ArrayList<>();
                Rectangle[] buyButtons = game.station.buyButtons();
                for (int i = 0; i < buyButtons.length; i++) {
                    list.add(buyButtons[i]);
                    list.add(game.station.sellButtons()[i]);
                }
                list.add(Layout.UNDO_BUTTON);
                if (!game.gear.showing()) {
                    list.add(Layout.AUTOPILOT_BUY);
                }
                if (game.gear.tabsShown()) {
                    list.addAll(java.util.Arrays.asList(game.gear.tabs()));
                }
                if (!game.hangarFromMenu) {
                    list.add(Layout.REPAIR_BUTTON);
                } else {
                    list.addAll(java.util.Arrays.asList(Layout.HANGAR_TABS));
                    if (game.hangarMode == GamePanel.GameMode.LEVEL) {
                        list.addAll(java.util.Arrays.asList(Layout.LEVEL_SHIP_TABS));
                    }
                    if (paintButtonShown()) {
                        list.add(Layout.MENU_RESET_SHORT);
                        list.add(Layout.MENU_PAINT_BUTTON);
                    } else {
                        list.add(Layout.MENU_RESET_BUTTON);
                    }
                }
                list.add(Layout.LAUNCH_BUTTON);
                return list.toArray(new Rectangle[0]);
            }
            case PLAYING: {
                ArrayList<Rectangle> list = new ArrayList<>(java.util.Arrays.asList(Layout.QUICK_SLOTS));
                list.addAll(java.util.Arrays.asList(Layout.ABILITY_SLOTS));
                return list.toArray(new Rectangle[0]);
            }
            case PAUSED:
                return new Rectangle[]{Layout.MODAL_PRIMARY, Layout.MODAL_SECONDARY, Layout.PAUSE_QUESTS_BUTTON};
            case MISSION_COMPLETE:
            case GAME_OVER:
                return new Rectangle[]{Layout.RESULTS_PRIMARY, Layout.RESULTS_SECONDARY};
            case VICTORY:
                return game.expeditionFlow.lonelyEnding() ? new Rectangle[]{Layout.VICTORY_FIND_BUTTON, Layout.VICTORY_MENU_SIDE} : new Rectangle[]{Layout.VICTORY_BUTTON};
            default:
                return new Rectangle[0];
        }
    }

    void updateButtonHover(int x, int y) {

        game.hoveredButton = null;

        for (Rectangle button : buttonsForCurrentState()) {
            if (button.contains(x, y)) {
                game.hoveredButton = button;
                break;
            }
        }
    }

    /** The mouse moved: on a planet the blaster aims at it. */
    void aimAt(MouseEvent e) {

        game.planetMouseX = toPictureX(e.getX());
        game.planetMouseY = toPictureY(e.getY());
        if (game.planetLevel != null && game.currentState == GamePanel.GameState.PLANET) {
            game.planetLevel.explorer.aiming = true;
        }
    }

    /** The main-menu hangar shows a PAINT button beside the reset for a ship at the top level (not on the SPACEMAN tab). */
    boolean paintButtonShown() {
        return game.hangarFromMenu && !game.gear.showing() && game.hangar.isTopLevel();
    }
}
