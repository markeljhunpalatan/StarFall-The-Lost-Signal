package starlightrescue;

import java.util.Properties;

/**
 * The pilot's blaster for fighting on foot (Expedition mode), with four upgrade tracks
 * of five levels each. Upgrades are bought with credits on the outfit screen and are
 * kept between expeditions (they are saved with the rest of your progress).
 *
 *   POWER  - damage of each shot
 *   RATE   - how fast it fires
 *   SPREAD - how many shots each pull of the trigger fires, fanned out
 *   PIERCE - how many creatures a shot can go through
 */
final class Blaster {

    static final int POWER = 0;
    static final int RATE = 1;
    static final int SPREAD = 2;
    static final int PIERCE = 3;
    static final int TRACKS = 4;
    static final int MAX = 5;

    static final String[] NAMES = {"Power", "Rate of fire", "Spread", "Pierce"};
    private static final String[] KEYS = {"blaster_power", "blaster_rate", "blaster_spread", "blaster_pierce"};
    private static final UI.Icon[] ICONS = {UI.Icon.BOLT, UI.Icon.AMMO, UI.Icon.STAR, UI.Icon.TARGET};

    private static final int[] DAMAGE = {8, 11, 15, 20, 26};
    private static final int[] FIRE_DELAY = {15, 12, 10, 8, 6};
    private static final int[] SHOTS = {1, 2, 3, 4, 5};
    private static final int[] PIERCES = {0, 1, 2, 3, 4};
    private static final int[] COST = {0, 150, 320, 560, 900};      // the price of reaching each level

    private final int[] level = {1, 1, 1, 1};

    int level(int track)      { return level[track]; }
    boolean maxed(int track)  { return level[track] >= MAX; }
    int nextCost(int track)   { return maxed(track) ? 0 : COST[level[track]]; }
    static UI.Icon icon(int track) { return ICONS[track]; }

    int damage()    { return DAMAGE[level[POWER] - 1]; }
    int fireDelay() { return FIRE_DELAY[level[RATE] - 1]; }
    int shots()     { return SHOTS[level[SPREAD] - 1]; }
    int pierce()    { return PIERCES[level[PIERCE] - 1]; }

    /** All four tracks added up (4 at the start, 20 fully upgraded). */
    int total() {
        int sum = 0;
        for (int v : level) {
            sum += v;
        }
        return sum;
    }

    /** What a track gives at a level, in words. */
    static String describe(int track, int lv) {
        switch (track) {
            case POWER:  return DAMAGE[lv - 1] + " damage a shot";
            case RATE:   return String.format("%.1f shots a second", 60.0 / FIRE_DELAY[lv - 1]);
            case SPREAD: return SHOTS[lv - 1] == 1 ? "1 shot" : SHOTS[lv - 1] + " shots in a fan";
            default:     return PIERCES[lv - 1] == 0 ? "Stops at the first hit" : "Goes through " + PIERCES[lv - 1];
        }
    }

    void buy(int track) {
        if (!maxed(track)) {
            level[track]++;
        }
    }

    void load(Properties data) {
        for (int t = 0; t < TRACKS; t++) {
            try {
                level[t] = Math.max(1, Math.min(MAX, Integer.parseInt(data.getProperty(KEYS[t], "1"))));
            } catch (NumberFormatException e) {
                level[t] = 1;
            }
        }
    }

    void save(Properties data) {
        for (int t = 0; t < TRACKS; t++) {
            data.setProperty(KEYS[t], String.valueOf(level[t]));
        }
    }

    void reset() {
        java.util.Arrays.fill(level, 1);
    }
}
