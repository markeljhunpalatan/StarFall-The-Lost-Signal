package starlightrescue;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The skies of the space battles, painted once and kept, so each frame only copies a picture
 * (see SpaceBackground). Each mode has its own look:
 *
 *   LANDMARKS (Adventure) - a quieter sky with something to see on each mission: the Sun and
 *               the Moon, a ringed giant planet, a red giant star with the alien fleet, gas
 *               spiralling into the wormhole
 *   NEBULA (Level mode, and Expedition flights) - great clouds of glowing gas with dark dust
 *               lanes; on an Expedition, in the colours of the planet you left
 *   GALAXY (Hardcore) - the band of our galaxy across the sky, thick with stars, and a far galaxy
 *
 * Each scene keeps its own colours: blue near the Earth, violet in deep space, crimson round
 * the mothership, cyan at the wormhole, amber at the black hole.
 *
 * Painting a sky takes about a tenth of a second, so it is never done in the middle of a
 * frame: the skies are painted on a background thread (most of them while you are still in
 * the lobby), and until one is ready the plain sky is shown.
 */
final class SkyArt {

    enum Style { NEBULA, GALAXY, LANDMARKS }

    private static final int W = GamePanel.SCREEN_WIDTH;
    private static final int H = GamePanel.SCREEN_HEIGHT;

    /** A mission's colours: the sky from top to bottom, two gas colours and an accent. */
    private static final class Theme {
        final Color top;
        final Color bottom;
        final Color gas1;
        final Color gas2;
        final Color accent;
        final int seed;

        Theme(Color top, Color bottom, Color gas1, Color gas2, Color accent, int seed) {
            this.top = top;
            this.bottom = bottom;
            this.gas1 = gas1;
            this.gas2 = gas2;
            this.accent = accent;
            this.seed = seed;
        }

        /** The colours of a scene; on an Expedition flight, those of the planet you left (null = Earth). */
        static Theme of(SpaceBackground.Scene scene, Planet leftBehind) {
            if (scene == SpaceBackground.Scene.ALIEN_SPACE && leftBehind != null) {
                Color hazard = leftBehind.hazard();
                Color creature = leftBehind.creature();
                // A little darker than the planet itself, so bright worlds don't drown out the aliens
                return new Theme(UI.mix(hazard, Color.BLACK, 0.95), UI.mix(creature, Color.BLACK, 0.9),
                                 UI.mix(hazard, Color.BLACK, 0.25), UI.mix(creature, Color.BLACK, 0.25),
                                 UI.mix(hazard, Color.WHITE, 0.35), (leftBehind.name.hashCode() & 0xffff) + 101);
            }
            switch (scene) {
                case DEFAULT:
                    return new Theme(new Color(4, 5, 16), new Color(10, 8, 26), new Color(70, 90, 210),
                                     new Color(120, 160, 255), new Color(255, 200, 150), 71);
                case BLACK_HOLE:
                    return new Theme(new Color(3, 2, 10), new Color(10, 4, 16), new Color(124, 50, 160),
                                     new Color(200, 112, 50), new Color(255, 190, 110), 89);
                case ALIEN_SPACE:
                    // Leaving the Earth: its blue seas and green lands
                    return new Theme(new Color(3, 8, 22), new Color(6, 12, 28), new Color(36, 100, 200),
                                     new Color(40, 150, 110), new Color(255, 206, 140), 61);
                case DEEP_SPACE:
                    return new Theme(new Color(5, 4, 18), new Color(12, 6, 30), new Color(118, 52, 200),
                                     new Color(40, 90, 214), new Color(214, 84, 176), 21);
                case MOTHERSHIP:
                    return new Theme(new Color(10, 3, 14), new Color(22, 5, 20), new Color(176, 30, 76),
                                     new Color(134, 38, 160), new Color(244, 124, 52), 37);
                case WORMHOLE:
                    return new Theme(new Color(4, 6, 22), new Color(12, 8, 38), new Color(46, 168, 224),
                                     new Color(112, 70, 232), new Color(206, 232, 255), 53);
                default:
                    return new Theme(new Color(3, 8, 22), new Color(6, 12, 30), new Color(40, 92, 196),
                                     new Color(28, 150, 170), new Color(255, 196, 128), 11);
            }
        }
    }

