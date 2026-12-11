package starlightrescue;

/**
 * ALL of the story text lives in this one file, so you can rewrite the
 * narrative without touching any game logic.
 *
 * To rename the game, change TITLE / SUBTITLE below. The menu, the window
 * title and the ending screen all read from here.
 */
public final class Story {

    private Story() { }

    // ---------------------------------------------------------------
    // GAME NAME  (change these two lines when you decide on a title)
    // ---------------------------------------------------------------
    public static final String TITLE = "STARFALL";
    public static final String SUBTITLE = "THE LOST SIGNAL";
    public static final String WINDOW_TITLE = TITLE + ": " + SUBTITLE;

    /** Little picture drawn above the text of a story page. */
    public enum Art { NONE, LIGHT, MOTHERSHIP, LETTER, EARTH, POD, EMPTY_POD, WORMHOLE, SIGNAL }

    /** One screen of story: a small caption, a picture and the text. */
    public static final class Page {
        public final String caption;
        public final Art art;
        public final String text;

        Page(String caption, Art art, String text) {
            this.caption = caption;
            this.art = art;
            this.text = text;
        }
    }

    // ---------------------------------------------------------------
    // PROLOGUE  (plays once, the very first time the game is opened, before
    // the title screen - and again after the progress is reset)
    // ---------------------------------------------------------------
    public static final Page[] PROLOGUE = {
        new Page("BEYOND THE CHARTED STARS", Art.SIGNAL,
            "Something out there is calling. A faint signal, the same few notes, "
          + "night after night. Almost no one can hear it."),

        new Page("THE VANISHED", Art.LIGHT,
            "For years, people have disappeared without a trace - a sailor, a pilot, "
          + "a hiker on a mountain road. The reports are filed away. Nobody connects them."),

        new Page("THE GATHERING", Art.MOTHERSHIP,
            "Far out in the dark between the planets, a fleet is gathering around a ship "
          + "the size of a moon. And it is drifting closer to Earth."),

        new Page("THE LOST SIGNAL", Art.SIGNAL,
            "Earth has no idea it is in danger. Only one man is listening - because the "
          + "signal carries a voice he would know anywhere.")
    };

    // ---------------------------------------------------------------
    // INTRO  (plays before Mission 1)
    // ---------------------------------------------------------------
    public static final Page[] INTRO = {
        new Page("11:47 PM", Art.NONE,
            "Just an ordinary night. An office worker, asleep beside his wife - "
          + "the quiet end of another quiet day."),

        new Page("THE LIGHT", Art.LIGHT,
            "The earthquake came first. The walls shook, the windows rattled - "
          + "and then a blinding white light poured into the room."),

        new Page("THE SHIP", Art.MOTHERSHIP,
            "Through the glare he saw it: a ship hanging over the rooftops, and "
          + "his wife rising into it. He could only watch as the light swallowed her."),

        new Page("NO EVIDENCE", Art.NONE,
            "No wreckage, no footage, no proof. \"Go home, sir.\" The case was closed "
          + "before it was ever opened. Weeks became months, and the apartment grew too quiet to bear."),

        new Page("A LETTER", Art.LETTER,
            "Then one morning, a letter slid under his door. No stamp. No return "
          + "address. Only a set of coordinates and one line: \"If you want to "
          + "see her again - come.\""),

        new Page("THE MISSION", Art.EARTH,
            "The coordinates led to a hidden launch bay and a single fighter "
          + "waiting on the pad. The mission: defend Earth from the alien fleet - "
          + "and follow the signal to wherever they took her.")
    };

    // ---------------------------------------------------------------
    // STORY AFTER EACH MISSION  (index 0 = after Mission 1, and so on)
    // ---------------------------------------------------------------
    public static final Page[][] AFTER_MISSION = {

        // After Mission 1: EARTH DEFENSE
        {
            new Page("EARTH IS SAFE - FOR NOW", Art.EARTH,
                "The alien commander's ship breaks apart in the dark. Earth glows "
              + "quietly behind him, untouched. But the surviving aliens are all "
              + "retreating in one direction."),
            new Page("THE SIGNAL", Art.NONE,
                "A faint pulse crackles from the wreckage - the same pattern he saw in "
              + "the light that night. \"Follow it,\" says the voice from the launch "
              + "bay. \"It leads to her.\"")
        },

        // After Mission 2: DEEP-SPACE PURSUIT
        {
            new Page("DEEP SPACE", Art.NONE,
                "The warship burns out behind him. Earth shrinks to a pale blue dot, "
              + "then to nothing at all. Ahead, the signal grows stronger."),
            new Page("THE MOTHERSHIP", Art.MOTHERSHIP,
                "Then something blots out the stars: the ship from that night. "
              + "\"All power to weapons,\" he whispers. \"I'm coming.\"")
        },

        // After Mission 3: THE MOTHERSHIP (final boss defeated)
        {
            new Page("THE MOTHERSHIP FALLS", Art.POD,
                "The mothership goes up in a storm of fire. Among the wreckage "
              + "drifts a single glowing escape pod."),
            new Page("FOUND HER", Art.POD,
                "He pulls alongside. Behind the glass: his wife, alive and "
              + "sleeping. For the first time in months, he can breathe."),
            new Page("THE WORMHOLE", Art.WORMHOLE,
                "Then the dying ship tears space open, and a wormhole yawns ahead. "
              + "\"Hold on,\" he tells her. \"We're going home.\"")
        },

        // After Mission 4: THE WORMHOLE (ending)
        {
            new Page("THE WAY HOME", Art.WORMHOLE,
                "The stone giant crumbles into the light, and the way is open. The ship "
              + "shudders through the wormhole - and then, impossibly, there is blue below them. Earth."),
            new Page("HOME", Art.EARTH,
                "Dawn breaks over the city. No one will ever believe where they have "
              + "been, but this time he does not need them to. She is with him. "
              + "That is all the proof he needs."),
            new Page("THE END", Art.NONE,
                "He still does not know who sent the letter. Somewhere out there the "
              + "signal is still lost... and someone is still listening.")
        }
    };

