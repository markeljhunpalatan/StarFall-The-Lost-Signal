package starlightrescue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;

/**
 * The pilot on foot (Expedition mode): an astronaut in a white space suit, with a panel
 * on its chest the colour of their ship.
 *
 * A / D run, W (or the up arrow) jumps, and a second press in the air fires the suit's
 * jets for a double jump. SPACE (or holding the mouse button) fires the blaster: at
 * the mouse pointer, or straight ahead without one. SHIFT dashes: a quick burst that
 * nothing can hurt. S drops down through a ledge. How hard the blaster hits and how
 * fast it fires depends on its upgrades (see Blaster).
 */
final class Explorer extends GroundUnit {

    static final int WIDTH = 26;
    static final int HEIGHT = 42;
    static final int MAX_HEALTH = 100;
    private static final double RUN = 3.6;
    private static final double JUMP = -10.8;
    private static final double JET_JUMP = -9.6;
    private static final int DASH_TICKS = 9;
    private static final double DASH_SPEED = 8.5;
    private static final int SCALE = 2;

    // What the player is pressing (set by the game's controls)
    boolean left;
    boolean right;
    boolean jumpHeld;
    boolean fire;
    boolean dropKey;
    boolean aiming;                 // the mouse is pointing somewhere on the planet
    double aimX;                    // where, in world pixels
    double aimY;
    private GroundUnit autoTarget;  // without the mouse, the blaster locks on to the nearest creature (see lockOn)
    private double autoAngle;       // where the auto-aim points now (it swings round smoothly)
    static final double AUTO_AIM_RANGE = 520;
    private boolean wantJump;
    private boolean wantDash;

    boolean controllable = true;
    boolean hidden;                 // aboard the ship (in the ending): not drawn
    boolean holstered;              // the blaster put away (walking her to the ship in the ending)
    private final Blaster blaster;
    private final Color suit;
    private int tick;
    private int coyote;             // a moment after running off a ledge when you can still jump
    private int jumpBuffer;         // a jump pressed just before landing still happens
    private int airJumps;
    private int dashTimer;
    private int dashCooldown;
    private int dashDir = 1;
    private int invulnerable;
    private int fireCooldown;
    private int muzzle;
    private int runFrame;
    private int webbed;             // stuck in a Weaver's web: slow, and short jumps (a dash breaks free)

    Explorer(double x, double y, Blaster blaster, Color suit) {
        super(x, y, WIDTH, HEIGHT, MAX_HEALTH);
        this.blaster = blaster;
        this.suit = suit;
    }

    void pressJump()  { wantJump = true; jumpHeld = true; }
    void releaseJump() { jumpHeld = false; }
    void pressDash()  { wantDash = true; }

    boolean dashing() {
        return dashTimer > 0;
    }

    boolean canBeHurt() {
        return invulnerable == 0 && dashTimer == 0;
    }

    /** Takes a hit (unless just hit, or dashing), and is knocked back from where it came. */
    void hurt(int damage, double fromX) {

        if (!canBeHurt()) {
            return;
        }
        health = Math.max(0, health - damage);
        invulnerable = 60;
        hurtFlash = 8;
        vx = (fromX > centerX()) ? -4.5 : 4.5;
        vy = -4.5;
    }

    @Override
    void hurt(int damage) {
        hurt(damage, centerX() + (facingRight ? 1 : -1));
    }

    void heal(int amount) {
        health = Math.min(MAX_HEALTH, health + amount);
    }

    /** Caught in a web for a while: you move slowly and can't jump as high, until you dash free. */
    void entangle(int ticks) {
        if (dashTimer == 0) {
            webbed = Math.max(webbed, ticks);
        }
    }

    boolean webbed() {
        return webbed > 0;
    }

    /** Frees him from a web at once (when his ship comes for him). */
    void clearWeb() {
        webbed = 0;
    }

    /** Lets go of every control (when the game is paused, nothing stays held down). */
    void releaseAll() {
        left = false;
        right = false;
        jumpHeld = false;
        fire = false;
        dropKey = false;
    }

    /** Back on their feet in a spare suit, dropping in at x: full health, and safe for a moment. */
    void revive(double x, double y) {
        this.x = x;
        this.y = y;
        vx = 0;
        vy = 0;
        health = MAX_HEALTH;
        hurtFlash = 0;
        dashTimer = 0;
        invulnerable = 150;
        controllable = true;
    }

    double gunX() {
        return centerX() + (facingRight ? 8 : -8);
    }

    double gunY() {
        return y + 21;
    }

