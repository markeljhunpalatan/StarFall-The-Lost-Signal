package starlightrescue;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.RadialGradientPaint;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.awt.image.RescaleOp;
import java.util.HashMap;
import java.util.Map;

/**
 * The player's spaceship.
 *
 * It moves with W/S (up/down) and A/D (left/right, across the whole screen).
 * SHIP BOOST: SHIFT boosts once the ENGINES MK II upgrade is bought.
 *
 * THE LOOK CHANGES WITH THE UPGRADES. Each ship class (see Upgrades.getClassIndex)
 * flies a different ship from the artwork pack (resources/sprites/ship). The class
 * also sets the colour scheme (the hull's colours turn round the colour wheel) and
 * the size: each class is drawn a little bigger than the one before, but the ship
 * never grows to the size of a boss (see DRAW_WIDTH).
 *
 * The ship is alive while you fly: the exhaust flames cycle through their frames,
 * the ship bobs and tilts with its movement, and three small lights blink on the hull.
 * The upgrades show on it too:
 *   - ENGINES     : one, two or three exhaust nozzles
 *   - CANNONS     : the muzzle glows in the ship's own colour, like its shots
 *   - CANNONS MAX : a laser emitter under the nose
 *   - ENGINES MK II: a glowing thruster behind the flames
 *   - HULL MK II  : green nano-repair sparkles travelling around the hull
 * Damaged parts show too: smoking engines and sparking guns.
 *
 * THE ENGINE TRAIL: a ribbon of light streams from the exhaust, in the colour of the ship's
 * shots. It drifts back as the ship flies on, so it curves when the ship turns, grows with
 * the ENGINES upgrade, flares while boosting and fades when the engines are damaged.
 *
 * THE BOOST (SHIFT) has its own animation, the same on every ship but sized to its hull
 * and in the colour of its shots: the hull flashes, a ring of light and a puff of sparks
 * burst where the dash starts, small side jets fire against the way it dashes, the ship
 * stretches along the dash and settles at the end, and it leaves glowing ghosts of
 * itself and streaks of light along its path.
 */
public class Player {

    // How far left / right the ship may fly. To make the ship move ONLY up and
    // down (like the original design), set MAX_X equal to START_X.
    static final int START_X = 50;
    static final int MIN_X = 20;
    static final int MAX_X = GamePanel.SCREEN_WIDTH - 60 - 20;   // the whole screen, minus a margin

    // A boost dash: short enough to stop where you want (about 100 px)
    static final int BOOST_TICKS = 10;
    static final int BOOST_SPEED = 10;

    private int x;
    private int y;
    private int previousY;

    // Exact position and speed. The drawn x and y are rounded from these, so the
    // ship can move in fractions of a pixel while it eases up to speed.
    private double exactX;
    private double exactY;
    private double velX;
    private double velY;

    // The hitbox. It follows the ship's size, so it grows with the ship.
    private int width = MIN_WIDTH;
    private int height = MIN_HEIGHT;

    private int speed = 6;

    private boolean movingUp;
    private boolean movingDown;
    private boolean movingLeft;
    private boolean movingRight;

    private boolean blinking;   // flickers while the ship is briefly invulnerable
    private boolean shielded;   // draws the shield (see ShieldArt)
    private int shieldLeft = 0;          // how long a timed shield has left (it flickers near the end)
    private boolean goldShield = false;  // overdrive's shield is gold
    private int breakAge = -1;           // counts up while a broken shield's pieces fly (-1 = not breaking)
    private int tick = 0;       // animation counter

    private int boostTimer = 0;
    private int boostDirection = 0;

    // The boost's look (see drawBoostTrail and drawBoostJets): how long since it started
    // (-1 = no boost), where it started, and the ghosts it leaves along its path
    static final int BOOST_FX_TICKS = 30;           // how long the boost's effects last
    private static final int GHOST_LIFE = 12;       // how long each ghost takes to fade
    private static final int GHOST_GAP = 3;         // a ghost is left every this many ticks of the dash
    private int boostAge = -1;
    private int boostFromX;
    private int boostFromY;
    private final int[][] ghosts = new int[BOOST_TICKS / GHOST_GAP + 1][];  // x, y and age of each ghost (null = none)
    private int ghostNext = 0;

    // The engine trail (see drawTrail): where the exhaust was over the last ticks, drifting
    // back as the ship flies on. trail[trailHead] is the newest point.
    private static final int TRAIL_POINTS = 16;
    private static final double TRAIL_DRIFT = 4.5;  // how far back the trail drifts each tick
    private final double[][] trail = new double[TRAIL_POINTS][2];
    private int trailCount = 0;
    private int trailHead = 0;
    private boolean plain = false;                  // drawPlain: just the ship, no trail or boost effects

    /** The ghost (a flat silhouette in the colour of its shots) of each ship class, made once. */
    private static final Map<Integer, BufferedImage> GHOST_PICTURES = new HashMap<>();

    // The paint job (see Paint and Livery)
    private Paint hullPaint = Paint.HULL_FACTORY;
    private Paint flamePaint = Paint.FLAME_FACTORY;
    private Paint shotPaint = Paint.SHOTS_HULL;
    private Paint decal = Paint.DECAL_NONE;

    // Upgrade levels that decide how the ship looks
    private int engines = 1;
    private int classIndex = 0;
    private int caliber = 0;
    private int boostLevel = 0;
    private int nano = 0;
    private boolean laserCannon = false;   // CANNONS fully upgraded: a laser emitter under the nose
    private int targeting = 0;             // TARGETING: a sight beam ahead of the nose (gold for MK II)
    private boolean targetingMk2 = false;
    private int tractor = 0;               // TRACTOR BEAM: an emitter dish under the belly (two rings for the salvage beam)
    private boolean salvage = false;

    // Part damage: 0 = OK, 1 = damaged, 2 = critical, 3 = broken
    private int cannonDamage = 0;
    private int feedDamage = 0;
    private int engineDamage = 0;

    // ---------- The ship's look: one pack ship for each ship class ----------

