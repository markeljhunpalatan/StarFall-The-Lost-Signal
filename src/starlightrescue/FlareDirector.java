package starlightrescue;

import java.awt.Color;
import java.util.Arrays;
import java.util.Random;

/**
 * Solar flares in the space battles of every mode (see SolarFlare): when they come, how
 * fierce they can be, what they do to the ship, and how its systems come back.
 *
 * A flare that reaches the ship knocks systems offline:
 *
 *   CANNONS offline   - the guns can't fire
 *   AMMO FEED offline - the magazine can't reload (rounds still loaded can be fired)
 *   ENGINES offline   - the ship can only drift, and can't boost
 *
 * Hotter stars also damage the systems they hit. A shield soaks up a flare (and shatters),
 * and the boost dash or overdrive carries the ship through it unharmed.
 *
 * A few seconds before each flare a forecast shows which star it is, what it will knock out,
 * and how to beat it with what the ship has (see counterTip).
 *
 * Systems restart by themselves after a while. A repair kit from the quick shop or a green
 * repair pickup brings them all back at once, and the hull upgrades add AUTO-REPAIR:
 * HULL ARMOR's second level restarts them twice as fast, HULL MK II four times as fast.
 */
final class FlareDirector {

    private final GamePanel game;
    private final Random random = new Random();

    SolarFlare flare;                                   // the flare on its way, or null
    private int nextIn;                                 // ticks until the next flare's warning
    SolarFlare.Star nextStar;                           // the star of the next flare, once its forecast is up
    static final int FORECAST_TICKS = 5 * GamePanel.TICKS_PER_SECOND;
    private final double[] offline = new double[ShipParts.COUNT];   // ticks each system stays down
    private final double[] outage = new double[ShipParts.COUNT];    // how long it was knocked out for
    private final Color[] offlineColor = new Color[ShipParts.COUNT];
    int flash = 0;                                      // the screen lights up as the wave hits
    Color flashColor = Color.WHITE;

    static final int FLASH_TICKS = 24;

    FlareDirector(GamePanel game) {
        this.game = game;
    }

    /** A new battle: no flare, every system working, and the first flare some time off. */
    void reset() {
        flare = null;
        nextStar = null;
        Arrays.fill(offline, 0);
        Arrays.fill(outage, 0);
        flash = 0;
        nextIn = seconds(game.selectedMode == GamePanel.GameMode.EXPEDITION ? 12 : 18,
                         game.selectedMode == GamePanel.GameMode.EXPEDITION ? 20 : 28);
    }

    // ---------------------------------------------------------------
    // WHICH STARS, AND HOW OFTEN (each mode gets fiercer ones as it goes on)
    // ---------------------------------------------------------------

    /** The hottest kind of star whose flares can come in this battle. */
    SolarFlare.Star hottest() {

        switch (game.selectedMode) {

            case LEVEL:
                switch (game.selectedDifficulty) {
                    case EASY:     return SolarFlare.Star.ORANGE;
                    case MODERATE: return SolarFlare.Star.WHITE;
                    default:       return SolarFlare.Star.BLUE_GIANT;
                }

            case HARDCORE:
                return SolarFlare.Star.BLUE_GIANT;

            case EXPEDITION: {
                int round = (game.expedition == null) ? 1 : game.expedition.round;
                SolarFlare.Star[] bySector = {SolarFlare.Star.ORANGE, SolarFlare.Star.ORANGE, SolarFlare.Star.YELLOW, SolarFlare.Star.WHITE};
                return round < bySector.length ? bySector[round] : SolarFlare.Star.BLUE_GIANT;
            }

            default: {      // Adventure: mild flares in the first missions, all kinds by the end
                SolarFlare.Star[] byMission = {SolarFlare.Star.RED_DWARF, SolarFlare.Star.ORANGE, SolarFlare.Star.YELLOW, SolarFlare.Star.WHITE};
                return game.missionIndex < byMission.length ? byMission[game.missionIndex] : SolarFlare.Star.BLUE_GIANT;
            }
        }
    }

