package starlightrescue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/**
 * One landing on a planet (Expedition mode): a side-on stretch of the planet's surface
 * about four and a half screens long, made at random from the planet's seed.
 *
 * You land at the left and make your way right, past the planet's creatures, over its
 * hazard pools and across its ledges, picking up credits and repair kits. At the far
 * end the arena closes behind you and the planet's guardian arrives (one of six kinds,
 * see PlanetBoss). Beat it, and you find what the planet was hiding: her ship (if she
 * is here) or a clue that makes the radar more reliable. Then it is back to your ship.
 *
 * Once in an expedition the arena holds no monster, only her, waving. It is not her: get
 * close and the Mimic drops the act (see Mimic, and revealFake).
 *
 * Many worlds have dangers of their own (see Planet.Condition): meteor showers, endless
 * night, storms that push you about, low gravity, elite creatures and nests.
 *
 * The game (GamePanel) runs it through the Host: it adds the credits and score to your
 * totals and plays the sounds.
 */
final class PlanetLevel {

    /** What the level needs from the game around it. */
    interface Host {
        void addCredits(int amount, double x, double y);
        void addScore(int points);
        void play(SoundManager.Sfx sfx);
    }

    enum Phase { LANDING, EXPLORE, ARENA, AFTERMATH, DONE, DEAD }

    static final int WORLD_WIDTH = 3600;
    static final int VIEW = 800;

    /** Something to pick up: a repair kit, a crystal of credits, or the clue the monster guarded. */
    static final class Pickup {
        double x;
        double y;
        final int kind;             // 0 repair kit, 1 credits, 2 clue
        final int amount;
        Pickup(double x, double y, int kind, int amount) {
            this.x = x;
            this.y = y;
            this.kind = kind;
            this.amount = amount;
        }
    }

    final Planet planet;
    final Terrain terrain;
    final Explorer explorer;
    final Random random;
    final Host host;
    final List<Critter> critters = new ArrayList<>();
    final List<PlanetShot> shots = new ArrayList<>();
    final List<Buddy> buddies = new ArrayList<>();
    final List<Pickup> pickups = new ArrayList<>();
    private final List<double[]> particles = new ArrayList<>();     // x, y, vx, vy, life, rgb, size
    private final int blasterTotal;
    private final int[] farHills;
    private final int[] nearHills;
    private final List<int[]> stars = new ArrayList<>();
    private final boolean darkSky;

    PlanetBoss monster;
    Phase phase = Phase.LANDING;
    // The Mimic's world (planet.decoy): "she" waits at the far side of the arena until you come close
    final double fakeX;                 // where "she" stands (the middle of her)
    boolean fakeInArena;                // you are in the arena with "her", and the act is still on
    int revealTimer = -1;               // ticks since the act dropped (-1 before)
    int fakeWait;                       // ticks you have been in the arena with "her"
    static final int REVEAL_TICKS = 80;

    boolean briefing;                   // the controls card after touching down: everything waits until it is closed
    static final boolean NO_BRIEFING = Boolean.getBoolean("starfall.nobriefing");     // tests can skip the card
    int briefingTicks;
    double wind;                                // pushes the pilot along (storms, and the Storm Ray's wings)
    private double gust;
    private int gustTimer;
    private int meteorTimer = 260;
    private int flashTimer;                     // a storm's lightning lights up the sky
    int camX = 0;
    int tick = 0;
    int kills = 0;
    int creditsFound = 0;
    boolean clueFound = false;
    boolean monsterSlain = false;
    boolean rescued = false;
    String banner;
    String bannerSub;
    int bannerTimer;
    private int shake;
    private int phaseTimer;
    boolean cinematic;                          // the ending plays here: only the scenery, the wreck and the pilot
    private final Rectangle pod;                // her crashed ship, at the far end of the arena

    PlanetLevel(Planet planet, Blaster blaster, Color suit, boolean drone, boolean bot, Host host) {

        this.planet = planet;
        this.host = host;
        this.random = new Random(planet.seed ^ 0x5DEECE66DL);
        this.terrain = new Terrain(random, planet.biome, WORLD_WIDTH);
        this.blasterTotal = blaster.total();
        this.explorer = new Explorer(90, -60, blaster, suit);
        explorer.controllable = false;

        if (drone) {
            buddies.add(new Buddy(Buddy.Kind.DRONE, 50, 300));
        }
        if (bot) {
            Buddy b = new Buddy(Buddy.Kind.BOT, 40, terrain.topAt(40) - 36);
            buddies.add(b);
        }

        if (planet.has(Planet.Condition.LOW_GRAVITY)) {
            terrain.gravity = GroundUnit.GRAVITY * 0.62;
            terrain.maxFall = GroundUnit.MAX_FALL * 0.7;
        }

        // Creatures along the way: more, and tougher, on more dangerous planets
        boolean elites = planet.has(Planet.Condition.ELITES);
        int x = 560;
        while (x < terrain.arenaX - 140) {
            Critter.Kind kind = planet.roster.get(random.nextInt(planet.roster.size()));
            int group = (kind == Critter.Kind.SWARMER) ? 3 : 1;
            boolean elite = elites && random.nextInt(100) < 32;
            for (int k = 0; k < group; k++) {
                Critter c = spawnCritter(kind, terrain.safeX(x + k * 24));
                if (elite) {
                    c.makeElite();
                }
            }
            x += Math.max(130, 300 - planet.danger * 30) + random.nextInt(140);
        }

        // Nests that hatch swarmers while you are near
        if (planet.has(Planet.Condition.NESTS)) {
            int nests = 2 + planet.danger / 3;
            for (int k = 0; k < nests; k++) {
                int span = (terrain.arenaX - 300) - 900;
                spawnCritter(Critter.Kind.NEST, terrain.safeX(900 + span * (k + 0.5) / nests + random.nextInt(120) - 60));
            }
        }

        // Credits and repair kits on the ledges, and a few on the ground
        for (Rectangle p : terrain.platforms) {
            if (random.nextInt(10) < 7) {
                boolean kit = random.nextInt(4) == 0;
                pickups.add(new Pickup(p.x + p.width / 2.0, p.y - 14, kit ? 0 : 1, kit ? 30 : 15 + random.nextInt(20)));
            }
        }
        for (int k = 0; k < 4; k++) {
            double px = terrain.safeX(500 + random.nextInt(terrain.arenaX - 700));
            pickups.add(new Pickup(px, terrain.topAt(px) - 14, 1, 10 + random.nextInt(10)));
        }

        // Her ship, if she is here, lies wrecked at the far side of the arena
        pod = new Rectangle(terrain.arenaX + Terrain.ARENA_WIDTH - 170, Terrain.ARENA_FLOOR - 54, 120, 54);
        fakeX = terrain.arenaX + Terrain.ARENA_WIDTH - 150;

        // The scenery: two layers of hills, and stars if the sky is dark
        farHills = hills(0.010, 120, 300);
        nearHills = hills(0.018, 90, 360);
        Color sky = planet.skyTop();
        darkSky = (sky.getRed() + sky.getGreen() + sky.getBlue()) < 160;
        for (int i = 0; i < 70; i++) {
            stars.add(new int[]{random.nextInt(VIEW), random.nextInt(260), random.nextInt(3)});
        }

        banner = planet.name.toUpperCase();
        bannerSub = planet.biome.title + "  ·  " + "danger " + planet.danger + " of 5";
        for (Planet.Condition c : planet.conditions) {
            bannerSub += "  ·  " + c.title;
        }
        bannerTimer = 220;
    }

