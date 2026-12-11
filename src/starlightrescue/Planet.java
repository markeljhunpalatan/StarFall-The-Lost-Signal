package starlightrescue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * One world the Expedition's radar has found. Everything about it comes from its
 * own random seed: its name, biome and colours, how dangerous it is, which kinds of
 * creature live there, and the giant monster that guards it. So no two planets are
 * the same, and no two expeditions either.
 *
 * Only the orbit scan (see Expedition) tells for sure whether her ship is down there;
 * before that, the radar only shows how strong her signal seems (see signal).
 */
final class Planet {

    private static final String[] START = {"Vex", "Kor", "Ara", "Thal", "Nyx", "Zan", "Or", "Ul", "Qua", "Myr",
                                           "Sel", "Dra", "Ith", "Rho", "Cal", "Tes", "Yr", "Bel", "Oph", "Kae"};
    private static final String[] MIDDLE = {"a", "e", "o", "i", "u", "ae", "io", ""};
    private static final String[] END = {"ra", "nis", "lon", "thos", "dar", "mia", "vel", "rix", "xis", "tis",
                                         "ron", "nae", "dor", "mos"};
    private static final String[] SUFFIX = {"", " Prime", " IV", " VII", " b", " Minor", " II", " IX"};
    private static final String[] MONSTER_ADJECTIVE = {"Great", "Ancient", "Hungry", "Howling", "Iron", "Restless",
                                                       "Sleepless", "Elder", "Savage", "Hollow"};
    private static final String[] MONSTER_NOUN = {"Maw", "Behemoth", "Horror", "Titan", "Beast", "Matriarch",
                                                  "Tyrant", "Colossus", "Devourer", "Warden"};

    /** Dangers on a planet's surface besides its creatures. The orbit scan shows them before you land. */
    enum Condition {
        METEORS     ("Meteor showers",  "Rocks fall from the sky: watch for their shadows", UI.Icon.ROCK),
        NIGHT       ("Endless night",   "Only your suit's lamp lights the way",             UI.Icon.PLANET),
        STORM       ("Storms",          "Strong winds push you about",                       UI.Icon.BOLT),
        LOW_GRAVITY ("Low gravity",     "You jump higher and fall slower",                   UI.Icon.ENGINE),
        ELITES      ("Elite creatures", "Some creatures glow, hit harder and are twice as tough", UI.Icon.STAR),
        NESTS       ("Creature nests",  "Nests hatch swarmers until you destroy them",       UI.Icon.SKULL);

        final String title;
        final String about;
        final UI.Icon icon;

        Condition(String title, String about, UI.Icon icon) {
            this.title = title;
            this.about = about;
            this.icon = icon;
        }
    }

    final long seed;
    final String name;
    final Biome biome;
    final double hueShift;          // how far this planet's colours are turned from the biome's
    final int danger;               // 1 (calm) - 5 (deadly)
    final boolean herShip;          // her ship is down there
    final boolean decoy;            // the Mimic waits down there, wearing her face (see Mimic)
    int signal;                     // how strong her signal looks on the radar: 0 none, 1 faint, 2 clear, 3 strong
    final List<Critter.Kind> roster;
    final long monsterSeed;
    final PlanetBoss.Type monsterType;  // what kind of giant guards it
    final String monsterName;
    final List<Condition> conditions;   // 0 - 3 dangers on the surface: more in later sectors
    final boolean interceptor;          // a warship waits on the way there
    final boolean asteroidField;        // the way there crosses an asteroid field
    final boolean rings;
    final int moons;
    final double radarAngle;        // where its blip sits on the radar
    final double radarDistance;     // 0.3 - 0.9 of the radar's radius

    private final Map<Integer, BufferedImage> portraits = new HashMap<>();

    Planet(long seed, int round, boolean herShip) {
        this(seed, round, herShip, false);
    }

