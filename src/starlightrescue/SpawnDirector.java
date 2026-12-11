package starlightrescue;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

/**
 * Decides what comes at you and when: which aliens, how fast and tough they are, ambushes,
 * the final wave, asteroids and meteor showers.
 */
final class SpawnDirector {

    private final GamePanel game;

    SpawnDirector(GamePanel game) {
        this.game = game;
    }

    /**
     * The trap. When the mission reaches the point set in Mission.ambush, the
     * "fleeing" aliens turn round and a wave of extra aliens comes out of the
     * dark, one every AMBUSH_SPACING ticks. Adventure mode only.
     */
    void updateAmbush() {

        if (game.selectedMode != GamePanel.GameMode.ADVENTURE || game.mission == null || game.mission.ambushWave == 0) {
            return;
        }

        if (!game.ambushSprung && game.progress() >= game.mission.ambushAt && game.boss == null && game.bossDeathTimer == 0) {

            game.ambushSprung = true;
            game.ambushWaveSize = scaledAmount(game.mission.ambushWave);
            game.ambushSpawnsLeft = game.ambushWaveSize;
            game.ambushSpawnCooldown = 30;

            game.shakeTimer = 24;
            game.bannerTitle = "AMBUSH!";
            game.bannerSubtitle = "IT WAS A TRAP";
            game.bannerTimer = GamePanel.BANNER_TIME;
            game.sound.play(SoundManager.Sfx.WARNING);
        }

        // The wave pauses while a boss is on screen
        if (game.ambushSpawnsLeft > 0 && game.boss == null && game.bossDeathTimer == 0) {

            game.ambushSpawnCooldown--;

            if (game.ambushSpawnCooldown <= 0) {

                // Dashers and gunners alternate, so the wave has both kinds of danger
                Enemy.Type type = (game.ambushSpawnsLeft % 2 == 0) ? Enemy.Type.DASHER : Enemy.Type.GUNNER;
                game.enemies.add(makeAlien(type));

                game.ambushSpawnsLeft--;
                game.ambushSpawnCooldown = GamePanel.AMBUSH_SPACING;
            }
        }
    }

    /** Aliens get faster the longer you survive. 1.0 = normal speed. */
    double enemySpeedFactor() {

        double speed;

        if (game.selectedMode == GamePanel.GameMode.HARDCORE) {
            // Speeds up over time, and a little more after every boss
            speed = 1.0 + Math.min(1.6, game.hardcoreTicks / 14400.0 + 0.06 * game.hardcoreBossesDefeated);
        } else {
            speed = game.baseSpeed * (1.0 + game.speedRamp * game.progress()) * game.rounds.roundBoost(GamePanel.ROUND_SPEED, GamePanel.ROUND_SPEED_MAX);
        }

        speed *= GamePanel.EASE_SPEED;
        return game.maxLevelRun ? speed * GamePanel.MAX_LEVEL_SPEED_BOOST : speed;
    }

    /** 1 - 8, shown in the HUD. Goes up as the aliens get faster. */
    int threatLevel() {
        return Math.max(1, Math.min(8, (int) ((enemySpeedFactor() / GamePanel.EASE_SPEED - 0.85) * 6) + 1));
    }

    /**
     * Frames until the next regular alien. It follows the mission's pace, comes faster as
     * the mission nears its end and the longer it runs (see rushFactor), keeps coming
     * while a boss is here (faster against a stronger ship), and is set by the spawn
     * quantity on the Settings screen.
     */
    int spawnInterval() {

        double pace = game.currentEnemySpawnInterval * rushFactor() * GamePanel.EASE_SPAWN;

        if (game.boss != null) {
            pace *= 1.3 - 0.4 * game.bossPower;
        }

        return Math.max(GamePanel.MIN_SPAWN_INTERVAL, (int) Math.round(pace / spawnAmount()));
    }

    /**
     * Aliens come faster as a mission nears its end (up to a third faster) and the longer it
     * runs (10% faster each minute, up to a quarter). 1.0 at the start. Hardcore speeds up on its own clock.
     */
    double rushFactor() {

        if (game.selectedMode == GamePanel.GameMode.HARDCORE) {
            return 1.0;
        }

        double minutes = game.missionTicks / (double) (60 * GamePanel.TICKS_PER_SECOND);
        return Math.max(0.5, (1.0 - 0.35 * game.progress()) * Math.max(0.75, 1.0 - 0.1 * minutes));
    }