    /** One layer of hills: a height for every 8 pixels across, from smooth noise. */
    private int[] hills(double freq, int amplitude, int base) {
        int[] heights = new int[VIEW / 8 * 4 + 8];
        double a = random.nextDouble() * 100;
        double b = random.nextDouble() * 100;
        for (int i = 0; i < heights.length; i++) {
            double v = Math.sin(i * 8 * freq + a) * 0.6 + Math.sin(i * 8 * freq * 2.3 + b) * 0.3
                     + Math.sin(i * 8 * freq * 5.1 + a * 2) * 0.1;
            heights[i] = base - (int) Math.round((v * 0.5 + 0.5) * amplitude) / 4 * 4;
        }
        return heights;
    }

    Critter spawnCritter(Critter.Kind kind, double x) {
        Critter c = new Critter(kind, planet, x, random.nextLong());
        if (!kind.flies()) {
            c.x = terrain.safeSpot(c.x, c.w);         // all of it on solid ground: never half in a pool or in a wall
        }
        c.settle(terrain);
        critters.add(c);
        return c;
    }

    /** A pool of acid on the ground at x. */
    void puddle(double x, Color c, int damage) {
        if (terrain.poolAt(x)) {
            return;
        }
        shots.add(new PlanetShot(PlanetShot.Kind.PUDDLE, false, x, terrain.topAt(x), 0, 0, damage, c));
    }

    /** A sticky web on the ground at x (a Weaver's): it slows you down while you stand in it. */
    void web(double x, Color c) {
        if (terrain.poolAt(x)) {
            return;
        }
        shots.add(new PlanetShot(PlanetShot.Kind.WEB, false, x, terrain.topAt(x), 0, 0, 0, c));
        puff(x, terrain.topAt(x) - 4, c, 6);
    }

    /** A gust of wind pushing the pilot (positive = to the right) for a few ticks. */
    void gust(double strength, int ticks) {
        gust = strength;
        gustTimer = Math.max(gustTimer, ticks);
    }

    /** A big message across the screen. */
    void announce(String title, String sub, int ticks) {
        banner = title;
        bannerSub = sub;
        bannerTimer = ticks;
    }

    void sound(SoundManager.Sfx sfx) {
        host.play(sfx);
    }

    void shake(int ticks) {
        shake = Math.max(shake, ticks);
    }

    /** A small burst of particles (jet puffs, dust, sparks). */
    void puff(double x, double y, Color c, int count) {
        for (int i = 0; i < count; i++) {
            particles.add(new double[]{x, y, (random.nextDouble() - 0.5) * 2.4, -random.nextDouble() * 1.8,
                                       18 + random.nextInt(14), c.getRGB(), 2 + random.nextInt(2) * 2});
        }
    }

    void dust(double x, double y, int count) {
        puff(x, y, planet.surface(), count);
    }

    void burst(double x, double y, Color c, int count) {
        for (int i = 0; i < count; i++) {
            double a = random.nextDouble() * Math.PI * 2;
            double s = 1 + random.nextDouble() * 3.2;
            particles.add(new double[]{x, y, Math.cos(a) * s, Math.sin(a) * s - 1, 20 + random.nextInt(20), c.getRGB(),
                                       2 + random.nextInt(3) * 2});
        }
    }

    /** The nearest creature (or the monster) within range of a point, or null. */
    GroundUnit nearestEnemy(double x, double y, double range) {
        GroundUnit best = null;
        double bestD = range;
        for (Critter c : critters) {
            double d = Math.hypot(c.centerX() - x, c.centerY() - y);
            if (d < bestD) {
                bestD = d;
                best = c;
            }
        }
        if (monster != null && monster.alive() && monster.vulnerable()) {
            double d = Math.hypot(monster.aimX() - x, monster.aimY() - y);
            if (d < bestD + 60) {
                best = monster;
            }
        }
        return best;
    }

    // ===============================================================
    // EVERY TICK
    // ===============================================================

    /** Closes the controls card (after a moment, so a key still held from the landing does not skip it). */
    boolean closeBriefing() {
        if (!briefing || briefingTicks < 15) {
            return false;
        }
        briefing = false;
        explorer.fire = false;
        return true;
    }

