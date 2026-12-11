package starlightrescue;

import java.awt.Rectangle;

import starlightrescue.Achievements.Achievement;

/**
 * The upgrade station (the hangar): which ship it shows, buying and selling upgrades, undo,
 * repairs and resetting a ship.
 */
final class UpgradeStation {

    private final GamePanel game;

    UpgradeStation(GamePanel game) {
        this.game = game;
    }

    /** Switches to the upgrade profile of a mode (for LEVEL, the Level ship last shown). */
    void setHangarMode(GamePanel.GameMode mode) {
        setHangarShip(mode, game.hangarDifficulty);
    }

    /** Switches to a profile: a mode's ship, or for LEVEL a difficulty's ship. Undo can't cross profiles, so its history is cleared. */
    void setHangarShip(GamePanel.GameMode mode, GamePanel.Difficulty difficulty) {

        if (mode != game.hangarMode) {
            game.hangarGear = false;         // another ship: back to its SHIP tab
        }
        game.hangarMode = mode;
        game.hangarDifficulty = difficulty;
        game.hangar = game.profileFor(mode, difficulty);
        game.undoStack.clear();
        game.previewPlayer.setLoadout(game.hangar);
    }

    /** A hangar tab was clicked: show that ship (a half-done reset is cancelled). A locked ship's tab only says when it opens. */
    void switchHangarShip(GamePanel.GameMode mode, GamePanel.Difficulty difficulty) {

        if (mode == game.hangarMode && difficulty == game.hangarDifficulty) {
            return;
        }

        if (!game.progression.shipOpen(mode)) {
            game.sound.play(SoundManager.Sfx.EMPTY);
            showUpgradeMessage(Progression.lockedShipMessage(mode), false);
            return;
        }

        game.sound.play(SoundManager.Sfx.CLICK);
        game.resetConfirmTimer = 0;
        game.bay.reset();
        setHangarShip(mode, difficulty);
    }

    /** Which mode tab of the main-menu hangar (see Layout.HANGAR_TAB_MODES) is at this point, or -1. */
    static int hangarTabAt(int x, int y) {

        for (int i = 0; i < Layout.HANGAR_TABS.length; i++) {
            if (Layout.HANGAR_TABS[i].contains(x, y)) {
                return i;
            }
        }

        return -1;
    }

    /** Which Level ship tab (0 = Easy, 1 = Moderate, 2 = Hard) is at this point, or -1. */
    static int levelShipTabAt(int x, int y) {

        for (int i = 0; i < Layout.LEVEL_SHIP_TABS.length; i++) {
            if (Layout.LEVEL_SHIP_TABS[i].contains(x, y)) {
                return i;
            }
        }

        return -1;
    }

    /**
     * The lobby's arrows: the next (or previous) ship of the six, Adventure, Hardcore, the
     * Easy, Moderate and Hard Level ships, and the Expedition ship. A locked ship (the
     * Expedition ship, before Expedition opens) is stepped over. The hangar then opens on
     * that ship too.
     */
    void cycleLobbyShip(int step) {

        int index = GamePanel.shipIndex(game.hangarMode, game.hangarDifficulty);
        for (int tries = 0; tries < GamePanel.SHIP_COUNT; tries++) {
            index = Math.floorMod(index + step, GamePanel.SHIP_COUNT);
            if (game.progression.shipOpen(GamePanel.shipModeAt(index))) {
                break;
            }
        }
        setHangarShip(GamePanel.shipModeAt(index), GamePanel.shipDifficultyAt(index, game.hangarDifficulty));
    }

    /**
     * Shows the hangar. "onFinish" runs when the player launches (or goes back).
     * fromMenu = true when it was opened from the main menu.
     */
    void openUpgradeStation(Runnable onFinish, boolean fromMenu) {

        game.upgradeOnFinish = onFinish;
        game.hangarFromMenu = fromMenu;
        game.upgradeMessage = "";
        game.upgradeMessageTimer = 0;
        game.undoStack.clear();
        game.bay.reset();
        game.preview.stop();

        game.shooting = false;
        game.bullets.clear();
        game.enemyBullets.clear();

        game.previewPlayer.setLoadout(game.hangar);

        game.background.setScene(SpaceBackground.Scene.DEFAULT);
        game.currentState = GamePanel.GameState.UPGRADE;
    }

    void openHangarFromMenu() {

        game.parts.reset();

        openUpgradeStation(() -> {
            game.saves.saveProgress();
            game.currentState = GamePanel.GameState.MENU;
        }, true);
    }

    void finishUpgradeStation() {

        game.undoStack.clear();

        Runnable next = game.upgradeOnFinish;
        game.upgradeOnFinish = null;

        if (next != null) {
            next.run();
        }
    }

    /** Remembers the hangar as it is now, so the next action can be undone. */
    void pushUndo(String label) {

        game.undoStack.push(new GamePanel.HangarState(game.hangar.levelsSnapshot(), game.blaster.levelsSnapshot(),
                                       game.hangar.getCredits(), game.parts.snapshot(), game.lives, label));

        while (game.undoStack.size() > 30) {
            game.undoStack.removeLast();
        }
    }

