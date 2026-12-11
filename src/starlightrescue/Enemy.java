package starlightrescue;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * An alien. Each TYPE moves in its own way:
 *
 * SCOUT  - flies straight at you
 * ZIGZAG - weaves up and down in a wave
 * GUNNER - slow, tough and shoots back
 * DIVER  - steers toward your height until it gets close, then charges straight
 * LOOPER - flies in loop-the-loops
 * DASHER - creeps in, stops and glows, then rockets straight at you (tough)
 * EXPLODER - slow and fragile, but blows up when destroyed
 *
 * THE NEWER INVADERS each have a skill of their own:
 *
 * TROOPER - a little alien on a jetpack: hops up and down, fires three-shot bursts
 * JELLY   - swims in pulses; when destroyed it splits into two jellets that dart at you
 * SAUCER  - flies in, hovers and sways, fires a spread of three, then flies off
 * SPINNER - a spinning top: while it spins, shots glance off it (a fifth of the damage).
 *           Every few seconds it slows and wobbles, open to attack, throwing off two sparks
 * WATCHER - a one-eyed sentry: stops, follows your height, locks on (a red line shows
 *           where it aims), then fires a fast bolt. After three bolts it leaves
 * PHANTOM - fades out now and then: while faded, shots pass through it and it slips
 *           closer; it fires the moment it comes back
 * MEDIC   - a brain in a jar: heals the aliens around it every couple of seconds
 * CARRIER - a robot-piloted saucer: parks and launches drones that chase you (tough)
 * JELLET and DRONE - the small, fast ones a jelly splits into and a carrier launches
 *
 * "speedFactor" makes aliens faster the longer you survive, and "aggression"
 * (see setAggression) makes them shoot more often, with faster shots.
 *
 * EVASIVE aliens (HARDCORE, after the first boss) watch your bullets, predict
 * which ones would hit them, and slide out of the way. They have cyan eyes.
 */
public class Enemy {

    public enum Type {
        SCOUT, ZIGZAG, GUNNER, DIVER, LOOPER, DASHER, EXPLODER,
        TROOPER, JELLY, SAUCER, SPINNER, WATCHER, PHANTOM, MEDIC, CARRIER,
        JELLET, DRONE
    }

    /** The newer invaders, in the order they turn up. */
    static final Type[] INVADERS = {
        Type.TROOPER, Type.JELLY, Type.SAUCER, Type.PHANTOM, Type.SPINNER, Type.WATCHER, Type.MEDIC, Type.CARRIER
    };

    private static final Random RANDOM = new Random();

    private double x;
    private double y;

    private double baseY;             // the line the alien weaves/loops around
    private final double amplitude;   // zig-zag height (0 = straight)
    private final double phase;

    private final double loopRadius;  // looper circle size
    private double loopX;             // where the looper's circle is centred
    private double loopAngle;

    private final Type type;

    // The usual hitbox; some of the newer invaders are bigger or smaller (see sizeOf)
    private static final int WIDTH = 45;
    private static final int HEIGHT = 35;
    private final int w;
    private final int h;

    private final double speed;
    private final double speedFactor;
    private int health;               // in damage points (a basic shot does 10)
    private int maxHealth;

    private int tick = 0;
    private int shootCooldown = 0;
    private int muzzleFlash = 0;        // a short glow at the front of the alien when it fires
    private int hitFlash = 0;

    // Dasher state: 0 = creeping in, 1 = charging up, 2 = dashing
    private int dashPhase = 0;
    private int chargeTimer = 0;
    private double dashVy = 0;

    // The newer invaders' state (what each value means is in their update method)
    private int state = 0;
    private int stateTimer = 0;
    private double vx = 0;
    private double vy = 0;
    private double hoverX = 0;          // where a saucer, watcher or carrier stops
    private double aimY = 0;            // where a watcher is aiming
    private boolean wantsShot = false;  // a special shot is ready this tick
    private int burstLeft = 0;          // shots still to come in a trooper's burst
    private int burstGap = 0;
    private int shotsFired = 0;
    private int launched = 0;           // drones a carrier has launched
    private boolean healReady = false;  // a medic's healing pulse is ready (see takeHealPulse)
    private int pulse = 0;              // a medic's healing ring, counting down
    private int healFlash = 0;          // just healed by a medic
    private int deflectFlash = 0;       // a spinner knocking a shot away
    private final List<Enemy> spawns = new ArrayList<>();

    // How hard it shoots: 1.0 = normal; higher = more often, faster shots, and gunners fire spreads
    private double aggression = 1.0;

