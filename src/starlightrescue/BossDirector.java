package starlightrescue;

import java.awt.Rectangle;
import java.util.List;
import starlightrescue.Achievements.Achievement;

/**
 * The bosses of a space battle: which comes next, spawning it with its escorts and guardians,
 * its fight, and its long explosion when it is destroyed.
 */
final class BossDirector {

    private final GamePanel game;

    BossDirector(GamePanel game) {
        this.game = game;
    }

    /** Which boss (if any) should arrive right now? */
    Mission.BossSpec nextBossSpec() {

        // BOSS RUSH: all seven, one after another (see BossRush)
        if (game.bossRush.active) {
            return game.bossRush.nextSpec();
        }

        // HARDCORE: a boss every few kills, tougher and different each time
        if (game.selectedMode == GamePanel.GameMode.HARDCORE) {

            if (game.enemiesSinceBoss < game.bossSpawnThreshold) {
                return null;
            }

            // Hardcore takes turns with all six bosses: the five ships, then the golem
            int n = game.hardcoreBossesDefeated;
            int design = n % Boss.DESIGN_COUNT;
            String name = Boss.defaultName(design);

            if (n >= Boss.DESIGN_COUNT) {
                name += " MK-" + (n / Boss.DESIGN_COUNT + 1);
            }

            // Every new boss is tougher than the last, and the gap keeps growing
            return new Mission.BossSpec(0, 300 + 180 * n + 30 * n * n, name, design, null);
        }

        // LEVEL: the level's bosses come back every round, stronger each time (MK-2, MK-3, ...)
        if (game.rounds.endlessLevel()) {

            List<Mission.BossSpec> list = game.rounds.roundBosses();

            if (game.nextBossIndex >= list.size()) {
                return null;
            }

            Mission.BossSpec spec = list.get(game.nextBossIndex);

            if (game.rounds.roundKills() < spec.atKills) {
                return null;
            }

            if (game.levelRound == 0) {
                return spec;
            }

            int health = (int) Math.round(spec.health * (1.0 + GamePanel.ROUND_BOSS_HEALTH * game.levelRound));
            return new Mission.BossSpec(spec.atKills, health, spec.name + " MK-" + (game.levelRound + 1), spec.design, spec.radio);
        }

        // ADVENTURE: the mission lists its bosses and when they appear
        if (game.mission != null && game.nextBossIndex < game.mission.bosses.size()) {

            Mission.BossSpec spec = game.mission.bosses.get(game.nextBossIndex);

            // In a survive mission the boss waits at the end: it arrives when the timer runs out
            boolean ready = (game.mission.objective == Mission.Objective.SURVIVE)
                ? game.missionTicks >= game.mission.target * GamePanel.TICKS_PER_SECOND
                : game.enemiesDefeated >= spec.atKills;

            if (ready) {
                return spec;
            }
        }

        return null;
    }

