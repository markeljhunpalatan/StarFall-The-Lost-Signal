package starlightrescue;

/**
 * The AUTOPILOT, the hardest upgrade to get (see Upgrades): once it is fitted, T switches it on
 * and off in a space battle, and while it is on it flies the ship.
 *
 * Every tick it looks at the shots, aliens and rocks coming its way and works out how dangerous
 * each height the ship could move to will be. It picks the safest one that also lines the guns
 * up with the boss or the nearest alien, steers there, keeps a safe distance back, and fires
 * whenever something is lined up. A shot it can't get away from, it boosts through (if the
 * boost is ready). Any movement key the player presses takes over from it for a moment.
 *
 * It can be knocked out. A hit that costs a life jolts it offline, and it reboots by itself
 * (REBOOT_TICKS later). While a part of the ship is critical or broken, or a solar flare has
 * one offline, it stays down until that is fixed. Either way it comes back on its own if it
 * is still switched on.
 */
final class Autopilot {

    private final GamePanel game;
    private boolean steering;       // it set the controls last tick (so it can let go of them when switched off)
    private int handBack;           // ticks the player keeps the controls after pressing a movement key

    private static final int LOOK_AHEAD = 70;      // ticks ahead it predicts where shots will be
    private static final int STEP = 14;            // the heights it compares are this far apart
    private static final int REACH = 7;            // ... this many above and below the ship
    private static final double HOME_X = 150;      // where it likes to sit, left of the action

    static final int REBOOT_TICKS = 5 * GamePanel.TICKS_PER_SECOND;   // how long a hit knocks it out
    private static final double KEEP_PLAN = 0.25;  // cost per pixel of changing its mind about where it is heading
    private double plan = Double.NaN;              // the height it chose last tick
    private int reboot;             // ticks until it is back after a hit knocked it out
    private String lastFault;       // why it was down last tick (to say so when that changes)

    Autopilot(GamePanel game) {
        this.game = game;
    }

    /** True while it is flying the ship. */
    boolean active() {
        return engaged() && fault() == null;
    }

    /** True while it is fitted and switched on in a battle, flying or knocked out. */
    boolean engaged() {
        return game.autopilotOn && game.upgrades.hasAutopilot() && game.currentState == GamePanel.GameState.PLAYING;
    }

    /**
     * Why it can't fly the ship right now, or null if it can: "REBOOTING" after a hit, or the
     * name of a part that a solar flare has offline ("ENGINES OFFLINE") or that is critical
     * or broken ("ENGINES DAMAGED").
     */
    String fault() {

        if (reboot > 0) {
            return "REBOOTING";
        }
        for (int part = 0; part < ShipParts.COUNT; part++) {
            if (game.flares.offline(part)) {
                return ShipParts.NAMES[part] + " OFFLINE";
            }
        }
        for (int part = 0; part < ShipParts.COUNT; part++) {
            ShipParts.State state = game.parts.state(part);
            if (state == ShipParts.State.CRITICAL || state == ShipParts.State.BROKEN) {
                return ShipParts.NAMES[part] + " DAMAGED";
            }
        }
        return null;
    }

    /** Whole seconds left of the reboot after a hit (0 if it is not rebooting). */
    int rebootSeconds() {
        return (reboot + GamePanel.TICKS_PER_SECOND - 1) / GamePanel.TICKS_PER_SECOND;
    }

    /** The ship lost a life: the jolt knocks the autopilot out, and it reboots by itself. */
    void knockedOut() {

        if (!engaged()) {
            return;
        }
        reboot = REBOOT_TICKS;
        lastFault = "REBOOTING";
        if (steering) {
            letGo();
        }
        game.pickupText = "AUTOPILOT KNOCKED OUT: REBOOTING";
        game.pickupTimer = 90;
        game.sound.play(SoundManager.Sfx.POWER_DOWN);
    }