    /** Where the blaster points: at the mouse, at the creature it has locked on to, or straight ahead. */
    double aimAngle() {
        if (aiming) {
            return Math.atan2(aimY - gunY(), aimX - gunX());
        }
        if (autoTarget != null && !holstered) {
            return autoAngle;
        }
        return facingRight ? 0 : Math.PI;
    }

    /** The creature the blaster is locked on to, or null (the mouse aims by hand instead). */
    GroundUnit autoTarget() {
        return (aiming || holstered) ? null : autoTarget;
    }

    /**
     * Auto-aim: without the mouse, the blaster locks on to the nearest creature in range,
     * preferring the ones in front. Standing still, the pilot turns to face it.
     */
    private void lockOn(PlanetLevel level) {

        if (aiming || !controllable) {
            autoTarget = null;
            return;
        }

        GroundUnit ahead = null;
        GroundUnit any = null;
        double bestAhead = AUTO_AIM_RANGE;
        double bestAny = AUTO_AIM_RANGE * 0.6;
        for (Critter c : level.critters) {
            if (!c.alive() || c.expired) {
                continue;
            }
            double ddx = c.aimX() - centerX();
            double d = Math.hypot(ddx, c.aimY() - gunY());
            boolean inFront = facingRight ? ddx > -10 : ddx < 10;
            if (inFront && d < bestAhead) {
                bestAhead = d;
                ahead = c;
            }
            if (d < bestAny) {
                bestAny = d;
                any = c;
            }
        }
        PlanetBoss monster = level.monster;
        if (monster != null && monster.alive() && monster.vulnerable()) {
            double ddx = monster.aimX() - centerX();
            double d = Math.hypot(ddx, monster.aimY() - gunY());
            boolean inFront = facingRight ? ddx > -10 : ddx < 10;
            if (inFront && d < bestAhead + 60) {
                ahead = monster;
            } else if (ahead == null && d < AUTO_AIM_RANGE) {
                any = monster;
            }
        }

        GroundUnit target = (ahead != null) ? ahead : any;
        if (target != null && ahead == null && !left && !right) {
            facingRight = target.aimX() >= centerX();       // standing still: turn round to face it
        }
        if (target != null && ((target.aimX() >= centerX()) != facingRight) && Math.abs(target.aimX() - centerX()) > 10) {
            target = null;                                  // running away from it: the blaster points ahead
        }

        double want = (target == null) ? (facingRight ? 0 : Math.PI) : Math.atan2(target.aimY() - gunY(), target.aimX() - gunX());
        if (autoTarget == null) {
            autoAngle = facingRight ? 0 : Math.PI;          // it swings round from straight ahead
        }
        double turn = Math.atan2(Math.sin(want - autoAngle), Math.cos(want - autoAngle));
        autoAngle += turn * 0.35;
        autoTarget = target;
    }

    @Override
    void update(PlanetLevel level) {

        Terrain t = level.terrain;
        tick++;
        if (fireCooldown > 0) {
            fireCooldown--;
        }
        if (invulnerable > 0) {
            invulnerable--;
        }
        if (dashCooldown > 0) {
            dashCooldown--;
        }
        if (hurtFlash > 0) {
            hurtFlash--;
        }
        if (muzzle > 0) {
            muzzle--;
        }
        if (webbed > 0) {
            webbed--;
        }

        if (!controllable) {
            vx *= 0.85;
            moveOn(t);
            return;
        }

        if (aiming) {
            facingRight = aimX >= centerX();
        } else if (right && !left) {
            facingRight = true;
        } else if (left && !right) {
            facingRight = false;
        }
        lockOn(level);

        // Dash: a quick burst sideways that nothing can hurt
        if (wantDash && dashCooldown == 0 && dashTimer == 0) {
            dashTimer = DASH_TICKS;
            dashCooldown = 48;
            dashDir = (left && !right) ? -1 : (right && !left) ? 1 : (facingRight ? 1 : -1);
            level.puff(centerX(), y + h - 4, suit, 6);
            level.sound(SoundManager.Sfx.BOOST);
            if (webbed > 0) {
                webbed = 0;                 // the dash tears through the web
                level.puff(centerX(), centerY(), new Color(236, 236, 226), 10);
            }
        }
        wantDash = false;

        if (dashTimer > 0) {
            dashTimer--;
            vx = dashDir * DASH_SPEED;
            vy = -t.gravity;                // it hangs in the air while dashing
        } else {
            double run = webbed > 0 ? RUN * 0.42 : RUN;
            double target = ((right ? 1 : 0) - (left ? 1 : 0)) * run + level.wind;     // the wind pushes you about
            vx += (target - vx) * (onGround ? 0.35 : 0.2);
        }

        // Jumping: a little grace after leaving a ledge, and a press just before landing still counts
        if (onGround) {
            coyote = 6;
            airJumps = 1;
        } else if (coyote > 0) {
            coyote--;
        }
        if (wantJump) {
            jumpBuffer = 7;
            wantJump = false;
        }
        if (jumpBuffer > 0) {
            jumpBuffer--;
            if (coyote > 0) {
                vy = webbed > 0 ? JUMP * 0.7 : JUMP;
                coyote = 0;
                jumpBuffer = 0;
            } else if (airJumps > 0 && dashTimer == 0) {
                vy = webbed > 0 ? JET_JUMP * 0.7 : JET_JUMP;    // the suit's jets: a second jump in the air
                airJumps--;
                jumpBuffer = 0;
                level.puff(centerX(), y + h, new Color(255, 200, 110), 8);
            }
        }
        if (!jumpHeld && vy < -4) {
            vy = -4;                        // let go early for a short hop
        }

        dropThrough = dropKey;
        moveOn(t);

        if (fire && fireCooldown == 0) {
            shoot(level);
        }

        if (onGround && Math.abs(vx) > 0.6) {
            runFrame++;
        } else {
            runFrame = 0;
        }
    }