    void updateBoss() {

        if (game.boss == null && game.bossDeathTimer == 0) {

            Mission.BossSpec spec = nextBossSpec();

            if (spec == null) {
                game.bossIncoming = 0;
            } else if (game.bossIncoming == 0) {
                // First an alarm and a countdown: a few seconds to reload, repair and get ready
                game.bossIncoming = GamePanel.BOSS_ALARM_TICKS;
                game.bossIncomingName = spec.name;
                game.sound.play(SoundManager.Sfx.ALERT);
            } else if (--game.bossIncoming == 0) {
                spawnBoss(spec);
            } else if (game.bossIncoming % GamePanel.TICKS_PER_SECOND == 0) {
                game.sound.play(SoundManager.Sfx.ALERT);         // the alarm sounds every second
            }
        }

        if (game.boss == null) {
            return;
        }

        game.boss.update(GamePanel.PLAY_BOTTOM, game.player.getCenterY());

        if (game.bossDeathTimer > 0) {
            return;
        }

        // Special-move warnings, and aliens launched by the boss
        if (game.boss.consumeMoveStarted()) {

            String warning = game.boss.getMoveWarning();

            if (warning != null) {
                game.moveWarning = warning;
                game.moveWarningTimer = 110;
            }
        }

        for (Enemy ally : game.boss.takeSpawns()) {
            game.spawner.strengthen(ally);
            game.enemies.add(ally);
        }

        if (game.boss.consumeRisen()) {
            game.moveWarning = "THE EXECUTIONER RISES AGAIN!";
            game.moveWarningTimer = 110;
            game.shakeTimer = 18;
        }

        // An artillery shell lands: the screen shakes
        if (game.boss.consumeBlast()) {
            game.shakeTimer = Math.max(game.shakeTimer, 10);
        }

        if (game.boss.consumeAlliesCalled() && game.moveWarningTimer <= 0) {
            game.moveWarning = "ALLIES INCOMING!";
            game.moveWarningTimer = 80;
        }

        // The end of its entrance: it lands with a flash and a boom, and once its name has shown, the fight is on
        if (game.boss.consumeArrived()) {
            game.bossFlash = 14;
            game.shakeTimer = Math.max(game.shakeTimer, 26);
            playBossSound(SoundManager.Sfx.BIG_EXPLODE);
        }

        if (game.boss.isEntering()) {
            return;
        }

        if (!game.bossEscortsWaiting.isEmpty()) {
            game.enemies.addAll(game.bossEscortsWaiting);
            game.bossEscortsWaiting.clear();
        }

        updateGuardians();

        // Boss attacks
        for (BossBullet shot : game.boss.attack(game.player.getBounds().x, game.player.getCenterY())) {
            game.enemyBullets.add(shot);
        }

        // Player bullets: guardians block them first, then they hit the boss
        Rectangle bossBounds = game.boss.getBounds();

        for (int i = game.bullets.size() - 1; i >= 0; i--) {

            Bullet bullet = game.bullets.get(i);
            Rectangle bulletBounds = bullet.getBounds();

            if (hitGuardian(bullet)) {
                game.bullets.remove(i);
                continue;
            }

            // A Carrier's MIRROR SHIELD: the shot bounces back at you (or is soaked up)
            if (game.boss.reflecting() && bulletBounds.intersects(bossBounds)) {

                game.bullets.remove(i);
                BossBullet back = game.boss.reflect(bulletBounds.getCenterX(), bulletBounds.getCenterY(),
                                                    game.player.getCenterX(), game.player.getCenterY());
                if (back != null) {
                    game.enemyBullets.add(back);
                    playBossSound(SoundManager.Sfx.BAY_ZAP);
                }
                continue;
            }

            if (!game.boss.isInvulnerable() && bulletBounds.intersects(bossBounds)) {

                game.bullets.remove(i);
                game.boss.takeDamage(bullet.getDamage());

                if (game.bossHitSoundTimer == 0) {
                    playBossSound(SoundManager.Sfx.BOSS_HIT);
                    game.bossHitSoundTimer = 5;
                }

                game.battle.impact(bullet);
            }
        }

        // Fair play: the boss "drops" help every so often
        game.bossSupplyTimer--;

        if (game.bossSupplyTimer <= 0) {

            PowerUp.Type type;

            if (game.lives <= 3 || !game.parts.isPerfect()) {
                type = PowerUp.Type.REPAIR;
            } else if (game.random.nextInt(4) == 0) {
                type = PowerUp.Type.LASER;
            } else {
                type = game.random.nextBoolean() ? PowerUp.Type.SHIELD : PowerUp.Type.RAPID_FIRE;
            }

            game.powerUps.add(new PowerUp(game.boss.getHomeX() - 40, game.boss.getY() + game.boss.getHeight() / 2 - 14, type));
            game.bossSupplyTimer = 9 * GamePanel.TICKS_PER_SECOND;
        }

        if (game.boss.isDefeated()) {
            startBossDeath();
        }
    }