    /** A new battle: nothing carried over from the last one. */
    void reset() {
        reboot = 0;
        lastFault = null;
        plan = Double.NaN;
    }

    /** Says when it goes down because of damage, and when it is back. */
    private void announce(String fault) {

        if (fault == null) {
            game.pickupText = "AUTOPILOT BACK ONLINE";
            game.sound.play(SoundManager.Sfx.REBOOT);
        } else if (!fault.equals("REBOOTING")) {
            game.pickupText = "AUTOPILOT DOWN: " + fault + ", REPAIR IT TO GET IT BACK";
            game.sound.play(SoundManager.Sfx.POWER_DOWN);
        }
        game.pickupTimer = 100;
    }

    /** T: on or off (it has to be fitted in the hangar first). */
    void toggle() {

        if (!game.upgrades.hasAutopilot()) {
            game.pickupText = "NO AUTOPILOT: THE HARDEST UPGRADE IN THE HANGAR";
            game.pickupTimer = 100;
            game.sound.play(SoundManager.Sfx.EMPTY);
            return;
        }
        game.autopilotOn = !game.autopilotOn;
        game.pickupText = game.autopilotOn ? "AUTOPILOT ENGAGED" : "AUTOPILOT OFF: YOU HAVE THE CONTROLS";
        game.pickupTimer = 80;
        game.sound.play(game.autopilotOn ? SoundManager.Sfx.CHARGE : SoundManager.Sfx.CLICK);
        if (!game.autopilotOn) {
            letGo();
        }

        // Switched on while it is knocked out: it says when it will be back
        String fault = game.autopilotOn ? fault() : null;
        lastFault = fault;
        if ("REBOOTING".equals(fault)) {
            game.pickupText = "AUTOPILOT ON: REBOOTING, BACK IN " + rebootSeconds() + "s";
        } else if (fault != null) {
            game.pickupText = "AUTOPILOT ON: " + fault + ", BACK ONCE IT IS REPAIRED";
        }
    }

    /** The player pressed a movement key: they fly for a moment, then it takes over again. */
    void playerSteered() {
        if (active()) {
            if (steering) {
                letGo();
            }
            handBack = 45;
        }
    }

