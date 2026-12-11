package starlightrescue;

/**
 * The level 10 cinematic: the first time a ship is flown at the top level, a short film
 * plays to mark it (see AscensionScene for the pictures). Esc skips it; every other key and
 * click is ignored until it ends (see KeyboardInput and MouseInput). It plays only once for
 * each ship, and a skipped film counts (the ship remembers it, see Upgrades.ascended).
 *
 * It plays at a calm moment, never in the middle of a fight:
 *   - as the intro to a battle, before the title card, if the ship flying it is at the top
 *     level and has not played it yet (a ship that was already at level 10 sees it here)
 *   - just after a battle ends (game over, mission complete or victory), if the ship
 *     reached level 10 during it
 *
 * When it ends, the game goes on to the screen it was about to show.
 */
final class Ascension {

    // The parts of the film (ticks, 60 a second)
    static final int DRIFT_END = 170;       // the ship glides in out of the dark
    static final int BURST = 340;           // ten sparks have lit its ten levels: it bursts into gold
    static final int TITLE_END = 500;       // "MAX LEVEL"
    static final int LEAVE = 750;           // what is now open has been shown (and read): it flies off
    static final int TOTAL = 830;           // the screen has faded to black

    static final int PIPS = Upgrades.MAX_PLAYER_LEVEL;     // one spark for each level
    static final int PIP_FIRST = 178;       // when the first spark sets off
    static final int PIP_GAP = 13;          // ticks between sparks
    static final int PIP_FLIGHT = 26;       // how long a spark takes to reach the ship
    static final int ROW_FIRST = 516;       // when the first "now open" row appears
    static final int ROW_GAP = 22;

    /** What a top-level ship can now do: shown one row at a time near the end. */
    static final String[][] UNLOCKS = {
        {"STAR RANKS",     "XP past level 10 earns stars and bonuses"},
        {"PAINT SHOP",     "Hull paints, flames, shot colours and decals"},
        {"STAR BOUNTIES",  "Three new contracts every day"},
        {"WEAPON MASTERY", "Master a max weapon to turn it gold"},
        {"BOSS RUSH",      "All seven bosses, back to back"},
        {"OVERDRIVE+",     "Longer, and it leaves a burning trail"}
    };

    private final GamePanel game;

    int tick = 0;
    private GamePanel.GameState then = GamePanel.GameState.TITLE_CARD;
    String shipName = "";
    String shipClass = "";
    private int calmTicks = 0;

    Ascension(GamePanel game) {
        this.game = game;
    }

    /** True while the film is playing. */
    boolean playing() {
        return game.currentState == GamePanel.GameState.ASCENSION;
    }

    /** True if the ship being flown should play the film now. */
    boolean due() {
        return game.hangar != null && game.hangar.ascensionDue() && !playing();
    }

    /** Starts the film; when it ends, the game goes on to "next". */
    void start(GamePanel.GameState next) {

        then = next;
        tick = 0;
        calmTicks = 0;
        shipName = game.shipName();
        shipClass = game.hangar.getShipClass();
        game.previewPlayer.setLoadout(game.hangar);
        game.shooting = false;
        game.bannerTimer = 0;
        game.currentState = GamePanel.GameState.ASCENSION;
        game.sound.play(SoundManager.Sfx.REBOOT);         // the ship's systems wake up
    }

    /**
     * Each tick, outside the film: if a ship reached level 10 during the battle that has just
     * ended, the film starts once its end screen has been up for a second.
     */
    void watchForCalm() {

        GamePanel.GameState s = game.currentState;
        boolean calm = s == GamePanel.GameState.GAME_OVER || s == GamePanel.GameState.MISSION_COMPLETE
                    || s == GamePanel.GameState.VICTORY;

        if (!calm || !due() || game.transitions.covering()) {
            calmTicks = 0;
            return;
        }
        if (++calmTicks >= 60) {
            start(s);
        }
    }

    /** One tick of the film: the sounds, on their beats. */
    void update() {

        tick++;
        game.previewPlayer.animate();

        if (tick >= PIP_FIRST && tick < PIP_FIRST + PIPS * PIP_GAP + PIP_FLIGHT) {
            int since = tick - PIP_FIRST - PIP_FLIGHT;
            if (since >= 0 && since % PIP_GAP == 0) {
                game.sound.play(SoundManager.Sfx.BAY_BLIP);    // a spark reaches the ship: one more level lit
            }
        }
        if (tick == BURST - 52) {
            game.sound.play(SoundManager.Sfx.WORMHOLE_CHARGE); // the ring of light tightens
        } else if (tick == BURST) {
            game.sound.play(SoundManager.Sfx.BIG_EXPLODE);
            game.sound.play(SoundManager.Sfx.UPGRADE);
        } else if (tick == BURST + 24) {
            game.sound.play(SoundManager.Sfx.VICTORY);
        } else if (tick == LEAVE + 8) {
            game.sound.play(SoundManager.Sfx.BOOST);
        }
        for (int i = 0; i < UNLOCKS.length; i++) {
            if (tick == ROW_FIRST + i * ROW_GAP) {
                game.sound.play(SoundManager.Sfx.COIN);
            }
        }

        if (tick >= TOTAL) {
            finish();
        }
    }

    /** Esc: the film ends here (it still counts as played), and the game goes on. */
    void skip() {
        if (playing()) {
            game.sound.play(SoundManager.Sfx.CLICK);
            finish();
        }
    }

    /** The end of the film: the ship remembers it has played it, and the game goes on. */
    private void finish() {

        game.hangar.ascended = true;
        game.saves.saveProgress();
        game.currentState = then;
        if (then == GamePanel.GameState.TITLE_CARD) {
            game.cardTimer = 0;
        }
    }
}
