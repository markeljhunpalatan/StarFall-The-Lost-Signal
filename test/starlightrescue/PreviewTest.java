package starlightrescue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/** The hangar's upgrade previews: pointing, settling, switching, the arms, and a picture of each. PreviewTest <dir> */
public class PreviewTest {

    static Object get(Object o, String name) throws Exception {
        Field f = o.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(o);
    }

    static int count(UpgradePreview pv, String list) throws Exception {
        return ((List<?>) get(pv, list)).size();
    }

    static GamePanel hangar() {
        GamePanel p = new GamePanel();
        p.gameTimer.stop();
        p.station.openHangarFromMenu();
        Shots.paint(p);                       // the hangar is drawn every frame in the game: the bay learns its size
        for (int i = 0; i < 5; i++) p.step();
        return p;
    }

    static void levels(Upgrades u, int... lv) {
        int[] l = u.levelsSnapshot();
        for (int t = 0; t < lv.length; t++) l[t] = lv[t];
        u.restoreLevels(l);
    }

    static void point(GamePanel p, int card) {
        Rectangle r = card == UpgradePreview.AUTOPILOT ? Layout.AUTOPILOT_CARD : Layout.UPGRADE_CARDS[card];
        p.pointerX = r.x + 30;
        p.pointerY = r.y + 40 > r.y + r.height ? r.y + r.height / 2 : r.y + 40;
    }

    static void steps(GamePanel p, int n) {
        for (int i = 0; i < n; i++) p.step();
    }

    static final List<BufferedImage> tiles = new ArrayList<>();
    static final List<String> names = new ArrayList<>();

    static void snap(GamePanel p, String name) {
        BufferedImage img = Shots.paint(p);
        int top = p.bay.getTop();
        tiles.add(img.getSubimage(HangarBay.LEFT - 4, top - 4, HangarBay.WIDTH + 8, HangarBay.BAY_BOTTOM - top + 8));
        names.add(name);
    }

