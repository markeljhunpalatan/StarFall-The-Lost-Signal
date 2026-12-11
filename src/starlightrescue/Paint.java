package starlightrescue;

import java.util.ArrayList;
import java.util.List;

/**
 * Everything the paint shop sells (see PaintShop): hull paints, engine flames, shot colours
 * and decals. A ship at the top level can buy them with its credits; a few can't be bought
 * at all and are only won from the star bounties (see Bounties).
 *
 * A hull paint recolours the whole ship, and its shots, engine trail and boost glow follow
 * it (they take the hull's main colour), unless a shot colour is fitted as well.
 */
enum Paint {

    // ---- Hull paints ----
    HULL_FACTORY(Slot.HULL, "Factory", 0, Style.NONE, 0f),
    CRIMSON(Slot.HULL, "Crimson", 500, Style.HUE, 0.99f),
    EMERALD(Slot.HULL, "Emerald", 500, Style.HUE, 0.37f),
    ROYAL(Slot.HULL, "Royal blue", 500, Style.HUE, 0.62f),
    SUNSET(Slot.HULL, "Sunset", 700, Style.HUE, 0.07f),
    ULTRAVIOLET(Slot.HULL, "Ultraviolet", 700, Style.HUE, 0.79f),
    ARCTIC(Slot.HULL, "Arctic", 900, Style.WHITE, 0.55f),
    GOLD_LEAF(Slot.HULL, "Gold leaf", Price.BOUNTY, Style.GOLD, 0.12f),
    STEALTH(Slot.HULL, "Stealth", Price.BOUNTY, Style.DARK, 0.62f),
    PRISM(Slot.HULL, "Prism", Price.BOUNTY, Style.RAINBOW, 0f),

    // ---- Engine flames ----
    FLAME_FACTORY(Slot.FLAME, "Factory", 0, Style.NONE, 0f),
    FLAME_ICE(Slot.FLAME, "Ice", 300, Style.HUE, 0.55f),
    FLAME_TOXIC(Slot.FLAME, "Toxic", 300, Style.HUE, 0.30f),
    FLAME_INFERNO(Slot.FLAME, "Inferno", 400, Style.HUE, 0.04f),
    FLAME_WHITE(Slot.FLAME, "White-hot", 500, Style.WHITE, 0.6f),
    FLAME_RAINBOW(Slot.FLAME, "Rainbow", Price.BOUNTY, Style.RAINBOW, 0f),

    // ---- Shot colours (the hull's own colour unless one is fitted) ----
    SHOTS_HULL(Slot.SHOTS, "Hull colour", 0, Style.NONE, 0f),
    SHOTS_RED(Slot.SHOTS, "Red", 300, Style.HUE, 0.0f),
    SHOTS_GREEN(Slot.SHOTS, "Green", 300, Style.HUE, 0.33f),
    SHOTS_CYAN(Slot.SHOTS, "Cyan", 300, Style.HUE, 0.50f),
    SHOTS_PINK(Slot.SHOTS, "Pink", 300, Style.HUE, 0.90f),
    SHOTS_GOLD(Slot.SHOTS, "Gold", 400, Style.HUE, 0.13f),

    // ---- Decals: an emblem painted on the hull ----
    DECAL_NONE(Slot.DECAL, "None", 0, Style.NONE, 0f),
    DECAL_STAR(Slot.DECAL, "Star", 400, Style.NONE, 0.13f),
    DECAL_SKULL(Slot.DECAL, "Skull", 400, Style.NONE, 0f),
    DECAL_BOLT(Slot.DECAL, "Lightning", 400, Style.NONE, 0.15f),
    DECAL_WINGS(Slot.DECAL, "Wings", 600, Style.NONE, 0.55f),
    DECAL_CROWN(Slot.DECAL, "Crown", Price.BOUNTY, Style.NONE, 0.13f);

    /** The four things on a ship that can be painted, each with one item fitted at a time. */
    enum Slot {
        HULL("Hull paint"), FLAME("Engine flame"), SHOTS("Shots"), DECAL("Decal");

        final String title;

        Slot(String title) {
            this.title = title;
        }
    }

    /** How an item changes the colours it paints. */
    enum Style {
        NONE,       // leaves them as they are (the factory look)
        HUE,        // turns every coloured pixel to one colour (hue), keeping its light and shade
        WHITE,      // pale, nearly white, with a hint of the hue
        GOLD,       // rich gold, brighter on the highlights
        DARK,       // dark grey, with only a trace of colour left
        RAINBOW     // the colours of the rainbow, flowing across it
    }

    /** The price that marks an item as a bounty reward: it can't be bought (see isBountyOnly). */
    private static final class Price {
        static final int BOUNTY = -1;
    }

    final Slot slot;
    final String title;
    final int price;
    final Style style;
    final float hue;        // 0 - 1: the colour a HUE item paints (and the swatch's colour for the others)

    Paint(Slot slot, String title, int price, Style style, float hue) {
        this.slot = slot;
        this.title = title;
        this.price = price;
        this.style = style;
        this.hue = hue;
    }

    /** Can only be won from a star bounty, never bought. */
    boolean isBountyOnly() {
        return price < 0;
    }

    /** The free item each slot starts with (the factory look). Every ship owns these. */
    boolean isFactory() {
        return price == 0;
    }

    /** The factory item for a slot. */
    static Paint factory(Slot slot) {
        for (Paint p : values()) {
            if (p.slot == slot && p.isFactory()) {
                return p;
            }
        }
        throw new IllegalArgumentException(slot.name());
    }

    /** Every item for a slot, in shop order. */
    static List<Paint> forSlot(Slot slot) {
        List<Paint> list = new ArrayList<>();
        for (Paint p : values()) {
            if (p.slot == slot) {
                list.add(p);
            }
        }
        return list;
    }

    /** Every item that can only be won from a bounty. */
    static List<Paint> bountyRewards() {
        List<Paint> list = new ArrayList<>();
        for (Paint p : values()) {
            if (p.isBountyOnly()) {
                list.add(p);
            }
        }
        return list;
    }

    /** The item saved under this name, or null. */
    static Paint parse(String name) {
        if (name == null) {
            return null;
        }
        try {
            return valueOf(name.trim());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
