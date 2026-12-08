package starlightrescue;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.util.Random;

/**
 * More life for the wormhole (see SpaceBackground.drawWormhole), wherever it is drawn:
 *
 *   - ribbons of glowing gas spiralling in round it, turning slowly
 *   - ripples in space spreading out from its edge
 *   - lightning crackling round the rim of its throat
 *
 * A surge (see WormholeSurges) makes all of them stronger: the ribbons whirl, the ripples
 * come faster and brighter, the lightning crackles all the way round and the throat blazes.
 * And the starlight passing the wormhole is bent round it (see lens).
 *
 * Nothing here is kept between frames: how far the ribbons have turned and the ripples
 * have spread is passed in (SpaceBackground keeps it), so a surge can speed them up smoothly.
 */
final class WormholeArt {

    private static final int ARMS = 5;
    private static final int STEPS = 28;            // points along each ribbon
    private static final Color GAS_OUT = new Color(110, 60, 230);
    private static final Color GAS_IN = new Color(150, 220, 255);
    private static final Color BOLT = new Color(190, 235, 255);
    private static final int BOLTS = 7;

    /** One ripple spreads out from the wormhole every this many steps of the ripple clock. */
    static final double RIPPLE_EVERY = 150;

    private WormholeArt() { }

    /**
     * Ribbons of gas spiralling in round the wormhole, faint where they begin far out and
     * where they reach its edge. spin: how far they have turned (radians).
     */
    static void drawRibbons(Graphics2D g, double cx, double cy, double r, double spin, double surge, boolean calm) {

        Graphics2D d = (Graphics2D) g.create();
        d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        double strength = (calm ? 0.75 : 1.0) * (1 + 0.9 * surge);
        BasicStroke wide = new BasicStroke((float) Math.max(3, r * 0.16), BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND);
        BasicStroke thin = new BasicStroke((float) Math.max(1.2, r * 0.03), BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND);

        // The colour and strength go by the distance from the wormhole: nothing at its edge,
        // bright cyan just outside, violet further out, fading away at the far end
        float reach = (float) (r * 3.45);
        float[] stops = {0f, (float) (1.0 / 3.45), (float) (1.35 / 3.45), (float) (2.5 / 3.45), 1f};
        RadialGradientPaint wideLight = new RadialGradientPaint(new Point2D.Double(cx, cy), reach, stops, new Color[]{
            UI.alpha(GAS_IN, 0), UI.alpha(GAS_IN, 0), UI.alpha(GAS_IN, (int) (30 * strength)),
            UI.alpha(GAS_OUT, (int) (26 * strength)), UI.alpha(GAS_OUT, 0)});
        RadialGradientPaint thinLight = new RadialGradientPaint(new Point2D.Double(cx, cy), reach, stops, new Color[]{
            UI.alpha(GAS_IN, 0), UI.alpha(GAS_IN, 0), UI.alpha(UI.mix(GAS_IN, Color.WHITE, 0.3), (int) (75 * strength)),
            UI.alpha(UI.mix(GAS_OUT, Color.WHITE, 0.3), (int) (55 * strength)), UI.alpha(GAS_OUT, 0)});

        Path2D.Double path = new Path2D.Double();
        for (int arm = 0; arm < ARMS; arm++) {
            double base = arm * Math.PI * 2 / ARMS + spin;
            path.reset();
            for (int j = 0; j <= STEPS; j++) {
                double f = j / (double) STEPS;                          // 0 far out, 1 at the edge
                double rad = r * (1.02 + 2.4 * Math.pow(1 - f, 1.3));
                double a = base + 2.8 * f;
                double x = cx + Math.cos(a) * rad;
                double y = cy + Math.sin(a) * rad * 0.9;
                if (j == 0) {
                    path.moveTo(x, y);
                } else {
                    path.lineTo(x, y);
                }
            }
            d.setStroke(wide);
            d.setPaint(wideLight);
            d.draw(path);
            d.setStroke(thin);
            d.setPaint(thinLight);
            d.draw(path);
        }
        d.dispose();
    }

