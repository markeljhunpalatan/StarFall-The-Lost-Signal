package starlightrescue;

import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import starlightrescue.Achievements.Achievement;

/**
 * One tick of a space battle: moves everything, checks every hit, destroys aliens and rocks,
 * pays out credits and power-ups, and ends the game when your last ship is lost.
 */
final class SpaceBattle {

    private final GamePanel game;

    /** Ticks until a critical hit may show "CRIT!" and ring again (so a spread of crits doesn't pile up). */
    private int critCooldown = 0;

    /** The gold the CRIT! text and a critical hit's burst are drawn in. */
    static final java.awt.Color CRIT_GOLD = new java.awt.Color(255, 200, 60);

    SpaceBattle(GamePanel game) {
        this.game = game;
    }

    void updateExplosions() {

        for (int i = game.explosions.size() - 1; i >= 0; i--) {

            Explosion explosion = game.explosions.get(i);
            explosion.update();

            if (explosion.isFinished()) {
                game.explosions.remove(i);
            }
        }

        for (int i = game.effects.size() - 1; i >= 0; i--) {

            FrameEffect effect = game.effects.get(i);
            effect.update();

            if (effect.isFinished()) {
                game.effects.remove(i);
            }
        }
    }

    /** An enemy shot has hit or been shot down: its burst plays where it was. */
    void shotBurst(BossBullet shot) {
        BufferedImage[] burst = BossBullet.burstFrames();

        if (burst.length > 0) {
            game.effects.add(new FrameEffect(burst, shot.getCenterX(), shot.getCenterY(), 1.6, 6));
        }
    }

    /** A shot has hit something: its impact burst plays (in the shot's colour), and a fireball splashes the aliens near it. */
    void impact(Bullet bullet) {

        Weapon weapon = bullet.getWeapon();
        BufferedImage[] burst = weapon.impact(bullet.getHue());

        if (burst.length > 0) {
            game.effects.add(new FrameEffect(burst, bullet.getX() + 6, bullet.getY(),
                                        weapon == Weapon.FIREBALL ? 1.5 : 1.1, 2));
        }

        if (weapon.splash > 0) {
            splashDamage(bullet.getX(), bullet.getY(), weapon.splash, bullet.getDamage() / 2);
        }

        if (bullet.isCritical()) {
            criticalHit(bullet);
        }
    }

    /** TARGETING: a critical hit lands. A bigger burst in gold, and now and then "CRIT!" with a ping. */
    private void criticalHit(Bullet bullet) {

        BufferedImage[] burst = Weapon.COMET.impact(0.12f);       // the comet's star-shaped burst, in gold

        if (burst.length > 0) {
            game.effects.add(new FrameEffect(burst, bullet.getX() + 6, bullet.getY(), 1.7, 2));
        }

        if (critCooldown == 0) {
            critCooldown = 12;
            GamePanel.FloatingText text = new GamePanel.FloatingText("CRIT!", bullet.getX() + 6, bullet.getY() - 14, CRIT_GOLD);
            text.life = 36;
            game.floatingTexts.add(text);
            game.sound.play(SoundManager.Sfx.CRIT);
        }
    }

    /** Damages every alien and rock within a radius. Aliens that die are destroyed by resolveBlasts(). */
    void splashDamage(double cx, double cy, int radius, int damage) {

        for (Enemy enemy : game.enemies) {
            if (distance(enemy.getCenterX(), enemy.getCenterY(), cx, cy) <= radius) {
                enemy.takeDamage(damage);

                if (enemy.isDead()) {
                    game.pendingKills.add(enemy);
                }
            }
        }

        for (int j = game.hazards.size() - 1; j >= 0; j--) {

            Hazard hazard = game.hazards.get(j);

            if (!hazard.isMeteor() && distance(hazard.getCenterX(), hazard.getCenterY(), cx, cy) <= radius) {
                hazard.takeDamage(damage);

                if (hazard.isDead()) {
                    destroyAsteroid(j, true);
                }
            }
        }
    }

    /** How fast the ship drifts while a solar flare has its engines offline. */
    static final int DRIFT_SPEED = 2;