    /** Fires the blaster: one shot, or a fan of them with the Spread upgrade. */
    private void shoot(PlanetLevel level) {

        double base = aimAngle();
        int n = blaster.shots();
        Color bolt = boltColor();
        for (int i = 0; i < n; i++) {
            double a = base + (i - (n - 1) / 2.0) * 0.11;
            PlanetShot s = new PlanetShot(PlanetShot.Kind.BOLT, true,
                gunX() + Math.cos(a) * gunLength(blaster), gunY() + Math.sin(a) * gunLength(blaster),
                Math.cos(a) * 11, Math.sin(a) * 11, blaster.damage(), bolt);
            s.pierceLeft = blaster.pierce();
            level.shots.add(s);
        }
        fireCooldown = blaster.fireDelay();
        muzzle = 4;
        level.sound(SoundManager.Sfx.SHOOT);
    }

    // ---------- Drawing ----------

    // A white space suit with a round helmet, a dark visor and a grey backpack. The panel
    // on its chest (and the light in it) is the colour of the ship.
    // k outline, w white, s light shade, d belt, v visor, n visor shine, h glint,
    // g grey (backpack, collar), q dark grey (gloves, boots), a the ship's colour, o its light
    private static final String[] TOP = {
        "......kkkkkkk.....",
        "....kkwwwwwwwkk...",
        "...kwwwwwwwwwwwk..",
        "..kwwwwwkkkkkkwwk.",
        ".kkswwwknnvvvvkwk.",
        "kgkswwwknvvvvhvkwk",
        "kgkswwwkvvvvvvvkwk",
        ".kkswwwkkvvvvvkkwk",
        "..kssswwwkkkkkwwk.",
        "...kkssswwwwwssk..",
        ".kkgkqqgggggggqk..",
        "kgggkswwaoawwkkkk.",
        "kgqgkswwaaawwsswqk",
        "kgqgkswwwwwsskkqqk",
        "kgggksswwwwwk..kk.",
        "kgqgksswwwwsk.....",
    };
    private static final String[][] LEGS = {
        {   // standing
            ".kkkkddddddddk....",
            ".....kswwkswwk....",
            ".....kswwkswwk....",
            ".....kswwkswwk....",
            ".....kqqqkqqqqk...",
            ".....kkkkkkkkkk...",
        },
        {   // running, stride
            ".kkkkddddddddk....",
            "....kswwk.kswwk...",
            "...kswwk...kswwk..",
            "..kswwk.....kswk..",
            ".kqqqk......kqqqk.",
            ".kkkk.......kkkkk.",
        },
        {   // running, passing
            ".kkkkddddddddk....",
            "......kswwwwk.....",
            "......kswwkk......",
            "......kswwk.......",
            "......kqqqqk......",
            "......kkkkkk......",
        },
        {   // in the air
            ".kkkkddddddddk....",
            "....kswwk.kswwk...",
            "....kswwk..kswwk..",
            "...kqqqk...kqqqk..",
            "...kkkk....kkkkk..",
            "..................",
        },
    };

    private static final Map<String, BufferedImage> FRAMES = new HashMap<>();

    private BufferedImage frame(int legs, boolean white) {
        String key = suit.getRGB() + "/" + legs + "/" + white;
        return FRAMES.computeIfAbsent(key, k -> paint(legs, white));
    }

