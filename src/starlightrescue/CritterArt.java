package starlightrescue;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;

/**
 * Hand-drawn pixel art for the creatures that are not made from a seed (see Critter):
 * the Scuttler, the Saucer, the Gazer, the Weaver and the Splitter (and the halves a
 * Splitter breaks into). Each picture is a grid of letters, read as in MonsterArt
 * (k outline, d/b/l body, g/h the planet's hazard glow, e eye, w white, x/c/y a second
 * colour), and coloured from the planet it lives on: the body from the planet's
 * creature colour, the glow from its hazard. So a Scuttler on an ember world is red,
 * and on a frost world it is ice blue.
 *
 * Each kind has three poses: two to walk (or hover, or bounce) and one for its special
 * move (a Scuttler's claws raised to guard, a Saucer charging its beam, a Gazer's
 * stare, a Weaver rearing up to spit web).
 */
final class CritterArt {

    private CritterArt() { }

    private static final Map<String, BufferedImage[]> CACHE = new HashMap<>();

    /**
     * Its pictures on this planet: the two moving frames, the same two in white (for
     * the flash when it is hit), then its special pose and that pose in white.
     */
    static BufferedImage[] frames(Planet planet, Critter.Kind kind) {
        if (CACHE.size() > 80) {
            CACHE.clear();
        }
        return CACHE.computeIfAbsent(planet.seed + "/" + kind, k -> {
            String[][] art = grids(kind);
            Color body = bodyColour(planet, kind);
            Color glow = planet.hazard();
            Color second = secondColour(planet, kind);
            BufferedImage a = MonsterArt.paint(art[0], body, glow, second);
            BufferedImage b = MonsterArt.paint(art[1], body, glow, second);
            BufferedImage c = MonsterArt.paint(art[2], body, glow, second);
            return new BufferedImage[]{a, b, Critter.white(a), Critter.white(b), c, Critter.white(c)};
        });
    }

    /** Its body: the planet's creature colour, turned a little round the colour wheel for each kind. */
    static Color bodyColour(Planet planet, Critter.Kind kind) {
        switch (kind) {
            case SCUTTLER:  return planet.creature();
            case SAUCER:    return Biome.turn(planet.creature(), -0.08);
            case GAZER:     return UI.mix(Biome.turn(planet.creature(), 0.08), Color.BLACK, 0.15);
            case WEAVER:    return UI.mix(Biome.turn(planet.creature(), -0.14), Color.BLACK, 0.25);
            default:        return UI.mix(Biome.turn(planet.creature(), 0.12), Color.WHITE, 0.1);  // the Splitter and its halves
        }
    }

    /** Its second colour: a Saucer's glass dome (the planet's hazard, tinted by its sky), a Weaver's silk. */
    static Color secondColour(Planet planet, Critter.Kind kind) {
        if (kind == Critter.Kind.WEAVER) {
            return silk(planet);
        }
        return UI.mix(planet.hazard(), planet.skyTop(), 0.4);
    }

    /** A Weaver's web: pale silk with a tint of the planet's creatures. */
    static Color silk(Planet planet) {
        return UI.mix(planet.creature(), new Color(246, 246, 238), 0.7);
    }

    private static String[][] grids(Critter.Kind kind) {
        switch (kind) {
            case SCUTTLER:  return new String[][]{SCUTTLER_A, SCUTTLER_B, SCUTTLER_GUARD};
            case SAUCER:    return new String[][]{SAUCER_A, SAUCER_B, SAUCER_CHARGE};
            case GAZER:     return new String[][]{GAZER_A, GAZER_B, GAZER_STARE};
            case WEAVER:    return new String[][]{WEAVER_A, WEAVER_B, WEAVER_REAR};
            case SPLITTER:  return new String[][]{SPLITTER_A, SPLITTER_B, SPLITTER_A};
            default:        return new String[][]{SPLITLING_A, SPLITLING_B, SPLITLING_A};
        }
    }

    // ---------------------------------------------------------------
    // THE SCUTTLER: a crab with eyes on stalks and two big claws
    // ---------------------------------------------------------------

    static final String[] SCUTTLER_A = {
        ".kk..k.k..kk.",
        "kwbk.h.h.kbwk",
        "kbbk.k.k.kbbk",
        ".kbbkkkkkbbk.",
        "..kblllllbk..",
        ".kbbgbbbgbbk.",
        ".kdbbbbbbbdk.",
        "..kdddddddk..",
        ".kk.k...k.kk.",
        "k...k...k...k",
    };

    static final String[] SCUTTLER_B = {
        ".kk..k.k..kk.",
        "kwbk.h.h.kbwk",
        "kbbk.k.k.kbbk",
        ".kbbkkkkkbbk.",
        "..kblllllbk..",
        ".kbbgbbbgbbk.",
        ".kdbbbbbbbdk.",
        "..kdddddddk..",
        "..kk.k.k.kk..",
        ".k...k.k...k.",
    };

    // Guarding: both claws raised together in front of its face (shots from the front bounce off)
    static final String[] SCUTTLER_GUARD = {
        "..kkk...kkk..",
        ".kwwbk.kbwwk.",
        ".kbbbkkkbbbk.",
        "..kkbkhkbkk..",
        "..kblllllbk..",
        ".kbbhbbbhbbk.",
        ".kdbbbbbbbdk.",
        "..kdddddddk..",
        ".kk.k...k.kk.",
        "k...k...k...k",
    };

    // ---------------------------------------------------------------
    // THE SAUCER: a living saucer, one eye under a glass dome, lights round its rim
    // ---------------------------------------------------------------

