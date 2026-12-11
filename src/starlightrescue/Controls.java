package starlightrescue;

import java.awt.event.KeyEvent;
import java.util.Properties;

/**
 * The player's keys. Each action has a key and an alternate key, and both can be
 * changed on the Controls screen (Settings, then CHANGE CONTROLS). They are saved with
 * the rest of the game.
 *
 * A few keys always do the same thing and can't be given to an action: Enter (confirm),
 * Esc (back, pause or skip), Backspace and Delete (they clear a key on the Controls
 * screen) and 1 - 6 (the quick shop, and the upgrades at the station). The arrow keys also always work in the menus.
 *
 * Giving an action a key that another action already has swaps the two, so no key
 * ever does two things at once.
 */
final class Controls {

    /** What a key can be set to do. */
    enum Action {
        UP("Move up / jump", KeyEvent.VK_W, KeyEvent.VK_UP),
        DOWN("Move down / drop", KeyEvent.VK_S, KeyEvent.VK_DOWN),
        LEFT("Move left", KeyEvent.VK_A, KeyEvent.VK_LEFT),
        RIGHT("Move right", KeyEvent.VK_D, KeyEvent.VK_RIGHT),
        FIRE("Shoot (hold)", KeyEvent.VK_SPACE, KeyEvent.VK_UNDEFINED),
        BOOST("Boost / dash", KeyEvent.VK_SHIFT, KeyEvent.VK_UNDEFINED),
        RELOAD("Reload", KeyEvent.VK_R, KeyEvent.VK_UNDEFINED),
        SWITCH_WEAPON("Switch max weapon", KeyEvent.VK_C, KeyEvent.VK_UNDEFINED),
        NOVA("Nova blast", KeyEvent.VK_Q, KeyEvent.VK_UNDEFINED),
        OVERDRIVE("Overdrive", KeyEvent.VK_E, KeyEvent.VK_UNDEFINED),
        PAUSE("Pause", KeyEvent.VK_P, KeyEvent.VK_UNDEFINED),
        MUTE("Mute / unmute", KeyEvent.VK_V, KeyEvent.VK_UNDEFINED),
        AUTOPILOT("Autopilot on / off", KeyEvent.VK_T, KeyEvent.VK_UNDEFINED);

        final String label;
        final int key;          // the default key
        final int alt;          // and the default alternate (or none)

        Action(String label, int key, int alt) {
            this.label = label;
            this.key = key;
            this.alt = alt;
        }
    }

    static final int NONE = KeyEvent.VK_UNDEFINED;
    static final int SLOTS = 2;                     // the key, and the alternate

    private final int[][] keys = new int[Action.values().length][SLOTS];

    Controls() {
        reset();
    }

    /** Back to the keys the game came with. */
    void reset() {
        for (Action a : Action.values()) {
            keys[a.ordinal()][0] = a.key;
            keys[a.ordinal()][1] = a.alt;
        }
    }

    boolean isDefault() {
        for (Action a : Action.values()) {
            if (keys[a.ordinal()][0] != a.key || keys[a.ordinal()][1] != a.alt) {
                return false;
            }
        }
        return true;
    }

    /** The key in a slot (0 = the key, 1 = the alternate), or NONE. */
    int key(Action a, int slot) {
        return keys[a.ordinal()][slot];
    }

    /** Whether a key is one of the fixed keys that no action can take. */
    static boolean reserved(int code) {
        switch (code) {
            case KeyEvent.VK_UNDEFINED:
            case KeyEvent.VK_ENTER:
            case KeyEvent.VK_ESCAPE:
            case KeyEvent.VK_BACK_SPACE:
            case KeyEvent.VK_DELETE:
            case KeyEvent.VK_1:
            case KeyEvent.VK_2:
            case KeyEvent.VK_3:
            case KeyEvent.VK_4:
            case KeyEvent.VK_5:
            case KeyEvent.VK_6:
            case KeyEvent.VK_7:
                return true;
            default:
                return false;
        }
    }

    /** The action that has this key, or null. */
    Action actionFor(int code) {
        for (Action a : Action.values()) {
            for (int s = 0; s < SLOTS; s++) {
                if (code != NONE && keys[a.ordinal()][s] == code) {
                    return a;
                }
            }
        }
        return null;
    }

    private int keyCount(Action a) {
        int n = 0;
        for (int s = 0; s < SLOTS; s++) {
            if (keys[a.ordinal()][s] != NONE) {
                n++;
            }
        }
        return n;
    }

    /**
     * Gives an action a key. If another action had that key, the two swap. Returns a
     * line for the Controls screen saying what happened (or why it couldn't be done).
     */
    String set(Action a, int slot, int code) {

        String name = name(code);
        if (reserved(code)) {
            return name + " is kept for the menus - pick another key";
        }

        int old = keys[a.ordinal()][slot];
        if (old == code) {
            return a.label + " is already " + name;
        }

        // Who has the key now?
        for (Action b : Action.values()) {
            for (int s = 0; s < SLOTS; s++) {
                if (keys[b.ordinal()][s] != code) {
                    continue;
                }
                if (b == a) {
                    // The action's other slot: just swap them round
                    keys[a.ordinal()][s] = old;
                    keys[a.ordinal()][slot] = code;
                    return a.label + " is now " + keysText(a);
                }
                if (old == NONE && keyCount(b) == 1) {
                    return name + " is the only key for " + b.label + " - give it another key first";
                }
                keys[b.ordinal()][s] = old;
                keys[a.ordinal()][slot] = code;
                return a.label + " is now " + name + ". Swapped: " + b.label + " is now " + keysText(b);
            }
        }

        keys[a.ordinal()][slot] = code;
        return a.label + " is now " + keysText(a);
    }

