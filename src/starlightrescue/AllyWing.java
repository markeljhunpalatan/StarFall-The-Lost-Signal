package starlightrescue;

import starlightrescue.Achievements.Achievement;

/**
 * The hired ally ship: it flies beside you and shoots, and aliens, their shots and rocks can
 * damage it.
 */
final class AllyWing {

    private final GamePanel game;

    AllyWing(GamePanel game) {
        this.game = game;
    }

    /** Keeps the ally on your wing and makes it fire. Does nothing when no ally is hired. */
    void updateAlly() {

        if (game.ally == null) {
            return;
        }

        boolean fire = game.ally.update(game.player.getCenterX(), game.player.getCenterY());

        // It locks on to your wing (see Ally: the arrival)
        if (game.ally.consumeArrived()) {
            game.sound.play(SoundManager.Sfx.BAY_CLUNK);
        }

        if (game.ally.ticksAlive() >= 60 * GamePanel.TICKS_PER_SECOND) {
            game.progression.unlock(Achievement.LOYAL_WINGMAN);
        }

        if (fire && game.bossDeathTimer == 0) {
            game.bullets.add(new Bullet(game.ally.getGunX(), game.ally.getGunY(), 0, Weapon.ALLY, Ally.SHOT_DAMAGE, 0));
        }
    }

    /** Aliens, shots and rocks that reach the ally hurt it. Hits go to the ally, not the ship. */
    void checkAllyHits() {

        if (game.ally == null || game.ally.isArriving()) {
            return;                                 // (nothing collides with it while it streaks in)
        }

        for (int i = game.enemies.size() - 1; i >= 0 && game.ally != null; i--) {

            Enemy enemy = game.enemies.get(i);

            if (game.ally.getBounds().intersects(enemy.getBounds())) {
                game.explosions.add(new Explosion(enemy.getCenterX(), enemy.getCenterY(), 1.0));
                game.enemies.remove(i);
                damageAlly(GamePanel.ALLY_CRASH_DAMAGE);

                if (enemy.getType() == Enemy.Type.EXPLODER) {
                    game.battle.detonate(enemy.getCenterX(), enemy.getCenterY());
                }
            }
        }

        for (int i = game.enemyBullets.size() - 1; i >= 0 && game.ally != null; i--) {

            BossBullet shot = game.enemyBullets.get(i);

            if (game.ally.getBounds().intersects(shot.getBounds())) {

                if (shot.isMissile()) {
                    game.battle.shotBurst(shot);
                }

                game.enemyBullets.remove(i);
                damageAlly(GamePanel.ALLY_HIT_DAMAGE);
            }
        }

        for (int i = game.hazards.size() - 1; i >= 0 && game.ally != null; i--) {

            Hazard hazard = game.hazards.get(i);

            if (hazard.isActive() && game.ally.getBounds().intersects(hazard.getBounds())) {

                if (hazard.isMeteor()) {
                    damageAlly(GamePanel.ALLY_METEOR_DAMAGE);
                } else {
                    game.battle.destroyAsteroid(i, false);
                    damageAlly(GamePanel.ALLY_ROCK_DAMAGE);
                }
            }
        }
    }

    /**
     * Hurts the ally. The ally can't be healed, so its health only goes down.
     * Once it is destroyed it is gone, and you can hire a new one.
     */
    void damageAlly(int amount) {

        if (game.ally == null || !game.ally.takeHit(amount)) {
            return;
        }

        if (game.ally.isDead()) {

            game.explosions.add(new Explosion(game.ally.getCenterX(), game.ally.getCenterY(), 1.6));
            game.sound.play(SoundManager.Sfx.BIG_EXPLODE);
            game.ally = null;

            game.pickupText = "YOUR ALLY WAS SHOT DOWN - HIRE A NEW ONE";
            game.pickupTimer = 100;

        } else {

            game.explosions.add(new Explosion(game.ally.getCenterX(), game.ally.getCenterY(), 0.5));
            game.sound.play(SoundManager.Sfx.HIT);
        }
    }
}