    static final String[] SAUCER_A = {
        ".....kkkkk.....",
        "....kyyccck....",
        "...kyceeecck...",
        "..kcccegeccck..",
        ".kkkkkkkkkkkkk.",
        "klllllllllllllk",
        "kbgbbhbbbhbbgbk",
        ".kdddddddddddk.",
        "...kkdddddkk...",
        "....k.kgk.k....",
        "...k..k.k..k...",
    };

    static final String[] SAUCER_B = {
        ".....kkkkk.....",
        "....kyyccck....",
        "...kyceeecck...",
        "..kcccegeccck..",
        ".kkkkkkkkkkkkk.",
        "klllllllllllllk",
        "kbhbbgbbbgbbhbk",
        ".kdddddddddddk.",
        "...kkdddddkk...",
        "....k.khk.k....",
        "....k.k.k.k....",
    };

    // Charging its beam: every light on, its eye and its belly blazing
    static final String[] SAUCER_CHARGE = {
        ".....kkkkk.....",
        "....kyyyyck....",
        "...kyyeeeyck...",
        "..kccceheccck..",
        ".kkkkkkkkkkkkk.",
        "klllllllllllllk",
        "kbhbbhbbbhbbhbk",
        ".kdddddddddddk.",
        "...kkgggggkk...",
        "....kghhhgk....",
        "......hhh......",
    };

    // ---------------------------------------------------------------
    // THE GAZER: one great eye on two legs, with glowing feelers
    // ---------------------------------------------------------------

    static final String[] GAZER_A = {
        "..h.....h..",
        "..k.....k..",
        "...kkkkk...",
        "..kllllbk..",
        ".kbdeeedbk.",
        ".kdeeeeedk.",
        ".kdegkgedk.",
        ".kdeeeeedk.",
        ".kbdeeedbk.",
        "..kdddddk..",
        "...kd.dk...",
        "..kk...kk..",
    };

    static final String[] GAZER_B = {
        "..g.....g..",
        "..k.....k..",
        "...kkkkk...",
        "..kllllbk..",
        ".kbdeeedbk.",
        ".kdeeeeedk.",
        ".kdegkgedk.",
        ".kdeeeeedk.",
        ".kbdeeedbk.",
        "..kdddddk..",
        "..kd...dk..",
        ".kk.....kk.",
    };

    // Staring you down: its iris blazes in the planet's hazard colour
    static final String[] GAZER_STARE = {
        "..h.....h..",
        "..k.....k..",
        "...kkkkk...",
        "..kllllbk..",
        ".kbdeeedbk.",
        ".kdehhhedk.",
        ".kdehkhedk.",
        ".kdehhhedk.",
        ".kbdeeedbk.",
        "..kdddddk..",
        "...kd.dk...",
        "..kk...kk..",
    };

    // ---------------------------------------------------------------
    // THE WEAVER: a spider with a row of glowing eyes and fangs
    // ---------------------------------------------------------------

    static final String[] WEAVER_A = {
        ".....kkkkk.....",
        ".kk.kbllbbk.kk.",
        "d..dkbbbbbkd..d",
        "d.ddkhhbhhkdd.d",
        "d.d.kbbgbbk.d.d",
        ".d.dkdbbbdkd.d.",
        ".d.d.kdddk.d.d.",
        "k..k..kwk..k..k",
    };

    static final String[] WEAVER_B = {
        ".....kkkkk.....",
        ".kk.kbllbbk.kk.",
        "d..dkbbbbbkd..d",
        "d.ddkhhbhhkdd.d",
        "d.d.kbbgbbk.d.d",
        "d..dkdbbbdkd..d",
        "d..d.kdddk.d..d",
        ".k..k.kwk.k..k.",
    };

    // Rearing up to spit: legs braced, a glob of web glowing at its fangs
    static final String[] WEAVER_REAR = {
        ".kk..kkkkk..kk.",
        "k..kkbllbbkk..k",
        "d..dkbbbbbkd..d",
        "d.ddkhhhhhkdd.d",
        "d.d.kbbgbbk.d.d",
        "d.d.kdbbbdk.d.d",
        "d.d.kdcccdk.d.d",
        "k..k.kcyck.k..k",
    };

    // ---------------------------------------------------------------
    // THE SPLITTER: a bouncing blob with a glowing seam where it will split in two
    // ---------------------------------------------------------------

    static final String[] SPLITTER_A = {
        "...........",
        "...kkkkk...",
        "..kllglbk..",
        ".kbebgbebk.",
        "kbbkbgbkbbk",
        "kbbbbgbbbbk",
        "kdbkwgwkbdk",
        ".kddbgbddk.",
        "..kkkkkkk..",
    };

    // In the air it stretches tall
    static final String[] SPLITTER_B = {
        "....kkk....",
        "...klglk...",
        "..kllgllk..",
        "..kebgbek..",
        "..kkbgbkk..",
        "..kbbgbbk..",
        "..kbkgkbk..",
        "..kddgddk..",
        "...kkkkk...",
    };

    // One of the two halves a Splitter breaks into: small, quick, and it does not split again
    static final String[] SPLITLING_A = {
        ".......",
        "..kkk..",
        ".klglk.",
        "kbegebk",
        "kbbgbbk",
        "kddgddk",
        ".kkkkk.",
    };

    static final String[] SPLITLING_B = {
        "..kkk..",
        ".klglk.",
        ".kegek.",
        ".kbgbk.",
        ".kbgbk.",
        ".kdgdk.",
        "..kkk..",
    };
}