    /** Which pack ship (1 - 6, from resources/sprites/ship) each ship class flies. */
    static final int[] SHIP_FOR_CLASS = {2, 3, 1, 4, 5, 6, 6};

    /**
     * How wide each ship class is drawn, in screen pixels. The ship grows as upgrades
     * are bought. The smallest boss is 110 pixels wide, so the ship never reaches it.
     */
    static final double[] DRAW_WIDTH = {56, 60, 64, 68, 72, 78, 84};

    /** The widest the ship may ever be drawn. Keep it below the smallest boss (110 pixels wide). */
    static final double MAX_DRAW_WIDTH = 84;

    /** How far each class's colours turn round the colour wheel. This is the colour effect of each class. */
    static final double[] CLASS_HUE = {0, 75, 160, 330, 260, 200, 30};

    /** The glow behind the ship for each ship class. */
    private static final Color[] CLASS_GLOW = {
        new Color(60, 150, 255), new Color(0, 210, 230), new Color(60, 220, 120), new Color(255, 190, 60),
        new Color(230, 80, 170), new Color(150, 110, 255), new Color(255, 245, 210)
    };

    static final int FLAME_COUNT = 4;

    // The smallest hitbox, and how much of the drawn ship it covers
    private static final int MIN_WIDTH = 56;
    private static final int MIN_HEIGHT = 40;
    private static final double HITBOX_WIDTH_SHARE = 0.85;
    private static final double HITBOX_HEIGHT_SHARE = 0.9;

    // The size of the stand-in hull, used only if the ship pictures are missing
    private static final double FALLBACK_WIDTH = 110;
    private static final double FALLBACK_HEIGHT = 60;

    // Where things sit on each hull, as fractions of its width and height (0, 0 = top left)
    private static final double NOSE_X = 0.94;      // the muzzle
    private static final double NOSE_Y = 0.5;
    private static final double NOZZLE_X = 0.04;    // the exhaust, at the back
    private static final double NOZZLE_Y = 0.5;

    // The three blinking lights: fraction x, fraction y, colour index
    private static final double[][] LIGHTS = {{0.97, 0.58, 0}, {0.66, 0.22, 1}, {0.56, 0.95, 2}};
    private static final Color[] LIGHT_COLOURS = {
        new Color(255, 250, 240), new Color(255, 70, 70), new Color(90, 255, 140)
    };

    // The corners of the diamond the nano-repair sparkles travel around (fractions of the hitbox)
    private static final double[][] NANO_PATH = {{0, 0.5}, {0.583, 0.125}, {1, 0.5}, {0.583, 0.875}};

    /**
     * One ship class's look: its hull picture (coloured for the class), its exhaust
     * frames, and how big it is drawn. Made once per class and kept.
     */
    private static final class Hull {

        private static final Map<Integer, Hull> CACHE = new HashMap<>();

        final int model;                  // which pack ship (1 - 6)
        final BufferedImage picture;      // trimmed to what is drawn; null if the art is missing
        final BufferedImage[] normal;
        final BufferedImage[] turbo;
        final double width;               // size of the picture, in hull pixels
        final double height;
        final double scale;               // hull pixels -> screen pixels
        final double drawWidth;           // how wide it is drawn on screen
        final double drawHeight;
        final float shotHue;              // the ship's main colour (0 - 1): its shots take it (see Bullet)
        private BufferedImage hdPicture;  // the picture in HD, twice the size, made the first time it is shown large
        private BufferedImage[] hdNormal; // the flames in HD, the same way (each frame made when first needed)
        private BufferedImage[] hdTurbo;

        private Hull(int model, BufferedImage picture, BufferedImage[] normal, BufferedImage[] turbo, double drawWidth) {

            this.model = model;
            this.picture = picture;
            this.normal = normal;
            this.turbo = turbo;
            this.width = (picture == null) ? FALLBACK_WIDTH : picture.getWidth();
            this.height = (picture == null) ? FALLBACK_HEIGHT : picture.getHeight();
            double shown = Math.min(drawWidth, MAX_DRAW_WIDTH);
            this.scale = shown / width;
            this.drawWidth = shown;
            this.drawHeight = height * scale;
            float main = Sprites.mainHue(picture);
            this.shotHue = (main >= 0) ? main : 0.55f;
        }

        /** The picture in HD (see Sprites.hd), twice the size. */
        BufferedImage hd() {
            if (hdPicture == null && picture != null) {
                hdPicture = Sprites.hd(picture);
            }
            return hdPicture;
        }

        /** One frame of the engine flame (boosting or not) in HD, twice the size. */
        BufferedImage hdFlame(boolean boosting, int index) {
            BufferedImage[] frames = boosting ? turbo : normal;
            if (boosting && hdTurbo == null) {
                hdTurbo = new BufferedImage[frames.length];
            } else if (!boosting && hdNormal == null) {
                hdNormal = new BufferedImage[frames.length];
            }
            BufferedImage[] hd = boosting ? hdTurbo : hdNormal;
            if (hd[index] == null && frames[index] != null) {
                hd[index] = Sprites.hd(frames[index]);
            }
            return hd[index];
        }

        /** The look of a ship class with its hull paint and flame colour, made the first time it is asked for. */
        static Hull forClass(int classIndex, Paint paint, Paint flame) {

            int c = Math.max(0, Math.min(SHIP_FOR_CLASS.length - 1, classIndex));
            int key = c * 10000 + paint.ordinal() * 100 + flame.ordinal();
            Hull hull = CACHE.get(key);

            if (hull == null) {

                int ship = SHIP_FOR_CLASS[c];
                BufferedImage picture = Sprites.painted(Sprites.trim(Sprites.tinted("ship/ship" + ship + ".png", CLASS_HUE[c])),
                                                        paint, "class" + c);

                hull = new Hull(ship, picture,
                                Sprites.painted(Sprites.range("ship/flame" + ship + "_normal_", 0, FLAME_COUNT - 1), flame, "flame" + ship + "n"),
                                Sprites.painted(Sprites.range("ship/flame" + ship + "_turbo_", 0, FLAME_COUNT - 1), flame, "flame" + ship + "t"),
                                DRAW_WIDTH[c]);
                CACHE.put(key, hull);
            }

            return hull;
        }
    }