    /** Plays the boss's own version of a sound (each boss has its own voice), or the plain one if no boss is here. */
    void playBossSound(SoundManager.Sfx sfx) {

        if (game.boss != null) {
            game.sound.playBoss(sfx, game.boss.getDesign());
        } else {
            game.sound.play(sfx);
        }
    }

    void updateGuardians() {

        if (game.guardianCount == 0) {
            return;
        }

        // The first time, the boss deploys all of its guardians at once
        if (!game.guardiansDeployed) {

            for (int slot = 0; slot < game.guardianCount; slot++) {
                spawnGuardian(slot);
            }

            game.guardiansDeployed = true;
            playBossSound(SoundManager.Sfx.CHARGE);
        }

        // Guardians aim for where your ship will be in about 20 ticks
        double predictedY = game.player.getCenterY() + game.player.getVelocityY() * 20;

        for (Guardian guard : game.guardians) {
            guard.update(game.boss.getHomeX(), predictedY);
        }

        // The boss sends a replacement a while after one is destroyed
        if (game.guardians.size() < game.guardianCount) {

            game.guardianRespawn--;

            if (game.guardianRespawn <= 0) {
                spawnGuardian(freeGuardianSlot());
                game.guardianRespawn = 7 * GamePanel.TICKS_PER_SECOND;
            }
        }
    }

    void spawnGuardian(int slot) {

        int n = Math.max(1, game.hardcoreBossesDefeated);

        game.guardians.add(new Guardian(slot,
            game.boss.getX() + 10, game.boss.getY() + game.boss.getHeight() / 2.0 - Guardian.SIZE / 2.0,
            30 + 6 * (n - 1), 2.8 + 0.35 * Math.min(n, 5)));
    }

    int freeGuardianSlot() {

        for (int slot = 0; slot < 4; slot++) {

            boolean taken = false;

            for (Guardian guard : game.guardians) {
                if (guard.getSlot() == slot) {
                    taken = true;
                }
            }

            if (!taken) {
                return slot;
            }
        }

        return 0;
    }

    /** Returns true if the bullet hit a guardian (the bullet is used up). */
    boolean hitGuardian(Bullet bullet) {

        Rectangle bulletBounds = bullet.getBounds();

        for (int g = game.guardians.size() - 1; g >= 0; g--) {

            Guardian guard = game.guardians.get(g);

            if (!bulletBounds.intersects(guard.getBounds())) {
                continue;
            }

            guard.takeDamage(bullet.getDamage());

            if (guard.isDead()) {
                guardianDestroyed(g);
            } else {
                game.explosions.add(new Explosion(bulletBounds.x + bulletBounds.width, bulletBounds.y, 0.3));
            }

            return true;
        }

        return false;
    }

    /** Removes a destroyed guardian (by list index), pays out, and starts the replacement timer. */
    void guardianDestroyed(int index) {

        Guardian guard = game.guardians.remove(index);

        game.explosions.add(new Explosion(guard.getCenterX(), guard.getCenterY(), 1.2));
        game.sound.play(SoundManager.Sfx.EXPLODE);
        game.score += 15;
        game.battle.earn(15, guard.getCenterX(), guard.getCenterY());

        if (game.guardianRespawn <= 0) {
            game.guardianRespawn = 7 * GamePanel.TICKS_PER_SECOND;
        }
    }