    // Evasion: 0 = never dodges, 1 = expert dodger
    private double evasion = 0;
    private int dodgeFlash = 0;
    private int lastDodge = 0;

    public Enemy() {
        this(Type.SCOUT, 1.0);
    }

    public Enemy(Type type) {
        this(type, 1.0);
    }

    public Enemy(Type type, double speedFactor) {

        this.type = type;
        this.speedFactor = speedFactor;

        int[] size = sizeOf(type);
        w = size[0];
        h = size[1];

        x = GamePanel.SCREEN_WIDTH;
        phase = RANDOM.nextDouble() * Math.PI * 2;

        double base;
        double amp = 0;
        double loopR = 0;
        int hp = 5;

        switch (type) {

            case ZIGZAG:
                base = RANDOM.nextInt(2) + 2;
                amp = 45 + RANDOM.nextInt(30);
                break;

            case GUNNER:
                base = 1.0 + RANDOM.nextDouble();
                hp = 12;
                shootCooldown = 50 + RANDOM.nextInt(60);
                break;

            case DIVER:
                base = 2.2 + RANDOM.nextDouble();
                break;

            case LOOPER:
                base = 1.8 + RANDOM.nextDouble() * 0.8;
                loopR = 34;
                break;

            case DASHER:
                base = 2.0 + RANDOM.nextDouble();
                hp = 12;
                break;

            case EXPLODER:
                // Slow and fragile, but it blows up when destroyed (see GamePanel.detonate)
                base = 1.6 + RANDOM.nextDouble() * 0.6;
                hp = 8;
                break;

            case TROOPER:
                base = 1.8 + RANDOM.nextDouble() * 0.6;
                hp = 6;
                shootCooldown = 40 + RANDOM.nextInt(40);
                stateTimer = 20 + RANDOM.nextInt(20);
                break;

            case JELLY:
                base = 1.3 + RANDOM.nextDouble() * 0.4;
                hp = 14;
                amp = 20;
                stateTimer = RANDOM.nextInt(54);
                break;

            case SAUCER:
                base = 1.8 + RANDOM.nextDouble() * 0.5;
                hp = 18;
                amp = 55;
                shootCooldown = 50 + RANDOM.nextInt(40);
                hoverX = 540 + RANDOM.nextInt(140);
                stateTimer = 420;
                break;

            case SPINNER:
                base = 1.6 + RANDOM.nextDouble() * 0.5;
                hp = 16;
                amp = 40 + RANDOM.nextInt(20);
                stateTimer = 100 + RANDOM.nextInt(60);
                break;

            case WATCHER:
                base = 1.6 + RANDOM.nextDouble() * 0.4;
                hp = 14;
                hoverX = 600 + RANDOM.nextInt(90);
                break;

            case PHANTOM:
                base = 1.4 + RANDOM.nextDouble() * 0.4;
                hp = 10;
                amp = 28;
                stateTimer = 90 + RANDOM.nextInt(60);
                break;

            case MEDIC:
                base = 1.0 + RANDOM.nextDouble() * 0.3;
                hp = 22;
                amp = 30;
                stateTimer = 60 + RANDOM.nextInt(40);
                break;

            case CARRIER:
                base = 0.9 + RANDOM.nextDouble() * 0.3;
                hp = 34;
                hoverX = 560 + RANDOM.nextInt(100);
                break;

            case JELLET:
            case DRONE:
                base = 3.0 + RANDOM.nextDouble() * 0.7;
                hp = 3;
                break;

            default:
                base = RANDOM.nextInt(3) + 2;
                break;
        }

        speed = base * Math.max(0.5, speedFactor);
        amplitude = amp;
        loopRadius = loopR;
        health = hp;
        maxHealth = hp;

        // The other shooters start with a short wait, so they don't all fire at once
        if (type == Type.SCOUT || type == Type.ZIGZAG || type == Type.DIVER || type == Type.LOOPER) {
            shootCooldown = 30 + RANDOM.nextInt(45);
        }

        // Pick a lane that keeps the whole weave on screen
        int margin = (int) Math.max(amp, loopR);
        int minY = GamePanel.PLAY_TOP + margin;
        int maxY = GamePanel.PLAY_BOTTOM - h - margin - 4;
        baseY = minY + RANDOM.nextInt(Math.max(1, maxY - minY));
        y = baseY;

        loopX = x + loopR;
        loopAngle = phase;
    }