    /** The BUY buttons on the cards showing: the ship's six, or the blaster's four on the SPACEMAN tab. */
    Rectangle[] buyButtons() {
        return game.gear.showing() ? Layout.GEAR_BUY : Layout.BUY_BUTTONS;
    }

    Rectangle[] sellButtons() {
        return game.gear.showing() ? Layout.GEAR_SELL : Layout.SELL_BUTTONS;
    }

    void buyUpgrade(int track) {

        if (game.gear.showing()) {
            if (track < Blaster.TRACKS) {
                game.gear.buy(track);        // the SPACEMAN tab: the blaster's upgrades
            }
            return;
        }

        if (game.hangar.isMaxed(track)) {

            game.sound.play(SoundManager.Sfx.EMPTY);
            showUpgradeMessage(Upgrades.NAMES[track] + " IS FULLY UPGRADED", false);

        } else if (!game.hangar.levelMet(track)) {

            // Upgrades are gated by your player level, which comes from the experience you earn
            game.sound.play(SoundManager.Sfx.EMPTY);
            showUpgradeMessage("NEEDS PLAYER LEVEL " + game.hangar.levelNeeded(track) + " - EARN XP BY PLAYING", false);

        } else if (!game.hangar.canAfford(track)) {

            game.sound.play(SoundManager.Sfx.EMPTY);
            showUpgradeMessage("NOT ENOUGH CREDITS - YOU NEED " + game.hangar.nextCost(track), false);

        } else {

            boolean wasPhase2 = game.hangar.isPhase2(track);
            pushUndo(game.hangar.displayName(track) + " UPGRADE");
            game.hangar.buy(track);

            // Armour repairs the ship straight away
            if (track == Upgrades.HULL && !wasPhase2) {
                game.lives = Math.min(GamePanel.MAX_LIVES, game.lives + 1);
            }

            game.previewPlayer.setLoadout(game.hangar);
            game.sound.play(SoundManager.Sfx.UPGRADE);
            game.bay.install(track, game.hangar.ownedName(track));     // the arms fit the new part

            if (!wasPhase2 && game.hangar.isPhase2(track) && !game.hangar.isMaxed(track)) {
                showUpgradeMessage(Upgrades.NAMES[track] + " MAXED - " + Upgrades.PHASE2_NAMES[track] + " UNLOCKED!", true);
            } else {
                showUpgradeMessage(game.hangar.ownedName(track) + " UPGRADED: " + game.hangar.currentText(track), true);
            }

            if (game.hangar.isFullyUpgraded()) {
                game.progression.unlock(Achievement.FULLY_LOADED);
            }

            if (track == Upgrades.CANNONS && game.hangar.isMaxed(track)) {
                game.progression.unlock(Achievement.CANNON_MASTER);
            }

            game.saves.saveProgress();
        }
    }

    /** The main-menu hangar can reset the Adventure, Level and Expedition ships (not Hardcore's). */
    boolean canResetShip() {
        return game.hangarFromMenu && game.hangarMode != GamePanel.GameMode.HARDCORE;
    }

    /**
     * From the main-menu hangar (Adventure, a Level ship or the Expedition ship): every upgrade
     * goes back to how the ship started (brand new, or the ship that mode starts with). The full
     * price is refunded, so the next build starts from scratch.
     * Asks for a second click first, so it can't happen by accident.
     */
    void resetAdventureUpgrades() {

        if (!canResetShip()) {
            return;
        }

        if (game.gear.showing()) {
            game.gear.reset();               // the SPACEMAN tab resets the blaster instead
            return;
        }

        String name = game.shipName().toUpperCase();

        if (game.hangar.creditsSpent() == 0) {
            game.sound.play(SoundManager.Sfx.EMPTY);
            showUpgradeMessage(game.hangarMode == GamePanel.GameMode.ADVENTURE ? "ADVENTURE SHIP IS ALREADY BRAND NEW"
                                                                : name + " SHIP HAS NO UPGRADES YET", false);
            return;
        }

        if (game.resetConfirmTimer == 0) {
            game.resetConfirmTimer = 180;
            game.sound.play(SoundManager.Sfx.CLICK);
            showUpgradeMessage("CLICK RESET AGAIN TO START " + name + " UPGRADES OVER", false);
            return;
        }

        game.resetConfirmTimer = 0;
        int refund = game.hangar.creditsSpent();

        pushUndo(name + " RESET");
        game.hangar.resetUpgrades();

        game.previewPlayer.setLoadout(game.hangar);
        game.sound.play(SoundManager.Sfx.REFUND);
        game.bay.remove(-1, "ALL UPGRADES");
        showUpgradeMessage(name + " UPGRADES RESET  +" + refund + " CREDITS", true);
        game.saves.saveProgress();
    }

