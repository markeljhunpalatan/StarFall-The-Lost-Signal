package starlightrescue;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * The hangar's previews. Point at an upgrade card and the ship's bay turns into a small
 * practice range that shows the ship as it would be with that upgrade bought (or as it
 * is, once the upgrade is maxed):
 *
 *   CANNONS       the gun firing at practice aliens: the next gun, more damage per bullet
 *                 for MK II, or the max weapon picked (the three take turns when the next
 *                 step is the one that unlocks them)
 *   AMMO CORE     the magazine running down as it fires, then the reload
 *   ENGINES       the ship's speed dodging shots, with boost dashes once it has MK II
 *   HULL ARMOR    shots hitting the hull, the lives it has, and nano-repair for MK II
 *   TARGETING     critical hits, in gold
 *   TRACTOR BEAM  the beam pulling in what the aliens drop, and the salvage bonus
 *   AUTOPILOT     the ship dodging and firing on its own
 *
 * The range is its own little world, W wide, drawn scaled down into the bay. It uses the
 * game's own shots, aliens and effects, but makes no sound and touches nothing in the
 * real game.
 */
final class UpgradePreview {

    static final int NONE = -1;
    static final int AUTOPILOT = Upgrades.TRACKS;          // the Autopilot card

    static final double W = 500;                            // the range's width (its height follows the bay's)
    private static final double SCALE = HangarBay.WIDTH / W;
    private static final int SETTLE_TICKS = 6;              // the pointer rests on a card this long before its preview shows
    private static final int FADE_TICKS = 8;
    private static final int SHIP_LEFT = 30;
    private static final int TURN_TICKS = 170;              // each max weapon's turn, when all three are shown
    private static final int ALIEN_HEALTH = 60;
    private static final int RESPAWN_TICKS = 40;
    private static final double ALIEN_SHOT_SPEED = 5.5;
    private static final int REPAIR_SPEEDUP = 10;           // nano-repair runs this much faster here, so it can be seen
    private static final int KILL_CREDITS = 10;             // what a practice alien is worth (to show the salvage bonus)

    /** A practice alien: it bobs in place, flashes when hit, and comes back a moment after it is destroyed. */
    private static final class Dummy {
        final Enemy.Type type;
        final double x;
        final double baseY;
        final double phase;
        final int fullHealth;
        double y;
        int health;
        int flash = 0;
        int down = 0;           // ticks until it comes back
        int shootWait;
        int numberWait = 0;     // ticks until it shows another damage number

        Dummy(Enemy.Type type, double x, double baseY, int health, double phase, int shootWait) {
            this.type = type;
            this.x = x;
            this.baseY = baseY;
            this.y = baseY;
            this.fullHealth = health;
            this.health = health;
            this.phase = phase;
            this.shootWait = shootWait;
        }

        boolean up() {
            return down == 0;
        }

        Rectangle2D bounds() {
            return new Rectangle2D.Double(x - 17, y - 15, 34, 30);
        }
    }

    /** One of the ship's shots, and the alien it hunts (homing shots). */
    private static final class Shot {
        final Bullet bullet;
        Dummy target;

        Shot(Bullet bullet, Dummy target) {
            this.bullet = bullet;
            this.target = target;
        }
    }

    /** A few words that float up and fade: damage, "CRIT!", credits. */
    private static final class Popup {
        final String text;
        final double x;
        double y;
        int life = 36;
        final Color color;
        final boolean coin;

        Popup(String text, double x, double y, Color color, boolean coin) {
            this.text = text;
            this.x = x;
            this.y = y;
            this.color = color;
            this.coin = coin;
        }
    }

    // Measures the caption before anything is drawn (see captionLines)
    private static final Graphics2D MEASURE = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();

    private int pointed = NONE;
    private int rest = 0;
    private int captionHeight = 19;                 // the caption's strip at the bottom: one line, or two
    private int subject = NONE;
    private String shipState = "";
    private int tick = 0;
    private double height = 200;

    private Upgrades after = new Upgrades();       // the ship with the upgrade bought
    private boolean nextStep = false;               // true if the preview is of a step not bought yet
    private boolean unlocking = false;              // true if that step unlocks the max weapons
    private final Player ship = new Player();
    private double shipY;
    private double goalY;
    private final List<double[]> ghosts = new ArrayList<>();   // the boost's afterimages: y, age
    private int boostTimer = 0;
    private int boostWait = 0;
    private int hitFlash = 0;

    private final Random random = new Random(11);
    private final List<Dummy> dummies = new ArrayList<>();
    private final List<Shot> shots = new ArrayList<>();
    private final List<BossBullet> incoming = new ArrayList<>();
    private final List<FrameEffect> effects = new ArrayList<>();
    private final List<Explosion> explosions = new ArrayList<>();
    private final List<PowerUp> drops = new ArrayList<>();
    private final List<Popup> popups = new ArrayList<>();
    private final List<double[]> bolts = new ArrayList<>();
    private int cooldown = 0;
    private MaxWeapon lastMax = null;

    private int lanceCharge = 0;
    private int lanceFlash = 0;
    private int lanceY = 0;
    private int lanceX = 0;

    private double rounds = 0;
    private int reloadLeft = 0;

