package starlightrescue;

import java.awt.Color;
import java.awt.Graphics2D;

/**
 * The decals from the paint shop (see Paint): a small pixel emblem painted on the hull, in
 * the hull's own pixels so it is as sharp as the ship. Each of the six ship models has a
 * flat spot where it sits.
 */
final class DecalArt {

    private DecalArt() { }

    // Each emblem: '#' = one pixel of paint
    private static final String[] STAR = {
        "....#....",
        "...###...",
        "#########",
        ".#######.",
        "..#####..",
        "..##.##..",
        ".##...##.",
    };
    private static final String[] SKULL = {
        "..#####..",
        ".#######.",
        "##..#..##",
        "##..#..##",
        ".###.###.",
        "..#####..",
        "..#.#.#..",
    };
    private static final String[] BOLT = {
        "....###",
        "...###.",
        "..###..",
        ".######",
        "...###.",
        "..##...",
        ".#.....",
    };
    private static final String[] WINGS = {
        "#.........#",
        "##.......##",
        "###.###.###",
        ".#########.",
        "..#######..",
        "....###....",
    };
    private static final String[] CROWN = {
        "#...#...#",
        "##.###.##",
        "#########",
        "#########",
        "#.#.#.#.#",
        "#########",
    };

    /** How many hull pixels each of the emblem's pixels takes (the hull is drawn at about 0.7 screen pixels each). */
    private static final int PIXEL = 2;

    /** Where the decal sits on each ship model (1 - 6), as a share of the picture's width and height. */
    private static final double[][] SPOT = {
        {0.30, 0.40}, {0.24, 0.50}, {0.31, 0.50}, {0.37, 0.30}, {0.46, 0.63}, {0.63, 0.31}
    };

    static String[] emblem(Paint decal) {
        switch (decal) {
            case DECAL_STAR:  return STAR;
            case DECAL_SKULL: return SKULL;
            case DECAL_BOLT:  return BOLT;
            case DECAL_WINGS: return WINGS;
            case DECAL_CROWN: return CROWN;
            default:          return null;
        }
    }

    /** The decal's colour: white for the skull, the item's own colour for the rest. */
    static Color colour(Paint decal) {
        return decal == Paint.DECAL_SKULL ? new Color(240, 240, 235) : Color.getHSBColor(decal.hue, 0.7f, 1f);
    }

    /**
     * Paints the decal on a ship, drawn in hull pixels (the graphics are already turned and
     * scaled to the hull, see Player.draw).
     */
    static void draw(Graphics2D g, Paint decal, int model, double hullWidth, double hullHeight) {

        String[] art = emblem(decal);
        if (art == null) {
            return;
        }
        double[] spot = SPOT[Math.max(0, Math.min(SPOT.length - 1, model - 1))];
        int x0 = (int) Math.round(hullWidth * spot[0] - art[0].length() * PIXEL / 2.0);
        int y0 = (int) Math.round(hullHeight * spot[1] - art.length * PIXEL / 2.0);
        draw(g, art, x0, y0, PIXEL, colour(decal));
    }

    /** Draws an emblem with its top-left at (x0, y0), each of its pixels size by size, with a dark outline. */
    static void draw(Graphics2D g, String[] art, int x0, int y0, int size, Color colour) {

        // A dark outline first, so it reads on any colour of hull
        g.setColor(new Color(12, 10, 20, 200));
        for (int r = 0; r < art.length; r++) {
            for (int c = 0; c < art[r].length(); c++) {
                if (art[r].charAt(c) == '#') {
                    g.fillRect(x0 + (c - 1) * size, y0 + r * size, size * 3, size);
                    g.fillRect(x0 + c * size, y0 + (r - 1) * size, size, size * 3);
                }
            }
        }
        g.setColor(colour);
        for (int r = 0; r < art.length; r++) {
            for (int c = 0; c < art[r].length(); c++) {
                if (art[r].charAt(c) == '#') {
                    g.fillRect(x0 + c * size, y0 + r * size, size, size);
                }
            }
        }
    }
}
