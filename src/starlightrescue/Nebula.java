package starlightrescue;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.EnumMap;
import java.util.Map;
import java.util.Random;

/**
 * A nebula: a cloud of gas and dust drifting across a space battle, from the right edge of
 * the screen to the left. While your ship is inside it, the cloud does something to it (see
 * NebulaDirector). Each kind has its own colour, like the real kinds of nebula, and some
 * help while others cost you, so it's up to you whether to fly into it or keep out:
 *
 *   ION CLOUD (emission nebula, glowing pink)  - your shots charge up, but the static wears the cannons
 *   DUST CLOUD (dark nebula, brown)            - enemy shots slow down in it, but so does your ship
 *   ICE CLOUD (reflection nebula, blue)        - cools your systems: faster reloads and boost recharge
 *   REMNANT CLOUD (planetary nebula, teal)     - what's left of a dying star: repairs your parts
 *
 * The cloud is painted once into a picture when it appears, so drawing it each frame is cheap.
 * Aliens inside it are harder to see, as a thin veil of it is drawn over them.
 */
final class Nebula {

    /** The kinds of nebula. */
    enum Kind {

        // title, kind of nebula, main colour, glow colour, the good it does, the cost (or null)
        ION("Ion cloud", "Emission nebula", new Color(236, 70, 140), new Color(255, 140, 120),
            "Your shots charge up: +50% damage", "The static wears your cannons down"),
        DUST("Dust cloud", "Dark nebula", new Color(120, 84, 60), new Color(196, 150, 104),
            "Enemy shots slow to half speed in it", "Your ship slows down too"),
        ICE("Ice cloud", "Reflection nebula", new Color(70, 130, 255), new Color(160, 210, 255),
            "Cools your systems: reloads and boost recharge twice as fast", null),
        REMNANT("Remnant cloud", "Planetary nebula", new Color(40, 200, 170), new Color(150, 255, 190),
            "Repairs your parts 3% a second, and systems a flare knocked out reboot twice as fast", null);

        final String title;
        final String type;
        final Color color;
        final Color glow;
        final String good;
        final String bad;

        Kind(String title, String type, Color color, Color glow, String good, String bad) {
            this.title = title;
            this.type = type;
            this.color = color;
            this.glow = glow;
            this.good = good;
            this.bad = bad;
        }

        /** The good it does, in a few words (for the battle notice). */
        String shortGood() {
            switch (this) {
                case ION:  return "SHOTS +50%";
                case DUST: return "ENEMY SHOTS SLOW";
                case ICE:  return "FAST RELOAD + BOOST";
                default:   return "REPAIRS PARTS";
            }
        }

        /** The cost, in a few words, or null. */
        String shortBad() {
            switch (this) {
                case ION:  return "CANNONS WEAR";
                case DUST: return "SO DO YOU";
                default:   return null;
            }
        }
    }

    static final float ION_HUE = 0.93f;             // shots fired in an ion cloud glow pink
    static final double DRIFT = 0.6;                // how fast a cloud drifts left, pixels a tick

    private static final int W = GamePanel.SCREEN_WIDTH;
    private static final int H = GamePanel.SCREEN_HEIGHT;

    final Kind kind;
    final int width;
    final int height;
    double x;                                       // the cloud's top-left corner
    final double y;
    private final double[][] puffs;                 // the round billows it is made of: {x, y, radius}, inside the picture
    private final BufferedImage picture;
    private final long seed;

    /** A new cloud of this kind just off the right edge of the screen, somewhere over the battle. */
    static Nebula drifting(Kind kind, Random random) {
        int w = 440 + random.nextInt(120);
        int h = 280 + random.nextInt(60);
        double top = 70 + random.nextDouble() * Math.max(0, 440 - h);     // between the top bar and the HUD
        return new Nebula(kind, w, h, W + 10, top, random.nextLong());
    }

