package starlightrescue;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.Random;

/**
 * Pixel-art creatures made from a random seed, so every planet in an Expedition has
 * creatures (and a giant monster) no one has seen before.
 *
 * Each creature is drawn the way the arcade monsters were: a body filled in at random,
 * thicker in the middle, mirrored left to right, then given legs, wings or a stem, eyes
 * (one or two), sometimes horns, a mouth full of teeth, and a dark outline. It comes in
 * two frames (legs stepping, wings flapping, a plant swaying) so it can move.
 */
final class CreatureArt {

    enum Shape { WALKER, HOPPER, FLYER, PLANT, BRUTE, SWARM, MONSTER }

    private CreatureArt() { }

    private static final int EMPTY = 0;
    private static final int BODY = 1;
    private static final int EYE = 2;
    private static final int PUPIL = 3;
    private static final int MOUTH = 4;
    private static final int TOOTH = 5;
    private static final int SPOT = 6;
    private static final int LIMB = 7;

    /** Two frames of a creature, each (gw + 2) x (gh + 2) pixels (a pixel of outline all round). */
    static BufferedImage[] generate(long seed, int gw, int gh, Color body, Shape shape) {

        Random r = new Random(seed);
        boolean walks = shape == Shape.WALKER || shape == Shape.BRUTE || shape == Shape.MONSTER || shape == Shape.SWARM;
        int legRows = walks ? Math.max(1, gh / 6) : (shape == Shape.HOPPER ? 2 : 0);
        int stemRows = (shape == Shape.PLANT) ? gh / 3 : 0;
        int wingCols = (shape == Shape.FLYER) ? Math.max(2, gw / 4) : 0;

        // The body, filled at random inside its own box, mirrored
        int bodyTop = (shape == Shape.FLYER) ? 1 : 0;
        int bodyBottom = gh - 1 - legRows - stemRows;
        int bodyLeft = wingCols;
        int bodyRight = gw - 1 - wingCols;
        int[][] grid = new int[gh][gw];
        fillBody(grid, r, bodyTop, bodyBottom, bodyLeft, bodyRight, shape);
        keepLargest(grid);

        // Eyes, a mouth, spots and horns
        decorate(grid, r, bodyTop, bodyBottom, shape);

        BufferedImage[] frames = new BufferedImage[2];
        for (int f = 0; f < 2; f++) {
            int[][] frame = copy(grid);
            if (walks || shape == Shape.HOPPER) {
                addLegs(frame, r.nextLong() ^ seed, bodyBottom, legRows, f, shape == Shape.HOPPER);
            }
            if (shape == Shape.FLYER) {
                addWings(frame, bodyTop, bodyBottom, wingCols, f);
            }
            if (shape == Shape.PLANT) {
                addStem(frame, bodyBottom, stemRows, f);
            }
            frames[f] = paint(frame, body, seed);
        }
        return frames;
    }

    private static void fillBody(int[][] g, Random r, int top, int bottom, int left, int right, Shape shape) {

        int cols = right - left + 1;
        int half = (cols + 1) / 2;
        double base = (shape == Shape.MONSTER || shape == Shape.BRUTE) ? 0.95 : 0.88;
        for (int y = top; y <= bottom; y++) {
            double dy = Math.abs((y - (top + bottom) / 2.0) / Math.max(1.0, (bottom - top) / 2.0));
            for (int i = 0; i < half; i++) {
                double dx = (half - 1 - i) / (double) Math.max(1, half - 1);   // 0 in the middle, 1 at the edge
                double p = base - 0.55 * dx * dx - 0.5 * dy * dy;
                if (r.nextDouble() < p) {
                    g[y][left + i] = BODY;
                    g[y][right - i] = BODY;
                }
            }
        }

        // The middle is always solid, so the creature never falls apart
        int mid = left + cols / 2;
        for (int y = top + (bottom - top) / 4; y <= bottom - (bottom - top) / 5; y++) {
            g[y][mid] = BODY;
            g[y][left + (cols - 1) / 2] = BODY;
        }
    }