    private BufferedImage paint(int legs, boolean white) {

        String[] rows = new String[TOP.length + LEGS[legs].length];
        System.arraycopy(TOP, 0, rows, 0, TOP.length);
        System.arraycopy(LEGS[legs], 0, rows, TOP.length, LEGS[legs].length);
        BufferedImage img = new BufferedImage(TOP[0].length(), rows.length, BufferedImage.TYPE_INT_ARGB);
        Color visor = UI.mix(new Color(28, 30, 78), suit, 0.12);
        for (int y = 0; y < rows.length; y++) {
            for (int x = 0; x < rows[y].length(); x++) {
                Color c;
                switch (rows[y].charAt(x)) {
                    case 'k': c = new Color(14, 16, 30); break;
                    case 'w': c = new Color(238, 242, 252); break;
                    case 's': c = new Color(184, 198, 228); break;
                    case 'd': c = new Color(126, 140, 180); break;
                    case 'v': c = visor; break;
                    case 'n': c = UI.mix(visor, new Color(150, 170, 255), 0.4); break;
                    case 'h': c = new Color(226, 244, 255); break;
                    case 'g': c = new Color(112, 116, 134); break;
                    case 'q': c = new Color(64, 66, 82); break;
                    case 'a': c = suit; break;
                    case 'o': c = UI.mix(suit, Color.WHITE, 0.65); break;
                    default:  c = null; break;
                }
                if (c != null) {
                    img.setRGB(x, y, (white ? Color.WHITE : c).getRGB());
                }
            }
        }
        return img;
    }

    @Override
    void draw(Graphics2D g, int camX, int tickNow) {

        if (hidden) {
            return;
        }
        if (invulnerable > 0 && (invulnerable / 4) % 2 == 0 && dashTimer == 0) {
            return;                         // blinking just after a hit
        }

        int legs = !onGround ? 3 : (runFrame == 0 ? 0 : ((runFrame / 6) % 2 == 0 ? 1 : 2));
        BufferedImage img = frame(legs, hurtFlash > 0);
        int sw = img.getWidth() * SCALE;
        int sh = img.getHeight() * SCALE;
        int sx = (int) Math.round(centerX()) - camX - sw / 2;
        int sy = (int) Math.round(y + h) - sh;

        Graphics2D d = (Graphics2D) g.create();
        d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);