    void spawnBoss(Mission.BossSpec spec) {

        // How far into the game this boss is: Hardcore counts every boss so far, a LEVEL counts
        // its bosses, and in the Adventure every boss is met for the first time
        int tier;
        if (game.bossRush.active) {
            tier = game.bossRush.beaten;                       // the Boss Rush gets harder boss by boss
        } else if (game.selectedMode == GamePanel.GameMode.HARDCORE) {
            tier = game.hardcoreBossesDefeated;
        } else if (game.selectedMode == GamePanel.GameMode.LEVEL) {
            tier = game.nextBossIndex + game.levelRound;      // later rounds bring the stronger versions
        } else {
            tier = 0;
        }

        // The boss's version (its look) decides how it fights, and its name says which it is
        int version = Boss.defaultVersion(spec.design, tier);
        // The boss is scaled to your ship: more health and more abilities the stronger it is
        // (in the Boss Rush every boss comes at full power, energy shield and all)
        game.bossPower = game.bossRush.active ? 1.0 : shipPower();
        int health = (int) Math.round(spec.health * bossHealthScale(game.bossPower) * GamePanel.EASE_BOSS_HEALTH
                                      * (game.maxLevelRun ? GamePanel.MAX_LEVEL_BOSS_HEALTH : 1.0));
        String name = Boss.hasVersions(spec.design) ? spec.name + " - " + Boss.versionName(version) : spec.name;
        game.boss = new Boss(spec.design, health, name, tier, version);
        game.boss.scaleToShip(game.bossPower);
        game.bossReward = spec.reward();

        game.bossSupplyTimer = 7 * GamePanel.TICKS_PER_SECOND;
        game.bossFightClean = true;
        game.warningTimer = 150;
        game.shakeTimer = 20;
        game.spawnCooldown = 120;

        // HARDCORE: from the second boss on, guardian drones protect the boss
        game.guardianCount = (game.selectedMode == GamePanel.GameMode.HARDCORE && !game.bossRush.active)
                           ? Math.min(4, game.hardcoreBossesDefeated) : 0;
        game.guardians.clear();
        game.guardianRespawn = 0;
        game.guardiansDeployed = false;

        playBossSound(SoundManager.Sfx.WARNING);

        // The boss's arrival wipes out the small fry and their shots: the stage is cleared for its entrance
        for (Enemy enemy : game.enemies) {
            game.explosions.add(new Explosion(enemy.getCenterX(), enemy.getCenterY(), 1.0));
        }
        game.enemies.clear();
        game.pendingAliens.clear();
        game.enemyBullets.clear();

        // ...and it brings its own allies (more, and tougher, against a stronger ship), once its entrance is over
        int escorts = bossEscorts(game.bossPower);
        Enemy.Type[] kinds = {Enemy.Type.GUNNER, Enemy.Type.LOOPER, Enemy.Type.DIVER, Enemy.Type.ZIGZAG, Enemy.Type.DASHER};
        game.bossEscortsWaiting.clear();
        for (int i = 0; i < escorts; i++) {
            game.bossEscortsWaiting.add(game.spawner.makeAlien(kinds[i % kinds.length]));
        }

        if (spec.radio != null) {
            game.showRadio(spec.radio.speaker, spec.radio.text);
        }
    }

    /**
     * How strong your ship is right now: 0.0 (brand new and battered) to 1.0 (fully
     * upgraded, top level, every life and part intact). Mostly its upgrades, then its
     * player level, then how healthy it is. Bosses are scaled to this when they arrive.
     */
    double shipPower() {

        double built = game.upgrades.purchases() / (double) Upgrades.totalSteps();
        double level = (game.hangar.playerLevel() - 1) / (double) (Upgrades.MAX_PLAYER_LEVEL - 1);
        double partsHealth = (game.parts.get(ShipParts.CANNONS) + game.parts.get(ShipParts.FEED) + game.parts.get(ShipParts.ENGINES)) / 300.0;
        double health = 0.5 * Math.min(1.0, game.lives / (double) GamePanel.MAX_LIVES) + 0.5 * partsHealth;
        return Math.max(0.0, Math.min(1.0, 0.6 * built + 0.2 * level + 0.2 * health));
    }

    /** A boss's health for a ship this strong: 80% for the weakest ship, up to 160% for the strongest. */
    static double bossHealthScale(double power) {
        return 0.8 + 0.8 * power;
    }

    /** How many allies arrive with a boss: 2 for the weakest ship, up to 4 for the strongest. */
    static int bossEscorts(double power) {
        return 2 + (int) Math.round(2 * power);
    }

