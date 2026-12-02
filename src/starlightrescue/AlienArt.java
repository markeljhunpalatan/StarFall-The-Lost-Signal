package starlightrescue;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.QuadCurve2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The pixel-art aliens, drawn from small hand-made pictures (in the spirit of the
 * old arcade monsters), and then brought to life in code.
 *
 * THE HIERARCHY. The aliens come in three ranks, and each rank looks different:
 *   DRONES   (Scout, Zig-zag)    small, cool greens and teals, one rank pip
 *   FIGHTERS (Gunner, Diver, Looper)  medium, warm oranges, reds and limes, two pips
 *   ELITES   (Dasher, Exploder)  large, violet and gold with a glowing halo, three pips
 *
 * THE MOVEMENT. Every alien bobs and squashes, blinks now and then, and its limbs
 * move: antennae sway, wings flap, legs swing, the halo turns, and the spines and
 * fuse flicker. Each picture is made once and reused, so this costs very little.
 *
 * THE NEWER INVADERS have pictures of their own too: a little alien on a jetpack, a
 * space jelly with drifting tentacles, an alien riding a saucer with a band of rainbow
 * lights, a spinning top, a one-eyed watcher, a phantom, a brain in a jar and a robot-
 * piloted carrier (plus the jellets and drones they make).
 *
 * Want to change an alien's look? Edit its picture below (k = outline, b = body,
 * h = highlight, e = eye, p = pupil, v = visor, a = accent, c = core, and some fixed
 * colours: w = glass, s = steel, d = dark steel, r o y g u m = red, orange, yellow,
 * green, blue and magenta).
 */
final class AlienArt {

    /** How many screen pixels one picture pixel takes. */
    static final int PIXEL = 3;

    // ---------- The pictures ----------

    private static final String[] DRONE_ONE_EYE = {
        "....kkkk....",
        "...kbhhbk...",
        "..kbhhhhbk..",
        ".kbbbbbbbbk.",
        ".kbbeeeebbk.",
        ".kbbeppebbk.",
        ".kbbeeeebbk.",
        "..kbbbbbbk..",
        "...kkkkkk...",
    };

    private static final String[] DRONE_TWO_EYES = {
        "...kkkkkk...",
        "..kbbbbbbk..",
        ".kbhhhhhhbk.",
        "kbeebbbbeebk",
        "kbepbbbbepbk",
        "kbeebbbbeebk",
        ".kbbbbbbbbk.",
        "..kbbbbbbk..",
        "...kkkkkk...",
    };

    private static final String[] FIGHTER_ARMOR = {
        "...kkkkkkkk...",
        "..kbhhhhhhbk..",
        ".kbhhhhhhhhbk.",
        ".kbbbbbbbbbbk.",
        "kbbeebbbbeebbk",
        "kbbepbbbbepbbk",
        "kbbbbbbbbbbbbk",
        ".kbbbbbbbbbbk.",
        "..kbbbbbbbbk..",
        "...kkkkkkkk...",
    };

    private static final String[] FIGHTER_VISOR = {
        "...kkkkkkkk...",
        "..kbhhhhhhbk..",
        ".kbhhhhhhhhbk.",
        ".kbbbbbbbbbbk.",
        "kbvvvvvvvvvvbk",
        "kbbbbbbbbbbbbk",
        "kbbbbbbbbbbbbk",
        ".kbbbbbbbbbbk.",
        "..kbbbbbbbbk..",
        "...kkkkkkkk...",
    };

    private static final String[] FIGHTER_THREE_EYES = {
        "...kkkkkkkk...",
        "..kbhhhhhhbk..",
        ".kbhhhhhhhhbk.",
        ".kbbbbbbbbbbk.",
        "kbeebbeebbeebk",
        "kbepbbepbbepbk",
        "kbeebbeebbeebk",
        "kbbbbbbbbbbbbk",
        ".kbbbbbbbbbbk.",
        "...kkkkkkkk...",
    };

    private static final String[] ELITE_ARMOR = {
        "....kkkkkkkk....",
        "...kbhhhhhhbk...",
        "..kbhhhhhhhhbk..",
        ".kbbbbbbbbbbbbk.",
        "kbbaaabbbbaaabbk",
        "kbbaccbbbbaccbbk",
        "kbbaccbbbbaccbbk",
        "kbbbbbbbbbbbbbbk",
        ".kbbbbbbbbbbbbk.",
        "..kbbbbbbbbbbk..",
        "...kkkkkkkkkk...",
    };