    /** The time to the next flare, in ticks. */
    private int interval() {

        switch (game.selectedMode) {

            case LEVEL:
                switch (game.selectedDifficulty) {
                    case EASY:     return seconds(60, 80);
                    case MODERATE: return seconds(45, 65);
                    default:       return seconds(35, 50);
                }

            case HARDCORE: {
                int minutes = game.hardcoreTicks / (60 * GamePanel.TICKS_PER_SECOND);
                int sooner = Math.min(20, minutes * 2);         // closer together the longer you last
                return seconds(45 - sooner, 60 - sooner);
            }

            case EXPEDITION:
                return seconds(40, 60);

            default:
                return seconds(50, 70);
        }
    }

    private int seconds(int min, int max) {
        return (min + random.nextInt(max - min + 1)) * GamePanel.TICKS_PER_SECOND;
    }

    /** Picks a star up to the hottest allowed: the cooler ones come more often, like real stars. */
    SolarFlare.Star pickStar() {

        SolarFlare.Star hottest = hottest();
        int total = 0;
        for (SolarFlare.Star s : SolarFlare.Star.values()) {
            if (s.ordinal() <= hottest.ordinal()) {
                total += s.weight();
            }
        }
        int roll = random.nextInt(total);
        for (SolarFlare.Star s : SolarFlare.Star.values()) {
            if (s.ordinal() <= hottest.ordinal()) {
                roll -= s.weight();
                if (roll < 0) {
                    return s;
                }
            }
        }
        return SolarFlare.Star.RED_DWARF;
    }

    // ---------------------------------------------------------------
    // EACH TICK OF THE BATTLE
    // ---------------------------------------------------------------

    void update() {

        if (flash > 0) {
            flash--;
        }
        updateOutages();

        if (flare != null) {

            flare.update();
            if (flare.waveLaunched()) {
                game.sound.play(SoundManager.Sfx.FLARE_HIT);         // the wave goes out with a roar and a crackle
            }
            if (!flare.struck && flare.reaches(game.player.getCenterX(), game.player.getCenterY())) {
                flare.struck = true;
                strike(flare);
            }
            if (flare.finished()) {
                flare = null;
            }
            return;
        }

        // Not while a boss is making its entrance or blowing up
        boolean bossBusy = (game.boss != null && game.boss.isEntering()) || game.bossDeathTimer > 0 || game.warningTimer > 0 || game.bossIncoming > 0;
        if (bossBusy) {
            return;
        }

        // A few seconds ahead, the forecast: the star is picked now, so it can say what is coming
        if (nextIn <= FORECAST_TICKS && nextStar == null) {
            nextStar = pickStar();
        }
        if (--nextIn <= 0) {
            start(nextStar != null ? nextStar : pickStar());
        }
    }

    /** True while the forecast of the next flare shows (before its star starts to swell). */
    boolean forecasting() {
        return flare == null && nextStar != null && nextIn > 0;
    }

    /** Whole seconds until the next flare's warning. */
    int forecastSeconds() {
        return (int) Math.ceil(nextIn / (double) GamePanel.TICKS_PER_SECOND);
    }

    /** How to beat a flare with what the ship has right now. */
    String counterTip() {

        String boost = game.controls.keyName(Controls.Action.BOOST);
        if (game.shieldTimer > 0) {
            return "Your shield will soak it up";
        }
        if (game.upgrades.getBoostLevel() > 0) {
            return "Boost (" + boost + ") as the wave hits you";
        }
        return "A Shield from the quick shop soaks it";
    }

    /** A flare begins: the star swells at the edge of the screen, and the warning shows. */
    void start(SolarFlare.Star star) {
        nextStar = null;
        flare = new SolarFlare(star, star.systems(random), random.nextBoolean(), 150 + random.nextInt(250));
        nextIn = interval();
        game.sound.play(SoundManager.Sfx.FLARE_WARN);
    }