    void update() {

        // The controls card is up: the planet waits for you to read it
        if (briefing) {
            briefingTicks++;
            return;
        }

        tick++;
        if (bannerTimer > 0) {
            bannerTimer--;
        }
        if (shake > 0) {
            shake--;
        }

        if (phase == Phase.DONE || phase == Phase.DEAD) {
            updateParticles();
            return;
        }

        // Landing: you drop in with the suit's jets firing
        if (phase == Phase.LANDING) {
            if (tick % 2 == 0) {
                puff(explorer.centerX(), explorer.y + explorer.h, new Color(255, 200, 110), 1);
            }
            if (explorer.onGround) {
                phase = Phase.EXPLORE;
                explorer.controllable = true;
                dust(explorer.centerX(), explorer.y + explorer.h, 10);
                briefing = !NO_BRIEFING;            // before anything moves: how to get about on foot
                briefingTicks = 0;
                bannerTimer = 0;                    // (the card names the planet, so its banner does not come back after it)
            }
        }

        explorer.update(this);

        // The camera follows you, and stops at the arena
        if (phase == Phase.ARENA || phase == Phase.AFTERMATH) {
            camX += (terrain.arenaX - camX) / 6;
            if (Math.abs(terrain.arenaX - camX) < 6) {
                camX = terrain.arenaX;
            }
        } else {
            int target = (int) Math.round(explorer.centerX()) - 320;
            target = Math.max(0, Math.min(terrain.arenaX, target));
            camX += (target - camX) / 5;
        }

        if (phase == Phase.EXPLORE && explorer.x > terrain.arenaX + 70) {
            enterArena();
        }
        if (fakeInArena || revealTimer >= 0) {
            revealFake();
        }

        // The wind: a storm's, and the Storm Ray's wings
        wind = 0;
        if (planet.has(Planet.Condition.STORM)) {
            wind = Math.sin(tick * 0.011) * 1.25 + Math.sin(tick * 0.037) * 0.35;
        }
        if (gustTimer > 0) {
            gustTimer--;
            wind += gust;
        }

        // Creatures near the screen move; the rest wait (nests and eggs can hatch more as they go)
        for (int i = 0; i < critters.size(); i++) {
            Critter c = critters.get(i);
            if (c.centerX() > camX - 300 && c.centerX() < camX + VIEW + 300) {
                c.update(this);
            }
        }
        for (Buddy b : buddies) {
            b.update(this);
        }
        if (monster != null && monster.alive()) {
            monster.update(this);
        }

        List<PlanetShot> landed = new ArrayList<>();
        for (PlanetShot s : shots) {
            if (s.kind == PlanetShot.Kind.LIGHTNING && s.delay == 1) {
                sound(SoundManager.Sfx.LASER);          // the bolt strikes
                shake(6);
                flashTimer = 3;
            }
            s.update(terrain);
            if (s.dead && (s.leavesPuddle || s.leavesWeb)) {
                landed.add(s);
            }
        }
        for (PlanetShot s : landed) {
            if (s.leavesWeb) {
                web(s.x, s.color);
            } else {
                puddle(s.x, s.color, Math.max(6, s.damage * 2 / 3));
            }
        }

        hitThings();
        touchThings();
        collectPickups();
        meteors();
        weather();
        updateParticles();

        // The monster is beaten
        if (monster != null && !monster.alive() && !monsterSlain) {
            monsterSlain = true;
            phase = Phase.AFTERMATH;
            phaseTimer = 0;
            burst(monster.centerX(), monster.centerY(), planet.creature(), 60);
            burst(monster.centerX(), monster.centerY(), Color.WHITE, 30);
            shake(40);
            sound(SoundManager.Sfx.BIG_EXPLODE);
            host.addScore(500 * planet.danger);
            shots.removeIf(s -> !s.friendly);
            critters.clear();
            if (planet.herShip) {
                banner = "HER SHIP!";
                bannerSub = "It's right there - go to her";
            } else if (planet.decoy) {
                pickups.add(new Pickup(monster.centerX(), Terrain.ARENA_FLOOR - 40, 2, 1));
                banner = "IT WASN'T HER";
                bannerSub = "Her real signal is still out there";
            } else {
                pickups.add(new Pickup(monster.centerX(), Terrain.ARENA_FLOOR - 40, 2, 1));
                banner = "MONSTER DEFEATED";
                bannerSub = "It dropped something glowing";
            }
            bannerTimer = 200;
        }

        if (phase == Phase.AFTERMATH) {
            phaseTimer++;
            if (planet.herShip && explorer.bounds().intersects(pod)) {
                rescued = true;
                phase = Phase.DONE;
            } else if (!planet.herShip && clueFound && phaseTimer > 30) {
                phase = Phase.DONE;
            }
        }

        if (!explorer.alive()) {
            phase = Phase.DEAD;
            burst(explorer.centerX(), explorer.centerY(), Color.WHITE, 30);
            sound(SoundManager.Sfx.BIG_EXPLODE);
        }
    }

    /**
     * A spare suit: the pilot drops back in near where they fell (inside the arena if
     * the fight is on), with full health. The fight carries on where it was.
     */
    void revive(int sparesLeft) {

        double x = terrain.safeX(Math.max(terrain.leftLimit + 30, explorer.x - 80));
        explorer.revive(x, -60);
        phase = monsterSlain ? Phase.AFTERMATH : (monster != null || fakeInArena || revealTimer >= 0 ? Phase.ARENA : Phase.EXPLORE);
        shots.removeIf(s -> !s.friendly);
        banner = "SPARE SUIT";
        bannerSub = sparesLeft == 0 ? "This is your last one" : sparesLeft + (sparesLeft == 1 ? " spare suit left" : " spare suits left");
        bannerTimer = 150;
    }

    private void enterArena() {

        phase = Phase.ARENA;
        terrain.leftLimit = terrain.arenaX + 4;
        critters.removeIf(c -> c.centerX() < terrain.arenaX);

        // The Mimic's world: no monster comes - only "her", waving
        if (planet.decoy) {
            critters.clear();
            fakeInArena = true;
            fakeWait = 0;
            banner = "IT'S HER!";
            bannerSub = "She's waving to you - go to her";
            bannerTimer = 170;
            sound(SoundManager.Sfx.UPGRADE);
            return;
        }

        monster = PlanetBoss.create(planet, terrain.arenaX + 470, blasterTotal);
        banner = planet.monsterName.toUpperCase();
        bannerSub = planet.monsterType.about;
        bannerTimer = 200;
        sound(SoundManager.Sfx.WARNING);
    }

    /**
     * The Mimic's world: "she" waves from the far side of the arena. Come close (or wait too
     * long) and she freezes, flickers, and tears apart into the Mimic, and the fight is on.
     */
    private void revealFake() {

        if (revealTimer < 0) {
            fakeWait++;
            boolean close = explorer.centerX() > fakeX - 170;
            if (!close && fakeWait < 7 * 60) {
                return;
            }
            revealTimer = 0;
            fakeInArena = false;
            sound(SoundManager.Sfx.TELEPORT);
            shake(8);
        }

        revealTimer++;
        if (revealTimer % 12 == 0 && revealTimer < REVEAL_TICKS) {
            puff(fakeX + random.nextInt(30) - 15, Terrain.ARENA_FLOOR - 20 - random.nextInt(30), new Color(60, 30, 96), 4);
        }
        if (revealTimer == 34) {
            banner = "IT'S NOT HER!";
            bannerSub = "A shapeshifter, wearing her face!";
            bannerTimer = 190;
            sound(SoundManager.Sfx.WARNING);
            shake(30);
        }
        if (revealTimer == REVEAL_TICKS) {
            monster = PlanetBoss.create(planet, fakeX - 17, blasterTotal);
            burst(fakeX, Terrain.ARENA_FLOOR - 40, new Color(60, 30, 96), 30);
            burst(fakeX, Terrain.ARENA_FLOOR - 40, new Color(170, 255, 190), 14);
            sound(SoundManager.Sfx.BIG_EXPLODE);
            shake(20);
            revealTimer = -2;                   // done (and never again)
        }
    }

