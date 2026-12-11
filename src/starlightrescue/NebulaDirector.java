package starlightrescue;

import java.util.Random;

/**
 * Nebulae in the space battles of every mode (see Nebula): when a cloud drifts in, which
 * kind it is, and what it does to your ship while you are inside it.
 *
 *   ION CLOUD     - shots fired in it deal 50% more damage (and glow pink), but the static
 *                   wears the cannons down 2% a second
 *   DUST CLOUD    - enemy shots in it fly at half speed, but your ship slows down too
 *   ICE CLOUD     - reloads and the boost recharge go twice as fast
 *   REMNANT CLOUD - repairs your parts 3% a second, and systems a solar flare knocked out
 *                   reboot twice as fast
 *
 * One cloud at a time: it takes about half a minute to drift across the screen, and the
 * next one comes some time after it has gone, never the same kind twice in a row.
 */
final class NebulaDirector {

    static final double DUST_SPEED = 0.6;           // your ship's speed in a dust cloud
    static final double DUST_SHOT_SPEED = 0.5;      // enemy shots' speed in a dust cloud
    static final double ION_DAMAGE = 1.5;           // shots fired in an ion cloud
    static final double ION_WEAR = 2.0;             // cannon wear in an ion cloud, % a second
    static final double REMNANT_REPAIR = 3.0;       // repairs in a remnant cloud, % a second

    private final GamePanel game;
    private final Random random = new Random();

    Nebula nebula;                                  // the cloud drifting across, or null
    boolean inside = false;                         // the ship is in it
    private int nextIn;                             // ticks until the next cloud
    private Nebula.Kind last;                       // the kind of the last cloud
    private volatile Nebula ready;                  // the next cloud, painted ahead of time in the background

    NebulaDirector(GamePanel game) {
        this.game = game;
    }

    /** A new battle: no cloud yet, and the first one some time off. */
    void reset() {
        nebula = null;
        inside = false;
        last = null;
        nextIn = seconds(25, 40);
        prepareNext();
    }

    /** Paints the next cloud on another thread, so it is ready when it is due and the battle never waits for it. */
    private void prepareNext() {
        ready = null;
        Nebula.Kind kind = pickKind();
        long seed = random.nextLong();
        Thread painter = new Thread(() -> ready = Nebula.drifting(kind, new Random(seed)), "nebula-painter");
        painter.setDaemon(true);
        painter.start();
    }

    private int interval() {
        return (game.selectedMode == GamePanel.GameMode.HARDCORE) ? seconds(30, 55) : seconds(40, 70);
    }

    private int seconds(int min, int max) {
        return (min + random.nextInt(max - min + 1)) * GamePanel.TICKS_PER_SECOND;
    }

    /** Any kind but the last one. */
    Nebula.Kind pickKind() {
        Nebula.Kind[] kinds = Nebula.Kind.values();
        Nebula.Kind k;
        do {
            k = kinds[random.nextInt(kinds.length)];
        } while (k == last);
        return k;
    }

    /** A cloud of this kind starts drifting in from the right. */
    void spawn(Nebula.Kind kind) {
        nebula = Nebula.drifting(kind, random);
        last = kind;
        inside = false;
    }

    // ---------------------------------------------------------------
    // EACH TICK OF THE BATTLE
    // ---------------------------------------------------------------

    void update() {

        if (nebula == null) {
            boolean bossBusy = (game.boss != null && game.boss.isEntering()) || game.bossDeathTimer > 0 || game.warningTimer > 0 || game.bossIncoming > 0;
            if (!bossBusy && --nextIn <= 0) {
                Nebula next = ready;
                if (next != null) {
                    nebula = next;                       // the one painted ahead of time
                    last = next.kind;
                    inside = false;
                } else {
                    spawn(pickKind());
                }
            }
            return;
        }

        nebula.update();

        boolean now = nebula.contains(game.player.getCenterX(), game.player.getCenterY());
        if (now != inside) {
            inside = now;
            game.sound.play(now ? SoundManager.Sfx.NEBULA_IN : SoundManager.Sfx.NEBULA_OUT);
        }

        if (inside) {
            if (nebula.kind == Nebula.Kind.ION) {
                game.battle.wearPart(ShipParts.CANNONS, ION_WEAR / GamePanel.TICKS_PER_SECOND);
            } else if (nebula.kind == Nebula.Kind.REMNANT) {
                game.parts.repairAll(REMNANT_REPAIR / GamePanel.TICKS_PER_SECOND);
            }
        }

        if (nebula.finished()) {
            nebula = null;
            inside = false;
            nextIn = interval();
            prepareNext();
        }
    }

    // ---------------------------------------------------------------
    // WHAT THE CLOUD DOES (for the rest of the game)
    // ---------------------------------------------------------------

    /** True while the ship is inside a cloud of this kind. */
    boolean in(Nebula.Kind kind) {
        return inside && nebula != null && nebula.kind == kind;
    }

    /** Your ship's speed is multiplied by this (slower in a dust cloud). */
    double speedFactor() {
        return in(Nebula.Kind.DUST) ? DUST_SPEED : 1.0;
    }

    /** Shots fired now deal this much more damage (more in an ion cloud). */
    double damageFactor() {
        return in(Nebula.Kind.ION) ? ION_DAMAGE : 1.0;
    }

    /** How many ticks of reloading and boost recharge go by each tick (two in an ice cloud). */
    int cooling() {
        return in(Nebula.Kind.ICE) ? 2 : 1;
    }

    /** How much faster systems a solar flare knocked out reboot (twice in a remnant cloud). */
    double rebootFactor() {
        return in(Nebula.Kind.REMNANT) ? 2.0 : 1.0;
    }

    /** True if this enemy shot is in a dust cloud (so it flies slower). */
    boolean slows(BossBullet shot) {
        if (nebula == null || nebula.kind != Nebula.Kind.DUST) {
            return false;
        }
        java.awt.Rectangle b = shot.getBounds();
        return nebula.contains(b.getCenterX(), b.getCenterY());
    }
}