    private int lives = 0;
    private int refillWait = 0;
    private double condition = 1.0;

    // ---------------------------------------------------------------
    // WHAT IS SHOWN
    // ---------------------------------------------------------------

    /** The card at (x, y) on the hangar: a track, AUTOPILOT, or NONE (also while the Spaceman's cards show). */
    static int cardAt(int x, int y, boolean spaceman) {

        if (spaceman || x < 0 || y < 0) {
            return NONE;
        }
        for (int i = 0; i < Upgrades.TRACKS; i++) {
            if (Layout.UPGRADE_CARDS[i].contains(x, y)) {
                return i;
            }
        }
        return Layout.AUTOPILOT_CARD.contains(x, y) ? AUTOPILOT : NONE;
    }

    boolean showing() {
        return subject != NONE;
    }

    /** The card being previewed (NONE if none). */
    int subject() {
        return subject;
    }

    void stop() {
        pointed = NONE;
        rest = 0;
        start(NONE, null, "");
    }

    /**
     * Each tick on the hangar. card is the card under the pointer; while the bay's arms are
     * at work (fitting or removing a part) they are shown instead. bayHeight is the bay's
     * height on screen.
     */
    void update(int card, Upgrades hangar, boolean armsBusy, int bayHeight) {

        height = bayHeight / SCALE;

        // The pointer rests on a card a moment before its preview shows (so passing over the
        // cards does not flash them up); from one card straight to another, it changes at once
        rest = (card == pointed) ? rest + 1 : 0;
        pointed = card;
        int wanted = (card == NONE || armsBusy) ? NONE
                   : (subject != NONE || rest >= SETTLE_TICKS) ? card : NONE;

        String state = (hangar == null) ? "" : stateOf(hangar) + " " + bayHeight;
        if (wanted != subject || (wanted != NONE && !state.equals(shipState))) {
            start(wanted, hangar, state);
        }
        if (subject == NONE) {
            return;
        }

        tick++;
        ship.animate();
        run();
    }

    /** The ship's levels and choices: the preview starts again if they change (something was bought or sold), or the bay's size does. */
    private static String stateOf(Upgrades ship) {
        return Arrays.toString(ship.levelsSnapshot()) + ship.getMaxWeapon();
    }

    private void start(int card, Upgrades hangar, String state) {

        subject = card;
        shipState = state;
        tick = 0;
        dummies.clear();
        shots.clear();
        incoming.clear();
        effects.clear();
        explosions.clear();
        drops.clear();
        popups.clear();
        bolts.clear();
        ghosts.clear();
        cooldown = 18;
        lanceCharge = 0;
        lanceFlash = 0;
        boostTimer = 0;
        boostWait = 0;
        hitFlash = 0;
        refillWait = 0;
        condition = 1.0;
        lastMax = null;

        if (card == NONE || hangar == null) {
            return;
        }

        // The ship as it would be with this card's next step bought
        int[] levels = hangar.levelsSnapshot();
        nextStep = (card == AUTOPILOT) ? !hangar.hasAutopilot() : !hangar.isMaxed(card);
        if (card < Upgrades.TRACKS && nextStep) {
            levels[card]++;
        }
        if (card == AUTOPILOT) {
            levels[Upgrades.TRACKS] = 1;
        }
        after = new Upgrades();
        after.restoreLevels(levels);
        after.setMaxWeapon(hangar.getMaxWeapon());
        ship.setLoadout(after);
        unlocking = card == Upgrades.CANNONS && nextStep && after.maxWeaponReady();

        captionHeight = captionLines(MEASURE).size() > 1 ? 30 : 19;
        shipY = row(0.5);
        goalY = shipY;
        rounds = after.getAmmoMax();
        reloadLeft = 0;
        lives = GamePanel.START_LIVES + after.getHullLevel();

        Enemy.Type[] four = {Enemy.Type.SCOUT, Enemy.Type.GUNNER, Enemy.Type.ZIGZAG, Enemy.Type.SAUCER};

        switch (card) {
            case Upgrades.ENGINES:
            case Upgrades.HULL:
                // Two gunners at the far side, taking turns to shoot at the ship
                dummies.add(new Dummy(Enemy.Type.GUNNER, W * 0.88, row(0.18), ALIEN_HEALTH, 0, 30));
                dummies.add(new Dummy(Enemy.Type.GUNNER, W * 0.9, row(0.82), ALIEN_HEALTH, 2.1, 58));
                goalY = row(0.15);
                shipY = goalY;
                break;
            case AUTOPILOT:
                dummies.add(new Dummy(Enemy.Type.GUNNER, W * 0.86, row(0.18), ALIEN_HEALTH, 0, 34));
                dummies.add(new Dummy(Enemy.Type.SCOUT, W * 0.66, row(0.5), ALIEN_HEALTH, 1.2, 9999));
                dummies.add(new Dummy(Enemy.Type.GUNNER, W * 0.9, row(0.82), ALIEN_HEALTH, 2.1, 64));
                goalY = row(0.15);
                shipY = goalY;
                break;
            case Upgrades.TRACTOR:
                place(four, 1);
                break;
            default:
                place(four, ALIEN_HEALTH);
                break;
        }
    }