    /** "Her" at the far side of the arena on the Mimic's world: waving, then glitching apart. */
    private void drawFake(Graphics2D g) {

        if (monster != null || monsterSlain || revealTimer == -2) {
            return;
        }
        int sx = (int) Math.round(fakeX) - camX;
        if (sx < -60 || sx > VIEW + 60) {
            return;
        }
        int frame;
        boolean glitching = false;
        if (revealTimer < 0) {
            frame = (tick / 10) % 2 == 0 ? 3 : 4;           // waving
        } else {
            frame = 0;                                     // she freezes...
            glitching = revealTimer > 12 && (revealTimer / 3) % 3 != 0;
        }
        BufferedImage img = herFrames()[frame];
        int scale = (revealTimer > 50) ? 3 : HER_SCALE;    // ...and grows into it
        Mimic.drawFigure(g, img, scale, sx, Terrain.ARENA_FLOOR, false, 1f, glitching, tick);
        if (revealTimer < 0 && (tick / 15) % 2 == 0 && phase == Phase.ARENA) {
            UI.icon(g, UI.Icon.HEART, sx, Terrain.ARENA_FLOOR - img.getHeight() * HER_SCALE - 14, 16, UI.RED);
        }
    }

    /** Shots meet what they hit: your bolts the creatures and the monster, theirs you and your allies. */
    private void hitThings() {

        for (PlanetShot s : shots) {
            if (s.dead || s.delay > 0) {
                continue;
            }
            Rectangle sb = s.bounds();

            if (s.friendly) {
                for (Critter c : critters) {
                    if (c.alive() && sb.intersects(c.bounds()) && s.firstHitOn(c)) {
                        if (c.deflects(s)) {
                            // It bounces off a Scuttler's raised claws
                            s.dead = true;
                            c.deflected();
                            puff(s.x, s.y, Color.WHITE, 5);
                            if (tick % 3 == 0) {
                                sound(SoundManager.Sfx.BOSS_HIT);
                            }
                            break;
                        }
                        c.hurt(s.damage);
                        puff(s.x, s.y, s.color, 3);
                        if (s.pierceLeft-- <= 0) {
                            s.dead = true;
                            break;
                        }
                    }
                }
                if (!s.dead && monster != null && monster.alive() && monster.hitBy(sb) && s.firstHitOn(monster)) {
                    monster.takeHit(s.damage);
                    puff(s.x, s.y, s.color, 4);
                    if (s.pierceLeft-- <= 0) {
                        s.dead = true;
                    }
                    if (tick % 4 == 0) {
                        sound(SoundManager.Sfx.BOSS_HIT);
                    }
                }
            } else {
                if (s.kind == PlanetShot.Kind.WEB) {
                    // A web on the ground does no harm, but you stick in it
                    if (sb.intersects(explorer.bounds()) && explorer.onGround) {
                        explorer.entangle(24);
                    }
                    continue;
                }
                if (s.leavesWeb && sb.intersects(explorer.bounds()) && !explorer.dashing()) {
                    explorer.entangle(110);              // a glob of web sticks to you
                    puff(s.x, s.y, s.color, 8);
                }
                if (sb.intersects(explorer.bounds()) && explorer.canBeHurt()) {
                    explorer.hurt(s.damage, s.x);
                    sound(SoundManager.Sfx.HIT);
                    shake(8);
                    if (!s.lingers()) {
                        s.dead = true;
                    }
                }
                for (Buddy b : buddies) {
                    if (!s.dead && sb.intersects(b.bounds()) && s.firstHitOn(b)) {
                        b.hurt(s.damage / 2);
                        s.dead = !s.lingers();
                    }
                }
            }

            if (s.dead && (s.kind == PlanetShot.Kind.GLOB || s.kind == PlanetShot.Kind.ROCK || s.kind == PlanetShot.Kind.NEEDLE)) {
                puff(s.x, s.y, s.color, 8);
            }
        }
        shots.removeIf(s -> s.dead);

        // Creatures that have been shot down (or hatched, or faded away)
        List<Critter> split = new ArrayList<>();
        Iterator<Critter> it = critters.iterator();
        while (it.hasNext()) {
            Critter c = it.next();
            if (c.expired) {
                it.remove();
            } else if (!c.alive()) {
                it.remove();
                kills++;
                burst(c.centerX(), c.centerY(), c.kind == Critter.Kind.DECOY ? new Color(40, 20, 70) : planet.creature(),
                      c.elite ? 30 : 16);
                sound(SoundManager.Sfx.EXPLODE);
                if (c.kind == Critter.Kind.SPLITTER) {
                    split.add(c);                       // it breaks into two halves
                }
                boolean big = c.kind == Critter.Kind.BRUTE || c.kind == Critter.Kind.NEST;
                host.addScore((big ? 60 : 20) * (c.elite ? 3 : 1));
                if (c.elite) {
                    // Elites always drop something good
                    pickups.add(new Pickup(c.centerX(), c.y + c.h - 14, 1, 20 + random.nextInt(16)));
                    if (random.nextInt(3) == 0) {
                        pickups.add(new Pickup(c.centerX() + 14, c.y + c.h - 14, 0, 25));
                    }
                } else if (c.kind != Critter.Kind.EGG && c.kind != Critter.Kind.DECOY
                           && random.nextInt(100) < (big ? 70 : 28)) {
                    boolean kit = random.nextInt(5) == 0;
                    pickups.add(new Pickup(c.centerX(), c.y + c.h - 14, kit ? 0 : 1, kit ? 20 : 6 + random.nextInt(10)));
                }
            }
        }
        for (Critter c : split) {
            for (int side = -1; side <= 1; side += 2) {
                Critter half = spawnCritter(Critter.Kind.SPLITLING, c.centerX() + side * 10);
                half.fling(c.y + c.h, side * 2.8, -6.5);
                if (c.elite) {
                    half.makeElite();
                }
            }
            burst(c.centerX(), c.centerY(), planet.hazard(), 10);
        }
        buddies.removeIf(b -> {
            if (!b.alive()) {
                burst(b.centerX(), b.centerY(), new Color(120, 220, 255), 14);
                sound(SoundManager.Sfx.EXPLODE);
                return true;
            }
            return false;
        });
    }

    /** Running into creatures, the monster, or a hazard pool hurts. */
    private void touchThings() {

        Rectangle me = explorer.bounds();
        for (Critter c : critters) {
            if (c.touchDamage > 0 && me.intersects(c.bounds()) && explorer.canBeHurt()) {
                explorer.hurt(c.touchDamage, c.centerX());
                sound(SoundManager.Sfx.HIT);
                shake(6);
            }
            for (Buddy b : buddies) {
                if (c.touchDamage > 0 && b.kind == Buddy.Kind.BOT && b.bounds().intersects(c.bounds()) && tick % 20 == 0) {
                    b.hurt(c.touchDamage / 2);
                }
            }
        }
        if (monster != null && monster.alive() && monster.touches(me) && explorer.canBeHurt()) {
            explorer.hurt(monster.touchDamage, monster.centerX());
            sound(SoundManager.Sfx.HIT);
            shake(12);
        }
        if (terrain.inPool(me)) {
            if (explorer.canBeHurt()) {
                explorer.hurt(14, explorer.centerX());
                sound(SoundManager.Sfx.HIT);
            }
            explorer.vy = -10;                      // the hazard throws you back out
            puff(explorer.centerX(), explorer.y + explorer.h, planet.hazard(), 8);
        }
    }