    // ---------------------------------------------------------------
    // THE FAR SKY (painted once per mission and look, then kept)
    // ---------------------------------------------------------------

    // The painted skies. Planets' skies come and go on an Expedition, so only the last few are kept.
    private static final Map<String, BufferedImage> SKIES = new LinkedHashMap<String, BufferedImage>(16, 0.75f, true) {
        private static final long serialVersionUID = 1L;
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, BufferedImage> eldest) {
            return size() > 14;
        }
    };
    private static final Set<String> PAINTING = new HashSet<>();
    private static final ExecutorService PAINTER = Executors.newSingleThreadExecutor(job -> {
        Thread t = new Thread(job, "sky-painter");
        t.setDaemon(true);
        return t;
    });

    private static String key(SpaceBackground.Scene scene, Style style, Planet leftBehind) {
        String place = (scene == SpaceBackground.Scene.ALIEN_SPACE && leftBehind != null) ? "planet:" + leftBehind.name : scene.name();
        return place + "/" + style;
    }

    /** The sky, painting it here and now if it isn't ready (for tests and pictures; the game uses ready). */
    static BufferedImage far(SpaceBackground.Scene scene, Style style, Planet leftBehind) {
        String key = key(scene, style, leftBehind);
        synchronized (SKIES) {
            BufferedImage img = SKIES.get(key);
            if (img != null) {
                return img;
            }
        }
        BufferedImage img = paint(scene, style, leftBehind);
        synchronized (SKIES) {
            SKIES.put(key, img);
        }
        return img;
    }

    /** The sky if it is painted; if not, null, and it starts being painted on the background thread. */
    static BufferedImage ready(SpaceBackground.Scene scene, Style style, Planet leftBehind) {
        String key = key(scene, style, leftBehind);
        synchronized (SKIES) {
            BufferedImage img = SKIES.get(key);
            if (img != null || !PAINTING.add(key)) {
                return img;
            }
        }
        PAINTER.execute(() -> {
            far(scene, style, leftBehind);
            synchronized (SKIES) {
                PAINTING.remove(key);
            }
        });
        return null;
    }

    /** Paints the skies of the Adventure missions, the Levels and Hardcore ahead of time (from the lobby). */
    static void prepare() {
        SpaceBackground.Scene[] adventure = {SpaceBackground.Scene.EARTH, SpaceBackground.Scene.DEEP_SPACE,
                                             SpaceBackground.Scene.MOTHERSHIP, SpaceBackground.Scene.WORMHOLE};
        for (SpaceBackground.Scene s : adventure) {
            ready(s, Style.LANDMARKS, null);
        }
        ready(SpaceBackground.Scene.EARTH, Style.NEBULA, null);
        ready(SpaceBackground.Scene.DEEP_SPACE, Style.NEBULA, null);
        ready(SpaceBackground.Scene.BLACK_HOLE, Style.NEBULA, null);
        ready(SpaceBackground.Scene.DEFAULT, Style.GALAXY, null);
        ready(SpaceBackground.Scene.ALIEN_SPACE, Style.NEBULA, null);
    }

    private static BufferedImage paint(SpaceBackground.Scene scene, Style style, Planet leftBehind) {

        Theme t = Theme.of(scene, leftBehind);
        int[] px = new int[(W / 2) * (H / 2)];

        // The gas, worked out pixel by pixel at half size (it is soft, so it scales up well)
        for (int y = 0; y < H / 2; y++) {
            for (int x = 0; x < W / 2; x++) {
                double[] c = sky(t, y * 2.0 / H);
                switch (style) {
                    case NEBULA:    nebulaGas(c, t, x * 2, y * 2); break;
                    case GALAXY:    galaxyGas(c, t, scene, x * 2, y * 2); break;
                    default:        quietGas(c, t, scene, x * 2, y * 2); break;
                }
                px[y * (W / 2) + x] = rgb(c);
            }
        }

        BufferedImage half = new BufferedImage(W / 2, H / 2, BufferedImage.TYPE_INT_RGB);
        half.setRGB(0, 0, W / 2, H / 2, px, 0, W / 2);

        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(half, 0, 0, W, H, null);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        Random r = new Random(t.seed * 7919L + style.ordinal());

        // Stars, at full size: thicker where the gas (or the galaxy's band) is
        int count = (style == Style.GALAXY) ? 2600 : (style == Style.NEBULA ? 900 : 700);
        for (int i = 0; i < count; i++) {
            double sx = r.nextDouble() * W;
            double sy = r.nextDouble() * H;
            if (style == Style.GALAXY && r.nextDouble() > 0.12 + 0.88 * band(scene, sx, sy)) {
                continue;
            }
            int b = 70 + r.nextInt(150);
            Color tint = starTint(r);
            g.setColor(new Color(scale(tint.getRed(), b), scale(tint.getGreen(), b), scale(tint.getBlue(), b)));
            g.fillRect((int) sx, (int) sy, 1, 1);
        }

        // Some brighter stars with a soft glow
        for (int i = 0; i < 26; i++) {
            glowStar(g, r.nextDouble() * W, r.nextDouble() * H, 2 + r.nextDouble() * 3, starTint(r), 150);
        }

        // The scene's own sights
        switch (style) {
            case GALAXY:
                boolean low = scene == SpaceBackground.Scene.WORMHOLE || scene == SpaceBackground.Scene.DEFAULT;
                spiralGalaxy(g, scene == SpaceBackground.Scene.MOTHERSHIP ? 150 : 660, low ? 470 : 120,
                             70, 0.38, 0.5 + t.seed, UI.mix(t.gas2, Color.WHITE, 0.3), new Random(t.seed + 3));
                break;
            case LANDMARKS:
                landmark(g, scene, t);
                break;
            default:
                break;
        }

        // A few bright stars with spikes of light
        for (int i = 0; i < 4; i++) {
            spikedStar(g, 40 + r.nextDouble() * (W - 80), 40 + r.nextDouble() * (H - 120), 7 + r.nextDouble() * 6, starTint(r), 1.0);
        }

        g.dispose();
        return img;
    }

    /** The plain sky colour, top to bottom. */
    private static double[] sky(Theme t, double v) {
        return new double[]{
            t.top.getRed() + (t.bottom.getRed() - t.top.getRed()) * v,
            t.top.getGreen() + (t.bottom.getGreen() - t.top.getGreen()) * v,
            t.top.getBlue() + (t.bottom.getBlue() - t.top.getBlue()) * v
        };
    }

    /** NEBULA: big wisps of gas (noise bent by noise), two colours with the accent in the brightest parts, and dark dust lanes. */
    private static void nebulaGas(double[] c, Theme t, int x, int y) {

        double u = x / (double) W * 1.33;
        double v = y / (double) W * 1.33;
        double q = PlanetArt.fbm(u, v, 2, 4, t.seed + 1);
        double w = PlanetArt.fbm(u + 0.7 * q, v + 0.7 * q, 3, 6, t.seed);
        double gas = smooth(0.42, 0.8, w);

        // Most of the gas lies in a broad band across the sky, so part of it stays dark
        double d = (y - (H * 0.62 - (x - W / 2.0) * 0.45)) / H;
        gas *= 0.25 + 0.75 * Math.exp(-(d * d) / 0.09);

        double mixC = PlanetArt.fbm(u, v, 2, 3, t.seed + 9);
        double hot = smooth(0.66, 0.9, w);
        double dust = smooth(0.52, 0.72, PlanetArt.fbm(u * 1.6 + 3, v * 1.6, 4, 5, t.seed + 3)) * gas;

        for (int k = 0; k < 3; k++) {
            double gasC = channel(t.gas1, k) + (channel(t.gas2, k) - channel(t.gas1, k)) * mixC;
            double add = gasC * gas * 0.62 + channel(t.accent, k) * hot * 0.38;
            c[k] = (c[k] + add) * (1 - 0.7 * dust);
        }
    }

    /** GALAXY: a glowing band across the sky, warmer at its heart, split by a dark lane of dust. */
    private static void galaxyGas(double[] c, Theme t, SpaceBackground.Scene scene, int x, int y) {

        double u = x / (double) W * 1.33;
        double v = y / (double) W * 1.33;
        double glow = band(scene, x, y);
        double texture = 0.45 + 0.55 * PlanetArt.fbm(u, v, 4, 5, t.seed);
        double wobble = (PlanetArt.fbm(u * 1.5, v * 1.5, 3, 4, t.seed + 5) - 0.5) * 0.05;
        double lane = Math.exp(-sq(signedBand(scene, x, y) - 0.012 - wobble) / 0.0006)
                      * (0.35 + 0.65 * PlanetArt.fbm(u * 3, v * 3, 3, 5, t.seed + 4));
        double along = alongBand(scene, x, y);
        double heart = Math.exp(-sq(along - 0.35) / 0.05);
        double faint = smooth(0.5, 0.85, PlanetArt.fbm(u, v, 2, 5, t.seed + 7)) * 0.25;

        for (int k = 0; k < 3; k++) {
            double cool = channel(UI.mix(t.gas2, Color.WHITE, 0.35), k);
            double warm = channel(new Color(255, 214, 168), k);
            double light = cool + (warm - cool) * heart;
            double add = light * glow * texture * 0.42 + channel(t.gas1, k) * faint;
            c[k] = (c[k] + add) * (1 - 0.6 * lane);
        }
    }

    /** LANDMARKS: only faint gas, so the sights stand out (and gas spiralling into the wormhole). */
    private static void quietGas(double[] c, Theme t, SpaceBackground.Scene scene, int x, int y) {

        double u = x / (double) W * 1.33;
        double v = y / (double) W * 1.33;
        double w = PlanetArt.fbm(u + 0.4 * PlanetArt.fbm(u, v, 2, 3, t.seed + 1), v, 3, 6, t.seed);
        double gas = smooth(0.48, 0.85, w) * 0.5;
        double mixC = PlanetArt.fbm(u, v, 2, 3, t.seed + 9);

        double swirl = 0;
        if (scene == SpaceBackground.Scene.WORMHOLE) {
            // Arms of gas curling in toward the wormhole at the right
            double dx = x - 790.0;
            double dy = (y - 310.0) * 1.25;
            double rr = Math.hypot(dx, dy) / W;
            double theta = Math.atan2(dy, dx);
            double arms = 0.5 + 0.5 * Math.cos(3 * theta + 10 * Math.log(rr + 0.03) + 4 * w);
            swirl = Math.pow(arms, 3) * Math.exp(-rr * 2.4) * (0.5 + 0.5 * w);
        }

        for (int k = 0; k < 3; k++) {
            double gasC = channel(t.gas1, k) + (channel(t.gas2, k) - channel(t.gas1, k)) * mixC;
            double spiral = channel(t.gas1, k) + (channel(t.gas2, k) - channel(t.gas1, k)) * Math.min(1, swirl * 2);
            c[k] += gasC * gas * 0.5 + spiral * swirl * 0.9;
        }
    }

    // Where the galaxy's band runs for each mission: a line through (bx, by) at this slope
    private static double signedBand(SpaceBackground.Scene scene, double x, double y) {
        double slope;
        double by;
        switch (scene) {
            case DEFAULT:    slope = 0.32;  by = 0.46; break;
            case DEEP_SPACE: slope = -0.18; by = 0.42; break;
            case MOTHERSHIP: slope = 0.5;   by = 0.5;  break;
            case WORMHOLE:   slope = -0.05; by = 0.55; break;
            default:         slope = -0.55; by = 0.55; break;
        }
        double lineY = H * by + (x - W / 2.0) * slope;
        return (y - lineY) / H * Math.cos(Math.atan(slope));
    }

    private static double band(SpaceBackground.Scene scene, double x, double y) {
        return Math.exp(-sq(signedBand(scene, x, y)) / 0.022);
    }

    private static double alongBand(SpaceBackground.Scene scene, double x, double y) {
        return x / W;
    }

    // ---------------------------------------------------------------
    // SIGHTS FOR THE LANDMARKS LOOK (painted into the far sky)
    // ---------------------------------------------------------------

    private static void landmark(Graphics2D g, SpaceBackground.Scene scene, Theme t) {

        switch (scene) {

            case EARTH: {
                // The Sun just past the top right corner, and its rays
                double sx = W - 30;
                double sy = 20;
                radial(g, sx, sy, 430, new float[]{0f, 0.12f, 0.4f, 1f},
                       new Color[]{new Color(255, 250, 235, 255), new Color(255, 226, 170, 200), new Color(255, 170, 90, 60), new Color(255, 150, 80, 0)});
                g.setStroke(new BasicStroke(1.5f));
                Random r = new Random(5);
                for (int i = 0; i < 14; i++) {
                    double a = Math.PI / 2 + i * Math.PI / 14 + r.nextDouble() * 0.1;
                    double len = 160 + r.nextDouble() * 220;
                    g.setPaint(new GradientPaint((float) sx, (float) sy, new Color(255, 230, 190, 70),
                        (float) (sx + Math.cos(a) * len), (float) (sy + Math.sin(a) * len), new Color(255, 230, 190, 0)));
                    g.drawLine((int) sx, (int) sy, (int) (sx + Math.cos(a) * len), (int) (sy + Math.sin(a) * len));
                }
                break;
            }

            case DEEP_SPACE:
                // A great spiral galaxy, far away
                spiralGalaxy(g, 610, 150, 150, 0.42, 0.3, UI.mix(t.gas1, Color.WHITE, 0.25), new Random(77));
                break;

            case MOTHERSHIP: {
                // A red giant star filling the top left, its light spilling over the sky
                radial(g, -40, -40, 520, new float[]{0f, 0.35f, 1f},
                       new Color[]{new Color(255, 110, 60, 150), new Color(200, 40, 40, 60), new Color(120, 20, 40, 0)});
                BufferedImage giant = redGiant(190);
                g.drawImage(giant, -40 - 190, -40 - 190, null);
                break;
            }

            default:
                break;
        }
    }

    /** A red giant: a big glowing disc, mottled with huge boiling cells, dimmer at its edge. */
    private static BufferedImage redGiant(int r) {

        BufferedImage img = new BufferedImage(r * 2, r * 2, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < r * 2; y++) {
            for (int x = 0; x < r * 2; x++) {
                double dx = (x - r) / (double) r;
                double dy = (y - r) / (double) r;
                double d = dx * dx + dy * dy;
                if (d > 1) {
                    continue;
                }
                double mu = Math.sqrt(1 - d);
                double cells = PlanetArt.fbm(x / (double) (r * 2), y / (double) (r * 2), 6, 5, 91);
                double light = (0.45 + 0.55 * mu) * (0.75 + 0.5 * cells);
                int red = (int) Math.min(255, 255 * light);
                int green = (int) Math.min(255, 120 * light * light);
                int blue = (int) Math.min(255, 60 * light * light * light);
                int a = (int) (255 * Math.min(1, (1 - d) * 8));
                img.setRGB(x, y, (a << 24) | (red << 16) | (green << 8) | blue);
            }
        }
        return img;
    }

    /** A spiral galaxy: a warm core, a soft halo, and two arms made of thousands of tiny stars. */
    static void spiralGalaxy(Graphics2D g, double cx, double cy, double r, double tilt, double turn, Color tint, Random rnd) {

        Graphics2D d = (Graphics2D) g.create();
        d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        d.translate(cx, cy);
        d.rotate(-0.45);
        d.scale(1, tilt);

        radial(d, 0, 0, (float) r * 1.2f, new float[]{0f, 1f}, new Color[]{UI.alpha(tint, 46), UI.alpha(tint, 0)});

        int dots = (int) (r * 22);
        for (int i = 0; i < dots; i++) {
            int arm = i % 2;
            double s = Math.pow(rnd.nextDouble(), 0.8);
            double radius = r * s;
            double angle = arm * Math.PI + turn + 3.4 * Math.log(1 + 5 * s) + rnd.nextGaussian() * 0.28;
            double px = Math.cos(angle) * radius + rnd.nextGaussian() * r * 0.04;
            double py = Math.sin(angle) * radius + rnd.nextGaussian() * r * 0.04;
            Color c = UI.mix(tint, Color.WHITE, 0.6 * (1 - s));
            d.setColor(UI.alpha(c, (int) (40 + 110 * (1 - s) * rnd.nextDouble())));
            d.fill(new Ellipse2D.Double(px, py, 1.3, 1.3 / tilt));
        }

        radial(d, 0, 0, (float) r * 0.32f, new float[]{0f, 0.4f, 1f},
               new Color[]{new Color(255, 246, 225, 230), new Color(255, 220, 170, 120), new Color(255, 200, 150, 0)});
        d.dispose();
    }

    // ---------------------------------------------------------------
    // WHAT MOVES (drawn each frame, over the far sky)
    // ---------------------------------------------------------------

    /**
     * Twinkling stars for every look, and for LANDMARKS the sights that move as the mission goes
     * on: the Moon, a ringed giant planet coming into view, the alien fleet waiting far off.
     */
    static void drawNear(Graphics2D g, SpaceBackground.Scene scene, Style style, Planet leftBehind, double progress, int tick) {

        Theme t = Theme.of(scene, leftBehind);
        Random r = new Random(t.seed * 31L);
        for (int i = 0; i < 7; i++) {
            double x = 30 + r.nextDouble() * (W - 60);
            double y = 40 + r.nextDouble() * (H - 140);
            double phase = r.nextDouble() * Math.PI * 2;
            double tw = 0.5 + 0.5 * Math.sin(tick * (0.03 + i * 0.006) + phase);
            spikedStar(g, x, y, 4 + 4 * tw, starTint(r), 0.35 + 0.65 * tw);
        }

        if (style != Style.LANDMARKS) {
            return;
        }

        switch (scene) {
            case EARTH: {
                // The Moon turns slowly, on a long slow loop across the sky
                int mx = SpaceBackground.orbitX(tick, 520, 60, 120 * 60, 0.6);
                int my = SpaceBackground.orbitY(tick, 150, 20, 120 * 60, 0.6);
                g.drawImage(moon().image(Globe.turn(tick, MOON_TURN)), mx - MOON_RADIUS, my - MOON_RADIUS, null);
                break;
            }
            case DEEP_SPACE:
                drawGiant(g, SpaceBackground.orbitX(tick, W - 150, 34, 110 * 60, 1.0),
                             SpaceBackground.orbitY(tick, 300, 12, 110 * 60, 1.0), 88, tick);
                break;
            case MOTHERSHIP:
                drawFleet(g, tick);
                break;
            default:
                break;
        }
    }

    // The Moon and the ringed giant: globes that turn (see Globe), made the first time they are needed
    private static Globe moonGlobe;
    private static Globe giantGlobe;
    private static BufferedImage ringsFar;
    private static BufferedImage ringsNear;

    static final int MOON_RADIUS = 36;
    static final int GIANT_RADIUS = 100;
    private static final int MOON_TURN = 160 * 60;          // ticks for one turn of the Moon
    private static final int GIANT_TURN = 100 * 60;         // and of the giant, which spins faster

    /** The Moon: grey, cratered, lit from the Sun at the top right. Its map wraps round, so it can turn. */
    private static synchronized Globe moon() {

        if (moonGlobe == null) {
            int w = 256;
            int h = 128;
            int[] map = new int[w * h];
            for (int y = 0; y < h; y++) {
                for (int x = 0; x < w; x++) {
                    double u = x / (double) w;                  // once round the Moon
                    double v = y / (double) h * 0.5;
                    double maria = PlanetArt.fbm(u, v, 6, 5, 404);
                    double craters = PlanetArt.fbm(u, v, 18, 3, 505);
                    int c = (int) Math.max(0, Math.min(247, 150 + 70 * smooth(0.42, 0.62, maria) - 30 * smooth(0.6, 0.75, craters)));
                    map[y * w + x] = (c << 16) | (c << 8) | (c + 8);
                }
            }
            moonGlobe = new Globe(map, w, h, MOON_RADIUS, 0.6, -0.5, 0.62, 0.08, 1.0, 20);
        }
        return moonGlobe;
    }

    /**
     * A ringed giant planet: banded, lit from the left, with a great storm that comes round
     * as it turns, and its rings passing behind and in front of it.
     */
    private static synchronized Globe giant() {

        if (giantGlobe == null) {
            int r = GIANT_RADIUS;
            ringsFar = new BufferedImage(r * 4, r * 2, BufferedImage.TYPE_INT_ARGB);
            ringsNear = new BufferedImage(r * 4, r * 2, BufferedImage.TYPE_INT_ARGB);
            for (BufferedImage half : new BufferedImage[]{ringsFar, ringsNear}) {
                Graphics2D g = half.createGraphics();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                ring(g, r * 2, r, r, half == ringsFar);
                g.dispose();
            }

            int w = 512;
            int h = 256;
            int[] map = new int[w * h];
            for (int y = 0; y < h; y++) {
                double latitude = ((y + 0.5) / h - 0.5) * Math.PI;
                for (int x = 0; x < w; x++) {
                    double u = x / (double) w;
                    double lat = Math.sin(latitude) + 0.08 * (PlanetArt.fbm(u, y / (double) h * 0.5, 8, 4, 606) - 0.5);
                    double bands = 0.5 + 0.5 * Math.sin(lat * 15);
                    double red = 196 + 40 * bands;
                    double green = 150 + 40 * bands;
                    double blue = 110 + 30 * bands;

                    // The great storm: a swirl of rust in the northern bands, above the rings
                    double du = (u - 0.3) - Math.rint(u - 0.3);
                    double across = du * 2 * Math.PI * Math.cos(latitude) / 0.34;
                    double down = (latitude + 0.36) / 0.13;
                    double e = across * across + down * down;
                    if (e < 1) {
                        double k = (1 - e) * (0.75 + 0.25 * Math.sin(Math.sqrt(e) * 14 + Math.atan2(down, across) * 2));
                        red += (214 - red) * k;
                        green += (104 - green) * k;
                        blue += (70 - blue) * k;
                    }
                    map[y * w + x] = (Math.min(255, (int) red) << 16) | (Math.min(255, (int) green) << 8) | Math.min(255, (int) blue);
                }
            }
            giantGlobe = new Globe(map, w, h, r, -0.7, -0.2, 0.65, 0.1, 1.0, 30);
        }
        return giantGlobe;
    }

    /** The giant at (cx, cy), radius size, turned to this tick: far rings, the globe, near rings. */
    private static void drawGiant(Graphics2D g, int cx, int cy, int size, int tick) {

        Globe globe = giant();
        Graphics2D d = (Graphics2D) g.create();
        d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        d.drawImage(ringsFar, cx - size * 2, cy - size, size * 4, size * 2, null);
        d.drawImage(globe.image(Globe.turn(tick, GIANT_TURN)), cx - size, cy - size, size * 2, size * 2, null);
        d.drawImage(ringsNear, cx - size * 2, cy - size, size * 4, size * 2, null);
        d.dispose();
    }

    /** Half the rings: the far half (above the planet's middle) or the near half (below, over the planet). */
    private static void ring(Graphics2D g, int cx, int cy, int r, boolean far) {

        Graphics2D d = (Graphics2D) g.create();
        d.translate(cx, cy);
        d.rotate(-0.22);
        if (far) {
            d.clipRect(-r * 3, -r * 3, r * 6, r * 3);
        } else {
            d.clipRect(-r * 3, 0, r * 6, r * 3);
        }
        for (int i = 0; i < 16; i++) {
            double rr = r * (1.3 + i * 0.045);
            int a = (i % 5 == 3) ? 30 : 110 + (i * 37) % 60;
            d.setStroke(new BasicStroke((float) (r * 0.045)));
            d.setColor(new Color(220, 196, 160, a));
            d.draw(new Ellipse2D.Double(-rr, -rr * 0.26, rr * 2, rr * 0.52));
        }
        d.dispose();
    }

    /** The alien fleet, far off and waiting: small dark saucers with blinking lights, drifting slowly. */
    private static void drawFleet(Graphics2D g, int tick) {

        double[][] ships = {{120, 120, 1.0}, {190, 160, 0.7}, {250, 108, 0.85}, {520, 470, 0.6}, {600, 440, 0.8}, {690, 500, 0.55}};
        for (int i = 0; i < ships.length; i++) {
            double x = ships[i][0] - (tick * 0.05 * ships[i][2]) % (W + 100);
            if (x < -60) {
                x += W + 100;
            }
            double y = ships[i][1] + Math.sin(tick * 0.02 + i) * 3;
            double s = ships[i][2];
            g.setColor(new Color(40, 24, 56));
            g.fill(new Ellipse2D.Double(x - 22 * s, y - 5 * s, 44 * s, 10 * s));
            g.setColor(new Color(58, 36, 80));
            g.fill(new Ellipse2D.Double(x - 9 * s, y - 10 * s, 18 * s, 10 * s));
            if ((tick / 20 + i) % 3 != 0) {
                g.setColor(new Color(255, 90, 120));
                g.fillRect((int) (x - 15 * s), (int) y, 2, 2);
                g.fillRect((int) (x + 13 * s), (int) y, 2, 2);
            }
        }
    }

    // ---------------------------------------------------------------
    // SMALL HELPERS
    // ---------------------------------------------------------------

    private static void glowStar(Graphics2D g, double x, double y, double r, Color c, int alpha) {
        radial(g, x, y, (float) (r * 2.4), new float[]{0f, 0.3f, 1f},
               new Color[]{UI.alpha(UI.mix(c, Color.WHITE, 0.5), alpha), UI.alpha(c, alpha / 3), UI.alpha(c, 0)});
    }

    /** A bright star with four spikes of light, at this strength (0 to 1). */
    private static void spikedStar(Graphics2D g, double x, double y, double size, Color c, double strength) {

        Graphics2D d = (Graphics2D) g.create();
        d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        glowStar(d, x, y, size * 0.5, c, (int) (200 * strength));
        d.setStroke(new BasicStroke(1f));
        Color spike = UI.mix(c, Color.WHITE, 0.6);
        d.setPaint(new GradientPaint((float) (x - size * 2.2), (float) y, UI.alpha(spike, 0), (float) x, (float) y, UI.alpha(spike, (int) (200 * strength)), true));
        d.drawLine((int) (x - size * 2.2), (int) y, (int) (x + size * 2.2), (int) y);
        d.setPaint(new GradientPaint((float) x, (float) (y - size * 2.2), UI.alpha(spike, 0), (float) x, (float) y, UI.alpha(spike, (int) (200 * strength)), true));
        d.drawLine((int) x, (int) (y - size * 2.2), (int) x, (int) (y + size * 2.2));
        d.setColor(UI.alpha(Color.WHITE, (int) (255 * strength)));
        d.fillRect((int) x, (int) y, 1, 1);
        d.dispose();
    }

    private static void radial(Graphics2D g, double x, double y, float r, float[] stops, Color[] colors) {
        AffineTransform keep = g.getTransform();
        g.setPaint(new RadialGradientPaint(new Point2D.Double(x, y), r, stops, colors));
        g.fill(new Ellipse2D.Double(x - r, y - r, r * 2, r * 2));
        g.setTransform(keep);
    }

    /** Stars come in colours: mostly white, some blue-white, some yellow, a few orange-red. */
    private static Color starTint(Random r) {
        double roll = r.nextDouble();
        if (roll < 0.5) {
            return new Color(235, 240, 255);
        } else if (roll < 0.75) {
            return new Color(170, 200, 255);
        } else if (roll < 0.92) {
            return new Color(255, 236, 190);
        }
        return new Color(255, 170, 130);
    }

    private static double smooth(double edge0, double edge1, double x) {
        double t = Math.max(0, Math.min(1, (x - edge0) / (edge1 - edge0)));
        return t * t * (3 - 2 * t);
    }

    private static double sq(double v) {
        return v * v;
    }

    private static double channel(Color c, int k) {
        return (k == 0) ? c.getRed() : (k == 1) ? c.getGreen() : c.getBlue();
    }

    private static int scale(int channel, int brightness) {
        return channel * brightness / 255;
    }

    private static int rgb(double[] c) {
        int r = (int) Math.max(0, Math.min(255, c[0]));
        int g = (int) Math.max(0, Math.min(255, c[1]));
        int b = (int) Math.max(0, Math.min(255, c[2]));
        return (r << 16) | (g << 8) | b;
    }
}
