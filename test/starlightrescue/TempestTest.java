package starlightrescue;

import java.util.ArrayList;
import java.util.List;

/** The Tempest Chain (it replaced the Omega Cannon): strikes, leaps, falloff, fizzles, bosses, the switch, old saves, pictures. TempestTest <dir> */
public class TempestTest {

    static GamePanel ready() {
        GamePanel p = Shots.battle(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.MODERATE);
        AutopilotTest.maxShip(p.upgrades);
        p.upgrades.setMaxWeapon(MaxWeapon.TEMPEST_CHAIN);
        p.enemies.clear();
        p.hazards.clear();
        p.enemyBullets.clear();
        p.lightning.clear();
        p.ammo = 30;
        p.reloadTimer = 0;
        p.shotCooldown = 0;
        return p;
    }

    static Enemy alien(GamePanel p, double x, double y) {
        Enemy e = p.spawner.makeAlien(Enemy.Type.GUNNER);
        e.placeAt(x, y);
        p.enemies.add(e);
        return e;
    }

    static boolean hurt(Enemy e, int before) {
        return e.isDead() || e.getHealth() < before;
    }

    public static void main(String[] a) throws Exception {
        Shots.requireFolder(a);
        String dir = a[0];

        // ----- The weapon list -----
        Shots.check(MaxWeapon.values().length == 3, "still three max weapons");
        Shots.check(MaxWeapon.values()[0] == MaxWeapon.TEMPEST_CHAIN, "the Tempest Chain is first (the default)");
        Shots.check(MaxWeapon.parse("OMEGA_CANNON") == MaxWeapon.TEMPEST_CHAIN, "an old save with the Omega Cannon loads as the Tempest Chain");
        Shots.check(MaxWeapon.parse("NOVA_SWARM") == MaxWeapon.NOVA_SWARM, "the Nova Swarm still loads");
        Shots.check(MaxWeapon.parse("STARFALL_LANCE") == MaxWeapon.STARFALL_LANCE, "the Starfall Lance still loads");
        boolean noOmega = true;
        for (Weapon w : Weapon.values()) if (w.name().contains("OMEGA")) noOmega = false;
        Shots.check(noOmega, "the Omega orb shot is gone");

        // ----- A chain of six aliens: four get struck -----
        GamePanel p = ready();
        int bx = p.player.getBulletX(), by = p.player.getBulletY();
        double baseY = Math.max(GamePanel.PLAY_TOP + 90, Math.min(GamePanel.PLAY_BOTTOM - 140, by));
        List<Enemy> chain = new ArrayList<>();
        List<Integer> start = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            Enemy e = alien(p, bx + 110 + i * 100, baseY + ((i % 2 == 0) ? -20 : 60));
            e.setToughness(20);
            chain.add(e);
            start.add(e.getHealth());
        }
        System.out.println("  (ship guns at " + bx + "," + by + "; alien health " + start.get(0) + ")");
        p.weapons.fireWeapon();
        int struck = 0;
        for (int i = 0; i < 6; i++) if (hurt(chain.get(i), start.get(i))) struck++;
        Shots.check(struck == 4, "one shot strikes four aliens in a chain (struck " + struck + ")");
        Shots.check(!hurt(chain.get(4), start.get(4)) && !hurt(chain.get(5), start.get(5)), "the fifth and sixth are left alone (three leaps after the first strike)");
        Shots.check(p.lightning.size() == 4, "four bolts drawn (" + p.lightning.size() + ")");
        int d0 = start.get(0) - chain.get(0).getHealth();
        int d3 = start.get(3) - chain.get(3).getHealth();
        Shots.check(d0 > d3 * 2 && d3 > 0, "each leap is a good deal weaker: first " + d0 + ", fourth " + d3);
        Shots.check(p.ammo == 29, "it uses one round");
        Shots.check(p.shotCooldown > 0, "then the guns cool down (" + p.shotCooldown + " ticks)");

        // The first strike goes to the nearest one ahead, not one behind the ship
        p = ready();
        bx = p.player.getBulletX(); by = p.player.getBulletY();
        Enemy behind = alien(p, Math.max(0, bx - 120), by);
        int hb = behind.getHealth();
        p.weapons.fireWeapon();
        Shots.check(!hurt(behind, hb), "an alien behind the ship is not struck first");
        Shots.check(p.lightning.size() == 1, "with nothing ahead it fizzles into empty space (one bolt)");
        Shots.check(p.lightning.get(0)[2] > bx + 150, "the fizzle goes forward");

        // Out of reach ahead
        p = ready();
        bx = p.player.getBulletX(); by = p.player.getBulletY();
        Enemy far = alien(p, bx + GamePanel.TEMPEST_REACH + 60, by);
        int hf = far.getHealth();
        p.weapons.fireWeapon();
        Shots.check(!hurt(far, hf), "an alien beyond its reach is not struck");

        // A leap too far
        p = ready();
        bx = p.player.getBulletX(); by = p.player.getBulletY();
        double yy = Math.max(GamePanel.PLAY_TOP + 90, Math.min(GamePanel.PLAY_BOTTOM - 140, by));
        Enemy near = alien(p, bx + 100, yy);
        Enemy gap = alien(p, bx + 100 + GamePanel.TEMPEST_LEAP + 90, yy);
        near.setToughness(20); gap.setToughness(20);
        int hn = near.getHealth(), hg = gap.getHealth();
        p.weapons.fireWeapon();
        Shots.check(hurt(near, hn) && !hurt(gap, hg), "it cannot leap further than " + GamePanel.TEMPEST_LEAP + " px");