    private void collectPickups() {

        Rectangle me = explorer.bounds();
        me.grow(6, 6);
        Iterator<Pickup> it = pickups.iterator();
        while (it.hasNext()) {
            Pickup p = it.next();
            if (p.kind == 2) {
                // The clue drifts to you, so it can never be left out of reach
                p.x += (explorer.centerX() - p.x) * 0.03;
                p.y += (explorer.centerY() - p.y) * 0.03;
            }
            if (me.contains(p.x, p.y)) {
                it.remove();
                if (p.kind == 0) {
                    explorer.heal(p.amount);
                    sound(SoundManager.Sfx.PICKUP);
                    puff(p.x, p.y, UI.GREEN, 8);
                } else if (p.kind == 1) {
                    creditsFound += p.amount;
                    host.addCredits(p.amount, p.x - camX, p.y);
                    puff(p.x, p.y, UI.GOLD, 6);
                } else {
                    clueFound = true;
                    sound(SoundManager.Sfx.UPGRADE);
                    burst(p.x, p.y, new Color(120, 240, 255), 24);
                    banner = "CLUE FOUND";
                    bannerSub = "Her signal will be easier to read";
                    bannerTimer = 160;
                }
            }
        }
    }

    /** Meteor showers: every few seconds rocks fall near you (their shadows show where). */
    private void meteors() {

        if (!planet.has(Planet.Condition.METEORS) || (phase != Phase.EXPLORE && phase != Phase.ARENA)) {
            return;
        }
        if (--meteorTimer > 0) {
            return;
        }
        meteorTimer = 150 + random.nextInt(80) - planet.danger * 6;
        int count = 2 + random.nextInt(2);
        Color rock = UI.mix(planet.hazard(), planet.farHills(), 0.5);
        for (int k = 0; k < count; k++) {
            double rx = explorer.centerX() + explorer.vx * 30 + (k == 0 ? 0 : (random.nextInt(260) - 130));
            rx = Math.max(terrain.leftLimit + 20, Math.min(terrain.width - 20, rx));
            PlanetShot r = new PlanetShot(PlanetShot.Kind.ROCK, false, rx, -30, 0, 2, 12 + planet.danger * 2, rock);
            r.delay = 46 + k * 10;
            r.groundShadowY = terrain.topAt(rx);
            shots.add(r);
        }
        sound(SoundManager.Sfx.CHARGE);
    }

    /** Each biome's weather: embers, snow, spores, dust or sparkles drifting by (and rain in a storm). */
    private void weather() {

        if (flashTimer > 0) {
            flashTimer--;
        }
        if (planet.has(Planet.Condition.STORM)) {
            if (particles.size() < 320) {
                for (int k = 0; k < 2; k++) {
                    particles.add(new double[]{camX + random.nextInt(VIEW + 200) - 100, -4, wind * 2.2 - 0.6, 8 + random.nextDouble() * 2,
                                               80, 0xFFB4C8E6, -1});          // size -1: a streak of rain
                }
            }
            if (random.nextInt(420) == 0) {
                flashTimer = 4;
                sound(SoundManager.Sfx.EXPLODE);
            }
        }

        if (tick % 3 != 0 || particles.size() > 260) {
            return;
        }
        double wx = camX + random.nextInt(VIEW);
        switch (planet.biome) {
            case EMBER:
                particles.add(new double[]{wx, 600, (random.nextDouble() - 0.5) * 0.6, -1.2 - random.nextDouble(), 200,
                                           planet.hazard().getRGB(), 2});
                break;
            case FROST:
                particles.add(new double[]{wx, -4, -0.4 + random.nextDouble() * 0.3, 0.8 + random.nextDouble() * 0.6, 400,
                                           0xFFF4FAFF, 2});
                break;
            case DUNE:
                particles.add(new double[]{camX + VIEW, 300 + random.nextInt(260), -2.5 - random.nextDouble() * 2, 0.1, 220,
                                           planet.surface().getRGB(), 2});
                break;
            default:
                if (tick % 9 == 0) {
                    particles.add(new double[]{wx, 200 + random.nextInt(320), (random.nextDouble() - 0.5) * 0.4,
                                               -0.2 - random.nextDouble() * 0.3, 160, planet.hazard().getRGB(), 2});
                }
                break;
        }
    }

    /** One tick while the ending plays: time passes, smoke and dust drift. */
    void idle() {
        tick++;
        if (shake > 0) {
            shake--;
        }
        updateParticles();
    }

    /** Where her wreck starts (world pixels). */
    double podX() {
        return pod.x;
    }

    private void updateParticles() {
        Iterator<double[]> it = particles.iterator();
        while (it.hasNext()) {
            double[] p = it.next();
            p[0] += p[2];
            p[1] += p[3];
            p[4]--;
            if (p[4] <= 0 || p[1] > 620 || p[1] < -20) {
                it.remove();
            }
        }
    }

    /** How far along the level you are (0 at the start, 1 at the arena). */
    double progress() {
        return Math.max(0, Math.min(1, explorer.x / (double) terrain.arenaX));
    }

    // ===============================================================
    // DRAWING
    // ===============================================================

