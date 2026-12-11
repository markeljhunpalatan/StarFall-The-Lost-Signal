package starlightrescue;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import starlightrescue.Achievements.Achievement;

/**
 * The ship's weapons: firing each gun, the max weapons (Tempest Chain, Nova Swarm, Starfall
 * Lance), the laser, reloading, the boost, and the Nova blast and Overdrive abilities.
 */
final class WeaponSystem {

    private final GamePanel game;

    WeaponSystem(GamePanel game) {
        this.game = game;
    }

    /** A shot from the player's ship, in the ship's own colour (see Player.getShotHue). */
    Bullet shipShot(double x, double y, double dy, Weapon weapon, int damage, double phase) {

        boolean[] critical = new boolean[1];
        Bullet shot = new Bullet(x, y, dy, weapon, powered(damage, critical), phase);
        shot.setHue(game.nebulae.damageFactor() > 1 ? Nebula.ION_HUE : game.player.getShotHue());
        shot.setCritical(critical[0]);
        return shot;
    }

    /**
     * A shot's damage as it leaves the guns. Fired in an ion cloud it is charged (more
     * damage, and it glows the cloud's pink); with TARGETING some shots are critical hits,
     * for double damage (more with TARGETING MK II). critical[0] says if this one was.
     */
    private int powered(int damage, boolean[] critical) {
        critical[0] = game.upgrades.rollCritical(game.random);
        double power = game.nebulae.damageFactor() * (critical[0] ? game.upgrades.getCritDamage() : 1.0);
        return (int) Math.round(damage * power);
    }

    /** 1 = single shot, 2 = twin shot, 3 = triple spread, 4 = 5-way spread. */
    int weaponLevel() {

        // Broken cannons can only manage a single shot
        return game.parts.cannonsBroken() ? 1 : game.upgrades.getWeaponLevel();
    }

    /** The sound of a shot from this gun, for the ship's class, its CANNONS MK II step and how well the cannons work. */
    ShotSound shotFor(ShotSound.Gun gun) {
        return new ShotSound(gun, game.upgrades.getCaliberLevel(), game.upgrades.getClassIndex(),
                             ShotSound.conditionOf(game.parts.state(ShipParts.CANNONS)));
    }

    void fireWeapon() {

        game.shotCooldown = shotDelay();

        // Badly damaged cannons sometimes misfire
        if (game.random.nextDouble() < game.parts.misfireChance()) {
            game.sound.play(SoundManager.Sfx.EMPTY);
            game.explosions.add(new Explosion(game.player.getBulletX(), game.player.getBulletY(), 0.25));
            return;
        }

        // The CANNONS level picks the gun. Rapid fire does not change the gun: it fires the same gun faster.
        int level = weaponLevel();
        Weapon weapon = Weapon.forLevel(level);
        int caliber = game.upgrades.getCaliberLevel();
        int damage = weapon.damage + Upgrades.caliberBonus(caliber);

        double bx = game.player.getBulletX();
        double by = game.player.getBulletY();

        // CANNONS fully upgraded: the player's pick of the three max weapons (see MaxWeapon)
        boolean maxed = game.upgrades.maxWeaponReady();
        MaxWeapon max = game.upgrades.getMaxWeapon();
        ShotSound.Gun gunSound = ShotSound.gunFor(weapon);
        int bonus = Upgrades.caliberBonus(caliber);

        if (maxed && max == MaxWeapon.TEMPEST_CHAIN) {

            // Lightning: it strikes the nearest target ahead, then leaps on (no shot to fly)
            fireTempest(bx, by, GamePanel.TEMPEST_DAMAGE + bonus);
            game.shotCooldown = (int) Math.round(shotDelay() * GamePanel.TEMPEST_DELAY);
            gunSound = ShotSound.Gun.TEMPEST;

        } else if (maxed && max == MaxWeapon.NOVA_SWARM) {

            fireNovaSwarm(bx, by, Weapon.NOVA.damage + bonus);
            game.shotCooldown = (int) Math.round(shotDelay() * 1.5);     // five hunting stars come a little slower
            gunSound = ShotSound.Gun.NOVA;

        } else if (maxed && max == MaxWeapon.STARFALL_LANCE) {

            // A quick tap of the lance: a small plasma shot (holding fire charges the lance instead)
            game.bullets.add(shipShot(bx, by, 0, Weapon.PLASMA, Weapon.PLASMA.damage + bonus, 0));
            gunSound = ShotSound.Gun.PLASMA;

        } else if (weapon == Weapon.ARC) {

            // Two bolts that weave in opposite directions
            game.bullets.add(shipShot(bx, by - 7, 0, weapon, damage, 0));
            game.bullets.add(shipShot(bx, by + 7, 0, weapon, damage, Math.PI));

        } else if (weapon.homing) {

            // Three comets fanning out; they steer toward aliens once in flight
            game.bullets.add(shipShot(bx, by - 8, -1.2, weapon, damage, 0));
            game.bullets.add(shipShot(bx, by, 0, weapon, damage, 0));
            game.bullets.add(shipShot(bx, by + 8, 1.2, weapon, damage, 0));

        } else {

            game.bullets.add(shipShot(bx, by, 0, weapon, damage, 0));
        }

        game.sound.playShot(shotFor(gunSound));
        game.battle.wearPart(ShipParts.CANNONS, ShipParts.WEAR_PER_VOLLEY);

        // Rapid fire = unlimited ammo. Otherwise every volley uses one round.
        if (game.rapidTimer == 0) {

            game.ammo--;

            if (game.ammo <= 0) {
                startReload(reloadTicks());
            }
        }
    }

