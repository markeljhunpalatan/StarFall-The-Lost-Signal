package starlightrescue;

/**
 * The fully-upgraded cinematic: when the hangar's robot arms fit a ship's very last upgrade
 * (every track at its top level), a short film plays in the hangar to mark it (see
 * ShowcaseScene for the pictures). Esc skips it; every other key and click is ignored
 * until it ends (see KeyboardInput and MouseInput). It plays only once for each ship (the ship remembers it, see Upgrades.showcased); a ship
 * that was already fully upgraded plays it the next time its hangar is opened.
 *
 * It waits until the arms have finished fitting the last part and the bay has been quiet
 * for a moment, then plays, and the game goes back to the hangar.
 */
final class Showcase {

    // The parts of the film (ticks, 60 a second)
    static final int ARMS_UP = 90;          // the robot arms fold away into the ceiling
    static final int CHECK_FIRST = 100;     // the first system is checked...
    static final int CHECK_GAP = 34;        // ...and the next, this long after
    static final int SYSTEMS = Upgrades.TRACKS;
    static final int CHECKED = CHECK_FIRST + SYSTEMS * CHECK_GAP;   // every system checked: "all systems at maximum"
    static final int LIGHTS = 350;          // the hangar's lights come on, bank by bank...
    static final int LIGHT_GAP = 14;
    static final int LIGHT_BANKS = 3;
    static final int RELEASE = 410;         // ...the clamps let go and the ship lifts off its cradle
    static final int DOORS = 440;           // the bay doors open onto space
    static final int DOORS_OPEN = 510;
    static final int TITLE = 480;           // "FULLY UPGRADED"
    static final int LAUNCH = 640;          // it fires its engines and is gone through the doors
    static final int TOTAL = 780;           // the screen has faded to black: back to the hangar

    static final int WAIT = 45;             // how long the bay stays quiet before the film starts

    private final GamePanel game;

    int tick = 0;
    String shipName = "";
    String shipClass = "";
    final String[] parts = new String[SYSTEMS];      // what each system now does, as its upgrade card says it
    private int calmTicks = 0;

    Showcase(GamePanel game) {
        this.game = game;
    }

    /** True while the film is playing. */
    boolean playing() {
        return game.currentState == GamePanel.GameState.SHOWCASE;
    }

    /** True if the ship in the hangar should play the film now. */
    boolean due() {
        return game.hangar != null && game.hangar.showcaseDue() && !playing();
    }

    /**
     * Each tick, outside the film: in the hangar, once the ship is fully upgraded, the arms
     * have finished their work and the bay has been quiet for a moment, the film starts.
     */
    void watchHangar() {

        boolean calm = game.currentState == GamePanel.GameState.UPGRADE && !game.bay.busy()
                    && !game.gear.showing() && !game.transitions.covering();

        if (!calm || !due()) {
            calmTicks = 0;
            return;
        }
        if (++calmTicks >= WAIT) {
            start();
        }
    }

    /** Starts the film. */
    void start() {

        tick = 0;
        calmTicks = 0;
        shipName = game.shipName();
        shipClass = game.hangar.getShipClass();
        for (int t = 0; t < SYSTEMS; t++) {
            parts[t] = game.hangar.currentText(t);
        }
        game.previewPlayer.setLoadout(game.hangar);
        game.preview.stop();
        game.upgradeMessageTimer = 0;
        game.currentState = GamePanel.GameState.SHOWCASE;
        game.sound.play(SoundManager.Sfx.BAY_RETRACT);         // the arms fold away
    }

    /** When system "t" is checked. */
    static int checkAt(int t) {
        return CHECK_FIRST + t * CHECK_GAP;
    }

    /** One tick of the film: the sounds, on their beats. */
    void update() {

        tick++;
        game.previewPlayer.animate();

        for (int t = 0; t < SYSTEMS; t++) {
            if (tick == checkAt(t)) {
                game.sound.play(SoundManager.Sfx.BAY_LOCK);    // a lock closes on the part...
            } else if (tick == checkAt(t) + 12) {
                game.sound.play(SoundManager.Sfx.BAY_BLIP);    // ...and it reads MAX
            }
        }
        if (tick == CHECKED + 4) {
            game.sound.play(SoundManager.Sfx.UPGRADE);
        }
        for (int b = 0; b < LIGHT_BANKS; b++) {
            if (tick == LIGHTS + b * LIGHT_GAP) {
                game.sound.play(SoundManager.Sfx.BAY_CLUNK);   // a bank of lights slams on
            }
        }
        if (tick == RELEASE) {
            game.sound.play(SoundManager.Sfx.BAY_RATCHET);     // the clamps let go
            game.sound.play(SoundManager.Sfx.REBOOT);          // the engines wake
        } else if (tick == DOORS) {
            game.sound.play(SoundManager.Sfx.BAY_SERVO);       // the doors roll open
        } else if (tick == TITLE) {
            game.sound.play(SoundManager.Sfx.VICTORY);
        } else if (tick == LAUNCH - 30) {
            game.sound.play(SoundManager.Sfx.CHARGE);          // the engines build up...
        } else if (tick == LAUNCH) {
            game.sound.play(SoundManager.Sfx.BOOST);           // ...and it's gone
        }

        if (tick >= TOTAL) {
            finish();
        }
    }

    /** Esc: the film ends here (it still counts as played), and the hangar comes back. */
    void skip() {
        if (playing()) {
            game.sound.play(SoundManager.Sfx.CLICK);
            finish();
        }
    }

    /** The end of the film: the ship remembers it has played it, and the hangar comes back. */
    private void finish() {

        game.hangar.showcased = true;
        game.saves.saveProgress();
        game.currentState = GamePanel.GameState.UPGRADE;
    }
}
