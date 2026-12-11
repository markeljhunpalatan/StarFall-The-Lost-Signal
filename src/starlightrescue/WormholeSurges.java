package starlightrescue;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.util.Random;

/**
 * Surges of the wormhole, in its mission (Adventure mission 4). Every half minute or so it
 * gathers itself and bursts:
 *
 *   CHARGE (1.5 s) - rings of light close in on it and streaks of light are pulled in, its
 *                    ribbons of gas whirl faster and lightning crackles round its rim
 *   WAVE   (1.8 s) - its throat blazes, and a shockwave rolls out across the whole screen,
 *                    split into colours at its edges like light through a prism. The stars
 *                    race past for a moment and the screen shakes.
 *
 * A surge is only a sight and a sound: it does nothing to the ship or the aliens. It waits
 * while a solar flare is on its way or a boss is arriving or dying, so they never pile up.
 * How strong it is (0 to 1) is passed to SpaceBackground, which makes the wormhole itself
 * stronger (see WormholeArt).
 */
final class WormholeSurges {

    static final int CHARGE_TICKS = 90;
    static final int WAVE_TICKS = 110;

    private static final int STREAKS = 18;
    private static final Color EDGE = new Color(220, 240, 255);
    private static final Color BAND = new Color(150, 110, 255);
    private static final Color MAGENTA = new Color(255, 90, 200);
    private static final Color CYAN = new Color(90, 230, 255);

    private final GamePanel game;
    private final Random random = new Random();

    private int nextIn;                 // ticks until the next surge starts
    int tick = -1;                      // how far into a surge (-1 = none)

    WormholeSurges(GamePanel game) {
        this.game = game;
    }

    /** A new battle: no surge, and the first one 12 to 16 seconds off. */
    void reset() {
        tick = -1;
        nextIn = seconds(12, 16);
        game.background.setWormholeSurge(0);
    }

    private int seconds(int min, int max) {
        return (min + random.nextInt(max - min + 1)) * GamePanel.TICKS_PER_SECOND;
    }

    boolean active() {
        return tick >= 0;
    }

    boolean charging() {
        return tick >= 0 && tick < CHARGE_TICKS;
    }

    // ---------------------------------------------------------------
    // EACH TICK OF THE BATTLE
    // ---------------------------------------------------------------

    void update() {

        if (game.background.scene() != SpaceBackground.Scene.WORMHOLE) {
            tick = -1;
            game.background.setWormholeSurge(0);
            return;
        }

        if (tick >= 0) {
            tick++;
            if (tick == CHARGE_TICKS) {
                game.sound.play(SoundManager.Sfx.WORMHOLE_SURGE);         // it bursts
                game.shakeTimer = Math.max(game.shakeTimer, 12);
            }
            if (tick >= CHARGE_TICKS + WAVE_TICKS) {
                tick = -1;
                nextIn = seconds(24, 34);
            }
        } else if (--nextIn <= 0) {
            boolean busy = game.flares.flare != null
                || (game.boss != null && game.boss.isEntering()) || game.bossDeathTimer > 0 || game.warningTimer > 0 || game.bossIncoming > 0;
            if (busy) {
                nextIn = GamePanel.TICKS_PER_SECOND;                         // try again in a second
            } else {
                tick = 0;
                game.sound.play(SoundManager.Sfx.WORMHOLE_CHARGE);        // it gathers itself
            }
        }

        game.background.setWormholeSurge(strength());
    }

    /** How strong the surge is now: building up while it charges, at its height as it bursts, then dying away. */
    double strength() {
        if (tick < 0) {
            return 0;
        }
        if (tick < CHARGE_TICKS) {
            double p = tick / (double) CHARGE_TICKS;
            return p * p;
        }
        double q = (tick - CHARGE_TICKS) / (double) WAVE_TICKS;
        return Math.pow(Math.max(0, 1 - q), 1.5);
    }

    // ---------------------------------------------------------------
    // DRAWING (over the background, behind the ships)
    // ---------------------------------------------------------------

    void draw(Graphics2D g) {

        double[] hole = game.background.wormhole();
        if (tick < 0 || hole[2] <= 0) {
            return;
        }

        Graphics2D d = (Graphics2D) g.create();
        d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        if (tick < CHARGE_TICKS) {
            drawCharge(d, hole[0], hole[1], hole[2], tick / (double) CHARGE_TICKS);
        } else {
            drawWave(d, hole[0], hole[1], hole[2], (tick - CHARGE_TICKS) / (double) WAVE_TICKS);
        }
        d.dispose();
    }

    /** Charging: rings of light closing in on the wormhole, and streaks of light pulled into it. p: 0 to 1. */
    private void drawCharge(Graphics2D d, double cx, double cy, double r, double p) {

        d.setStroke(new BasicStroke(2f));
        for (int k = 0; k < 3; k++) {
            double frac = (p * 1.5 + k / 3.0) % 1.0;                 // 0 far out, 1 at the edge
            double rr = r + (1 - frac) * 520;
            d.setColor(UI.alpha(CYAN, (int) (130 * p * frac)));
            d.draw(new Ellipse2D.Double(cx - rr, cy - rr, rr * 2, rr * 2));
        }

        d.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int k = 0; k < STREAKS; k++) {
            double angle = k * 2.399 + 0.4;                           // spread evenly round (the golden angle)
            double run = (tick * 0.03 + k * 0.37) % 1.0;
            double dist = r * 1.1 + (1 - run) * 480;
            double x1 = cx + Math.cos(angle) * dist;
            double y1 = cy + Math.sin(angle) * dist;
            double x2 = cx + Math.cos(angle) * (dist + 46);
            double y2 = cy + Math.sin(angle) * (dist + 46);
            d.setColor(UI.alpha(EDGE, (int) (150 * p * Math.min(1, run * 4))));
            d.draw(new Line2D.Double(x1, y1, x2, y2));
        }
    }

    /** The burst: a flash in the throat and a shockwave rolling out past the edges of the screen. q: 0 to 1. */
    private void drawWave(Graphics2D d, double cx, double cy, double r, double q) {

        double fade = 1 - q;

        // The flash in the throat
        double flash = fade * fade * fade;
        float reach = (float) (r * 2.2);
        d.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), reach, new float[]{0f, 1f},
            new Color[]{new Color(255, 255, 255, (int) (220 * flash)), new Color(170, 140, 255, 0)}));
        d.fill(new Ellipse2D.Double(cx - reach, cy - reach, reach * 2, reach * 2));

        // The shockwave: a soft band, a bright edge, and colours split either side of it
        double rr = r + Transition.easeOut(q) * 1000;
        ring(d, cx, cy, rr, 26f, UI.alpha(BAND, (int) (50 * fade)));
        ring(d, cx, cy, rr - 10, 2f, UI.alpha(MAGENTA, (int) (110 * fade)));
        ring(d, cx, cy, rr + 5, 2f, UI.alpha(CYAN, (int) (110 * fade)));
        ring(d, cx, cy, rr, 3f, UI.alpha(EDGE, (int) (220 * fade)));

        // A fainter echo following it out
        double later = Math.max(0, q - 0.18) / 0.82;
        if (later > 0) {
            ring(d, cx, cy, r + Transition.easeOut(later) * 800, 2f, UI.alpha(EDGE, (int) (90 * fade)));
        }
    }

    private static void ring(Graphics2D d, double cx, double cy, double r, float width, Color c) {
        d.setStroke(new BasicStroke(width));
        d.setColor(c);
        d.draw(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
    }
}