    /** Each type's hitbox (width, height): the newer invaders come in their own sizes. */
    static int[] sizeOf(Type type) {
        switch (type) {
            case TROOPER: return new int[]{36, 40};
            case SAUCER:  return new int[]{48, 33};
            case SPINNER: return new int[]{42, 39};
            case WATCHER: return new int[]{45, 45};
            case PHANTOM: return new int[]{42, 33};
            case MEDIC:   return new int[]{42, 36};
            case CARRIER: return new int[]{60, 33};
            case JELLET:  return new int[]{24, 18};
            case DRONE:   return new int[]{21, 15};
            default:      return new int[]{WIDTH, HEIGHT};
        }
    }

    /** Puts a new alien at a given spot (used when a boss launches aliens). */
    public void placeAt(double px, double py) {

        double margin = Math.max(amplitude, loopRadius);
        py = Math.max(GamePanel.PLAY_TOP + margin,
                      Math.min(GamePanel.PLAY_BOTTOM - h - margin, py));

        x = px;
        y = py;
        baseY = py;
        loopX = px + loopRadius;
    }

    /** A push up or down (a jelly's jellets fly apart when it splits). */
    public void kick(double dy) {
        vy = dy;
    }

    /**
     * How aggressively it shoots: 1.0 = normal. Higher means shorter waits between shots
     * and faster shots, and from 1.3 a gunner fires a three-way spread.
     */
    public void setAggression(double level) {
        aggression = Math.max(0.5, level);
        shootCooldown = (int) Math.round(shootCooldown / aggression);
    }

    public double getAggression() {
        return aggression;
    }

    /** Multiplies its health (tougher aliens in the later missions). */
    public void setToughness(double factor) {
        health = (int) Math.max(1, Math.round(health * factor));
        maxHealth = health;
    }

    public int getHealth() {
        return health;
    }

    public int getMaxHealth() {
        return maxHealth;
    }

    /** Makes the alien dodge your bullets. skill: 0.0 (never) to 1.0 (expert). */
    public void setEvasion(double skill) {
        evasion = Math.max(0, Math.min(1, skill));
    }

    public boolean isEvasive() {
        return evasion > 0;
    }

    /** True for the small ones a jelly or a carrier makes. */
    public boolean isMini() {
        return type == Type.JELLET || type == Type.DRONE;
    }

    /** True while a phantom has faded out: shots pass through it. */
    public boolean isPhased() {
        return type == Type.PHANTOM && state == 1;
    }

    /** True while a spinner spins fast: shots glance off it. */
    public boolean isGuarded() {
        return type == Type.SPINNER && state == 0;
    }

    /** Moves the alien one step. Divers and dashers aim at the player's height. */
    public void update(int playerCenterY) {

        tick++;

        if (shootCooldown > 0) {
            shootCooldown--;
        }

        if (muzzleFlash > 0) {
            muzzleFlash--;
        }

        if (hitFlash > 0) {
            hitFlash--;
        }

        if (dodgeFlash > 0) {
            dodgeFlash--;
        }

        if (healFlash > 0) {
            healFlash--;
        }

        if (deflectFlash > 0) {
            deflectFlash--;
        }

        if (pulse > 0) {
            pulse--;
        }

        switch (type) {

            case ZIGZAG:
                x -= speed;
                y = baseY + amplitude * Math.sin(tick * 0.06 + phase);
                break;

            case DIVER:
                x -= speed;

                // Steer toward the player until close, then it's a straight charge
                if (x > 330) {
                    double dy = playerCenterY - (y + h / 2.0);
                    double max = Math.min(3.4, speed * 0.9);
                    y += Math.max(-max, Math.min(max, dy * 0.05));
                }
                break;

            case LOOPER:
                loopX -= speed * 0.85;
                loopAngle += 0.075;
                x = loopX + loopRadius * Math.cos(loopAngle);
                y = baseY + loopRadius * Math.sin(loopAngle);
                break;

            case DASHER:
                updateDasher(playerCenterY);
                break;

            case TROOPER:
                updateTrooper(playerCenterY);
                break;

            case JELLY:
                updateJelly();
                break;

            case SAUCER:
                updateSaucer();
                break;

            case SPINNER:
                updateSpinner();
                break;

            case WATCHER:
                updateWatcher(playerCenterY);
                break;

            case PHANTOM:
                updatePhantom(playerCenterY);
                break;

            case MEDIC:
                updateMedic();
                break;

            case CARRIER:
                updateCarrier();
                break;

            case JELLET:
            case DRONE:
                // Small and quick: they home in on your height, all the way
                x -= speed;
                y += vy;
                vy *= 0.94;
                y += Math.max(-2.4, Math.min(2.4, (playerCenterY - getCenterY()) * 0.045));
                break;

            default:
                x -= speed;
                break;
        }

        if (!followsLane()) {
            y = Math.max(GamePanel.PLAY_TOP, Math.min(GamePanel.PLAY_BOTTOM - h, y));
        }
    }

