package starlightrescue;

/**
 * Boss Rush: the hardest test for a ship at the top level. All seven bosses, one after
 * another, each at full power (with its energy shield) and no aliens in between. After each
 * boss the ship is repaired and its magazine refilled, but lost lives don't come back and
 * the quick shop is shut. The best time to beat all seven is kept, and the furthest boss
 * reached.
 *
 * It runs as a Hardcore battle with this switched on: BossDirector asks it for the next
 * boss, SpaceBattle sends no aliens, and the results screens show the time.
 */
final class BossRush {

    static final int BOSSES = Boss.DESIGN_COUNT;                     // every boss, once
    static final int BREAK_TICKS = 3 * GamePanel.TICKS_PER_SECOND;   // a breather after each boss, before the next alarm
    static final String BEST_KEY = "bossrush.best";                  // the best time, in ticks
    static final String BEST_SHIP_KEY = "bossrush.bestship";         // the ship that set it
    static final String FURTHEST_KEY = "bossrush.furthest";          // the most bosses beaten in one run

    private final GamePanel game;

    boolean active = false;     // a Boss Rush is being flown
    int beaten = 0;             // bosses beaten this run
    int breakTicks = 0;         // the breather left before the next boss's alarm
    int ship = 0;               // which ship is flying it (see GamePanel.shipIndex)
    boolean newBest = false;    // this run set the best time

    BossRush(GamePanel game) {
        this.game = game;
    }

    /** The health of boss i (0 - 6) before it is scaled to the ship (see BossDirector.spawnBoss). */
    static int health(int i) {
        return 1600 + 300 * i;
    }

    /** True if this ship may fly the Boss Rush: it opens at the top level. */
    boolean open(int shipIndex) {
        return profile(shipIndex).isTopLevel();
    }

    private Upgrades profile(int shipIndex) {
        return game.profileFor(GamePanel.shipModeAt(shipIndex), GamePanel.shipDifficultyAt(shipIndex, game.hangarDifficulty));
    }

    /** Starts a Boss Rush in one of the ships (it must be at the top level). Returns false if it isn't. */
    boolean start(int shipIndex) {

        if (!open(shipIndex)) {
            game.sound.play(SoundManager.Sfx.EMPTY);
            return false;
        }

        GamePanel.GameMode mode = GamePanel.shipModeAt(shipIndex);
        GamePanel.Difficulty difficulty = GamePanel.shipDifficultyAt(shipIndex, game.hangarDifficulty);

        game.selectedMode = GamePanel.GameMode.HARDCORE;
        game.selectedDifficulty = difficulty;
        game.station.setHangarShip(mode, difficulty);      // the ship you fly is that ship (its credits, its paint)
        game.initializeGameObjects();

        active = true;
        ship = shipIndex;
        beaten = 0;
        breakTicks = 2 * GamePanel.TICKS_PER_SECOND;
        newBest = false;

        game.missionName = "BOSS RUSH";
        game.missionTarget = Integer.MAX_VALUE;
        game.baseEnemySpawnInterval = 95;
        game.currentEnemySpawnInterval = game.baseEnemySpawnInterval;
        game.asteroidEvery = 0;                   // no asteroids or meteors either: just the bosses
        game.meteorEvery = 0;
        game.spawnCooldown = 120;

        game.bannerTitle = "BOSS RUSH";
        game.bannerSubtitle = "SEVEN BOSSES, BACK TO BACK";
        game.bannerTimer = 0;
        game.background.setSky(game.battleSky());
        game.refreshPlayerLoadout();

        game.showTitleCard();
        game.requestFocusInWindow();
        return true;
    }

    /** Flies the same ship again (PLAY AGAIN on the game-over screen). */
    void restart() {
        start(ship);
    }

    /** Each tick of the battle: the breather between bosses runs down. */
    void update() {
        if (active && breakTicks > 0) {
            breakTicks--;
        }
    }

    /** The next boss, once the breather is over (or null). */
    Mission.BossSpec nextSpec() {

        if (!active || beaten >= BOSSES || breakTicks > 0) {
            return null;
        }
        return new Mission.BossSpec(0, health(beaten), Boss.defaultName(beaten), beaten, null);
    }

    /** A boss is down: repair and reload, then the next one (or the end). */
    void bossBeaten() {

        beaten++;
        game.score += 1000 * beaten;
        record();
        game.bounties.rushReached(beaten);

        if (beaten >= BOSSES) {
            finish();
            return;
        }

        // Patched up for the next one: every part mended (a flare's damage too), the magazine full
        game.parts.reset();
        game.flares.reset();
        game.ammo = game.upgrades.getAmmoMax();
        game.reloadTimer = 0;
        game.damageCooldown = 90;
        breakTicks = BREAK_TICKS;

        game.bannerTitle = "BOSS " + beaten + " OF " + BOSSES + " DOWN";
        game.bannerSubtitle = "SHIP REPAIRED AND RELOADED  ·  NEXT: " + Boss.defaultName(beaten);
        game.bannerTimer = GamePanel.BANNER_TIME;
        game.sound.play(SoundManager.Sfx.BAY_WELD);
    }

    /** All seven are down: the time is kept if it is the best, and the results are shown. */
    private void finish() {

        int time = game.hardcoreTicks;
        int best = bestTime();
        newBest = best <= 0 || time < best;

        if (newBest) {
            game.saveData.setProperty(BEST_KEY, String.valueOf(time));
            game.saveData.setProperty(BEST_SHIP_KEY, Progression.progressShipName(ship));
        }
        game.saves.saveProgress();

        game.completeMission("ALL " + BOSSES + " BOSSES DESTROYED IN " + Screen.time(time));
    }

    /** Keeps the furthest run (it is called as each boss falls, and when the ship is lost). */
    void record() {
        if (beaten > furthest()) {
            game.saveData.setProperty(FURTHEST_KEY, String.valueOf(beaten));
        }
    }

    /** The best time to beat all seven, in ticks (0 = never done). */
    int bestTime() {
        return game.saves.bestFor(BEST_KEY);
    }

    /** The ship that set the best time (or ""). */
    String bestShip() {
        return game.saveData.getProperty(BEST_SHIP_KEY, "");
    }

    /** The most bosses beaten in one run. */
    int furthest() {
        return game.saves.bestFor(FURTHEST_KEY);
    }
}