    /** True while the Starfall Lance is the max weapon in use. */
    boolean lanceMode() {
        return game.upgrades.maxWeaponReady() && game.upgrades.getMaxWeapon() == MaxWeapon.STARFALL_LANCE;
    }

    /**
     * The Nova Swarm: five stars in a fan, each sent after a different alien (the five
     * nearest). The fan opens out to match: the top star goes after the highest alien,
     * the bottom star after the lowest, so they don't cross. With fewer aliens about,
     * some share a target.
     */
    void fireNovaSwarm(double bx, double by, int damage) {

        // Mastered: a sixth star in each volley
        boolean mastered = mastered(MaxWeapon.NOVA_SWARM);
        double[] spread = mastered ? new double[]{-3.0, -1.8, -0.6, 0.6, 1.8, 3.0} : new double[]{-2.6, -1.3, 0, 1.3, 2.6};
        List<Enemy> targets = nearestAliens(bx, by, spread.length, null);
        targets.sort((a, b) -> Integer.compare(a.getCenterY(), b.getCenterY()));

        for (int i = 0; i < spread.length; i++) {
            Bullet star = gold(shipShot(bx, by + spread[i] * 3, spread[i], Weapon.NOVA, damage, 0), MaxWeapon.NOVA_SWARM);
            if (!targets.isEmpty()) {
                star.setTarget(targets.get(i % targets.size()));
            }
            game.bullets.add(star);
        }
    }

    /** Up to "count" aliens ahead of (x, y), nearest first, leaving one out (or none). */
    List<Enemy> nearestAliens(double x, double y, int count, Enemy leaveOut) {

        List<Enemy> list = new ArrayList<>();

        for (Enemy enemy : game.enemies) {
            if (enemy != leaveOut && !enemy.isDead() && enemy.getCenterX() > x - 10) {
                list.add(enemy);
            }
        }

        list.sort((a, b) -> Double.compare(SpaceBattle.distance(a.getCenterX(), a.getCenterY(), x, y),
                                           SpaceBattle.distance(b.getCenterX(), b.getCenterY(), x, y)));
        return new ArrayList<>(list.subList(0, Math.min(count, list.size())));
    }

    /** A Nova star has hit an alien: it splits into two smaller stars that go after the next nearest aliens. */
    void splitNovaStar(Bullet star, Enemy hit) {

        masteryStep(MaxWeapon.NOVA_SWARM);

        int damage = Math.max(1, Weapon.NOVA_SHARD.damage + Upgrades.caliberBonus(game.upgrades.getCaliberLevel()) / 2);
        List<Enemy> next = nearestAliens(star.getX(), star.getY(), 2, hit);

        for (int k = 0; k < 2; k++) {
            Bullet shard = gold(shipShot(star.getX() + 8, star.getY(), (k == 0) ? -2.2 : 2.2, Weapon.NOVA_SHARD, damage, 0), MaxWeapon.NOVA_SWARM);
            if (!next.isEmpty()) {
                shard.setTarget(next.get(k % next.size()));
            }
            game.bullets.add(shard);
        }
    }

    /** Something the Tempest Chain's lightning can strike: an alien, a rock, a guardian or the boss. */
    private static final class Target {
        final Object thing;
        final double x;
        final double y;

        Target(Object thing, double x, double y) {
            this.thing = thing;
            this.x = x;
            this.y = y;
        }
    }