    /** Puts the practice aliens out (zigzagging, so lightning can leap between them). */
    private void place(Enemy.Type[] types, int health) {

        double[][] spots = {{0.53, 0.2}, {0.67, 0.8}, {0.8, 0.24}, {0.93, 0.78}};
        for (int i = 0; i < types.length; i++) {
            dummies.add(new Dummy(types[i], W * spots[i][0], row(spots[i][1]), health, i * 1.7, 9999));
        }
    }

    /** A height on the range, as a share (0 - 1) of the band between the words at the top and the caption at the bottom. */
    private double row(double share) {
        double top = 24 / SCALE;
        double bottom = height - (captionHeight + 2) / SCALE;
        return top + (bottom - top) * share;
    }

    // ---------------------------------------------------------------
    // EACH TICK
    // ---------------------------------------------------------------

    private void run() {

        for (Dummy d : dummies) {
            if (d.down > 0) {
                d.down--;
                if (d.down == 0) {
                    d.health = d.fullHealth;
                }
            }
            d.y = d.baseY + Math.sin(tick * 0.035 + d.phase) * 9;
            if (d.flash > 0) {
                d.flash--;
            }
            if (d.numberWait > 0) {
                d.numberWait--;
            }
        }

        switch (subject) {
            case Upgrades.AMMO:
                bob();
                fireFromMagazine();
                break;
            case Upgrades.ENGINES:
                dodge();
                alienFire();
                break;
            case Upgrades.HULL:
                bob();
                alienFire();
                hull();
                break;
            case Upgrades.TRACTOR:
                bob();
                fire();
                tractor();
                break;
            case AUTOPILOT:
                dodge();
                alienFire();
                fire();
                break;
            default:
                bob();
                fire();
                break;
        }

        moveShots();
        moveIncoming();

        effects.forEach(FrameEffect::update);
        effects.removeIf(FrameEffect::isFinished);
        explosions.forEach(Explosion::update);
        explosions.removeIf(Explosion::isFinished);
        for (Popup p : popups) {
            p.life--;
            p.y -= 0.7;
        }
        popups.removeIf(p -> p.life <= 0);
        for (double[] bolt : bolts) {
            bolt[4]++;
        }
        bolts.removeIf(b -> b[4] >= GamePanel.TEMPEST_FLASH);
        for (double[] ghost : ghosts) {
            ghost[1]++;
        }
        ghosts.removeIf(gh -> gh[1] > 9);
        if (lanceFlash > 0) {
            lanceFlash--;
        }
        if (hitFlash > 0) {
            hitFlash--;
        }
    }

    /** The ship drifts gently up and down (it holds still for the lance, which fires straight along its line). */
    private void bob() {
        boolean lance = maxWeaponShown() == MaxWeapon.STARFALL_LANCE;
        goalY = row(0.5) + (lance ? 0 : Math.sin(tick * 0.025) * (row(1) - row(0)) * 0.22);
        shipY += (goalY - shipY) * 0.15;
    }

    private double noseX() {
        return SHIP_LEFT + 64;
    }

    private double shipCenterX() {
        return SHIP_LEFT + 32;
    }

    /** The max weapon on show: the picked one, or each in turn when the next step unlocks them (null for the plain guns). */
    private MaxWeapon maxWeaponShown() {

        if (unlocking) {
            return MaxWeapon.values()[(tick / TURN_TICKS) % MaxWeapon.values().length];
        }
        return after.maxWeaponReady() ? after.getMaxWeapon() : null;
    }

    // ---------------------------------------------------------------
    // THE SHIP'S GUNS
    // ---------------------------------------------------------------

    /** Fires the ship's gun when it is ready. Returns true if a volley went out. */
    private boolean fire() {

        MaxWeapon max = maxWeaponShown();
        if (max != lastMax) {
            lanceCharge = 0;              // a new max weapon's turn
            lastMax = max;
        }

        if (cooldown > 0) {
            cooldown--;
            return false;
        }

        int delay = after.getShotDelay();
        int bonus = Upgrades.caliberBonus(after.getCaliberLevel());
        double x = noseX();
        double y = shipY;

        if (max == MaxWeapon.STARFALL_LANCE) {
            lanceCharge++;
            if (lanceCharge < GamePanel.LANCE_FULL + 12) {
                return false;
            }
            fireLance();
            lanceCharge = 0;
            cooldown = GamePanel.LANCE_COOLDOWN + 24;
            return true;
        }

        if (max == MaxWeapon.TEMPEST_CHAIN) {
            fireTempest(x, y, GamePanel.TEMPEST_DAMAGE + bonus);
            cooldown = (int) Math.round(delay * 1.2);
            return true;
        }

        if (max == MaxWeapon.NOVA_SWARM) {
            List<Dummy> targets = new ArrayList<>();
            for (Dummy d : dummies) {
                if (d.up()) {
                    targets.add(d);
                }
            }
            targets.sort((a, b) -> Double.compare(a.y, b.y));
            double[] spread = {-2.6, -1.3, 0, 1.3, 2.6};
            for (int k = 0; k < spread.length; k++) {
                Dummy target = targets.isEmpty() ? null : targets.get(k * targets.size() / spread.length);
                shots.add(new Shot(shot(x, y, spread[k], Weapon.NOVA, Weapon.NOVA.damage + bonus, 0), target));
            }
            cooldown = (int) Math.round(delay * 1.5);
            return true;
        }

        // The plain guns, as WeaponSystem.fireWeapon fires them
        Weapon weapon = Weapon.forLevel(after.getWeaponLevel());
        int damage = weapon.damage + bonus;
        if (weapon == Weapon.ARC) {
            shots.add(new Shot(shot(x, y - 7, 0, weapon, damage, 0), null));
            shots.add(new Shot(shot(x, y + 7, 0, weapon, damage, Math.PI), null));
        } else if (weapon.homing) {
            shots.add(new Shot(shot(x, y - 8, -1.2, weapon, damage, 0), null));
            shots.add(new Shot(shot(x, y, 0, weapon, damage, 0), null));
            shots.add(new Shot(shot(x, y + 8, 1.2, weapon, damage, 0), null));
        } else {
            shots.add(new Shot(shot(x, y, 0, weapon, damage, 0), null));
        }
        cooldown = delay;
        return true;
    }