    /** The wave has reached the ship. */
    private void strike(SolarFlare f) {

        flashColor = f.star.color;

        // A shield soaks it up, and shatters
        if (game.shieldTimer > 0) {
            game.shieldTimer = 0;
            game.player.breakShield();
            game.damageCooldown = Math.max(game.damageCooldown, 30);
            game.sound.play(SoundManager.Sfx.SHIELD_BREAK);
            flash = FLASH_TICKS / 2;
            game.pickupText = "THE SHIELD SOAKED UP THE FLARE";
            game.pickupTimer = 90;
            return;
        }

        // Boosting, in overdrive or just hit: the ship goes through it unharmed
        if (game.battle.invulnerable()) {
            flash = FLASH_TICKS / 2;
            game.pickupText = "FLARE DODGED!";
            game.pickupTimer = 80;
            return;
        }

        flash = FLASH_TICKS;
        game.shakeTimer = Math.max(game.shakeTimer, 10);
        game.sound.play(SoundManager.Sfx.POWER_DOWN);

        int ticks = f.star.outageSeconds * GamePanel.TICKS_PER_SECOND;
        for (int part : f.systems) {
            if (f.star.damages()) {
                game.battle.wearPart(part, f.star.damage);
            }
            offline[part] = Math.max(offline[part], ticks);
            outage[part] = offline[part];
            offlineColor[part] = f.star.color;
        }

        game.systemAlert = "SOLAR FLARE  -  " + f.systemsText() + " OFFLINE";
        game.systemAlertTimer = 170;
    }

    /** Offline systems restart by themselves, faster with AUTO-REPAIR. */
    private void updateOutages() {

        double speed = repairSpeed();

        for (int part = 0; part < ShipParts.COUNT; part++) {
            if (offline[part] > 0) {
                offline[part] = Math.max(0, offline[part] - speed);
                if (offline[part] == 0) {
                    backOnline(part);
                }
            }
        }
    }

    private void backOnline(int part) {
        game.sound.play(SoundManager.Sfx.REBOOT);
        game.pickupText = ShipParts.NAMES[part] + " BACK ONLINE";
        game.pickupTimer = 70;
    }

    // ---------------------------------------------------------------
    // REPAIRS
    // ---------------------------------------------------------------

    /** 0 = no auto-repair, 1 = AUTO-REPAIR (HULL ARMOR level 2), 2 = fast auto-repair (HULL MK II). */
    int autoRepair() {

        if (game.upgrades.getNanoLevel() > 0) {
            return 2;
        }
        return (game.upgrades.getHullLevel() >= 2) ? 1 : 0;
    }

    /** How many ticks of an outage go by each tick: 1, 2 with AUTO-REPAIR, 4 with HULL MK II (and twice that in a remnant cloud). */
    double repairSpeed() {
        return new double[]{1, 2, 4}[autoRepair()] * game.nebulae.rebootFactor();
    }

    /** A repair kit or a repair pickup: every offline system restarts at once. Returns true if any was down. */
    boolean rebootAll() {

        boolean any = false;
        for (int part = 0; part < ShipParts.COUNT; part++) {
            if (offline[part] > 0) {
                offline[part] = 0;
                any = true;
            }
        }
        if (any) {
            game.sound.play(SoundManager.Sfx.REBOOT);
        }
        return any;
    }

    // ---------------------------------------------------------------
    // FOR THE REST OF THE GAME
    // ---------------------------------------------------------------

    boolean offline(int part) {
        return offline[part] > 0;
    }

    boolean anyOffline() {
        for (double t : offline) {
            if (t > 0) {
                return true;
            }
        }
        return false;
    }

    /** How far a system's restart has got: 0 just knocked out, up to 1 working again. */
    double rebootProgress(int part) {
        return (outage[part] <= 0) ? 1.0 : 1.0 - offline[part] / outage[part];
    }

    /** The seconds until a system is back, rounded up. */
    int secondsOffline(int part) {
        return (int) Math.ceil(offline[part] / repairSpeed() / GamePanel.TICKS_PER_SECOND);
    }

    /** The colour of the star that knocked a system out. */
    Color offlineColor(int part) {
        return offlineColor[part] == null ? UI.ORANGE : offlineColor[part];
    }
}