    void update() {

        if (reboot > 0 && game.currentState == GamePanel.GameState.PLAYING) {
            reboot--;
        }

        // Going down with damage, and coming back, are announced
        String fault = engaged() ? fault() : null;
        if (engaged() && !java.util.Objects.equals(fault, lastFault)) {
            announce(fault);
        }
        lastFault = fault;

        if (!active()) {
            if (steering) {
                letGo();
            }
            plan = Double.NaN;
            return;
        }
        if (handBack > 0) {
            handBack--;
            plan = Double.NaN;
            return;
        }
        steering = true;

        Player p = game.player;
        double px = p.getCenterX();
        double py = p.getCenterY();

        // 1. What to line up with: the boss, or the alien nearest in front
        double targetY = Double.NaN;
        if (game.boss != null && !game.boss.isEntering() && game.bossDeathTimer == 0) {
            targetY = game.boss.getBounds().getCenterY();
        } else {
            double best = Double.MAX_VALUE;
            for (Enemy e : game.enemies) {
                double dx = e.getCenterX() - px;
                if (dx < -20) {
                    continue;
                }
                double score = dx + 0.6 * Math.abs(e.getCenterY() - py);
                if (score < best) {
                    best = score;
                    targetY = e.getCenterY();
                }
            }
        }

        // 2. The safest height near the target
        int top = GamePanel.PLAY_TOP + 22;
        int bottom = GamePanel.PLAY_BOTTOM - 22;
        double bestY = py;
        double bestCost = Double.MAX_VALUE;
        double dangerHere = danger(px, py);
        for (int k = -REACH; k <= REACH; k++) {
            double y = py + k * STEP;
            if (y < top || y > bottom) {
                continue;
            }
            double cost = danger(px, y) * 1000 + Math.abs(k) * 2;
            if (!Double.isNaN(targetY)) {
                cost += Math.abs(y - targetY) * 0.5;
            }
            // It sticks with where it was heading unless somewhere is clearly better: otherwise two
            // escapes that cost about the same (say, near the edge) make it flip between them and go nowhere
            if (!Double.isNaN(plan)) {
                cost += Math.abs(y - plan) * KEEP_PLAN;
            }
            if (cost < bestCost) {
                bestCost = cost;
                bestY = y;
            }
        }

        // 3. Steer there, and keep back from the action
        plan = bestY;
        p.setMovingUp(bestY < py - 4);
        p.setMovingDown(bestY > py + 4);
        boolean crowded = false;
        for (Enemy e : game.enemies) {
            if (e.getCenterX() > px && e.getCenterX() - px < 130 && Math.abs(e.getCenterY() - py) < 46) {
                crowded = true;
            }
        }
        p.setMovingLeft(crowded || px > HOME_X + 30);
        p.setMovingRight(!crowded && px < HOME_X - 30);

        // 4. Fire when something is lined up (but never into a Carrier's mirror shield: the
        //    shots would only bounce back), and reload when the magazine runs dry
        boolean mirror = game.boss != null && game.boss.reflecting() && game.enemies.isEmpty();
        game.shooting = !mirror && !Double.isNaN(targetY) && Math.abs(targetY - py) < 70;
        if (game.ammo == 0 && game.reloadTimer == 0 && game.rapidTimer == 0 && game.laserTimer == 0) {
            game.weapons.startManualReload();
        }

        // 5. Nowhere safe to go: boost through it
        if (dangerHere > 0.9 && bestCost >= 900 && game.upgrades.getBoostLevel() > 0
                && game.boostCooldown == 0 && !p.isBoosting()) {
            game.weapons.tryBoost();
        }
    }

    /**
     * How dangerous it will be at height y (with the ship at x) over the next second or so:
     * 0 = safe. Shots count by how soon they arrive; aliens and rocks just ahead count too.
     */
    double danger(double x, double y) {

        double d = 0;

        for (BossBullet b : game.enemyBullets) {
            double bx = b.getCenterX();
            double by = b.getCenterY();
            double vx = b.getVx();
            double vy = b.getVy();
            double t;
            if (vx < -0.1) {
                t = (bx - x) / -vx;                 // when it reaches the ship's line
            } else if (vx > 0.1) {
                t = (x - bx) / vx;                  // (aimed shots from behind)
            } else {
                t = Math.abs(bx - x) < 36 ? 0 : -1; // falling or still: only if it is right here
            }
            if (t < -4 || t > LOOK_AHEAD) {
                continue;
            }
            double at = by + vy * Math.max(0, t);
            double gap = Math.abs(at - y);
            double reach = b.isMissile() ? 40 : 30;
            if (gap < reach) {
                d += 0.4 + (LOOK_AHEAD - Math.max(0, t)) / (double) LOOK_AHEAD;
            }
        }

        for (Enemy e : game.enemies) {
            double dx = e.getCenterX() - x;
            if (dx > -30 && dx < 150 && Math.abs(e.getCenterY() - y) < 40) {
                d += 0.6;
            }
        }

        for (Hazard h : game.hazards) {
            java.awt.Rectangle r = h.getBounds();
            double dx = r.getCenterX() - x;
            if (dx > -40 && dx < 180 && Math.abs(r.getCenterY() - y) < r.height / 2.0 + 26) {
                d += 0.8;
            }
        }

        return d;
    }

    /** Lets go of the controls it was holding. */
    private void letGo() {
        steering = false;
        Player p = game.player;
        p.setMovingUp(false);
        p.setMovingDown(false);
        p.setMovingLeft(false);
        p.setMovingRight(false);
        game.shooting = false;
    }
}