    /** True while nothing can hurt the player (just hit, boosting, or a boss is exploding). */
    boolean invulnerable() {

        return game.damageCooldown > 0 || game.player.isBoosting() || game.bossDeathTimer > 0 || game.overdriveTimer > 0
            || (game.boss != null && game.boss.isEntering());          // nothing can hurt you during a boss's entrance
    }

    void updateGame() {

        game.autopilot.update();            // (it only steers while it is fitted and switched on)
        game.player.update();

        // ----- Count down timers -----
        if (game.damageCooldown > 0)     game.damageCooldown--;
        if (game.shotCooldown > 0)       game.shotCooldown--;
        if (game.rapidTimer > 0)         game.rapidTimer--;
        if (game.shieldTimer > 0)        game.shieldTimer--;
        if (game.bannerTimer > 0 && game.warningTimer == 0 && game.bossIncoming == 0) game.bannerTimer--;   // a banner waits while a boss's warning shows
        if (game.warningTimer > 0)       game.warningTimer--;
        if (game.bossFlash > 0)          game.bossFlash--;
        if (game.radioTimer > 0)         game.radioTimer--;
        if (game.pickupTimer > 0)        game.pickupTimer--;
        if (game.shakeTimer > 0)         game.shakeTimer--;
        if (game.emptyClickTimer > 0)    game.emptyClickTimer--;
        if (game.bossHitSoundTimer > 0)  game.bossHitSoundTimer--;
        if (game.quickBuyCooldown > 0)   game.quickBuyCooldown--;
        if (game.dropCooldown > 0)       game.dropCooldown--;
        if (game.boostCooldown > 0)      game.boostCooldown = Math.max(0, game.boostCooldown - game.nebulae.cooling());   // faster in an ice cloud
        if (game.laserTimer > 0)         game.laserTimer--;
        if (game.laserFlash > 0)         game.laserFlash--;
        if (game.lanceFlash > 0)         game.lanceFlash--;
        if (game.laserSoundTimer > 0)    game.laserSoundTimer--;
        if (game.cannonBeamSoundTimer > 0) game.cannonBeamSoundTimer--;
        if (game.beamCooldown > 0)       game.beamCooldown--;
        if (game.overdriveTimer > 0)     game.overdriveTimer--;
        if (game.novaCooldown > 0)       game.novaCooldown--;
        if (game.overdriveCooldown > 0)  game.overdriveCooldown--;
        game.weapons.updateOverdriveTrail();
        if (game.moveWarningTimer > 0)   game.moveWarningTimer--;
        if (game.systemAlertTimer > 0)   game.systemAlertTimer--;
        if (game.hurtFlash > 0)          game.hurtFlash--;

        for (int i = 0; i < game.quickFlash.length; i++) {
            if (game.quickFlash[i] > 0) {
                game.quickFlash[i]--;
            }
        }
        game.quickShop.updateCooldowns();

        updateFloatingTexts();
        updateShipParts();
        game.quickShop.updateShopFx();
        game.flares.update();                            // solar flares, and systems they knocked out coming back
        game.nebulae.update();                           // a nebula drifting across, and what it does while you're in it
        game.surges.update();                            // the wormhole gathering itself and bursting (in its mission)

        game.player.setBlinking(game.damageCooldown > 0);
        game.player.setShield(game.shieldTimer, game.overdriveTimer > 0);
        if (game.shopFx.shieldForming() && game.overdriveTimer == 0) {
            game.player.setShielded(false);              // a bought shield shows once its ring closes on the ship
        }

        if (game.selectedMode == GamePanel.GameMode.HARDCORE) {

            game.hardcoreTicks++;
            game.bossRush.update();

            if (game.hardcoreTicks >= GamePanel.ENDURANCE_TICKS && !game.bossRush.active) {
                game.progression.unlock(Achievement.ENDURANCE);
            }

            // Gradually increase enemy pressure as the run continues,
            // and allow even more aliens after every boss.
            int difficultyStep = game.hardcoreTicks / 1800;
            int fastest = Math.max(14, 22 - 2 * game.hardcoreBossesDefeated);
            game.currentEnemySpawnInterval = Math.max(fastest, game.baseEnemySpawnInterval - difficultyStep * 7);

        } else if (game.mission != null) {

            game.missionTicks++;
        }

        // ----- Boss defeat sequence (explosions, then the mission ends) -----
        if (game.bossDeathTimer > 0) {
            game.bosses.updateBossDeath();
            if (game.currentState != GamePanel.GameState.PLAYING) {
                return;
            }
        }

        // ----- Reloading (it stalls while a solar flare has the ammo feed offline) -----
        if (game.reloadTimer > 0 && !game.flares.offline(ShipParts.FEED)) {

            game.reloadTimer = Math.max(0, game.reloadTimer - game.nebulae.cooling());     // twice as fast in an ice cloud

            if (game.reloadTimer == 0) {
                game.ammo = game.upgrades.getAmmoMax();
                game.sound.play(SoundManager.Sfx.RELOAD_DONE);
            }
        }

        // ----- The Starfall Lance (a max weapon): hold fire to charge, let go to fire -----
        boolean gunsDown = game.flares.offline(ShipParts.CANNONS);     // a solar flare knocked the cannons out
        boolean lance = game.weapons.lanceMode() && game.laserTimer == 0 && !gunsDown;

        if (lance) {
            game.weapons.updateLance();
        } else {
            game.lanceCharge = 0;
        }

        // ----- Player shooting (the magazine is limited) -----
        if (game.shooting && game.bossDeathTimer == 0 && gunsDown) {

            // The cannons are offline: nothing fires, just a dry click
            if (game.emptyClickTimer == 0) {
                game.sound.play(SoundManager.Sfx.EMPTY);
                game.emptyClickTimer = 20;
            }

        } else if (game.shooting && game.bossDeathTimer == 0 && !lance) {

            if (game.laserTimer > 0) {

                // The laser orb's beam needs no ammo. While it lasts it replaces the guns.
                if (game.shotCooldown == 0) {
                    game.weapons.fireLaser(false);
                }

            } else {

                if (game.shotCooldown == 0) {

                    if (game.rapidTimer > 0 || (game.reloadTimer == 0 && game.ammo > 0)) {

                        game.weapons.fireWeapon();

                    } else if (game.emptyClickTimer == 0) {

                        // Out of ammo: dry click while the reload finishes
                        game.sound.play(SoundManager.Sfx.EMPTY);
                        game.emptyClickTimer = 20;
                    }
                }

                // A fully upgraded cannon fires its laser cannon alongside the Tempest Chain or Nova Swarm
                if (game.upgrades.isMaxed(Upgrades.CANNONS) && game.beamCooldown == 0) {
                    game.weapons.fireLaser(true);
                }
            }
        }

        // ----- The Tempest Chain's bolts flicker and fade -----
        for (int i = game.lightning.size() - 1; i >= 0; i--) {
            game.lightning.get(i)[4]++;
            if (game.lightning.get(i)[4] >= GamePanel.TEMPEST_FLASH) {
                game.lightning.remove(i);
            }
        }

        // ----- Player bullets -----
        game.weapons.steerHomingShots();

        for (Bullet bullet : game.bullets) {
            bullet.update();
        }
        game.bullets.removeIf(Bullet::isOffScreen);

        // ----- The hired ally flies on your wing and shoots -----
        game.allyWing.updateAlly();

        // ----- ADVENTURE twist: the ambush wave -----
        game.spawner.updateAmbush();
        game.spawner.updateFinalWave();

        // ----- Spawn enemies -----
        if (game.spawnCooldown > 0) {
            game.spawnCooldown--;
        }

        // (and none come during the alarm before a boss: a moment to get ready)
        boolean bossBusy = (game.boss != null && game.boss.isEntering()) || game.bossDeathTimer > 0 || game.bossIncoming > 0;

        // (the Boss Rush sends no aliens: only the bosses and their escorts)
        if (game.spawnCooldown == 0 && !bossBusy && !game.bossRush.active) {
            game.enemies.add(game.spawner.createEnemy());
            game.enemiesSpawned++;

            // As the mission goes on, aliens start coming in pairs and threes
            double group = game.spawner.groupChance();
            if (game.random.nextDouble() < group) {
                game.enemies.add(game.spawner.createEnemy());
                game.enemiesSpawned++;
            }
            if (game.random.nextDouble() < group * 0.4) {
                game.enemies.add(game.spawner.createEnemy());
                game.enemiesSpawned++;
            }

            game.spawnCooldown = game.spawner.spawnInterval();
        }

        // ----- Aliens made last tick (a jelly's jellets, a carrier's drones) join in -----
        if (!game.pendingAliens.isEmpty()) {
            game.enemies.addAll(game.pendingAliens);
            game.pendingAliens.clear();
        }

        // ----- Enemies move, smart ones dodge, armed ones shoot -----
        for (int i = game.enemies.size() - 1; i >= 0; i--) {

            Enemy enemy = game.enemies.get(i);
            enemy.update(game.player.getCenterY());

            // A carrier launches drones; a medic's healing pulse mends the aliens around it
            for (Enemy drone : enemy.takeSpawns()) {
                game.spawner.strengthen(drone);
                game.pendingAliens.add(drone);
            }
            if (enemy.takeHealPulse()) {
                game.spawner.healAround(enemy);
            }

            if (enemy.isEvasive()) {
                enemy.evade(game.bullets);
            }

            // Aliens fire at you; the small ones start once the mission is under way
            game.enemyBullets.addAll(enemy.fire(game.player.getCenterX(), game.player.getCenterY()));

            if (enemy.isOffScreen()) {
                game.enemies.remove(i);
            }
        }

        // ----- Enemy shots move (homing missiles steer toward you) -----
        // They fly faster the longer the game goes on: each new shot is sped up once (see SpawnDirector.shotPace)
        double pace = game.spawner.shotPace();
        announceShotPace(pace);

        for (int i = game.enemyBullets.size() - 1; i >= 0; i--) {

            BossBullet shot = game.enemyBullets.get(i);
            shot.pace(pace);
            shot.update(game.player.getCenterX(), game.player.getCenterY());
            if (game.nebulae.slows(shot)) {
                shot.drag(NebulaDirector.DUST_SHOT_SPEED);   // shots fly slower through a dust cloud
            }

            if (shot.isExpired()) {
                shotBurst(shot);
                game.enemyBullets.remove(i);
            } else if (shot.isOffScreen()) {
                game.enemyBullets.remove(i);
            }
        }

        // ----- Player bullets against aliens and missiles -----
        for (int i = game.bullets.size() - 1; i >= 0; i--) {

            Bullet bullet = game.bullets.get(i);
            Rectangle bulletBounds = bullet.getBounds();
            boolean used = false;

            for (int j = game.enemies.size() - 1; j >= 0 && !used; j--) {

                Enemy enemy = game.enemies.get(j);

                if (bulletBounds.intersects(enemy.getBounds())) {

                    used = true;
                    enemy.takeDamage(bullet.getDamage());
                    impact(bullet);

                    // A Nova star splits in two when it hits an alien
                    if (bullet.getWeapon() == Weapon.NOVA) {
                        game.weapons.splitNovaStar(bullet, enemy);
                    }

                    if (enemy.isDead()) {
                        destroyEnemy(enemy, j);
                    }
                }
            }

            for (int j = game.enemyBullets.size() - 1; j >= 0 && !used; j--) {

                BossBullet shot = game.enemyBullets.get(j);

                if (shot.isDestroyable() && bulletBounds.intersects(shot.getBounds())) {

                    used = true;
                    game.enemyBullets.remove(j);
                    shotBurst(shot);
                    game.sound.play(SoundManager.Sfx.EXPLODE);
                    game.score += 5;
                    earn(5, shot.getCenterX(), shot.getCenterY());
                }
            }

            if (used) {
                game.bullets.remove(i);
            }
        }

        // ----- Asteroids and meteors -----
        game.spawner.updateHazards();

        // ----- Boss (and its guardians) -----
        game.bosses.updateBoss();

        // ----- Power-ups (the TRACTOR BEAM pulls the ones in range to the ship) -----
        if (critCooldown > 0) {
            critCooldown--;
        }

        int pullRange = game.upgrades.getPullRange();

        for (int i = game.powerUps.size() - 1; i >= 0; i--) {

            PowerUp powerUp = game.powerUps.get(i);
            powerUp.update();

            if (pullRange > 0) {
                tractorPull(powerUp, pullRange);
            }

            if (game.player.getBounds().intersects(powerUp.getBounds())) {
                collectPowerUp(powerUp);
                game.powerUps.remove(i);
            } else if (powerUp.isOffScreen()) {
                game.powerUps.remove(i);
            }
        }

        // ----- Exploding aliens finished off by a blast -----
        resolveBlasts();

        // ----- Things hitting the ally -----
        game.allyWing.checkAllyHits();

        // ----- Things hitting the player -----
        checkPlayerHits();

        if (game.currentState != GamePanel.GameState.PLAYING) {
            return;
        }

        game.updateRadio();
        game.checkMissionProgress();
    }