    /** A planet; decoy means the Mimic is down there, copying her signal (once in an expedition). */
    Planet(long seed, int round, boolean herShip, boolean decoy) {

        this.seed = seed;
        this.herShip = herShip;
        this.decoy = decoy && !herShip;
        Random r = new Random(seed);

        name = START[r.nextInt(START.length)] + MIDDLE[r.nextInt(MIDDLE.length)]
             + END[r.nextInt(END.length)] + SUFFIX[r.nextInt(SUFFIX.length)];
        biome = Biome.values()[r.nextInt(Biome.values().length)];
        hueShift = (r.nextDouble() - 0.5) * 0.12;
        danger = Math.max(1, Math.min(5, 1 + round / 2 + r.nextInt(2)));

        // Three to five kinds of creature (more far out): always something that comes at you
        // on the ground, and something that shoots or strikes from a distance
        List<Critter.Kind> kinds = new ArrayList<>();
        for (Critter.Kind k : Critter.Kind.values()) {
            if (k.wild()) {
                kinds.add(k);
            }
        }
        Collections.shuffle(kinds, r);
        Critter.Kind[] walkers = {Critter.Kind.CRAWLER, Critter.Kind.HOPPER, Critter.Kind.SCUTTLER, Critter.Kind.SPLITTER};
        Critter.Kind[] shooters = {Critter.Kind.SPITTER, Critter.Kind.FLYER, Critter.Kind.GAZER, Critter.Kind.SAUCER,
                                   Critter.Kind.WEAVER};
        List<Critter.Kind> pick = new ArrayList<>();
        pick.add(walkers[r.nextInt(walkers.length)]);
        pick.add(shooters[r.nextInt(shooters.length)]);
        int size = 3 + r.nextInt(2) + (round >= 4 ? 1 : 0);
        for (Critter.Kind k : kinds) {
            if (pick.size() >= size) {
                break;
            }
            if (!pick.contains(k)) {
                pick.add(k);
            }
        }
        roster = Collections.unmodifiableList(pick);

        monsterSeed = r.nextLong();

        // Its guardian: a behemoth (a different beast on every world) or one of the seven other kinds
        PlanetBoss.Type[] others = {PlanetBoss.Type.BROOD_MOTHER, PlanetBoss.Type.STORM_RAY, PlanetBoss.Type.SAND_WYRM,
                                    PlanetBoss.Type.CRYSTAL_COLOSSUS, PlanetBoss.Type.SHADE_STALKER,
                                    PlanetBoss.Type.COIL_SERPENT, PlanetBoss.Type.BONE_DRAKE};
        PlanetBoss.Type kind = (r.nextInt(100) < 25) ? PlanetBoss.Type.BEHEMOTH : others[r.nextInt(others.length)];
        String adjective = MONSTER_ADJECTIVE[r.nextInt(MONSTER_ADJECTIVE.length)];
        String noun = MONSTER_NOUN[r.nextInt(MONSTER_NOUN.length)];
        monsterType = this.decoy ? PlanetBoss.Type.MIMIC : kind;         // (the same numbers are drawn either way)
        monsterName = this.decoy ? Mimic.NAME : "The " + adjective + " " + (kind == PlanetBoss.Type.BEHEMOTH ? noun : kind.title);

        // Dangers on the surface: none or one early on, up to three far out
        List<Condition> pool = new ArrayList<>(java.util.Arrays.asList(Condition.values()));
        Collections.shuffle(pool, r);
        int count = Math.min(3, (round + r.nextInt(3)) / 2);
        conditions = Collections.unmodifiableList(new ArrayList<>(pool.subList(0, count)));
        interceptor = round >= 2 && r.nextDouble() < Math.min(0.7, 0.1 + 0.12 * round);
        asteroidField = r.nextDouble() < Math.min(0.5, 0.12 + 0.08 * round);
        rings = r.nextInt(3) == 0;
        moons = r.nextInt(3);
        radarAngle = r.nextDouble() * Math.PI * 2;
        radarDistance = 0.35 + r.nextDouble() * 0.5;
    }