    /** True for aliens that weave round a lane (their height comes from baseY, which keeps them on screen). */
    private boolean followsLane() {
        switch (type) {
            case ZIGZAG:
            case LOOPER:
            case JELLY:
            case SAUCER:
            case SPINNER:
            case PHANTOM:
            case MEDIC:
                return true;
            default:
                return false;
        }
    }

    private void updateDasher(int playerCenterY) {

        if (dashPhase == 0) {

            x -= speed * 0.75;

            if (x < 560) {
                dashPhase = 1;
                chargeTimer = 38;
            }

        } else if (dashPhase == 1) {

            chargeTimer--;

            if (chargeTimer <= 0) {

                // Lock onto where the player is right now, then go
                dashPhase = 2;
                double frames = Math.max(20.0, (x - 90) / (speed * 3.6));
                double dy = (playerCenterY - (y + h / 2.0)) / frames;
                dashVy = Math.max(-3.2, Math.min(3.2, dy));
            }

        } else {

            x -= speed * 3.6;
            y += dashVy;
        }
    }

    /** Trooper: hops on its jetpack every half second or so (state = ticks the flame still shows). */
    private void updateTrooper(int playerCenterY) {

        x -= speed;

        if (--stateTimer <= 0) {
            // Usually toward your height, sometimes the other way to throw off your aim
            double toward = Math.signum(playerCenterY - getCenterY());
            double direction = (toward == 0 || RANDOM.nextInt(3) == 0) ? (RANDOM.nextBoolean() ? 1 : -1) : toward;
            vy = direction * (2.6 + RANDOM.nextDouble());
            stateTimer = 32 + RANDOM.nextInt(16);
            state = 10;
        }

        y += vy;
        vy *= 0.93;

        if (state > 0) {
            state--;
        }

        // It bounces off the top and bottom of the play area
        if ((y < GamePanel.PLAY_TOP + 2 && vy < 0) || (y > GamePanel.PLAY_BOTTOM - h - 2 && vy > 0)) {
            vy = -vy;
        }
    }

    /** Jelly: swims in pulses, squeezing (state 1) and shooting forward, then gliding. */
    private void updateJelly() {

        stateTimer++;
        int cycle = stateTimer % 54;

        if (cycle == 0) {
            vx = speed * 2.8;
        }

        x -= vx + speed * 0.3;
        vx *= 0.92;
        state = (cycle < 10) ? 1 : 0;
        y = baseY + amplitude * Math.sin(tick * 0.03 + phase);
    }

    /** Saucer: flies in (state 0), hovers and fires (state 1), then flies off (state 2). */
    private void updateSaucer() {

        if (state == 0) {
            x -= speed * 1.2;
            if (x <= hoverX) {
                state = 1;
            }
        } else if (state == 1) {
            x -= 0.12;
            if (--stateTimer <= 0) {
                state = 2;
            }
        } else {
            x -= speed * 2.0;
        }

        y = baseY + amplitude * Math.sin(tick * 0.03 + phase);
    }

    /** Spinner: spins (state 0, shots glance off), then slows and wobbles (state 1, open to attack). */
    private void updateSpinner() {

        if (--stateTimer <= 0) {
            if (state == 0) {
                state = 1;
                stateTimer = 70;
                wantsShot = true;           // it throws off sparks as it slows
            } else {
                state = 0;
                stateTimer = 140;
            }
        }

        x -= (state == 0) ? speed : speed * 0.35;
        y = baseY + amplitude * Math.sin(tick * 0.05 + phase);
    }

    /**
     * Watcher: flies in (0), follows your height (1), locks on and takes aim (2: the red
     * line shows), fires, and after three bolts leaves (3).
     */
    private void updateWatcher(int playerCenterY) {

        if (state == 0) {
            x -= speed * 1.3;
            if (x <= hoverX) {
                state = 1;
                stateTimer = 50;
            }
        } else if (state == 1) {
            x -= 0.1;
            double dy = playerCenterY - getCenterY();
            y += Math.max(-1.3, Math.min(1.3, dy * 0.05));
            if (--stateTimer <= 0) {
                state = 2;
                stateTimer = 40;
                aimY = getShotY();
            }
        } else if (state == 2) {
            x -= 0.1;
            if (--stateTimer <= 0) {
                wantsShot = true;
                shotsFired++;
                state = (shotsFired >= 3) ? 3 : 1;
                stateTimer = 70;
            }
        } else {
            x -= speed * 2.2;
        }
    }