    private static final String[] ELITE_BOMB = {
        "......kkkk......",
        "....kkbbbbkk....",
        "...kbbhhhhbbk...",
        "..kbhhhhhhhhbk..",
        ".kbbhhhhhhhhbbk.",
        "kbbbbbbbbbbbbbbk",
        "kbbaccccccccabbk",
        "kbbaccccccccabbk",
        "kbbbbbbbbbbbbbbk",
        ".kbbbbbbbbbbbbk.",
        "..kkkkkkkkkkkk..",
    };

    private static final String[] TROOPER_JETPACK = {
        "...kkkkk...",
        "..kbbbbbk..",
        ".kbhhbbbbk.",
        ".kbeebeebk.",
        ".kbepbepbk.",
        ".kbbbbbbbk.",
        "..kbkkkbk..",
        "...kbbbk...",
        "..kaaaaak..",
        ".kbkaaakbk.",
        ".kbkaaakbk.",
        "...kakak...",
        "...kk.kk...",
    };

    private static final String[] JELLY_BELL = {
        "....kkkkkk....",
        "..kkbbbbbbkk..",
        ".kbbhhbbbbbbk.",
        "kbbhhbbaabbbbk",
        "kbbbbbbaabbbbk",
        "kbaabbbbbbbaak",
        "kbbbbeebbeebbk",
        "kbbbbepbbepbbk",
        ".kbbbbbbbbbbk.",
        "..kbkbkbkbkk..",
    };

    private static final String[] JELLET_SMALL = {
        "..kkkk..",
        ".kbhbbk.",
        "kbbbbbbk",
        "kbepepbk",
        ".kbbbbk.",
        "..kkkk..",
    };

    private static final String[] SAUCER_RIDER = {
        "......kkkk......",
        "....kkwwwwkk....",
        "...kwwbbbbwwk...",
        "...kwbepbepbk...",
        "...kwbbbbbbwk...",
        ".kkkkkkkkkkkkkk.",
        "ksssshssssshsssk",
        "kdroygumdroygumk",
        "kssssssssssssssk",
        ".kddddddddddddk.",
        "...kkkkkkkkkk...",
    };

    private static final String[] SPINNER_TOP = {
        "......kk......",
        ".....kaak.....",
        "....kbhhbk....",
        "..kkbebbebkk..",
        ".kbbbbbbbbbbk.",
        "kyyyyyyyyyyyyk",
        "kbbbbbbbbbbbbk",
        ".kmmmmmmmmmmk.",
        "..kbbbbbbbbk..",
        "...kbbbbbbk...",
        "....kbbbbk....",
        ".....kbbk.....",
        "......kk......",
    };

    private static final String[] WATCHER_EYE = {
        ".......kk.......",
        "......kaak......",
        ".....kbbbbk.....",
        "....kbhhbbbk....",
        "...kbbeeeebbk...",
        "..kbbeeeeeebbk..",
        ".kbbeeeppeeebbk.",
        "kabbeeeppeeebbak",
        ".kbbeeeeeeeebbk.",
        "..kbbeeeeeebbk..",
        "...kbbbbbbbbk...",
        "....kbbbbbbk....",
        ".....kbbbbk.....",
        "......kaak......",
        ".......kk.......",
    };

    private static final String[] PHANTOM_DOME = {
        "....kkkkkk....",
        "...kbbbbbbk...",
        "..kbhhbbbbbk..",
        ".kbhbbbbbbbbk.",
        ".kbbvvvvvvbbk.",
        ".kbbvcvvcvbbk.",
        ".kbbbbbbbbbbk.",
        ".kbbbbbbbbbbk.",
        ".kbkbbkbbkbbk.",
        "..k..k..k..k..",
    };

    private static final String[] MEDIC_JAR = {
        "....kkkkkk....",
        "...kwwwwwwk...",
        "..kwbbbbbbwk..",
        "..kwbhbbhbwk..",
        "..kwbbbbbbwk..",
        "..kwwbbbbwwk..",
        "..kkkkkkkkkk..",
        ".kssssaassssk.",
        ".kssaaaaaassk.",
        ".kssssaassssk.",
        "..kddddddddk..",
        "...k.k..k.k...",
    };

    private static final String[] CARRIER_SAUCER = {
        ".......kkkkkk.......",
        "......kwwwwwwk......",
        ".....kwbbbbbbwk.....",
        ".....kwbebbebwk.....",
        ".....kwbbccbbwk.....",
        "...kkkkkkkkkkkkkk...",
        "..kssssssssssssssk..",
        ".kssaasssaasssaassk.",
        "kddddddddddddddddddk",
        ".kdddkcccccccckdddk.",
        "..kkkkkkkkkkkkkkkk..",
    };