    private Nebula(Kind kind, int width, int height, double x, double y, long seed) {
        this.kind = kind;
        this.width = width;
        this.height = height;
        this.x = x;
        this.y = y;
        this.seed = seed;
        this.puffs = makePuffs(width, height, new Random(seed));
        this.picture = paint();
    }

    /** A small cloud of this kind, for the help page (made once). */
    static synchronized BufferedImage sample(Kind kind) {
        BufferedImage s = SAMPLES.get(kind);
        if (s == null) {
            s = new Nebula(kind, 96, 56, 0, 0, 1234L + kind.ordinal() * 7L).picture;
            SAMPLES.put(kind, s);
        }
        return s;
    }

    private static final Map<Kind, BufferedImage> SAMPLES = new EnumMap<>(Kind.class);

    // ---------------------------------------------------------------
    // MOVING, AND WHERE IT IS
    // ---------------------------------------------------------------

    void update() {
        x -= DRIFT;
    }

    /** True once it has drifted off the left edge. */
    boolean finished() {
        return x + width < -10;
    }

    /** True for its first five seconds on screen, while the notice says what it is. */
    boolean justArrived() {
        return x > W - DRIFT * 5 * GamePanel.TICKS_PER_SECOND;
    }

    /** True while some of it is on screen. */
    boolean onScreen() {
        return x < W && !finished();
    }

    /** True if this point is in the thick of the cloud (inside one of its billows). */
    boolean contains(double px, double py) {
        for (double[] p : puffs) {
            if (Math.hypot(px - (x + p[0]), py - (y + p[1])) < p[2] * 0.7) {      // where the gas looks thick
                return true;
            }
        }
        return false;
    }

    /** The billows: overlapping circles along the length of the cloud, so it is long and lumpy. */
    private static double[][] makePuffs(int width, int height, Random r) {

        int n = 9 + r.nextInt(5);
        double[][] puffs = new double[n][];
        for (int i = 0; i < n; i++) {
            double radius = height * (0.17 + r.nextDouble() * 0.16);
            double margin = radius * 1.25;                          // room for its soft edge
            double along = (n == 1) ? 0.5 : i / (double) (n - 1);
            double px = margin + (width - margin * 2) * Math.min(1, Math.max(0, along + (r.nextDouble() - 0.5) * 0.12));
            double room = Math.max(0, height / 2.0 - margin);
            double py = height / 2.0 + (r.nextDouble() * 2 - 1) * room;
            puffs[i] = new double[]{px, py, radius};
        }
        return puffs;
    }

    // ---------------------------------------------------------------
    // DRAWING
    // ---------------------------------------------------------------

