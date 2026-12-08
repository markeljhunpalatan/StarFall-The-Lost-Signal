package starlightrescue;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;

/** A pickup that floats left across the screen. Fly into it to collect it. */
public class PowerUp {

    public enum Type { REPAIR, RAPID_FIRE, SHIELD, LASER }

    public static final int SIZE = 28;

    private double x;
    private double y;
    private final Type type;
    private int tick = 0;
    private boolean pulled = false;     // caught by the TRACTOR BEAM (see SpaceBattle.tractorPull)

    public PowerUp(double x, double y, Type type) {
        this.x = x;
        this.y = y;
        this.type = type;
    }

    public void update() {
        x -= 2;
        tick++;
    }

    /** Moves toward a point (the ship) by up to this many pixels: the tractor beam pulling it in. */
    public void pullToward(double tx, double ty, double speed) {

        double dx = tx - getCenterX();
        double dy = ty - getCenterY();
        double far = Math.hypot(dx, dy);

        if (far <= speed) {
            x += dx;
            y += dy;
        } else {
            x += dx / far * speed;
            y += dy / far * speed;
        }
    }

    public boolean isPulled() {
        return pulled;
    }

    public void setPulled(boolean pulled) {
        this.pulled = pulled;
    }

    public double getCenterX() {
        return x + SIZE / 2.0;
    }

    public double getCenterY() {
        return y + SIZE / 2.0;
    }

    public boolean isOffScreen() {
        return x + SIZE < 0;
    }

    public Type getType() {
        return type;
    }

    public Rectangle getBounds() {
        return new Rectangle((int) x, (int) y, SIZE, SIZE);
    }

    public void draw(Graphics2D g2) {

        int bob = pulled ? 0 : (int) (Math.sin(tick * 0.1) * 4);     // a caught pickup stops bobbing
        drawIcon(g2, type, (int) x, (int) y + bob, SIZE, tick);
    }

    private static final Color BEAM = new Color(110, 240, 210);

    /**
     * The TRACTOR BEAM holding a caught pickup: a cone of light from the ship's belly
     * (sx, sy) that widens round the pickup, with rings of light running down it to the ship.
     */
    public void drawBeam(Graphics2D g2, double sx, double sy) {

        if (!pulled) {
            return;
        }

        double cx = getCenterX();
        double cy = getCenterY();
        double dx = cx - sx;
        double dy = cy - sy;
        double length = Math.hypot(dx, dy);

        if (length < 6) {
            return;
        }

        Graphics2D g = (Graphics2D) g2.create();
        g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
        g.translate(sx, sy);
        g.rotate(Math.atan2(dy, dx));

        // The cone, brightest at the ship
        double wide = SIZE * 0.75;
        java.awt.geom.Path2D cone = new java.awt.geom.Path2D.Double();
        cone.moveTo(0, -3);
        cone.lineTo(length, -wide);
        cone.lineTo(length, wide);
        cone.lineTo(0, 3);
        cone.closePath();
        g.setPaint(new java.awt.GradientPaint(0, 0, new Color(BEAM.getRed(), BEAM.getGreen(), BEAM.getBlue(), 110),
                                              (float) length, 0, new Color(BEAM.getRed(), BEAM.getGreen(), BEAM.getBlue(), 25)));
        g.fill(cone);

        // Rings running down the beam to the ship
        g.setStroke(new BasicStroke(1.6f));
        for (int i = 0; i < 3; i++) {
            double t = 1.0 - ((tick * 0.05 + i / 3.0) % 1.0);
            double along = length * t;
            double half = 3 + (wide - 3) * t;
            g.setColor(new Color(BEAM.getRed(), BEAM.getGreen(), BEAM.getBlue(), (int) (60 + 140 * (1 - t))));
            g.drawLine((int) along, (int) -half, (int) along, (int) half);
        }

        g.dispose();
    }

    /** Also used by the HOW TO PLAY screen, so it is static. */
    public static void drawIcon(Graphics2D g2, Type type, int x, int y, int size, int tick) {

        Color base;

        switch (type) {
            case REPAIR:
                base = new Color(60, 200, 90);
                break;
            case RAPID_FIRE:
                base = new Color(255, 170, 30);
                break;
            case LASER:
                base = new Color(200, 90, 255);
                break;
            default:
                base = new Color(50, 190, 255);
                break;
        }

        // Pulsing glow
        int pulse = (int) (Math.sin(tick * 0.15) * 3) + 5;
        g2.setColor(new Color(base.getRed(), base.getGreen(), base.getBlue(), 70));
        g2.fillOval(x - pulse, y - pulse, size + pulse * 2, size + pulse * 2);

        g2.setColor(base.darker().darker());
        g2.fillOval(x, y, size, size);
        g2.setColor(base);
        g2.fillOval(x + 2, y + 2, size - 4, size - 4);

        g2.setColor(Color.WHITE);

        int cx = x + size / 2;
        int cy = y + size / 2;
        int u = size / 14;   // one "unit" so the icon scales with the size

        switch (type) {

            case REPAIR:
                g2.fillRect(cx - u, cy - 5 * u / 2, 2 * u, 5 * u);
                g2.fillRect(cx - 5 * u / 2, cy - u, 5 * u, 2 * u);
                break;

            case RAPID_FIRE:
                g2.fillPolygon(
                    new int[]{cx + u, cx - 3 * u, cx - u / 2, cx - u, cx + 3 * u, cx + u / 2},
                    new int[]{cy - 5 * u, cy + u / 2, cy + u / 2, cy + 5 * u, cy - u / 2, cy - u / 2},
                    6
                );
                break;

            case LASER:
                // A beam with an emitter at one end
                g2.fillRect(cx - 5 * u, cy - u / 2, 10 * u, u);
                g2.fillOval(cx - 6 * u, cy - u, 2 * u, 2 * u);
                break;

            default:
                java.awt.Stroke old = g2.getStroke();
                g2.setStroke(new BasicStroke(Math.max(2f, u * 1.4f)));
                g2.drawOval(cx - 3 * u, cy - 3 * u, 6 * u, 6 * u);
                g2.setStroke(old);
                break;
        }
    }
}