    private static final String[] DRONE_BOT = {
        "..kkk..",
        ".kbbbk.",
        "kbbebbk",
        "kbbbbbk",
        ".kkkkk.",
    };

    // ---------- Built once, then reused ----------

    /** One alien's pictures: normal, blinking and flashing white when hit. */
    private static final class Art {
        final BufferedImage normal;
        final BufferedImage blink;
        final BufferedImage hit;
        final int width;     // in picture pixels
        final int height;
        final List<int[]> eyes = new ArrayList<>();   // picture pixels of each eye
        final int rank;      // 1 drone, 2 fighter, 3 elite
        final Color accent;
        final Color outline;
        final Color body;
        final Color core;

        Art(String[] grid, Palette palette, int rank) {
            this.rank = rank;
            this.accent = palette.accent;
            this.outline = palette.outline;
            this.body = palette.body;
            this.core = palette.core;

            this.width = maxLength(grid);
            this.height = grid.length;

            for (int y = 0; y < height; y++) {
                for (int x = 0; x < grid[y].length(); x++) {
                    if (grid[y].charAt(x) == 'e') {
                        eyes.add(new int[]{x, y});
                    }
                }
            }

            normal = paint(grid, palette, false, false);
            blink = paint(grid, palette, true, false);
            hit = paint(grid, palette, false, true);
        }

        private BufferedImage paint(String[] grid, Palette palette, boolean closedEyes, boolean white) {

            BufferedImage picture = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);

            for (int y = 0; y < height; y++) {
                for (int x = 0; x < width; x++) {

                    char c = x < grid[y].length() ? grid[y].charAt(x) : '.';

                    if (c == '.') {
                        continue;
                    }

                    // Closed eyes: the eye turns to the dark outline colour, so it reads as a shut lid
                    if (closedEyes && (c == 'e' || c == 'p')) {
                        c = 'k';
                    }

                    Color colour = palette.colour(c);

                    if (white) {
                        colour = new Color(255, 255, 255, colour.getAlpha());
                    }

                    picture.setRGB(x, y, colour.getRGB());
                }
            }

