package starlightrescue;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/** The hangar arms' sounds, the new shield, and shots in the ship's colour. */
public class NewBitsTest {
    static int failures = 0;
    static void check(boolean ok, String what) {
        if (!ok) failures++;
        System.out.println((ok ? "PASS  " : "FAIL  ") + what);
    }
    static List<SoundManager.Sfx> runJob(HangarBay bay, Runnable order) {
        List<SoundManager.Sfx> heard = new ArrayList<>();
        bay.setSound(heard::add);
        order.run();
        for (int i = 0; i < HangarBay.JOB_TICKS + 2; i++) bay.update();
        heard.remove(SoundManager.Sfx.BAY_BLIP);
        return heard;
    }
    static int shieldPixels(GamePanel p) { return countColour(p, false); }
    static int goldPixels(GamePanel p) { return countColour(p, true); }
    static int countColour(GamePanel p, boolean gold) {
        BufferedImage img = ResultShots.paint(p);
        int n = 0;
        int cx = (int) p.player.getCenterX(), cy = (int) p.player.getCenterY();
        for (int y = Math.max(0, cy - 50); y < Math.min(600, cy + 50); y++)
            for (int x = Math.max(0, cx - 80); x < Math.min(800, cx + 80); x++) {
                int c = img.getRGB(x, y);
                int r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
                boolean hit = gold ? (r > 150 && r > b + 60 && g > 90)            // gold
                                   : (b > 110 && b > r + 60 && g > r + 30);       // cyan
                if (hit) n++;
            }
        return n;
    }