    /** Aliens, shots, rocks, meteors, a ramming boss or a laser beam hitting your ship. */
    void checkPlayerHits() {

        if (invulnerable()) {
            return;
        }

        Rectangle playerBounds = game.player.getBounds();

        for (int i = game.enemies.size() - 1; i >= 0; i--) {

            Enemy enemy = game.enemies.get(i);

            if (playerBounds.intersects(enemy.getBounds())) {
                game.explosions.add(new Explosion(enemy.getCenterX(), enemy.getCenterY(), 1.0));
                game.enemies.remove(i);

                // An exploding alien goes off on impact (and that hits you, since you are inside the blast)
                if (enemy.getType() == Enemy.Type.EXPLODER) {
                    detonate(enemy.getCenterX(), enemy.getCenterY());
                } else {
                    hitPlayer();
                }

                return;
            }
        }

        for (int i = game.enemyBullets.size() - 1; i >= 0; i--) {

            if (playerBounds.intersects(game.enemyBullets.get(i).getBounds())) {

                BossBullet shot = game.enemyBullets.remove(i);

                if (shot.isMissile()) {
                    shotBurst(shot);
                }

                hitPlayer();
                return;
            }
        }

        for (int i = game.hazards.size() - 1; i >= 0; i--) {

            Hazard hazard = game.hazards.get(i);

            if (hazard.isActive() && playerBounds.intersects(hazard.getBounds())) {

                if (!hazard.isMeteor()) {
                    destroyAsteroid(i, false);
                }

                hitPlayer();
                return;
            }
        }

        if (game.boss != null) {

            for (Rectangle danger : game.boss.getDangerZones()) {
                if (playerBounds.intersects(danger)) {
                    hitPlayer();
                    break;
                }
            }
        }
    }

