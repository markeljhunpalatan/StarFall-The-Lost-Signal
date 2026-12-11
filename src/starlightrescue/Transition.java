package starlightrescue;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.Random;

/**
 * An animation that plays when the game moves from one screen to another.
 *
 * It lasts a set number of ticks. In the first part (the "cover") the screen you left is
 * still shown while the effect hides it; then the new screen is revealed. While the old
 * screen is being covered, the new one waits and the keys and mouse do nothing, so you
 * never act on a screen you cannot see yet.
 *
 * Each kind of transition draws itself in its own way (the subclasses below), and
 * forChange() picks the right one for each change of screen. Transitions.java plays them.
 */
abstract class Transition {

    static final int W = GamePanel.SCREEN_WIDTH;
    static final int H = GamePanel.SCREEN_HEIGHT;

    /** How long it lasts, in ticks (60 ticks = 1 second). */
    final int length;

    /** How many of those ticks hide the old screen before the new one shows (0 = it shows at once). */
    final int coverTicks;

    Transition(int length, int coverTicks) {
        this.length = length;
        this.coverTicks = coverTicks;
    }

    /**
     * Draws one frame of the effect over the new screen, which has already been painted.
     *
     * @param before the last picture of the screen you left
     * @param tick   how far it has got: 0 up to length - 1
     */
    abstract void draw(Graphics2D g, BufferedImage before, int tick);

    /** The sound it starts with, or null for none. */
    SoundManager.Sfx sound() {
        return null;
    }

    // ===============================================================
    // WHICH TRANSITION FOR WHICH CHANGE
    // ===============================================================

    /** The transition to play when the screen changes from one state to another, or null to cut straight over. */
    static Transition forChange(GamePanel.GameState from, GamePanel.GameState to) {
        return forChange(from, to, null);
    }

    /**
     * The same, knowing the scenery of the screen you are going to (null if it doesn't matter):
     * going into the wormhole's mission, the wormhole swallows the screen you left.
     */
    static Transition forChange(GamePanel.GameState from, GamePanel.GameState to, SpaceBackground.Scene scene) {

        if (from == to || from == GamePanel.GameState.PAUSED || to == GamePanel.GameState.PAUSED) {
            return null;                        // pausing has to be instant
        }

        // The opening story fades to black as the title screen rises out of it,
        // and the screen fades to black for the level 10 and fully-upgraded cinematics (they fade in by themselves)
        if ((from == GamePanel.GameState.STORY && to == GamePanel.GameState.OPENING)
                || to == GamePanel.GameState.ASCENSION || to == GamePanel.GameState.SHOWCASE) {
            return new FadeOut();
        }

        // These play their own animation, so nothing is put in front of them
        switch (to) {
            case OPENING:
            case LAUNCH:
            case WARP:
            case FINALE:
            case TAKEOFF:
            case GAME_OVER:
            case MISSION_COMPLETE:
                return null;
            default:
                break;
        }
        if (from == GamePanel.GameState.OPENING || from == GamePanel.GameState.LAUNCH) {
            return null;                        // the title screen flies into the lobby by itself
        }
        if (from == GamePanel.GameState.TITLE_CARD && to == GamePanel.GameState.PLAYING) {
            return null;                        // the title card opens into the battle by itself
        }

        // Into the wormhole's mission: the wormhole swallows the screen you left
        if (scene == SpaceBackground.Scene.WORMHOLE && to == GamePanel.GameState.TITLE_CARD) {
            return new Swallow(SpaceBackground.WORMHOLE_X, SpaceBackground.WORMHOLE_Y, SpaceBackground.WORMHOLE_R);
        }

        int fromDepth = menuDepth(from);
        int toDepth = menuDepth(to);

        // From one menu to another: the old one breaks into pixels and fades away.
        // The radar is a menu too: opening it is not a jump yet (the jump comes when you launch,
        // so it plays once, not once to reach the radar and again to leave it)
        if (fromDepth >= 0 && toDepth >= 0 && (sameGroup(from, to) || to == GamePanel.GameState.RADAR)) {
            return new Pixelate(toDepth >= fromDepth);
        }

        // Starting a run from the menus: a jump to hyperspace
        if (fromDepth >= 0 && (to == GamePanel.GameState.TITLE_CARD
                || to == GamePanel.GameState.STORY)) {
            return new HyperJump();
        }

        // Everything else (results, story, the upgrade station between fights, landing...)
        return new DiamondWipe();
    }