    /** Rings spreading out from the wormhole's edge and fading. clock: the ripple clock (see RIPPLE_EVERY). */
    static void drawRipples(Graphics2D g, double cx, double cy, double r, double clock, double surge, boolean calm) {

        Graphics2D d = (Graphics2D) g.create();
        d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        d.setStroke(new BasicStroke((float) (1.4 + r * 0.008)));
        for (int k = 0; k < 3; k++) {
            double p = (clock / RIPPLE_EVERY + k / 3.0) % 1.0;
            double rr = r * (1.05 + 1.8 * p);
            double a = 70 * (1 - p) * Math.min(1, p * 5) * (calm ? 0.7 : 1.0) * (1 + surge);
            d.setColor(UI.alpha(UI.mix(GAS_IN, GAS_OUT, p), (int) a));
            d.draw(new Ellipse2D.Double(cx - rr, cy - rr, rr * 2, rr * 2));
        }
        d.dispose();
    }

    /**
     * Lightning crackling round the rim of the throat: short jagged bolts that flicker on and
     * off, a few at a time when it is quiet and all the way round in a surge.
     */
    static void drawLightning(Graphics2D g, double cx, double cy, double r, int tick, double surge, boolean calm) {

        double chance = (calm ? 0.12 : 0.25) + 0.75 * surge;
        int flicker = tick / 4;                                   // a new set of bolts 15 times a second
        Graphics2D d = (Graphics2D) g.create();
        d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        BasicStroke glow = new BasicStroke((float) Math.max(2.5, r * 0.025), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        BasicStroke core = new BasicStroke(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        Path2D.Double bolt = new Path2D.Double();

        for (int k = 0; k < BOLTS; k++) {
            Random rnd = new Random(flicker * 7919L + k * 131L);
            if (rnd.nextDouble() > chance) {
                continue;
            }
            double start = rnd.nextDouble() * Math.PI * 2;
            double span = 0.35 + rnd.nextDouble() * 0.5;
            bolt.reset();
            for (int j = 0; j <= 8; j++) {
                double a = start + span * j / 8;
                double rr = r * (1.0 + (rnd.nextDouble() - 0.5) * 0.13);
                double x = cx + Math.cos(a) * rr;
                double y = cy + Math.sin(a) * rr;
                if (j == 0) {
                    bolt.moveTo(x, y);
                } else {
                    bolt.lineTo(x, y);
                }
            }
            // Now and then a branch forks outwards
            if (rnd.nextDouble() < 0.4) {
                double a = start + span * rnd.nextDouble();
                double x = cx + Math.cos(a) * r;
                double y = cy + Math.sin(a) * r;
                bolt.moveTo(x, y);
                double out = r * (0.12 + rnd.nextDouble() * 0.15);
                bolt.lineTo(x + Math.cos(a + 0.3) * out * 0.5, y + Math.sin(a + 0.3) * out * 0.5);
                bolt.lineTo(x + Math.cos(a - 0.1) * out, y + Math.sin(a - 0.1) * out);
            }
            d.setStroke(glow);
            d.setColor(UI.alpha(GAS_OUT, (int) (90 * (0.6 + 0.4 * surge))));
            d.draw(bolt);
            d.setStroke(core);
            d.setColor(UI.alpha(BOLT, 230));
            d.draw(bolt);
        }
        d.dispose();
    }

    /** In a surge the throat blazes: a bright white-blue glow over it. */
    static void drawBlaze(Graphics2D g, double cx, double cy, double r, double surge) {

        if (surge <= 0.01) {
            return;
        }
        float reach = (float) (r * 1.5);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), reach, new float[]{0f, 0.5f, 1f},
            new Color[]{new Color(255, 255, 255, (int) (170 * surge)), new Color(170, 210, 255, (int) (90 * surge)), new Color(130, 90, 255, 0)}));
        g.fill(new Ellipse2D.Double(cx - reach, cy - reach, reach * 2, reach * 2));
    }

    /**
     * Where a star at (x, y) is seen past a wormhole at (cx, cy): its light is bent, so it
     * seems pushed out from it, most of all when it is nearly behind it (a star right behind
     * is seen as a ring this big). Returns {x, y, stretch}: stretch is how much it is drawn
     * out round the ring (1 = not at all).
     */
    static double[] lens(double x, double y, double cx, double cy, double ring) {
        double dx = x - cx;
        double dy = y - cy;
        double dist = Math.hypot(dx, dy);
        double ux = (dist > 1e-9) ? dx / dist : 1;               // which way it is from the wormhole
        double uy = (dist > 1e-9) ? dy / dist : 0;
        double b = Math.max(0.5, dist);
        double seen = (b + Math.sqrt(b * b + 4 * ring * ring)) / 2;
        return new double[]{cx + ux * seen, cy + uy * seen, seen / b};
    }
}
