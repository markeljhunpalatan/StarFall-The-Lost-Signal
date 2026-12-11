package starlightrescue;

import starlightrescue.Achievements.Achievement;

/**
 * The pilot's progress: XP and levels, quests, achievements, which modes are open, and the
 * Quests screen's ship tabs.
 */
final class Progression {

    private final GamePanel game;

    Progression(GamePanel game) {
        this.game = game;
    }

    /** Opens the level bar and quest list, on the ship in use. BACK returns to returnTo. */
    void openProgress(GamePanel.GameState returnTo) {

        game.progressReturn = returnTo;
        game.progressShip = GamePanel.shipIndex(game.hangarMode, game.hangarDifficulty);
        game.shooting = false;
        game.currentState = GamePanel.GameState.PROGRESS;
    }

    void closeProgress() {
        game.currentState = game.progressReturn;
    }

    /** Shows another ship's level (just to look: the ship in use does not change). A locked ship's tab only buzzes. */
    void showProgressShip(int index) {

        int i = Math.floorMod(index, GamePanel.SHIP_COUNT);
        if (!shipOpen(GamePanel.shipModeAt(i))) {
            game.sound.play(SoundManager.Sfx.EMPTY);
            return;
        }
        game.progressShip = i;
    }

    /** The arrow keys: the next (or previous) ship's level, stepping over a locked ship. */
    void stepProgressShip(int step) {

        int i = game.progressShip;
        for (int tries = 0; tries < GamePanel.SHIP_COUNT; tries++) {
            i = Math.floorMod(i + step, GamePanel.SHIP_COUNT);
            if (shipOpen(GamePanel.shipModeAt(i))) {
                break;
            }
        }
        game.progressShip = i;
    }

    /**
     * Whether a ship can be picked in the lobby, the hangar and the Quests screen. The
     * Expedition ship waits until Expedition itself opens (pilot level 3, or finishing
     * Adventure), so it can't be built up before the mode can be played.
     */
    boolean shipOpen(GamePanel.GameMode mode) {
        return mode != GamePanel.GameMode.EXPEDITION || modeUnlocked(mode);
    }

    /** What a locked ship's tab says when it is clicked. */
    static String lockedShipMessage(GamePanel.GameMode mode) {
        return mode.title.toUpperCase() + " OPENS AT PILOT LEVEL " + mode.unlockLevel
             + (mode == GamePanel.GameMode.EXPEDITION ? " OR BY FINISHING ADVENTURE" : "");
    }

    /** The ship the pilot level screen shows. */
    Upgrades progressProfile() {
        int i = game.progressShip;
        return game.profileFor(GamePanel.shipModeAt(i), GamePanel.shipDifficultyAt(i, game.hangarDifficulty));
    }

    static String progressShipName(int index) {
        String[] names = {"Adventure", "Hardcore", "Easy level", "Moderate level", "Hard level", "Expedition"};
        return names[index];
    }

    /** Your pilot level: the highest level of any of your ships. It decides which modes are open. */
    int pilotLevel() {

        int best = 1;
        for (Upgrades ship : game.profiles.values()) {
            best = Math.max(best, ship.playerLevel());
        }
        for (Upgrades ship : game.levelProfiles.values()) {
            best = Math.max(best, ship.playerLevel());
        }
        return best;
    }

    /** Whether a mode is open at your pilot level. */
    boolean modeUnlocked(GamePanel.GameMode mode) {
        if (mode == GamePanel.GameMode.EXPEDITION && game.achievements.isUnlocked(Achievement.SIGNAL_FOUND)) {
            return true;            // finishing Adventure opens it too: her search goes on there
        }
        return GamePanel.UNLOCK_ALL || pilotLevel() >= mode.unlockLevel;
    }