    /** Damages a part, and warns the player if it just got worse. */
    void wearPart(int part, double amount) {

        if (game.parts.damage(part, amount)) {

            ShipParts.State state = game.parts.state(part);
            game.systemAlert = ShipParts.NAMES[part] + " " + state.name() + "  -  " + ShipParts.effectText(part, state).toUpperCase();
            game.systemAlertTimer = 160;
            game.sound.play(SoundManager.Sfx.ALERT);
        }
    }

    /** Engine wear, nano-repair, and passing the damage on to the ship's speed and looks. */
    void updateShipParts() {

        if (game.player.isMoving()) {
            wearPart(ShipParts.ENGINES, ShipParts.WEAR_PER_MOVE_TICK);
        }

        double nano = game.upgrades.getNanoRepair();

        if (nano > 0) {
            game.parts.repairAll(nano / GamePanel.TICKS_PER_SECOND);
        }

        int speed = game.upgrades.getSpeed() - game.parts.speedPenalty();
        speed = (int) Math.round(speed * game.nebulae.speedFactor());     // slower in a dust cloud
        if (game.flares.offline(ShipParts.ENGINES)) {
            speed = DRIFT_SPEED;                         // a solar flare knocked the engines out: the ship only drifts
        }
        game.player.setSpeed(speed);
        game.player.setPartDamage(game.parts.state(ShipParts.CANNONS).ordinal(),
                             game.parts.state(ShipParts.FEED).ordinal(),
                             game.parts.state(ShipParts.ENGINES).ordinal());
    }