    void draw(Graphics2D g0) {

        Graphics2D g = (Graphics2D) g0.create();
        if (shake > 0) {
            g.translate((random.nextInt(5) - 2) * Math.min(3, shake / 6 + 1), (random.nextInt(5) - 2) * Math.min(3, shake / 6 + 1));
        }

        drawSky(g);
        drawHills(g, farHills, planet.farHills(), 0.15);
        drawHills(g, nearHills, planet.nearHills(), 0.35);
        drawGround(g);
        drawDecor(g);
        if (planet.herShip) {
            drawPod(g);
        }
        if (planet.decoy && !cinematic) {
            drawFake(g);
        }
        if (!cinematic) {
            drawPickups(g);
            for (Critter c : critters) {
                if (c.centerX() > camX - 80 && c.centerX() < camX + VIEW + 80) {
                    c.draw(g, camX, tick);
                }
            }
            if (monster != null && monster.alive()) {
                drawAimLine(g);
                monster.draw(g, camX, tick);
            }
            for (Buddy b : buddies) {
                b.draw(g, camX, tick);
            }
        }
        if (phase != Phase.DEAD) {
            explorer.draw(g, camX, tick);
        }
        if (!cinematic) {
            for (PlanetShot s : shots) {
                s.draw(g, camX, tick);
            }
        }
        for (double[] p : particles) {
            int size = (int) p[6];
            int alpha = (int) Math.min(255, p[4] * 12);
            if (size < 0) {
                // Rain: a slanting streak, along the way it falls
                g.setColor(new Color(((int) p[5] & 0xFFFFFF) | (110 << 24), true));
                int px = (int) p[0] - camX;
                int py = (int) p[1];
                for (int k = 0; k < 3; k++) {
                    g.fillRect(px - (int) Math.round(p[2] * k * 0.8), py - k * 4, 2, 4);
                }
                continue;
            }
            g.setColor(new Color(((int) p[5] & 0xFFFFFF) | (Math.max(0, alpha) << 24), true));
            g.fillRect((int) p[0] - camX, (int) p[1], size, size);
        }

        if (planet.has(Planet.Condition.NIGHT)) {
            drawNight(g);
        }
        if (flashTimer > 0) {
            g.setColor(new Color(230, 240, 255, 40 + flashTimer * 20));
            g.fillRect(-10, -10, VIEW + 20, 620);
        }

        g.dispose();
    }

    // Endless night: darkness everywhere but a circle of light round the pilot. The mask is
    // painted once at half size (with a hole in the middle) and drawn twice as big, in steps.
    private static BufferedImage nightMask;

    private static BufferedImage nightMask() {
        if (nightMask == null) {
            BufferedImage m = new BufferedImage(VIEW, 600, BufferedImage.TYPE_INT_ARGB);
            int cx = VIEW / 2;
            int cy = 300;
            for (int y = 0; y < 600; y++) {
                for (int x = 0; x < VIEW; x++) {
                    double d = Math.hypot(x - cx, (y - cy) * 1.1);
                    int alpha;
                    if (d < 62) {
                        alpha = 0;
                    } else if (d < 74) {
                        alpha = 70;
                    } else if (d < 86) {
                        alpha = 130;
                    } else if (d < 100) {
                        alpha = 170;
                    } else {
                        alpha = 208;
                    }
                    m.setRGB(x, y, (alpha << 24) | 0x04060E);
                }
            }
            nightMask = m;
        }
        return nightMask;
    }

