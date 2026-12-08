package starlightrescue;

import java.util.ArrayList;
import java.util.List;
import starlightrescue.Achievements.Achievement;

/**
 * Level mode's rounds: when a round ends, how much tougher each one gets, its bosses, and
 * the upgrade station between rounds.
 */
final class LevelRounds {

    private final GamePanel game;

    LevelRounds(GamePanel game) {
        this.game = game;
    }

    /** True during a LEVEL run, which goes on in rounds until the ship is destroyed. */
    boolean endlessLevel() {
        return game.selectedMode == GamePanel.GameMode.LEVEL && game.mission != null;
    }

    /**
     * Aliens destroyed so far in this LEVEL round. Each round counts from 0: aliens shot down
     * during the last round's boss fight (its escorts, the final wave) don't count towards
     * this one, so its boss never arrives early.
     */
    int roundKills() {
        return game.enemiesDefeated - game.roundStartKills;
    }

    /** The kill count at which this LEVEL round ends. */
    int roundEnd() {
        return game.roundStartKills + game.missionTarget;
    }

    /** How far through this LEVEL round (0.0 - 1.0). Anywhere else, the mission's progress. */
    double roundProgress() {

        if (!endlessLevel() || game.missionTarget <= 0) {
            return game.progress();
        }

        double done = roundKills() / (double) game.missionTarget;
        return Math.max(0.0, Math.min(1.0, done));
    }

    /** This LEVEL round's bosses, in order: the level's own, and any that join from later rounds. */
    List<Mission.BossSpec> roundBosses() {

        List<Mission.BossSpec> list = new ArrayList<>();

        for (Mission.BossSpec spec : game.mission.bosses) {
            if (spec.fromRound <= game.levelRound) {
                list.add(spec);
            }
        }

        return list;
    }

    /** 1.0 in the first LEVEL round, then perRound more each round, up to 1 + max. 1.0 outside LEVEL mode. */
    double roundBoost(double perRound, double max) {
        return endlessLevel() ? 1.0 + Math.min(max, perRound * game.levelRound) : 1.0;
    }

    /**
     * A LEVEL round is cleared: a bonus, then the upgrade station with this difficulty's
     * ship, then the next round, faster and tougher. The run only ends when the ship does.
     */
    void completeLevelRound(String summary) {

        game.missionSummary = summary;
        game.shooting = false;
        game.enemyBullets.clear();

        game.sound.play(SoundManager.Sfx.MISSION_COMPLETE);
        game.progression.gainXp(80);
        game.score += 500 * (game.levelRound + 1);

        if (!game.lifeLostThisMission) {
            game.progression.unlock(Achievement.UNTOUCHABLE);
        }

        if (game.selectedDifficulty == GamePanel.Difficulty.HARD && game.levelRound == 0) {
            game.progression.unlock(Achievement.HARD_WON);
        }

        // The next round: its bosses come again, the aliens come sooner, and a final wave waits at its end
        game.levelRound++;
        game.roundStartKills = game.enemiesDefeated;
        game.nextBossIndex = 0;
        game.finalWaveSprung = false;
        game.finalWaveLeft = 0;
        game.lifeLostThisMission = false;
        game.currentEnemySpawnInterval = Math.max(GamePanel.MIN_SPAWN_INTERVAL,
            (int) Math.round(game.baseEnemySpawnInterval * Math.max(0.5, 1.0 - GamePanel.ROUND_SPAWN * game.levelRound)));
        game.saves.saveProgress();

        game.levelStationMidRun = true;
        game.station.openUpgradeStation(() -> {
            game.levelStationMidRun = false;
            game.refreshPlayerLoadout();
            game.background.setScene(game.mission.scene);
            game.background.setSky(game.battleSky());
            game.damageCooldown = 90;
            game.spawnCooldown = 90;
            game.bannerTitle = "ROUND " + (game.levelRound + 1);
            game.bannerSubtitle = "FASTER, TOUGHER, AND MORE OF THEM";
            game.bannerTimer = GamePanel.BANNER_TIME;
            game.currentState = GamePanel.GameState.PLAYING;
        }, false);
    }

    /**
     * LEVEL mode, before a run: the upgrade station opens with this difficulty's own
     * ship and credits. LAUNCH starts the level; ESC goes back to the difficulties.
     */
    void openLevelStation(GamePanel.Difficulty difficulty) {

        game.selectedMode = GamePanel.GameMode.LEVEL;
        game.selectedDifficulty = difficulty;
        game.levelStationMidRun = false;
        game.station.setHangarShip(GamePanel.GameMode.LEVEL, difficulty);
        game.parts.reset();              // a Level run always starts with every part at 100%
        game.sound.play(SoundManager.Sfx.CLICK);
        game.station.openUpgradeStation(() -> game.startGame(GamePanel.GameMode.LEVEL, difficulty), false);
    }
}