    /**
     * The Tempest Chain fires: a bolt of lightning from the guns to the nearest target ahead
     * (an alien, a rock, a guardian or the boss), which then leaps to the nearest target it
     * has not struck yet, up to TEMPEST_LEAPS more times, a little weaker each leap. With
     * nothing ahead, it crackles out into empty space.
     */
    void fireTempest(double bx, double by, int damage) {

        boolean[] critical = new boolean[1];
        int hit = powered(damage, critical);
        List<Object> struck = new ArrayList<>();
        double fromX = bx;
        double fromY = by;

        // Mastered: one more leap
        int leaps = GamePanel.TEMPEST_LEAPS + (mastered(MaxWeapon.TEMPEST_CHAIN) ? 1 : 0);

        for (int k = 0; k <= leaps; k++) {
            Target next = nearestTarget(fromX, fromY, k == 0, struck);
            if (next == null) {
                break;
            }
            game.lightning.add(new double[]{fromX, fromY, next.x, next.y, 0, game.random.nextInt(1 << 20), critical[0] ? 1 : 0});
            game.explosions.add(new Explosion(next.x, next.y, 0.35));
            strike(next.thing, hit);
            struck.add(next.thing);
            fromX = next.x;
            fromY = next.y;
            hit = Math.max(1, (int) Math.round(hit * GamePanel.TEMPEST_FALLOFF));
        }

        if (struck.isEmpty()) {
            game.lightning.add(new double[]{bx, by, bx + 200 + game.random.nextInt(60), by + game.random.nextInt(70) - 35,
                                            0, game.random.nextInt(1 << 20), 0});
        }

        // Mastery: one bolt through every target it can reach (four)
        if (struck.size() >= GamePanel.TEMPEST_LEAPS + 1) {
            masteryStep(MaxWeapon.TEMPEST_CHAIN);
        }
    }

    /** True if the ship flying has mastered this weapon (see Mastery). */
    boolean mastered(MaxWeapon weapon) {
        return game.upgrades != null && game.upgrades.mastery.mastered(weapon);
    }

    /** A mastered weapon's shots are gold (outside an ion cloud, which charges them pink). */
    private Bullet gold(Bullet shot, MaxWeapon weapon) {
        if (mastered(weapon) && game.nebulae.damageFactor() <= 1) {
            shot.setHue(Mastery.GOLD_HUE);
        }
        return shot;
    }

    /**
     * One more toward a weapon's mastery challenge (only on a ship at the top level).
     * When that masters it: a banner, and the ship is saved.
     */
    void masteryStep(MaxWeapon weapon) {

        Upgrades ship = game.upgrades;
        if (ship == null || !ship.isTopLevel() || !ship.mastery.count(weapon)) {
            return;
        }
        game.bannerTitle = weapon.title.toUpperCase() + " MASTERED";
        game.bannerSubtitle = Mastery.reward(weapon).toUpperCase();
        game.bannerTimer = GamePanel.BANNER_TIME;
        game.sound.play(SoundManager.Sfx.UPGRADE);
        game.saves.saveProgress();
    }

    /**
     * The nearest target the lightning can strike from (x, y) that it has not struck yet:
     * for its first strike, anything ahead of the guns within TEMPEST_REACH; after that,
     * anything within TEMPEST_LEAP of the last one. Null if there is none.
     */
    private Target nearestTarget(double x, double y, boolean first, List<Object> struck) {

        List<Target> all = new ArrayList<>();
        for (Enemy enemy : game.enemies) {
            if (!enemy.isDead()) {
                all.add(new Target(enemy, enemy.getCenterX(), enemy.getCenterY()));
            }
        }
        for (Hazard hazard : game.hazards) {
            if (!hazard.isMeteor() && !hazard.isDead()) {
                all.add(new Target(hazard, hazard.getCenterX(), hazard.getCenterY()));
            }
        }
        for (Guardian guard : game.guardians) {
            if (!guard.isDead()) {
                all.add(new Target(guard, guard.getCenterX(), guard.getCenterY()));
            }
        }
        if (game.boss != null && !game.boss.isInvulnerable()) {
            Rectangle b = game.boss.getBounds();
            all.add(new Target(game.boss, b.getCenterX(), b.getCenterY()));
        }

        Target best = null;
        double bestDistance = first ? GamePanel.TEMPEST_REACH : GamePanel.TEMPEST_LEAP;
        for (Target t : all) {
            if (struck.contains(t.thing) || t.x > GamePanel.SCREEN_WIDTH || (first && t.x < x + 10)) {
                continue;
            }
            double d = SpaceBattle.distance(t.x, t.y, x, y);
            if (d < bestDistance) {
                bestDistance = d;
                best = t;
            }
        }
        return best;
    }