    /** Takes a key away from an action (it must keep at least one). Returns a line saying what happened. */
    String clear(Action a, int slot) {
        if (keys[a.ordinal()][slot] == NONE) {
            return null;
        }
        if (keyCount(a) == 1) {
            return a.label + " needs at least one key";
        }
        keys[a.ordinal()][slot] = NONE;
        return a.label + " is now " + keysText(a);
    }

    /** The action's main key, as a short name: "Space", "W", "Shift". */
    String keyName(Action a) {
        int k = keys[a.ordinal()][0] != NONE ? keys[a.ordinal()][0] : keys[a.ordinal()][1];
        return name(k);
    }

    /** Both keys: "W / Up", or just "Space". */
    String keysText(Action a) {
        int k = keys[a.ordinal()][0];
        int alt = keys[a.ordinal()][1];
        if (k == NONE) {
            return name(alt);
        }
        return (alt == NONE) ? name(k) : name(k) + " / " + name(alt);
    }

    /** A key's name, short and in plain letters (so the pixel font can draw it). */
    static String name(int code) {

        switch (code) {
            case NONE:                      return "-";
            case KeyEvent.VK_SPACE:         return "Space";
            case KeyEvent.VK_SHIFT:         return "Shift";
            case KeyEvent.VK_CONTROL:       return "Ctrl";
            case KeyEvent.VK_ALT:           return "Alt";
            case KeyEvent.VK_META:          return "Cmd";
            case KeyEvent.VK_TAB:           return "Tab";
            case KeyEvent.VK_CAPS_LOCK:     return "Caps";
            case KeyEvent.VK_UP:            return "Up";
            case KeyEvent.VK_DOWN:          return "Down";
            case KeyEvent.VK_LEFT:          return "Left";
            case KeyEvent.VK_RIGHT:         return "Right";
            case KeyEvent.VK_ENTER:         return "Enter";
            case KeyEvent.VK_ESCAPE:        return "Esc";
            case KeyEvent.VK_BACK_SPACE:    return "Backspace";
            case KeyEvent.VK_DELETE:        return "Delete";
            case KeyEvent.VK_COMMA:         return ",";
            case KeyEvent.VK_PERIOD:        return ".";
            case KeyEvent.VK_SLASH:         return "/";
            case KeyEvent.VK_SEMICOLON:     return ";";
            case KeyEvent.VK_QUOTE:         return "'";
            case KeyEvent.VK_OPEN_BRACKET:  return "[";
            case KeyEvent.VK_CLOSE_BRACKET: return "]";
            case KeyEvent.VK_BACK_SLASH:    return "\\";
            case KeyEvent.VK_MINUS:         return "-";
            case KeyEvent.VK_EQUALS:        return "=";
            case KeyEvent.VK_BACK_QUOTE:    return "`";
            case KeyEvent.VK_HOME:          return "Home";
            case KeyEvent.VK_END:           return "End";
            case KeyEvent.VK_PAGE_UP:       return "PgUp";
            case KeyEvent.VK_PAGE_DOWN:     return "PgDn";
            case KeyEvent.VK_INSERT:        return "Ins";
            default:
                break;
        }

        if ((code >= KeyEvent.VK_A && code <= KeyEvent.VK_Z) || (code >= KeyEvent.VK_0 && code <= KeyEvent.VK_9)) {
            return String.valueOf((char) code);
        }
        if (code >= KeyEvent.VK_NUMPAD0 && code <= KeyEvent.VK_NUMPAD9) {
            return "Num " + (code - KeyEvent.VK_NUMPAD0);
        }
        if (code >= KeyEvent.VK_F1 && code <= KeyEvent.VK_F12) {
            return "F" + (code - KeyEvent.VK_F1 + 1);
        }

        // Anything else: the system's name, if it is plain text
        String text = KeyEvent.getKeyText(code);
        if (text != null && !text.isEmpty() && text.length() <= 9 && text.chars().allMatch(c -> c >= 32 && c < 127)) {
            return text;
        }
        return "Key " + code;
    }

    // ---------- Saving ----------

    void save(Properties p) {
        for (Action a : Action.values()) {
            p.setProperty("keys." + a.name().toLowerCase(), keys[a.ordinal()][0] + "," + keys[a.ordinal()][1]);
        }
    }

    /** Reads the saved keys. If anything is wrong with them (a fixed key, a key used twice, an action with none), all go back to the defaults. */
    void load(Properties p) {

        int[][] read = new int[keys.length][SLOTS];
        boolean any = false;

        for (Action a : Action.values()) {
            String text = p.getProperty("keys." + a.name().toLowerCase());
            if (text == null) {
                read[a.ordinal()][0] = a.key;
                read[a.ordinal()][1] = a.alt;
                continue;
            }
            any = true;
            try {
                String[] parts = text.split(",");
                read[a.ordinal()][0] = Integer.parseInt(parts[0].trim());
                read[a.ordinal()][1] = parts.length > 1 ? Integer.parseInt(parts[1].trim()) : NONE;
            } catch (NumberFormatException e) {
                reset();
                return;
            }
        }

        if (!any) {
            return;
        }

        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (int[] pair : read) {
            if (pair[0] == NONE && pair[1] == NONE) {
                reset();
                return;
            }
            for (int k : pair) {
                if (k != NONE && (reserved(k) || !seen.add(k))) {
                    reset();
                    return;
                }
            }
        }

        for (int i = 0; i < keys.length; i++) {
            keys[i] = read[i].clone();
        }
    }
}