    /**
     * How much faster the aliens' and bosses' shots fly by now (1.0 = as fired). They speed up
     * the longer a game goes on: SHOT_PACE_PER_MINUTE for each minute of the battle, and
     * SHOT_PACE_PER_STAGE for each boss beaten (Hardcore), mission reached (Adventure), round
     * cleared (Level) or sector searched (Expedition), up to SHOT_PACE_MAX.
     */
    double shotPace() {

        boolean hardcore = game.selectedMode == GamePanel.GameMode.HARDCORE;
        double minutes = (hardcore ? game.hardcoreTicks : game.missionTicks) / (60.0 * GamePanel.TICKS_PER_SECOND);

        int stage;
        switch (game.selectedMode) {
            case HARDCORE:   stage = game.hardcoreBossesDefeated; break;
            case LEVEL:      stage = game.levelRound; break;
            case EXPEDITION: stage = (game.expedition != null) ? game.expedition.round : 0; break;
            default:         stage = game.missionIndex; break;
        }

        double extra = GamePanel.SHOT_PACE_PER_MINUTE * minutes + GamePanel.SHOT_PACE_PER_STAGE * stage;
        return 1.0 + Math.max(0.0, Math.min(GamePanel.SHOT_PACE_MAX, extra));
    }

    /** The chance that a spawn brings a second alien (and a smaller chance of a third): it grows with time. */
    double groupChance() {

        int ticks = (game.selectedMode == GamePanel.GameMode.HARDCORE) ? game.hardcoreTicks : game.missionTicks;
        double minutes = ticks / (double) (60 * GamePanel.TICKS_PER_SECOND);
        double fierce = (game.mission != null && game.selectedMode != GamePanel.GameMode.HARDCORE) ? 0.25 * (game.mission.aggression - 1.0) : 0.0;
        return Math.max(0.0, Math.min(0.65, 0.45 * game.progress() + 0.08 * minutes + fierce));
    }

    /** A new alien of this type, as fast, aggressive and tough as the mission is by now. */
    Enemy makeAlien(Enemy.Type type) {

        Enemy enemy = new Enemy(type, alienSpeedFactor());
        strengthen(enemy);
        return enemy;
    }

    /** Gives an alien the mission's aggression and toughness (also used for a boss's allies). */
    void strengthen(Enemy enemy) {

        enemy.setAggression(enemyAggression());
        enemy.setToughness(enemyToughness());
    }

    /** How fast aliens move: the mission's speed, 15% more, and a little more as they get angrier. */
    double alienSpeedFactor() {
        return enemySpeedFactor() * GamePanel.ALIEN_SPEED_BOOST * (1.0 + 0.1 * (enemyAggression() - 1.0));
    }

    /**
     * How aggressively aliens shoot (1.0 = normal): it rises as a mission goes on and the
     * longer it runs, starts higher in Missions 3 and 4 (see Mission.fierce), and is higher
     * at the top player level. In Hardcore it rises over time and after every boss.
     */
    double enemyAggression() {

        double aggression;

        if (game.selectedMode == GamePanel.GameMode.HARDCORE) {
            aggression = 1.0 + Math.min(0.9, game.hardcoreTicks / 18000.0 + 0.1 * game.hardcoreBossesDefeated);
        } else {
            double base = (game.mission != null) ? game.mission.aggression : 1.0;
            double minutes = game.missionTicks / (double) (60 * GamePanel.TICKS_PER_SECOND);
            aggression = base + 0.3 * game.progress() + Math.min(0.3, 0.1 * minutes)
                       + (game.rounds.roundBoost(GamePanel.ROUND_AGGRESSION, GamePanel.ROUND_AGGRESSION_MAX) - 1.0);
        }

        aggression *= GamePanel.EASE_AGGRESSION;
        return game.maxLevelRun ? aggression * 1.15 : aggression;
    }

    /** How much health aliens have (1.0 = normal): more in Missions 3 and 4, and after each Hardcore boss. */
    double enemyToughness() {

        if (game.selectedMode == GamePanel.GameMode.HARDCORE) {
            return (1.0 + Math.min(1.0, 0.15 * game.hardcoreBossesDefeated)) * GamePanel.EASE_TOUGHNESS;
        }

        return ((game.mission != null) ? game.mission.toughness : 1.0) * game.rounds.roundBoost(GamePanel.ROUND_TOUGHNESS, GamePanel.ROUND_TOUGHNESS_MAX)
             * GamePanel.EASE_TOUGHNESS;
    }

