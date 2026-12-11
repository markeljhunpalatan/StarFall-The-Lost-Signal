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
 * A solar flare in a space battle. A star swells at the edge of the screen for a few
 * seconds (the warning), then throws out a wave of light that sweeps across the screen.
 * When the wave reaches your ship it knocks some of its systems offline (see
 * FlareDirector for what that does, and how they come back).
 *
 * Each kind of star has its own colour, like real stars: cool red dwarfs give weak
 * flares that only shut a system down for a while, hot blue giants give fierce ones that
 * shut everything down and damage it too. The warning says which star it is and which
 * systems are at risk, so you can get a shield up or boost through the wave in time.
 */
final class SolarFlare {

    /** The kinds of star, coolest first. */
    enum Star {

        // title, spectral class, colour, seconds offline, damage to each system hit (%), what it hits
        RED_DWARF("Red dwarf", "M", new Color(255, 96, 72), 6, 0, ShipParts.ENGINES),
        ORANGE("Orange star", "K", new Color(255, 156, 64), 8, 0, ShipParts.FEED),
        YELLOW("Yellow star", "G", new Color(255, 222, 92), 9, 10, ShipParts.CANNONS),
        WHITE("White star", "A", new Color(232, 240, 255), 10, 12, TWO_SYSTEMS),
        BLUE_GIANT("Blue giant", "O", new Color(112, 170, 255), 10, 15, ALL_SYSTEMS);

        final String title;
        final String spectral;
        final Color color;
        final int outageSeconds;
        final double damage;
        private final int hits;

        Star(String title, String spectral, Color color, int outageSeconds, double damage, int hits) {
            this.title = title;
            this.spectral = spectral;
            this.color = color;
            this.outageSeconds = outageSeconds;
            this.damage = damage;
            this.hits = hits;
        }

        /** How common its flares are: red dwarfs are the most common stars, blue giants the rarest. */
        int weight() {
            return values().length - ordinal();
        }

        /** True if its flare damages the systems it hits, not only shuts them down. */
        boolean damages() {
            return damage > 0;
        }

        /** What its flares shut down, for the help page. */
        String hitsText() {
            if (hits == ALL_SYSTEMS) {
                return "All three systems";
            }
            if (hits == TWO_SYSTEMS) {
                return "Any two systems";
            }
            return ShipParts.NAMES[hits].charAt(0) + ShipParts.NAMES[hits].substring(1).toLowerCase();
        }

        /** The systems one of its flares hits (see ShipParts). */
        int[] systems(Random random) {

            if (hits == ALL_SYSTEMS) {
                return new int[]{ShipParts.CANNONS, ShipParts.FEED, ShipParts.ENGINES};
            }
            if (hits == TWO_SYSTEMS) {
                int spared = random.nextInt(ShipParts.COUNT);
                int[] two = new int[2];
                for (int part = 0, n = 0; part < ShipParts.COUNT; part++) {
                    if (part != spared) {
                        two[n++] = part;
                    }
                }
                return two;
            }
            return new int[]{hits};
        }
    }

    // What a star's flare hits, besides one system: two of them at random, or all three
    private static final int TWO_SYSTEMS = -2;
    private static final int ALL_SYSTEMS = -3;

    static final int WARN_TICKS = 150;      // 2.5 s: the star swells at the edge of the screen
    static final int WAVE_TICKS = 48;       // the wave crossing the screen
    static final int AFTER_TICKS = 40;      // the glow dying away

    private static final int W = GamePanel.SCREEN_WIDTH;
    private static final int H = GamePanel.SCREEN_HEIGHT;
    private static final double STAR_R = 120;       // the star, mostly off the edge of the screen
    private static final double WAVE_REACH = 1050;  // far enough to cross the whole screen

    // Where the arches of fire rise from the star (angle from the screen side, radians) and how wide they are
    private static final double[] LOOP_ANGLES = {-0.78, -0.33, 0.1, 0.46, 0.86};
    private static final double[] LOOP_WIDTHS = {0.10, 0.15, 0.12, 0.17, 0.09};

