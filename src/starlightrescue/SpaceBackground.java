package starlightrescue;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.Random;

/**
 * Draws everything BEHIND the action: the scrolling stars plus the scenery
 * that changes with the story (Earth, deep space, the mothership itself
 * and the wormhole), and the black hole behind the Hard LEVEL.
 */
public class SpaceBackground {

    public enum Scene { DEFAULT, EARTH, DEEP_SPACE, MOTHERSHIP, WORMHOLE, BLACK_HOLE, ALIEN_SPACE }

    private static final int STAR_COUNT = 110;

    private final int width;
    private final int height;

    private final double[] starX = new double[STAR_COUNT];
    private final double[] starY = new double[STAR_COUNT];
    private final double[] starSpeed = new double[STAR_COUNT];
    private final int[] starSize = new int[STAR_COUNT];

    private final Random random = new Random();

    private Scene scene = Scene.DEFAULT;
    private int tick = 0;

    // ALIEN_SPACE (Expedition mode): the last world you reached (or Earth, before your
    // first trip) falls behind, and the world you are flying to comes into view
    private Planet leftBehind;
    private Planet ahead;

    // Pictures that are expensive to paint are kept, so each frame only copies them.
    // The sky is kept per scene. The nebula is painted small and scaled up. The Earth's
    // glow and shadow are kept per size (the continents still turn, so they stay live).
    private BufferedImage skyImage;
    private Scene skyScene;
    private BufferedImage nebulaImage;

    public SpaceBackground(int width, int height) {
        this.width = width;
        this.height = height;

        for (int i = 0; i < STAR_COUNT; i++) {
            starX[i] = random.nextInt(width);
            starY[i] = random.nextInt(height);
            starSpeed[i] = random.nextInt(4) + 1;
            starSize[i] = random.nextInt(3) + 1;
        }
    }

    /** Changes the scene, with the plain sky (a battle then picks its painted sky with setSky). */
    public void setScene(Scene scene) {
        this.scene = scene;
        setSky(null);
    }

    // The painted sky of the battle's mode (see SkyArt), or null for the plain sky. It is
    // painted on a background thread; until it is ready the plain sky shows, and then the
    // painted one fades in over it.
    private SkyArt.Style sky;
    private BufferedImage painted;
    private float paintedShown;

    /** Gives the scene a mode's painted sky (null = the plain sky). */
    void setSky(SkyArt.Style style) {
        this.sky = style;
        this.painted = null;
        lookForSky();
        this.paintedShown = (painted != null) ? 1f : 0f;
    }

    Scene scene() {
        return scene;
    }

    SkyArt.Style sky() {
        return sky;
    }

    /** True once the painted sky is fully in view. */
    boolean skyShown() {
        return painted != null && paintedShown >= 1f;
    }

    private void lookForSky() {
        if (sky != null && painted == null) {
            painted = SkyArt.ready(scene, sky, leftBehind);
        }
    }

    // Where the wormhole starts in its mission (it grows and drifts right as you get closer)
    static final int WORMHOLE_X = 760;
    static final int WORMHOLE_Y = 310;
    static final int WORMHOLE_R = 50;

    // The wormhole as drawn this frame (wormR is 0 when it is not), how strong a surge is
    // (0 to 1, see WormholeSurges), and how far its ribbons have turned and its ripples spread
    private double wormX;
    private double wormY;
    private double wormR;
    private double wormholeSurge;
    private double wormSpin;
    private double wormRipple;

    /** How strong a wormhole surge is now, 0 (none) to 1 (see WormholeSurges). */
    void setWormholeSurge(double strength) {
        this.wormholeSurge = Math.max(0, Math.min(1, strength));
    }

    double wormholeSurge() {
        return wormholeSurge;
    }

    /** The wormhole's middle and size as last drawn in its mission ({x, y, radius}; radius 0 = not drawn). */
    double[] wormhole() {
        return new double[]{wormX, wormY, wormR};
    }

    /** The worlds of the ALIEN_SPACE scene: the one you left (null = Earth) and the one ahead (or null). */
    void setWorlds(Planet left, Planet next) {
        boolean newSky = (left != leftBehind);
        this.leftBehind = left;
        this.ahead = next;
        if (newSky && sky != null) {
            setSky(sky);                // the sky takes the colours of the world you left
        }
    }