    /** How deep a menu is (the lobby is 0), or -1 if the state is not a menu. Going deeper zooms in. */
    private static int menuDepth(GamePanel.GameState state) {

        switch (state) {
            case MENU:
            case RADAR:
                return 0;
            case MODE_SELECT:
            case SETTINGS:
            case INSTRUCTIONS:
            case ACHIEVEMENTS:
            case PROGRESS:
            case UPGRADE:
            case SCAN:
                return 1;
            case PAINT_SHOP:
            case DIFFICULTY_SELECT:
            case CONTROLS:
            case OUTFIT:
                return 2;
            default:
                return -1;
        }
    }

    /** The lobby's menus are one group, the Expedition's (radar, scan, outfit) another. */
    private static boolean sameGroup(GamePanel.GameState a, GamePanel.GameState b) {
        return isExpeditionMenu(a) == isExpeditionMenu(b);
    }

    private static boolean isExpeditionMenu(GamePanel.GameState state) {
        return state == GamePanel.GameState.RADAR
            || state == GamePanel.GameState.SCAN
            || state == GamePanel.GameState.OUTFIT;
    }

    // ===============================================================
    // HELPERS
    // ===============================================================

    /** 0 to 1, fast at first and gentle at the end. */
    static double easeOut(double t) {
        double u = 1.0 - t;
        return 1.0 - u * u * u;
    }

    static double clamp(double v) {
        return Math.max(0.0, Math.min(1.0, v));
    }

    // ===============================================================
    // 0. FADE OUT: from the opening story to the title screen
    // ===============================================================

    /** The screen you left fades slowly away over the new one (the title screen rises from black under it). */
    static final class FadeOut extends Transition {

        FadeOut() {
            super(36, 0);
        }

