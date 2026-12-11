package starlightrescue;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

/**
 * A ship's paint job (see Paint and PaintShop): what it owns, and what is fitted in each slot.
 * Every ship has its own, saved with its upgrades, and starts with the factory look.
 */
final class Livery {

    private final Set<Paint> owned = EnumSet.noneOf(Paint.class);
    private final Map<Paint.Slot, Paint> fitted = new EnumMap<>(Paint.Slot.class);

    Livery() {
        reset();
    }

    /** What is fitted in a slot (the factory item if nothing else is). */
    Paint fitted(Paint.Slot slot) {
        return fitted.get(slot);
    }

    /** True if the ship has this item (every ship has the factory items). */
    boolean owns(Paint paint) {
        return paint.isFactory() || owned.contains(paint);
    }

    /** How many items the ship has bought or won (the factory ones don't count). */
    int ownedCount() {
        return owned.size();
    }

    /** Adds an item to what the ship owns (bought, or won from a bounty). Returns false if it already had it. */
    boolean give(Paint paint) {
        return !paint.isFactory() && owned.add(paint);
    }

    /** Fits an item the ship owns. Returns false if it doesn't own it. */
    boolean fit(Paint paint) {
        if (!owns(paint)) {
            return false;
        }
        fitted.put(paint.slot, paint);
        return true;
    }

    /** True if nothing but the factory look is fitted. */
    boolean isFactory() {
        for (Paint.Slot slot : Paint.Slot.values()) {
            if (!fitted(slot).isFactory()) {
                return false;
            }
        }
        return true;
    }

    /** Back to the factory look, owning nothing. */
    void reset() {
        owned.clear();
        for (Paint.Slot slot : Paint.Slot.values()) {
            fitted.put(slot, Paint.factory(slot));
        }
    }

    // ---------- Saving (with the ship's upgrades, under its prefix) ----------

    void save(Properties data, String prefix) {

        StringBuilder list = new StringBuilder();
        for (Paint p : owned) {
            list.append(list.length() == 0 ? "" : ",").append(p.name());
        }
        data.setProperty(prefix + "paint.owned", list.toString());

        for (Paint.Slot slot : Paint.Slot.values()) {
            data.setProperty(prefix + "paint." + slot.name().toLowerCase(), fitted(slot).name());
        }
    }

    void load(Properties data, String prefix) {

        reset();
        String list = data.getProperty(prefix + "paint.owned", "");
        for (String name : list.split(",")) {
            Paint p = Paint.parse(name);
            if (p != null) {
                give(p);
            }
        }
        for (Paint.Slot slot : Paint.Slot.values()) {
            Paint p = Paint.parse(data.getProperty(prefix + "paint." + slot.name().toLowerCase()));
            if (p != null && p.slot == slot) {
                fit(p);
            }
        }
    }

    static void forget(Properties data, String prefix) {
        data.remove(prefix + "paint.owned");
        for (Paint.Slot slot : Paint.Slot.values()) {
            data.remove(prefix + "paint." + slot.name().toLowerCase());
        }
    }
}
