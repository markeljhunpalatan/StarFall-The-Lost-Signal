package starlightrescue;

import java.awt.image.BufferedImage;
import java.util.Properties;

/**
 * The fully-upgraded cinematic (see Showcase): it plays in the hangar once the robot arms
 * have fitted a ship's last upgrade; Esc skips it, and no other key or click does; it plays
 * only once for each ship, which the save remembers; and a ship that was already fully
 * upgraded plays it the next time its hangar is opened. The ship in it is drawn in HD.
 * ShowcaseTest <dir>
 */
public class ShowcaseTest {

    /** The hangar, with its ship one upgrade short of fully upgraded and the credits to buy it. */
    static GamePanel oneShort() {
        GamePanel h = PreviewTest.hangar();
        AutopilotTest.maxShip(h.hangar);
        h.hangar.showcased = false;
        int[] l = h.hangar.levelsSnapshot();
        l[Upgrades.TRACTOR]--;
        h.hangar.restoreLevels(l);
        h.hangar.addCredits(1000000);
        h.previewPlayer.setLoadout(h.hangar);
        h.pointerX = -1;
        h.pointerY = -1;
        return h;
    }

    /** Steps until the film is at "tick". */
    static void until(GamePanel p, int tick) {
        for (int i = 0; i < 2000 && p.currentState == GamePanel.GameState.SHOWCASE && p.showcase.tick < tick; i++) {
            p.step();
        }
    }

    /** Presses every key the game knows once, except Esc (which skips the film). */
    static int pressEveryKeyButEsc(GamePanel p) {
        int pressed = 0;
        javax.swing.KeyStroke[] keys = p.getInputMap(javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW).allKeys();
        for (javax.swing.KeyStroke k : keys) {
            if (k.isOnKeyRelease() || k.getKeyCode() == java.awt.event.KeyEvent.VK_ESCAPE) {
                continue;
            }
            Object name = p.getInputMap(javax.swing.JComponent.WHEN_IN_FOCUSED_WINDOW).get(k);
            p.getActionMap().get(name).actionPerformed(new java.awt.event.ActionEvent(p, 0, ""));
            pressed++;
        }
        return pressed;
    }

    /** How many pixels in a part of the frame are gold (warm and bright). */
    static int gold(BufferedImage img, int x0, int y0, int x1, int y1) {
        int n = 0;
        for (int y = y0; y < y1; y++) {
            for (int x = x0; x < x1; x++) {
                int c = img.getRGB(x, y);
                int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
                if (r > 200 && g > 140 && b < 120) n++;
            }
        }
        return n;
    }

