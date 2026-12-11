package starlightrescue;

import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The ground of a planet (Expedition mode), made at random for each landing: rolling
 * or jagged hills in columns 16 pixels wide, pools of the biome's hazard (lava, acid,
 * quicksand...) in the dips, floating ledges to jump between, and the flat arena at
 * the far end where the giant monster waits.
 *
 * Coordinates are world pixels: x runs along the level, y down the screen (600 is the
 * bottom), so a smaller "top" is higher ground.
 */
final class Terrain {

    static final int TILE = 16;
    static final int STEP = 18;             // how high anything can step up without jumping
    static final int ARENA_FLOOR = 460;     // the arena's flat ground
    static final int ARENA_WIDTH = 800;     // one screen
    static final int PLATFORM_THICKNESS = 10;

    final int width;
    final int columns;
    final int arenaX;                       // where the arena starts
    private final int[] top;                // the top of the ground in each column
    private final boolean[] pool;           // the column is a hazard pool
    private final int[] liquid;             // the pool's surface
    final List<Rectangle> platforms = new ArrayList<>();
    final List<int[]> decor = new ArrayList<>();      // x, kind (0 - 2), size, random bits
    int leftLimit = 0;                      // nothing walks left of this (the arena closes behind you)
    double gravity = GroundUnit.GRAVITY;    // lower on worlds with low gravity
    double maxFall = GroundUnit.MAX_FALL;

    Terrain(Random r, Biome biome, int width) {

        this.width = width;
        this.columns = width / TILE;
        this.arenaX = width - ARENA_WIDTH;
        top = new int[columns];
        pool = new boolean[columns];
        liquid = new int[columns];

        // The hills: a random walk, flat where you land and before the arena
        int y = 452;
        for (int c = 0; c < columns; c++) {
            int px = c * TILE;
            if (px < 260) {
                y = 452;
            } else if (px >= arenaX - 96) {
                y = ARENA_FLOOR;
            } else if (r.nextDouble() < biome.roughness) {
                y += (r.nextBoolean() ? 1 : -1) * TILE;
                y = Math.max(372, Math.min(500, y));
            }
            top[c] = y;
        }

        // Hazard pools in a few dips (never too close together)
        int count = 2 + r.nextInt(2);
        int firstCol = 360 / TILE;
        int lastCol = (arenaX - 300) / TILE;
        int lastEnd = 0;
        for (int k = 0; k < count && lastCol > firstCol; k++) {
            int start = firstCol + r.nextInt(Math.max(1, lastCol - firstCol));
            if (start < lastEnd + 14) {
                continue;
            }
            int wide = 3 + r.nextInt(3);
            int end = Math.min(columns - 2, start + wide);
            int rim = Math.max(top[start - 1], top[end]);      // the lower rim (bigger y)
            for (int c = start; c < end; c++) {
                top[c] = rim + 44;
                pool[c] = true;
                liquid[c] = rim + 8;
            }
            lastEnd = end;
            // Often a ledge over it to help you across
            if (r.nextBoolean()) {
                int pw = (wide + 2) * TILE;
                platforms.add(new Rectangle((start - 1) * TILE, rim - 92, pw, PLATFORM_THICKNESS));
            }
        }

        // Floating ledges along the way
        int x = 420;
        while (x < arenaX - 220) {
            int pw = 80 + r.nextInt(5) * TILE;
            if (r.nextDouble() < 0.55 && !overlapsPlatform(x, pw)) {
                int ground = highestTop(x, x + pw);
                platforms.add(new Rectangle(x, ground - (84 + r.nextInt(4) * 12), pw, PLATFORM_THICKNESS));
            }
            x += pw + 170 + r.nextInt(220);
        }

        // Rocks, plants and crystals along the ground (not in the pools or the arena's middle)
        for (int dx = 50; dx < width - 40; dx += 34 + r.nextInt(70)) {
            if (!pool[col(dx)] && (dx < arenaX + 40 || dx > arenaX + ARENA_WIDTH - 120)) {
                decor.add(new int[]{dx, r.nextInt(3), 1 + r.nextInt(3), r.nextInt(1 << 16)});
            }
        }
    }

    private boolean overlapsPlatform(int x, int w) {
        for (Rectangle p : platforms) {
            if (x < p.x + p.width + 60 && x + w + 60 > p.x) {
                return true;
            }
        }
        return false;
    }

    /** The highest ground (smallest y) between two x positions. */
    int highestTop(int x0, int x1) {
        int best = Integer.MAX_VALUE;
        for (int x = x0; x <= x1; x += TILE) {
            best = Math.min(best, topAt(x));
        }
        return best;
    }

    int col(double x) {
        return Math.max(0, Math.min(columns - 1, (int) Math.floor(x / TILE)));
    }

    /** The top of the solid ground at x (a pool's floor in a pool). */
    int topAt(double x) {
        return top[col(x)];
    }

    boolean poolAt(double x) {
        return pool[col(x)];
    }

    /** The surface of the hazard at x (only meaningful in a pool). */
    int liquidAt(double x) {
        return liquid[col(x)];
    }

    /** True if a box dips into a hazard pool. */
    boolean inPool(Rectangle r) {
        for (int x = r.x + 2; x < r.x + r.width - 1; x += 6) {
            if (poolAt(x) && r.y + r.height > liquidAt(x) + 2) {
                return true;
            }
        }
        return false;
    }

    /**
     * Somewhere a body w wide can stand near x: none of it over a pool, and no wall through
     * it (the ground under it is level to within a step). Returns its left edge.
     */
    int safeSpot(double x, int w) {
        for (int d = 0; d < width; d += TILE / 2) {
            for (int side = 1; side >= -1; side -= 2) {
                double tx = x + side * d;
                if (tx >= leftLimit && tx + w <= width && standable(tx, w)) {
                    return (int) Math.round(tx);
                }
            }
        }
        return safeX(x);
    }

    /** True if a body w wide at x stands on solid, level-enough ground. */
    boolean standable(double x, int w) {
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        for (double cx = x; ; cx = Math.min(cx + 4, x + w - 1)) {
            if (poolAt(cx)) {
                return false;
            }
            low = Math.min(low, topAt(cx));
            high = Math.max(high, topAt(cx));
            if (cx >= x + w - 1) {
                break;
            }
        }
        return high - low <= STEP;
    }

    /** Somewhere safe to stand near x: the nearest column that is not a pool. */
    int safeX(double x) {
        int c = col(x);
        for (int d = 0; d < columns; d++) {
            if (c - d >= 0 && !pool[c - d]) {
                return (c - d) * TILE + 2;
            }
            if (c + d < columns && !pool[c + d]) {
                return (c + d) * TILE + 2;
            }
        }
        return 40;
    }
}
