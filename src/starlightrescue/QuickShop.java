package starlightrescue;

import starlightrescue.Achievements.Achievement;

/**
 * The quick shop in the bottom bar: rapid fire, a shield, a repair kit, ammo and an ally,
 * bought in the middle of a battle (shields and repair kits cost more each time). After
 * you buy one, that item needs time to restock before you can buy it again (its cooldown,
 * shown draining on its button); the others can still be bought.
 */
final class QuickShop {

    private final GamePanel game;

    static final String[] QUICK_NAMES = {"RAPID FIRE", "SHIELD", "REPAIR KIT", "AMMO", "HIRE ALLY"};

    static final int[] QUICK_COSTS = {75, 90, 120, 40, 180};

    static final double[] QUICK_PRICE_GROWTH = {1.0, 1.5, 1.5, 1.0, 1.0};

    /** How long each item takes to restock after you buy it, in seconds. */
    static final int[] QUICK_COOLDOWNS = {20, 30, 30, 12, 45};

    QuickShop(GamePanel game) {
        this.game = game;
    }

    /** The quick shop's purchases play out on the ship (see ShopFx), with their sounds. */
    void updateShopFx() {

        game.shopFx.update();
        if (game.shopFx.age(ShopFx.Kind.SHIELD) == ShopFx.SHIELD_LOCK) {
            game.sound.play(SoundManager.Sfx.BAY_ZAP);           // the field snaps on
        }
        if (game.shopFx.age(ShopFx.Kind.AMMO) == ShopFx.AMMO_HOME) {
            game.sound.play(SoundManager.Sfx.RELOAD_DONE);       // the magazine clacks home
        }
        if (game.shopFx.age(ShopFx.Kind.RAPID) == ShopFx.RAPID_FIRE) {
            game.sound.play(SoundManager.Sfx.MISSILE);           // the charged guns fire their chevrons
        }
    }

    /**
     * The quick shop at the bottom of the screen. Press 1-4 (or click) to buy:
     * 1 rapid fire, 2 shield, 3 repair kit, 4 ammo refill.
     */
    /** The current price of a quick-shop item. */
    int quickCost(int slot) {
        return (int) Math.round(QUICK_COSTS[slot] * Math.pow(QUICK_PRICE_GROWTH[slot], game.quickBought[slot]));
    }

    /** True while an item is still restocking after the last time it was bought. */
    boolean coolingDown(int slot) {
        return game.quickCooldown[slot] > 0;
    }

    /** How far its restock has to go: 1 just bought, down to 0 ready. */
    double cooldownLeft(int slot) {
        return game.quickCooldown[slot] / (double) restockTicks(slot);
    }

    /** How long an item takes to restock, in ticks: quicker with each star rank (see Upgrades.starRank). */
    int restockTicks(int slot) {
        double quicker = 1.0 - game.upgrades.starRestockBonus() / 100.0;
        return (int) Math.round(QUICK_COOLDOWNS[slot] * GamePanel.TICKS_PER_SECOND * quicker);
    }

    /** The seconds left before it can be bought again, rounded up. */
    int cooldownSeconds(int slot) {
        return (int) Math.ceil(game.quickCooldown[slot] / (double) GamePanel.TICKS_PER_SECOND);
    }

    /** Counts the cooldowns down (each battle tick). A button flashes as its item is ready again. */
    void updateCooldowns() {

        for (int i = 0; i < game.quickCooldown.length; i++) {
            if (game.quickCooldown[i] > 0) {
                game.quickCooldown[i]--;
                if (game.quickCooldown[i] == 0) {
                    game.quickFlash[i] = 14;
                }
            }
        }
    }

    void quickBuy(int slot) {

        if (game.currentState != GamePanel.GameState.PLAYING || game.quickBuyCooldown > 0 || game.bossDeathTimer > 0) {
            return;
        }

        game.quickBuyCooldown = 12;

        int cost = quickCost(slot);
        String problem = null;

        if (game.bossRush.active) {
            problem = "NO QUICK SHOP IN THE BOSS RUSH";
        } else if (slot == 1 && game.shieldTimer > 0) {
            problem = "SHIELD IS ALREADY ACTIVE";
        } else if (slot == 4 && game.ally != null) {
            problem = "YOUR ALLY IS ALREADY ON YOUR WING";
        } else if (slot == 2 && game.lives >= GamePanel.MAX_LIVES && game.parts.isPerfect() && !game.flares.anyOffline()) {
            problem = "YOUR SHIP IS ALREADY IN PERFECT SHAPE";
        } else if (slot == 3 && game.ammo >= game.upgrades.getAmmoMax() && game.reloadTimer == 0) {
            problem = "MAGAZINE ALREADY FULL";
        } else if (coolingDown(slot)) {
            problem = QUICK_NAMES[slot] + " RESTOCKING - READY IN " + cooldownSeconds(slot) + "s";
        } else if (game.hangar.getCredits() < cost) {
            problem = "NOT ENOUGH CREDITS - NEED " + cost;
        }

        if (problem != null) {
            game.sound.play(SoundManager.Sfx.EMPTY);
            game.pickupText = problem;
            game.pickupTimer = 70;
            return;
        }

        game.hangar.addCredits(-cost);

        switch (slot) {

            case 0:
                game.rapidTimer = Math.min(20 * GamePanel.TICKS_PER_SECOND, game.rapidTimer + 10 * GamePanel.TICKS_PER_SECOND);
                game.shopFx.start(ShopFx.Kind.RAPID);
                game.pickupText = "RAPID FIRE ACTIVATED";
                break;

            case 1:
                game.shieldTimer = 15 * GamePanel.TICKS_PER_SECOND;
                game.shopFx.start(ShopFx.Kind.SHIELD);
                game.pickupText = "SHIELD ONLINE";
                break;

            case 2: {
                boolean life = game.lives < GamePanel.MAX_LIVES;
                boolean rebooted = game.flares.rebootAll();          // systems a solar flare knocked out restart at once
                game.shopFx.startRepair(life);
                if (life) {
                    game.lives++;
                }
                game.parts.repairAll(40);
                game.sound.play(SoundManager.Sfx.BAY_WELD);
                game.pickupText = "REPAIR KIT:  " + (rebooted ? "SYSTEMS REBOOTED,  " : "") + (life ? "+1 LIFE,  " : "") + "PARTS +40%";
                break;
            }

            case 4:
                // The ally can't be repaired and the ship gets no life from it
                game.ally = new Ally(game.player.getCenterX(), game.player.getCenterY());     // it streaks in out of hyperspace
                game.sound.play(SoundManager.Sfx.TELEPORT);
                game.pickupText = "ALLY HIRED - ALLIES CAN'T BE REPAIRED";
                game.progression.unlock(Achievement.WINGMAN);
                break;

            default:
                game.ammo = game.upgrades.getAmmoMax();
                game.reloadTimer = 0;
                game.shopFx.start(ShopFx.Kind.AMMO);
                game.pickupText = "AMMO REFILLED";
                break;
        }

        game.pickupTimer = 80;
        game.quickFlash[slot] = 24;
        game.quickBought[slot]++;
        game.quickCooldown[slot] = restockTicks(slot);
        game.floatingTexts.add(new GamePanel.FloatingText("-" + cost, game.player.getCenterX() + 20, game.player.getCenterY() - 24, UI.RED));
        game.sound.play(SoundManager.Sfx.PICKUP);
    }
}