    /** A shot from the ship, in its colour; with TARGETING some are critical hits. */
    private Bullet shot(double x, double y, double dy, Weapon weapon, int damage, double phase) {

        boolean critical = after.rollCritical(random);
        Bullet b = new Bullet(x, y, dy, weapon, (int) Math.round(damage * (critical ? after.getCritDamage() : 1.0)), phase);
        b.setHue(ship.getShotHue());
        b.setCritical(critical);
        return b;
    }

    /** The Tempest Chain: lightning to the nearest alien ahead, then leaping on, weaker each leap (see WeaponSystem.fireTempest). */
    private void fireTempest(double x, double y, int damage) {

        boolean critical = after.rollCritical(random);
        int hit = (int) Math.round(damage * (critical ? after.getCritDamage() : 1.0));
        List<Dummy> struck = new ArrayList<>();
        double fromX = x;
        double fromY = y;

        for (int k = 0; k <= GamePanel.TEMPEST_LEAPS; k++) {
            Dummy next = null;
            double best = (k == 0) ? GamePanel.TEMPEST_REACH : GamePanel.TEMPEST_LEAP;
            for (Dummy d : dummies) {
                double far = Math.hypot(d.x - fromX, d.y - fromY);
                if (d.up() && !struck.contains(d) && (k > 0 || d.x > x + 10) && far < best) {
                    best = far;
                    next = d;
                }
            }
            if (next == null) {
                break;
            }
            bolts.add(new double[]{fromX, fromY, next.x, next.y, 0, random.nextInt(1 << 20), critical ? 1 : 0});
            explosions.add(new Explosion(next.x, next.y, 0.35));
            struck.add(next);
            hurt(next, hit, critical);
            fromX = next.x;
            fromY = next.y;
            hit = Math.max(1, (int) Math.round(hit * GamePanel.TEMPEST_FALLOFF));
        }

        if (struck.isEmpty()) {
            bolts.add(new double[]{x, y, x + 200, y + random.nextInt(60) - 30, 0, random.nextInt(1 << 20), 0});
        }
    }

    /** The Starfall Lance at full charge: a beam along the ship's line that hits every alien it crosses. */
    private void fireLance() {

        boolean critical = after.rollCritical(random);
        int damage = (int) Math.round(Upgrades.lanceDamage(1.0, after.getCaliberLevel()) * (critical ? after.getCritDamage() : 1.0));
        int half = 30;
        lanceX = (int) noseX();
        lanceY = (int) Math.round(shipY);
        lanceFlash = GamePanel.LANCE_FLASH;

        Rectangle2D beam = new Rectangle2D.Double(lanceX, lanceY - half, W, half * 2);
        for (Dummy d : dummies) {
            if (d.up() && beam.intersects(d.bounds())) {
                hurt(d, damage, critical);
            }
        }
    }

    /** AMMO CORE: the gun fires until the magazine is empty, then reloads. */
    private void fireFromMagazine() {

        if (reloadLeft > 0) {
            reloadLeft--;
            if (reloadLeft == 0) {
                rounds = after.getAmmoMax();
            }
            return;
        }
        if (fire()) {
            // The range empties a magazine in about two dozen volleys, whatever its size, so the reload comes round soon
            rounds = Math.max(0, rounds - after.getAmmoMax() / 24.0);
            if (rounds <= 0.01) {
                reloadLeft = after.getReloadTicks();
            }
        }
    }

    private void moveShots() {

        List<Shot> born = new ArrayList<>();

        for (Iterator<Shot> it = shots.iterator(); it.hasNext(); ) {

            Shot s = it.next();
            Bullet b = s.bullet;

            if (b.getWeapon().homing) {
                Dummy target = (s.target != null && s.target.up() && s.target.x > b.getX()) ? s.target : nearestAhead(b.getX(), b.getY(), null);
                if (target != null) {
                    b.steer(target.x, target.y);
                }
            }
            b.update();

            if (b.getX() > W + 30 || b.getY() < -30 || b.getY() > height + 30) {
                it.remove();
                continue;
            }

            Rectangle hitBox = b.getBounds();
            for (Dummy d : dummies) {
                if (d.up() && d.bounds().intersects(hitBox)) {
                    it.remove();
                    land(b, d, born);
                    break;
                }
            }
        }
        shots.addAll(born);
    }