    /** One strike of the Tempest Chain's lightning. */
    private void strike(Object thing, int damage) {

        if (thing instanceof Enemy) {
            Enemy enemy = (Enemy) thing;
            enemy.takeDamage(damage);
            if (enemy.isDead() && game.enemies.contains(enemy)) {
                game.battle.destroyEnemy(enemy, game.enemies.indexOf(enemy));
            }
        } else if (thing instanceof Hazard) {
            Hazard hazard = (Hazard) thing;
            hazard.takeDamage(damage);
            if (hazard.isDead() && game.hazards.contains(hazard)) {
                game.battle.destroyAsteroid(game.hazards.indexOf(hazard), true);
            }
        } else if (thing instanceof Guardian) {
            Guardian guard = (Guardian) thing;
            guard.takeDamage(damage);
            if (guard.isDead() && game.guardians.contains(guard)) {
                game.bosses.guardianDestroyed(game.guardians.indexOf(guard));
            }
        } else if (thing == game.boss && game.boss != null) {
            game.boss.takeDamage(damage);
            if (game.bossHitSoundTimer == 0) {
                game.bosses.playBossSound(SoundManager.Sfx.BOSS_HIT);
                game.bossHitSoundTimer = 5;
            }
        }
    }

    /**
     * The Starfall Lance, each tick: while fire is held (and the guns are ready) it charges;
     * when fire is let go it fires: a quick tap fires a small shot, a charge fires the lance.
     */
    void updateLance() {

        if (game.bossDeathTimer > 0) {
            game.lanceCharge = 0;
            return;
        }

        boolean canFire = game.rapidTimer > 0 || (game.reloadTimer == 0 && game.ammo > 0);

        if (game.shooting && canFire && game.shotCooldown == 0) {

            int before = game.lanceCharge;
            game.lanceCharge = Math.min(GamePanel.LANCE_FULL, game.lanceCharge + (game.rapidTimer > 0 ? 2 : 1));   // rapid fire charges twice as fast

            if (before <= GamePanel.LANCE_TAP && game.lanceCharge > GamePanel.LANCE_TAP) {
                game.sound.play(SoundManager.Sfx.CHARGE);                 // a real charge has begun
            }

        } else if (!game.shooting && game.lanceCharge > 0) {

            if (game.lanceCharge <= GamePanel.LANCE_TAP) {
                fireWeapon();                                        // a tap: a small shot
            } else {
                fireLance(game.lanceCharge / (double) GamePanel.LANCE_FULL);
            }
            game.lanceCharge = 0;

        } else if (game.shooting && !canFire && game.lanceCharge == 0 && game.emptyClickTimer == 0) {

            game.sound.play(SoundManager.Sfx.EMPTY);
            game.emptyClickTimer = 20;
        }
    }

    /**
     * The Starfall Lance fires: a beam from the ship right across the screen, thicker and
     * stronger the longer it charged (power 0 - 1). It pierces everything it crosses.
     */
    void fireLance(double power) {

        game.shotCooldown = GamePanel.LANCE_COOLDOWN;

        // Badly damaged cannons sometimes fizzle the charge
        if (game.random.nextDouble() < game.parts.misfireChance()) {
            game.sound.play(SoundManager.Sfx.EMPTY);
            game.explosions.add(new Explosion(game.player.getBulletX(), game.player.getBulletY(), 0.5));
            return;
        }

        int damage = Upgrades.lanceDamage(power, game.upgrades.getCaliberLevel());
        int half = (int) Math.round((12 + 18 * power) * (mastered(MaxWeapon.STARFALL_LANCE) ? Mastery.LANCE_WIDTH : 1.0));
        int startX = game.player.getBulletX();
        int cy = game.player.getBulletY();
        Rectangle beam = new Rectangle(startX, cy - half, GamePanel.SCREEN_WIDTH - startX, half * 2);

        game.lanceFlash = GamePanel.LANCE_FLASH;
        game.lanceY = cy;
        game.lanceStartX = startX;
        game.lanceHalf = half;
        game.lancePower = power;

        int aliensHit = 0;
        for (int j = game.enemies.size() - 1; j >= 0; j--) {
            Enemy enemy = game.enemies.get(j);
            if (beam.intersects(enemy.getBounds())) {
                aliensHit++;
                enemy.takeDamage(damage);
                if (enemy.isDead()) {
                    game.battle.destroyEnemy(enemy, j);
                }
            }
        }
        if (aliensHit >= 3) {
            masteryStep(MaxWeapon.STARFALL_LANCE);       // mastery: three or more aliens in one beam
        }

        for (int j = game.hazards.size() - 1; j >= 0; j--) {
            Hazard hazard = game.hazards.get(j);
            if (!hazard.isMeteor() && beam.intersects(hazard.getBounds())) {
                hazard.takeDamage(damage);
                if (hazard.isDead()) {
                    game.battle.destroyAsteroid(j, true);
                }
            }
        }

        for (int j = game.enemyBullets.size() - 1; j >= 0; j--) {
            BossBullet shot = game.enemyBullets.get(j);
            if (shot.isDestroyable() && beam.intersects(shot.getBounds())) {
                game.enemyBullets.remove(j);
                game.battle.shotBurst(shot);
                game.score += 5;
                game.battle.earn(5, shot.getCenterX(), shot.getCenterY());
            }
        }

        for (int g = game.guardians.size() - 1; g >= 0; g--) {
            Guardian guard = game.guardians.get(g);
            if (beam.intersects(guard.getBounds())) {
                guard.takeDamage(damage);
                if (guard.isDead()) {
                    game.bosses.guardianDestroyed(g);
                }
            }
        }

        if (game.boss != null && !game.boss.isInvulnerable() && beam.intersects(game.boss.getBounds())) {
            game.boss.takeDamage(damage);
            game.bosses.playBossSound(SoundManager.Sfx.BOSS_HIT);
            game.bossHitSoundTimer = 5;
        }

        game.sound.playShot(shotFor(ShotSound.Gun.LANCE));
        game.shakeTimer = Math.max(game.shakeTimer, (int) Math.round(4 + 8 * power));
        game.battle.wearPart(ShipParts.CANNONS, ShipParts.WEAR_PER_VOLLEY * 3);

        if (game.rapidTimer == 0) {
            game.ammo--;
            if (game.ammo <= 0) {
                startReload(reloadTicks());
            }
        }
    }