    /** Phantom: drifts (state 0), fades out and slips closer (state 1), then comes back firing. */
    private void updatePhantom(int playerCenterY) {

        stateTimer--;

        if (state == 0) {
            x -= speed;
            if (stateTimer <= 0) {
                state = 1;
                stateTimer = 50;
            }
        } else {
            x -= speed * 2.2;
            double dy = playerCenterY - (baseY + h / 2.0);
            double margin = amplitude;
            baseY = Math.max(GamePanel.PLAY_TOP + margin,
                             Math.min(GamePanel.PLAY_BOTTOM - h - margin, baseY + Math.max(-1.6, Math.min(1.6, dy * 0.03))));
            if (stateTimer <= 0) {
                state = 0;
                stateTimer = 130;
                wantsShot = true;
            }
        }

        y = baseY + amplitude * Math.sin(tick * 0.06 + phase);
    }

    /** Medic: drifts slowly, and every 100 ticks sends out a healing pulse (see takeHealPulse). */
    private void updateMedic() {

        x -= speed * 0.75;
        y = baseY + amplitude * Math.sin(tick * 0.04 + phase);

        if (--stateTimer <= 0) {
            stateTimer = 100;
            pulse = 34;
            healReady = true;
        }
    }

    /** Carrier: flies in (0), parks and launches drones two at a time (1), then leaves (2). */
    private void updateCarrier() {

        if (state == 0) {
            x -= speed * 1.2;
            if (x <= hoverX) {
                state = 1;
                stateTimer = 60;
            }
        } else if (state == 1) {
            x -= speed * 0.25;
            y += Math.sin(tick * 0.03) * 0.4;
            if (--stateTimer <= 0) {
                for (int side = -1; side <= 1; side += 2) {
                    Enemy drone = new Enemy(Type.DRONE, speedFactor);
                    drone.placeAt(x - 4, getCenterY() + side * 9);
                    drone.kick(side * 1.8);
                    spawns.add(drone);
                }
                launched += 2;
                stateTimer = 110;
                if (launched >= 6) {
                    state = 2;
                }
            }
        } else {
            x -= speed * 1.6;
        }
    }

    /** The drones a carrier has just launched (each is handed over once). */
    public List<Enemy> takeSpawns() {

        if (spawns.isEmpty()) {
            return java.util.Collections.emptyList();
        }

        List<Enemy> out = new ArrayList<>(spawns);
        spawns.clear();
        return out;
    }

    /** True once each time a medic's healing pulse goes out (the game then heals the aliens near it). */
    public boolean takeHealPulse() {

        boolean ready = healReady;
        healReady = false;
        return ready;
    }

    /** Healed by a medic: back up towards full health. */
    public void heal(int amount) {

        if (health < maxHealth) {
            health = Math.min(maxHealth, health + amount);
            healFlash = 16;
        }
    }

    /** How far a medic's healing pulse reaches. */
    static final int HEAL_RADIUS = 150;

    /**
     * Smart aliens look at every bullet flying toward them, work out where it
     * will be when it reaches them, and slide away from the ones that would hit.
     */
    public void evade(List<Bullet> bullets) {

        if (evasion <= 0 || x > GamePanel.SCREEN_WIDTH - 15 || (type == Type.DASHER && dashPhase == 2) || isPhased()) {
            return;
        }

        double centerY = y + h / 2.0;
        double lookAhead = 14 + 26 * evasion;           // how many ticks ahead it can "see"
        double push = 0;
        boolean danger = false;

        for (Bullet bullet : bullets) {

            Rectangle r = bullet.getBounds();
            double gap = x - (r.x + r.width);

            if (gap < -w) {
                continue;                                // already flown past
            }

            double ticks = Math.max(0, gap) / (bullet.getWeapon().speed + speed);

            if (ticks > lookAhead) {
                continue;                                // too far away to worry about yet
            }

            double bulletY = r.y + r.height / 2.0 + bullet.getDy() * ticks;

            if (Math.abs(bulletY - centerY) < h / 2.0 + 7) {
                danger = true;
                push += (bulletY <= centerY ? 1 : -1) / (1.0 + ticks);
            }
        }

        if (!danger) {
            return;
        }

        int direction = (push >= 0) ? 1 : -1;

        // Don't dodge into the edge of the screen
        if (direction < 0 && centerY < GamePanel.PLAY_TOP + 50) {
            direction = 1;
        } else if (direction > 0 && centerY > GamePanel.PLAY_BOTTOM - 50) {
            direction = -1;
        }

        nudge(direction * (1.3 + 1.9 * evasion));
        lastDodge = direction;
        dodgeFlash = 6;
    }