    void destroyEnemy(Enemy enemy, int index) {

        game.enemies.remove(index);
        game.effects.add(new FrameEffect(Sprites.range("explosions/star_", 1, 11),
                                    enemy.getCenterX(), enemy.getCenterY(), 1.1, 2));

        game.score += enemy.getScore();
        earn(enemy.getScore(), enemy.getCenterX(), enemy.getCenterY());
        if (!enemy.isMini()) {
            game.enemiesDefeated++;          // the small ones a jelly or a carrier makes don't count towards the target
        }
        game.aliensDestroyed++;
        game.weapons.overdriveKill();
        game.progression.gainXp(enemy.getRank() * 5);
        game.progression.questEvent(Quest.Goal.ALIENS, 1);
        game.progression.questEvent(Quest.Goal.STREAK, 1);
        game.sound.play(SoundManager.Sfx.EXPLODE);

        game.progression.unlock(Achievement.FIRST_BLOOD);

        if (game.aliensDestroyed >= 100) {
            game.progression.unlock(Achievement.ACE_PILOT);
        }

        if (game.selectedMode == GamePanel.GameMode.HARDCORE && game.boss == null && game.bossDeathTimer == 0 && !enemy.isMini()) {
            game.enemiesSinceBoss++;
        }

        // A jelly splits into two jellets
        if (enemy.getType() == Enemy.Type.JELLY) {
            game.spawner.splitJelly(enemy);
        }

        // Sometimes an alien drops a power-up (never more than one every 5 seconds)
        if (game.dropCooldown == 0 && game.random.nextInt(100) < 11) {
            game.dropCooldown = 5 * GamePanel.TICKS_PER_SECOND;
            game.powerUps.add(new PowerUp(
                enemy.getCenterX() - PowerUp.SIZE / 2.0,
                enemy.getCenterY() - PowerUp.SIZE / 2.0,
                randomPowerUpType()
            ));
        }

        // An exploding alien goes off when it is destroyed
        if (enemy.getType() == Enemy.Type.EXPLODER) {
            game.explodersDestroyed++;

            if (game.explodersDestroyed >= 10) {
                game.progression.unlock(Achievement.BOMB_SQUAD);
            }

            detonate(enemy.getCenterX(), enemy.getCenterY());
        }
    }