    /**
     * Puts the laser beam away early (the switch or reload key while it lasts), so the
     * guns are back. Returns true if there was a beam to put away.
     */
    boolean dropLaser() {

        if (game.currentState != GamePanel.GameState.PLAYING || game.laserTimer <= 0) {
            return false;
        }
        game.laserTimer = 0;
        game.shotCooldown = Math.max(game.shotCooldown, 6);
        game.sound.play(SoundManager.Sfx.RELOAD_DONE);
        game.pickupText = "LASER OFF: BACK TO YOUR GUNS";
        game.pickupTimer = 80;
        return true;
    }

    /**
     * Switches the max weapon (C in battle, or SWITCH on the Cannons card in the hangar).
     * It only works once CANNONS is fully upgraded; the choice is saved with the ship.
     */
    void cycleMaxWeapon() {

        boolean inHangar = (game.currentState == GamePanel.GameState.UPGRADE);
        Upgrades ship = inHangar ? game.hangar : game.upgrades;

        if (!ship.maxWeaponReady()) {
            game.sound.play(SoundManager.Sfx.EMPTY);
            if (inHangar) {
                game.station.showUpgradeMessage("MAX OUT CANNONS TO UNLOCK THE MAX WEAPONS", false);
            } else {
                game.pickupText = "MAX OUT CANNONS TO UNLOCK THE MAX WEAPONS";
                game.pickupTimer = 90;
            }
            return;
        }

        MaxWeapon next = ship.cycleMaxWeapon();
        game.lanceCharge = 0;
        game.sound.play(SoundManager.Sfx.RELOAD_DONE);

        if (inHangar) {
            game.bay.install(Upgrades.CANNONS, next.title.toUpperCase());     // the robot arms swap the weapon
            game.station.showUpgradeMessage("MAX WEAPON: " + next.title.toUpperCase() + " - " + next.blurb, true);
        } else {
            game.pickupText = "MAX WEAPON: " + next.title.toUpperCase();
            game.pickupTimer = 100;
        }

        game.saves.saveProgress();
    }

    /** Homing shots turn toward the nearest alien (or the boss) each tick. */
    void steerHomingShots() {

        for (Bullet bullet : game.bullets) {

            if (!bullet.getWeapon().homing) {
                continue;
            }

            // A Nova star (or shard) hunts its own alien while it is alive and still ahead
            Enemy target = bullet.getTarget();
            if (target != null && !target.isDead() && game.enemies.contains(target) && target.getCenterX() > bullet.getX()) {
                bullet.steer(target.getCenterX(), target.getCenterY());
                continue;
            }

            double bestDistance = Double.MAX_VALUE;
            double tx = 0;
            double ty = 0;

            for (Enemy enemy : game.enemies) {
                double d = SpaceBattle.distance(enemy.getCenterX(), enemy.getCenterY(), bullet.getX(), bullet.getY());
                if (enemy.getCenterX() > bullet.getX() && d < bestDistance) {
                    bestDistance = d;
                    tx = enemy.getCenterX();
                    ty = enemy.getCenterY();
                }
            }

            if (game.boss != null && bestDistance == Double.MAX_VALUE) {
                tx = game.boss.getX() + game.boss.getWidth() / 2.0;
                ty = game.boss.getY() + game.boss.getHeight() / 2.0;
                bestDistance = 0;
            }

            if (bestDistance != Double.MAX_VALUE) {
                bullet.steer(tx, ty);
            }

            // A hunter whose alien is gone picks the nearest one as its new target
            if (bullet.getWeapon() == Weapon.NOVA || bullet.getWeapon() == Weapon.NOVA_SHARD) {
                List<Enemy> nearest = nearestAliens(bullet.getX(), bullet.getY(), 1, null);
                bullet.setTarget(nearest.isEmpty() ? null : nearest.get(0));
            }
        }
    }