    /** A shot hits a practice alien: damage, its burst, a fireball's splash, a critical hit's gold, a Nova star's split. */
    private void land(Bullet b, Dummy d, List<Shot> born) {

        Weapon weapon = b.getWeapon();
        BufferedImage[] burst = weapon.impact(b.getHue());
        if (burst.length > 0) {
            effects.add(new FrameEffect(burst, b.getX() + 6, b.getY(), weapon == Weapon.FIREBALL ? 1.5 : 1.1, 2));
        }
        if (b.isCritical()) {
            BufferedImage[] gold = Weapon.COMET.impact(0.12f);
            if (gold.length > 0) {
                effects.add(new FrameEffect(gold, b.getX() + 6, b.getY(), 1.7, 2));
            }
        }

        hurt(d, b.getDamage(), b.isCritical());

        if (weapon.splash > 0) {
            for (Dummy other : dummies) {
                if (other != d && other.up() && Math.hypot(other.x - b.getX(), other.y - b.getY()) <= weapon.splash) {
                    hurt(other, b.getDamage() / 2, false);
                }
            }
        }

        if (weapon == Weapon.NOVA) {
            int damage = Math.max(1, Weapon.NOVA_SHARD.damage + Upgrades.caliberBonus(after.getCaliberLevel()) / 2);
            for (int k = 0; k < 2; k++) {
                Dummy next = nearestAhead(b.getX(), b.getY(), d);
                born.add(new Shot(shot(b.getX() + 8, b.getY(), (k == 0) ? -2.2 : 2.2, Weapon.NOVA_SHARD, damage, 0), next));
            }
        }
    }

    /** Damages a practice alien (with a damage number, now and then); at none left it blows up, and comes back later. */
    private void hurt(Dummy d, int damage, boolean critical) {

        if (!d.up()) {
            return;
        }
        d.health -= damage;
        d.flash = 4;

        if (critical) {
            popups.add(new Popup("CRIT!", d.x, d.y - 26, new Color(255, 214, 90), false));
        } else if (d.numberWait == 0) {
            popups.add(new Popup(String.valueOf(damage), d.x + 8, d.y - 20, Color.WHITE, false));
            d.numberWait = 10;
        }

        if (d.health <= 0) {
            d.down = RESPAWN_TICKS;
            explosions.add(new Explosion(d.x, d.y, 0.8));
            if (subject == Upgrades.TRACTOR) {
                PowerUp.Type[] kinds = PowerUp.Type.values();
                drops.add(new PowerUp(d.x - PowerUp.SIZE / 2.0, d.y - PowerUp.SIZE / 2.0, kinds[random.nextInt(kinds.length)]));
                popups.add(new Popup("+" + after.withSalvage(KILL_CREDITS), d.x, d.y - 18, UI.GOLD, true));
            }
        }
    }

    private Dummy nearestAhead(double x, double y, Dummy leaveOut) {

        Dummy best = null;
        double bestFar = Double.MAX_VALUE;
        for (Dummy d : dummies) {
            double far = Math.hypot(d.x - x, d.y - y);
            if (d != leaveOut && d.up() && d.x > x - 10 && far < bestFar) {
                bestFar = far;
                best = d;
            }
        }
        return best;
    }

    // ---------------------------------------------------------------
    // THE ALIENS' SHOTS, DODGING AND THE HULL
    // ---------------------------------------------------------------

    /** The gunners take turns shooting at where the ship is. */
    private void alienFire() {

        for (Dummy d : dummies) {
            if (!d.up() || d.shootWait > 1000) {
                continue;
            }
            if (--d.shootWait <= 0) {
                double fromX = d.x - 20;
                double flight = (fromX - shipCenterX()) / ALIEN_SHOT_SPEED;
                double vy = (shipY - d.y) / Math.max(1, flight);
                incoming.add(new BossBullet(fromX - 8, d.y - 5, -ALIEN_SHOT_SPEED / BossBullet.PACE, vy / BossBullet.PACE, 0.8));
                d.shootWait = (subject == Upgrades.HULL ? 52 : 60) + random.nextInt(24);
            }
        }
    }

    private void moveIncoming() {

        Rectangle hull = new Rectangle(SHIP_LEFT + 6, (int) shipY - 14, 54, 28);

        for (Iterator<BossBullet> it = incoming.iterator(); it.hasNext(); ) {
            BossBullet b = it.next();
            b.update();
            if (b.getCenterX() < -30) {
                it.remove();
            } else if (b.getBounds().intersects(hull)) {
                it.remove();
                shipHit(b.getCenterX(), b.getCenterY());
            }
        }
    }

    private void shipHit(double x, double y) {

        hitFlash = 10;
        explosions.add(new Explosion(x, y, 0.45));

        if (subject == Upgrades.HULL && refillWait == 0) {
            lives = Math.max(0, lives - 1);
            condition = Math.max(0.2, condition - 0.2);
            if (lives <= 1) {
                refillWait = 70;        // the range lets the ship off before its last life, and starts again
            }
        }
    }

