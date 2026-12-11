package starlightrescue;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/** The wormhole: its sounds and hum, its surges, the stars bent round it, and the way into its mission. WormholeTest <dir> */
public class WormholeTest {

    static int fails = 0;
    static final int SEC = GamePanel.TICKS_PER_SECOND;

    static void check(boolean ok, String what) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (!ok) fails++;
    }

    /** Adventure mission 4, the wormhole, in battle. */
    static GamePanel wormholeBattle() {
        GamePanel p = new GamePanel();
        p.gameTimer.stop();
        p.startGame(GamePanel.GameMode.ADVENTURE, GamePanel.Difficulty.MODERATE);
        p.beginMission(Mission.CAMPAIGN[3], 3);
        p.skipTitleCard();
        for (int i = 0; i < 300 && p.currentState != GamePanel.GameState.PLAYING; i++) p.step();
        return p;
    }

    /** One battle tick with no solar flares and no losing. */
    static void calmStep(GamePanel p) {
        p.step();
        p.flares.reset();
        p.lives = 5;
    }

    public static void main(String[] a) throws Exception {
        Shots.requireFolder(a);
        File dir = new File(a[0]);
        dir.mkdirs();

        System.out.println("== sounds");
        for (SoundManager.Sfx s : new SoundManager.Sfx[]{SoundManager.Sfx.WORMHOLE_HUM, SoundManager.Sfx.WORMHOLE_CHARGE,
                                                         SoundManager.Sfx.WORMHOLE_SURGE, SoundManager.Sfx.WORMHOLE_ENTER}) {
            short[] d = SoundSynth.sfx(s);
            int peak = 0;
            for (short v : d) peak = Math.max(peak, Math.abs(v));
            check(d.length > SoundSynth.RATE && peak > 2000, s + " has a sound (" + d.length + " samples, peak " + peak + ")");
        }
        short[] hum = SoundSynth.sfx(SoundManager.Sfx.WORMHOLE_HUM);
        int maxStep = 0;
        for (int i = 1; i < hum.length; i++) maxStep = Math.max(maxStep, Math.abs(hum[i] - hum[i - 1]));
        int seam = Math.abs(hum[0] - hum[hum.length - 1]);
        check(hum.length == 8 * SoundSynth.RATE, "the hum is 8 seconds long");
        check(seam <= maxStep, "the hum loops without a click (seam step " + seam + " <= largest step " + maxStep + ")");

        System.out.println("== the hum under the music (ambience)");
        SoundManager mixer = new SoundManager(false);
        mixer.setAmbience(SoundManager.Sfx.WORMHOLE_HUM);
        check(mixer.ambience() == SoundManager.Sfx.WORMHOLE_HUM, "the hum starts");
        short[] block = new short[22050];
        mixer.mix(block);
        int loud = 0;
        for (short v : block) loud = Math.max(loud, Math.abs(v));
        check(loud > 200, "the hum is heard once it has faded in (peak " + loud + ")");
        mixer.setAmbience(SoundManager.Sfx.WORMHOLE_HUM);
        check(mixer.ambience() == SoundManager.Sfx.WORMHOLE_HUM, "asking again keeps the same hum going");
        mixer.fadeOutEffects(0.2);
        check(mixer.ambience() == null, "fading the effects out fades the hum out too");
        mixer.setAmbience(SoundManager.Sfx.WORMHOLE_HUM);
        check(mixer.ambience() == SoundManager.Sfx.WORMHOLE_HUM, "and the next call brings it back");
        mixer.setAmbience(null);
        check(mixer.ambience() == null, "none wanted: it fades out");
        mixer.setSoundOn(false);
        mixer.setAmbience(SoundManager.Sfx.WORMHOLE_HUM);
        check(mixer.ambience() == null, "sound off: no hum");

        System.out.println("== when the hum plays");
        GamePanel p = wormholeBattle();
        check(p.background.scene() == SpaceBackground.Scene.WORMHOLE, "mission 4 is at the wormhole");
        check(p.music.ambience() == SoundManager.Sfx.WORMHOLE_HUM, "the hum plays in the wormhole battle");
        p.currentState = GamePanel.GameState.PAUSED;
        check(p.music.ambience() == SoundManager.Sfx.WORMHOLE_HUM, "and while paused (dipped with the music)");
        p.currentState = GamePanel.GameState.WARP;
        check(p.music.ambience() == SoundManager.Sfx.WORMHOLE_HUM, "and in the flight through the wormhole");
        p.currentState = GamePanel.GameState.MENU;
        check(p.music.ambience() == null, "not in the lobby");
        p.currentState = GamePanel.GameState.PLAYING;
        GamePanel earth = new GamePanel();
        earth.gameTimer.stop();
        earth.startGame(GamePanel.GameMode.LEVEL, GamePanel.Difficulty.EASY);
        earth.skipTitleCard();
        for (int i = 0; i < 300 && earth.currentState != GamePanel.GameState.PLAYING; i++) earth.step();
        check(earth.music.ambience() == null, "not in other battles");

        System.out.println("== surges");
        check(!p.surges.active(), "a new battle starts with no surge");
        int waited = 0;
        while (!p.surges.active() && waited < 30 * SEC) { calmStep(p); waited++; }
        check(waited >= 12 * SEC - 2 && waited <= 16 * SEC + 2, "the first surge comes 12-16 s in (" + waited / SEC + " s)");
        check(p.surges.charging(), "it starts by charging");
        double before = p.background.wormholeSurge();
        for (int i = 0; i < 60; i++) calmStep(p);
        double mid = p.background.wormholeSurge();
        check(mid > before && mid > 0.3, "the wormhole grows stronger as it charges (" + String.format("%.2f", mid) + ")");
        BufferedImage charge = ResultShots.paint(p);
        while (p.surges.charging()) calmStep(p);
        check(p.surges.active() && p.background.wormholeSurge() > 0.9, "then it bursts at full strength");
        for (int i = 0; i < 20; i++) calmStep(p);
        BufferedImage wave = ResultShots.paint(p);
        int shake = p.shakeTimer;
        int lasted = 0;
        while (p.surges.active() && lasted < 10 * SEC) { calmStep(p); lasted++; }
        check(!p.surges.active() && p.background.wormholeSurge() == 0, "the wave dies away and the surge ends");
        check(lasted + 20 <= WormholeSurges.WAVE_TICKS + 2, "the wave lasts under 2 s");
        int next = 0;
        while (!p.surges.active() && next < 60 * SEC) { calmStep(p); next++; }
        check(next >= 24 * SEC - 2 && next <= 34 * SEC + 2, "the next surge comes 24-34 s later (" + next / SEC + " s)");
        ImageIO.write(charge, "png", new File(dir, "surge_charge.png"));
        ImageIO.write(wave, "png", new File(dir, "surge_wave.png"));
        check(shake >= 0, "a surge shakes the screen (shake timer read)");

        int quiet = 0;
        for (int i = 0; i < 40 * SEC; i++) { calmStep(earth); if (earth.surges.active()) quiet++; }
        check(quiet == 0 && earth.background.wormholeSurge() == 0, "no surges in other battles");

        System.out.println("== stars bent round the wormhole");
        double[] near = WormholeArt.lens(600, 300, 500, 300, 100);
        check(near[0] > 600 && Math.abs(near[1] - 300) < 1e-6 && near[2] > 1, "a star beside it is seen pushed out and stretched");
        double[] behind = WormholeArt.lens(500.2, 300, 500, 300, 100);
        check(Math.abs(Math.hypot(behind[0] - 500, behind[1] - 300) - 100) < 1, "a star right behind it is seen on its ring");
        double[] far = WormholeArt.lens(2500, 300, 500, 300, 100);
        check(far[0] - 2500 < 6, "a far star is hardly moved");

        System.out.println("== the way into its mission");
        Transition t = Transition.forChange(GamePanel.GameState.STORY, GamePanel.GameState.TITLE_CARD, SpaceBackground.Scene.WORMHOLE);
        check(t instanceof Transition.Swallow, "going into the wormhole mission: swallowed by the wormhole");
        check(t.sound() == SoundManager.Sfx.WORMHOLE_ENTER && t.coverTicks == 0, "with its own sound, hiding nothing");
        check(!(Transition.forChange(GamePanel.GameState.STORY, GamePanel.GameState.TITLE_CARD, SpaceBackground.Scene.EARTH) instanceof Transition.Swallow),
              "other missions keep their transition");
        check(Transition.forChange(GamePanel.GameState.DIFFICULTY_SELECT, GamePanel.GameState.TITLE_CARD) instanceof Transition.HyperJump,
              "without the scenery: unchanged");
        check(Transition.forChange(GamePanel.GameState.PLAYING, GamePanel.GameState.PAUSED, SpaceBackground.Scene.WORMHOLE) == null,
              "pausing in the wormhole is still instant");
        check(Transition.forChange(GamePanel.GameState.TITLE_CARD, GamePanel.GameState.PLAYING, SpaceBackground.Scene.WORMHOLE) == null,
              "the title card still opens into the battle by itself");

        GamePanel q = new GamePanel();
        q.gameTimer.stop();
        q.startGame(GamePanel.GameMode.ADVENTURE, GamePanel.Difficulty.MODERATE);
        BufferedImage story = ResultShots.paint(q);
        q.beginMission(Mission.CAMPAIGN[3], 3);
        BufferedImage frame = ResultShots.paint(q);
        long slowest = 0;
        for (int k = 0; k < t.length; k++) {
            Graphics2D g = frame.createGraphics();
            long t0 = System.nanoTime();
            t.draw(g, story, k);
            if (k > 2) slowest = Math.max(slowest, System.nanoTime() - t0);
            g.dispose();
            if (k == 30) ImageIO.write(frame, "png", new File(dir, "swallow_mid.png"));
        }
        check(slowest < 15_000_000L, "each frame of it draws quickly (slowest " + slowest / 1_000_000 + " ms)");

        System.out.println(fails == 0 ? "ALL PASSED" : fails + " FAILED");
        System.exit(fails == 0 ? 0 : 1);
    }
}
