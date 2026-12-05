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
    public enum Art { NONE, LIGHT, MOTHERSHIP, LETTER, EARTH, POD, EMPTY_POD, WORMHOLE }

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
            "He reported it that same night. No wreckage, no footage, no proof. "
          + "\"Go home, sir.\" The case was closed before it was ever opened."),

        new Page("THE SILENCE", Art.NONE,
            "Weeks became months. He stopped sleeping, stopped eating, stopped "
          + "believing anyone would listen. The apartment was too quiet, and "
          + "the depression settled in like winter."),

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
            new Page("A TRAP", Art.NONE,
                "The fleeing ships were bait. Halfway through the chase they turned as one, "
              + "and the guns in the dark woke up. The signal had been leading him here all along."),
            new Page("DEEP SPACE", Art.NONE,
                "The warship burns out behind him. Earth shrinks to a pale blue dot, "
              + "then to nothing at all. The signal grows stronger. Something enormous "
              + "is waiting ahead, hidden in the dark."),
            new Page("THE MOTHERSHIP", Art.MOTHERSHIP,
                "There. The same ship that took her. \"All power to weapons,\" he "
              + "whispers. \"I'm coming.\"")
        },

        // After Mission 3: THE MOTHERSHIP (final boss defeated)
        {
            new Page("THE MOTHERSHIP FALLS", Art.POD,
                "The mothership breaks apart in a storm of fire. Among the wreckage "
              + "drifts a single glowing escape pod."),
            new Page("FOUND HER", Art.POD,
                "He pulls alongside. Behind the glass: his wife, alive and "
              + "sleeping. For the first time in months, he can breathe."),
            new Page("THE WORMHOLE", Art.WORMHOLE,
                "Then the dying ship tears space open. A wormhole yawns ahead - "
              + "unstable, hungry, and the only road home. Deep in its light, something "
              + "made of stone is stirring. \"Hold on,\" he says. \"We're going back.\"")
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
                "The mothership breaks apart in a storm of fire. Among the wreckage "
              + "drifts a single glowing escape pod."),
            new Page("AN EMPTY POD", Art.EMPTY_POD,
                "He pulls alongside and looks through the glass. The pod is empty. "
              + "Only her bracelet lies inside - and her signal, fainter than ever, "
              + "calling from somewhere far beyond."),
            new Page("THE WORMHOLE", Art.WORMHOLE,
                "Then the dying ship tears space open. A wormhole yawns ahead - unstable, "
              + "hungry, and the only road home. \"I'll find you,\" he whispers. \"I promise.\"")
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
            "Her signal came from beyond the charted stars, then went quiet. Somewhere "
          + "out there, on one of a thousand worlds, she is waiting."),
        new Page("THE RADAR", Art.LIGHT,
            "The ship's radar can find the worlds around him. Scan them from orbit, "
          + "land, and search on foot. Every world is different, and none of them is friendly.")
    };

    // From Adventure's lonely ending ("The End?"): he goes back out to find her
    public static final Page[] EXPEDITION_RETURN = {
        new Page("NOT WITHOUT HER", Art.EMPTY_POD,
            "He turns her bracelet over in his hands. The pod was empty, but her signal is real - "
          + "faint, and coming from beyond the charted stars."),
        new Page("BACK OUT THERE", Art.LIGHT,
            "He refuels the ship before dawn. The radar can find the worlds out there: scan them "
          + "from orbit, land, and search on foot. This time he won't come home alone.")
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