    /** HULL ARMOR: the lives come back when the round restarts; with MK II, nano-repair mends the hull as it goes. */
    private void hull() {

        if (refillWait > 0 && --refillWait == 0) {
            lives = GamePanel.START_LIVES + after.getHullLevel();
            if (after.getNanoLevel() == 0) {
                condition = 1.0;
            }
        }
        if (after.getNanoLevel() > 0 && condition < 1.0) {
            condition = Math.min(1.0, condition + after.getNanoRepair() * REPAIR_SPEEDUP / 100.0 / 60.0);
        }
    }

    /**
     * ENGINES and the AUTOPILOT: the ship keeps to one of two lanes, and when a shot is
     * coming down its lane it moves to the other at its speed (with a boost dash when it
     * has one ready).
     */
    private void dodge() {

        boolean threat = false;
        for (BossBullet b : incoming) {
            double ahead = b.getCenterX() - shipCenterX();
            if (ahead > 0 && ahead < 200 && Math.abs(b.getCenterY() - shipY) < 30) {
                threat = true;
            }
        }
        if (threat && Math.abs(goalY - shipY) < 4) {
            goalY = (shipY < row(0.5)) ? row(0.85) : row(0.15);
            if (after.getBoostLevel() > 0 && boostWait == 0) {
                boostTimer = 9;
                boostWait = after.getBoostCooldown();
            }
        }

        double speed = after.getSpeed() * (boostTimer > 0 ? 3 : 1);
        double gap = goalY - shipY;
        shipY += Math.signum(gap) * Math.min(Math.abs(gap), speed);
        if (boostTimer > 0) {
            boostTimer--;
            ghosts.add(new double[]{shipY, 0});
        }
        if (boostWait > 0) {
            boostWait--;
        }
    }

    /** TRACTOR BEAM: what the aliens drop drifts toward the ship; inside the beam's reach it is pulled in. */
    private void tractor() {

        int range = after.getPullRange();
        double sx = shipCenterX();

        for (Iterator<PowerUp> it = drops.iterator(); it.hasNext(); ) {
            PowerUp p = it.next();
            p.update();
            double far = Math.hypot(sx - p.getCenterX(), shipY - p.getCenterY());
            if (range > 0 && (p.isPulled() || far <= range)) {
                p.setPulled(true);
                p.pullToward(sx, shipY, 3 + 6 * (1.0 - Math.min(1.0, far / range)));
            }
            if (far < 14) {
                it.remove();
                explosions.add(new Explosion(sx, shipY, 0.3));
            } else if (p.getCenterX() < -30) {
                it.remove();
            }
        }
    }

    // ---------------------------------------------------------------
    // DRAWING
    // ---------------------------------------------------------------

    /** Draws the range in the bay's place: left, top, width and height are the bay's on screen. */
    void draw(Graphics2D g, int left, int top, int width, int bayHeight) {

        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Shape clip = new RoundRectangle2D.Double(left, top, width, bayHeight, 16, 16);
        g2.clip(clip);

        drawBackdrop(g2, left, top, width, bayHeight);

        Graphics2D w = (Graphics2D) g2.create();
        w.translate(left, top);
        w.scale(SCALE, SCALE);
        drawWorld(w);
        w.dispose();

        drawLabels(g2, left, top, width, bayHeight);

        // It fades in over the bay
        double fade = Math.min(1.0, tick / (double) FADE_TICKS);
        if (fade < 1) {
            g2.setColor(new Color(8, 12, 30, (int) (255 * (1 - fade))));
            g2.fill(clip);
        }
        g2.dispose();
    }

    /** A dark practice range: a faint grid, stars drifting past, and scan lines like a screen's. */
    private void drawBackdrop(Graphics2D g, int left, int top, int width, int h) {

        g.setPaint(new GradientPaint(0, top, new Color(12, 20, 46), 0, top + h, new Color(6, 9, 24)));
        g.fillRect(left, top, width, h);

        g.setColor(new Color(90, 200, 255, 16));
        int step = 15;
        int shift = (tick / 2) % step;
        for (int x = left - shift; x < left + width; x += step) {
            g.drawLine(x, top, x, top + h);
        }
        for (int y = top; y < top + h; y += step) {
            g.drawLine(left, y, left + width, y);
        }

        Random stars = new Random(5);
        for (int i = 0; i < 26; i++) {
            double speed = 0.3 + stars.nextDouble() * 0.9;
            int x = left + (int) Math.floorMod((long) (stars.nextInt(width) - tick * speed), (long) width);
            int y = top + stars.nextInt(h);
            g.setColor(new Color(200, 225, 255, 60 + stars.nextInt(120)));
            g.fillRect(x, y, speed > 0.9 ? 2 : 1, 1);
        }

        g.setColor(new Color(0, 0, 0, 34));
        for (int y = top; y < top + h; y += 3) {
            g.drawLine(left, y, left + width, y);
        }
    }

