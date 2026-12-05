package starlightrescue;

import starlightrescue.Achievements.Achievement;

/**
 * The quick shop in the bottom bar: rapid fire, a shield, a repair kit, ammo and an ally,
 * bought in the middle of a battle (shields and repair kits cost more each time).
 */
final class QuickShop {

    private final GamePanel game;

    static final String[] QUICK_NAMES = {"RAPID FIRE", "SHIELD", "REPAIR KIT", "AMMO", "HIRE ALLY"};

    static final int[] QUICK_COSTS = {75, 90, 120, 40, 180};

    static final double[] QUICK_PRICE_GROWTH = {1.0, 1.5, 1.5, 1.0, 1.0};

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

    void quickBuy(int slot) {

        if (game.currentState != GamePanel.GameState.PLAYING || game.quickBuyCooldown > 0 || game.bossDeathTimer > 0) {
            return;
        }

        game.quickBuyCooldown = 12;

        int cost = quickCost(slot);
        String problem = null;

        if (slot == 1 && game.shieldTimer > 0) {
            problem = "SHIELD IS ALREADY ACTIVE";
        } else if (slot == 4 && game.ally != null) {
            problem = "YOUR ALLY IS ALREADY ON YOUR WING";
        } else if (slot == 2 && game.lives >= GamePanel.MAX_LIVES && game.parts.isPerfect()) {
            problem = "YOUR SHIP IS ALREADY IN PERFECT SHAPE";
        } else if (slot == 3 && game.ammo >= game.upgrades.getAmmoMax() && game.reloadTimer == 0) {
            problem = "MAGAZINE ALREADY FULL";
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

            case 2:
                game.shopFx.startRepair(game.lives < GamePanel.MAX_LIVES);
                if (game.lives < GamePanel.MAX_LIVES) {
                    game.lives++;
                }
                game.parts.repairAll(40);
                game.sound.play(SoundManager.Sfx.BAY_WELD);
                game.pickupText = "REPAIR KIT:  +1 LIFE,  PARTS +40%";
                break;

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
        game.floatingTexts.add(new GamePanel.FloatingText("-" + cost, game.player.getCenterX() + 20, game.player.getCenterY() - 24, UI.RED));
        game.sound.play(SoundManager.Sfx.PICKUP);
    }
}
