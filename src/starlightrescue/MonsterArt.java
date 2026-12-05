package starlightrescue;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;

/**
 * Hand-drawn pixel art for the planet guardians that are not behemoths (see
 * PlanetBoss), and for the nests, eggs and shadow copies they make. (The Bone Drake
 * is drawn from shapes instead, see BoneDrake.) Each picture is a
 * grid of letters, coloured from the planet it lives on, so the same monster looks
 * different on every world:
 *
 *   k outline   d dark body   b body   l light body
 *   g glow (the planet's hazard colour)   h hot glow (lighter)
 *   e eye   r pupil   w white (teeth, claws)
 *   x dark crystal   c crystal   y bright crystal
 *
 * Every picture faces right; the game flips it to face left.
 */
final class MonsterArt {

    private MonsterArt() { }

    private static final Map<String, BufferedImage[]> CACHE = new HashMap<>();

    /** Paints a grid in the given body and glow colours (crystals take the glow colour too). */
    static BufferedImage paint(String[] rows, Color body, Color glow) {
        return paint(rows, body, glow, glow);
    }

    static BufferedImage paint(String[] rows, Color body, Color glow, Color crystal) {

        int width = 0;
        for (String row : rows) {
            width = Math.max(width, row.length());
        }
        BufferedImage img = new BufferedImage(width, rows.length, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < rows.length; y++) {
            for (int x = 0; x < rows[y].length(); x++) {
                Color c = colour(rows[y].charAt(x), body, glow, crystal);
                if (c != null) {
                    img.setRGB(x, y, c.getRGB());
                }
            }
        }
        return img;
    }

    private static Color colour(char ch, Color body, Color glow, Color crystal) {
        switch (ch) {
            case 'k': return UI.mix(body, new Color(8, 6, 16), 0.82);
            case 'd': return UI.mix(body, Color.BLACK, 0.38);
            case 'b': return body;
            case 'l': return UI.mix(body, Color.WHITE, 0.35);
            case 'g': return glow;
            case 'h': return UI.mix(glow, Color.WHITE, 0.55);
            case 'e': return new Color(255, 248, 220);
            case 'r': return new Color(230, 40, 60);
            case 'w': return new Color(236, 232, 222);
            case 'x': return UI.mix(crystal, Color.BLACK, 0.45);
            case 'c': return crystal;
            case 'y': return UI.mix(crystal, Color.WHITE, 0.6);
            default:  return null;
        }
    }

    /** Two frames (and the same two in white, for the flash when hit), kept per planet. */
    static BufferedImage[] frames(String key, String[] a, String[] b, Color body, Color glow, Color crystal) {
        if (CACHE.size() > 60) {
            CACHE.clear();
        }
        return CACHE.computeIfAbsent(key, k -> {
            BufferedImage one = paint(a, body, glow, crystal);
            BufferedImage two = paint(b, body, glow, crystal);
            return new BufferedImage[]{one, two, Critter.white(one), Critter.white(two)};
        });
    }

    // ---------------------------------------------------------------
    // THE BROOD MOTHER: a huge egg sac, and a small fierce head with mandibles
    // ---------------------------------------------------------------

    static final String[] BROOD_A = {
        "....kkkkkkk.............",
        "..kklbbbbbbkk...........",
        ".klbbgbbbbgbbk..........",
        "klbbbbbgbbbbbbk.........",
        "kbbgbbbbbbbgbbk..kkkkk..",
        "kbbbbbgbbbbbbbkkkbblbbk.",
        "kbgbbbbbbbgbbbkbbbbbbbbk",
        "kdbbbbgbbbbbbkbbbbbbbebk",
        "kddbbbbbbbbbdkbbbbbbbrbk",
        ".kddbbbgbbddkbdbbbbbbbkk",
        "..kkddddddkkddddbbbbwkw.",
        "...kkkkkkkk.kkdddddkkk..",
        "...kdk.kdk..kdk.kdk.....",
        "..kd..kd...kd..kd.......",
        ".kk..kk...kk..kk........",
    };

    static final String[] BROOD_B = {
        "....kkkkkkk.............",
        "..kklbbbbbbkk...........",
        ".klbbhbbbbhbbk..........",
        "klbbbbbhbbbbbbk.........",
        "kbbhbbbbbbbhbbk..kkkkk..",
        "kbbbbbhbbbbbbbkkkbblbbk.",
        "kbhbbbbbbbhbbbkbbbbbbbbk",
        "kdbbbbhbbbbbbkbbbbbbbebk",
        "kddbbbbbbbbbdkbbbbbbbrbk",
        ".kddbbbhbbddkbdbbbbbbbkk",
        "..kkddddddkkddddbbbbkwk.",
        "...kkkkkkkk.kkdddddkkk..",
        "...kdk.kdk..kdk.kdk.....",
        "...dk..dk...dk..dk......",
        "...kk..kk...kk..kk......",
    };