    /**
     * An exploding alien blows up. Aliens and rocks in the blast take damage, enemy
     * shots in it burn up, and you and your ally are hurt if you are inside it.
     *
     * Aliens the blast finishes off are not removed here. They join pendingKills,
     * and resolveBlasts() destroys them afterwards, so this can be called while
     * any of the lists is being looped over. That is how chain reactions work.
     */
    void detonate(int cx, int cy) {

        game.explosions.add(new Explosion(cx, cy, 2.0));
        game.sound.play(SoundManager.Sfx.EXPLODE);
        game.shakeTimer = Math.max(game.shakeTimer, 8);

        int victims = 0;

        for (Enemy enemy : game.enemies) {
            if (distance(enemy.getCenterX(), enemy.getCenterY(), cx, cy) <= GamePanel.BLAST_RADIUS) {
                enemy.takeDamage(GamePanel.BLAST_DAMAGE);

                if (enemy.isDead()) {
                    game.pendingKills.add(enemy);
                    victims++;
                }
            }
        }

        // Meteors are too hot to destroy, but asteroids in the blast take damage
        for (int j = game.hazards.size() - 1; j >= 0; j--) {

            Hazard hazard = game.hazards.get(j);

            if (!hazard.isMeteor() && distance(hazard.getCenterX(), hazard.getCenterY(), cx, cy) <= GamePanel.BLAST_RADIUS) {
                hazard.takeDamage(GamePanel.BLAST_DAMAGE);

                if (hazard.isDead()) {
                    destroyAsteroid(j, true);
                }
            }
        }

        for (int j = game.enemyBullets.size() - 1; j >= 0; j--) {

            BossBullet shot = game.enemyBullets.get(j);

            if (distance(shot.getCenterX(), shot.getCenterY(), cx, cy) <= GamePanel.BLAST_RADIUS) {
                game.enemyBullets.remove(j);
                shotBurst(shot);
            }
        }

        if (game.ally != null && distance(game.ally.getCenterX(), game.ally.getCenterY(), cx, cy) <= GamePanel.BLAST_RADIUS) {
            game.allyWing.damageAlly(GamePanel.ALLY_HIT_DAMAGE);
        }

        if (!invulnerable() && distance(game.player.getCenterX(), game.player.getCenterY(), cx, cy) <= GamePanel.BLAST_RADIUS) {
            hitPlayer();
        }

        if (victims >= GamePanel.CHAIN_FOR_ACHIEVEMENT) {
            game.progression.unlock(Achievement.CHAIN_REACTION);
        }
    }

