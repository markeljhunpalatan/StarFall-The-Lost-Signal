package starlightrescue;

import java.util.Random;

/**
 * One Expedition: the search for her across worlds no one has charted. Each round the
 * radar finds three new planets (see Planet). You pick one, fight your way there (a
 * space battle, see flightMission), scan it from orbit, and decide whether to land.
 *
 * Her ship is somewhere out there: on one planet in one sector, chosen at random (the
 * 2nd to the 6th sector), and on a random one of its three worlds. The radar shows how
 * strong her signal looks on each, but stray echoes can fool it; every planet you land
 * on gives a clue that cleans up the readings (and with a clue, the radar can tell
 * when she is one sector away). Pick the wrong world in her sector and her signal
 * moves on, up to two sectors further out. Everything comes from one random seed, so
 * every expedition is different.
 *
 * Once in an expedition, in a sector before hers, one world sounds just like her: the Mimic
 * is down there, copying her signal and wearing her face (see Mimic). Beat it for a clue;
 * her real signal is still out there.
 *
 * The way gets harder too: later sectors have more dangers on the planets (see
 * Planet.Condition), and warships and asteroid fields on the way there.
 */
final class Expedition {

    static final int CHOICES = 3;

    private final Random random;
    final long seed;
    int herRound;                   // the sector her ship is in (it moves on if you miss her)
    boolean herMoved;               // her signal moved on as this sector began
    int round = 0;                  // sectors searched so far
    int clues = 0;                  // gathered on the planets: they make the radar more reliable
    int planetsLanded = 0;
    int monstersSlain = 0;
    boolean found = false;

    // The Mimic: the sector it waits in, and on which of its worlds (from its own numbers,
    // so the planets themselves come out the same as without it)
    final int fakeRound;
    private final int fakeIndex;
    boolean fakeUnmasked;           // you beat it: the radar says so next sector
    int unmaskedRound = -1;

    // Totals for the whole expedition (for the results)
    int aliensDestroyed = 0;        // in the space battles
    int creaturesKilled = 0;        // on the planets
    int creditsEarned = 0;

    Planet[] choices = new Planet[0];
    int selected = 0;
    Planet current;
    Planet lastVisited;             // the last world you reached (landed on or not): it hangs behind the radar and the flights

    // Allies hired for the next landing (see Buddy)
    boolean hireDrone = false;
    boolean hireBot = false;

    static final int DRONE_COST = 150;
    static final int BOT_COST = 250;

    // The Expedition's own ship: it starts fitted out for deep space (cannons, ammo,
    // engines, hull), at the usual prices. It keeps its own credits and upgrades, which
    // the upgrade station between sectors spends (see ExpeditionFlow.openSectorStation).
    static final int[] SHIP_LOADOUT = {2, 2, 2, 1};
    static final double SHIP_PRICES = 1.0;

    /** A new Expedition ship, as it first comes out of the hangar. */
    static Upgrades newShip() {
        return Upgrades.levelShip(SHIP_LOADOUT, SHIP_PRICES);
    }

    Expedition(long seed) {
        this.seed = seed;
        random = new Random(seed);
        herRound = 2 + random.nextInt(5);
        Random fake = new Random(seed * 31 + 11);
        fakeRound = 1 + fake.nextInt(herRound - 1);
        fakeIndex = fake.nextInt(CHOICES);
    }

    /** True when one of this sector's worlds is the Mimic's. */
    boolean fakeInRange() {
        return round == fakeRound && !herInRange() && !fakeUnmasked;
    }

    /** True when one of this sector's planets is hers. */
    boolean herInRange() {
        return round == herRound;
    }

    /** True when she is in the next sector, and a clue lets the radar tell. */
    boolean herNear() {
        return round == herRound - 1 && clues >= 1;
    }

    /** The radar sweeps a new sector: three new planets, and what her signal looks like on each. */
    void newRound() {

        round++;

        // She was in the last sector, and you went to another world: her signal moves on
        herMoved = false;
        if (round > herRound) {
            herRound = round + random.nextInt(3);
            herMoved = true;
        }
        boolean inRange = herInRange();
        int herIndex = inRange ? random.nextInt(CHOICES) : -1;

        boolean fake = fakeInRange();
        choices = new Planet[CHOICES];
        for (int i = 0; i < CHOICES; i++) {
            choices[i] = new Planet(random.nextLong(), round, i == herIndex, fake && i == fakeIndex);
        }

        for (Planet p : choices) {
            if (!inRange) {
                p.signal = (random.nextInt(herNear() ? 2 : 4) == 0) ? 1 : 0;    // too far away: at most a faint echo
            } else if (p.herShip) {
                p.signal = 3;
            } else {
                // A stray echo. With no clues it can look as strong as hers; clues clean it up
                int echo = random.nextInt(3);
                if (clues >= 2) {
                    p.signal = Math.min(1, echo);
                } else if (clues == 1) {
                    p.signal = Math.min(2, echo);
                } else {
                    p.signal = (random.nextInt(3) == 0) ? 3 : echo;
                }
            }
        }

        // The Mimic copies her signal: on the radar it looks as strong as hers
        for (Planet p : choices) {
            if (p.decoy) {
                p.signal = 3;
            }
        }

        selected = 0;
        current = null;
    }