    private Hull hull;

    public Player() {

        x = START_X;
        y = 280;
        previousY = y;
        exactX = x;
        exactY = y;

        refreshLook();

    }

    public void update() {

        tick++;
        if (breakAge >= 0 && ++breakAge >= ShieldArt.BREAK_TICKS) {
            breakAge = -1;
        }
        previousY = y;

        // Ease toward the keys held: a quick tap nudges the ship, holding the key
        // reaches full speed in a few ticks, and letting go slows it down quickly.
        double rate = Math.max(1.0, speed * 0.35);

        velY = approach(velY, (movingDown ? speed : 0) - (movingUp ? speed : 0), rate);
        velX = approach(velX, (movingRight ? speed : 0) - (movingLeft ? speed : 0), rate);

        exactY += velY;
        exactX += velX;

        // Boost: a short, very fast dash
        boolean dashing = boostTimer > 0;
        if (dashing) {
            boostTimer--;
            exactY += boostDirection * BOOST_SPEED;
        }

        // Stay inside the play field (between the HUD bars) and the whole screen width
        exactY = Math.max(GamePanel.PLAY_TOP, Math.min(GamePanel.PLAY_BOTTOM - height, exactY));
        exactX = Math.max(MIN_X, Math.min(MAX_X, exactX));

        x = (int) Math.round(exactX);
        y = (int) Math.round(exactY);

        ageBoost(dashing);
        growTrail();

    }

    /** The trail drifts back, and gets a new point where the exhaust is now. */
    private void growTrail() {

        double[] now = exhaust(hover(), tilt());

        // A jump (the ship was moved somewhere) starts the trail again
        if (trailCount > 0 && Math.abs(now[0] - trail[trailHead][0]) + Math.abs(now[1] - trail[trailHead][1]) > 80) {
            trailCount = 0;
        }
        for (int i = 0; i < trailCount; i++) {
            trail[(trailHead - i + TRAIL_POINTS) % TRAIL_POINTS][0] -= TRAIL_DRIFT;
        }
        trailHead = (trailHead + 1) % TRAIL_POINTS;
        trail[trailHead][0] = now[0];
        trail[trailHead][1] = now[1];
        trailCount = Math.min(TRAIL_POINTS, trailCount + 1);
    }

    /** The gentle hover: how far the ship is drawn below its spot. */
    private double hover() {
        return Math.sin(tick * 0.08) * 1.5;
    }

    /** The tilt that follows the vertical movement (radians). */
    private double tilt() {
        return Math.max(-0.12, Math.min(0.12, getVelocityY() * 0.025));
    }

    /** Where the exhaust is on the screen, just behind the nozzle, for this hover and tilt. */
    private double[] exhaust(double bob, double tilt) {

        double dx = (hull.width * NOZZLE_X - 6 - hull.width / 2.0) * hull.scale;
        double dy = (hull.height * NOZZLE_Y - hull.height / 2.0) * hull.scale;
        double cos = Math.cos(tilt);
        double sin = Math.sin(tilt);
        return new double[]{x + width / 2.0 + dx * cos - dy * sin, y + height / 2.0 + bob + dx * sin + dy * cos};
    }

    /** The boost's effects grow older; while the ship dashes it leaves a ghost each tick. */
    private void ageBoost(boolean dashing) {

        if (boostAge >= 0 && ++boostAge > BOOST_FX_TICKS) {
            boostAge = -1;
        }
        for (int i = 0; i < ghosts.length; i++) {
            if (ghosts[i] != null && ++ghosts[i][2] > GHOST_LIFE) {
                ghosts[i] = null;
            }
        }
        if (dashing && boostTimer % GHOST_GAP == GHOST_GAP - 1) {
            ghosts[ghostNext] = new int[]{x, y, 0};
            ghostNext = (ghostNext + 1) % ghosts.length;
        }
    }

    /** Moves a speed toward a target by at most rate. Stopping is quicker than starting. */
    private static double approach(double current, double target, double rate) {

        if (target == 0) {
            rate *= 1.5;
        }

        if (current < target) {
            return Math.min(target, current + rate);
        }

        return Math.max(target, current - rate);
    }

    /** Only advances the animation (used on the hangar screen). */
    public void animate() {

        tick++;

    }

    /** Starts a boost dash in the direction the ship is moving (up if standing still). */
    public void boost() {

        if (movingDown && !movingUp) {
            boostDirection = 1;
        } else if (movingUp && !movingDown) {
            boostDirection = -1;
        } else {
            boostDirection = (y > (GamePanel.PLAY_TOP + GamePanel.PLAY_BOTTOM) / 2) ? -1 : 1;
        }

        boostTimer = BOOST_TICKS;
        boostAge = 0;
        boostFromX = x + width / 2;
        boostFromY = y + height / 2;

    }

    public boolean isBoosting() {

        return boostTimer > 0;

    }

    public boolean isMoving() {

        return movingUp || movingDown || movingLeft || movingRight;

    }

    /** How far the ship moved up or down in the last tick. */
    public int getVelocityY() {

        return y - previousY;

    }

    /** Copies the ship's upgrade levels so the drawing matches them. */
    public void setLoadout(Upgrades upgrades) {

        engines = upgrades.getEngineLevel();
        classIndex = upgrades.getClassIndex();
        caliber = upgrades.getCaliberLevel();
        boostLevel = upgrades.getBoostLevel();
        nano = upgrades.getNanoLevel();
        speed = upgrades.getSpeed();
        laserCannon = upgrades.isMaxed(Upgrades.CANNONS);
        targeting = upgrades.getTargetingLevel();
        targetingMk2 = upgrades.phase2Level(Upgrades.TARGETING) > 0;
        tractor = upgrades.getTractorLevel();
        salvage = upgrades.getSalvageLevel() > 0;
        Livery livery = upgrades.livery;
        hullPaint = livery.fitted(Paint.Slot.HULL);
        flamePaint = livery.fitted(Paint.Slot.FLAME);
        shotPaint = livery.fitted(Paint.Slot.SHOTS);
        decal = livery.fitted(Paint.Slot.DECAL);

        refreshLook();

    }