    /** Destroys the aliens that blasts finished off. Chains: a destroyed exploder adds more to the list. */
    void resolveBlasts() {

        while (!game.pendingKills.isEmpty()) {

            Enemy enemy = game.pendingKills.remove(game.pendingKills.size() - 1);
            int index = game.enemies.indexOf(enemy);

            if (index >= 0) {
                destroyEnemy(enemy, index);
            }
        }
    }

    static double distance(double x1, double y1, double x2, double y2) {
        return Math.hypot(x1 - x2, y1 - y2);
    }

    /**
     * The TRACTOR BEAM: a pickup within range is caught (with a warble) and drawn to the
     * ship, faster as it gets closer. Once caught it stays caught, even if the ship moves away.
     */
    private void tractorPull(PowerUp powerUp, int range) {

        double sx = game.player.getCenterX();
        double sy = game.player.getCenterY();
        double far = Math.hypot(sx - powerUp.getCenterX(), sy - powerUp.getCenterY());

        if (!powerUp.isPulled()) {
            if (far > range) {
                return;
            }
            powerUp.setPulled(true);
            game.sound.play(SoundManager.Sfx.TRACTOR);
        }

        double closeness = 1.0 - Math.min(1.0, far / Math.max(range, 1));
        powerUp.pullToward(sx, sy, 4.0 + 6.0 * closeness);
    }

    /** Money for destroying something. It goes straight into your saved wallet (the SALVAGE BEAM adds its share). */
    void earn(int amount, double x, double y) {

        amount = game.upgrades.withSalvage(amount);
        game.hangar.addCredits(amount);
        game.creditsEarned += amount;

        if (game.hangar.getCredits() >= 3000) {
            game.progression.unlock(Achievement.MONEY_BAGS);
        }

        game.floatingTexts.add(new GamePanel.FloatingText("+" + amount, x, y - 8, UI.GOLD));
        game.sound.play(SoundManager.Sfx.COIN);
    }

    void updateFloatingTexts() {

        for (int i = game.floatingTexts.size() - 1; i >= 0; i--) {

            GamePanel.FloatingText t = game.floatingTexts.get(i);
            t.y -= 0.7;
            t.life--;

            if (t.life <= 0) {
                game.floatingTexts.remove(i);
            }
        }
    }

    void destroyAsteroid(int index, boolean rewarded) {

        Hazard hazard = game.hazards.get(index);
        game.hazards.remove(index);

        game.explosions.add(new Explosion(hazard.getCenterX(), hazard.getCenterY(), 0.7 + hazard.getSize() * 0.5));
        game.sound.play(SoundManager.Sfx.EXPLODE);

        game.hazards.addAll(hazard.split());

        if (rewarded) {
            game.score += hazard.getCredits();
            earn(hazard.getCredits(), hazard.getCenterX(), hazard.getCenterY());
            game.progression.questEvent(Quest.Goal.ASTEROIDS, 1);
        }
    }

    PowerUp.Type randomPowerUpType() {

        int roll = game.random.nextInt(100);

        // Repairs come more often while a solar flare has systems offline (a repair reboots them)
        int repairChance = game.flares.anyOffline() ? 45 : 30;

        if (roll < repairChance && (game.lives < GamePanel.START_LIVES || !game.parts.isPerfect() || game.flares.anyOffline())) {
            return PowerUp.Type.REPAIR;
        }

        // About one drop in five is a laser beam
        if (game.random.nextInt(100) < 20) {
            return PowerUp.Type.LASER;
        }

        return (roll < 65) ? PowerUp.Type.RAPID_FIRE : PowerUp.Type.SHIELD;
    }