    /** Paints the cloud once: soft billows, brighter knots, its own touches (dust lanes, filaments), and stars inside it. */
    private BufferedImage paint() {

        BufferedImage img = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Random r = new Random(seed ^ 0x5DEECE66DL);
        double scale = height / 300.0;

        // Soft billows
        for (double[] p : puffs) {
            Color c = UI.mix(kind.color, kind.glow, r.nextDouble() * 0.5);
            float rad = (float) (p[2] * 1.25);
            g.setPaint(new RadialGradientPaint(new Point2D.Double(p[0], p[1]), rad, new float[]{0f, 0.5f, 1f},
                new Color[]{UI.alpha(c, 96), UI.alpha(c, 48), UI.alpha(c, 0)}));
            g.fill(new Ellipse2D.Double(p[0] - rad, p[1] - rad, rad * 2, rad * 2));
        }

        // Brighter knots where the gas is thickest
        for (int i = 0; i < puffs.length; i += 2) {
            double[] p = puffs[i];
            double kx = p[0] + (r.nextDouble() - 0.5) * p[2] * 0.6;
            double ky = p[1] + (r.nextDouble() - 0.5) * p[2] * 0.6;
            float rad = (float) (p[2] * (0.35 + r.nextDouble() * 0.2));
            Color c = UI.mix(kind.glow, Color.WHITE, kind == Kind.DUST ? 0.05 : 0.3);
            g.setPaint(new RadialGradientPaint(new Point2D.Double(kx, ky), rad, new float[]{0f, 1f},
                new Color[]{UI.alpha(c, kind == Kind.DUST ? 50 : 80), UI.alpha(c, 0)}));
            g.fill(new Ellipse2D.Double(kx - rad, ky - rad, rad * 2, rad * 2));
        }

        // A dark nebula is thick with dust: dark lanes across it, lit at the edges
        if (kind == Kind.DUST) {
            for (int i = 1; i < puffs.length; i += 2) {
                double[] p = puffs[i];
                float rad = (float) (p[2] * 0.8);
                g.setPaint(new RadialGradientPaint(new Point2D.Double(p[0], p[1] + p[2] * 0.15), rad, new float[]{0f, 0.7f, 1f},
                    new Color[]{new Color(26, 16, 12, 150), new Color(30, 20, 14, 80), new Color(30, 20, 14, 0)}));
                g.fill(new Ellipse2D.Double(p[0] - rad, p[1] + p[2] * 0.15 - rad, rad * 2, rad * 2));
            }
        }

        // Glowing gas makes threads of light (filaments)
        if (kind != Kind.DUST) {
            g.setStroke(new BasicStroke((float) Math.max(1, 1.6 * scale), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            for (int i = 0; i < 6; i++) {
                double[] a = puffs[r.nextInt(puffs.length)];
                double[] b = puffs[r.nextInt(puffs.length)];
                Path2D thread = new Path2D.Double();
                thread.moveTo(a[0], a[1] + (r.nextDouble() - 0.5) * a[2]);
                thread.curveTo(a[0] + (r.nextDouble() - 0.5) * 120 * scale, a[1] - 60 * scale * r.nextDouble(),
                               b[0] + (r.nextDouble() - 0.5) * 120 * scale, b[1] + 60 * scale * r.nextDouble(),
                               b[0], b[1] + (r.nextDouble() - 0.5) * b[2]);
                g.setColor(UI.alpha(UI.mix(kind.glow, Color.WHITE, 0.2), 46));
                g.draw(thread);
            }
        }

        // Young stars shining through it
        int stars = Math.max(3, (int) (16 * scale));
        for (int i = 0; i < stars; i++) {
            double[] p = puffs[r.nextInt(puffs.length)];
            double sx = p[0] + (r.nextDouble() - 0.5) * p[2] * 1.4;
            double sy = p[1] + (r.nextDouble() - 0.5) * p[2] * 1.4;
            float glow = (float) ((3 + r.nextDouble() * 4) * Math.max(0.5, scale));
            g.setPaint(new RadialGradientPaint(new Point2D.Double(sx, sy), glow, new float[]{0f, 1f},
                new Color[]{UI.alpha(UI.mix(kind.glow, Color.WHITE, 0.6), 150), UI.alpha(kind.glow, 0)}));
            g.fill(new Ellipse2D.Double(sx - glow, sy - glow, glow * 2, glow * 2));
            g.setColor(new Color(255, 255, 255, 220));
            g.fillRect((int) sx, (int) sy, 1, 1);
        }

        g.dispose();
        return img;
    }

    /** The cloud itself, behind the aliens and the ship. An ion cloud crackles with lightning. */
    void drawBack(Graphics2D g, int frame) {

        if (!onScreen()) {
            return;
        }
        g.drawImage(picture, (int) Math.round(x), (int) Math.round(y), null);

        if (kind == Kind.ION && (frame / 4) % 3 == 0) {
            Random r = new Random(frame / 4 * 7919L + seed);
            double[] p = puffs[r.nextInt(puffs.length)];
            double bx = x + p[0] + (r.nextDouble() - 0.5) * p[2];
            double by = y + p[1] + (r.nextDouble() - 0.5) * p[2];
            Path2D bolt = new Path2D.Double();
            bolt.moveTo(bx, by);
            for (int k = 0; k < 5; k++) {
                bx += (r.nextDouble() - 0.5) * 30;
                by += (r.nextDouble() - 0.3) * 22;
                bolt.lineTo(bx, by);
            }
            Graphics2D d = (Graphics2D) g.create();
            d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            d.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            d.setColor(UI.alpha(kind.color, 70));
            d.draw(bolt);
            d.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            d.setColor(UI.alpha(UI.mix(kind.glow, Color.WHITE, 0.6), 200));
            d.draw(bolt);
            d.dispose();
        }
    }

    /** A thin veil of the cloud over the aliens in it, so they are harder to see. */
    void drawVeil(Graphics2D g) {

        if (!onScreen()) {
            return;
        }
        Composite before = g.getComposite();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.45f));
        g.drawImage(picture, (int) Math.round(x), (int) Math.round(y), null);
        g.setComposite(before);
    }