    // ---------------------------------------------------------------
    // ADVENTURE, WHEN SHE IS NOT IN THE POD  (there is a chance of it: see
    // GamePanel.continueAfterMission). Index 2 = after Mission 3, 3 = after Mission 4.
    // ---------------------------------------------------------------
    public static final Page[][] AFTER_MISSION_ALONE = {
        {},
        {},

        // After Mission 3: THE MOTHERSHIP - but the pod is empty
        {
            new Page("THE MOTHERSHIP FALLS", Art.POD,
                "The mothership goes up in a storm of fire. Among the wreckage "
              + "drifts a single glowing escape pod."),
            new Page("AN EMPTY POD", Art.EMPTY_POD,
                "He pulls alongside and looks through the glass. The pod is empty. "
              + "Only her bracelet lies inside."),
            new Page("THE WORMHOLE", Art.WORMHOLE,
                "Then the dying ship tears space open, and a wormhole yawns ahead. "
              + "\"I'll find you,\" he whispers. \"I promise.\"")
        },

        // After Mission 4: THE WORMHOLE - home, alone
        {
            new Page("THE WAY HOME", Art.WORMHOLE,
                "The stone giant crumbles into the light, and the way is open. The ship "
              + "shudders through the wormhole, and there is blue below. Earth. "
              + "But the seat beside him is empty."),
            new Page("HOME", Art.EARTH,
                "Dawn breaks over the city. He keeps her bracelet by the window, and "
              + "the radio on, night after night. Listening."),
            new Page("THE END?", Art.NONE,
                "Then one night the radio crackles. Faint, from beyond the charted stars: "
              + "her signal. She is still out there. And he is going back for her.")
        }
    };

    /** The story after a campaign mission: the usual one, or the one where she was not in the pod. */
    static Page[] afterMission(int finished, boolean foundHer) {
        if (!foundHer && finished < AFTER_MISSION_ALONE.length && AFTER_MISSION_ALONE[finished].length > 0) {
            return AFTER_MISSION_ALONE[finished];
        }
        return AFTER_MISSION[finished];
    }

    // ---------------------------------------------------------------
    // EXPEDITION MODE: the search across uncharted worlds
    // ---------------------------------------------------------------
    public static final Page[] EXPEDITION_INTRO = {
        new Page("THE EDGE", Art.NONE,
            "Her signal came from past the edge of every map, then went quiet. Somewhere "
          + "out there, on one of a thousand worlds, she is waiting."),
        new Page("THE RADAR", Art.LIGHT,
            "The ship's radar can find the worlds around him. Scan them from orbit, "
          + "land, and search on foot. Every world is different, and none of them is friendly.")
    };

    // From Adventure's lonely ending ("The End?"): he goes back out to find her
    public static final Page[] EXPEDITION_RETURN = {
        new Page("NOT WITHOUT HER", Art.EMPTY_POD,
            "He refuels the ship before dawn, her bracelet in his pocket. The signal is too faint "
          + "to lead him straight to her, but it narrows the search to a few uncharted worlds."),
        new Page("BACK OUT THERE", Art.LIGHT,
            "The radar can find them: scan each world from orbit, land, and search on foot. "
          + "This time he won't come home alone.")
    };

    public static final Page[] EXPEDITION_FOUND = {
        new Page("THE WRECK", Art.POD,
            "Half buried in the dust lies a small, scorched ship. The hatch is open. "
          + "Inside, a figure stirs - and looks up."),
        new Page("TOGETHER", Art.LIGHT,
            "\"I knew you'd come.\" The long search is over. Now there is only the way home.")
    };

    // After they take off together and fly through the wormhole (see ExpeditionFinale)
    public static final Page[] EXPEDITION_HOME = {
        new Page("HOME", Art.EARTH,
            "The wormhole lets them go above a small blue world. Earth. Behind them, "
          + "the uncharted stars fall quiet. The signal has done its work."),
        new Page("THE END", Art.NONE,
            "Some nights he still turns on the radio, out of habit. It stays silent now. "
          + "Everything he was searching for is right beside him.")
    };
}
