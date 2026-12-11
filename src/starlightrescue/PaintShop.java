package starlightrescue;

import java.awt.Rectangle;
import java.util.List;

/**
 * The paint shop (see Paint): a ship at the top level spends its credits on hull paints,
 * engine flames, shot colours and decals. The four slots are tabs; each item is a card
 * that tries itself on the ship as you point at it, then buys (or fits) it when clicked.
 * A few items can't be bought: they are won from the star bounties (see Bounties).
 */
final class PaintShop {

    private final GamePanel game;

    Paint.Slot slot = Paint.Slot.HULL;  // the tab on show
    int cursor = 0;                     // the card picked with the keys
    String message = "";
    boolean messageGood = true;
    int messageTimer = 0;
    private GamePanel.GameState returnTo = GamePanel.GameState.MENU;

    PaintShop(GamePanel game) {
        this.game = game;
    }

    /** Opens the shop for the hangar ship, if it is at the top level. Returns false (with a buzz) if not. */
    boolean open(GamePanel.GameState from) {

        if (!game.hangar.isTopLevel()) {
            game.sound.play(SoundManager.Sfx.EMPTY);
            return false;
        }
        returnTo = from;
        slot = Paint.Slot.HULL;
        cursor = indexOf(game.hangar.livery.fitted(slot));
        message = "";
        messageTimer = 0;
        game.previewPlayer.setLoadout(game.hangar);
        game.sound.play(SoundManager.Sfx.CLICK);
        game.currentState = GamePanel.GameState.PAINT_SHOP;
        return true;
    }

    void close() {
        game.previewPlayer.setLoadout(game.hangar);
        game.currentState = returnTo;
    }

    /** The items on the tab on show. */
    List<Paint> items() {
        return Paint.forSlot(slot);
    }

    private int indexOf(Paint p) {
        return Math.max(0, items().indexOf(p));
    }

    /** Shows another slot's tab. */
    void showSlot(Paint.Slot s) {
        if (s == slot) {
            return;
        }
        slot = s;
        cursor = indexOf(game.hangar.livery.fitted(slot));
        game.previewPlayer.setLoadout(game.hangar);
        game.sound.play(SoundManager.Sfx.CLICK);
    }

    void stepSlot(int step) {
        Paint.Slot[] all = Paint.Slot.values();
        showSlot(all[Math.floorMod(slot.ordinal() + step, all.length)]);
    }

    /** The arrow keys move round the cards (three to a row). */
    void moveCursor(int dx, int dy) {
        int n = items().size();
        int next = cursor + dx + dy * Layout.PAINT_COLUMNS;
        if (next >= 0 && next < n) {
            cursor = next;
            game.sound.play(SoundManager.Sfx.CLICK);
        }
    }

    /** The card under the mouse (or -1). */
    int cardAt(int x, int y) {
        for (int i = 0; i < items().size(); i++) {
            if (Layout.paintCard(i).contains(x, y)) {
                return i;
            }
        }
        return -1;
    }

    /** The item being looked at: the one under the mouse, or the one picked with the keys. */
    Paint looking(int mouseX, int mouseY) {
        int i = cardAt(mouseX, mouseY);
        return items().get(i >= 0 ? i : Math.min(cursor, items().size() - 1));
    }

    /**
     * Buys or fits an item: one the ship owns is fitted; one it doesn't is bought (if it can
     * pay) and fitted. A bounty-only item can't be bought.
     */
    void choose(Paint p) {

        Upgrades ship = game.hangar;
        Livery livery = ship.livery;
        cursor = indexOf(p);

        if (livery.owns(p)) {
            if (livery.fitted(p.slot) == p) {
                say(p.title.toUpperCase() + " IS ALREADY FITTED", true);
                game.sound.play(SoundManager.Sfx.CLICK);
            } else {
                livery.fit(p);
                say(p.title.toUpperCase() + " FITTED", true);
                game.sound.play(SoundManager.Sfx.BAY_LOCK);
            }
        } else if (p.isBountyOnly()) {
            say("WIN " + p.title.toUpperCase() + " FROM A STAR BOUNTY: IT CAN'T BE BOUGHT", false);
            game.sound.play(SoundManager.Sfx.EMPTY);
            return;
        } else if (ship.getCredits() < p.price) {
            say("NEED " + (p.price - ship.getCredits()) + " MORE CREDITS FOR " + p.title.toUpperCase(), false);
            game.sound.play(SoundManager.Sfx.EMPTY);
            return;
        } else {
            ship.addCredits(-p.price);
            livery.give(p);
            livery.fit(p);
            say("BOUGHT " + p.title.toUpperCase() + " AND FITTED IT", true);
            game.sound.play(SoundManager.Sfx.COIN);
            game.sound.play(SoundManager.Sfx.BAY_TORCH);
        }

        game.previewPlayer.setLoadout(ship);
        game.saves.saveProgress();
    }

    /** ENTER: buys or fits the card picked with the keys. */
    void chooseCursor() {
        choose(items().get(Math.min(cursor, items().size() - 1)));
    }

    /** A click: a tab, a card or BACK. */
    void click(int x, int y) {

        for (int i = 0; i < Layout.PAINT_TABS.length; i++) {
            if (Layout.PAINT_TABS[i].contains(x, y)) {
                showSlot(Paint.Slot.values()[i]);
                return;
            }
        }
        int card = cardAt(x, y);
        if (card >= 0) {
            choose(items().get(card));
            return;
        }
        if (Layout.HELP_BACK_BUTTON.contains(x, y)) {
            close();
        }
    }

    /** The buttons the mouse can point at, for the hand cursor. */
    Rectangle[] buttons() {
        int n = items().size();
        Rectangle[] list = new Rectangle[Layout.PAINT_TABS.length + n + 1];
        System.arraycopy(Layout.PAINT_TABS, 0, list, 0, Layout.PAINT_TABS.length);
        for (int i = 0; i < n; i++) {
            list[Layout.PAINT_TABS.length + i] = Layout.paintCard(i);
        }
        list[list.length - 1] = Layout.HELP_BACK_BUTTON;
        return list;
    }

    private void say(String text, boolean good) {
        message = text;
        messageGood = good;
        messageTimer = 150;
    }

    /** Each tick: the message fades, and the preview ship's engines run. */
    void update() {
        if (messageTimer > 0) {
            messageTimer--;
        }
    }
}