    /** Ticks between volleys: faster with the AMMO MK II loader, slower with damaged cannons. */
    int shotDelay() {

        int delay = game.upgrades.getShotDelay();

        // Rapid fire (the quick shop, the power-up and overdrive) fires the same gun about twice as often
        if (game.rapidTimer > 0) {
            delay = Math.max(GamePanel.RAPID_MIN_DELAY, (delay + 1) / 2);
        }

        return (int) Math.round(delay * game.parts.fireDelayFactor());
    }

    /** A full reload. A damaged ammo feed makes it slower. */
    int reloadTicks() {

        return (int) Math.round(game.upgrades.getReloadTicks() * game.parts.reloadFactor());
    }

    void startReload(int ticks) {

        game.reloadTotal = Math.max(1, ticks);
        game.reloadTimer = game.reloadTotal;
        game.sound.play(SoundManager.Sfx.RELOAD_START);
        game.battle.wearPart(ShipParts.FEED, ShipParts.WEAR_PER_RELOAD);
    }

    /** Pressing R reloads early. It is quicker the fewer rounds are missing. */
    void startManualReload() {

        int max = game.upgrades.getAmmoMax();

        if (game.reloadTimer > 0 || game.ammo >= max) {
            return;
        }

        if (game.flares.offline(ShipParts.FEED)) {
            game.systemAlert = "SOLAR FLARE - AMMO FEED OFFLINE, CAN'T RELOAD";
            game.systemAlertTimer = 120;
            game.sound.play(SoundManager.Sfx.EMPTY);
            return;
        }

        startReload(Math.max(30, reloadTicks() * (max - game.ammo) / max));
    }

    /** SHIFT: a quick dash that dodges anything (needs ENGINES MK II). */
    void tryBoost() {

        if (game.currentState != GamePanel.GameState.PLAYING) {
            return;
        }

        if (game.upgrades.getBoostLevel() == 0) {
            game.pickupText = "BUY ENGINES MK II IN THE HANGAR TO UNLOCK BOOST";
            game.pickupTimer = 90;
            return;
        }

        if (game.parts.enginesBroken()) {
            game.systemAlert = "ENGINES BROKEN - BOOST OFFLINE";
            game.systemAlertTimer = 120;
            game.sound.play(SoundManager.Sfx.EMPTY);
            return;
        }

        if (game.flares.offline(ShipParts.ENGINES)) {
            game.systemAlert = "SOLAR FLARE - ENGINES OFFLINE, NO BOOST";
            game.systemAlertTimer = 120;
            game.sound.play(SoundManager.Sfx.EMPTY);
            return;
        }

        if (game.boostCooldown > 0 || game.player.isBoosting()) {
            return;
        }

        game.player.boost();
        game.boostCooldown = game.upgrades.getBoostCooldown();
        game.sound.play(SoundManager.Sfx.BOOST);
        game.battle.wearPart(ShipParts.ENGINES, 1.5);
    }

    /** How many laser beams fire side by side: one at the start, and one more for every LASER_BEAM_STEP upgrades bought. */
    int laserBeams() {
        return Math.max(1, Math.min(GamePanel.MAX_LASER_BEAMS, 1 + game.upgrades.purchases() / GamePanel.LASER_BEAM_STEP));
    }

