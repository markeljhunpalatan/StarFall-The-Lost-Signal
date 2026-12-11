package starlightrescue;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** Nebulae: clouds drifting through battle, and what each kind does to the ship inside it. NebulaTest <dir> */
public class NebulaTest {

    static int fails = 0;
    static final int SEC = GamePanel.TICKS_PER_SECOND;

    static void check(boolean ok, String what) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (!ok) fails++;
    }

    static GamePanel battle(GamePanel.GameMode mode) {
        GamePanel p = new GamePanel();
        p.gameTimer.stop();
        p.startGame(mode, GamePanel.Difficulty.MODERATE);
        p.skipTitleCard();
        for (int i = 0; i < 200 && p.currentState != GamePanel.GameState.PLAYING; i++) p.step();
        p.hangar.setCredits(5000);
        return p;
    }

    static void setField(Object o, String name, int value) throws Exception {
        java.lang.reflect.Field f = o.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.setInt(o, value);
    }

    static int getField(Object o, String name) throws Exception {
        java.lang.reflect.Field f = o.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return ((Number) f.get(o)).intValue();
    }

    /** A point deep inside the cloud (everything 14 px round it is inside too). */
    static double[] deepPoint(Nebula n) {
        return deepPoint(n, -9999, -9999);
    }

    /** ...at least 90 px from (ax, ay), as near the middle of the cloud as it can be. */
    static double[] deepPoint(Nebula n, double ax, double ay) {
        double[] best = null;
        double bestD = 1e9;
        double mx = n.x + n.width / 2.0;
        double my = n.y + n.height / 2.0;
        for (int py = (int) n.y; py < n.y + n.height; py += 3) {
            for (int px = (int) n.x; px < n.x + n.width; px += 3) {
                if (Math.hypot(px - ax, py - ay) > 90 && n.contains(px, py) && n.contains(px - 14, py) && n.contains(px + 14, py)
                    && n.contains(px, py - 14) && n.contains(px, py + 14)) {
                    double d = Math.hypot(px - mx, py - my);
                    if (d < bestD) {
                        bestD = d;
                        best = new double[]{px, py};
                    }
                }
            }
        }
        return best;
    }

    /** Puts the ship's centre at this point. */
    static void place(GamePanel p, double cx, double cy) throws Exception {
        int nx = (int) Math.round(cx - (p.player.getCenterX() - getField(p.player, "x")));
        int ny = (int) Math.round(cy - (p.player.getCenterY() - getField(p.player, "y")));
        setField(p.player, "x", nx);
        setField(p.player, "y", ny);
        for (String[] f : new String[][]{{"exactX", "" + nx}, {"exactY", "" + ny}}) {
            java.lang.reflect.Field d = Player.class.getDeclaredField(f[0]);
            d.setAccessible(true);
            d.setDouble(p.player, Double.parseDouble(f[1]));
        }
    }

    /** A cloud of this kind in the middle of the screen, the ship deep inside it, the cloud held still. */
    static Nebula surround(GamePanel p, Nebula.Kind kind) throws Exception {
        p.nebulae.spawn(kind);
        Nebula n = p.nebulae.nebula;
        n.x = 200;
        double[] at = deepPoint(n);
        place(p, at[0], at[1]);
        tick(p);
        return n;
    }

    /** One tick of the nebula, holding the cloud where it is. */
    static void tick(GamePanel p) {
        Nebula n = p.nebulae.nebula;
        p.nebulae.update();
        if (p.nebulae.nebula == n && n != null) n.x += Nebula.DRIFT;
    }

    static void calm(GamePanel p) {
        p.enemies.clear();
        p.enemyBullets.clear();
        p.hazards.clear();
        p.damageCooldown = 0;
    }

    public static void main(String[] a) throws Exception {
        Shots.requireFolder(a);
        File dir = new File(a[0]);
        dir.mkdirs();

        // ----- They come by themselves, one at a time -----
        GamePanel p = battle(GamePanel.GameMode.LEVEL);
        check(p.nebulae.nebula == null, "a new battle: no cloud yet");
        int ticks = 0;
        while (p.nebulae.nebula == null && ticks < 60 * SEC) { p.nebulae.update(); ticks++; }
        check(p.nebulae.nebula != null && ticks >= 25 * SEC && ticks <= 40 * SEC, "the first cloud drifts in 25-40 s in (" + ticks / SEC + " s)");
        Nebula n = p.nebulae.nebula;
        check(n.x >= GamePanel.SCREEN_WIDTH && n.y >= 70 && n.y + n.height <= 512, "it starts off the right edge, over the battle (" + (int) n.x + ", " + (int) n.y + ", " + n.width + " x " + n.height + ")");
        double x0 = n.x;
        p.nebulae.update();
        check(Math.abs(x0 - n.x - Nebula.DRIFT) < 1e-9, "it drifts left");
        ticks = 0;
        while (p.nebulae.nebula != null && ticks < 120 * SEC) { p.nebulae.update(); ticks++; }
        check(p.nebulae.nebula == null && ticks > 25 * SEC && ticks < 60 * SEC, "it takes about half a minute to cross the screen (" + ticks / SEC + " s), then it's gone");
        ticks = 0;
        while (p.nebulae.nebula == null && ticks < 120 * SEC) { p.nebulae.update(); ticks++; }
        check(ticks >= 40 * SEC && ticks <= 70 * SEC, "the next one comes 40-70 s later (" + ticks / SEC + " s)");

        boolean repeats = false;
        Nebula.Kind before = p.nebulae.nebula.kind;
        for (int i = 0; i < 200; i++) {
            Nebula.Kind k = p.nebulae.pickKind();
            p.nebulae.spawn(k);
            repeats |= (k == before);
            before = k;
        }
        check(!repeats, "never the same kind twice in a row");

        GamePanel w = battle(GamePanel.GameMode.HARDCORE);
        w.warningTimer = 300;
        for (int i = 0; i < 60 * SEC; i++) w.nebulae.update();
        check(w.nebulae.nebula == null, "no cloud drifts in during a boss warning");

        // ----- In and out -----
        p = battle(GamePanel.GameMode.LEVEL);
        n = surround(p, Nebula.Kind.ICE);
        check(p.nebulae.inside, "the ship in the thick of the cloud is inside it");
        place(p, n.x + n.width + 60, n.y + n.height / 2.0);
        tick(p);
        check(!p.nebulae.inside, "out past its edge, it isn't");
        check(!n.contains(n.x - 30, n.y - 30), "a corner outside the cloud isn't in it");

        // ----- ION CLOUD: charged shots, worn cannons -----
        p = battle(GamePanel.GameMode.LEVEL);
        calm(p);
        p.parts.repairAll(100);
        surround(p, Nebula.Kind.ION);
        check(p.nebulae.damageFactor() == 1.5, "an ion cloud charges shots by 50%");
        p.bullets.clear();
        Bullet plain = new Bullet(0, 0, 0, Weapon.forLevel(1), 10, 0);
        Bullet charged = p.weapons.shipShot(0, 0, 0, Weapon.forLevel(1), 10, 0);
        check(charged.getDamage() == 15 && plain.getDamage() == 10, "a 10-damage shot fired in it deals 15 (" + charged.getDamage() + ")");
        check(Math.abs(charged.getHue() - Nebula.ION_HUE) < 1e-6, "...and glows the cloud's pink");
        for (int i = 0; i < 5 * SEC; i++) tick(p);
        check(Math.abs(p.parts.get(ShipParts.CANNONS) - 90) < 0.6, "the static wears the cannons 2% a second (" + String.format("%.1f", p.parts.get(ShipParts.CANNONS)) + "% after 5 s)");
        place(p, 760, 40);
        tick(p);
        check(p.weapons.shipShot(0, 0, 0, Weapon.forLevel(1), 10, 0).getDamage() == 10, "out of it, shots are back to normal");

        // ----- DUST CLOUD: slow shots, slow ship -----
        p = battle(GamePanel.GameMode.LEVEL);
        calm(p);
        p.parts.repairAll(100);
        n = surround(p, Nebula.Kind.DUST);
        p.battle.updateShipParts();
        int slow = SolarFlareTest.speed(p);
        check(slow == (int) Math.round(p.upgrades.getSpeed() * NebulaDirector.DUST_SPEED), "in a dust cloud the ship slows down (speed " + slow + " of " + p.upgrades.getSpeed() + ")");
        double[] in = deepPoint(n, p.player.getCenterX(), p.player.getCenterY());
        BossBullet shot = new BossBullet(in[0] - 4, in[1] - 4, -4, 0, 1.0);
        double bx = shot.getBounds().getCenterX();
        p.enemyBullets.add(shot);
        p.battle.updateGame();
        double moved = bx - shot.getBounds().getCenterX();
        check(Math.abs(moved - 2) < 1.01, "an enemy shot in it flies at half speed (" + moved + " px instead of 4)");
        BossBullet outside = new BossBullet(40, 540, -4, 0, 1.0);
        bx = outside.getBounds().getCenterX();
        p.enemyBullets.clear();
        p.enemyBullets.add(outside);
        p.battle.updateGame();
        check(Math.abs(bx - outside.getBounds().getCenterX() - 4) < 1.01, "...one outside it flies at full speed");
        place(p, 760, 40);
        tick(p);
        p.battle.updateShipParts();
        check(SolarFlareTest.speed(p) == p.upgrades.getSpeed() - p.parts.speedPenalty(), "out of it, full speed again");

        // ----- ICE CLOUD: reloads and boost twice as fast -----
        p = battle(GamePanel.GameMode.LEVEL);
        calm(p);
        surround(p, Nebula.Kind.ICE);
        p.reloadTimer = 100;
        p.reloadTotal = 100;
        p.boostCooldown = 100;
        p.battle.updateGame();
        check(p.reloadTimer == 98, "in an ice cloud, the reload goes twice as fast (" + p.reloadTimer + ")");
        check(p.boostCooldown == 98, "...and so does the boost recharge (" + p.boostCooldown + ")");
        p.reloadTimer = 1;
        p.ammo = 0;
        p.battle.updateGame();
        check(p.reloadTimer == 0 && p.ammo == p.upgrades.getAmmoMax(), "the reload still finishes cleanly");

        // ----- REMNANT CLOUD: repairs, faster reboots -----
        p = battle(GamePanel.GameMode.LEVEL);
        calm(p);
        p.parts.repairAll(100);
        p.parts.damage(ShipParts.ENGINES, 50);
        surround(p, Nebula.Kind.REMNANT);
        double e0 = p.parts.get(ShipParts.ENGINES);
        for (int i = 0; i < 5 * SEC; i++) tick(p);
        check(Math.abs(p.parts.get(ShipParts.ENGINES) - e0 - 15) < 0.6, "a remnant cloud repairs parts 3% a second (+" + String.format("%.1f", p.parts.get(ShipParts.ENGINES) - e0) + "% in 5 s)");
        p.flares.start(SolarFlare.Star.RED_DWARF);
        for (int i = 0; i < 400 && !p.flares.flare.struck; i++) { p.damageCooldown = 0; p.shieldTimer = 0; p.flares.update(); }
        ticks = 0;
        while (p.flares.offline(ShipParts.ENGINES) && ticks < 30 * SEC) { p.flares.update(); ticks++; }
        check(Math.abs(ticks - 3 * SEC) <= 1, "...and a red dwarf's 6 s outage reboots in 3 s (" + ticks + " ticks)");

        // ----- A new mission starts clear -----
        p.beginMission(Mission.LEVELS[0], 0);
        check(p.nebulae.nebula == null && !p.nebulae.inside, "a new mission: no cloud");

        // ----- Pictures, and how long it takes to paint a cloud -----
        long t0 = System.nanoTime();
        for (int i = 0; i < 8; i++) Nebula.drifting(Nebula.Kind.values()[i % 4], new java.util.Random(i));
        double ms = (System.nanoTime() - t0) / 8e6;
        check(ms < 40, "painting a new cloud is quick (" + String.format("%.1f", ms) + " ms)");

        for (Nebula.Kind kind : Nebula.Kind.values()) {
            GamePanel s = battle(GamePanel.GameMode.LEVEL);
            for (int i = 0; i < 300; i++) { s.step(); s.lives = 5; s.flares.reset(); s.nebulae.reset(); }
            s.enemyBullets.clear();
            s.damageCooldown = 0;
            s.player.setBlinking(false);
            s.nebulae.spawn(kind);
            Nebula c = s.nebulae.nebula;
            c.x = 150;
            double[] at = deepPoint(c);
            place(s, at[0], at[1]);
            tick(s);
            if (kind == Nebula.Kind.ION) {
                s.bullets.add(s.weapons.shipShot(at[0] + 30, at[1], 0, Weapon.forLevel(1), 10, 0));
            }
            BufferedImage img = ResultShots.paint(s);
            ImageIO.write(img, "png", new File(dir, "nebula_" + kind.name().toLowerCase() + ".png"));
            if (kind == Nebula.Kind.ION) zoom(img, 520, 480, 280, 60, new File(dir, "nebula_notice.png"));
        }

        GamePanel h = new GamePanel();
        h.gameTimer.stop();
        h.currentState = GamePanel.GameState.INSTRUCTIONS;
        h.helpPage = 5;
        ImageIO.write(ResultShots.paint(h), "png", new File(dir, "help_nebulae.png"));
        h.helpPage = 4;
        ImageIO.write(ResultShots.paint(h), "png", new File(dir, "help_flares_tabs.png"));

        System.out.println(fails == 0 ? "ALL PASSED" : fails + " FAILED");
        System.exit(fails == 0 ? 0 : 1);
    }

    static void zoom(BufferedImage img, int x, int y, int w, int h, File out) throws Exception {
        BufferedImage part = img.getSubimage(x, y, w, h);
        BufferedImage big = new BufferedImage(w * 2, h * 2, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = big.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.drawImage(part, 0, 0, w * 2, h * 2, null);
        g.dispose();
        ImageIO.write(big, "png", out);
    }
}