        // Rocks get struck too, and kills count
        p = ready();
        bx = p.player.getBulletX(); by = p.player.getBulletY();
        Hazard rock = Hazard.asteroid(2, bx + 140, by, 0, 0);
        p.hazards.add(rock);
        int rx = rock.getCenterX();
        p.weapons.fireWeapon();
        Shots.check(!p.lightning.isEmpty() && (int) p.lightning.get(0)[2] == rx, "a rock ahead is struck");
        System.out.println("  (rocks left " + p.hazards.size() + " of 1)");

        // A weak alien dies and is removed from the battle without errors
        p = ready();
        bx = p.player.getBulletX(); by = p.player.getBulletY();
        for (int i = 0; i < 5; i++) alien(p, bx + 90 + i * 80, Math.max(GamePanel.PLAY_TOP + 90, Math.min(GamePanel.PLAY_BOTTOM - 140, by)) + (i % 2) * 50);
        int sc = p.score;
        for (int s = 0; s < 6; s++) { p.shotCooldown = 0; p.weapons.fireWeapon(); }
        Shots.check(p.enemies.isEmpty(), "a few volleys clear five aliens (" + p.enemies.size() + " left)");
        Shots.check(p.score > sc, "kills score (" + sc + " -> " + p.score + ")");

        // ----- The boss -----
        p = ready();
        bx = p.player.getBulletX(); by = p.player.getBulletY();
        p.boss = new Boss(1, 2000, "Test", 1);
        p.boss.placeAt(bx + 300, by - 60);
        int bh = p.boss.getHealth();
        p.weapons.fireWeapon();
        Shots.check(p.boss.getHealth() < bh, "it strikes the boss (" + bh + " -> " + p.boss.getHealth() + ")");
        p.boss = null;

        // ----- The bolts fade -----
        p = ready();
        bx = p.player.getBulletX(); by = p.player.getBulletY();
        alien(p, bx + 150, by).setToughness(50);
        p.weapons.fireWeapon();
        p.shooting = false;
        for (int t = 0; t < GamePanel.TEMPEST_FLASH + 1; t++) p.step();
        Shots.check(p.lightning.isEmpty(), "the bolts are gone after " + GamePanel.TEMPEST_FLASH + " ticks");

        // ----- Holding fire in a real battle fires it -----
        p = ready();
        bx = p.player.getBulletX(); by = p.player.getBulletY();
        alien(p, bx + 200, by).setToughness(50);
        p.shooting = true;
        int ammo = p.ammo;
        boolean bolts = false;
        for (int t = 0; t < 30; t++) { p.step(); if (!p.lightning.isEmpty()) bolts = true; }
        p.shooting = false;
        Shots.check(bolts && p.ammo < ammo, "holding fire in battle fires the lightning");

        // ----- The switch: C goes Tempest -> Nova -> Lance -> Tempest -----
        p = ready();
        MaxWeapon[] seen = new MaxWeapon[4];
        seen[0] = p.upgrades.getMaxWeapon();
        for (int i = 1; i < 4; i++) { p.weapons.cycleMaxWeapon(); seen[i] = p.upgrades.getMaxWeapon(); }
        Shots.check(seen[0] == MaxWeapon.TEMPEST_CHAIN && seen[1] == MaxWeapon.NOVA_SWARM
                    && seen[2] == MaxWeapon.STARFALL_LANCE && seen[3] == MaxWeapon.TEMPEST_CHAIN,
                    "C switches Tempest -> Nova -> Lance -> Tempest");
        Shots.check(String.valueOf(p.pickupText).toUpperCase().contains("TEMPEST"), "the switch message names it: " + p.pickupText);
        Shots.check(p.upgrades.getBulletDamage() == GamePanel.TEMPEST_DAMAGE + Upgrades.caliberBonus(p.upgrades.getCaliberLevel()),
                    "the stats show its damage (" + p.upgrades.getBulletDamage() + ")");

        // Saved and loaded
        java.util.Properties data = new java.util.Properties();
        p.upgrades.setMaxWeapon(MaxWeapon.TEMPEST_CHAIN);
        p.upgrades.save(data, "t.");
        Upgrades back = new Upgrades();
        back.load(data, "t.");
        Shots.check(back.getMaxWeapon() == MaxWeapon.TEMPEST_CHAIN, "the choice is saved and loaded");

        // ----- Pictures -----
        p = ready();
        bx = p.player.getBulletX(); by = p.player.getBulletY();
        double py = Math.max(GamePanel.PLAY_TOP + 90, Math.min(GamePanel.PLAY_BOTTOM - 160, by));
        double[][] spots = {{130, -30}, {240, 70}, {350, -50}, {460, 50}, {560, -20}, {650, 90}};
        for (double[] s : spots) alien(p, bx + s[0], py + s[1]).setToughness(50);
        p.weapons.fireWeapon();
        Shots.save(Shots.paint(p), dir + "/tempest_chain.png");
        p.lightning.get(0)[4] = 6; p.lightning.get(1)[4] = 6;
        for (double[] b : p.lightning) b[4] = 5;
        Shots.save(Shots.paint(p), dir + "/tempest_fading.png");
        for (double[] b : p.lightning) { b[4] = 0; b[6] = 1; }
        Shots.save(Shots.zoom(Shots.paint(p), 0, (int) py - 150, 800, 300, 1), dir + "/tempest_critical.png");

        System.out.println(Shots.fails == 0 ? "ALL PASSED" : (Shots.fails + " FAILED"));
        System.exit(Shots.fails == 0 ? 0 : 1);
    }
}