    /** Tries an item on (the paint shop's preview), without the ship owning it. */
    public void tryOn(Paint paint) {

        switch (paint.slot) {
            case HULL:  hullPaint = paint; break;
            case FLAME: flamePaint = paint; break;
            case SHOTS: shotPaint = paint; break;
            default:    decal = paint; break;
        }
        refreshLook();
    }

    /** Picks the hull, colours and size for the current ship class, and sizes the hitbox to match. */
    private void refreshLook() {

        hull = Hull.forClass(classIndex, hullPaint, flamePaint);
        width = Math.max(MIN_WIDTH, (int) Math.round(hull.drawWidth * HITBOX_WIDTH_SHARE));
        height = Math.max(MIN_HEIGHT, (int) Math.round(hull.drawHeight * HITBOX_HEIGHT_SHARE));

    }

    public void setSpeed(int speed) {

        this.speed = Math.max(2, speed);

    }

    /** 0 = OK, 1 = damaged, 2 = critical, 3 = broken, for each part. */
    public void setPartDamage(int cannons, int feed, int engines) {

        cannonDamage = cannons;
        feedDamage = feed;
        engineDamage = engines;

    }

    /** Puts the ship at a fixed spot and stops it (used by the hangar preview and at the start). */
    public void placeAt(int px, int py) {

        x = px;
        y = py;
        previousY = py;
        exactX = px;
        exactY = py;
        velX = 0;
        velY = 0;
        boostTimer = 0;
        boostAge = -1;
        java.util.Arrays.fill(ghosts, null);
        trailCount = 0;

    }

    // ===============================================================
    // DRAWING
    // ===============================================================

    /** Draws just the ship, without its trail or the boost's effects (for the picture taken when it breaks apart). */
    public void drawPlain(Graphics g) {

        plain = true;
        try {
            draw(g);
        } finally {
            plain = false;
        }
    }

    public void draw(Graphics g) {

        Graphics2D g2 = (Graphics2D) g.create();

        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);

        // A gentle hover, and a tilt that follows the vertical movement
        double bob = hover();
        double tilt = tilt();

        // The engine trail stays while the ship blinks
        if (!plain) {
            drawTrail(g2, bob, tilt);
        }

        // While invulnerable the ship blinks
        if (blinking && (tick / 4) % 2 == 0) {
            g2.dispose();
            return;
        }

        if (!plain) {
            drawBoostTrail(g2);
        }
        drawEngineGlow(g2, bob);

        AffineTransform screen = g2.getTransform();

        // Work in hull pixels from here: centre on the hitbox, then scale the hull to its drawn
        // size (stretched along a boost dash, and settling after it)
        double[] squash = boostSquash();
        g2.translate(x + width / 2.0, y + height / 2.0 + bob);
        g2.rotate(tilt);
        g2.scale(hull.scale * squash[0], hull.scale * squash[1]);
        g2.translate(-hull.width / 2.0, -hull.height / 2.0);

        drawThrusters(g2);
        drawBoostJets(g2);

        BufferedImage picture = hull.picture;

        if (picture != null && shownLarge(g2)) {
            // Drawn large (the hangar bay, the paint shop, the cinematics): the HD picture, smoothly
            Graphics2D hd = (Graphics2D) g2.create();
            hd.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            hd.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            hd.scale(0.5, 0.5);
            hd.drawImage(hull.hd(), 0, 0, null);
            hd.dispose();
        } else if (picture != null) {
            g2.drawImage(picture, 0, 0, null);
        } else {
            drawFallbackHull(g2);
        }