    public static void main(String[] a) throws Exception {
        Shots.requireFolder(a);
        String dir = a[0];

        // ----- One upgrade short: the hangar stays as it is -----
        GamePanel h = oneShort();
        for (int i = 0; i < 200; i++) h.step();
        Shots.check(h.currentState == GamePanel.GameState.UPGRADE && !h.hangar.isFullyUpgraded(),
                    "a ship one upgrade short does not play it");

        // ----- Buying the last upgrade: the arms fit it first, then the film plays -----
        h.station.buyUpgrade(Upgrades.TRACTOR);
        Shots.check(h.hangar.isFullyUpgraded(), "the last upgrade is bought");
        int fitting = 0;
        for (int i = 0; i < 600 && h.bay.busy(); i++) {
            h.step();
            fitting++;
            if (h.currentState != GamePanel.GameState.UPGRADE) break;
        }
        Shots.check(h.currentState == GamePanel.GameState.UPGRADE && fitting > 60,
                    "while the arms fit the last part (" + fitting + " ticks) the hangar stays as it is");
        for (int i = 0; i < Showcase.WAIT - 5; i++) h.step();
        Shots.check(h.currentState == GamePanel.GameState.UPGRADE, "it waits a moment once the arms are done");
        for (int i = 0; i < 20 && h.currentState == GamePanel.GameState.UPGRADE; i++) h.step();
        Shots.check(h.currentState == GamePanel.GameState.SHOWCASE, "then the film plays");
        for (int i = 0; i < 120 && h.showcase.tick == 0; i++) h.step();
        Shots.check(h.showcase.tick > 0, "once the screen has faded to black");
        Shots.check(h.showcase.shipName.equals(h.shipName()), "it names the ship (" + h.showcase.shipName + ")");
        Shots.check(h.showcase.parts[Upgrades.CANNONS].equals(h.hangar.currentText(Upgrades.CANNONS)),
                    "each system's card says what it now does (" + h.showcase.parts[Upgrades.CANNONS] + ")");

        // Nothing but Esc skips it: every other key, clicks all over
        for (int round = 0; round < 3; round++) {
            for (int i = 0; i < 120; i++) h.step();
            int before = h.showcase.tick;
            int keys = pressEveryKeyButEsc(h);
            AscensionTest.clickEverywhere(h);
            h.navigation.handleConfirm();
            if (round == 0) System.out.println("  (pressed " + keys + " keys and clicked 42 spots at tick " + before + ")");
            Shots.check(h.currentState == GamePanel.GameState.SHOWCASE && h.showcase.tick == before,
                        "keys and clicks at tick " + before + " do nothing: still playing, not moved on");
        }

        // It runs to its end, then the hangar comes back
        int ticks = h.showcase.tick;
        for (int i = 0; i < 2000 && h.currentState == GamePanel.GameState.SHOWCASE; i++) {
            h.step();
            ticks++;
        }
        Shots.check(ticks >= Showcase.TOTAL && ticks < Showcase.TOTAL + 10, "it lasts the whole film (" + ticks + " ticks, about " + Math.round(ticks / 60.0) + " s)");
        Shots.check(h.currentState == GamePanel.GameState.UPGRADE, "then the hangar comes back (" + h.currentState + ")");
        Shots.check(h.hangar.showcased && !h.hangar.showcaseDue(), "the ship remembers it has played it");
        for (int i = 0; i < 300; i++) h.step();
        Shots.check(h.currentState == GamePanel.GameState.UPGRADE, "and it does not play again");

        // ----- Esc skips it, and it still counts as played -----
        GamePanel esc = oneShort();
        esc.station.buyUpgrade(Upgrades.TRACTOR);
        for (int i = 0; i < 1000 && esc.currentState != GamePanel.GameState.SHOWCASE; i++) esc.step();
        for (int i = 0; i < 200; i++) esc.step();
        int skippedAt = esc.showcase.tick;
        AutopilotTest.key(esc, "pressed ESCAPE");
        Shots.check(esc.currentState == GamePanel.GameState.UPGRADE && skippedAt < Showcase.TOTAL,
                    "Esc skips it at tick " + skippedAt + ": straight back to the hangar");
        Shots.check(esc.hangar.showcased, "a skipped film still counts as played");
        for (int i = 0; i < 300; i++) esc.step();
        Shots.check(esc.currentState == GamePanel.GameState.UPGRADE, "so it does not come back");
        BufferedImage note = null;
        GamePanel n = oneShort();
        n.station.buyUpgrade(Upgrades.TRACTOR);
        for (int i = 0; i < 1000 && n.currentState != GamePanel.GameState.SHOWCASE; i++) n.step();
        until(n, 100);
        note = Shots.paint(n);
        int lit = 0;
        for (int y = 560; y < 592; y++) for (int x = 20; x < 110; x++) if ((note.getRGB(x, y) & 0xFFFFFF) != 0) lit++;
        Shots.check(lit > 80, "a note in the bottom bar says Esc skips it (" + lit + " pixels)");

        // ----- The ship in it is drawn in HD -----
        Upgrades top = new Upgrades();
        AutopilotTest.maxShip(top);
        Player shown = new Player();
        shown.setLoadout(top);
        BufferedImage pixel = shown.hullPicture();
        BufferedImage hd = Sprites.hd(pixel);
        Shots.check(hd.getWidth() == pixel.getWidth() * 2 && hd.getHeight() == pixel.getHeight() * 2, "the HD picture is twice the size");
        java.util.Set<Integer> edges = new java.util.HashSet<>();
        for (int y = 0; y < hd.getHeight(); y++) for (int x = 0; x < hd.getWidth(); x++) edges.add((hd.getRGB(x, y) >>> 24) & 255);
        Shots.check(edges.size() > 2, "its edges are smoothed (" + edges.size() + " levels of see-through, the pixel art has 2)");

        // ----- The save remembers it; an older save (no key) has not played it -----
        Properties data = new Properties();
        h.hangar.save(data, "test.");
        Shots.check("1".equals(data.getProperty("test.showcased")), "it is saved");
        Upgrades loaded = h.profileFor(GamePanel.GameMode.ADVENTURE, GamePanel.Difficulty.MODERATE);
        loaded.load(data, "test.");
        Shots.check(loaded.showcased && !loaded.showcaseDue(), "and loaded back");
        data.remove("test.showcased");
        loaded.load(data, "test.");
        Shots.check(loaded.showcaseDue(), "a fully upgraded ship from an older save will still see it once");
        Upgrades.forget(data, "test.");
        Shots.check(!data.containsKey("test.showcased"), "forgetting a ship forgets it too");
        loaded.reset();
        Shots.check(!loaded.showcased && !loaded.showcaseDue(), "a reset ship starts again from nothing");

        // ----- A ship that was already fully upgraded: it plays when its hangar is opened -----
        GamePanel old = PreviewTest.hangar();
        AutopilotTest.maxShip(old.hangar);
        old.hangar.showcased = false;
        old.pointerX = -1;
        for (int i = 0; i < 120 && old.currentState == GamePanel.GameState.UPGRADE; i++) old.step();
        Shots.check(old.currentState == GamePanel.GameState.SHOWCASE, "an already fully upgraded ship plays it in its hangar");

        // ----- Not while the Spaceman's tab is open (the Expedition ship's hangar): it waits for the ship's -----
        GamePanel tab = PreviewTest.hangar();
        tab.station.setHangarShip(GamePanel.GameMode.EXPEDITION, GamePanel.Difficulty.MODERATE);
        AutopilotTest.maxShip(tab.hangar);
        tab.hangar.showcased = false;
        tab.gear.show(true);
        for (int i = 0; i < 200; i++) tab.step();
        Shots.check(tab.gear.showing() && tab.currentState == GamePanel.GameState.UPGRADE, "not while the Spaceman's tab is open");
        tab.gear.show(false);
        for (int i = 0; i < 120 && tab.currentState == GamePanel.GameState.UPGRADE; i++) tab.step();
        Shots.check(tab.currentState == GamePanel.GameState.SHOWCASE, "it plays once the ship's tab is back");

        // ----- Bought and undone at once: no film -----
        GamePanel undo = oneShort();
        undo.station.buyUpgrade(Upgrades.TRACTOR);
        undo.station.undoHangar();
        for (int i = 0; i < 400; i++) undo.step();
        Shots.check(undo.currentState == GamePanel.GameState.UPGRADE && !undo.hangar.isFullyUpgraded(),
                    "bought and undone straight away: no film");

        // ----- The "Fully Loaded" achievement that comes with the last upgrade waits for the film -----
        GamePanel toast = oneShort();
        toast.station.buyUpgrade(Upgrades.TRACTOR);
        for (int i = 0; i < 1000 && toast.currentState != GamePanel.GameState.SHOWCASE; i++) toast.step();
        int held = toast.toastTimer;
        for (int i = 0; i < 200; i++) toast.step();
        Shots.check(toast.toastTimer == held, "an achievement pop-up waits while the film plays (" + held + " ticks left)");
        for (int i = 0; i < 2000 && toast.currentState == GamePanel.GameState.SHOWCASE; i++) toast.step();
        for (int i = 0; i < 5; i++) toast.step();
        Shots.check(held == 0 || toast.toastTimer < held, "and carries on after it");

        // ----- The film's frames -----
        GamePanel f = oneShort();
        f.station.buyUpgrade(Upgrades.TRACTOR);
        for (int i = 0; i < 1000 && f.currentState != GamePanel.GameState.SHOWCASE; i++) f.step();
        for (int i = 0; i < 120 && f.showcase.tick == 0; i++) f.step();
        int[] at = {40, Showcase.checkAt(2) + 20, Showcase.CHECKED + 24, Showcase.RELEASE + 50,
                    Showcase.TITLE + 60, Showcase.LAUNCH + 24, Showcase.LAUNCH + 70};
        String[] name = {"1-arms", "2-check", "3-all-max", "4-lift", "5-title", "6-launch", "7-gone"};
        BufferedImage[] frames = new BufferedImage[at.length];
        for (int k = 0; k < at.length; k++) {
            until(f, at[k]);
            frames[k] = Shots.paint(f);
            Shots.save(frames[k], dir + "/" + name[k] + ".png");
        }
        int cards = gold(frames[2], 0, 120, 240, 440) + gold(frames[2], 560, 120, 800, 440);
        Shots.check(cards > 400, "every system's card reads MAX in gold (" + cards + " gold pixels)");
        int title = gold(frames[4], 100, 60, 700, 130);
        Shots.check(title > 1500, "FULLY UPGRADED is written in gold over it (" + title + " gold pixels)");
        Shots.check(ShowcaseScene.doorsOpen(Showcase.DOORS - 1) == 0 && ShowcaseScene.doorsOpen(Showcase.DOORS_OPEN) == 1,
                    "the bay doors open as it powers up");
        Shots.check(ShowcaseScene.shipAt(Showcase.RELEASE + 60)[1] < ShowcaseScene.shipAt(Showcase.RELEASE)[1] - 25,
                    "the ship lifts off its cradle");
        Shots.check(ShowcaseScene.shipAt(Showcase.LAUNCH + 70)[0] > GamePanel.SCREEN_WIDTH + 60, "and it is gone through the doors");
        Shots.check(ShowcaseScene.darkness(Showcase.LIGHTS - 1) > 0.6 && ShowcaseScene.darkness(Showcase.RELEASE) == 0,
                    "the hangar is dark until its lights come on");

        System.out.println(Shots.fails == 0 ? "ALL PASSED" : (Shots.fails + " FAILED"));
        System.exit(Shots.fails == 0 ? 0 : 1);
    }
}