    void collectPowerUp(PowerUp powerUp) {

        game.progression.questEvent(Quest.Goal.POWER_UPS, 1);

        switch (powerUp.getType()) {

            case REPAIR: {
                // Gives a life back only when you are low; otherwise it fixes parts.
                // It also reboots any systems a solar flare knocked offline.
                boolean rebooted = game.flares.rebootAll();
                game.parts.repairAll(20);
                if (game.lives < GamePanel.START_LIVES) {
                    game.lives++;
                    game.pickupText = "HULL REPAIRED  +1 LIFE,  PARTS +20%";
                } else {
                    game.parts.repairAll(15);
                    game.score += 100;
                    game.pickupText = "PARTS REPAIRED +35%  +100";
                }
                if (rebooted) {
                    game.pickupText = "SYSTEMS REBOOTED!  " + game.pickupText;
                }
                break;
            }

            case RAPID_FIRE:
                game.rapidTimer = Math.max(game.rapidTimer, 8 * GamePanel.TICKS_PER_SECOND);
                game.pickupText = "RAPID FIRE!";
                break;

            case LASER:
                game.laserTimer = Math.max(game.laserTimer, GamePanel.LASER_TICKS);
                game.orbKills = 0;
                game.pickupText = "LASER BEAM!  HOLD " + game.controls.keyName(Controls.Action.FIRE).toUpperCase() + " TO FIRE,  "
                                + game.controls.keyName(Controls.Action.SWITCH_WEAPON).toUpperCase() + " TO PUT IT AWAY";
                game.progression.unlock(Achievement.LIT_UP);
                break;

            default:
                game.shieldTimer = 15 * GamePanel.TICKS_PER_SECOND;
                game.pickupText = "SHIELD ONLINE";
                break;
        }

        game.pickupTimer = 100;
        game.score += 25;
        game.sound.play(SoundManager.Sfx.PICKUP);
    }

    /**
     * Each time the enemy fire gets another 10% faster during a battle, a short message says so
     * (it waits for any other message to finish). The pace a battle starts at is not announced.
     */
    private void announceShotPace(double pace) {

        int step = (int) Math.floor((pace - 1.0) * 10 + 1e-9);

        if (game.shotPaceStep < 0) {
            game.shotPaceStep = step;
        } else if (step > game.shotPaceStep && game.pickupTimer == 0) {
            game.shotPaceStep = step;
            game.pickupText = "ENEMY FIRE IS GETTING FASTER  (+" + step * 10 + "%)";
            game.pickupTimer = 90;
            game.sound.play(SoundManager.Sfx.BAY_BLIP);
        }
    }

    void hitPlayer() {

        // A shield soaks up one hit, and shatters
        if (game.shieldTimer > 0) {
            game.shieldTimer = 0;
            game.player.breakShield();
            game.damageCooldown = 45;
            game.shakeTimer = 8;
            game.sound.play(SoundManager.Sfx.SHIELD_BREAK);
            return;
        }

        game.lives--;
        game.lifeLostThisMission = true;
        game.hangar.breakStreak();
        game.bounties.lifeLost();
        game.bossFightClean = false;
        game.damageCooldown = 75;
        game.shakeTimer = 14;
        game.hurtFlash = 22;
        game.sound.play(SoundManager.Sfx.HIT);

        game.explosions.add(new Explosion(game.player.getCenterX(), game.player.getCenterY(), 0.8));

        // Every hit also damages one part of the ship, and knocks the autopilot out for a while
        wearPart(game.parts.randomPart(), game.parts.randomHitDamage());
        game.autopilot.knockedOut();

        if (game.lives <= 0) {
            gameOver();
        }
    }

    void gameOver() {

        game.lives = 0;
        game.shooting = false;
        game.gameOverTimer = 0;
        game.deaths++;
        game.shakeTimer = 24;

        game.explosions.add(new Explosion(game.player.getCenterX(), game.player.getCenterY(), 2.5));

        game.sound.play(SoundManager.Sfx.BIG_EXPLODE);
        game.sound.play(SoundManager.Sfx.GAME_OVER);

        game.saves.recordScore();
        game.currentState = GamePanel.GameState.GAME_OVER;
    }

    /** True once the game-over animation has reached the results and their buttons. */
    boolean gameOverReady() {
        return game.gameOverTimer >= GamePanel.GAMEOVER_READY;
    }

    /** Enter, R or a click during the game-over animation: straight to the results. */
    void skipGameOverAnimation() {

        if (game.gameOverTimer < GamePanel.GAMEOVER_READY) {
            game.gameOverTimer = GamePanel.GAMEOVER_READY;
        }
    }
}