    void startBossDeath() {

        game.bossDeathTimer = 110;
        game.shooting = false;
        game.enemyBullets.clear();
        game.boss.cancelMove();

        for (Enemy enemy : game.enemies) {
            game.explosions.add(new Explosion(enemy.getCenterX(), enemy.getCenterY(), 1.0));
        }
        game.enemies.clear();
        game.pendingAliens.clear();

        for (Guardian guard : game.guardians) {
            game.explosions.add(new Explosion(guard.getCenterX(), guard.getCenterY(), 1.2));
        }
        game.guardians.clear();
        game.guardianCount = 0;
    }

    void updateBossDeath() {

        game.bossDeathTimer--;
        game.shakeTimer = Math.max(game.shakeTimer, 3);

        if (game.boss == null) {
            game.bossDeathTimer = 0;
            return;
        }

        Rectangle b = game.boss.getBounds();

        if (game.bossDeathTimer > 0) {

            if (game.bossDeathTimer % 6 == 0) {
                // The ship breaks apart with its own explosion frames, in several places
                game.effects.add(new FrameEffect(BossArt.blastFrames(game.boss.getDesign()),
                                            b.x + game.random.nextInt(b.width),
                                            b.y + game.random.nextInt(b.height),
                                            0.9 + game.random.nextDouble() * 0.5, 3));
                playBossSound(SoundManager.Sfx.EXPLODE);
            }

            return;
        }

        // Final blast: the whole ship comes apart
        game.effects.add(new FrameEffect(BossArt.blastFrames(game.boss.getDesign()),
                                    b.x + b.width / 2.0, b.y + b.height / 2.0, 1.8, 3));
        playBossSound(SoundManager.Sfx.BIG_EXPLODE);

        game.battle.earn(game.bossReward, b.x + b.width / 2.0, b.y + b.height / 2.0);
        String defeatedName = game.boss.getName();
        game.boss = null;
        game.bossesDestroyed++;
        game.progression.unlock(Achievement.BOSS_BREAKER);
        game.progression.gainXp(150);
        game.bounties.bossDown(game.bossFightClean);
        game.progression.questEvent(Quest.Goal.BOSSES, 1);

        if (game.bossRush.active) {

            game.bossRush.bossBeaten();          // repaired and reloaded, then the next (or the results)

        } else if (game.selectedMode == GamePanel.GameMode.HARDCORE) {

            game.hardcoreBossesDefeated++;
            game.enemiesSinceBoss = 0;

            if (game.hardcoreBossesDefeated >= 3) {
                game.progression.unlock(Achievement.WARLORD);
            }

            // Require more enemy defeats before each later boss.
            game.bossSpawnThreshold = 20 + game.hardcoreBossesDefeated * 5;
            game.score += 500;
            game.spawnCooldown = 90;

            // Spend your credits, then back into battle
            game.station.openUpgradeStation(() -> {
                game.refreshPlayerLoadout();
                game.background.setScene(SpaceBackground.Scene.DEFAULT);
                game.background.setSky(game.battleSky());
                game.damageCooldown = 90;
                game.currentState = GamePanel.GameState.PLAYING;
            }, false);

        } else if (game.rounds.endlessLevel()) {

            game.score += 1000;
            game.nextBossIndex++;
            game.spawnCooldown = 60;

            // The round ends with its LAST boss (the run goes on)
            if (game.nextBossIndex >= game.rounds.roundBosses().size() && game.enemiesDefeated >= game.rounds.roundEnd()) {
                game.rounds.completeLevelRound(defeatedName + " DESTROYED!");
            }

        } else if (game.mission != null) {

            game.score += 1000;
            game.nextBossIndex++;
            game.spawnCooldown = 60;

            // The mission ends when the LAST boss is destroyed
            if (game.nextBossIndex >= game.mission.bosses.size() && game.enemiesDefeated >= game.missionTarget) {

                game.completeMission(game.mission.bosses.size() > 1
                    ? "ALL " + game.mission.bosses.size() + " BOSSES DESTROYED!"
                    : defeatedName + " DESTROYED!");
            }
        }
    }
}