    /** Near the end of every mission (not Hardcore) the aliens make a last push: a wave of tougher aliens. */
    void updateFinalWave() {

        if (game.selectedMode == GamePanel.GameMode.HARDCORE || game.mission == null) {
            return;
        }

        boolean bossQuiet = (game.boss == null && game.bossDeathTimer == 0);

        if (!game.finalWaveSprung && game.rounds.roundProgress() >= GamePanel.FINAL_WAVE_AT && bossQuiet) {

            game.finalWaveSprung = true;
            game.finalWaveLeft = scaledAmount(GamePanel.FINAL_WAVE_SIZE + (int) Math.round(4 * (game.mission.aggression - 1.0)));
            game.finalWaveCooldown = 30;

            game.shakeTimer = 18;
            game.bannerTitle = "FINAL WAVE";
            game.bannerSubtitle = "THEY'RE THROWING EVERYTHING AT YOU";
            game.bannerTimer = GamePanel.BANNER_TIME;
            game.sound.play(SoundManager.Sfx.WARNING);
        }

        if (game.finalWaveLeft > 0 && bossQuiet) {

            game.finalWaveCooldown--;

            if (game.finalWaveCooldown <= 0) {
                Enemy.Type[] kinds = {Enemy.Type.GUNNER, Enemy.Type.DIVER, Enemy.Type.LOOPER, Enemy.Type.ZIGZAG};
                game.enemies.add(makeAlien(kinds[game.finalWaveLeft % kinds.length]));
                game.finalWaveLeft--;
                game.finalWaveCooldown = 18;
            }
        }
    }

    /** The newer invaders that can turn up right now (each mission brings them in as it goes on). */
    java.util.List<Enemy.Type> invadersNow() {

        java.util.List<Enemy.Type> list = new ArrayList<>();

        if (game.selectedMode == GamePanel.GameMode.HARDCORE) {
            double p = game.progress();
            for (int i = 0; i < Enemy.INVADERS.length; i++) {
                if (p >= GamePanel.HARDCORE_INVADERS_AT[i]) {
                    list.add(Enemy.INVADERS[i]);
                }
            }
        } else if (game.mission != null) {
            // In an endless Level, every round brings them in half a round sooner
            double p = game.rounds.endlessLevel() ? game.rounds.roundProgress() + 0.5 * game.levelRound : game.progress();
            for (Enemy.Type type : Enemy.INVADERS) {
                Double at = game.mission.invaders.get(type);
                if (at != null && p >= at) {
                    list.add(type);
                }
            }
        }

        return list;
    }

    /** One of these invaders, picked at random: the elites (medic, carrier) turn up less often. */
    Enemy.Type pickInvader(java.util.List<Enemy.Type> invaders) {

        int total = 0;
        for (Enemy.Type type : invaders) {
            total += invaderWeight(type);
        }
        int roll = game.random.nextInt(Math.max(1, total));
        for (Enemy.Type type : invaders) {
            roll -= invaderWeight(type);
            if (roll < 0) {
                return type;
            }
        }
        return invaders.get(0);
    }

    static int invaderWeight(Enemy.Type type) {
        switch (type) {
            case TROOPER:
            case JELLY:
                return 3;
            case MEDIC:
            case CARRIER:
                return 1;
            default:
                return 2;
        }
    }

    /** A medic's healing pulse: every other alien near it gets back a quarter of its health. */
    void healAround(Enemy medic) {

        for (Enemy other : game.enemies) {
            if (other != medic && SpaceBattle.distance(other.getCenterX(), other.getCenterY(), medic.getCenterX(), medic.getCenterY())
                                  <= Enemy.HEAL_RADIUS) {
                other.heal(Math.max(4, other.getMaxHealth() / 4));
            }
        }
    }

    /** A jelly splits into two jellets: they fly apart, then home in on you. */
    void splitJelly(Enemy jelly) {

        for (int side = -1; side <= 1; side += 2) {
            Enemy jellet = makeAlien(Enemy.Type.JELLET);
            jellet.placeAt(jelly.getCenterX() - 12, jelly.getCenterY() - 9 + side * 8);
            jellet.kick(side * 2.6);
            game.pendingAliens.add(jellet);
        }
    }