        @Override
        void draw(Graphics2D g, BufferedImage before, int tick) {
            double t = (tick + 1) / (double) length;
            Graphics2D d = (Graphics2D) g.create();
            d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) clamp(1.0 - easeOut(t))));
            d.drawImage(before, 0, 0, null);
            d.dispose();
        }
    }

    // ===============================================================
    // 1. PIXELATE: between menus
    // ===============================================================

    /**
     * The old menu breaks up into ever bigger pixels and fades out over the new one. Going
     * deeper into the menus it also grows a little (as if you move in), going back it shrinks.
     */
    static final class Pixelate extends Transition {

        private static final int MAX_BLOCK = 24;        // the biggest pixels, at the end
        private static BufferedImage small;             // the shrunken copy (shared: one is enough)

        private final boolean forward;

        Pixelate(boolean forward) {
            super(18, 0);
            this.forward = forward;
        }

        @Override
        void draw(Graphics2D g, BufferedImage before, int tick) {

            double e = easeOut((tick + 1) / (double) length);
            int block = 1 + (int) Math.round(e * (MAX_BLOCK - 1));
            float alpha = (float) (1.0 - e);
            double zoom = forward ? 1.0 + 0.08 * e : 1.0 - 0.06 * e;

            // Shrink the old picture so each block becomes one pixel...
            if (small == null) {
                small = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
            }
            int sw = (W + block - 1) / block;
            int sh = (H + block - 1) / block;
            Graphics2D s = small.createGraphics();
            s.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            s.drawImage(before, 0, 0, sw, sh, null);
            s.dispose();

            // ...then stretch it back up with hard edges, fading
            int dw = (int) Math.round(W * zoom);
            int dh = (int) Math.round(H * zoom);
            int dx = (W - dw) / 2;
            int dy = (H - dh) / 2;
            Graphics2D d = (Graphics2D) g.create();
            d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
            d.drawImage(small, dx, dy, dx + dw, dy + dh, 0, 0, sw, sh, null);
            d.dispose();
        }
    }

    // ===============================================================
    // 2. HYPER JUMP: starting a run
    // ===============================================================

    /**
     * Pressing PLAY: a quick burst of hyperspace over the new screen. The menu you left
     * rushes towards you and fades, stars streak out from the middle, and a white flash
     * dies away. It hides nothing: the new screen (the title card, the story, the radar)
     * starts at once and the keys work straight away, so PLAY never feels slow.
     */
    static final class HyperJump extends Transition {

        private static final int STREAKS = 110;
        private static final Color FLASH = new Color(232, 246, 255);

        private final double[] angle = new double[STREAKS];
        private final double[] start = new double[STREAKS];     // how far from the centre each streak begins
        private final double[] reach = new double[STREAKS];     // how long it can grow
        private final boolean[] tinted = new boolean[STREAKS];  // a few are cyan instead of white

        HyperJump() {
            super(24, 0);
            Random random = new Random();
            for (int i = 0; i < STREAKS; i++) {
                angle[i] = random.nextDouble() * Math.PI * 2;
                start[i] = 20 + random.nextDouble() * 220;
                reach[i] = 60 + random.nextDouble() * 260;
                tinted[i] = random.nextInt(4) == 0;
            }
        }

        @Override
        SoundManager.Sfx sound() {
            return SoundManager.Sfx.BOOST;
        }

        @Override
        void draw(Graphics2D g, BufferedImage before, int tick) {

            double t = (tick + 1) / (double) length;
            Graphics2D d = (Graphics2D) g.create();
            d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            // The menu you left rushes towards you and is gone within the first half
            double gone = easeOut(clamp(t * 2.2));
            if (gone < 1.0) {
                double zoom = 1.0 + 0.5 * gone;
                int dw = (int) Math.round(W * zoom);
                int dh = (int) Math.round(H * zoom);
                d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) (1.0 - gone)));
                d.drawImage(before, (W - dw) / 2, (H - dh) / 2, dw, dh, null);
                d.setComposite(AlphaComposite.SrcOver);
            }

            // The stars keep flying outwards as they fade, so nothing ever stands still
            drawStreaks(d, 0.5 + 1.3 * easeOut(t), 1.0 - t);

            // A bright flash at the jump, dying away fast
            double flash = 0.7 * (1.0 - t) * (1.0 - t) * (1.0 - t);
            d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) clamp(flash)));
            d.setColor(FLASH);
            d.fillRect(0, 0, W, H);
            d.dispose();
        }

        /** Lines shooting out from the middle. speed: how far out they are (they grow with it); fade: 1 (bright) to 0. */
        private void drawStreaks(Graphics2D d, double speed, double fade) {

            if (fade <= 0) {
                return;
            }
            double cx = W / 2.0;
            double cy = H / 2.0;
            int alpha = (int) (255 * clamp(fade));
            Color white = new Color(255, 255, 255, alpha);
            Color cyan = new Color(UI.CYAN.getRed(), UI.CYAN.getGreen(), UI.CYAN.getBlue(), alpha);
            BasicStroke thin = new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
            BasicStroke thick = new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
            for (int i = 0; i < STREAKS; i++) {
                double r1 = start[i] * (0.4 + speed);
                double r2 = r1 + 8 + reach[i] * Math.min(1.0, speed);
                double cos = Math.cos(angle[i]);
                double sin = Math.sin(angle[i]);
                d.setColor(tinted[i] ? cyan : white);
                d.setStroke(tinted[i] ? thick : thin);
                d.drawLine((int) (cx + cos * r1), (int) (cy + sin * r1), (int) (cx + cos * r2), (int) (cy + sin * r2));
            }
        }
    }

    // ===============================================================
    // 3. DIAMOND WIPE: every other change of screen
    // ===============================================================

    /**
     * A wave of dark pixel diamonds sweeps from the top-left corner and covers the old
     * screen, then sweeps on and shrinks away to show the new one. Their edges glow cyan
     * while they grow, like the front of the wave.
     */
    static final class DiamondWipe extends Transition {

        private static final int TILE = 50;             // 16 x 12 diamonds
        private static final double SPREAD = 0.5;       // how much of each half the sweep takes to cross the screen

        DiamondWipe() {
            super(40, 20);
        }

        @Override
        void draw(Graphics2D g, BufferedImage before, int tick) {

            boolean covering = tick < coverTicks;
            double phase = covering
                ? (tick + 1) / (double) coverTicks
                : (tick - coverTicks + 1) / (double) (length - coverTicks);

            if (covering) {
                g.drawImage(before, 0, 0, null);      // the new screen stays hidden until the screen is covered
            }

            Graphics2D d = (Graphics2D) g.create();
            d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);  // crisp pixel edges
            d.setStroke(new BasicStroke(2f));

            int cols = W / TILE;
            int rows = H / TILE;
            int far = cols + rows - 2;
            Polygon diamond = new Polygon(new int[4], new int[4], 4);

            for (int row = 0; row < rows; row++) {
                for (int col = 0; col < cols; col++) {

                    double delay = (col + row) / (double) far * SPREAD;
                    double p = clamp((phase - delay) / (1.0 - SPREAD));
                    double size = covering ? p : 1.0 - p;
                    if (size <= 0) {
                        continue;
                    }

                    // A diamond this big (centre to corner = one tile) covers its square completely
                    int r = (int) Math.ceil(size * TILE);
                    int cx = col * TILE + TILE / 2;
                    int cy = row * TILE + TILE / 2;
                    diamond.xpoints[0] = cx;
                    diamond.ypoints[0] = cy - r;
                    diamond.xpoints[1] = cx + r;
                    diamond.ypoints[1] = cy;
                    diamond.xpoints[2] = cx;
                    diamond.ypoints[2] = cy + r;
                    diamond.xpoints[3] = cx - r;
                    diamond.ypoints[3] = cy;
                    diamond.invalidate();

                    d.setColor(UI.DARK);
                    d.fillPolygon(diamond);
                    if (size < 1.0) {
                        int glow = (int) (220 * (1.0 - size));
                        d.setColor(new Color(UI.CYAN.getRed(), UI.CYAN.getGreen(), UI.CYAN.getBlue(), glow));
                        d.drawPolygon(diamond);
                    }
                }
            }
            d.dispose();
        }
    }

    // ===============================================================
    // 4. SWALLOW: into the wormhole's mission
    // ===============================================================

    /**
     * The screen you left is swallowed by the wormhole: it swirls round and pours into the
     * wormhole's throat (where the wormhole waits on the title card), faster and faster, the
     * middle spinning most, until it is gone. Then the throat flashes and a ring of light
     * rolls out over the new screen. It hides nothing: the new screen shows round the edges
     * from the start, and the keys work at once.
     *
     * The swirl is worked out pixel by pixel at half size. Everything that depends only on the
     * distance from the wormhole (how far in a pixel has been pulled, how far it has turned,
     * how faint it is) is worked out once per frame for each whole distance, so each pixel
     * only looks those up.
     */
    static final class Swallow extends Transition {

        private static final int SW = W / 2;
        private static final int SH = H / 2;
        private static final int REACH = 1000;           // the longest distance in the tables
        private static final double SWALLOW_SHARE = 0.78;   // the swirl takes this much of the transition, the flash the rest
        private static final Color FLASH = new Color(225, 235, 255);
        private static final Color RING = new Color(170, 140, 255);

        private final double cx;
        private final double cy;
        private final double hole;                       // the wormhole's radius
        private final double farthest;                   // from the wormhole to the farthest corner

        private int[] old;                               // the screen you left, at half size
        private final int[] out = new int[SW * SH];
        private final BufferedImage frame = new BufferedImage(SW, SH, BufferedImage.TYPE_INT_ARGB);
        private final double[] turnCos = new double[REACH + 1];
        private final double[] turnSin = new double[REACH + 1];
        private final double[] from = new double[REACH + 1];
        private final int[] alpha = new int[REACH + 1];
        private final double[] light = new double[REACH + 1];

        Swallow(double cx, double cy, double hole) {
            super(64, 0);
            this.cx = cx;
            this.cy = cy;
            this.hole = hole;
            double far = 0;
            for (double[] c : new double[][]{{0, 0}, {W, 0}, {0, H}, {W, H}}) {
                far = Math.max(far, Math.hypot(c[0] - cx, c[1] - cy));
            }
            this.farthest = far;
        }

        @Override
        SoundManager.Sfx sound() {
            return SoundManager.Sfx.WORMHOLE_ENTER;
        }

        @Override
        void draw(Graphics2D g, BufferedImage before, int tick) {

            double t = (tick + 1) / (double) length;
            double gone = clamp(t / SWALLOW_SHARE);
            Graphics2D d = (Graphics2D) g.create();
            d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            if (gone < 1.0) {
                swirl(before, gone);
                d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                d.drawImage(frame, 0, 0, W, H, null);
            }

            // The throat glows brighter as the screen pours in, and flashes as the last of it goes
            double flash = (t < SWALLOW_SHARE) ? 0.5 * gone * gone : 1.0 - (t - SWALLOW_SHARE) / (1.0 - SWALLOW_SHARE);
            float glow = (float) (hole * 3.2);
            d.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), glow, new float[]{0f, 0.35f, 1f},
                new Color[]{new Color(255, 255, 255, (int) (235 * clamp(flash))), new Color(180, 160, 255, (int) (120 * clamp(flash))), new Color(120, 80, 255, 0)}));
            d.fill(new Ellipse2D.Double(cx - glow, cy - glow, glow * 2, glow * 2));

            // Then a ring of light rolls out over the new screen
            if (t > SWALLOW_SHARE - 0.06) {
                double k = clamp((t - (SWALLOW_SHARE - 0.06)) / (1.0 - SWALLOW_SHARE + 0.06));
                double rr = hole + easeOut(k) * farthest;
                int a = (int) (230 * (1 - k));
                d.setStroke(new BasicStroke(18f));
                d.setColor(new Color(RING.getRed(), RING.getGreen(), RING.getBlue(), a / 4));
                d.draw(new Ellipse2D.Double(cx - rr, cy - rr, rr * 2, rr * 2));
                d.setStroke(new BasicStroke(2.5f));
                d.setColor(new Color(FLASH.getRed(), FLASH.getGreen(), FLASH.getBlue(), a));
                d.draw(new Ellipse2D.Double(cx - rr, cy - rr, rr * 2, rr * 2));
            }
            d.dispose();
        }

        /** Works out this frame of the old screen pouring into the wormhole (into "frame"). gone: 0 to 1. */
        private void swirl(BufferedImage before, double gone) {

            if (old == null) {
                BufferedImage small = new BufferedImage(SW, SH, BufferedImage.TYPE_INT_RGB);
                Graphics2D s = small.createGraphics();
                s.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                s.drawImage(before, 0, 0, SW, SH, null);
                s.dispose();
                old = small.getRGB(0, 0, SW, SH, null, 0, SW);
            }

            // For each distance from the wormhole: where its pixels come from, how far they have
            // turned, how faint they are (fading into the throat) and how dark (stretched thin)
            double pull = farthest * 1.04 * Math.pow(gone, 1.6);
            double spin = 7.0 * Math.pow(gone, 1.5);
            double end = 1.0 - clampSmooth(0.85, 1.0, gone);
            for (int r = 0; r <= REACH; r++) {
                double turn = spin * Math.exp(-r / 240.0) + 1.1 * gone;
                turnCos[r] = Math.cos(turn);
                turnSin[r] = Math.sin(turn);
                from[r] = r + pull;
                alpha[r] = (int) (255 * end * clampSmooth(hole * 0.6, hole * 1.6, r));
                light[r] = 0.35 + 0.65 * clampSmooth(hole, hole * 4, r);
            }

            for (int y = 0; y < SH; y++) {
                double dy = y * 2 + 1 - cy;
                for (int x = 0; x < SW; x++) {
                    double dx = x * 2 + 1 - cx;
                    double dist = Math.sqrt(dx * dx + dy * dy);
                    int r = Math.min(REACH, (int) dist);
                    int i = y * SW + x;
                    if (alpha[r] <= 0 || dist < 0.5) {
                        out[i] = 0;
                        continue;
                    }
                    double ux = dx / dist;
                    double uy = dy / dist;
                    double sx = cx + (ux * turnCos[r] - uy * turnSin[r]) * from[r];
                    double sy = cy + (ux * turnSin[r] + uy * turnCos[r]) * from[r];
                    int px = (int) (sx / 2);
                    int py = (int) (sy / 2);
                    if (sx < 0 || sy < 0 || px >= SW || py >= SH) {
                        out[i] = 0;                       // nothing comes from beyond the old screen
                        continue;
                    }
                    int c = old[py * SW + px];
                    double l = light[r];
                    int red = (int) (((c >> 16) & 255) * l);
                    int green = (int) (((c >> 8) & 255) * l);
                    int blue = (int) ((c & 255) * l);
                    out[i] = (alpha[r] << 24) | (red << 16) | (green << 8) | blue;
                }
            }
            frame.setRGB(0, 0, SW, SH, out, 0, SW);
        }

        private static double clampSmooth(double edge0, double edge1, double v) {
            double k = clamp((v - edge0) / (edge1 - edge0));
            return k * k * (3 - 2 * k);
        }
    }
}