        // A dash leaves a trail of afterimages
        if (dashTimer > 0) {
            for (int k = 1; k <= 3; k++) {
                d.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER, 0.35f / k));
                int ox = -dashDir * k * 9;
                drawFlipped(d, img, sx + ox, sy, sw, sh);
            }
            d.setComposite(java.awt.AlphaComposite.SrcOver);
        }
        drawFlipped(d, img, sx, sy, sw, sh);

        // The blaster, pointing where you aim, and the lock-on marks round its auto-aim target
        if (!holstered) {
            drawBlaster(d, camX);
            drawLockOn(d, camX);
        }

        // Caught in a web: pale strands wrapped round the suit
        if (webbed > 0) {
            int cx = (int) Math.round(centerX()) - camX;
            int top = (int) Math.round(y);
            int alpha = Math.min(210, 60 + webbed * 3);
            d.setColor(new Color(236, 236, 226, alpha));
            for (int k = 0; k < 4; k++) {
                int yy = top + 6 + k * 9 + ((tick / 8 + k) % 2) * 2;
                d.fillRect(cx - 15, yy, 30, 2);
            }
            d.fillRect(cx - 9, top + 2, 2, h - 4);
            d.fillRect(cx + 7, top + 4, 2, h - 8);
            d.fillRect(cx - 1, top, 2, 6);
        }
        d.dispose();
    }

    /** Four corner marks round the creature the blaster has locked on to, closing in as it locks. */
    private void drawLockOn(Graphics2D d, int camX) {

        GroundUnit target = autoTarget();
        if (target == null) {
            return;
        }
        java.awt.Rectangle b = target.bounds();
        int pad = 5 + (int) Math.round(2 * Math.sin(tick * 0.2));
        int x0 = b.x - camX - pad;
        int y0 = b.y - pad;
        int x1 = b.x + b.width - camX + pad;
        int y1 = b.y + b.height + pad;
        int arm = Math.max(5, Math.min(10, b.width / 4));
        int[][] corners = {{x0, y0, 1, 1}, {x1, y0, -1, 1}, {x0, y1, 1, -1}, {x1, y1, -1, -1}};
        // A dark edge first, so the marks show on any planet
        for (int pass = 0; pass < 2; pass++) {
            d.setColor(pass == 0 ? new java.awt.Color(10, 8, 20, 200) : boltColor().brighter());
            d.setStroke(new java.awt.BasicStroke(pass == 0 ? 4f : 2f));
            for (int[] c : corners) {
                d.drawLine(c[0], c[1], c[0] + c[2] * arm, c[1]);
                d.drawLine(c[0], c[1], c[0], c[1] + c[3] * arm);
            }
        }
    }

    /** The blaster in the pilot's hand, pointing where they aim, with a flash when it fires. */
    private void drawBlaster(Graphics2D d, int camX) {
        drawGun(d, (int) Math.round(gunX()) - camX, (int) Math.round(gunY()), aimAngle(), blaster, boltColor(), muzzle > 0);
    }

    /** The colour of the pilot's bolts: a bright shade of their suit's colour. */
    Color boltColor() {
        return Sprites.vivid(Color.RGBtoHSB(suit.getRed(), suit.getGreen(), suit.getBlue(), null)[0], 0.55f);
    }

    /** How long the gun is: every Power level makes the barrel longer (15 - 27 pixels). */
    static int gunLength(Blaster blaster) {
        return 12 + 3 * blaster.level(Blaster.POWER);
    }

    /**
     * A blaster from (gx, gy), pointing at angle a. Every upgrade shows: Power makes the
     * barrel longer, Rate of fire adds cooling rings, Spread adds prongs round the muzzle
     * and Pierce lights a core along the barrel. Also drawn in the hangar (see HangarScreen).
     */
    static void drawGun(Graphics2D d, int gx, int gy, double a, Blaster blaster, Color glow, boolean flash) {

        int len = gunLength(blaster);
        double cos = Math.cos(a);
        double sin = Math.sin(a);

        d.setColor(new Color(14, 16, 30));
        for (int k = 0; k <= len; k += 3) {
            d.fillRect(gx + (int) Math.round(cos * k) - 3, gy + (int) Math.round(sin * k) - 3, 6, 6);
        }
        d.setColor(new Color(170, 180, 206));
        for (int k = 0; k <= len; k += 3) {
            d.fillRect(gx + (int) Math.round(cos * k) - 1, gy + (int) Math.round(sin * k) - 2, 3, 3);
        }

        // Pierce: a glowing core, brighter with every level
        int pierce = blaster.level(Blaster.PIERCE);
        if (pierce > 1) {
            d.setColor(UI.alpha(glow, 110 + 35 * pierce));
            for (int k = 6; k <= len; k += 3) {
                d.fillRect(gx + (int) Math.round(cos * k) - 1, gy + (int) Math.round(sin * k) - 1, 2, 2);
            }
        }

        // Rate of fire: gold cooling rings round the barrel
        d.setColor(new Color(255, 206, 110));
        for (int i = 1; i < blaster.level(Blaster.RATE); i++) {
            int k = 2 + i * 3;
            for (int side = -1; side <= 1; side += 2) {
                d.fillRect(gx + (int) Math.round(cos * k - sin * 4 * side) - 1, gy + (int) Math.round(sin * k + cos * 4 * side) - 1, 2, 2);
            }
        }

        // Spread: prongs either side of the muzzle, longer and wider with each level
        int prongs = blaster.level(Blaster.SPREAD) - 1;
        if (prongs > 0) {
            d.setColor(new Color(110, 120, 150));
            int reach = 3 + 3 * prongs;
            int off = (prongs > 2) ? 6 : 5;
            for (int k = len - reach; k <= len; k += 2) {
                for (int side = -1; side <= 1; side += 2) {
                    d.fillRect(gx + (int) Math.round(cos * k - sin * off * side) - 1, gy + (int) Math.round(sin * k + cos * off * side) - 1, 2, 2);
                }
            }
        }

        if (flash) {
            int mx = gx + (int) Math.round(cos * (len + 4));
            int my = gy + (int) Math.round(sin * (len + 4));
            d.setColor(new Color(255, 250, 200, 200));
            d.fillRect(mx - 4, my - 4, 9, 9);
        }
    }

    /** Draws the pilot without the blinking of a fresh hit (for the picture the game-over screen breaks apart). */
    void drawSnapshot(Graphics2D g, int camX) {
        int blink = invulnerable;
        int flash = hurtFlash;
        invulnerable = 0;
        hurtFlash = 0;
        draw(g, camX, tick);
        invulnerable = blink;
        hurtFlash = flash;
    }

    private void drawFlipped(Graphics2D d, BufferedImage img, int sx, int sy, int sw, int sh) {
        if (facingRight) {
            d.drawImage(img, sx, sy, sw, sh, null);
        } else {
            d.drawImage(img, sx + sw, sy, -sw, sh, null);
        }
    }
}