    /** Sells the top level of an upgrade for part of its price. */
    void sellUpgrade(int track) {

        if (game.gear.showing()) {
            if (track < Blaster.TRACKS) {
                game.gear.sell(track);
            }
            return;
        }

        if (!game.hangar.canRefund(track)) {
            game.sound.play(SoundManager.Sfx.EMPTY);
            showUpgradeMessage("NOTHING TO REFUND ON " + Upgrades.NAMES[track], false);
            return;
        }

        boolean phase1Hull = (track == Upgrades.HULL && game.hangar.getLevel(track) <= game.hangar.getPhase1Max(track));
        int value = game.hangar.refundValue(track);
        String name = game.hangar.ownedName(track);

        pushUndo(name + " REFUND");
        game.hangar.refund(track);

        // Selling armour in the middle of a run takes away the life it gave
        if (phase1Hull && !game.hangarFromMenu) {
            game.lives = Math.max(1, game.lives - 1);
        }

        game.previewPlayer.setLoadout(game.hangar);
        game.sound.play(SoundManager.Sfx.REFUND);
        game.bay.remove(track, name);                             // the arms take the part off
        showUpgradeMessage(name + " REFUNDED  +" + value + " CREDITS", true);
        game.saves.saveProgress();
    }

    /** Buys the AUTOPILOT (key 7): only once every track is maxed and the pilot is at the top level. */
    void buyAutopilot() {

        Upgrades ship = game.hangar;
        if (game.gear.showing()) {
            return;
        }
        if (ship.hasAutopilot()) {
            game.sound.play(SoundManager.Sfx.EMPTY);
            showUpgradeMessage("THE AUTOPILOT IS ALREADY FITTED", false);
        } else if (!ship.isFullyUpgraded()) {
            game.sound.play(SoundManager.Sfx.EMPTY);
            showUpgradeMessage("AUTOPILOT: MAX OUT ALL SIX UPGRADES FIRST", false);
        } else if (!ship.isTopLevel()) {
            game.sound.play(SoundManager.Sfx.EMPTY);
            showUpgradeMessage("AUTOPILOT: REACH PLAYER LEVEL " + Upgrades.MAX_PLAYER_LEVEL + " FIRST", false);
        } else if (!ship.canBuyAutopilot()) {
            game.sound.play(SoundManager.Sfx.EMPTY);
            showUpgradeMessage("NOT ENOUGH CREDITS - YOU NEED " + ship.autopilotCost(), false);
        } else {
            pushUndo("AUTOPILOT");
            ship.buyAutopilot();
            game.sound.play(SoundManager.Sfx.UPGRADE);
            game.bay.install(Upgrades.ENGINES, "AUTOPILOT");
            showUpgradeMessage("AUTOPILOT FITTED: PRESS " + game.controls.keyName(Controls.Action.AUTOPILOT).toUpperCase() + " IN BATTLE", true);
            game.saves.saveProgress();
        }
    }

    /** Sells the AUTOPILOT back (Shift + 7). */
    void sellAutopilot() {

        if (game.gear.showing()) {
            return;
        }
        if (!game.hangar.hasAutopilot()) {
            game.sound.play(SoundManager.Sfx.EMPTY);
            showUpgradeMessage("NO AUTOPILOT TO REFUND", false);
            return;
        }
        int value = game.hangar.autopilotRefund();
        pushUndo("AUTOPILOT REFUND");
        game.hangar.refundAutopilot();
        game.autopilotOn = false;
        game.sound.play(SoundManager.Sfx.REFUND);
        showUpgradeMessage("AUTOPILOT REFUNDED  +" + value + " CREDITS", true);
        game.saves.saveProgress();
    }

    /** Fully repairs all ship parts, if you can pay for it. */
    void repairAllParts() {

        int cost = game.parts.repairAllCost();

        if (cost <= 0) {
            showUpgradeMessage("ALL SYSTEMS ARE ALREADY AT 100%", true);
            return;
        }

        if (game.hangar.getCredits() < cost) {
            game.sound.play(SoundManager.Sfx.EMPTY);
            showUpgradeMessage("REPAIRS COST " + cost + " CREDITS", false);
            return;
        }

        pushUndo("REPAIRS");
        game.hangar.addCredits(-cost);
        game.parts.reset();
        game.bay.repair();                                        // the arms patch up the hull

        game.sound.play(SoundManager.Sfx.UPGRADE);
        showUpgradeMessage("SHIP FULLY REPAIRED  -" + cost + " CREDITS", true);
        game.saves.saveProgress();
    }

    /** Takes back the last buy, refund or repair, with a full refund. */
    void undoHangar() {

        if (game.undoStack.isEmpty()) {
            game.sound.play(SoundManager.Sfx.EMPTY);
            showUpgradeMessage("NOTHING TO UNDO", false);
            return;
        }

        GamePanel.HangarState state = game.undoStack.pop();

        game.hangar.restoreLevels(state.levels);
        game.blaster.restoreLevels(state.gear);
        game.hangar.setCredits(state.credits);
        game.parts.restore(state.parts);
        game.lives = state.lives;

        game.previewPlayer.setLoadout(game.hangar);
        game.sound.play(SoundManager.Sfx.UNDO);
        showUpgradeMessage("UNDONE: " + state.label, true);
        game.saves.saveProgress();
    }

    void showUpgradeMessage(String text, boolean good) {

        game.upgradeMessage = text;
        game.upgradeMessageGood = good;
        game.upgradeMessageTimer = 160;
    }
}