    private void nudge(double dy) {

        if (followsLane()) {
            double margin = Math.max(amplitude, loopRadius);
            baseY = Math.max(GamePanel.PLAY_TOP + margin,
                             Math.min(GamePanel.PLAY_BOTTOM - h - margin, baseY + dy));
            y += dy;
        } else {
            y = Math.max(GamePanel.PLAY_TOP, Math.min(GamePanel.PLAY_BOTTOM - h, y + dy));
        }
    }

    /**
     * The shots this alien fires this tick (usually none), and when.
     *
     *   GUNNER  - one shot straight left (a three-way spread when it is aggressive)
     *   SCOUT   - one shot aimed at where the player is
     *   ZIGZAG  - a quick pair of shots straight left
     *   DIVER   - an aimed shot while it lines up on you (not once it charges)
     *   LOOPER  - an aimed shot as it loops
     *   TROOPER - a burst of three shots straight left
     *   SAUCER  - a spread of three, while it hovers
     *   SPINNER - two sparks, up and down, as it slows
     *   WATCHER - one fast bolt along its red aim line
     *   PHANTOM - an aimed shot the moment it comes back
     *
     * Only aliens that are on screen (and past the entrance) shoot. The small aliens
     * shoot from the moment they come in, and across nearly the whole screen. Aggression
     * shortens the waits between shots and makes the shots faster.
     */
    public List<BossBullet> fire(int playerCenterX, int playerCenterY) {

        List<BossBullet> shots = new ArrayList<>();

        // The small aliens can shoot almost to the left edge; the others stop further right
        boolean small = (type == Type.SCOUT || type == Type.ZIGZAG || type == Type.TROOPER);
        int leftLimit = small ? 40 : 200;
        boolean inRange = x < GamePanel.SCREEN_WIDTH - 60 && x > leftLimit;

        double sx = getShotX();
        double sy = getShotY();

        // Every alien's shots are faster than they used to be, and faster still when it is aggressive
        double fast = SHOT_SPEED * (1.0 + 0.15 * (aggression - 1.0));

        // The newer invaders' special shots happen at set moments, not on a cooldown
        if (wantsShot) {
            wantsShot = false;
            if (!inRange) {
                return shots;
            }
            switch (type) {
                case SPINNER:
                    shots.add(new BossBullet(sx, sy, -4.5 * fast, -2.0, 0.6));
                    shots.add(new BossBullet(sx, sy, -4.5 * fast, 2.0, 0.6));
                    break;
                case WATCHER:
                    shots.add(new BossBullet(sx, aimY, -10.5 * fast, 0.0, 0.7));
                    break;
                case PHANTOM:
                    shots.add(aimedShot(sx, sy, playerCenterX, playerCenterY, 5.5 * fast));
                    break;
                default:
                    return shots;
            }
            muzzleFlash = 6;
            return shots;
        }

        // A trooper's burst: three shots, a few ticks apart
        if (type == Type.TROOPER && burstLeft > 0) {
            if (--burstGap <= 0 && inRange) {
                shots.add(new BossBullet(sx, sy, -5.2 * fast, 0.0, 0.6));
                burstLeft--;
                burstGap = 7;
                muzzleFlash = 4;
            }
            return shots;
        }

        if (shootCooldown > 0 || !inRange) {
            return shots;
        }

        switch (type) {

            case GUNNER:
                shots.add(new BossBullet(sx, sy, -5.0 * fast, 0.0, 0.6));
                if (aggression >= 1.3) {
                    shots.add(new BossBullet(sx, sy, -4.8 * fast, -1.3, 0.6));
                    shots.add(new BossBullet(sx, sy, -4.8 * fast, 1.3, 0.6));
                }
                shootCooldown = waitBetweenShots(85, 40);
                break;

            case SCOUT:
                shots.add(aimedShot(sx, sy, playerCenterX, playerCenterY, 5.5 * fast));
                shootCooldown = waitBetweenShots(65, 25);
                break;

            case ZIGZAG:
                shots.add(new BossBullet(sx, sy - 5, -5.0 * fast, 0.0, 0.6));
                shots.add(new BossBullet(sx, sy + 5, -5.0 * fast, 0.0, 0.6));
                shootCooldown = waitBetweenShots(85, 25);
                break;

            case DIVER:
                if (x <= 330) {
                    return shots;                   // once it charges, it only rams
                }
                shots.add(aimedShot(sx, sy, playerCenterX, playerCenterY, 5.5 * fast));
                shootCooldown = waitBetweenShots(95, 30);
                break;

            case LOOPER:
                shots.add(aimedShot(sx, sy, playerCenterX, playerCenterY, 5.0 * fast));
                shootCooldown = waitBetweenShots(100, 30);
                break;

            case TROOPER:
                burstLeft = 3;
                burstGap = 0;
                shootCooldown = waitBetweenShots(110, 40);
                return shots;

            case SAUCER:
                if (state != 1) {
                    return shots;                   // it only fires while it hovers
                }
                shots.add(new BossBullet(sx, sy, -5.0 * fast, 0.0, 0.6));
                shots.add(new BossBullet(sx, sy, -4.8 * fast, -1.4, 0.6));
                shots.add(new BossBullet(sx, sy, -4.8 * fast, 1.4, 0.6));
                shootCooldown = waitBetweenShots(100, 40);
                break;

            default:
                return shots;
        }

        muzzleFlash = 6;
        return shots;
    }