    // ---------------------------------------------------------------
    // THE STORM RAY: a great flying ray, glowing lines along its wings
    // ---------------------------------------------------------------

    static final String[] RAY_A = {
        "...........kk.................",
        "..........kbbk................",
        ".........kbbbbk...............",
        "........kbbgbbbk..............",
        ".......kbbbbgbbbkk............",
        "....kkkbbbbbbgbbbbkk.....kk...",
        "kkkkddbbbbbbbbbgbbbbkkkkkbbk..",
        "..kkdddbbbbbbbbbbbbbbbbbbbebk.",
        "kkkkddbbbbbbbbbgbbbbkkkkkbbk..",
        "....kkkdbbbbbbgbbbbkk.....kk..",
        ".......kddbbbgbbbkk...........",
        "........kddbgbbbk.............",
        ".........kdddddk..............",
        "..........kddk................",
        "...........kk.................",
    };

    static final String[] RAY_B = {
        "..............................",
        "..............................",
        "..............................",
        "..........kkkk................",
        "........kkbbgbkk..............",
        "....kkkkbbbbbgbbbkk.......kk..",
        "kkkkddbbbbbbbbbgbbbbkkkkkkbbk.",
        "..kkdddbbbbbbbbbbbbbbbbbbbbebk",
        "kkkkddbbbbbbbbbgbbbbkkkkkkbbk.",
        "....kkkkdbbbbbgbbbkk......kk..",
        "........kkddbgbdkk............",
        "..........kkkkk...............",
        "..............................",
        "..............................",
        "..............................",
    };

    // ---------------------------------------------------------------
    // THE SAND WYRM: a horned head with jaws, and armoured body segments
    // ---------------------------------------------------------------

    static final String[] WYRM_HEAD_A = {
        ".kk.........",
        "kwbkkkkk....",
        ".kbbbbbbkk..",
        "kbbbllbbbbk.",
        "kbbbbbbberkk",
        "kdbbbbbbbbkw",
        "kdbbbbbbkkw.",
        "kddbbbbbbbkw",
        "kdddbbbbbbkk",
        ".kkddddddkk.",
        "...kkkkkk...",
    };

    static final String[] WYRM_HEAD_B = {
        ".kk.........",
        "kwbkkkkk....",
        ".kbbbbbbkk..",
        "kbbbllbbbbk.",
        "kbbbbbbberkk",
        "kdbbbbbbbbkw",
        "kdbbbbbbbbkk",
        "kddbbbbbbbkw",
        "kdddbbbbbbkk",
        ".kkddddddkk.",
        "...kkkkkk...",
    };

    static final String[] WYRM_SEGMENT = {
        "..kkkkk..",
        ".kbblbbk.",
        "kbbbbbbbk",
        "kdbgbgbdk",
        "kdbbbbbdk",
        "kddbgbddk",
        ".kdddddk.",
        "..kkkkk..",
    };

    // ---------------------------------------------------------------
    // THE CRYSTAL COLOSSUS: a stone giant with crystals growing from it
    // ---------------------------------------------------------------

    static final String[] COLOSSUS_A = {
        ".....y......y.....",
        "....ycx....ycx....",
        "...kccxkkkkxcck...",
        "..kbbbbbbbbbbbbk..",
        ".kbblbbbbbbbbbbbk.",
        ".kbbbbhhbbbhhbbbk.",
        "kcbbbbbbbbbbbbbbck",
        "kccbbdbbbbbbdbbcck",
        "kycbbbdddddddbbcyk",
        "kcxkbbbbccbbbbkxck",
        ".kk.kbbbcybbbk.kk.",
        "kbbkkbbbcxbbbkkbbk",
        "kbbkkbbbbbbbbkkbbk",
        ".kk..kdddddddk.kk.",
        ".....kbbk.kbbk....",
        ".....kbbk.kbbk....",
        ".....kddk.kddk....",
        "....kkkkk.kkkkk...",
    };