    private void drawWorld(Graphics2D g) {

        double sx = shipCenterX();

        // The tractor beam's reach, and what it is pulling in
        if (subject == Upgrades.TRACTOR && after.getPullRange() > 0) {
            int r = after.getPullRange();
            g.setColor(new Color(120, 255, 200, 40));
            g.setStroke(new BasicStroke(1.6f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 1f, new float[]{6f, 6f}, tick * 0.5f));
            g.draw(new Ellipse2D.Double(sx - r, shipY - r, r * 2, r * 2));
            g.setStroke(new BasicStroke(1f));
        }
        for (PowerUp p : drops) {
            p.drawBeam(g, sx, shipY);
        }
        for (PowerUp p : drops) {
            p.draw(g);
        }

        for (Dummy d : dummies) {
            if (d.up()) {
                AlienArt.draw(g, d.type, d.x, d.y, tick, d.flash > 0, false);
            }
        }
        for (BossBullet b : incoming) {
            b.draw(g);
        }
        for (Shot s : shots) {
            s.bullet.draw(g);
        }

        if (!bolts.isEmpty()) {
            Color c = WeaponArt.boltColor(ship.getShotHue());
            for (double[] bolt : bolts) {
                WeaponArt.drawBolt(g, bolt, c);
            }
        }
        if (lanceFlash > 0) {
            WeaponArt.drawLanceBeam(g, lanceX, (int) W + 10, lanceY, 30, lanceFlash / (double) GamePanel.LANCE_FLASH);
        }

        // The boost's afterimages, then the ship
        for (double[] ghost : ghosts) {
            Graphics2D gg = (Graphics2D) g.create();
            gg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) (0.35 * (1 - ghost[1] / 10.0))));
            ship.placeAt(SHIP_LEFT, (int) Math.round(ghost[0]) - 20);
            ship.drawPlain(gg);
            gg.dispose();
        }
        if (hitFlash > 0) {
            g.setColor(new Color(255, 90, 70, 12 * hitFlash));
            g.fill(new Ellipse2D.Double(sx - 44, shipY - 30, 88, 60));
        }
        ship.placeAt(SHIP_LEFT, (int) Math.round(shipY) - 20);
        ship.draw(g);

        // Nano-repair at work: green sparkles over the hull
        if (subject == Upgrades.HULL && after.getNanoLevel() > 0 && condition < 1.0) {
            for (int k = 0; k < 5; k++) {
                double a = tick * 0.2 + k * 1.3;
                g.setColor(new Color(120, 255, 160, 200));
                g.fillRect((int) (sx + Math.cos(a) * 26), (int) (shipY + Math.sin(a * 1.3) * 12), 2, 2);
            }
        }

        if (lanceCharge > 0) {
            WeaponArt.drawLanceCharge(g, (int) noseX(), (int) Math.round(shipY),
                                      Math.min(1.0, lanceCharge / (double) GamePanel.LANCE_FULL), tick);
        }

        for (FrameEffect e : effects) {
            e.draw(g);
        }
        for (Explosion e : explosions) {
            e.draw(g);
        }
    }

    /** The words on the range, drawn at screen size: what it shows, the step's description, and each upgrade's readout. */
    private void drawLabels(Graphics2D g, int left, int top, int width, int h) {

        // Damage numbers, "CRIT!" and credits
        g.setFont(UI.bold(10f));
        for (Popup p : popups) {
            int alpha = (int) (255 * Math.min(1.0, p.life / 12.0));
            int x = left + (int) (p.x * SCALE);
            int y = top + (int) (p.y * SCALE);
            if (p.coin) {
                UI.icon(g, UI.Icon.COIN, x - 5, y - 4, 8, UI.alpha(UI.GOLD, alpha));
                x += 2;
            }
            g.setColor(new Color(0, 0, 0, alpha / 2));
            g.drawString(p.text, x + 1, y + 1);
            g.setColor(UI.alpha(p.color, alpha));
            g.drawString(p.text, x, y);
        }

        // Top left: PREVIEW and what of
        int bx = left + 8 + UI.badge(g, "PREVIEW", left + 8, top + 7, UI.CYAN);
        g.setFont(UI.bold(11f));
        g.setColor(Color.WHITE);
        g.drawString(title(), bx + 6, top + 17);

        readout(g, left + width - 8, top + 7);

        // Bottom: NEXT or NOW, and what it does (on two lines if it is long)
        String tag = nextStep ? "NEXT" : "NOW";
        int textX = captionX(g);
        List<String> lines = captionLines(g);
        int strip = lines.size() > 1 ? 30 : 19;
        g.setColor(new Color(4, 8, 20, 205));
        g.fillRect(left, top + h - strip, width, strip);
        UI.badge(g, tag, left + 8, top + h - strip + (strip - 16) / 2, nextStep ? UI.GREEN : UI.GOLD);
        g.setFont(UI.plain(10f));
        g.setColor(UI.TEXT);
        for (int i = 0; i < lines.size(); i++) {
            g.drawString(lines.get(i), textX, top + h - strip + 13 + i * 12);
        }
    }

    /** Where the caption's words start, after the NEXT or NOW badge. */
    private int captionX(Graphics2D g) {
        g.setFont(UI.bold(10f));
        return HangarBay.LEFT + 8 + UI.width(g, nextStep ? "NEXT" : "NOW") + 12 + 6;
    }

    /** The caption, wrapped to the bay's width (two lines at most). */
    private List<String> captionLines(Graphics2D g) {
        int room = HangarBay.LEFT + HangarBay.WIDTH - captionX(g) - 8;
        g.setFont(UI.plain(10f));
        List<String> lines = Screen.wrap(g, caption(), room);
        return lines.size() > 2 ? lines.subList(0, 2) : lines;
    }

    private String title() {

        if (subject == AUTOPILOT) {
            return "Autopilot";
        }
        MaxWeapon max = maxWeaponShown();
        if (subject == Upgrades.CANNONS && max != null) {
            return max.title;
        }
        String name = after.ownedName(subject).toLowerCase();
        StringBuilder out = new StringBuilder();
        for (String word : name.split(" ")) {
            out.append(out.length() > 0 ? " " : "")
               .append(word.equals("mk") ? "MK" : word.equals("ii") ? "II" : Character.toUpperCase(word.charAt(0)) + word.substring(1));
        }
        return out.toString();
    }

    private String caption() {

        if (subject == AUTOPILOT) {
            return "Flies and fires itself, dodging the shots. Hits and heavy damage knock it out";
        }
        MaxWeapon max = maxWeaponShown();
        if (subject == Upgrades.CANNONS && unlocking && max != null) {
            return "Unlocks 3 max weapons to switch between. This is " + (max.ordinal() + 1) + " of 3: " + max.tag;
        }
        if (subject == Upgrades.CANNONS && max != null) {
            return max.blurb + " (SWITCH changes it)";
        }
        return after.currentText(subject);
    }

    /** Top right: a readout for the upgrades whose numbers are worth seeing as the range plays. */
    private void readout(Graphics2D g, int right, int y) {

        switch (subject) {

            case Upgrades.AMMO: {
                boolean reloading = reloadLeft > 0;
                int bw = 64;
                int x = right - bw;
                g.setColor(new Color(0, 0, 0, 150));
                UI.pixelFill(g, x, y + 3, bw, 6, 6);
                double share = reloading ? 1.0 - reloadLeft / (double) after.getReloadTicks() : rounds / after.getAmmoMax();
                g.setColor(reloading ? UI.ORANGE : UI.CYAN);
                UI.pixelFill(g, x, y + 3, (int) (bw * share), 6, 6);
                g.setFont(UI.bold(10f));
                String text = reloading ? "Reload" : after.getAmmoMax() + " rounds";
                g.setColor(Color.WHITE);
                g.drawString(text, x - UI.width(g, text) - 5, y + 10);
                break;
            }

            case Upgrades.HULL: {
                int full = GamePanel.START_LIVES + after.getHullLevel();
                int x = right - full * 11;
                for (int i = 0; i < full; i++) {
                    boolean added = nextStep && after.getNanoLevel() == 0 && i == full - 1;
                    Color c = i < lives ? (added ? UI.GREEN : UI.RED) : new Color(80, 80, 100);
                    UI.icon(g, UI.Icon.HEART, x + i * 11 + 5, y + 6, 9, c);
                }
                if (after.getNanoLevel() > 0) {
                    // The hull's condition, left of the hearts
                    int bw = 40;
                    int bx = x - 8 - bw;
                    g.setColor(new Color(0, 0, 0, 150));
                    UI.pixelFill(g, bx, y + 4, bw, 5, 5);
                    g.setColor(UI.GREEN);
                    UI.pixelFill(g, bx, y + 4, (int) (bw * condition), 5, 5);
                    g.setFont(UI.plain(9f));
                    g.setColor(UI.TEXT);
                    g.drawString("Hull", bx - UI.width(g, "Hull") - 4, y + 10);
                }
                break;
            }

            case Upgrades.ENGINES: {
                g.setFont(UI.bold(10f));
                String text = "Speed " + after.getSpeed() + (after.getBoostLevel() > 0 ? (boostWait == 0 ? "  Boost ready" : "  Boost") : "");
                g.setColor(Color.WHITE);
                g.drawString(text, right - UI.width(g, text), y + 10);
                break;
            }

            case Upgrades.TARGETING: {
                g.setFont(UI.bold(10f));
                String text = after.getCritChance() + "% crits  x" + trim(after.getCritDamage());
                g.setColor(UI.GOLD);
                g.drawString(text, right - UI.width(g, text), y + 10);
                break;
            }

            case Upgrades.TRACTOR: {
                g.setFont(UI.bold(10f));
                String text = (after.getSalvageBonus() > 0 ? "+" + after.getSalvageBonus() + "% credits  " : "") + "Reach " + after.getPullRange();
                g.setColor(new Color(150, 255, 210));
                g.drawString(text, right - UI.width(g, text), y + 10);
                break;
            }

            case AUTOPILOT: {
                if ((tick / 20) % 2 == 0) {
                    UI.badge(g, "AUTO", right - 34, y, UI.GOLD);
                }
                break;
            }

            default:
                break;
        }
    }

    /** 2.0 as "2", 2.5 as "2.5". */
    private static String trim(double value) {
        return (value == Math.rint(value)) ? String.valueOf((int) value) : String.valueOf(value);
    }
}