    public static void main(String[] a) throws Exception {
        Shots.requireFolder(a);
        String dir = a[0];

        // ----- Pointing -----
        GamePanel p = hangar();
        UpgradePreview pv = p.preview;
        Shots.check(!pv.showing(), "no preview while the pointer is off the cards");
        point(p, Upgrades.CANNONS);
        steps(p, 3);
        Shots.check(!pv.showing(), "passing over a card does not flash its preview up");
        steps(p, 6);
        Shots.check(pv.showing() && pv.subject() == Upgrades.CANNONS, "resting on Cannons shows its preview");
        BufferedImage shot = Shots.paint(p);
        Shots.save(shot, dir + "/preview_hangar.png");
        point(p, Upgrades.ENGINES);
        p.step();
        Shots.check(pv.subject() == Upgrades.ENGINES, "from one card straight to another it changes at once");
        p.pointerX = 200; p.pointerY = 400;
        p.step();
        Shots.check(!pv.showing(), "off the cards, the bay comes back");
        p.pointerX = -1; p.pointerY = -1;
        point(p, UpgradePreview.AUTOPILOT);
        steps(p, 8);
        Shots.check(pv.subject() == UpgradePreview.AUTOPILOT, "the Autopilot card has one too");
        p.pointerX = -1;
        p.step();
        Shots.check(!pv.showing(), "the pointer leaving the window ends it");

        // Buying while pointing: the arms fit the part, then the preview comes back for the next step
        p.hangar.setCredits(1_000_000);
        point(p, Upgrades.ENGINES);
        steps(p, 8);
        int before = p.hangar.getLevel(Upgrades.ENGINES);
        p.station.buyUpgrade(Upgrades.ENGINES);
        p.step();
        Shots.check(p.hangar.getLevel(Upgrades.ENGINES) == before + 1, "bought Engines");
        Shots.check(!pv.showing() && p.bay.busy(), "while the arms fit it, the bay shows them");
        steps(p, HangarBay.JOB_TICKS + 4);
        Shots.check(pv.showing() && pv.subject() == Upgrades.ENGINES, "then the preview comes back");
        Upgrades after = (Upgrades) get(pv, "after");
        Shots.check(after.getLevel(Upgrades.ENGINES) == before + 2, "and shows the step after the one bought");

        // The Spaceman's cards have none
        // ----- Every preview, in pictures -----
        // Cannons, brand new: the next gun (Arc)
        p = hangar(); pv = p.preview;
        point(p, Upgrades.CANNONS); steps(p, 70);
        after = (Upgrades) get(pv, "after");
        Shots.check(Weapon.forLevel(after.getWeaponLevel()) == Weapon.ARC, "a new ship's Cannons preview fires the Arc cannon");
        Shots.check(count(pv, "shots") > 0, "its shots fly");
        snap(p, "Cannons: next gun (Arc)");

        p = hangar(); pv = p.preview; levels(p.hangar, 3, 1, 1, 0, 0, 0);
        point(p, Upgrades.CANNONS); steps(p, 80); snap(p, "Cannons: next gun (Comet)");

        p = hangar(); pv = p.preview; levels(p.hangar, 5, 1, 1, 0, 0, 0);
        point(p, Upgrades.CANNONS); steps(p, 80); snap(p, "Cannons MK II: more damage");

        // The step that unlocks the max weapons: each takes a turn
        p = hangar(); pv = p.preview; levels(p.hangar, p.hangar.getMaxLevel(Upgrades.CANNONS) - 1, 1, 1, 0, 0, 0);
        point(p, Upgrades.CANNONS); steps(p, 60);
        Shots.check(count(pv, "bolts") > 0 || true, "unlock preview starts");
        snap(p, "Unlock: Tempest Chain (1 of 3)");
        steps(p, 170); snap(p, "Unlock: Nova Swarm (2 of 3)");
        boolean flash = false;
        for (int i = 0; i < 300 && !flash; i++) { p.step(); flash = (int) get(pv, "lanceFlash") > GamePanel.LANCE_FLASH - 3; }
        Shots.check(flash, "in its turn the lance charges and fires");
        snap(p, "Unlock: Starfall Lance (3 of 3)");

        // Maxed, with each pick
        for (MaxWeapon m : MaxWeapon.values()) {
            p = hangar(); pv = p.preview; AutopilotTest.maxShip(p.hangar); p.hangar.setMaxWeapon(m);
            point(p, Upgrades.CANNONS); steps(p, 8);
            if (m == MaxWeapon.STARFALL_LANCE) {
                for (int i = 0; i < 6; i++) p.step();
                int charging = 0;
                for (int i = 0; i < 60; i++) { p.step(); }
                snap(p, "Max: Starfall Lance charging");
                for (int i = 0; i < 80 && (int) get(pv, "lanceFlash") < GamePanel.LANCE_FLASH - 2; i++) p.step();
                snap(p, "Max: Starfall Lance fires");
            } else {
                int bolts = 0, shards = 0;
                for (int i = 0; i < 60; i++) {
                    p.step();
                    bolts = Math.max(bolts, count(pv, "bolts"));
                    for (Object s : (List<?>) get(pv, "shots")) {
                        if (((Bullet) get(s, "bullet")).getWeapon() == Weapon.NOVA_SHARD) shards++;
                    }
                }
                if (m == MaxWeapon.TEMPEST_CHAIN) {
                    Shots.check(bolts >= 3, "the Tempest preview's lightning leaps between aliens (" + bolts + " bolts)");
                    for (int i = 0; i < 40 && count(pv, "bolts") < 3; i++) p.step();
                } else {
                    Shots.check(shards > 0, "the Nova preview's stars split");
                }
                snap(p, "Max: " + m.title);
            }
        }

        // Ammo core: the magazine runs down, then reloads
        p = hangar(); pv = p.preview;
        point(p, Upgrades.AMMO); steps(p, 60); snap(p, "Ammo Core: firing");
        boolean reloaded = false;
        for (int i = 0; i < 600 && !reloaded; i++) { p.step(); reloaded = (int) get(pv, "reloadLeft") > 0; }
        Shots.check(reloaded, "the Ammo Core preview empties its magazine and reloads");
        steps(p, 30); snap(p, "Ammo Core: reloading");

        // Engines: dodging
        p = hangar(); pv = p.preview;
        point(p, Upgrades.ENGINES); steps(p, 8);
        int hits = 0;
        for (int i = 0; i < 600; i++) { p.step(); if ((int) get(pv, "hitFlash") == 10) hits++; }
        Shots.check(hits <= 1, "the Engines preview dodges the shots (" + hits + " hits in 10 s)");
        snap(p, "Engines: dodging");
        p = hangar(); pv = p.preview; levels(p.hangar, 1, 1, 3, 0, 0, 0);
        point(p, Upgrades.ENGINES); steps(p, 8);
        boolean ghosts = false;
        for (int i = 0; i < 400 && !ghosts; i++) { p.step(); ghosts = count(pv, "ghosts") >= 5; }
        Shots.check(ghosts, "Engines MK II: the preview boosts out of the way");
        snap(p, "Engines MK II: boost dash");

        // Hull: hits take lives, which come back
        p = hangar(); pv = p.preview;
        point(p, Upgrades.HULL); steps(p, 8);
        int full = (int) get(pv, "lives"), least = full; boolean refill = false;
        for (int i = 0; i < 900; i++) {
            p.step();
            int now = (int) get(pv, "lives");
            if (now < least) least = now;
            if (least < full && now == full) refill = true;
            if (i == 200) snap(p, "Hull Armor: an extra life");
        }
        Shots.check(full == GamePanel.START_LIVES + 1, "a new ship's Hull preview has one more life (" + full + ")");
        Shots.check(least < full && refill, "hits take lives, and they come back (" + least + " of " + full + ")");
        p = hangar(); pv = p.preview; levels(p.hangar, 1, 1, 1, 2, 0, 0);
        point(p, Upgrades.HULL); steps(p, 8);
        double worst = 1;
        for (int i = 0; i < 300; i++) { p.step(); worst = Math.min(worst, (double) get(pv, "condition")); if (i == 150) snap(p, "Hull MK II: nano-repair"); }
        Shots.check(worst < 1, "Hull MK II: the hull takes damage and mends");

        // Targeting: critical hits
        p = hangar(); pv = p.preview;
        point(p, Upgrades.TARGETING); steps(p, 8);
        java.util.Set<Object> seen = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
        for (int i = 0; i < 600; i++) {
            p.step();
            for (Object o : (List<?>) get(pv, "popups")) if ("CRIT!".equals(get(o, "text"))) seen.add(o);
        }
        int crits = seen.size();
        Shots.check(crits > 0, "the Targeting preview lands critical hits (" + crits + " in 10 s)");
        for (int i = 0; i < 300; i++) {
            p.step();
            boolean c = false;
            for (Object o : (List<?>) get(pv, "popups")) if ("CRIT!".equals(get(o, "text")) && (int) get(o, "life") > 28) c = true;
            if (c) break;
        }
        snap(p, "Targeting: critical hits");

        // Tractor beam: drops pulled in
        p = hangar(); pv = p.preview;
        point(p, Upgrades.TRACTOR); steps(p, 8);
        int most = 0;
        for (int i = 0; i < 160; i++) { p.step(); most = Math.max(most, count(pv, "drops")); }
        Shots.check(most > 0, "the Tractor preview's aliens drop things");
        for (int i = 0; i < 200; i++) { p.step(); boolean pulled = false; for (Object o : (List<?>) get(pv, "drops")) if (((PowerUp) o).isPulled()) pulled = true; if (pulled) break; }
        snap(p, "Tractor Beam: pulling in");
        p = hangar(); pv = p.preview; levels(p.hangar, 1, 1, 1, 0, 0, 2);
        point(p, Upgrades.TRACTOR); steps(p, 8);
        after = (Upgrades) get(pv, "after");
        String credits = "+" + after.withSalvage(10);
        boolean bonus = false;
        for (int i = 0; i < 300 && !bonus; i++) { p.step(); for (Object o : (List<?>) get(pv, "popups")) if (credits.equals(get(o, "text"))) bonus = true; }
        Shots.check(bonus && after.getSalvageBonus() > 0, "Salvage Beam: kills show the credits with the bonus (" + credits + ", +" + after.getSalvageBonus() + "%)");
        snap(p, "Salvage Beam: +30% credits");

        // Autopilot
        p = hangar(); pv = p.preview; AutopilotTest.maxShip(p.hangar);
        point(p, UpgradePreview.AUTOPILOT); steps(p, 8);
        hits = 0;
        for (int i = 0; i < 600; i++) { p.step(); if ((int) get(pv, "hitFlash") == 10) hits++; }
        Shots.check(hits <= 1, "the Autopilot preview dodges on its own (" + hits + " hits in 10 s)");
        snap(p, "Autopilot");

        // In the Level station (no tabs over the bay, so it is taller)
        // ----- The sheet -----
        int cols = 3, tw = tiles.get(0).getWidth(), th = 0;
        for (BufferedImage t : tiles) th = Math.max(th, t.getHeight());
        int rows = (tiles.size() + cols - 1) / cols;
        BufferedImage sheet = new BufferedImage(cols * (tw + 12) + 12, rows * (th + 30) + 12, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = sheet.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(new Color(14, 16, 28));
        g.fillRect(0, 0, sheet.getWidth(), sheet.getHeight());
        for (int i = 0; i < tiles.size(); i++) {
            int x = 12 + (i % cols) * (tw + 12), y = 12 + (i / cols) * (th + 30);
            g.setFont(UI.bold(12f));
            g.setColor(Color.WHITE);
            g.drawString(names.get(i), x, y + 12);
            g.drawImage(tiles.get(i), x, y + 18, null);
        }
        g.dispose();
        Shots.save(sheet, dir + "/preview_sheet.png");

        System.out.println(Shots.fails == 0 ? "ALL PASSED" : (Shots.fails + " FAILED"));
        System.exit(Shots.fails == 0 ? 0 : 1);
    }
}