    public static void main(String[] a) throws Exception {
        Shots.requireFolder(a);

        // ---------- Sound while upgrading ----------
        HangarBay bay = new HangarBay();
        List<SoundManager.Sfx> install = runJob(bay, () -> bay.install(0, "CANNONS"));
        check(install.equals(java.util.Arrays.asList(SoundManager.Sfx.BAY_SERVO, SoundManager.Sfx.BAY_TORCH,
                                     SoundManager.Sfx.BAY_LOCK, SoundManager.Sfx.BAY_RETRACT)),
              "upgrade: fitting a part sounds: arm out, welding, it locks in, arm back " + install);
        List<SoundManager.Sfx> remove = runJob(bay, () -> bay.remove(0, "CANNONS"));
        check(remove.equals(java.util.Arrays.asList(SoundManager.Sfx.BAY_SERVO, SoundManager.Sfx.BAY_RATCHET,
                                    SoundManager.Sfx.BAY_LOCK, SoundManager.Sfx.BAY_RETRACT)),
              "upgrade: selling a part sounds: arm out, unbolting, it comes free, arm back " + remove);
        List<SoundManager.Sfx> twice = runJob(bay, () -> { bay.install(1, "AMMO"); bay.install(2, "ENGINES"); });
        for (int i = 0; i < HangarBay.JOB_TICKS; i++) bay.update();
        check(twice.size() >= 4, "upgrade: two quick buys play one after the other (" + twice.size() + " sounds in the first job)");
        List<SoundManager.Sfx> idle = new ArrayList<>();
        HangarBay quiet = new HangarBay();
        quiet.setSound(idle::add);
        for (int i = 0; i < 2000; i++) quiet.update();
        check(!idle.isEmpty() && idle.stream().allMatch(s -> s == SoundManager.Sfx.BAY_BLIP),
              "upgrade: an idle arm only gives an occasional small zap (" + idle.size() + " in 33 seconds)");
        boolean soundsOk = true;
        for (SoundManager.Sfx s : new SoundManager.Sfx[]{SoundManager.Sfx.BAY_SERVO, SoundManager.Sfx.BAY_RETRACT,
                SoundManager.Sfx.BAY_TORCH, SoundManager.Sfx.BAY_RATCHET, SoundManager.Sfx.BAY_LOCK, SoundManager.Sfx.BAY_BLIP}) {
            short[] d = SoundSynth.sfx(s);
            int peak = 0;
            for (short v : d) peak = Math.max(peak, Math.abs(v));
            System.out.printf("      %-12s %.2f s, peak %d%n", s, d.length / (double) SoundSynth.RATE, peak);
            if (d.length == 0 || peak == 0 || peak > 0.32 * 32767) soundsOk = false;
        }
        check(soundsOk, "upgrade: every arm sound is built, and none is louder than the game's other effects");
        GamePanel shop = new GamePanel();
        shop.gameTimer.stop();
        shop.station.openHangarFromMenu();
        shop.hangar.setCredits(100_000);
        shop.hangar.addXpSkippingQuests(100_000);
        shop.station.buyUpgrade(0);
        for (int i = 0; i < HangarBay.JOB_TICKS + 5; i++) shop.step();
        check(!shop.bay.isBusy(), "upgrade: buying in the real hangar runs the arms (with their sounds) to the end");

        // ---------- The shield ----------
        GamePanel p = ResultShots.battle(GamePanel.GameMode.ADVENTURE, GamePanel.Difficulty.MODERATE, 0);
        p.player.placeAt(200, 260);
        int none = shieldPixels(p);
        p.shieldTimer = 15 * 60;
        p.step(); p.currentState = GamePanel.GameState.PLAYING;
        int on = shieldPixels(p);
        check(on > none + 300, "shield: the force field shows round the ship (" + none + " -> " + on + " shield pixels)");
        int gaps = 0;
        p.shieldTimer = 100;
        for (int i = 0; i < 24; i++) { p.step(); p.currentState = GamePanel.GameState.PLAYING; if (shieldPixels(p) < none + (on - none) / 4) gaps++; }
        check(gaps >= 6, "shield: it flickers in its last seconds (" + gaps + " of 24 frames off)");
        p.shieldTimer = 0; p.overdriveTimer = 200;
        p.step(); p.currentState = GamePanel.GameState.PLAYING;
        int goldNow = goldPixels(p), cyanNow = shieldPixels(p);
        check(goldNow > 300 && cyanNow < on / 3, "shield: overdrive's shield is gold, not cyan (" + goldNow + " gold, " + cyanNow + " cyan pixels)");
        p.overdriveTimer = 0; p.shieldTimer = 600; p.damageCooldown = 0;
        p.step(); p.currentState = GamePanel.GameState.PLAYING;
        int livesBefore = p.lives;
        p.battle.hitPlayer();
        Field ba = Player.class.getDeclaredField("breakAge");
        ba.setAccessible(true);
        check(p.shieldTimer == 0 && p.lives == livesBefore && (int) ba.get(p.player) == 0,
              "shield: it stops one hit (no life lost) and shatters");
        for (int i = 0; i < ShieldArt.BREAK_TICKS + 2; i++) { p.step(); p.currentState = GamePanel.GameState.PLAYING; }
        check((int) ba.get(p.player) == -1, "shield: the pieces stop flying after a moment");

        // ---------- Shots in the ship's colour ----------
        GamePanel f = ResultShots.battle(GamePanel.GameMode.ADVENTURE, GamePanel.Difficulty.MODERATE, 0);
        f.bullets.clear();
        f.shotCooldown = 0;
        f.ammo = 30;
        f.weapons.fireWeapon();
        float hue = f.player.getShotHue();
        check(hue >= 0 && !f.bullets.isEmpty() && f.bullets.stream().allMatch(b -> b.getHue() == hue),
              "shots: the player's shots take the ship's colour (hue " + Math.round(hue * 360) + ")");
        java.util.Set<Integer> hues = new java.util.TreeSet<>();
        for (int c = 0; c < Player.SHIP_FOR_CLASS.length; c++) {
            BufferedImage ship = Sprites.trim(Sprites.tinted("ship/ship" + Player.SHIP_FOR_CLASS[c] + ".png", Player.CLASS_HUE[c]));
            hues.add(Math.round(Sprites.mainHue(ship) * 36));
        }
        check(hues.size() >= 5, "shots: the ship classes give " + hues.size() + " different shot colours");
        boolean recolourOk = true;
        for (Weapon w : new Weapon[]{Weapon.PLASMA, Weapon.FIREBALL, Weapon.COMET}) {
            for (float target : new float[]{0f, 0.33f, 0.66f}) {
                BufferedImage[] fr = w.flight(target);
                float got = Sprites.mainHue(fr[0]);
                double diff = Math.abs(got - target);
                diff = Math.min(diff, 1 - diff);
                if (diff > 0.06) { recolourOk = false; System.out.println("      " + w + " wanted " + target + " got " + got); }
                if (w.flight(target) != fr) recolourOk = false;
            }
        }
        check(recolourOk, "shots: each weapon's pictures come out in the wanted colour, and are made only once");
        check(Weapon.PLASMA.flight(-1f) == Weapon.PLASMA.flight(), "shots: without a ship colour a shot keeps its own colours");
        check(new Bullet(0, 0, 0, Weapon.ALLY, 8, 0).getHue() < 0, "shots: the wingman's rounds keep their own colours");
        System.out.println(failures == 0 ? "ALL CHECKS PASSED" : (failures + " CHECK(S) FAILED"));
    }
}