    /** While the ship is inside, the edges of the screen take on the cloud's colour, gently pulsing. */
    void drawInside(Graphics2D g, int frame) {

        float pulse = (float) (0.8 + 0.2 * Math.sin(frame * 0.08));
        Composite before = g.getComposite();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, pulse));
        g.drawImage(edges(kind), 0, 0, null);
        g.setComposite(before);
    }

    /** The coloured edges for drawInside, painted once for each kind. */
    private static synchronized BufferedImage edges(Kind kind) {

        BufferedImage img = EDGES.get(kind);
        if (img == null) {
            img = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = img.createGraphics();
            float r = (float) Math.hypot(W / 2.0, H / 2.0);
            g.setPaint(new RadialGradientPaint(new Point2D.Double(W / 2.0, H / 2.0), r, new float[]{0.55f, 1f},
                new Color[]{UI.alpha(kind.color, 0), UI.alpha(kind.color, 80)}));
            g.fillRect(0, 0, W, H);
            g.dispose();
            EDGES.put(kind, img);
        }
        return img;
    }

    private static final Map<Kind, BufferedImage> EDGES = new EnumMap<>(Kind.class);

    /**
     * The notice above the quick shop, as the cloud drifts in and while you are in it: which
     * kind it is, what it does, and whether you are in it.
     */
    void drawNotice(Graphics2D g, boolean inside, int frame) {

        if (!onScreen()) {
            return;
        }

        int w = 252;
        int h = 42;
        int nx = W - 14 - w;
        int ny = 494;
        Color c = UI.mix(kind.color, kind.glow, 0.4);

        g.setColor(new Color(10, 8, 20, inside ? 225 : 190));
        UI.pixelFill(g, nx, ny, w, h, 12);
        g.setStroke(new BasicStroke(inside ? 1.8f : 1.2f));
        boolean blink = (frame / 14) % 2 == 0;
        g.setColor(UI.alpha(c, inside ? (blink ? 255 : 170) : 110));
        UI.pixelDraw(g, nx, ny, w, h, 12);

        // A little cloud
        g.drawImage(sample(kind), nx + 6, ny + 7, 44, 28, null);

        g.setFont(UI.bold(11f));
        g.setColor(c);
        String title = kind.title.toUpperCase() + (inside ? "  -  YOU'RE IN IT" : "");
        UI.fit(g, title, true, 11f, w - 62);
        g.drawString(title, nx + 54, ny + 17);

        g.setFont(UI.bold(9f));
        g.setColor(UI.GREEN);
        String good = "+ " + kind.shortGood();
        g.drawString(good, nx + 54, ny + 32);
        if (kind.shortBad() != null) {
            int gw = UI.width(g, good);
            g.setColor(UI.RED);
            g.drawString("-  " + kind.shortBad(), nx + 54 + gw + 10, ny + 32);
        }
    }
}