            return picture;
        }
    }

    /** The colours of one alien. */
    private static final class Palette {
        final Color outline;
        final Color body;
        final Color light;
        final Color eye = new Color(246, 252, 246);
        final Color pupil = new Color(14, 16, 26);
        final Color visor = new Color(36, 6, 18);
        final Color accent;
        final Color core;

        Palette(Color outline, Color body, Color light, Color accent, Color core) {
            this.outline = outline;
            this.body = body;
            this.light = light;
            this.accent = accent;
            this.core = core;
        }

        Color colour(char c) {
            switch (c) {
                case 'k': return outline;
                case 'b': return body;
                case 'h': return light;
                case 'a': return accent;
                case 'c': return core;
                case 'e': return eye;
                case 'p': return pupil;
                case 'v': return visor;
                case 'w': return GLASS;
                case 's': return STEEL;
                case 'd': return DARK_STEEL;
                case 'r': return RAINBOW[0];
                case 'o': return RAINBOW[1];
                case 'y': return RAINBOW[2];
                case 'g': return RAINBOW[3];
                case 'u': return RAINBOW[4];
                case 'm': return RAINBOW[5];
                default:  return new Color(0, 0, 0, 0);
            }
        }
    }

    private static final Map<Enemy.Type, Art> ART = new EnumMap<>(Enemy.Type.class);

    // Fixed colours some pictures use
    private static final Color GLASS = new Color(176, 232, 255, 170);
    private static final Color STEEL = new Color(192, 200, 218);
    private static final Color DARK_STEEL = new Color(86, 94, 120);
    private static final Color[] RAINBOW = {
        new Color(255, 72, 72), new Color(255, 160, 40), new Color(255, 230, 70),
        new Color(80, 230, 110), new Color(70, 150, 255), new Color(210, 90, 255)
    };

    static {
        // Drones: greens and teals
        ART.put(Enemy.Type.SCOUT, new Art(DRONE_ONE_EYE,
            new Palette(c(14, 59, 34), c(70, 196, 106), c(190, 255, 196), c(255, 224, 102), c(255, 255, 255)), 1));
        ART.put(Enemy.Type.ZIGZAG, new Art(DRONE_TWO_EYES,
            new Palette(c(12, 59, 64), c(63, 209, 196), c(196, 255, 247), c(255, 208, 255), c(255, 255, 255)), 1));

        // Fighters: oranges, reds and limes
        ART.put(Enemy.Type.GUNNER, new Art(FIGHTER_ARMOR,
            new Palette(c(61, 23, 12), c(240, 129, 59), c(255, 209, 161), c(138, 143, 163), c(255, 255, 255)), 2));
        ART.put(Enemy.Type.DIVER, new Art(FIGHTER_VISOR,
            new Palette(c(58, 12, 31), c(255, 79, 122), c(255, 193, 211), c(255, 120, 150), c(255, 255, 255)), 2));
        ART.put(Enemy.Type.LOOPER, new Art(FIGHTER_THREE_EYES,
            new Palette(c(34, 61, 10), c(155, 224, 74), c(234, 255, 176), c(255, 244, 138), c(255, 255, 255)), 2));

        // Elites: violet and gold, with a halo
        ART.put(Enemy.Type.DASHER, new Art(ELITE_ARMOR,
            new Palette(c(34, 16, 58), c(138, 92, 255), c(217, 200, 255), c(255, 211, 77), c(255, 233, 138)), 3));
        ART.put(Enemy.Type.EXPLODER, new Art(ELITE_BOMB,
            new Palette(c(58, 10, 0), c(255, 106, 42), c(255, 208, 168), c(255, 211, 77), c(255, 242, 160)), 3));

        // The newer invaders
        Palette jelly = new Palette(c(70, 16, 70), c(255, 120, 205), c(255, 205, 240), c(190, 100, 255), c(255, 255, 255));
        Palette robot = new Palette(c(16, 28, 40), c(110, 230, 255), c(210, 250, 255), c(255, 210, 80), c(255, 120, 80));
        ART.put(Enemy.Type.TROOPER, new Art(TROOPER_JETPACK,
            new Palette(c(14, 50, 20), c(110, 220, 90), c(200, 255, 170), c(255, 170, 60), c(255, 255, 255)), 1));
        ART.put(Enemy.Type.JELLY, new Art(JELLY_BELL, jelly, 2));
        ART.put(Enemy.Type.JELLET, new Art(JELLET_SMALL, jelly, 1));
        ART.put(Enemy.Type.SAUCER, new Art(SAUCER_RIDER,
            new Palette(c(20, 24, 44), c(120, 230, 120), c(240, 244, 255), c(255, 220, 90), c(255, 255, 255)), 2));
        ART.put(Enemy.Type.SPINNER, new Art(SPINNER_TOP,
            new Palette(c(40, 12, 50), c(90, 190, 255), c(210, 240, 255), c(255, 90, 170), c(255, 255, 255)), 2));
        ART.put(Enemy.Type.WATCHER, new Art(WATCHER_EYE,
            new Palette(c(30, 40, 12), c(150, 210, 70), c(220, 255, 170), c(255, 80, 90), c(255, 255, 255)), 2));
        ART.put(Enemy.Type.PHANTOM, new Art(PHANTOM_DOME,
            new Palette(c(24, 20, 52), c(170, 160, 230), c(235, 230, 255), c(120, 255, 240), c(120, 255, 240)), 2));
        ART.put(Enemy.Type.MEDIC, new Art(MEDIC_JAR,
            new Palette(c(40, 14, 40), c(255, 140, 190), c(255, 210, 230), c(90, 255, 150), c(255, 255, 255)), 3));
        ART.put(Enemy.Type.CARRIER, new Art(CARRIER_SAUCER, robot, 3));
        ART.put(Enemy.Type.DRONE, new Art(DRONE_BOT, robot, 1));
    }

    private AlienArt() { }

    private static Color c(int r, int g, int b) {
        return new Color(r, g, b);
    }

    private static int maxLength(String[] grid) {
        int max = 0;
        for (String row : grid) {
            max = Math.max(max, row.length());
        }
        return max;
    }

    /** The picture's size on screen, in pixels. */
    static int screenWidth(Enemy.Type type) {
        return ART.get(type).width * PIXEL;
    }

    static int screenHeight(Enemy.Type type) {
        return ART.get(type).height * PIXEL;
    }

    /**
     * Draws one alien centred on (cx, cy).
     *
     * @param tick     the alien's own animation counter
     * @param hit      true for a few ticks after it is hit (it flashes white)
     * @param charging true while an elite is winding up a charge (it glows)
     */
    static void draw(Graphics2D g, Enemy.Type type, double cx, double cy, int tick,
                     boolean hit, boolean charging) {

        Art art = ART.get(type);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        // Bobbing and squashing: the picture breathes as it moves
        double bob = Math.sin(tick * 0.14) * 1.6;
        double squash = 1.0 + Math.sin(tick * 0.14) * 0.025;

        double pw = art.width * PIXEL * squash;
        double ph = art.height * PIXEL;

        // A spinning top narrows and widens as it turns; a jelly squeezes as it swims
        if (type == Enemy.Type.SPINNER && !charging) {
            pw *= 0.8 + 0.2 * Math.abs(Math.cos(tick * 0.5));
        }
        if ((type == Enemy.Type.JELLY || type == Enemy.Type.JELLET) && charging) {
            pw *= 1.1;
            ph *= 0.84;
        }

        double left = cx - pw / 2;
        double top = cy - ph / 2 + bob;

        // A slowed spinner wobbles from side to side
        if (type == Enemy.Type.SPINNER && charging) {
            g2.rotate(Math.sin(tick * 0.45) * 0.16, cx, cy);
        }

        // Glow behind the alien, stronger for higher ranks (elites glow the most)
        int glow = (art.rank == 3) ? (charging ? 150 : 80) : (art.rank == 2 ? 46 : 30);
        if (charging && (type == Enemy.Type.WATCHER || type == Enemy.Type.SPINNER)) {
            glow = 120;                     // a locked-on watcher, a slowed spinner: easy to spot
        }
        int glowSize = (int) (pw * 0.95) + art.rank * 6;
        g2.setColor(new Color(art.accent.getRed(), art.accent.getGreen(), art.accent.getBlue(), glow));
        g2.fillOval((int) (cx - glowSize / 2.0), (int) (cy - glowSize / 2.0 + bob), glowSize, glowSize);

        drawLimbsBehind(g2, art, type, left, top, pw, ph, tick, charging);

        // The picture itself: closed eyes for a moment every few seconds
        boolean blinking = (tick % 170) < 6;
        BufferedImage picture = hit ? art.hit : (blinking ? art.blink : art.normal);
        g2.drawImage(picture, (int) Math.round(left), (int) Math.round(top),
                     (int) Math.round(pw), (int) Math.round(ph), null);

        drawAccessories(g2, art, type, left, top, pw, ph, tick, charging);
        drawNewDetails(g2, art, type, left, top, pw, ph, tick, charging);
        drawRankPips(g2, art, cx, top);

        g2.dispose();
    }

    /** Limbs and tails that sit behind the body. */
    private static void drawLimbsBehind(Graphics2D g, Art art, Enemy.Type type, double left, double top,
                                        double pw, double ph, int tick, boolean charging) {

        g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(art.outline);

        if (type == Enemy.Type.GUNNER || type == Enemy.Type.DIVER) {

            // Four legs that swing as the alien walks through the air
            for (int i = 0; i < 4; i++) {
                double lx = left + pw * (0.22 + i * 0.19);
                double swing = Math.sin(tick * 0.22 + i * 1.4) * 3.5;
                g.drawLine((int) lx, (int) (top + ph - 2), (int) (lx + swing), (int) (top + ph + 6));
            }
        }

        if (type == Enemy.Type.LOOPER) {

            // Three tentacles that drift below it
            for (int i = 0; i < 3; i++) {
                double lx = left + pw * (0.3 + i * 0.2);
                double sway = Math.sin(tick * 0.16 + i * 2.1) * 4;
                g.draw(new QuadCurve2D.Double(lx, top + ph - 2, lx + sway, top + ph + 4, lx - sway, top + ph + 8));
            }
        }

        if (type == Enemy.Type.ZIGZAG) {

            // Wings that flap up and down, one on each side
            double flap = Math.sin(tick * 0.5) * 7;
            g.setColor(art.body);
            g.fillPolygon(new int[]{(int) left + 2, (int) left - 9, (int) left + 6},
                          new int[]{(int) (top + ph / 2), (int) (top + ph / 2 - flap - 4), (int) (top + ph / 2 + 4)}, 3);
            g.fillPolygon(new int[]{(int) (left + pw) - 2, (int) (left + pw) + 9, (int) (left + pw) - 6},
                          new int[]{(int) (top + ph / 2), (int) (top + ph / 2 - flap - 4), (int) (top + ph / 2 + 4)}, 3);
            g.setColor(art.outline);
            g.setStroke(new BasicStroke(1.2f));
        }

        if (type == Enemy.Type.SCOUT) {

            // Two antennae that sway
            double cx = left + pw / 2;
            double sway = Math.sin(tick * 0.15) * 4;
            g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new QuadCurve2D.Double(cx - 4, top + 3, cx - 9 + sway, top - 6, cx - 14 + sway, top - 8));
            g.draw(new QuadCurve2D.Double(cx + 4, top + 3, cx + 9 - sway, top - 6, cx + 14 - sway, top - 8));
            g.setColor(art.accent);
            g.fillOval((int) (cx - 16 + sway), (int) (top - 11), 4, 4);
            g.fillOval((int) (cx + 12 - sway), (int) (top - 11), 4, 4);
        }

        drawNewLimbs(g, art, type, left, top, pw, ph, tick, charging);

        if (type == Enemy.Type.DASHER && charging) {

            // A trail of light behind a charging elite
            g.setColor(new Color(255, 230, 120, 110));
            for (int i = 1; i <= 3; i++) {
                g.fillRoundRect((int) (left + pw + i * 8), (int) (top + ph / 2 - 6), 14, 12, 6, 6);
            }
        }

        g.setStroke(new BasicStroke(1f));
    }

    /** Limbs, rings and sparks drawn over the body. */
    private static void drawAccessories(Graphics2D g, Art art, Enemy.Type type, double left, double top,
                                        double pw, double ph, int tick, boolean charging) {

        if (type == Enemy.Type.GUNNER) {

            // A cannon arm on the right side
            int ax = (int) (left + pw - 2);
            int ay = (int) (top + ph * 0.42);
            g.setColor(new Color(138, 143, 163));
            g.fillRect(ax, ay, 9, 5);
            g.setColor(art.outline);
            g.drawRect(ax, ay, 9, 5);
            g.setColor(new Color(255, 226, 120, 160 + (tick % 10) * 8));
            g.fillRect(ax + 9, ay + 1, 2, 3);
        }

        if (type == Enemy.Type.LOOPER) {

            // A halo of dots that turns round the alien
            double rx = pw * 0.62;
            double ry = ph * 0.46;
            double cx = left + pw / 2;
            double cy = top + ph / 2;
            g.setColor(art.accent);

            for (int i = 0; i < 8; i++) {
                double angle = tick * 0.08 + i * (Math.PI * 2 / 8);
                double dx = Math.cos(angle) * rx;
                double dy = Math.sin(angle) * ry;
                g.fillOval((int) (cx + dx - 2), (int) (cy + dy - 2), 4, 4);
            }
        }

        if (type == Enemy.Type.ZIGZAG) {

            // Glowing eye cores
            g.setColor(new Color(255, 255, 255, 60 + (tick % 40)));
            for (int[] eye : art.eyes) {
                g.fillRect((int) (left + eye[0] * PIXEL + 1), (int) (top + eye[1] * PIXEL + 1), 1, 1);
            }
        }

        if (type == Enemy.Type.DASHER) {

            // Spines that pulse out from the top and the back
            double pulse = 0.85 + Math.sin(tick * 0.2) * 0.15;
            g.setColor(art.accent);
            for (int i = 0; i < 4; i++) {
                double sx = left + pw * (0.25 + i * 0.17);
                int h = (int) (7 * pulse + (charging ? 4 : 0));
                g.fillPolygon(new int[]{(int) sx - 3, (int) sx, (int) sx + 3},
                              new int[]{(int) top + 3, (int) (top + 3 - h), (int) top + 3}, 3);
            }
        }

        if (type == Enemy.Type.EXPLODER) {

            // A fuse with a flickering spark, and two angry eyes
            double cx = left + pw / 2;
            g.setColor(art.outline);
            g.setStroke(new BasicStroke(2f));
            g.drawLine((int) cx, (int) top + 2, (int) cx + 3, (int) top - 7);
            g.setStroke(new BasicStroke(1f));
            int sparkSize = 4 + (tick % 4);
            g.setColor(new Color(255, 230, 90, 200 - (tick % 6) * 20));
            g.fillOval((int) cx + 2 - sparkSize / 2, (int) top - 9 - sparkSize / 2, sparkSize, sparkSize);

            g.setColor(new Color(246, 252, 246));
            g.fillRect((int) (left + pw * 0.34), (int) (top + ph * 0.3), 6, 6);
            g.fillRect((int) (left + pw * 0.62), (int) (top + ph * 0.3), 6, 6);
            g.setColor(new Color(14, 16, 26));
            g.fillRect((int) (left + pw * 0.34) + 2, (int) (top + ph * 0.3) + 2, 3, 3);
            g.fillRect((int) (left + pw * 0.62) + 2, (int) (top + ph * 0.3) + 2, 3, 3);
        }
    }

    /** The newer invaders' limbs, behind the body: a jetpack, tentacles, wisps, a rotor. */
    private static void drawNewLimbs(Graphics2D g, Art art, Enemy.Type type, double left, double top,
                                     double pw, double ph, int tick, boolean active) {

        int l = (int) Math.round(left);
        int t = (int) Math.round(top);
        int r = (int) Math.round(left + pw);
        int b = (int) Math.round(top + ph);

        switch (type) {

            case TROOPER: {
                // The jetpack on its back, and its flame when it hops
                int jx = r - 5;
                int jy = (int) (top + ph * 0.55);
                g.setColor(art.outline);
                g.fillRect(jx - 1, jy - 1, 9, 13);
                g.setColor(STEEL);
                g.fillRect(jx, jy, 7, 11);
                g.setColor(DARK_STEEL);
                g.fillRect(jx, jy + 8, 7, 3);
                int flame = active ? 8 + (tick % 3) * 3 : 2 + (tick % 2);
                g.setColor(RAINBOW[1]);
                g.fillRect(jx + 1, jy + 11, 5, flame);
                g.setColor(RAINBOW[2]);
                g.fillRect(jx + 2, jy + 11, 3, Math.max(1, flame - 3));
                break;
            }

            case JELLY:
            case JELLET: {
                // Tentacles that trail and sway (short while it squeezes, long as it glides)
                int count = (type == Enemy.Type.JELLY) ? 5 : 3;
                int length = (type == Enemy.Type.JELLY) ? (active ? 3 : 6) : (active ? 2 : 3);
                for (int i = 0; i < count; i++) {
                    double tx = left + pw * (0.2 + i * (0.6 / Math.max(1, count - 1)));
                    for (int k = 0; k < length; k++) {
                        int sway = (int) Math.round(Math.sin(tick * 0.15 + i * 1.3 + k * 0.7) * (1 + k));
                        g.setColor((k % 2 == 0) ? art.body : art.accent);
                        g.fillRect((int) tx + sway, b - 2 + k * 3, 3, 3);
                    }
                }
                break;
            }

            case PHANTOM: {
                // Ghostly wisps under its hem, fading away
                for (int i = 0; i < 4; i++) {
                    int wx = (int) (left + pw * (0.2 + i * 0.2));
                    for (int k = 0; k < 4; k++) {
                        int sway = (int) Math.round(Math.sin(tick * 0.12 + i * 1.7 + k * 0.8) * 2);
                        g.setColor(UI.alpha(art.body, 200 - k * 45));
                        g.fillRect(wx + sway, b - 1 + k * 3, 3, 3);
                    }
                }
                break;
            }

            case DRONE: {
                // A spinning rotor on top
                int span = 4 + (int) (Math.abs(Math.cos(tick * 0.9)) * 10);
                int mid = (l + r) / 2;
                g.setColor(art.outline);
                g.fillRect(mid - 1, t - 4, 3, 4);
                g.setColor(STEEL);
                g.fillRect(mid - span / 2, t - 5, span, 2);
                break;
            }

            case MEDIC: {
                // Little thrusters under the jar
                g.setColor(UI.alpha(art.accent, 120 + (tick % 4) * 30));
                g.fillRect(l + (int) (pw * 0.28), b, 3, 3 + tick % 3);
                g.fillRect(l + (int) (pw * 0.66), b, 3, 3 + (tick + 1) % 3);
                break;
            }

            default:
                break;
        }
    }

    /** The newer invaders' details over the body: lights, stripes, bubbles, a glowing eye. */
    private static void drawNewDetails(Graphics2D g, Art art, Enemy.Type type, double left, double top,
                                       double pw, double ph, int tick, boolean active) {

        double px = pw / art.width;         // one picture pixel, across (it can be squashed)
        double py = ph / art.height;

        switch (type) {

            case SAUCER: {
                // The band of lights runs round the saucer in rainbow colours
                int row = 7;
                for (int col = 1; col < art.width - 1; col++) {
                    Color c = RAINBOW[Math.floorMod(col + tick / 3, RAINBOW.length)];
                    g.setColor(c);
                    g.fillRect((int) Math.round(left + col * px), (int) Math.round(top + row * py),
                               (int) Math.ceil(px), (int) Math.ceil(py));
                }
                break;
            }

            case SPINNER: {
                // The stripes run round as it spins (slowly once it has slowed down)
                int speed = active ? 6 : 2;
                for (int stripe = 0; stripe < 2; stripe++) {
                    int row = (stripe == 0) ? 5 : 7;
                    Color c = (stripe == 0) ? RAINBOW[2] : RAINBOW[5];
                    for (int col = 1; col < art.width - 1; col++) {
                        boolean on = Math.floorMod(col + tick / speed + stripe * 2, 4) < 2;
                        g.setColor(on ? c : art.body);
                        g.fillRect((int) Math.round(left + col * px), (int) Math.round(top + row * py),
                                   (int) Math.ceil(px), (int) Math.ceil(py));
                    }
                }
                if (!active) {
                    // Spin lines at its sides
                    g.setColor(new Color(255, 255, 255, 90 + (tick % 3) * 40));
                    int mid = (int) (top + ph * 0.45);
                    g.fillRect((int) left - 6, mid, 4, 2);
                    g.fillRect((int) (left + pw) + 2, mid + 4, 4, 2);
                }
                break;
            }

            case WATCHER: {
                // Locked on, the eye burns red
                if (active) {
                    double cx = left + pw / 2;
                    double cy = top + ph / 2;
                    g.setColor(new Color(255, 40, 60, 110 + (tick % 4) * 30));
                    g.fillRect((int) (cx - 3 * px), (int) (cy - 2 * py), (int) (6 * px), (int) (4 * py));
                    g.setColor(new Color(255, 230, 230));
                    g.fillRect((int) (cx - px), (int) (cy - py), (int) Math.ceil(2 * px), (int) Math.ceil(2 * py));
                }
                break;
            }

            case PHANTOM: {
                // Its eyes glow in the dark visor
                g.setColor(UI.alpha(art.accent, 60 + (int) (40 * Math.sin(tick * 0.2))));
                g.fillRect((int) (left + 3 * px), (int) (top + 4 * py), (int) (8 * px), (int) (2 * py));
                break;
            }

            case MEDIC: {
                // Bubbles rising in the jar, and the cross glowing as it heals
                for (int i = 0; i < 3; i++) {
                    int rise = Math.floorMod(tick + i * 9, 26);
                    int bx = (int) (left + pw * (0.38 + 0.12 * i));
                    int by = (int) (top + 5.5 * py - rise * 0.15 * py);
                    g.setColor(new Color(255, 255, 255, 180 - rise * 5));
                    g.fillRect(bx, by, 2, 2);
                }
                if (active) {
                    g.setColor(new Color(120, 255, 170, 120));
                    g.fillRect((int) (left + 4 * px), (int) (top + 7 * py), (int) (6 * px), (int) (3 * py));
                }
                break;
            }

            case CARRIER: {
                // Its lights blink in turn; the bay door glows when drones are about to launch
                int lit = (tick / 6) % 3;
                int[] lights = {4, 9, 14};
                for (int i = 0; i < lights.length; i++) {
                    if (i != lit) {
                        g.setColor(UI.alpha(art.outline, 150));
                        g.fillRect((int) Math.round(left + lights[i] * px), (int) Math.round(top + 7 * py),
                                   (int) Math.ceil(2 * px), (int) Math.ceil(py));
                    }
                }
                if (active) {
                    g.setColor(new Color(255, 150, 90, 120 + (tick % 4) * 30));
                    g.fillRect((int) (left + 6 * px), (int) (top + 9 * py), (int) (8 * px), (int) (2 * py));
                }
                // An antenna with a blinking tip
                int ax = (int) (left + pw / 2);
                g.setColor(art.outline);
                g.fillRect(ax, (int) top - 5, 2, 5);
                g.setColor((tick / 10) % 2 == 0 ? art.core : art.accent);
                g.fillRect(ax - 1, (int) top - 8, 4, 3);
                break;
            }

            default:
                break;
        }
    }

    /** Small pips above the alien that show its rank: one, two or three. */
    private static void drawRankPips(Graphics2D g, Art art, double cx, double top) {

        g.setColor(art.accent);

        for (int i = 0; i < art.rank; i++) {
            g.fillOval((int) (cx - (art.rank - 1) * 4 + i * 8 - 2), (int) (top - 4), 4, 4);
        }
    }
}