        // The hull flashes as the boost fires
        if (boostAge >= 0 && boostAge < 6 && ghostPicture() != null) {
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) (0.75 * (1 - boostAge / 6.0))));
            g2.drawImage(ghostPicture(), 0, 0, null);
            g2.setComposite(AlphaComposite.SrcOver);
        }

        if (picture != null) {
            DecalArt.draw(g2, decal, hull.model, hull.width, hull.height);
        }
        drawMuzzle(g2);
        drawLaserCannon(g2);
        drawBlinkingLights(g2);

        // Back to screen pixels for the effects that are drawn at fixed spots
        g2.setTransform(screen);

        drawSupportSystems(g2, bob, tilt);

        drawNanoSparkles(g2);
        drawDamage(g2);

        // The shield: a pixel force field round the ship, and its pieces flying when it breaks
        int shipW = shieldShipWidth();
        int shipH = shieldShipHeight();
        if (shielded) {
            ShieldArt.draw(g2, x + width / 2, y + height / 2, shipW, shipH, tick, shieldLeft, goldShield);
        }
        if (breakAge >= 0) {
            ShieldArt.drawBreak(g2, x + width / 2, y + height / 2, shipW, shipH, breakAge, false);
        }

        g2.dispose();

    }

    // ENGINES: the exhaust flames cycle through their frames. Boosting uses the turbo flames.
    // One, two or three nozzles, depending on the ENGINES upgrade. Damaged engines sputter.

    private void drawThrusters(Graphics2D g2) {

        // A sputtering engine skips some frames
        if (engineDamage >= 2 && (tick / 3) % (engineDamage == 3 ? 2 : 4) == 0) {
            return;
        }

        boolean turbo = boostTimer > 0;
        int index = (tick / 3) % FLAME_COUNT;
        BufferedImage[] frames = turbo ? hull.turbo : hull.normal;
        BufferedImage flame = frames[index];

        double nozzleX = hull.width * NOZZLE_X;
        double nozzleY = hull.height * NOZZLE_Y;

        int[] offsets = (engines >= 3) ? new int[]{-8, 0, 8} : (engines == 2) ? new int[]{-5, 5} : new int[]{0};
        boolean large = flame != null && shownLarge(g2);

        for (int offset : offsets) {

            if (flame != null) {
                // The flame's bright centre sits just behind the nozzle
                int fx = (int) Math.round(nozzleX - 9 - flame.getWidth() / 2.0);
                int fy = (int) Math.round(nozzleY + offset - flame.getHeight() / 2.0);
                if (large) {
                    Graphics2D hd = (Graphics2D) g2.create();       // drawn large: in HD, like the hull
                    hd.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                    hd.translate(fx, fy);
                    hd.scale(0.5, 0.5);
                    hd.drawImage(hull.hdFlame(turbo, index), 0, 0, null);
                    hd.dispose();
                } else {
                    g2.drawImage(flame, fx, fy, null);
                }
            } else {
                g2.setColor(new Color(255, 170, 60, 200));
                g2.fillOval((int) Math.round(nozzleX - 16), (int) Math.round(nozzleY + offset - 4), 14, 8);
            }
        }

        // ENGINES MK II: thruster glow on the wing tips
        if (boostLevel > 0) {
            int glow = (boostTimer > 0) ? 22 : 10 + boostLevel * 2;
            g2.setColor(new Color(110, 220, 255, 90));
            g2.fillOval((int) Math.round(nozzleX - 6 - glow / 2.0), (int) Math.round(nozzleY - 4 - glow / 4.0),
                        glow, glow / 2);
        }
    }

    /** The engine trail: a ribbon of light from the exhaust back along where it has been. */
    private void drawTrail(Graphics2D g2, double bob, double tilt) {

        if (trailCount < 3) {
            return;
        }
        double[] now = exhaust(bob, tilt);
        double[][] points = new double[trailCount + 1][];
        points[0] = now;
        for (int i = 0; i < trailCount; i++) {
            double[] p = trail[(trailHead - i + TRAIL_POINTS) % TRAIL_POINTS];
            // Never ahead of the exhaust: flying backward, the trail bunches up behind the ship
            points[i + 1] = new double[]{Math.min(p[0], now[0] - (i + 1) * 1.5), p[1]};
        }

        double size = (0.95 + 0.2 * engines) * hull.drawWidth / 70.0;
        double strength = 1;
        if (boostTimer > 0) {
            size *= 1.35;
            strength = 1.5;
        }
        if (engineDamage >= 3) {
            strength *= 0.35;
        } else if (engineDamage == 2) {
            strength *= 0.65;
        }
        IntroShip.ribbon(g2, points, size, strength, boostColour());
    }

    // BOOST: see the class comment. Drawn behind the ship: the ring and sparks where the dash
    // started, the ghosts along its path and the streaks of light; on the hull: the side
    // jets, the stretch and the flash.

    /** The colour of the boost's light: the ship's own (the colour of its shots). */
    private Color boostColour() {
        return Sprites.vivid(shotHue(), 0.5f);
    }

    /** The colour of the ship's shots: a shot colour from the paint shop, or the hull's own. */
    private float shotHue() {
        return shotPaint.isFactory() ? hull.shotHue : shotPaint.hue;
    }

    /** The hull's pixel-art picture, as fitted (null if the art is missing). */
    BufferedImage hullPicture() {
        return hull.picture;
    }

    /** Above this many screen pixels for each pixel of its picture, the hull is drawn from its HD picture. */
    static final double HD_ABOVE = 1.25;

    /** True when the hull (in its own pixels, on "g") is drawn large enough to use its HD picture. */
    private static boolean shownLarge(Graphics2D g) {
        return Math.sqrt(Math.abs(g.getTransform().getDeterminant())) > HD_ABOVE;
    }

    /** The ship as a flat silhouette in the boost's colour (null if the ship picture is missing). */
    private BufferedImage ghostPicture() {

        if (hull.picture == null) {
            return null;
        }
        int c = Math.max(0, Math.min(SHIP_FOR_CLASS.length - 1, classIndex));
        c = c * 10000 + hullPaint.ordinal() * 100 + shotPaint.ordinal();
        BufferedImage ghost = GHOST_PICTURES.get(c);
        if (ghost == null) {
            BufferedImage plain = new BufferedImage(hull.picture.getWidth(), hull.picture.getHeight(), BufferedImage.TYPE_INT_ARGB);
            Graphics2D pg = plain.createGraphics();
            pg.drawImage(hull.picture, 0, 0, null);
            pg.dispose();
            Color light = UI.mix(boostColour(), Color.WHITE, 0.3);
            ghost = new RescaleOp(new float[]{0, 0, 0, 1},
                                  new float[]{light.getRed(), light.getGreen(), light.getBlue(), 0}, null).filter(plain, null);
            GHOST_PICTURES.put(c, ghost);
        }
        return ghost;
    }

    /** How the hull is stretched by a boost: {across, along the dash}. */
    private double[] boostSquash() {

        if (boostAge < 0) {
            return new double[]{1, 1};
        }
        if (boostAge < BOOST_TICKS) {
            double s = Math.sin(Math.PI * Math.min(1.0, (boostAge + 1) / (double) BOOST_TICKS));
            return new double[]{1 - 0.07 * s, 1 + 0.16 * s};
        }
        double settle = (boostAge - BOOST_TICKS) / 9.0;
        if (settle < 1) {
            double v = Math.sin(Math.PI * settle);
            return new double[]{1 + 0.05 * v, 1 - 0.08 * v};
        }
        return new double[]{1, 1};
    }

    /** Behind the ship: the ring and sparks where the boost fired, the ghosts along the dash, and streaks of light. */
    private void drawBoostTrail(Graphics2D g2) {

        if (boostAge < 0) {
            return;
        }
        Color c = boostColour();
        double size = Math.max(width, hull.drawWidth);

        // A ring of light bursting out where the dash started (seen edge on), then a second
        for (int k = 0; k < 2; k++) {
            double q = (boostAge - k * 4) / 14.0;
            if (q < 0 || q >= 1) {
                continue;
            }
            double rx = size * (0.5 + 0.9 * q);
            double ry = rx * 0.3;
            g2.setStroke(new BasicStroke((float) (0.8 + 3 * (1 - q))));
            g2.setColor(alpha(UI.mix(Color.WHITE, c, q), (int) (230 * Math.pow(1 - q, 1.2) * (k == 0 ? 1 : 0.6))));
            g2.draw(new Ellipse2D.Double(boostFromX - rx, boostFromY - ry, rx * 2, ry * 2));
        }
        if (boostAge < 8) {
            double q = boostAge / 8.0;
            double r = size * 0.55 * (1 + q);
            g2.setPaint(new RadialGradientPaint(new Point2D.Double(boostFromX, boostFromY), (float) r,
                new float[]{0f, 1f}, new Color[]{alpha(UI.mix(c, Color.WHITE, 0.5), (int) (150 * (1 - q))), alpha(c, 0)}));
            g2.fill(new Ellipse2D.Double(boostFromX - r, boostFromY - r, r * 2, r * 2));
        }

        // A puff of sparks, thrown back against the dash, each a short streak
        if (boostAge < 18) {
            double back = (boostDirection < 0) ? Math.PI / 2 : -Math.PI / 2;
            int a = (int) (255 * (1 - boostAge / 18.0));
            g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            for (int i = 0; i < 12; i++) {
                double angle = back + ((i * 0.618034) % 1.0 - 0.5) * 2.4;
                double speed = (2.6 + (i * 0.37 % 1.0) * 3.2) * (size / 60.0);
                double far = speed * boostAge * (1 - boostAge / 36.0);
                double near = speed * Math.max(0, boostAge - 2.5) * (1 - Math.max(0, boostAge - 2.5) / 36.0);
                g2.setColor(alpha(i % 3 == 0 ? new Color(255, 230, 170) : (i % 3 == 1 ? Color.WHITE : c), a));
                g2.draw(new java.awt.geom.Line2D.Double(boostFromX + Math.cos(angle) * near, boostFromY + Math.sin(angle) * near,
                                                        boostFromX + Math.cos(angle) * far, boostFromY + Math.sin(angle) * far));
            }
            g2.setStroke(new BasicStroke(1f));
        }

        // The ghosts it leaves along its path, fading
        BufferedImage ghost = ghostPicture();
        if (ghost != null) {
            for (int[] gh : ghosts) {
                if (gh == null) {
                    continue;
                }
                float a = (float) (0.55 * Math.pow(1 - gh[2] / (double) GHOST_LIFE, 1.3));
                if (a <= 0.01) {
                    continue;
                }
                AffineTransform t = new AffineTransform();
                t.translate(gh[0] + width / 2.0, gh[1] + height / 2.0);
                t.scale(hull.scale, hull.scale * (1 + 0.1 * (1 - gh[2] / (double) GHOST_LIFE)));
                t.translate(-hull.width / 2.0, -hull.height / 2.0);
                g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, a));
                g2.drawImage(ghost, t, null);
            }
            g2.setComposite(AlphaComposite.SrcOver);
        }

        // Streaks of light behind it while it dashes, fading just after
        double streak = (boostAge < BOOST_TICKS) ? 1 : 1 - (boostAge - BOOST_TICKS) / 7.0;
        if (streak > 0) {
            int trailing = (boostDirection < 0) ? y + (int) (height * 0.8) : y + (int) (height * 0.2);
            int dir = -boostDirection;
            g2.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            for (int i = 0; i < 6; i++) {
                double fx = 0.12 + 0.76 * i / 5.0;
                int lx = x + (int) Math.round(width * fx);
                double len = (24 + 46 * ((i * 0.43 + tick * 0.17) % 1.0)) * streak * (size / 60.0);
                int start = trailing + dir * (int) (4 + 6 * ((i * 0.71) % 1.0));
                int a = (int) (190 * streak);
                g2.setPaint(new java.awt.GradientPaint(lx, start, alpha(i % 2 == 0 ? Color.WHITE : c, a),
                                                       lx, (float) (start + dir * len), alpha(c, 0)));
                g2.drawLine(lx, start, lx, (int) Math.round(start + dir * len));
            }
            g2.setStroke(new BasicStroke(1f));
        }
    }

    /** On the hull (in hull pixels): two small jets firing against the dash, flickering. */
    private void drawBoostJets(Graphics2D g2) {

        if (boostTimer <= 0) {
            return;
        }
        Color c = boostColour();
        int dir = -boostDirection;                                  // the way the jets point
        double edge = (dir > 0) ? hull.height * 0.84 : hull.height * 0.16;
        double fade = Math.min(1.0, boostTimer / 4.0);
        for (int k = 0; k < 2; k++) {
            double jx = hull.width * (k == 0 ? 0.3 : 0.6);
            double flicker = 0.7 + 0.3 * Math.sin(tick * 1.7 + k * 2.1);
            double len = hull.height * (0.6 + 0.3 * flicker) * fade;
            double half = Math.max(2.5, hull.height * 0.1);
            Polygon jet = new Polygon(
                new int[]{(int) Math.round(jx - half), (int) Math.round(jx + half), (int) Math.round(jx)},
                new int[]{(int) Math.round(edge), (int) Math.round(edge), (int) Math.round(edge + dir * len)}, 3);
            g2.setPaint(new java.awt.GradientPaint((float) jx, (float) edge, alpha(Color.WHITE, 240),
                                                   (float) jx, (float) (edge + dir * len), alpha(c, 0)));
            g2.fill(jet);
            g2.setColor(alpha(UI.mix(c, Color.WHITE, 0.4), (int) (170 * fade)));
            g2.fill(new Ellipse2D.Double(jx - half * 1.8, edge - half * 1.2, half * 3.6, half * 2.4));
            g2.setColor(alpha(Color.WHITE, (int) (230 * fade)));
            g2.fill(new Ellipse2D.Double(jx - half * 0.8, edge - half * 0.6, half * 1.6, half * 1.2));
        }
    }

    private static Color alpha(Color c, int a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, a)));
    }

    /** A soft glow behind the ship, in the colour of its class, so it stands out from the background. */
    private void drawEngineGlow(Graphics2D g2, double bob) {

        Color glow = CLASS_GLOW[Math.min(classIndex, CLASS_GLOW.length - 1)];
        g2.setColor(new Color(glow.getRed(), glow.getGreen(), glow.getBlue(), 36));
        g2.fillOval(x - 6, y + height / 2 - 10 + (int) bob, width + 14, 20);
    }

    /** The muzzle glows in the colour of the current weapon, a little brighter for higher levels. */
    private void drawMuzzle(Graphics2D g2) {

        // The muzzle glows in the ship's own colour, like its shots (a little whiter once the cannons are maxed)
        Color colour = Sprites.vivid(shotHue(), laserCannon ? 0.35f : 0.6f);
        int glow = 110 + (int) (Math.sin(tick * 0.3) * 40);
        int size = 6 + caliber * 2;

        double nx = hull.width * NOSE_X;
        double ny = hull.height * NOSE_Y;

        g2.setColor(new Color(colour.getRed(), colour.getGreen(), colour.getBlue(), Math.max(0, glow)));
        g2.fillOval((int) Math.round(nx - size / 2.0), (int) Math.round(ny - size / 2.0), size, size);
    }

    /** The three lights on the hull. Each one blinks on its own rhythm. */
    private void drawBlinkingLights(Graphics2D g2) {

        for (int i = 0; i < LIGHTS.length; i++) {

            double[] light = LIGHTS[i];
            int period = 36;
            boolean on = ((tick + i * 11) % period) < 14;

            if (!on) {
                continue;
            }

            int lx = (int) Math.round(hull.width * light[0]);
            int ly = (int) Math.round(hull.height * light[1]);

            Color c = LIGHT_COLOURS[(int) light[2]];
            g2.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), 80));
            g2.fillOval(lx - 5, ly - 5, 10, 10);
            g2.setColor(c);
            g2.fillOval(lx - 2, ly - 2, 4, 4);
        }
    }

    /** The shape drawn if the hull picture is missing. */
    private void drawFallbackHull(Graphics2D g2) {

        double w = hull.width;
        double h = hull.height;

        g2.setColor(new Color(30, 144, 255));
        g2.fillPolygon(new Polygon(
            new int[]{0, (int) (w * 0.64), (int) w, (int) (w * 0.64)},
            new int[]{(int) (h * 0.5), (int) (h * 0.13), (int) (h * 0.5), (int) (h * 0.87)},
            4
        ));
    }

    // LASER CANNON: once CANNONS is fully upgraded, a cyan emitter sits under the nose

    private void drawLaserCannon(Graphics2D g2) {

        if (!laserCannon) {
            return;
        }

        int nx = (int) Math.round(hull.width * NOSE_X);
        int ny = (int) Math.round(hull.height * NOSE_Y);

        g2.setColor(new Color(90, 110, 140));
        g2.fillRect(nx - 16, ny + 11, 16, 4);

        int glow = 120 + (int) (Math.sin(tick * 0.35) * 60);
        g2.setColor(new Color(90, 240, 255, glow));
        g2.fillOval(nx - 12, ny + 6, 11, 11);

        g2.setColor(Color.WHITE);
        g2.fillRect(nx - 9, ny + 10, 4, 4);
    }

    // TARGETING: a faint sight beam ahead of the nose with a reticle at its end (red, gold for MK II).
    // TRACTOR BEAM: an emitter dish under the belly, its glow pulsing (a second ring for the salvage beam).

    private void drawSupportSystems(Graphics2D screen, double bob, double tilt) {

        if (targeting <= 0 && tractor <= 0) {
            return;
        }

        Graphics2D g = (Graphics2D) screen.create();
        g.translate(x + width / 2.0, y + height / 2.0 + bob);
        g.rotate(tilt);

        double halfH = hull.drawHeight / 2.0;

        if (targeting > 0 && !plain) {

            Color sight = targetingMk2 ? new Color(255, 205, 70) : new Color(255, 80, 80);
            double nose = hull.drawWidth * (NOSE_X - 0.5) + 4;
            double reach = 26 + 12 * targeting;
            int pulse = (int) (Math.sin(tick * 0.2) * 25);

            g.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{4f, 3f}, (tick % 7)));
            g.setColor(new Color(sight.getRed(), sight.getGreen(), sight.getBlue(), 70 + pulse));
            g.draw(new java.awt.geom.Line2D.Double(nose, 0, nose + reach, 0));

            g.setStroke(new BasicStroke(1.2f));
            g.setColor(new Color(sight.getRed(), sight.getGreen(), sight.getBlue(), 150 + pulse));
            double rx = nose + reach + 5;
            g.draw(new Ellipse2D.Double(rx - 4, -4, 8, 8));
            g.draw(new java.awt.geom.Line2D.Double(rx - 7, 0, rx - 5, 0));
            g.draw(new java.awt.geom.Line2D.Double(rx + 5, 0, rx + 7, 0));
            g.draw(new java.awt.geom.Line2D.Double(rx, -7, rx, -5));
            g.draw(new java.awt.geom.Line2D.Double(rx, 5, rx, 7));
        }

        if (tractor > 0) {

            double by = halfH * 0.62;
            int glow = 90 + (int) (Math.sin(tick * 0.18) * 60);

            g.setColor(new Color(70, 85, 105));
            g.fill(new java.awt.geom.RoundRectangle2D.Double(-7, by - 2, 14, 4, 3, 3));
            g.setColor(new Color(110, 240, 210, glow));
            g.fill(new Ellipse2D.Double(-5, by, 10, 5 + tractor));

            if (salvage) {
                g.setStroke(new BasicStroke(1f));
                g.setColor(new Color(110, 240, 210, glow / 2));
                g.draw(new Ellipse2D.Double(-9, by + 1, 18, 8));
            }
        }

        g.dispose();
    }

    // HULL MK II: green nano-repair sparkles travelling around the hull

    private void drawNanoSparkles(Graphics2D g2) {

        if (nano <= 0) {
            return;
        }

        int count = 2 + nano;

        for (int i = 0; i < count; i++) {

            double t = ((tick * 0.02) + i / (double) count) % 1.0;

            // Walk round the diamond-shaped hitbox, one side at a time
            int side = Math.min(NANO_PATH.length - 1, (int) (t * NANO_PATH.length));
            double f = t * NANO_PATH.length - side;
            double[] a = NANO_PATH[side];
            double[] b = NANO_PATH[(side + 1) % NANO_PATH.length];

            int px = (int) Math.round(x + width * (a[0] + (b[0] - a[0]) * f));
            int py = (int) Math.round(y + height * (a[1] + (b[1] - a[1]) * f));

            g2.setColor(new Color(90, 255, 160, 200));
            g2.fillOval(px - 2, py - 2, 4, 4);
        }
    }

    // DAMAGE: smoke from the engines, sparks from the guns and the ammo feed

    private void drawDamage(Graphics2D g2) {

        // Engine smoke drifting backwards
        if (engineDamage > 0) {

            int puffs = 2 + engineDamage * 2;

            for (int i = 0; i < puffs; i++) {
                int age = (tick * 2 + i * 17) % 50;
                int px = x - 6 - age;
                int py = y + height / 2 - age / 3 + ((i % 2 == 0) ? -4 : 4);
                int size = 6 + age / 4;
                int alpha = Math.max(0, 120 - age * 2);
                int shade = (engineDamage >= 2) ? 40 : 110;
                g2.setColor(new Color(shade, shade, shade + 10, alpha));
                g2.fillOval(px - size / 2, py - size / 2, size, size);
            }
        }

        if (cannonDamage > 0) {
            drawSparks(g2, x + spot(width, 0.78), y + spot(height, 0.08), cannonDamage);
            drawSparks(g2, x + spot(width, 0.93), y + spot(height, 0.5), cannonDamage);
        }

        if (feedDamage > 0) {
            drawSparks(g2, x + spot(width, 0.27), y + spot(height, 0.68), feedDamage);
        }
    }

    /** A point a fraction of the way across (or down) a size, rounded to a pixel. */
    private static int spot(int size, double fraction) {
        return (int) Math.round(size * fraction);
    }

    private void drawSparks(Graphics2D g2, int sx, int sy, int level) {

        // Sparks only show on some frames, and more often when the damage is worse
        if ((tick + sx) % (12 - level * 3) > 3) {
            return;
        }

        g2.setStroke(new BasicStroke(1.4f));

        for (int i = 0; i < 2 + level; i++) {
            double a = (tick * 1.7 + i * 2.1 + sx) % (Math.PI * 2);
            int len = 4 + (i * 3) % 5;
            g2.setColor((i % 2 == 0) ? new Color(255, 230, 120) : new Color(255, 150, 60));
            g2.drawLine(sx, sy, sx + (int) (Math.cos(a) * len), sy + (int) (Math.sin(a) * len));
        }

        g2.setStroke(new BasicStroke(1f));
    }

    // ---------- Controls ----------

    public void setMovingUp(boolean movingUp) {

        this.movingUp = movingUp;

    }

    public void setMovingDown(boolean movingDown) {

        this.movingDown = movingDown;

    }

    public void setMovingLeft(boolean movingLeft) {

        this.movingLeft = movingLeft;

    }

    public void setMovingRight(boolean movingRight) {

        this.movingRight = movingRight;

    }

    public void setBlinking(boolean blinking) {

        this.blinking = blinking;

    }

    /**
     * The colour of this ship's shots: the main colour of its picture, as a hue
     * (0 - 1 round the colour wheel). Each ship class has its own colours, so its shots do too.
     */
    public float getShotHue() {
        return (hull == null) ? -1f : shotHue();
    }

    /**
     * The shield's state each tick: how long a timed shield has left (0 = none), and
     * whether overdrive is on (its shield is gold and never flickers).
     */
    public void setShield(int ticksLeft, boolean overdrive) {
        shieldLeft = Math.max(0, ticksLeft);
        goldShield = overdrive;
        shielded = ticksLeft > 0 || overdrive;
    }

    /** How big the shield's force field is drawn round the ship: {width, height} (see ShieldArt). */
    public int[] shieldSize() {
        return ShieldArt.fieldSize(shieldShipWidth(), shieldShipHeight());
    }

    private int shieldShipWidth() {
        return (int) Math.round(Math.max(width, hull.drawWidth));
    }

    private int shieldShipHeight() {
        return (int) Math.round(Math.max(height, hull.height * hull.scale));
    }

    /** The shield has stopped a hit: it shatters. */
    public void breakShield() {
        breakAge = 0;
    }

    public void setShielded(boolean shielded) {

        this.shielded = shielded;

    }

    /** The muzzle: just in front of the nose, on the ship's centre line. */
    public int getBulletX() {

        return x + width / 2 + (int) Math.round(hull.drawWidth * (NOSE_X - 0.5));

    }

    public int getBulletY() {

        return y + height / 2;

    }

    public int getCenterX() {

        return x + width / 2;

    }

    public int getCenterY() {

        return y + height / 2;

    }

    /** A slightly smaller hitbox than the drawing, so near-misses feel fair. */
    public Rectangle getBounds() {

        return new Rectangle(x + 6, y + 8, width - 12, height - 16);

    }

    // ---------- For the harness and the hangar ----------

    /** Which pack ship is drawn (1 - 6). */
    int getModel() {
        return hull.model;
    }

    /** False if the ship picture is missing and a stand-in is drawn. */
    boolean hasArt() {
        return hull.picture != null;
    }

    /** How wide the ship is drawn on screen, in pixels. */
    double getDrawnWidth() {
        return hull.drawWidth;
    }

    /** How tall the ship is drawn on screen, in pixels. */
    double getDrawnHeight() {
        return hull.drawHeight;
    }

    int getHitWidth() {
        return width;
    }

    int getHitHeight() {
        return height;
    }

}