    final Star star;
    final int[] systems;
    final double sx;                // the star's centre (off the edge of the screen)
    final double sy;
    int tick = 0;
    boolean struck = false;         // the wave has reached the ship

    SolarFlare(Star star, int[] systems, boolean fromLeft, double y) {
        this.star = star;
        this.systems = systems;
        this.sx = fromLeft ? -90 : W + 90;
        this.sy = y;
    }

    void update() {
        tick++;
    }

    boolean warning() {
        return tick < WARN_TICKS;
    }

    boolean waveLaunched() {
        return tick == WARN_TICKS;
    }

    boolean finished() {
        return tick >= WARN_TICKS + WAVE_TICKS + AFTER_TICKS;
    }

    /** How far the wave has got from the star's centre. */
    double waveRadius() {
        double t = Math.min(1.0, Math.max(0, tick - WARN_TICKS) / (double) WAVE_TICKS);
        return STAR_R + (WAVE_REACH - STAR_R) * t;
    }

    /** True once the wave has got as far as this point. */
    boolean reaches(double x, double y) {
        return tick >= WARN_TICKS && waveRadius() >= Math.hypot(x - sx, y - sy);
    }

    /** The systems at risk, e.g. "CANNONS", "CANNONS AND ENGINES" or "ALL SYSTEMS". */
    String systemsText() {

        if (systems.length == ShipParts.COUNT) {
            return "ALL SYSTEMS";
        }
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < systems.length; i++) {
            if (i > 0) {
                text.append(i == systems.length - 1 ? " AND " : ", ");
            }
            text.append(ShipParts.NAMES[systems[i]]);
        }
        return text.toString();
    }

    // ---------------------------------------------------------------
    // DRAWING
    // ---------------------------------------------------------------

    /** How bright the star is: it swells through the warning, blazes as the wave goes out, then fades. */
    private double glow() {

        if (tick < WARN_TICKS) {
            double t = tick / (double) WARN_TICKS;
            return 0.25 + 0.75 * t * t;
        }
        int after = tick - WARN_TICKS - WAVE_TICKS;
        return (after <= 0) ? 1.0 : Math.max(0, 1.0 - after / (double) AFTER_TICKS);
    }

    /** The star at the edge of the screen: its corona, the disc, and loops of fire rising off it. Behind everything. */
    void drawBehind(Graphics2D g, int frame) {

        double glow = glow();
        if (glow <= 0) {
            return;
        }

        Graphics2D d = (Graphics2D) g.create();
        d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Color c = star.color;
        double pulse = 1.0 + 0.06 * Math.sin(frame * 0.25) * glow;

        // The corona, swelling
        float corona = (float) (STAR_R * (1.6 + 0.9 * glow) * pulse);
        d.setPaint(new RadialGradientPaint(new Point2D.Double(sx, sy), corona, new float[]{0.35f, 0.6f, 1f},
            new Color[]{UI.alpha(c, (int) (170 * glow)), UI.alpha(c, (int) (60 * glow)), UI.alpha(c, 0)}));
        d.fill(new Ellipse2D.Double(sx - corona, sy - corona, corona * 2, corona * 2));

        // Arches of fire (prominences) rising off the surface, each growing and fading in turn
        BasicStroke wide = new BasicStroke(7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        BasicStroke thin = new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
        Color hot = UI.mix(c, Color.WHITE, 0.35);
        for (int i = 0; i < LOOP_ANGLES.length; i++) {
            double life = (frame * 0.008 + i * 0.37) % 1.0;
            double strength = Math.sin(Math.PI * life) * glow;
            double a = (sx < 0 ? 0 : Math.PI) + LOOP_ANGLES[i];
            double half = LOOP_WIDTHS[i];
            double top = STAR_R + STAR_R * (0.15 + 0.35 * life) * (0.6 + 0.6 * glow);
            Path2D loop = new Path2D.Double();
            loop.moveTo(sx + Math.cos(a - half) * STAR_R, sy + Math.sin(a - half) * STAR_R);
            loop.curveTo(sx + Math.cos(a - half * 1.4) * top, sy + Math.sin(a - half * 1.4) * top,
                         sx + Math.cos(a + half * 1.4) * top, sy + Math.sin(a + half * 1.4) * top,
                         sx + Math.cos(a + half) * STAR_R, sy + Math.sin(a + half) * STAR_R);
            d.setStroke(wide);
            d.setColor(UI.alpha(c, (int) (70 * strength)));
            d.draw(loop);
            d.setStroke(thin);
            d.setColor(UI.alpha(hot, (int) (220 * strength)));
            d.draw(loop);
        }

        // The star itself: white-hot in the middle, its own colour at the edge
        d.setPaint(new RadialGradientPaint(new Point2D.Double(sx, sy), (float) STAR_R, new float[]{0f, 0.55f, 1f},
            new Color[]{UI.alpha(Color.WHITE, (int) (255 * glow)), UI.alpha(UI.mix(c, Color.WHITE, 0.45), (int) (255 * glow)),
                        UI.alpha(c, (int) (235 * glow))}));
        d.fill(new Ellipse2D.Double(sx - STAR_R, sy - STAR_R, STAR_R * 2, STAR_R * 2));
        d.dispose();
    }

    /** The wave of light sweeping out from the star, over the battle. */
    void drawFront(Graphics2D g) {

        if (tick < WARN_TICKS || tick >= WARN_TICKS + WAVE_TICKS + AFTER_TICKS) {
            return;
        }

        Graphics2D d = (Graphics2D) g.create();
        d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Color c = star.color;
        double r = waveRadius();
        double t = Math.min(1.0, (tick - WARN_TICKS) / (double) WAVE_TICKS);
        double fade = (tick < WARN_TICKS + WAVE_TICKS) ? 1.0 : 1.0 - (tick - WARN_TICKS - WAVE_TICKS) / (double) AFTER_TICKS;

        // Behind the wave, everything is bathed in the star's light
        d.setColor(UI.alpha(c, (int) (55 * (1.0 - t * 0.5) * fade)));
        d.fill(new Ellipse2D.Double(sx - r, sy - r, r * 2, r * 2));

        // The wave front: a wide glow, a bright band, and a white-hot edge
        if (tick < WARN_TICKS + WAVE_TICKS) {
            Ellipse2D ring = new Ellipse2D.Double(sx - r, sy - r, r * 2, r * 2);
            d.setStroke(new BasicStroke(70f));
            d.setColor(UI.alpha(c, 50));
            d.draw(ring);
            d.setStroke(new BasicStroke(26f));
            d.setColor(UI.alpha(c, 140));
            d.draw(ring);
            d.setStroke(new BasicStroke(7f));
            d.setColor(UI.alpha(UI.mix(c, Color.WHITE, 0.7), 230));
            d.draw(ring);
        }
        d.dispose();
    }

    /** The warning under the top bar: which star, what it will hit, and how long until it does. */
    void drawWarning(Graphics2D g, int frame) {
        drawWarning(g, frame, null);
    }

    /** The warning, with a line on how to beat it (tip) when one is given. */
    void drawWarning(Graphics2D g, int frame, String tip) {

        if (!warning()) {
            return;
        }

        Color c = star.color;
        int w = 268;                // narrow enough to clear the quest tracker on the left
        int x = W / 2 - w / 2;
        int y = 64;
        int h = (tip == null) ? 60 : 74;
        boolean blink = (frame / 10) % 2 == 0;

        g.setColor(new Color(10, 8, 20, 215));
        UI.pixelFill(g, x, y, w, h, 14);
        g.setStroke(new BasicStroke(1.6f));
        g.setColor(UI.alpha(c, blink ? 255 : 140));
        UI.pixelDraw(g, x, y, w, h, 14);

        UI.icon(g, UI.Icon.STAR, x + 20, y + 18, 15, c);
        String title = "SOLAR FLARE - " + star.title.toUpperCase() + " (" + star.spectral + ")";
        UI.fit(g, title, true, 13f, w - 46);
        g.setColor(c);
        g.drawString(title, x + 34, y + 22);

        String what = systemsText() + " WILL GO DOWN FOR " + star.outageSeconds + "s";
        UI.fit(g, what, true, 10f, w - 46);
        g.setColor(UI.TEXT);
        g.drawString(what, x + 34, y + 36);

        g.setFont(UI.bold(10f));
        g.setColor(star.damages() ? UI.ORANGE : UI.MUTED);
        g.drawString(star.damages() ? "AND TAKE " + (int) star.damage + "% DAMAGE" : "A SHUTDOWN ONLY, NO DAMAGE", x + 34, y + 48);

        if (tip != null) {
            String line = "Counter: " + tip;
            UI.fit(g, line, false, 10f, w - 46);
            g.setColor(UI.GREEN);
            g.drawString(line, x + 34, y + 61);
        }

        // The time left before the wave, running out
        double left = 1.0 - tick / (double) WARN_TICKS;
        g.setColor(UI.alpha(c, 70));
        g.fillRect(x + 12, y + h - 6, w - 24, 3);
        g.setColor(c);
        g.fillRect(x + 12, y + h - 6, (int) ((w - 24) * left), 3);
    }

    /** A crackle of electricity round a system that is offline: at the guns, the middle, or the engines. */
    static void drawSparks(Graphics2D g, Player player, int part, Color color, int frame) {

        Random r = new Random(frame / 3 * 31L + part * 977L);
        double cx = player.getCenterX();
        double cy = player.getCenterY() + (part - 1) * 14;        // cannons at the front (top), engines at the back
        Graphics2D d = (Graphics2D) g.create();
        d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        d.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int arc = 0; arc < 2; arc++) {
            double x = cx + (r.nextDouble() - 0.5) * 34;
            double y = cy + (r.nextDouble() - 0.5) * 10;
            Path2D bolt = new Path2D.Double();
            bolt.moveTo(x, y);
            for (int k = 0; k < 4; k++) {
                x += (r.nextDouble() - 0.5) * 14;
                y += (r.nextDouble() - 0.5) * 10;
                bolt.lineTo(x, y);
            }
            d.setColor(UI.alpha(color, 120));
            d.setStroke(new BasicStroke(3.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            d.draw(bolt);
            d.setColor(UI.alpha(UI.mix(color, Color.WHITE, 0.6), 230));
            d.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            d.draw(bolt);
        }
        d.dispose();
    }

    /** A small glowing star of this kind (for the help page). */
    static void drawStarIcon(Graphics2D g, Star star, int cx, int cy, int r) {

        Graphics2D d = (Graphics2D) g.create();
        d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        float glow = r * 2.2f;
        d.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), glow, new float[]{0.3f, 1f},
            new Color[]{UI.alpha(star.color, 120), UI.alpha(star.color, 0)}));
        d.fill(new Ellipse2D.Double(cx - glow, cy - glow, glow * 2, glow * 2));
        d.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), r, new float[]{0f, 0.55f, 1f},
            new Color[]{Color.WHITE, UI.mix(star.color, Color.WHITE, 0.45), star.color}));
        d.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        d.dispose();
    }

    /** Where the star's light floods the screen as the wave hits the ship: its colour, at this strength (0 to 1). */
    static void drawFlash(Graphics2D g, Color color, double strength) {
        if (strength > 0) {
            g.setColor(UI.alpha(color, (int) (110 * strength)));
            g.fillRect(0, 0, W, H);
        }
    }
}
