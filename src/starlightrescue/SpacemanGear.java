package starlightrescue;

import java.awt.Rectangle;

/**
 * The spaceman's gear in the hangar (Expedition only). With the Expedition ship on show,
 * a row of two tabs picks SHIP or SPACEMAN: in the main-menu hangar it sits under the
 * mode tabs (like Level's Easy, Moderate and Hard), and at the upgrade station between
 * sectors it sits at the top. SPACEMAN shows the blaster the pilot fights with on foot
 * (see Blaster): its four upgrades are bought and sold here like the ship's, from the
 * Expedition wallet, and undo and reset cover them too.
 *
 * UpgradeStation hands buying, selling and resetting over to this class while SPACEMAN
 * is picked, so the keys and buttons work the same on both tabs.
 */
final class SpacemanGear {

    private final GamePanel game;

    SpacemanGear(GamePanel game) {
        this.game = game;
    }

    /** Whether the SHIP | SPACEMAN tabs show: whenever the hangar shows the Expedition ship. */
    boolean tabsShown() {
        return game.hangarMode == GamePanel.GameMode.EXPEDITION;
    }

    /** True while the hangar shows the spaceman's gear instead of the ship. */
    boolean showing() {
        return game.hangarGear && tabsShown();
    }

    /** Where the two tabs are: under the mode tabs in the menu hangar, or at the top of the station. */
    Rectangle[] tabs() {
        return game.hangarFromMenu ? Layout.GEAR_TABS : Layout.GEAR_TABS_STATION;
    }

    /** Which tab is at this point (0 = SHIP, 1 = SPACEMAN), or -1. */
    int tabAt(int x, int y) {

        Rectangle[] tabs = tabs();
        for (int i = 0; i < tabs.length; i++) {
            if (tabs[i].contains(x, y)) {
                return i;
            }
        }
        return -1;
    }

    /** Switches between the ship (false) and the spaceman's gear (true). A half-done reset is cancelled. */
    void show(boolean spaceman) {

        if (spaceman == game.hangarGear) {
            return;
        }
        game.sound.play(SoundManager.Sfx.CLICK);
        game.resetConfirmTimer = 0;
        game.hangarGear = spaceman;
    }

    void buy(int track) {

        Blaster b = game.blaster;
        String name = Blaster.NAMES[track].toUpperCase();

        if (b.maxed(track)) {
            game.sound.play(SoundManager.Sfx.EMPTY);
            game.station.showUpgradeMessage(name + " IS FULLY UPGRADED", false);
            return;
        }

        int cost = b.nextCost(track);
        if (game.hangar.getCredits() < cost) {
            game.sound.play(SoundManager.Sfx.EMPTY);
            game.station.showUpgradeMessage("NOT ENOUGH CREDITS - YOU NEED " + cost, false);
            return;
        }

        String weaponBefore = b.weaponName();
        game.station.pushUndo("SPACEMAN " + name + " UPGRADE");
        game.hangar.addCredits(-cost);
        b.buy(track);
        game.sound.play(SoundManager.Sfx.UPGRADE);

        if (!b.weaponName().equals(weaponBefore)) {
            game.station.showUpgradeMessage("NEW WEAPON: " + b.weaponName().toUpperCase() + "!", true);
        } else {
            game.station.showUpgradeMessage(name + " UPGRADED: " + Blaster.describe(track, b.level(track)).toUpperCase(), true);
        }
        game.saves.saveProgress();
    }

    void sell(int track) {

        Blaster b = game.blaster;
        String name = Blaster.NAMES[track].toUpperCase();

        if (!b.canSell(track)) {
            game.sound.play(SoundManager.Sfx.EMPTY);
            game.station.showUpgradeMessage(name + " HAS NOTHING TO SELL", false);
            return;
        }

        int value = b.refundValue(track);
        game.station.pushUndo("SPACEMAN " + name + " SOLD");
        b.sell(track);
        game.hangar.addCredits(value);
        game.sound.play(SoundManager.Sfx.REFUND);
        game.station.showUpgradeMessage(name + " REFUNDED  +" + value + " CREDITS", true);
        game.saves.saveProgress();
    }

    /** True when there is something for the reset to give back. */
    boolean canReset() {
        return game.blaster.creditsSpent() > 0;
    }

    /**
     * From the main-menu hangar: the blaster goes back to how it started, and everything
     * paid for it is refunded. Like the ship's reset, it asks for a second click first.
     */
    void reset() {

        if (!canReset()) {
            game.sound.play(SoundManager.Sfx.EMPTY);
            game.station.showUpgradeMessage("THE BLASTER HAS NO UPGRADES YET", false);
            return;
        }

        if (game.resetConfirmTimer == 0) {
            game.resetConfirmTimer = 180;
            game.sound.play(SoundManager.Sfx.CLICK);
            game.station.showUpgradeMessage("CLICK RESET AGAIN TO START THE SPACEMAN'S UPGRADES OVER", false);
            return;
        }

        game.resetConfirmTimer = 0;
        int refund = game.blaster.creditsSpent();
        game.station.pushUndo("SPACEMAN RESET");
        game.blaster.reset();
        game.hangar.addCredits(refund);
        game.sound.play(SoundManager.Sfx.REFUND);
        game.station.showUpgradeMessage("SPACEMAN UPGRADES RESET  +" + refund + " CREDITS", true);
        game.saves.saveProgress();
    }
}
