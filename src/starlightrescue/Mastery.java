package starlightrescue;

import java.util.EnumMap;
import java.util.Map;
import java.util.Properties;

/**
 * Weapon mastery: each max weapon has a challenge of its own. Finishing it masters the
 * weapon on that ship: it turns gold and gains one small extra.
 *
 *   TEMPEST CHAIN   chain one bolt through all four targets, 40 times
 *                   -> gold lightning, and one more leap (five targets)
 *   NOVA SWARM      split stars on a hit 200 times
 *                   -> gold stars, and a sixth star in each volley
 *   STARFALL LANCE  hit three or more aliens with one beam, 30 times
 *                   -> a white-hot beam, 25% wider
 *
 * It counts on a ship at the top level (see WeaponSystem.masteryStep).
 *
 * Every ship keeps its own progress, saved with its upgrades.
 */
final class Mastery {

    private static final Map<MaxWeapon, Integer> TARGET = new EnumMap<>(MaxWeapon.class);
    private static final Map<MaxWeapon, String> CHALLENGE = new EnumMap<>(MaxWeapon.class);
    private static final Map<MaxWeapon, String> REWARD = new EnumMap<>(MaxWeapon.class);

    static {
        TARGET.put(MaxWeapon.TEMPEST_CHAIN, 40);
        TARGET.put(MaxWeapon.NOVA_SWARM, 200);
        TARGET.put(MaxWeapon.STARFALL_LANCE, 30);
        CHALLENGE.put(MaxWeapon.TEMPEST_CHAIN, "Chain one bolt through all 4 targets");
        CHALLENGE.put(MaxWeapon.NOVA_SWARM, "Split Nova stars on a hit");
        CHALLENGE.put(MaxWeapon.STARFALL_LANCE, "Hit 3 or more aliens with one beam");
        REWARD.put(MaxWeapon.TEMPEST_CHAIN, "Gold lightning that leaps to a 5th target");
        REWARD.put(MaxWeapon.NOVA_SWARM, "Gold stars, and a 6th star in each volley");
        REWARD.put(MaxWeapon.STARFALL_LANCE, "A white-hot beam, 25% wider");
    }

    /** The colour of a mastered weapon's shots and lightning (a hue for Sprites.vivid). */
    static final float GOLD_HUE = 0.12f;

    /** The Starfall Lance's beam once it is mastered: this much wider. */
    static final double LANCE_WIDTH = 1.25;

    private final Map<MaxWeapon, Integer> progress = new EnumMap<>(MaxWeapon.class);

    Mastery() {
        reset();
    }

    static int target(MaxWeapon weapon) {
        return TARGET.get(weapon);
    }

    static String challenge(MaxWeapon weapon) {
        return CHALLENGE.get(weapon);
    }

    static String reward(MaxWeapon weapon) {
        return REWARD.get(weapon);
    }

    int progress(MaxWeapon weapon) {
        return progress.get(weapon);
    }

    boolean mastered(MaxWeapon weapon) {
        return progress(weapon) >= target(weapon);
    }

    /** How many of the three are mastered. */
    int masteredCount() {
        int n = 0;
        for (MaxWeapon w : MaxWeapon.values()) {
            if (mastered(w)) {
                n++;
            }
        }
        return n;
    }

    /** One more toward a weapon's challenge. Returns true if that just mastered it. */
    boolean count(MaxWeapon weapon) {
        if (mastered(weapon)) {
            return false;
        }
        progress.put(weapon, progress(weapon) + 1);
        return mastered(weapon);
    }

    /** Sets a weapon's progress (for tests and setting up a ship quickly). */
    void set(MaxWeapon weapon, int value) {
        progress.put(weapon, Math.max(0, Math.min(target(weapon), value)));
    }

    void reset() {
        for (MaxWeapon w : MaxWeapon.values()) {
            progress.put(w, 0);
        }
    }

    // ---------- Saving (with the ship's upgrades, under its prefix) ----------

    void save(Properties data, String prefix) {
        for (MaxWeapon w : MaxWeapon.values()) {
            data.setProperty(prefix + "mastery." + w.name().toLowerCase(), String.valueOf(progress(w)));
        }
    }

    void load(Properties data, String prefix) {
        reset();
        for (MaxWeapon w : MaxWeapon.values()) {
            try {
                set(w, Integer.parseInt(data.getProperty(prefix + "mastery." + w.name().toLowerCase(), "0").trim()));
            } catch (NumberFormatException e) {
                set(w, 0);
            }
        }
    }

    static void forget(Properties data, String prefix) {
        for (MaxWeapon w : MaxWeapon.values()) {
            data.remove(prefix + "mastery." + w.name().toLowerCase());
        }
    }
}
