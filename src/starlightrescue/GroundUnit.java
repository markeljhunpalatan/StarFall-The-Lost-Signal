package starlightrescue;

import java.awt.Graphics2D;
import java.awt.Rectangle;

/**
 * Anything that moves about on a planet's surface (Expedition mode): the pilot on foot
 * (Explorer), the creatures (Critter), the giant monster (Behemoth) and the allies
 * (Buddy). This base class gives them all the same body: a position and speed, health,
 * and the physics of walking on the Terrain (gravity, landing on ground and ledges,
 * stepping up small rises and stopping at walls). Each kind adds how it thinks and
 * how it looks by filling in update and draw.
 */
abstract class GroundUnit {

    static final double GRAVITY = 0.55;
    static final double MAX_FALL = 12;

    protected double x;                 // top-left corner, in world pixels
    protected double y;
    protected double vx;
    protected double vy;
    protected final int w;
    protected final int h;
    protected boolean onGround;
    protected boolean hitWall;          // it walked into a wall this tick
    protected boolean facingRight = true;
    protected boolean dropThrough;      // falls through ledges this tick
    protected int health;
    protected int maxHealth;
    protected int hurtFlash;

    protected GroundUnit(double x, double y, int w, int h, int health) {
        this.x = x;
        this.y = y;
        this.w = w;
        this.h = h;
        this.health = health;
        this.maxHealth = health;
    }

    /** One tick of this unit: think, move and animate. */
    abstract void update(PlanetLevel level);

    /** Draws it, given where the camera is along the level. */
    abstract void draw(Graphics2D g, int camX, int tick);

    /**
     * Moves one tick with gravity: sideways first (stopping at any rise taller than a
     * step), then down onto the ground or a ledge (ledges can be jumped up through).
     */
    protected void moveOn(Terrain t) {

        hitWall = false;
        double nx = x + vx;
        double feet = y + h;

        if (vx != 0) {
            double edge = (vx > 0) ? nx + w - 1 : nx;
            if (t.topAt(edge) < feet - Terrain.STEP) {
                int c = t.col(edge);
                nx = (vx > 0) ? c * Terrain.TILE - w : (c + 1) * Terrain.TILE;
                hitWall = true;
                vx = 0;
            }
        }
        x = Math.max(t.leftLimit, Math.min(t.width - w, nx));

        vy = Math.min(t.maxFall, vy + t.gravity);
        double oldFeet = y + h;
        double ny = y + vy;
        onGround = false;

        if (vy >= 0) {
            double newFeet = ny + h;
            double land = Double.MAX_VALUE;
            int ground = Math.min(t.topAt(x + 2), t.topAt(x + w - 3));
            if (newFeet >= ground) {
                land = ground;
            }
            if (!dropThrough) {
                for (Rectangle p : t.platforms) {
                    if (x + w > p.x && x < p.x + p.width && oldFeet <= p.y + 1 && newFeet >= p.y && p.y < land) {
                        land = p.y;
                    }
                }
            }
            if (land != Double.MAX_VALUE) {
                ny = land - h;
                vy = 0;
                onGround = true;
            }
        }
        y = ny;
    }

    /** Takes damage (and flashes white for a moment). */
    void hurt(int damage) {
        health -= damage;
        hurtFlash = Math.max(hurtFlash, 4);
    }

    boolean alive() {
        return health > 0;
    }

    Rectangle bounds() {
        return new Rectangle((int) x, (int) y, w, h);
    }

    double centerX() {
        return x + w / 2.0;
    }

    double centerY() {
        return y + h / 2.0;
    }

    /** Where allies aim at it: its middle (a guardian with a weak spot aims them there). */
    double aimX() {
        return centerX();
    }

    double aimY() {
        return centerY();
    }

    int health() {
        return health;
    }

    int maxHealth() {
        return maxHealth;
    }
}