    private void drawNight(Graphics2D g) {
        int ex = (int) Math.round(explorer.centerX()) - camX;
        int ey = (int) Math.round(explorer.centerY());
        Graphics2D d = (Graphics2D) g.create();
        d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        if (monster != null && monster.alive()) {
            // The guardian's arena is lit a little, so you can see what you are fighting
            d.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER, 0.8f));
        }
        d.drawImage(nightMask(), ex - VIEW, ey - 600, VIEW * 2, 1200, null);
        d.dispose();
    }

    private void drawSky(Graphics2D g) {
        g.setPaint(UI.bands(0, 470, planet.skyTop(), planet.skyBottom(), 7));
        g.fillRect(0, 0, VIEW, 600);
        if (darkSky) {
            for (int[] s : stars) {
                int x = Math.floorMod(s[0] - camX / 20, VIEW);
                g.setColor(new Color(255, 255, 255, 120 + s[2] * 40));
                g.fillRect(x, s[1], 2, 2);
            }
        }
        // A neighbouring world hangs in the sky
        int px = 620 - camX / 40;
        planet.drawPortrait(g, px, 110, 46, tick);
    }

    private void drawHills(Graphics2D g, int[] heights, Color c, double parallax) {
        g.setColor(c);
        int offset = (int) Math.round(camX * parallax);
        for (int sx = 0; sx < VIEW; sx += 8) {
            int i = Math.floorMod((sx + offset) / 8, heights.length);
            g.fillRect(sx, heights[i], 8, 600 - heights[i]);
        }
    }

    private void drawGround(Graphics2D g) {

        Color ground = planet.ground();
        Color surface = planet.surface();
        Color edge = UI.mix(ground, Color.BLACK, 0.35);
        Color speck = UI.mix(ground, Color.BLACK, 0.2);
        Color hazard = planet.hazard();
        int first = Math.max(0, camX / Terrain.TILE - 1);
        int last = Math.min(terrain.columns - 1, (camX + VIEW) / Terrain.TILE + 1);

        for (int c = first; c <= last; c++) {
            int x = c * Terrain.TILE - camX;
            int top = terrain.topAt(c * Terrain.TILE);
            g.setColor(ground);
            g.fillRect(x, top, Terrain.TILE, 600 - top);
            // Specks in the rock
            int bits = c * 2654435761L > 0 ? (int) ((c * 2654435761L) >>> 8) : c * 97;
            g.setColor(speck);
            g.fillRect(x + (bits & 7) + 2, top + 18 + ((bits >> 3) & 15), 4, 4);
            g.fillRect(x + ((bits >> 7) & 7) + 2, top + 44 + ((bits >> 10) & 15), 4, 4);

            if (terrain.poolAt(c * Terrain.TILE)) {
                int surfaceY = terrain.liquidAt(c * Terrain.TILE);
                g.setColor(UI.mix(hazard, Color.BLACK, 0.25));
                g.fillRect(x, surfaceY, Terrain.TILE, top - surfaceY + 6);
                int wave = (int) (Math.sin(tick * 0.12 + c * 0.9) * 2);
                g.setColor(hazard);
                g.fillRect(x, surfaceY + wave, Terrain.TILE, 6);
                g.setColor(UI.mix(hazard, Color.WHITE, 0.5));
                if ((tick / 6 + c) % 5 == 0) {
                    g.fillRect(x + 4, surfaceY + wave, 6, 2);
                }
            } else {
                g.setColor(surface);
                g.fillRect(x, top, Terrain.TILE, 6);
                g.setColor(UI.mix(surface, Color.WHITE, 0.3));
                g.fillRect(x, top, Terrain.TILE, 2);
            }

            // A darker edge where the ground steps up or down
            int prev = terrain.topAt((c - 1) * Terrain.TILE);
            if (c > 0 && prev != top) {
                g.setColor(edge);
                int from = Math.min(prev, top);
                int to = Math.max(prev, top);
                g.fillRect(x - (prev < top ? 0 : 2), from + 6, 2, to - from);
            }
        }

        for (Rectangle p : terrain.platforms) {
            int x = p.x - camX;
            if (x > VIEW || x + p.width < 0) {
                continue;
            }
            g.setColor(edge);
            g.fillRect(x, p.y + 2, p.width, p.height + 2);
            g.setColor(ground);
            g.fillRect(x + 2, p.y + 4, p.width - 4, p.height - 4);
            g.setColor(surface);
            g.fillRect(x, p.y, p.width, 4);
            g.setColor(UI.mix(surface, Color.WHITE, 0.3));
            g.fillRect(x, p.y, p.width, 2);
        }

        // The arena's edge: a wall of light closes behind you
        if (phase == Phase.ARENA) {
            int wx = terrain.arenaX - camX;
            int alpha = 120 + (int) (60 * Math.sin(tick * 0.2));
            g.setColor(UI.alpha(planet.hazard(), alpha));
            for (int y = 140; y < Terrain.ARENA_FLOOR; y += 8) {
                g.fillRect(wx, y + ((y / 8 + tick / 3) % 2) * 2, 4, 6);
            }
        }
    }

    /** Rocks, plants and crystals in the biome's colours: three shapes, in three sizes. */
    private void drawDecor(Graphics2D g) {

        Color a = planet.nearHills();
        Color b = planet.creature();
        Color hi = planet.hazard();
        for (int[] d : terrain.decor) {
            int x = d[0] - camX;
            if (x < -40 || x > VIEW + 40) {
                continue;
            }
            int base = terrain.topAt(d[0]);
            int size = d[2] + 1;
            int bits = d[3];
            switch (d[1]) {
                case 0: { // a spire of stacked rock
                    for (int k = 0; k < 3 + size * 2; k++) {
                        int wdt = Math.max(2, (3 + size * 2 - k) * 2);
                        g.setColor(k % 3 == 0 ? UI.mix(a, Color.BLACK, 0.2) : a);
                        g.fillRect(x - wdt / 2, base - (k + 1) * 4, wdt, 4);
                    }
                    break;
                }
                case 1: { // a bulb on a stem: mushroom, cactus or alien flower
                    int stem = 8 + size * 8;
                    g.setColor(UI.mix(b, Color.BLACK, 0.35));
                    g.fillRect(x - 2, base - stem, 4, stem);
                    int cap = 8 + size * 4;
                    g.setColor(b);
                    g.fillRect(x - cap / 2, base - stem - cap / 2, cap, cap / 2 + 2);
                    g.setColor(UI.mix(b, Color.WHITE, 0.35));
                    g.fillRect(x - cap / 2 + 2, base - stem - cap / 2, cap / 3, 2);
                    if ((bits & 1) == 1 && (tick / 20 + bits) % 4 == 0) {
                        g.setColor(UI.alpha(hi, 180));
                        g.fillRect(x - 1, base - stem - cap / 2 - 4, 2, 2);
                    }
                    break;
                }
                default: { // a glowing shard or crystal
                    int ht = 10 + size * 8;
                    for (int k = 0; k < ht; k += 2) {
                        int wdt = Math.max(2, (int) Math.round((1 - Math.abs(k - ht * 0.6) / (ht * 0.6)) * (4 + size * 2)) / 2 * 2);
                        g.setColor(k < ht / 2 ? UI.mix(hi, Color.WHITE, 0.25) : hi);
                        g.fillRect(x - wdt / 2 + (bits & 3) - 1, base - ht + k, wdt, 2);
                    }
                    break;
                }
            }
        }
    }

    private void drawPickups(Graphics2D g) {
        for (Pickup p : pickups) {
            int x = (int) Math.round(p.x) - camX;
            int y = (int) Math.round(p.y + Math.sin(tick * 0.1 + p.x) * 3);
            if (x < -20 || x > VIEW + 20) {
                continue;
            }
            if (p.kind == 0) {
                UI.icon(g, UI.Icon.REPAIR, x, y, 18, UI.GREEN);
            } else if (p.kind == 1) {
                UI.icon(g, UI.Icon.COIN, x, y, 18, UI.GOLD);
            } else {
                g.setColor(new Color(120, 240, 255, 70 + (tick % 20) * 4));
                UI.pixelOval(g, x - 18, y - 18, 36, 36, true);
                UI.icon(g, UI.Icon.STAR, x, y, 20, new Color(150, 245, 255));
            }
        }
    }

    // Her ship: a small pink-and-white ship, wrecked and smoking, and her beside it once it is safe
    private static final String[] POD = {
        "......kkkkk.........",
        "....kkwwwwwkk.......",
        "..kkwwvvvvwwwkkk....",
        ".kwwwvvhvvwwwwwwkk..",
        "kppwwwwwwwwwwwwwwwk.",
        "kpppwwwwwwwwppppwwwk",
        ".kpppppwwwwppddpppk.",
        "..kkddkkkkkkdddkkk..",
        "....kk.......kk.....",
    };
    // Her: long brown hair, a blue flight suit with pink trim (the pink of her ship), white
    // gloves and boots, and a blaster in a holster at her hip. Drawn facing right.
    // k outline, H hair, J dark hair, L hair shine, F skin, f skin shade, E eye, W eye shine,
    // B suit, C suit light, D suit dark, P pink, Q dark pink, X white, Y white shade, V blaster
    private static final String[] HER_HEAD = {
        "......kkkkk.....",
        "....kkHHLLHkk...",
        "...kHHLLHHHHHk..",
        "..kHHHHHHHHHHHk.",
        "..kHHHHHHHHHJHk.",
        ".kHHHHHHHJHHFFk.",
        ".kHHHHHJFFFEWFk.",
        ".kHHHHHJFFFEEFk.",
        ".kHHHHJJfFFFFk..",
        ".kHHHHJJkkFfk...",
    };
    private static final String[] HER_BODY = {
        "..kHHHkPBBBBPk..",
        "..kHHJkBPBPBCk..",
        "..kHJkDBBPBBCk..",
        "..kJJkDBBBBBCk..",
        "..kJJVDBBBBkXk..",
        "...kkVQPPPPkXk..",
    };
    private static final String[] HER_LEGS = {
        "......kBBkBBk...",
        "......kBBkBBk...",
        "......kBBkBBk...",
        "......kPPkPPk...",
        "......kXXkXXYk..",
        "......kkkkkkkk..",
    };
    private static final String[] HER_STRIDE = {
        "......kBBkBBk...",
        ".....kBBk.kBBk..",
        ".....kBBk..kBBk.",
        "....kPPk...kPPk.",
        "....kXXYk..kXXYk",
        "....kkkkk..kkkkk",
    };
    private static final String[] HER_PASSING = {
        "......kBBBBk....",
        "......kBBBBk....",
        ".......kBBk.....",
        ".......kPPk.....",
        ".......kXXYk....",
        ".......kkkkk....",
    };
    // Waving: her near arm raised beside her face, the hand in two positions
    private static final String[] HER_WAVE_BODY = {
        "..kHHHkPBBBBPCk.",
        "..kHHJkBPBPBBk..",
        "..kHJkDBBPBBBk..",
        "..kJJkDBBBBBk...",
        "..kJJVDBBBBBk...",
        "...kkVQPPPPk....",
    };
    private static final String[] HER_WAVE_HEAD_A = {
        ".kHHHHHJFFFEWFkX",
        ".kHHHHHJFFFEEFkX",
        ".kHHHHJJfFFFFkCk",
        ".kHHHHJJkkFfkCk.",
    };
    private static final String[] HER_WAVE_HEAD_B = {
        ".kHHHHHHHJHHFFXk",
        ".kHHHHHJFFFEWFkC",
        ".kHHHHHJFFFEEFkC",
        ".kHHHHJJfFFFFkC.",
        ".kHHHHJJkkFfkCk.",
    };
    static final int HER_SCALE = 2;
    private static BufferedImage[] herFrames;      // standing, stride, passing, wave A, wave B

    static BufferedImage[] herFrames() {
        if (herFrames == null) {
            String[] h = HER_HEAD;
            String[] waveA = join(java.util.Arrays.copyOfRange(h, 0, 6), HER_WAVE_HEAD_A, HER_WAVE_BODY, HER_LEGS);
            String[] waveB = join(java.util.Arrays.copyOfRange(h, 0, 5), HER_WAVE_HEAD_B, HER_WAVE_BODY, HER_LEGS);
            herFrames = new BufferedImage[]{
                paintHer(join(h, HER_BODY, HER_LEGS)),
                paintHer(join(h, HER_BODY, HER_STRIDE)),
                paintHer(join(h, HER_BODY, HER_PASSING)),
                paintHer(waveA),
                paintHer(waveB),
            };
        }
        return herFrames;
    }

    private static String[] join(String[]... parts) {
        List<String> rows = new ArrayList<>();
        for (String[] part : parts) {
            rows.addAll(java.util.Arrays.asList(part));
        }
        return rows.toArray(new String[0]);
    }

    private static BufferedImage paintHer(String[] rows) {
        BufferedImage img = new BufferedImage(rows[0].length(), rows.length, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < rows.length; y++) {
            for (int x = 0; x < rows[y].length(); x++) {
                Color c;
                switch (rows[y].charAt(x)) {
                    case 'k': c = new Color(20, 16, 30); break;
                    case 'H': c = new Color(118, 70, 34); break;
                    case 'J': c = new Color(78, 44, 22); break;
                    case 'L': c = new Color(160, 104, 54); break;
                    case 'F': c = new Color(242, 198, 160); break;
                    case 'f': c = new Color(214, 160, 124); break;
                    case 'E': c = new Color(20, 16, 30); break;
                    case 'W': c = new Color(250, 250, 250); break;
                    case 'B': c = new Color(74, 128, 190); break;
                    case 'C': c = new Color(114, 168, 218); break;
                    case 'D': c = new Color(44, 84, 138); break;
                    case 'P': c = new Color(255, 120, 170); break;
                    case 'Q': c = new Color(190, 70, 130); break;
                    case 'X': c = new Color(242, 242, 248); break;
                    case 'Y': c = new Color(186, 188, 204); break;
                    case 'V': c = new Color(150, 84, 206); break;
                    default:  c = null; break;
                }
                if (c != null) {
                    img.setRGB(x, y, c.getRGB());
                }
            }
        }
        return img;
    }

    /** One of her pictures, its left edge at a screen x, standing on the floor; facing left flips it. */
    private static void drawHerFrame(Graphics2D g, int frame, int x, int lift, boolean faceLeft) {
        BufferedImage img = herFrames()[frame];
        int w = img.getWidth() * HER_SCALE;
        int h = img.getHeight() * HER_SCALE;
        int y = Terrain.ARENA_FLOOR - h - lift;
        if (faceLeft) {
            g.drawImage(img, x + w, y, -w, h, null);
        } else {
            g.drawImage(img, x, y, w, h, null);
        }
    }

    private void drawPod(Graphics2D g) {

        int px = pod.x - camX;
        if (px > VIEW + 40 || px + pod.width < -40) {
            return;
        }
        int s = 6;
        int py = Terrain.ARENA_FLOOR - POD.length * s + 6;
        drawGrid(g, POD, px, py, s);

        // Smoke curling up from the wreck
        if (tick % 6 == 0 && !rescued) {
            particles.add(new double[]{pod.x + 70 + random.nextInt(10), py + 6, (random.nextDouble() - 0.5) * 0.4,
                                       -0.6 - random.nextDouble() * 0.4, 70, 0xFF6A6A7A, 4});
        }

        // Once the monster is beaten she climbs out and waves (facing the arena, where you come from)
        if (monsterSlain && !cinematic) {
            int hx = px - 40;
            drawHerFrame(g, (tick / 10) % 2 == 0 ? 3 : 4, hx, 0, true);
            if (!rescued && (tick / 15) % 2 == 0) {
                int top = Terrain.ARENA_FLOOR - herFrames()[3].getHeight() * HER_SCALE;
                UI.icon(g, UI.Icon.HEART, hx + 16, top - 14, 16, UI.RED);
            }
        }
    }

    /** Her, standing or walking (towards the ship, on the left), at a screen x (for the ending). */
    void drawHer(Graphics2D g, int x, boolean walking, int t) {
        int frame = !walking ? 0 : ((t / 6) % 2 == 0 ? 1 : 2);
        drawHerFrame(g, frame, x, 0, true);
    }

    private static void drawGrid(Graphics2D g, String[] rows, int x, int y, int s) {
        for (int r = 0; r < rows.length; r++) {
            for (int c = 0; c < rows[r].length(); c++) {
                Color col;
                switch (rows[r].charAt(c)) {
                    case 'k': col = new Color(20, 16, 30); break;
                    case 'w': col = new Color(240, 236, 246); break;
                    case 'v': col = new Color(90, 200, 255); break;
                    case 'h': col = new Color(230, 250, 255); break;
                    case 'p': col = new Color(255, 120, 170); break;
                    case 'd': col = new Color(120, 70, 90); break;
                    default:  col = null; break;
                }
                if (col != null) {
                    g.setColor(col);
                    g.fillRect(x + c * s, y + r * s, s, s);
                }
            }
        }
    }

    /** While the guardian winds up an attack at one height (an eye beam, a shadow slash), a line shows where. */
    private void drawAimLine(Graphics2D g) {
        double aim = monster.aimLineY();
        if (!Double.isNaN(aim)) {
            int y = (int) Math.round(aim);
            int alpha = (tick % 6 < 3) ? 200 : 110;
            g.setColor(UI.alpha(planet.hazard(), alpha));
            for (int x = 0; x < VIEW; x += 14) {
                g.fillRect(x, y - 1, 8, 2);
            }
        }
    }
}