    Enemy createEnemy() {

        double p = game.progress();
        int roll = game.random.nextInt(100);
        Enemy.Type type = Enemy.Type.SCOUT;

        // The newer invaders take a share of the spawns once the mission has brought them in:
        // the more kinds there are, the bigger the share (up to 40%)
        java.util.List<Enemy.Type> invaders = invadersNow();
        boolean invader = !invaders.isEmpty() && game.random.nextDouble() < Math.min(0.4, 0.12 + 0.04 * invaders.size());

        // Exploding aliens take a slice of the scout rolls (80 - 91, about 12%) once the mission reaches them
        // The newest (nastiest) types are checked first
        if (invader) {
            type = pickInvader(invaders);
        } else if (p >= game.exploderAt && roll >= 80 && roll < 92) {
            type = Enemy.Type.EXPLODER;
        } else if (p >= game.dasherAt && roll < 10) {
            type = Enemy.Type.DASHER;
        } else if (p >= game.looperAt && roll < 20) {
            type = Enemy.Type.LOOPER;
        } else if (p >= game.diverAt && roll < 32) {
            type = Enemy.Type.DIVER;
        } else if (p >= game.gunnerAt && roll < 46) {
            type = Enemy.Type.GUNNER;
        } else if (p >= game.zigzagAt && roll < 66) {
            type = Enemy.Type.ZIGZAG;
        }

        Enemy enemy = makeAlien(type);

        // HARDCORE: after every boss, more aliens learn to predict your shots and dodge
        if (game.selectedMode == GamePanel.GameMode.HARDCORE && game.hardcoreBossesDefeated > 0
                && game.random.nextDouble() < Math.min(0.65, 0.22 * game.hardcoreBossesDefeated)) {
            enemy.setEvasion(Math.min(1.0, 0.45 + 0.15 * game.hardcoreBossesDefeated));
        }

        return enemy;
    }

    /** Frames until the next asteroid: the mission's pace, set by the spawn amount on the Settings screen. */
    int asteroidInterval() {
        return Math.max(GamePanel.MIN_ASTEROID_INTERVAL, (int) Math.round(nextHazardInterval(game.asteroidEvery) / spawnAmount()));
    }

    /** A count scaled by the spawn amount, and never less than one. */
    int scaledAmount(int base) {
        return Math.max(1, (int) Math.round(base * spawnAmount()));
    }

    /** How much of everything spawns, as a multiple of normal: the Settings choice, plus more at the top player level. */
    double spawnAmount() {
        return game.spawnRate.rate * (game.maxLevelRun ? GamePanel.MAX_LEVEL_SPAWN_BOOST : 1.0);
    }

    int nextHazardInterval(int base) {

        int interval = base;

        // In HARDCORE the hazards come faster and faster
        if (game.selectedMode == GamePanel.GameMode.HARDCORE) {
            interval = Math.max(base / 2, base - game.hardcoreTicks / 25);
        }

        return (int) (interval * (0.8 + game.random.nextDouble() * 0.4));
    }

    void updateHazards() {

        // Spawning (never while a boss is on screen)
        boolean bossBusy = (game.boss != null) || game.bossDeathTimer > 0;

        if (!bossBusy && game.progress() >= game.hazardsFrom) {

            if (game.asteroidEvery > 0 && --game.asteroidTimer <= 0) {
                game.hazards.add(Hazard.randomAsteroid(enemySpeedFactor(), Hazard.looksFor(game.currentScene())));
                game.asteroidsSpawned++;
                game.asteroidTimer = asteroidInterval();
            }

            if (game.meteorEvery > 0 && --game.meteorTimer <= 0) {
                spawnMeteorShower();
                game.meteorTimer = nextHazardInterval(game.meteorEvery);
            }
        }

        for (Hazard hazard : game.hazards) {
            hazard.update();
        }

        // Your bullets against rocks (meteors cannot be destroyed)
        for (int i = game.bullets.size() - 1; i >= 0; i--) {

            Bullet bullet = game.bullets.get(i);
            Rectangle bulletBounds = bullet.getBounds();

            for (int j = game.hazards.size() - 1; j >= 0; j--) {

                Hazard hazard = game.hazards.get(j);

                if (!hazard.isMeteor() && bulletBounds.intersects(hazard.getBounds())) {

                    game.bullets.remove(i);
                    hazard.takeDamage(bullet.getDamage());

                    if (hazard.isDead()) {
                        game.battle.destroyAsteroid(j, true);
                    }

                    // The splash of a fireball may remove other rocks, so it comes last
                    game.battle.impact(bullet);
                    break;
                }
            }
        }

        game.hazards.removeIf(Hazard::isOffScreen);
    }

    /** One to three meteors, each warned about at the right edge of the screen first. */
    void spawnMeteorShower() {

        boolean intense = (game.selectedMode == GamePanel.GameMode.HARDCORE) || game.progress() > 0.5;
        int count = 1 + game.random.nextInt(intense ? 3 : 2);

        for (int i = 0; i < count; i++) {
            double y = GamePanel.PLAY_TOP + 20 + game.random.nextDouble() * (GamePanel.PLAY_BOTTOM - GamePanel.PLAY_TOP - 40);
            game.hazards.add(Hazard.meteor(y, 80 + i * 26));
        }

        game.sound.play(SoundManager.Sfx.ALERT);
    }
}