    // ---------- Its colours ----------

    Color skyTop()     { return Biome.turn(biome.skyTop, hueShift); }
    Color skyBottom()  { return Biome.turn(biome.skyBottom, hueShift); }
    Color farHills()   { return Biome.turn(biome.farHills, hueShift); }
    Color nearHills()  { return Biome.turn(biome.nearHills, hueShift); }
    Color ground()     { return Biome.turn(biome.ground, hueShift); }
    Color surface()    { return Biome.turn(biome.surface, hueShift); }
    Color hazard()     { return Biome.turn(biome.hazard, hueShift); }
    Color creature()   { return Biome.turn(biome.creature, hueShift); }

    boolean has(Condition c) {
        return conditions.contains(c);
    }

    /** How many credits landing here is worth (more on more dangerous worlds). */
    int salvage() {
        return 80 + danger * 45;
    }

    // ---------- Its picture ----------

    /**
     * Draws the planet as a lit pixel-art globe centred on (cx, cy), radius r, with its
     * ring (if it has one) and moons. Each size is painted once, then kept.
     */
    void drawPortrait(Graphics2D g, int cx, int cy, int r, int tick) {
        drawPortrait(g, cx, cy, r, tick, false);
    }

    /** The same, turning slowly on its axis as the ticks go by (behind the flights). */
    void drawTurning(Graphics2D g, int cx, int cy, int r, int tick) {
        drawPortrait(g, cx, cy, r, tick, true);
    }

    private void drawPortrait(Graphics2D g, int cx, int cy, int r, int tick, boolean turning) {

        if (rings) {
            drawRing(g, cx, cy, r, true);
        }

        if (portraits.size() > 24) {
            portraits.clear();                  // (a planet drawn at many sizes, as it flies past)
        }
        BufferedImage disc = turning ? turningDisc(r, tick) : portraits.computeIfAbsent(r, size -> paintDisc(size, 0));
        Graphics2D d = (Graphics2D) g.create();
        d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        d.drawImage(disc, cx - r, cy - r, r * 2, r * 2, null);
        d.dispose();

        if (rings) {
            drawRing(g, cx, cy, r, false);
        }

        for (int m = 0; m < moons; m++) {
            double a = tick * (0.01 + m * 0.006) + m * 2.4 + seed % 7;
            int mx = cx + (int) Math.round(Math.cos(a) * r * (1.45 + m * 0.3));
            int my = cy + (int) Math.round(Math.sin(a) * r * 0.35);
            boolean behind = Math.sin(a) < 0;
            if (behind && Math.abs(mx - cx) < r) {
                continue;
            }
            int size = Math.max(4, r / 7) / 2 * 2;
            g.setColor(farHills().darker());
            g.fillRect(mx - size / 2, my - size / 2, size, size);
            g.setColor(surface());
            g.fillRect(mx - size / 2, my - size / 2, size / 2, size / 2);
        }
    }

    /** A flat ring round the planet, in pixel rows: the back half before the globe, the front half after. */
    private void drawRing(Graphics2D g, int cx, int cy, int r, boolean back) {

        Color ring = Biome.turn(biome.surface, hueShift + 0.08);
        int px = Math.max(2, r / 24 * 2);
        double rx = r * 1.7;
        double ry = r * 0.42;
        for (double a = 0; a < Math.PI * 2; a += 0.02) {
            boolean isBack = Math.sin(a) < 0;
            if (isBack != back) {
                continue;
            }
            for (double s = 0.86; s <= 1.0; s += 0.07) {
                int x = cx + (int) Math.round(Math.cos(a) * rx * s);
                int y = cy + (int) Math.round(Math.sin(a) * ry * s);
                g.setColor(UI.alpha(ring, isBack ? 130 : 220));
                g.fillRect(x / px * px, y / px * px, px, px);
            }
        }
    }