    static final String[] COLOSSUS_B = {
        ".....y......y.....",
        "....ycx....ycx....",
        "...kccxkkkkxcck...",
        "..kbbbbbbbbbbbbk..",
        ".kbblbbbbbbbbbbbk.",
        ".kbbbbhhbbbhhbbbk.",
        "kcbbbbbbbbbbbbbbck",
        "kccbbdbbbbbbdbbcck",
        "kycbbbdddddddbbcyk",
        "kcxkbbbbccbbbbkxck",
        ".kk.kbbbcybbbk.kk.",
        "kbbkkbbbcxbbbkkbbk",
        "kbbkkbbbbbbbbkkbbk",
        ".kk..kdddddddk.kk.",
        "....kbbk...kbbk...",
        "....kbbk...kbbk...",
        "....kddk...kddk...",
        "...kkkkk...kkkkk..",
    };

    // ---------------------------------------------------------------
    // THE SHADE STALKER: a lean shadow beast with burning eyes
    // ---------------------------------------------------------------

    static final String[] SHADE_A = {
        "...................kk.",
        "..................kbk.",
        "gg..............kkbbkk",
        ".gk..kkkkkkkkkkkbbbbhk",
        "..kkkbbbbbbbbbbbbbbbbk",
        "...kbbbbbbbbbbbbbbbwkk",
        "...kbbdbbbbbbbbdbbbk..",
        "..kbbk.kdbbbbbdk.kbbk.",
        ".kbk...kbk...kbk..kbk.",
        "kbk....kk.....kk...kbk",
        "kk..................kk",
    };

    static final String[] SHADE_B = {
        "...................kk.",
        "..................kbk.",
        ".g..............kkbbkk",
        "gg...kkkkkkkkkkkbbbbhk",
        ".gkkkbbbbbbbbbbbbbbbbk",
        "...kbbbbbbbbbbbbbbbwkk",
        "...kbbdbbbbbbbbdbbbk..",
        "....kbbk.kbbbk.kbbk...",
        "....kbk..kbk...kbk....",
        "...kbk....kbk.kbk.....",
        "...kk......kk.kk......",
    };

    // ---------------------------------------------------------------
    // THE COIL SERPENT: finned body segments, and a long-snouted head with a crest of spines
    // ---------------------------------------------------------------

    static final String[] SERPENT_SEGMENT = {
        "....cy....",
        "...kcck...",
        "..kbllbk..",
        ".kbllbbbk.",
        "kbblbbbbdk",
        "kbbbbbbbdk",
        "kdbbbbbddk",
        ".kdlllldk.",
        "..kddddk..",
        "...kkkk...",
    };

    static final String[] SERPENT_SEGMENT_PLAIN = {
        "..........",
        "...kkkk...",
        "..kbllbk..",
        ".kbllbbbk.",
        "kbblbbbbdk",
        "kbbbbbbbdk",
        "kdbbbbbddk",
        ".kdlllldk.",
        "..kddddk..",
        "...kkkk...",
    };

    static final String[] SERPENT_HEAD_SHUT = {
        "yc..c............",
        ".ccyc.c..........",
        "..kcckckkkk......",
        "..kbbbbllllkkk...",
        ".kbbbbbbblllllkk.",
        ".kbbbhhkbbbbbbbbk",
        ".kbbbbbbbbbbbbbbk",
        ".kdbbbbbbbbbbbkkk",
        ".kddbbbwkwkwkwk..",
        "..kddlllllllllk..",
        "...kdddddddddk...",
        "....kkkkkkkkk....",
        ".................",
        ".................",
    };

    static final String[] SERPENT_HEAD_OPEN = {
        "yc..c............",
        ".ccyc.c..........",
        "..kcckckkkk......",
        "..kbbbbllllkkk...",
        ".kbbbbbbblllllkk.",
        ".kbbbhhkbbbbbbbbk",
        ".kbbbbbbbbbbbbbbk",
        ".kdbbbbbbbbbbbkkk",
        ".kddbbbwkwkwkwk..",
        ".kddkgggggg......",
        "..kdkgghhgg......",
        "..kddlwkwkwk.....",
        "...kddllllllk....",
        "....kkkkkkkk.....",
    };

    /** The Shade Stalker's colours on a planet: a shadow tinted by the world's creatures. */
    static Color shadeBody(Planet planet) {
        return UI.mix(planet.creature(), new Color(24, 14, 46), 0.72);
    }

    /** A shadow copy of the Shade Stalker (see Critter.Kind.DECOY). */
    static BufferedImage[] stalkerShadow(Planet planet) {
        Color body = UI.mix(shadeBody(planet), new Color(10, 6, 24), 0.5);
        BufferedImage one = paint(SHADE_A, body, planet.hazard());
        BufferedImage two = paint(SHADE_B, body, planet.hazard());
        return new BufferedImage[]{one, two, Critter.white(one), Critter.white(two)};
    }
}