    /**
     * One pulse of the laser beam: from the nose of the ship to the right edge of
     * the screen. The beam pierces, so everything along its path is hit.
     */
    void fireLaser(boolean fromCannon) {

        // The orb's beam and the built-in cannon each have their own cooldown
        if (fromCannon) {
            game.beamCooldown = GamePanel.CANNON_BEAM_INTERVAL;
        } else {
            game.shotCooldown = GamePanel.LASER_INTERVAL;
        }

        game.laserFlash = GamePanel.LASER_FLASH;
        game.laserFromCannon = fromCannon;

        int damage = fromCannon ? GamePanel.CANNON_BEAM_DAMAGE : GamePanel.LASER_DAMAGE;
        int bossDamage = fromCannon ? GamePanel.CANNON_BEAM_BOSS_DAMAGE : GamePanel.LASER_BOSS_DAMAGE;

        // The orb's beam zaps loudly; the built-in cannon's beam zaps higher and lighter (its guns are firing too)
        if (!fromCannon && game.laserSoundTimer == 0) {
            game.sound.playShot(shotFor(ShotSound.Gun.BEAM));
            game.laserSoundTimer = 14;
        } else if (fromCannon && game.cannonBeamSoundTimer == 0) {
            game.sound.playShot(shotFor(ShotSound.Gun.CANNON_BEAM));
            game.cannonBeamSoundTimer = 14;
        }

        // Several beams fire side by side, one more for every few upgrades bought
        int beams = laserBeams();
        game.laserBeamCount = beams;
        int startX = game.player.getBulletX();

        Rectangle[] beamLines = new Rectangle[beams];

        for (int b = 0; b < beams; b++) {

            // Each beam sits LASER_BEAM_SPACING below the one before, and the group is centred on the ship
            double offset = (b - (beams - 1) / 2.0) * GamePanel.LASER_BEAM_SPACING;
            beamLines[b] = new Rectangle(startX, (int) Math.round(game.player.getCenterY() + offset) - 4,
                                         GamePanel.SCREEN_WIDTH - startX, 8);
        }

        // Every beam hits what it crosses
        for (Rectangle beam : beamLines) {
            for (int j = game.enemies.size() - 1; j >= 0; j--) {

                Enemy enemy = game.enemies.get(j);

                if (beam.intersects(enemy.getBounds())) {
                    enemy.takeDamage(damage);

                    if (enemy.isDead()) {
                        game.battle.destroyEnemy(enemy, j);

                        if (!fromCannon) {
                            game.orbKills++;

                            if (game.orbKills >= 10) {
                                game.progression.unlock(Achievement.LIGHT_SHOW);
                            }
                        }
                    }
                }
            }

            // Meteors cannot be destroyed, so only asteroids take damage
            for (int j = game.hazards.size() - 1; j >= 0; j--) {

                Hazard hazard = game.hazards.get(j);

                if (!hazard.isMeteor() && beam.intersects(hazard.getBounds())) {
                    hazard.takeDamage(damage);

                    if (hazard.isDead()) {
                        game.battle.destroyAsteroid(j, true);
                    }
                }
            }

            // The beam also burns up enemy shots it passes through
            for (int j = game.enemyBullets.size() - 1; j >= 0; j--) {

                BossBullet shot = game.enemyBullets.get(j);

                if (shot.isDestroyable() && beam.intersects(shot.getBounds())) {
                    game.enemyBullets.remove(j);
                    game.battle.shotBurst(shot);
                    game.sound.play(SoundManager.Sfx.EXPLODE);
                    game.score += 5;
                    game.battle.earn(5, shot.getCenterX(), shot.getCenterY());
                }
            }

            for (int g = game.guardians.size() - 1; g >= 0; g--) {

                Guardian guard = game.guardians.get(g);

                if (beam.intersects(guard.getBounds())) {
                    guard.takeDamage(damage);

                    if (guard.isDead()) {
                        game.bosses.guardianDestroyed(g);
                    }
                }
            }

        }

        // The boss is big, so it takes one hit per pulse, however many beams cross it
        boolean bossHit = false;

        for (Rectangle beam : beamLines) {
            if (game.boss != null && beam.intersects(game.boss.getBounds())) {
                bossHit = true;
            }
        }

        if (bossHit && !game.boss.isInvulnerable()) {
            game.boss.takeDamage(bossDamage);

            if (game.bossHitSoundTimer == 0) {
                game.bosses.playBossSound(SoundManager.Sfx.BOSS_HIT);
                game.bossHitSoundTimer = 5;
            }
        }
    }

    /** True once CANNONS, AMMO CORE, ENGINES and HULL ARMOR are all at their top level. */
    boolean hasFullPower() {
        return game.upgrades.coreMaxed();
    }