    /** Keeps only the biggest joined-up piece of body. */
    private static void keepLargest(int[][] g) {

        int h = g.length;
        int w = g[0].length;
        int[][] label = new int[h][w];
        int best = 0;
        int bestSize = 0;
        int next = 1;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (g[y][x] == BODY && label[y][x] == 0) {
                    int size = 0;
                    ArrayDeque<int[]> queue = new ArrayDeque<>();
                    queue.add(new int[]{x, y});
                    label[y][x] = next;
                    while (!queue.isEmpty()) {
                        int[] c = queue.poll();
                        size++;
                        int[][] around = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
                        for (int[] d : around) {
                            int nx = c[0] + d[0];
                            int ny = c[1] + d[1];
                            if (nx >= 0 && ny >= 0 && nx < w && ny < h && g[ny][nx] == BODY && label[ny][nx] == 0) {
                                label[ny][nx] = next;
                                queue.add(new int[]{nx, ny});
                            }
                        }
                    }
                    if (size > bestSize) {
                        bestSize = size;
                        best = next;
                    }
                    next++;
                }
            }
        }
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (g[y][x] == BODY && label[y][x] != best) {
                    g[y][x] = EMPTY;
                }
            }
        }
    }

    private static void decorate(int[][] g, Random r, int top, int bottom, Shape shape) {

        int w = g[0].length;
        int mid = w / 2;

        // Eyes in the upper part of the body: two, or one big one in the middle
        int eyeRow = top + Math.max(1, (bottom - top) / 3);
        boolean cyclops = r.nextInt(10) < 3;
        if (cyclops) {
            putEye(g, (w - 1) / 2, eyeRow, true);
        } else {
            for (int dx = Math.max(1, w / 5); dx >= 1; dx--) {
                int lx = (w - 1) / 2 - dx;
                if (lx > 0 && g[eyeRow][lx] == BODY && g[eyeRow][w - 1 - lx] == BODY) {
                    putEye(g, lx, eyeRow, false);
                    putEye(g, w - 1 - lx, eyeRow, false);
                    break;
                }
            }
        }

        // A mouth full of teeth on the big ones
        if (shape == Shape.MONSTER || shape == Shape.BRUTE || (shape == Shape.PLANT && r.nextBoolean())) {
            int mouthRow = top + (bottom - top) * 2 / 3;
            int span = Math.max(1, w / 5);
            for (int x = mid - span; x <= w - 1 - (mid - span); x++) {
                if (x >= 0 && x < w && g[mouthRow][x] != EMPTY) {
                    g[mouthRow][x] = ((x - (mid - span)) % 2 == 0) ? TOOTH : MOUTH;
                }
            }
        }

        // A few spots of a second colour
        int spots = 1 + r.nextInt(3);
        for (int k = 0; k < spots; k++) {
            int y = top + r.nextInt(Math.max(1, bottom - top + 1));
            int x = r.nextInt(mid + 1);
            if (g[y][x] == BODY && g[y][w - 1 - x] == BODY) {
                g[y][x] = SPOT;
                g[y][w - 1 - x] = SPOT;
            }
        }

        // Horns or spines on top, sometimes
        if ((shape == Shape.MONSTER || shape == Shape.BRUTE || shape == Shape.WALKER) && r.nextBoolean()) {
            int hx = Math.max(1, (w - 1) / 2 - 1 - r.nextInt(Math.max(1, w / 4)));
            int topRow = firstRowAt(g, hx);
            for (int k = 1; k <= 2 && topRow - k >= 0; k++) {
                g[topRow - k][hx] = SPOT;
                g[topRow - k][w - 1 - hx] = SPOT;
            }
        }
    }

    private static int firstRowAt(int[][] g, int x) {
        for (int y = 0; y < g.length; y++) {
            if (g[y][x] != EMPTY) {
                return y;
            }
        }
        return g.length - 1;
    }

    private static void putEye(int[][] g, int x, int y, boolean big) {
        g[y][x] = EYE;
        if (y + 1 < g.length) {
            g[y + 1][x] = PUPIL;
        }
        if (big && x + 1 < g[0].length) {
            g[y][x + 1] = EYE;
            if (y + 1 < g.length) {
                g[y + 1][x + 1] = EYE;
            }
        }
    }

    /** Legs under the body: they step (frame 0 and 1 swap which legs are forward). */
    private static void addLegs(int[][] g, long seed, int bodyBottom, int legRows, int frame, boolean springy) {

        int w = g[0].length;
        Random r = new Random(seed);
        int pairs = springy ? 1 : 1 + r.nextInt(2);
        for (int p = 0; p < pairs; p++) {
            int lx = Math.max(0, (w - 1) / 2 - 1 - p * 2 - r.nextInt(2));
            int rx = w - 1 - lx;
            if (g[bodyBottom][lx] == EMPTY && g[bodyBottom][rx] == EMPTY) {
                g[bodyBottom][lx] = BODY;
                g[bodyBottom][rx] = BODY;
            }
            for (int k = 1; k <= legRows && bodyBottom + k < g.length; k++) {
                int shift = (k == legRows) ? ((frame + p) % 2 == 0 ? -1 : 1) : 0;
                if (springy) {
                    shift = (frame == 0) ? 0 : (k == legRows ? 1 : 0);
                }
                setIn(g, lx + shift, bodyBottom + k, LIMB);
                setIn(g, rx - shift, bodyBottom + k, LIMB);
            }
        }
    }

    /** Wings at the sides: they flap (up in one frame, down in the other). */
    private static void addWings(int[][] g, int top, int bottom, int wingCols, int frame) {

        int w = g[0].length;
        int mid = (top + bottom) / 2;
        for (int c = 0; c < wingCols; c++) {
            int reach = wingCols - c;                     // further out = higher (or lower) tip
            int y = mid + ((frame == 0) ? -reach / 2 : reach / 2);
            for (int k = 0; k < 2; k++) {
                setIn(g, wingCols - 1 - c, y + k, LIMB);
                setIn(g, w - wingCols + c, y + k, LIMB);
            }
        }
    }

    /** A plant's stem down to the ground, with two leaves that sway. */
    private static void addStem(int[][] g, int bodyBottom, int stemRows, int frame) {

        int w = g[0].length;
        int mid = (w - 1) / 2;
        for (int k = 1; k <= stemRows && bodyBottom + k < g.length; k++) {
            setIn(g, mid, bodyBottom + k, LIMB);
            setIn(g, w - 1 - mid, bodyBottom + k, LIMB);
        }
        int leafRow = bodyBottom + Math.max(1, stemRows / 2);
        int sway = (frame == 0) ? 0 : 1;
        setIn(g, mid - 1 - sway, leafRow, SPOT);
        setIn(g, w - mid + sway, leafRow - sway, SPOT);
    }

    private static void setIn(int[][] g, int x, int y, int v) {
        if (y >= 0 && y < g.length && x >= 0 && x < g[0].length) {
            g[y][x] = v;
        }
    }

    private static int[][] copy(int[][] g) {
        int[][] c = new int[g.length][];
        for (int y = 0; y < g.length; y++) {
            c[y] = g[y].clone();
        }
        return c;
    }

    /** The grid as a picture: lit from above, shaded below, with a dark outline round it. */
    private static BufferedImage paint(int[][] g, Color body, long seed) {

        int h = g.length;
        int w = g[0].length;
        Color light = UI.mix(body, Color.WHITE, 0.35);
        Color dark = UI.mix(body, Color.BLACK, 0.38);
        Color outline = UI.mix(body, Color.BLACK, 0.8);
        Color spot = UI.mix(Biome.turn(body, 0.42 + (seed % 5) * 0.03), Color.WHITE, 0.15);
        Color limb = UI.mix(body, Color.BLACK, 0.25);
        BufferedImage img = new BufferedImage(w + 2, h + 2, BufferedImage.TYPE_INT_ARGB);

        for (int y = -1; y <= h; y++) {
            for (int x = -1; x <= w; x++) {
                int v = at(g, x, y);
                Color c = null;
                if (v == EMPTY) {
                    if (at(g, x - 1, y) != EMPTY || at(g, x + 1, y) != EMPTY
                        || at(g, x, y - 1) != EMPTY || at(g, x, y + 1) != EMPTY) {
                        c = outline;
                    }
                } else {
                    switch (v) {
                        case EYE:   c = new Color(246, 250, 238); break;
                        case PUPIL: c = new Color(16, 16, 26); break;
                        case MOUTH: c = new Color(40, 10, 16); break;
                        case TOOTH: c = new Color(240, 240, 228); break;
                        case SPOT:  c = spot; break;
                        case LIMB:  c = limb; break;
                        default:
                            if (at(g, x, y - 1) == EMPTY) {
                                c = light;
                            } else if (at(g, x, y + 1) == EMPTY) {
                                c = dark;
                            } else {
                                c = body;
                            }
                            break;
                    }
                }
                if (c != null) {
                    img.setRGB(x + 1, y + 1, c.getRGB());
                }
            }
        }
        return img;
    }

    private static int at(int[][] g, int x, int y) {
        return (y < 0 || y >= g.length || x < 0 || x >= g[0].length) ? EMPTY : g[y][x];
    }
}