    public void update() {

        tick++;

        if (sky != null && paintedShown < 1f) {
            lookForSky();
            if (painted != null) {
                paintedShown = Math.min(1f, paintedShown + 0.04f);
            }
        }

        double speedMultiplier = (scene == Scene.WORMHOLE) ? 2.4 + 5 * wormholeSurge : 1.0;     // a surge sends the stars racing

        // The wormhole's ribbons turn and its ripples spread, faster in a surge
        wormSpin += 0.004 + 0.035 * wormholeSurge;
        wormRipple += 1 + 2.5 * wormholeSurge;

        for (int i = 0; i < STAR_COUNT; i++) {
            starX[i] -= starSpeed[i] * speedMultiplier;

            if (starX[i] < 0) {
                starX[i] = width;
                starY[i] = random.nextInt(height);
            }
        }
    }

    /** One turn of the Earth (and the alien worlds) behind the battles: 2.5 minutes. */
    static final int TURN_TICKS = 150 * 60;

    /**
     * Where something on a slow loop round (x, y) is across now: an ellipse "reach" wide each
     * side, gone round once every period ticks, starting at phase. (orbitY gives the height.)
     * The planets in the background drift on loops like this, turning as they go.
     */
    static int orbitX(int tick, double x, double reach, int period, double phase) {
        return (int) Math.round(x + reach * Math.cos(tick * 2 * Math.PI / period + phase));
    }

    static int orbitY(int tick, double y, double reach, int period, double phase) {
        return (int) Math.round(y + reach * Math.sin(tick * 2 * Math.PI / period + phase));
    }

    /**
     * @param progress 0.0 - 1.0, how far through the mission we are. The wormhole grows and
     *                 the world ahead comes closer as this increases; the other planets turn
     *                 and drift on slow loops whatever the progress.
     */
    public void draw(Graphics2D g, double progress) {

        // Where the wormhole is this frame (the stars behind it are bent round it)
        if (scene == Scene.WORMHOLE) {
            wormX = WORMHOLE_X + 70 * progress;
            wormY = WORMHOLE_Y;
            wormR = WORMHOLE_R + 230 * progress;
        } else {
            wormR = 0;
        }

        drawBackdrop(g);
        if (painted != null) {
            Composite keep = fadeIn(g);
            SkyArt.drawNear(g, scene, sky, leftBehind, progress, tick);
            g.setComposite(keep);
        }

        switch (scene) {

            case EARTH:
                drawTurningEarth(g, orbitX(tick, 90, 26, 100 * 60, 0), orbitY(tick, height + 50, 10, 100 * 60, 0),
                                 PlanetArt.NEAR_RADIUS);
                break;

            case DEEP_SPACE:
                drawTurningEarth(g, orbitX(tick, 56, 28, 80 * 60, 2.0), orbitY(tick, 445, 14, 80 * 60, 2.0),
                                 PlanetArt.FAR_RADIUS);
                break;

            case MOTHERSHIP:
                MothershipArt.draw(g, tick);
                break;

            case WORMHOLE:
                drawWormhole(g, (int) wormX, (int) wormY, (int) wormR, true);
                break;

            case BLACK_HOLE:
                BlackHoleArt.draw(g, tick);
                break;

            case ALIEN_SPACE:
                drawAlienSpace(g, progress);
                break;

            default:
                break;
        }
    }

    /** Just the sky, its nebula and the stars, with none of the scene's planets (for scenes that draw their own). */
    void drawBackdrop(Graphics2D g) {
        if (painted == null || paintedShown < 1f) {
            drawSkyCached(g);
            drawNebula(g);
        }
        if (painted != null) {
            Composite keep = fadeIn(g);
            g.drawImage(painted, 0, 0, null);
            g.setComposite(keep);
        }
        drawStars(g);
    }