    /** How much faster every alien's shots are than they used to be. */
    private static final double SHOT_SPEED = 1.05;

    /** Ticks until the next shot: base plus a random part, shorter for an aggressive alien. */
    private int waitBetweenShots(int base, int spread) {
        return (int) Math.round((base + RANDOM.nextInt(spread)) / aggression);
    }

    /** A shot aimed at the player: it slides across to where they are. */
    private static BossBullet aimedShot(double sx, double sy, int playerCenterX, int playerCenterY, double speed) {

        double frames = Math.max(20.0, (sx - playerCenterX) / speed);
        double vy = Math.max(-3.2, Math.min(3.2, (playerCenterY - sy) / frames));
        return new BossBullet(sx, sy, -speed, vy, 0.6);
    }

    /**
     * Takes a hit. A faded phantom takes nothing (shots pass through it), and a spinning
     * spinner only a fifth of it (the shot glances off).
     */
    public void takeDamage(int damage) {

        if (isPhased()) {
            return;
        }

        if (isGuarded()) {
            damage = Math.max(1, damage / 5);
            deflectFlash = 6;
        }

        health -= damage;
        hitFlash = 4;
    }

    public boolean isDead() {
        return health <= 0;
    }

    public int getScore() {
        int base;
        switch (type) {
            case ZIGZAG: base = 15; break;
            case GUNNER: base = 25; break;
            case DIVER:  base = 20; break;
            case LOOPER: base = 20; break;
            case DASHER: base = 30; break;
            case EXPLODER: base = 20; break;
            case TROOPER: base = 12; break;
            case JELLY:   base = 18; break;
            case SAUCER:  base = 25; break;
            case SPINNER: base = 25; break;
            case WATCHER: base = 25; break;
            case PHANTOM: base = 22; break;
            case MEDIC:   base = 35; break;
            case CARRIER: base = 45; break;
            case JELLET:
            case DRONE:   base = 5; break;
            default:     base = 10; break;
        }
        return isEvasive() ? base + 10 : base;
    }

    public Type getType() {
        return type;
    }

    /** The alien's rank: 1 drone, 2 fighter, 3 elite (the art is drawn to match, see AlienArt). */
    public int getRank() {
        return rankOf(type);
    }

    static int rankOf(Type type) {
        switch (type) {
            case SCOUT:
            case ZIGZAG:
            case TROOPER:
            case JELLET:
            case DRONE:
                return 1;
            case DASHER:
            case EXPLODER:
            case MEDIC:
            case CARRIER:
                return 3;
            default:
                return 2;
        }
    }

    // ===============================================================
    // DRAWING
    // ===============================================================