    /** True if the mode is open; if not, the card shakes and a buzz says it is locked. */
    boolean canPlay(GamePanel.GameMode mode) {

        if (modeUnlocked(mode)) {
            return true;
        }
        game.lockedMode = mode;
        game.lockedClickFrame = game.frame;
        game.sound.play(SoundManager.Sfx.EMPTY);
        return false;
    }

    /**
     * Experience for playing. It fills the level bar; the level only goes up once the
     * bar is full AND the level's quest is done (see Quest). A new level announces
     * itself and saves the profile (XP is saved then, rather than on every kill).
     */
    void gainXp(int amount) {

        boolean wasFull = game.hangar.xpFull();
        int starsBefore = game.hangar.starRank();
        game.hangar.addXp(amount);
        game.xpEarned += amount;

        // Past the top level the XP earns star ranks
        if (game.hangar.starRank() > starsBefore) {
            int stars = game.hangar.starRank();
            game.bannerTitle = "STAR RANK " + stars;
            game.bannerSubtitle = "+" + game.hangar.starCreditBonus() + "% CREDITS AND " + game.hangar.starRestockBonus()
                                + "% QUICKER RESTOCKS" + (game.hangar.maxStars() ? "  -  EVERY STAR EARNED" : "");
            game.bannerTimer = GamePanel.BANNER_TIME;
            game.sound.play(SoundManager.Sfx.UPGRADE);
            game.saves.saveProgress();
            return;
        }

        if (!checkLevelUp() && !wasFull && game.hangar.xpFull()) {

            // The bar has just filled, but the quest is not done yet: say what is still needed
            game.bannerTitle = "LEVEL " + (game.hangar.playerLevel() + 1) + " IS READY";
            game.bannerSubtitle = "FINISH THE QUEST: " + game.hangar.currentQuest().text.toUpperCase();
            game.bannerTimer = GamePanel.BANNER_TIME;
        }
    }

    /** Something a quest may count has happened (see Quest). */
    void questEvent(Quest.Goal goal, int amount) {

        game.bounties.event(goal, amount);          // the day's star bounties count the same things

        if (!game.hangar.questEvent(goal, amount)) {
            return;
        }

        // The quest is done: the level comes now if the bar is full, or as soon as it fills
        if (!checkLevelUp()) {
            game.bannerTitle = "QUEST COMPLETE";
            game.bannerSubtitle = "EARN " + game.hangar.xpToNextLevel() + " MORE XP TO REACH LEVEL " + (game.hangar.playerLevel() + 1);
            game.bannerTimer = GamePanel.BANNER_TIME;
            game.sound.play(SoundManager.Sfx.PICKUP);
            game.saves.saveProgress();
        }
    }

    /** Goes up a level if the level bar is full and the quest is done. Returns true if it did. */
    boolean checkLevelUp() {

        int pilotBefore = pilotLevel();

        if (!game.hangar.tryLevelUp()) {
            return false;
        }

        game.bannerTitle = "LEVEL " + game.hangar.playerLevel();
        game.bannerSubtitle = game.hangar.isTopLevel() ? "TOP LEVEL: STAR RANKS, BOUNTIES AND BOSS RUSH ARE OPEN" : "NEW UPGRADES CAN NOW BE BOUGHT";
        for (GamePanel.GameMode m : GamePanel.GameMode.values()) {
            if (m.unlockLevel > pilotBefore && m.unlockLevel <= pilotLevel() && !GamePanel.UNLOCK_ALL) {
                game.bannerSubtitle = m.title.toUpperCase() + " MODE UNLOCKED";
            }
        }
        game.bannerTimer = GamePanel.BANNER_TIME;
        game.sound.play(SoundManager.Sfx.UPGRADE);
        game.saves.saveProgress();
        return true;
    }

    /** Unlocks an achievement once, saves it, and queues its pop-up. */
    void unlock(Achievement achievement) {

        if (game.achievements.unlock(achievement)) {
            game.toasts.add(achievement);
            game.newUnlocks.add(achievement);
            game.saves.saveProgress();
        }
    }
}