    /** The globe at low resolution (2 x 2 pixels each), coloured by its biome and lit from the upper left. */
    // The turning picture (see drawTurning): its size, and how far round it shows
    private BufferedImage turned;
    private int turnedSize = -1;
    private int turnedStep = -1;

    /**
     * The globe turned as far as it has got by this tick. It turns in steps of one of its
     * pixels at the middle, so it is only painted again when it has moved that far.
     */
    private BufferedImage turningDisc(int r, int tick) {

        double step = 2.0 / Math.max(8, r);
        int steps = (int) (tick * (2 * Math.PI / SpaceBackground.TURN_TICKS) / step);   // (its surface never repeats, so no seam)
        if (turned == null || r != turnedSize || steps != turnedStep) {
            turned = paintDisc(r, steps * step);
            turnedSize = r;
            turnedStep = steps;
        }
        return turned;
    }

    /** Paints the globe, turned by spin (in radians: its surface moves left to right as it grows). */
    private BufferedImage paintDisc(int r, double spin) {

        int n = Math.max(8, r);                 // the low-resolution picture is r pixels across (r = half of 2r)
        BufferedImage img = new BufferedImage(n, n, BufferedImage.TYPE_INT_ARGB);
        double c = (n - 1) / 2.0;
        double rad = n / 2.0;
        Color[] tones = {ground(), farHills(), surface(), nearHills()};
        Color sea = hazard();

        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                double dx = (x - c) / rad;
                double dy = (y - c) / rad;
                double d2 = dx * dx + dy * dy;
                if (d2 > 1.0) {
                    continue;
                }
                double dz = Math.sqrt(1 - d2);

                // Surface: banded for dunes and storms, patchy for the others
                double u = Math.atan2(dx, dz) + 3.0 - spin;
                double v = dy;
                double pattern = (biome == Biome.DUNE || biome == Biome.EMBER)
                    ? noise(v * 6 + noise(u * 2, v * 2) * 0.8, u * 0.7)
                    : noise(u * 2.6, v * 2.6);
                Color base = tones[Math.min(tones.length - 1, (int) (pattern * tones.length))];
                if (pattern < 0.16 && biome != Biome.DUNE) {
                    base = sea;                 // pools of its hazard
                }

                // Light from the upper left, with a soft dark side
                double light = Math.max(0, -0.55 * dx - 0.5 * dy + 0.65 * dz);
                double shade = 0.35 + 0.75 * light;
                if (d2 > 0.86) {
                    shade *= 0.85;              // the rim
                }
                img.setRGB(x, y, shadeOf(base, shade).getRGB());
            }
        }
        return img;
    }

    private static Color shadeOf(Color c, double k) {
        return new Color(clamp((int) (c.getRed() * k)), clamp((int) (c.getGreen() * k)), clamp((int) (c.getBlue() * k)));
    }

    private static int clamp(int v) {
        return Math.max(0, Math.min(255, v));
    }

    /** Smooth value noise (0 - 1) from this planet's seed. */
    private double noise(double x, double y) {

        int x0 = (int) Math.floor(x);
        int y0 = (int) Math.floor(y);
        double fx = x - x0;
        double fy = y - y0;
        fx = fx * fx * (3 - 2 * fx);
        fy = fy * fy * (3 - 2 * fy);
        double a = hash(x0, y0);
        double b = hash(x0 + 1, y0);
        double cc = hash(x0, y0 + 1);
        double d = hash(x0 + 1, y0 + 1);
        return (a + (b - a) * fx) + ((cc + (d - cc) * fx) - (a + (b - a) * fx)) * fy;
    }

    private double hash(int x, int y) {
        long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (y * 0xC2B2AE3D27D4EB4FL);
        h ^= (h >>> 31);
        h *= 0xBF58476D1CE4E5B9L;
        h ^= (h >>> 29);
        return (h >>> 11) / (double) (1L << 53);
    }
}