    /**
     * Draws the alien's pixel art (see AlienArt). The picture depends on the alien's rank
     * and type, and it moves: it bobs, blinks and its limbs swing. The newer invaders also
     * show what they are up to: a watcher's aim line, a phantom fading, a medic's healing
     * ring, a spinner's sparks.
     */
    public void draw(Graphics g) {

        Graphics2D g2 = (Graphics2D) g.create();

        // Afterimage when a smart alien dodges
        if (dodgeFlash > 0) {
            g2.setColor(new Color(0, 230, 255, dodgeFlash * 14));
            UI.pixelOval(g2, x2(), iy2() + 5 - lastDodge * 9, w, h - 5, true);
        }

        // A watcher locked on: a flickering red line shows where its bolt will go
        if (type == Type.WATCHER && state == 2) {
            int alpha = (tick % 6 < 3) ? 190 : 110;
            g2.setColor(new Color(255, 60, 70, alpha));
            for (int lx = getShotX() - 8; lx > 0; lx -= 12) {
                g2.fillRect(lx - 6, (int) aimY, 6, 2);
            }
        }

        // A medic's healing pulse: a green ring that spreads out
        if (type == Type.MEDIC && pulse > 0) {
            double grow = 1.0 - pulse / 34.0;
            int r = (int) (HEAL_RADIUS * grow);
            g2.setStroke(new java.awt.BasicStroke(2f));
            g2.setColor(new Color(90, 255, 150, (int) (170 * (pulse / 34.0))));
            UI.pixelOval(g2, getCenterX() - r, getCenterY() - r, r * 2, r * 2, false);
        }

        // A faded phantom is only a faint shimmer
        if (isPhased()) {
            float alpha = (stateTimer > 44 || stateTimer < 6) ? 0.45f : 0.16f + 0.06f * (tick % 3);
            g2.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
        }

        // A charging elite shakes a little before it dashes
        boolean charging = (type == Type.DASHER && dashPhase == 1);
        double shake = charging ? ((tick % 2 == 0) ? 2 : -2) : 0;

        AlienArt.draw(g2, type, getCenterX() + shake, getCenterY(), tick, hitFlash > 0, charging || special());

        // The muzzle flash: a short glow at the front of the alien as it fires
        if (muzzleFlash > 0) {
            int size = 4 + muzzleFlash;
            g2.setColor(new Color(255, 170, 60, 60 + muzzleFlash * 20));
            UI.pixelOval(g2, x2() - size / 2, iy2() + h / 2 - size / 2, size, size, true);
        }

        // A spinner knocking a shot away: white sparks off its front
        if (deflectFlash > 0) {
            g2.setColor(new Color(255, 255, 255, 60 + deflectFlash * 30));
            for (int k = 0; k < 3; k++) {
                int sx = x2() - 2 - (6 - deflectFlash) * (2 + k);
                int sy = getCenterY() - 8 + k * 8 + (k - 1) * (6 - deflectFlash);
                g2.fillRect(sx, sy, 3, 3);
            }
        }

        // Healed by a medic: a green plus floats over it
        if (healFlash > 0) {
            int px = getCenterX();
            int py = iy2() - 8 - (16 - healFlash);
            g2.setColor(new Color(90, 255, 150, Math.min(255, healFlash * 24)));
            g2.fillRect(px - 1, py - 4, 3, 9);
            g2.fillRect(px - 4, py - 1, 9, 3);
        }

        g2.dispose();
    }

    /** True while one of the newer invaders is doing its special thing (the art shows it). */
    private boolean special() {
        switch (type) {
            case TROOPER: return state > 0;                         // jetpack firing
            case JELLY:   return state == 1;                        // squeezing
            case SPINNER: return state == 1;                        // slowed and wobbling
            case WATCHER: return state == 2;                        // locked on
            case PHANTOM: return state == 1;                        // faded
            case MEDIC:   return pulse > 0;                         // healing
            case CARRIER: return state == 1 && stateTimer < 24;     // about to launch
            default:      return false;
        }
    }

    private int x2() {
        return (int) x;
    }

    private int iy2() {
        return (int) y;
    }

    /** The hit area. A faded phantom has none, so shots (and you) pass through it. */
    public Rectangle getBounds() {

        if (isPhased()) {
            return new Rectangle(-1000, -1000, 0, 0);
        }

        return new Rectangle((int) x, (int) y, w, h);
    }

    public int getCenterX() {
        return (int) x + w / 2;
    }

    public int getCenterY() {
        return (int) y + h / 2;
    }

    /** Where an armed alien's shot appears. */
    public int getShotX() {
        return (int) x - 10;
    }

    public int getShotY() {
        return (int) y + h / 2 - 4;
    }

    public boolean isOffScreen() {
        return x + w < 0 || y > GamePanel.SCREEN_HEIGHT + 40 || y < -60;
    }

}