    /** Q: a shockwave. It burns up enemy shots and hurts every alien and rock on screen. */
    void useNova() {

        if (game.currentState != GamePanel.GameState.PLAYING || !hasFullPower() || game.novaCooldown > 0 || game.bossDeathTimer > 0) {
            return;
        }

        game.novaCooldown = GamePanel.NOVA_COOLDOWN;
        game.shakeTimer = Math.max(game.shakeTimer, 16);
        game.explosions.add(new Explosion(game.player.getCenterX(), game.player.getCenterY(), 4.0));
        game.sound.play(SoundManager.Sfx.BIG_EXPLODE);

        // Every enemy shot on screen burns up
        for (BossBullet shot : game.enemyBullets) {
            game.battle.shotBurst(shot);
        }
        game.enemyBullets.clear();

        int killed = 0;

        for (Enemy enemy : game.enemies) {
            enemy.takeDamage(GamePanel.NOVA_DAMAGE);

            if (enemy.isDead()) {
                game.pendingKills.add(enemy);
                killed++;
            }
        }

        if (killed >= 5) {
            game.progression.unlock(Achievement.CLEAN_SWEEP);
        }

        for (int j = game.hazards.size() - 1; j >= 0; j--) {
            Hazard hazard = game.hazards.get(j);

            if (!hazard.isMeteor()) {
                hazard.takeDamage(GamePanel.NOVA_DAMAGE);

                if (hazard.isDead()) {
                    game.battle.destroyAsteroid(j, true);
                }
            }
        }

        if (game.boss != null && !game.boss.isInvulnerable()) {
            game.boss.takeDamage(GamePanel.NOVA_BOSS_DAMAGE);
        }

        game.battle.resolveBlasts();
        game.pickupText = "NOVA BLAST!";
        game.pickupTimer = 70;
        game.progression.unlock(Achievement.FULL_POWER);
    }

    /** E: rapid fire with unlimited ammo, and invulnerable, for a few seconds. */
    void useOverdrive() {

        if (game.currentState != GamePanel.GameState.PLAYING || !hasFullPower() || game.overdriveCooldown > 0 || game.bossDeathTimer > 0) {
            return;
        }

        int ticks = overdrivePlus() ? GamePanel.OVERDRIVE_TOP_TICKS : GamePanel.OVERDRIVE_TICKS;
        game.overdriveCooldown = GamePanel.OVERDRIVE_COOLDOWN;
        game.overdriveTimer = ticks;
        game.rapidTimer = Math.max(game.rapidTimer, ticks);
        game.sound.play(SoundManager.Sfx.BOOST);
        game.pickupText = overdrivePlus() ? "OVERDRIVE+!  RAPID FIRE, NO DAMAGE AND A TRAIL OF FIRE"
                                          : "OVERDRIVE!  RAPID FIRE AND NO DAMAGE";
        game.pickupTimer = 90;
        game.progression.unlock(Achievement.FULL_POWER);
    }

    /** Overdrive+: a fully upgraded ship at the top level gets the stronger Overdrive. */
    boolean overdrivePlus() {
        return hasFullPower() && game.upgrades.isTopLevel();
    }

    /** An alien was destroyed: with Overdrive+, each kill brings the next Overdrive a second sooner. */
    void overdriveKill() {
        if (game.overdriveTimer == 0 && game.overdriveCooldown > 0 && overdrivePlus()) {
            game.overdriveCooldown = Math.max(0, game.overdriveCooldown - GamePanel.OVERDRIVE_KILL_CHARGE);
        }
    }

    /**
     * Each tick: Overdrive+'s trail of fire. While it runs the ship drops blobs of fire behind
     * it; they drift back and burn out. Every few ticks what touches one (an alien, the boss) burns.
     */
    void updateOverdriveTrail() {

        List<double[]> trail = game.overdriveTrail;
        for (double[] p : trail) {
            p[0] -= 3.5;
            p[2]++;
        }
        trail.removeIf(p -> p[2] >= GamePanel.TRAIL_LIFE || p[0] < -30);

        if (game.overdriveTimer > 0 && overdrivePlus() && game.frame % 2 == 0) {
            Rectangle b = game.player.getBounds();
            trail.add(new double[]{b.x + 4, b.y + b.height / 2.0 + game.random.nextInt(9) - 4, 0});
        }

        if (trail.isEmpty() || game.frame % 6 != 0) {
            return;
        }

        for (int j = game.enemies.size() - 1; j >= 0; j--) {
            Enemy enemy = game.enemies.get(j);
            if (inTrail(enemy.getBounds())) {
                enemy.takeDamage(GamePanel.TRAIL_DAMAGE);
                if (enemy.isDead()) {
                    game.battle.destroyEnemy(enemy, j);
                }
            }
        }
        if (game.boss != null && !game.boss.isInvulnerable() && game.bossDeathTimer == 0 && inTrail(game.boss.getBounds())) {
            game.boss.takeDamage(GamePanel.TRAIL_DAMAGE);
        }
    }

    /** True if something with these bounds touches a blob of the trail that is still burning. */
    private boolean inTrail(Rectangle r) {
        Rectangle grown = new Rectangle(r.x - 12, r.y - 12, r.width + 24, r.height + 24);
        for (double[] p : game.overdriveTrail) {
            if (grown.contains(p[0], p[1])) {
                return true;
            }
        }
        return false;
    }
}
