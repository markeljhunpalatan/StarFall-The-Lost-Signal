package starlightrescue;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;

/**
 * Saves and loads progress (savedata.properties): every ship's upgrades and level, the
 * achievements, the settings, the keys and the best scores.
 */
final class SaveGame {

    private final GamePanel game;

    SaveGame(GamePanel game) {
        this.game = game;
    }

    String scoreKey() {

        if (game.selectedMode == GamePanel.GameMode.LEVEL) {
            return "level_" + game.selectedDifficulty.name().toLowerCase();
        }

        return game.selectedMode.name().toLowerCase();
    }

    int bestFor(String key) {

        try {
            return Integer.parseInt(game.saveData.getProperty(key, "0"));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    void recordScore() {

        // The Boss Rush keeps its own records (see BossRush), not Hardcore's best score
        if (game.bossRush.active) {
            game.bossRush.record();
            saveProgress();
            return;
        }

        if (game.score > bestFor(scoreKey())) {
            game.saveData.setProperty(scoreKey(), String.valueOf(game.score));
            game.newHighScore = true;
        }

        // LEVEL runs are endless: the furthest round reached is kept too
        if (game.rounds.endlessLevel() && game.levelRound + 1 > bestFor(scoreKey() + "_round")) {
            game.saveData.setProperty(scoreKey() + "_round", String.valueOf(game.levelRound + 1));
        }

        saveProgress();
    }

    /** The spawn quantity saved as "few", "normal" or "many". Anything else gives NORMAL. */
    static GamePanel.SpawnRate parseSpawnRate(String text) {

        for (GamePanel.SpawnRate rate : GamePanel.SpawnRate.values()) {
            if (rate.name().equalsIgnoreCase(text)) {
                return rate;
            }
        }

        return GamePanel.SpawnRate.NORMAL;
    }

    void loadSaveData() {

        File file = new File(GamePanel.SAVE_FILE);

        if (GamePanel.NO_SAVE || !file.exists()) {
            return;
        }

        try (FileInputStream in = new FileInputStream(file)) {

            game.saveData.load(in);

            for (GamePanel.GameMode mode : GamePanel.SHIP_MODES) {
                game.profiles.get(mode).load(game.saveData, GamePanel.profilePrefix(mode));
            }

            loadLevelShips();

            game.achievements.load(game.saveData);
            game.blaster.load(game.saveData);

            game.sound.setSoundOn(!"off".equals(game.saveData.getProperty("sound")));
            game.sound.setMusicOn(!"off".equals(game.saveData.getProperty("music")));
            game.spawnRate = parseSpawnRate(game.saveData.getProperty("spawns"));
            game.controls.load(game.saveData);

        } catch (IOException e) {
            System.out.println("Could not read the save file: " + e.getMessage());
        }
    }

    /**
     * Reads each LEVEL difficulty's ship. A save from before Level ships had one shared
     * Level profile ("level."): each difficulty takes its credits, level and quest (its
     * ship starts as that difficulty's ship), and the old keys are removed.
     */
    void loadLevelShips() {

        boolean oldShared = Upgrades.saved(game.saveData, GamePanel.profilePrefix(GamePanel.GameMode.LEVEL));

        for (GamePanel.Difficulty difficulty : GamePanel.Difficulty.values()) {
            String prefix = Upgrades.saved(game.saveData, GamePanel.levelPrefix(difficulty)) || !oldShared
                ? GamePanel.levelPrefix(difficulty)
                : GamePanel.profilePrefix(GamePanel.GameMode.LEVEL);
            game.levelProfiles.get(difficulty).load(game.saveData, prefix);
        }

        if (oldShared) {
            Upgrades.forget(game.saveData, GamePanel.profilePrefix(GamePanel.GameMode.LEVEL));
        }
    }

    /** Writes best scores, the wallet, the ship's upgrades and the sound settings to disk. */
    synchronized void saveProgress() {

        if (GamePanel.NO_SAVE) {
            return;
        }

        for (GamePanel.GameMode mode : GamePanel.SHIP_MODES) {
            game.profiles.get(mode).save(game.saveData, GamePanel.profilePrefix(mode));
        }

        for (GamePanel.Difficulty difficulty : GamePanel.Difficulty.values()) {
            game.levelProfiles.get(difficulty).save(game.saveData, GamePanel.levelPrefix(difficulty));
        }

        game.achievements.save(game.saveData);
        game.blaster.save(game.saveData);
        game.bounties.save();

        game.saveData.setProperty("sound", game.sound.isSoundOn() ? "on" : "off");
        game.saveData.setProperty("music", game.sound.isMusicOn() ? "on" : "off");
        game.saveData.setProperty("spawns", game.spawnRate.name().toLowerCase());
        game.controls.save(game.saveData);

        try (FileOutputStream out = new FileOutputStream(GamePanel.SAVE_FILE)) {
            game.saveData.store(out, "Starfall save data");
        } catch (IOException e) {
            System.out.println("Could not save progress: " + e.getMessage());
        }
    }

    /** Erases every mode's wallet and ship, the best scores and the achievements. */
    void resetSaveData() {

        for (Upgrades profile : game.profiles.values()) {
            profile.reset();
        }

        for (Upgrades profile : game.levelProfiles.values()) {
            profile.reset();
        }

        game.achievements.reset();
        game.blaster.reset();
        game.saveData.clear();

        // Back to pilot level 1: if the ship on show is locked again, show Adventure's
        if (!game.progression.shipOpen(game.hangarMode)) {
            game.station.setHangarShip(GamePanel.GameMode.ADVENTURE, game.hangarDifficulty);
        }
        game.previewPlayer.setLoadout(game.hangar);
        saveProgress();
    }
}