    /** While the painted sky fades in, draws at its strength; returns what to put back. */
    private Composite fadeIn(Graphics2D g) {
        Composite keep = g.getComposite();
        if (paintedShown < 1f) {
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, paintedShown));
        }
        return keep;
    }

    /**
     * Expedition flights: the last world you reached turns on a slow loop at the bottom left
     * (whether you landed on it or not; Earth on your first trip), and the world you are
     * heading for turns at the top right, coming a little closer as you go.
     */
    private void drawAlienSpace(Graphics2D g, double progress) {

        int cx = orbitX(tick, 56, 28, 80 * 60, 2.0);
        int cy = orbitY(tick, 445, 14, 80 * 60, 2.0);
        if (leftBehind == null) {
            drawTurningEarth(g, cx, cy, PlanetArt.FAR_RADIUS);
        } else {
            leftBehind.drawTurning(g, cx, cy, PlanetArt.FAR_RADIUS, tick);
        }

        if (ahead != null) {
            int ar = (int) (44 + 28 * progress) / 4 * 4;                // in steps of 4, so few sizes are painted
            ahead.drawTurning(g, orbitX(tick, 700, 22, 70 * 60, Math.PI), orbitY(tick, 130, 12, 70 * 60, Math.PI), ar, tick);
        }
    }

    // ---------------------------------------------------------------
    // SKY, NEBULA AND STARS
    // ---------------------------------------------------------------

    private void drawSky(Graphics2D g) {

        Color top;
        Color bottom;

        switch (scene) {
            case MOTHERSHIP:
                top = new Color(12, 4, 26);
                bottom = new Color(30, 6, 32);
                break;
            case WORMHOLE:
                top = new Color(8, 5, 30);
                bottom = new Color(22, 8, 48);
                break;
            case DEEP_SPACE:
                top = new Color(5, 6, 22);
                bottom = new Color(14, 8, 36);
                break;
            case BLACK_HOLE:
                top = new Color(3, 2, 10);
                bottom = new Color(10, 4, 16);
                break;
            default:
                top = new Color(5, 8, 25);
                bottom = new Color(8, 10, 32);
                break;
        }

        g.setPaint(new GradientPaint(0, 0, top, 0, height, bottom));
        g.fillRect(0, 0, width, height);
    }

    /** Copies the sky picture, painting it once for each scene. */
    private void drawSkyCached(Graphics2D g) {

        if (skyImage == null || skyScene != scene) {

            skyImage = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            Graphics2D sky = skyImage.createGraphics();
            drawSky(sky);
            sky.dispose();

            skyScene = scene;
        }

        g.drawImage(skyImage, 0, 0, null);
    }

    private void drawNebula(Graphics2D screen) {

        // The nebula is very soft, so it is painted at a quarter of the size and scaled up.
        // That is far cheaper than painting the big gradients at full size every frame.
        int smallW = width / 4;
        int smallH = height / 4;

        if (nebulaImage == null) {
            nebulaImage = new BufferedImage(smallW, smallH, BufferedImage.TYPE_INT_ARGB);
        }

        Graphics2D g = nebulaImage.createGraphics();
        g.setComposite(AlphaComposite.Clear);
        g.fillRect(0, 0, smallW, smallH);
        g.setComposite(AlphaComposite.SrcOver);
        g.scale(0.25, 0.25);

        Color a;
        Color b;

        switch (scene) {
            case DEEP_SPACE:
                a = new Color(90, 40, 160, 70);
                b = new Color(30, 90, 170, 60);
                break;
            case MOTHERSHIP:
                a = new Color(170, 40, 140, 60);
                b = new Color(80, 30, 160, 55);
                break;
            case WORMHOLE:
                a = new Color(90, 60, 220, 70);
                b = new Color(40, 170, 200, 55);
                break;
            case EARTH:
                a = new Color(30, 70, 160, 45);
                b = new Color(60, 50, 140, 30);
                break;
            case BLACK_HOLE:
                a = new Color(110, 40, 150, 50);
                b = new Color(190, 100, 40, 35);
                break;
            case ALIEN_SPACE:
                // The nebula takes the colours of the world you left
                if (leftBehind != null) {
                    a = UI.alpha(leftBehind.hazard(), 60);
                    b = UI.alpha(leftBehind.creature(), 50);
                } else {
                    a = new Color(90, 40, 160, 70);
                    b = new Color(30, 90, 170, 60);
                }
                break;
            default:
                a = new Color(60, 50, 140, 35);
                b = new Color(20, 70, 130, 30);
                break;
        }

        double drift = Math.sin(tick * 0.004) * 25;

        drawBlob(g, 190 + drift, 150, 280, a);
        drawBlob(g, 640 - drift, 440, 320, b);
        drawBlob(g, 430, 300 + drift, 190, a);

        g.dispose();
        screen.drawImage(nebulaImage, 0, 0, width, height, null);
    }

    private void drawBlob(Graphics2D g, double cx, double cy, float radius, Color color) {

        Color clear = new Color(color.getRed(), color.getGreen(), color.getBlue(), 0);

        g.setPaint(new RadialGradientPaint(
            new Point2D.Double(cx, cy), radius,
            new float[]{0f, 1f},
            new Color[]{color, clear}
        ));

        g.fill(new Ellipse2D.Double(cx - radius, cy - radius, radius * 2, radius * 2));
    }

    // The star colours are made once (making a colour for every star every frame is wasteful)
    private static final Color STAR_DIM = new Color(100, 120, 160);
    private static final Color STAR_MID = new Color(180, 200, 255);

    private void drawStars(Graphics2D g) {

        for (int i = 0; i < STAR_COUNT; i++) {

            if (starSize[i] == 1) {
                g.setColor(STAR_DIM);
            } else if (starSize[i] == 2) {
                g.setColor(STAR_MID);
            } else {
                g.setColor(Color.WHITE);
            }

            if (scene == Scene.WORMHOLE) {
                // Streaks make it feel like we are speeding up (and more so in a surge)
                double len = starSpeed[i] * 6 * (1 + 3 * wormholeSurge);
                if (wormR > 0) {
                    // Their light is bent round the wormhole as they pass it
                    double ring = Math.min(wormR * 1.15, 170);
                    double[] head = WormholeArt.lens(starX[i], starY[i], wormX, wormY, ring);
                    double[] tail = WormholeArt.lens(starX[i] + len, starY[i], wormX, wormY, ring);
                    g.drawLine((int) head[0], (int) head[1], (int) tail[0], (int) tail[1]);
                } else {
                    g.drawLine((int) starX[i], (int) starY[i], (int) (starX[i] + len), (int) starY[i]);
                }
            } else {
                // Plain squares: at this size they look the same, and they are much cheaper than circles
                g.fillRect((int) starX[i], (int) starY[i], starSize[i], starSize[i]);
            }
        }
    }

    // ---------------------------------------------------------------
    // SCENERY
    // ---------------------------------------------------------------

    /** The Earth turning on its axis (one of PlanetArt's globe sizes), with its glow. */
    void drawTurningEarth(Graphics2D g, int cx, int cy, int r) {

        BufferedImage glow = PlanetArt.glow(PlanetArt.paintedSize(r));
        int size = (int) Math.round(glow.getWidth() * r / (double) PlanetArt.paintedSize(r));
        Graphics2D d = (Graphics2D) g.create();
        d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        d.drawImage(glow, cx - size / 2, cy - size / 2, size, size, null);
        d.dispose();
        g.drawImage(PlanetArt.globe(r).image(Globe.turn(tick, TURN_TICKS)), cx - r, cy - r, null);
    }

    /** The Earth. Also used by the story screens, so it is not private. */
    void drawEarth(Graphics2D g, int cx, int cy, int r) {

        if (r < 3) {
            return;
        }

        // The glow around the planet, and the lit planet itself, are pictures kept at a
        // few sizes (see PlanetArt.SIZES). Between them, the next bigger one is scaled down.
        int painted = PlanetArt.paintedSize(r);
        BufferedImage glow = PlanetArt.glow(painted);
        BufferedImage disc = PlanetArt.disc(painted);

        if (painted == r) {
            int half = glow.getWidth() / 2;
            g.drawImage(glow, cx - half, cy - half, null);
            g.drawImage(disc, cx - r, cy - r, null);
            return;
        }

        Graphics2D d = (Graphics2D) g.create();
        d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        int size = (int) Math.round(glow.getWidth() * r / (double) painted);
        d.drawImage(glow, cx - size / 2, cy - size / 2, size, size, null);
        d.drawImage(disc, cx - r, cy - r, 2 * r, 2 * r, null);
        d.dispose();
    }

    // The wormhole's moving parts, from fixed seeds: matter turning in its disk, and
    // motes of dust and light falling in. Each is {phase, angle, speed, size}.
    private static final double[][] DISK = seeds(120, 5);
    private static final double[][] MOTES = seeds(44, 9);

    private static double[][] seeds(int count, long seed) {
        Random r = new Random(seed);
        double[][] s = new double[count][];
        for (int i = 0; i < count; i++) {
            s[i] = new double[]{r.nextDouble(), r.nextDouble(), r.nextDouble(), r.nextDouble()};
        }
        return s;
    }

    /**
     * The wormhole. Also used by the story screens and the cut scenes. From the back:
     *
     *   a halo of bent light, and motes of matter spiralling in;
     *   the far half of its glowing disk;
     *   the throat - a sphere of light from somewhere else - with arms turning inside it;
     *   its bright edge (the photon ring), and a faint echo of it further out;
     *   the near half of the disk, crossing in front;
     *   and the white-hot core.
     */
    void drawWormhole(Graphics2D g, int cx, int cy, int radius) {
        drawWormhole(g, cx, cy, radius, false);
    }

    /**
     * The wormhole, calm or not. Behind a mission ("calm") it leaves out the motes - in
     * a fight they would look like shots - and draws its disk fainter and with less in it.
     */
    void drawWormhole(Graphics2D g, int cx, int cy, int radius, boolean calm) {

        if (radius < 4) {
            return;
        }

        Stroke oldStroke = g.getStroke();
        Shape oldClip = g.getClip();
        double r = radius;
        double pulse = 0.5 + 0.5 * Math.sin(tick * 0.06);

        // The halo: light bent round the wormhole
        float glow = radius * 1.75f;
        g.setPaint(new RadialGradientPaint(
            new Point2D.Float(cx, cy), glow,
            new float[]{0f, 0.45f, 0.62f, 1f},
            new Color[]{new Color(210, 240, 255, 210),
                        new Color(130, 80, 255, 130),
                        new Color(90, 40, 200, 60),
                        new Color(40, 0, 120, 0)}
        ));
        g.fill(new Ellipse2D.Double(cx - glow, cy - glow, glow * 2, glow * 2));

        // Ribbons of gas spiralling in, and ripples spreading out (see WormholeArt)
        WormholeArt.drawRibbons(g, cx, cy, r, wormSpin, wormholeSurge, calm);
        WormholeArt.drawRipples(g, cx, cy, r, wormRipple, wormholeSurge, calm);

        // Motes of matter spiralling in, each with a short tail
        for (double[] m : calm ? new double[0][] : MOTES) {
            double p = (m[0] + tick * (0.003 + m[2] * 0.004)) % 1.0;        // 0 = far out, 1 = at the edge
            double dist = r * (2.7 - p * 1.7);
            double ang = m[1] * Math.PI * 2 + p * 3.4;
            double x = cx + Math.cos(ang) * dist;
            double y = cy + Math.sin(ang) * dist * 0.9;
            double tx = cx + Math.cos(ang - 0.2) * (dist + r * 0.14);
            double ty = cy + Math.sin(ang - 0.2) * (dist + r * 0.14) * 0.9;
            int a = (int) (210 * Math.min(1, p * 2.4) * (1 - Math.max(0, p - 0.85) / 0.15));
            g.setStroke(new BasicStroke((float) (1 + m[3] * 1.6 * Math.min(2.5, r / 120))));
            g.setColor(new Color(205, 225, 255, Math.max(0, Math.min(255, a))));
            g.draw(new Line2D.Double(tx, ty, x, y));
        }

        drawDisk(g, cx, cy, r, false, calm);

        // The throat: a sphere of light from somewhere else, ringed by its bright edge
        g.setPaint(new RadialGradientPaint(
            new Point2D.Float(cx, cy), radius,
            new float[]{0f, 0.35f, 0.78f, 0.93f, 1f},
            new Color[]{new Color(235, 250, 255),
                        new Color(120, 170, 255),
                        new Color(40, 16, 110),
                        new Color(150, 110, 255),
                        new Color(220, 200, 255, 0)}
        ));
        g.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));

        // Spinning spiral arms inside it
        g.clip(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        for (int i = 0; i < 9; i++) {

            float f = i / 9f;
            int ar = (int) (radius * (0.2 + f * 0.85));

            g.setStroke(new BasicStroke(2f + (1 - f) * 3f));
            g.setColor(new Color(130 + (int) (100 * (1 - f)),
                                 100 + (int) (120 * (1 - f)),
                                 255, 190 - i * 12));

            int start = (int) (tick * (3 + (1 - f) * 4) + i * 40) % 360;
            g.drawArc(cx - ar, cy - ar, ar * 2, ar * 2, start, 110);
            g.drawArc(cx - ar, cy - ar, ar * 2, ar * 2, start + 180, 80);
        }
        g.setClip(oldClip);

        // The photon ring, and a fainter echo of it further out
        g.setStroke(new BasicStroke((float) Math.max(1.5, r * 0.03)));
        g.setColor(new Color(235, 225, 255, (int) (150 + 80 * pulse)));
        g.draw(new Ellipse2D.Double(cx - r * 0.98, cy - r * 0.98, r * 1.96, r * 1.96));
        g.setStroke(new BasicStroke(1.2f));
        g.setColor(new Color(190, 170, 255, (int) (55 + 50 * pulse)));
        g.draw(new Ellipse2D.Double(cx - r * 1.16, cy - r * 1.16, r * 2.32, r * 2.32));

        // Lightning crackling round the rim
        WormholeArt.drawLightning(g, cx, cy, r, tick, wormholeSurge, calm);

        drawDisk(g, cx, cy, r, true, calm);

        // The white-hot core
        float core = radius * 0.34f;
        g.setPaint(new RadialGradientPaint(
            new Point2D.Float(cx, cy), core,
            new float[]{0f, 1f},
            new Color[]{new Color(255, 255, 255, 235), new Color(200, 170, 255, 0)}
        ));
        g.fill(new Ellipse2D.Double(cx - core, cy - core, core * 2, core * 2));

        // In a surge the throat blazes
        WormholeArt.drawBlaze(g, cx, cy, r, wormholeSurge);

        g.setStroke(oldStroke);
    }

    /**
     * Half of the wormhole's disk, seen almost edge on: the far half (above the middle)
     * goes behind the throat, the near half in front. A soft band, and bits of matter
     * racing round it - faster near the middle, brighter on the side coming towards us.
     */
    private void drawDisk(Graphics2D g, int cx, int cy, double r, boolean front, boolean calm) {

        double tilt = 0.24;
        double band = r * 1.55;

        // The band itself (flat ends: square ones would stick out past the throat)
        g.setStroke(new BasicStroke((float) (r * 0.22), BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
        g.setColor(new Color(160, 120, 255, front ? 46 : 34));
        g.draw(new Arc2D.Double(cx - band, cy - band * tilt, band * 2, band * 2 * tilt, front ? 180 : 0, 180, Arc2D.OPEN));
        g.setStroke(new BasicStroke((float) Math.max(1.2, r * 0.025)));
        g.setColor(new Color(225, 215, 255, front ? 130 : 80));
        g.draw(new Arc2D.Double(cx - band, cy - band * tilt, band * 2, band * 2 * tilt, front ? 180 : 0, 180, Arc2D.OPEN));

        // The matter racing round it
        double size = Math.min(9, Math.max(1.2, r / 70));
        for (int i = 0; i < DISK.length; i += calm ? 3 : 1) {
            double[] d = DISK[i];
            double rr = r * (1.18 + d[0] * 0.85);
            double speed = 0.022 / (0.35 + d[0]);
            double ang = d[1] * Math.PI * 2 + tick * speed;
            double s = Math.sin(ang);
            if ((s >= 0) != front) {
                continue;
            }
            double x = cx + Math.cos(ang) * rr;
            double y = cy + s * rr * tilt;
            double px = cx + Math.cos(ang - 0.07) * rr;
            double py = cy + Math.sin(ang - 0.07) * rr * tilt;
            double bright = 0.45 + 0.55 * (0.5 - 0.5 * Math.cos(ang));        // the left side comes towards us
            int a = (int) (255 * bright * (front ? 0.95 : 0.6) * (calm ? 0.55 : 1));
            Color c = (d[3] > 0.82) ? new Color(255, 205, 240, a)
                    : (d[0] < 0.4 ? new Color(225, 240, 255, a) : new Color(185, 140, 255, a));
            g.setStroke(new BasicStroke((float) (size * (0.6 + d[3] * 0.8)), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(c);
            g.draw(new Line2D.Double(px, py, x, y));
        }
    }
}