    Planet selectedPlanet() {
        return choices.length == 0 ? null : choices[Math.max(0, Math.min(choices.length - 1, selected))];
    }

    /** What the radar operator says about this sector. */
    String radarHint() {

        if (!herInRange()) {
            if (fakeUnmasked && round == unmaskedRound + 1) {
                return "That shapeshifter was copying her. Her real signal is still out there - keep searching!";
            }
            if (fakeInRange()) {
                return "Her signal?! One of these worlds is calling... but it sounds strange.";
            }
            if (herMoved) {
                return "Her signal has moved on - it faded from the last sector. Keep searching!";
            }
            if (herNear()) {
                return "Her signal is getting stronger. She must be one sector away!";
            }
            return "Her signal is too faint out here. Land on worlds to find clues, or push on.";
        }
        if (herMoved) {
            return "Her signal moved on - and it's close again! One of these worlds is calling.";
        }
        int strong = 0;
        for (Planet p : choices) {
            if (p.signal == 3) {
                strong++;
            }
        }
        if (strong > 1) {
            return "Her signal is close! Echoes are confusing the radar: clues would help.";
        }
        return "Her signal is close! One of these worlds is calling.";
    }

    /** The space battle on the way to a planet: longer and fiercer every sector. */
    Mission flightMission(Planet p) {

        int r = round;
        SoundManager.Track[] music = {
            SoundManager.Track.DEEP_SPACE, SoundManager.Track.MOTHERSHIP,
            SoundManager.Track.WORMHOLE, SoundManager.Track.HARDCORE
        };
        int pick = random.nextInt(music.length);

        int target = 12 + r * 3 + p.danger * 2;
        int interval = Math.max(34, 92 - r * 8 - p.danger * 4);

        Mission m = new Mission("FLIGHT TO " + p.name.toUpperCase(), SpaceBackground.Scene.ALIEN_SPACE, Mission.Objective.KILLS, target, interval)
            .music(music[pick])
            .enemies(r >= 2 ? 0.0 : 0.25, r >= 3 ? 0.1 : 0.5)
            .moves(Math.max(0.0, 0.6 - 0.12 * r), Math.max(0.0, 0.75 - 0.12 * r), r >= 3 ? 0.4 : 2.0)
            .exploders(r >= 2 ? 0.3 : 2.0)
            .hazards(Math.max(220, 520 - r * 50), r >= 2 ? Math.max(500, 1300 - r * 120) : 0, 0.2)
            .speed(0.95 + 0.06 * r, 0.3 + 0.03 * r)
            .radio(0.0, "RADAR", "Course set for " + p.name + ". Contacts ahead!");

        // More kinds of invader join in every sector
        int kinds = Math.min(Enemy.INVADERS.length, 2 + 2 * r);
        for (int i = 0; i < kinds; i++) {
            m.invaders(i < kinds - 2 ? 0.0 : 0.4, Enemy.INVADERS[i]);
        }

        if (r >= 3) {
            m.fierce(1.0 + 0.1 * (r - 2), 1.0 + 0.15 * (r - 2));
        }

        // An asteroid field on the way: rocks come thick and fast
        if (p.asteroidField) {
            m.hazards(Math.max(70, 140 - r * 10), Math.max(420, 900 - r * 70), 0.0);
            m.radio(0.15, "RADAR", "Asteroid field ahead! Weave through it!");
        }

        // A warship guards the way there: it comes once the escorts are down
        if (p.interceptor) {
            String[] names = {"RAIDER", "INTERCEPTOR", "MARAUDER", "WARDEN", "REAVER"};
            int design = random.nextInt(5);
            m.boss(target, names[design] + " WARSHIP", 220 + r * 80 + p.danger * 30, design,
                   "RADAR", "A warship is guarding the way to " + p.name + "! Take it down!");
        }

        return m;
    }

    /** A clue found on a planet: the radar's readings get more reliable. */
    void addClue() {
        clues++;
    }
}
