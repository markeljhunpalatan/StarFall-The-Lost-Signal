package starlightrescue;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/** Smooth sound across the game: crossfades, carrying on where a track left off, the pause dip, and effects fading out. */
public class SoundFadeTest {

    static int fails = 0;
    static final int RATE = SoundSynth.RATE;
    static final int BLOCK = 512;

    static void check(boolean ok, String what) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (!ok) fails++;
    }

    static Field f(Class<?> c, String name) throws Exception {
        Field x = c.getDeclaredField(name);
        x.setAccessible(true);
        return x;
    }

    static Class<?> voiceClass;
    static Field voicesF, gainF, targetF, trackF, posF, sfxF, duckF;

    @SuppressWarnings("unchecked")
    static List<Object> voices(SoundManager sm) throws Exception {
        synchronized (voicesF.get(sm)) {
            return new ArrayList<>((List<Object>) voicesF.get(sm));
        }
    }

    static Object music(SoundManager sm, SoundManager.Track t) throws Exception {
        for (Object v : voices(sm)) if (trackF.get(v) == t) return v;
        return null;
    }

    /** Mixes this many seconds, tracking how two music voices' gains move. Returns the biggest change in one block. */
    static double run(SoundManager sm, double seconds, List<double[]> trace, SoundManager.Track a, SoundManager.Track b) throws Exception {
        short[] out = new short[BLOCK];
        int blocks = (int) (seconds * RATE / BLOCK);
        double biggest = 0, lastA = -1, lastB = -1;
        for (int i = 0; i < blocks; i++) {
            sm.mix(out);
            Object va = a == null ? null : music(sm, a), vb = b == null ? null : music(sm, b);
            double ga = va == null ? 0 : (Float) gainF.get(va), gb = vb == null ? 0 : (Float) gainF.get(vb);
            if (lastA >= 0) biggest = Math.max(biggest, Math.max(Math.abs(ga - lastA), Math.abs(gb - lastB)));
            lastA = ga; lastB = gb;
            if (trace != null) trace.add(new double[]{ga, gb});
        }
        return biggest;
    }

    static void change(SoundManager sm, SoundManager.Track to) {
        double[] f = MusicDirector.fadeFor(sm.wantedMusic(), to);
        sm.transitionMusic(to, f[0], f[1], f[2]);
    }

    public static void main(String[] a) throws Exception {
        Shots.requireFolder(a);
        voiceClass = Class.forName("starlightrescue.SoundManager$Voice");
        voicesF = f(SoundManager.class, "voices");
        duckF = f(SoundManager.class, "duck");
        gainF = f(voiceClass, "gain");
        targetF = f(voiceClass, "target");
        trackF = f(voiceClass, "track");
        posF = f(voiceClass, "pos");
        sfxF = f(voiceClass, "sfx");

        SoundManager sm = new SoundManager(false);       // the real mixer, with no sound line: nothing is heard
        double perBlock = BLOCK / (double) RATE;

        // 1. The first music fades in instead of starting at full volume
        change(sm, SoundManager.Track.MENU);
        List<double[]> t1 = new ArrayList<>();
        double jump = run(sm, 2.5, t1, SoundManager.Track.MENU, null);
        int full = -1;
        for (int i = 0; i < t1.size(); i++) if (full < 0 && t1.get(i)[0] >= 1.0) full = i;
        check(t1.get(2)[0] < 0.1, "the lobby music starts quietly (" + String.format("%.2f", t1.get(2)[0]) + " after 70 ms)");
        check(full * perBlock > 1.5 && full * perBlock < 2.0, "...and reaches full volume after about 1.8 s (" + String.format("%.2f", full * perBlock) + " s)");
        check(jump < 0.02, "...without a jump (biggest step " + String.format("%.4f", jump) + ")");

        // 2. Lobby -> battle: a crossfade, the new one fading in as the old fades out
        change(sm, SoundManager.Track.LEVEL_EASY);
        List<double[]> t2 = new ArrayList<>();
        jump = run(sm, 1.4, t2, SoundManager.Track.MENU, SoundManager.Track.LEVEL_EASY);
        boolean overlap = false;
        for (double[] g : t2) if (g[0] > 0.2 && g[1] > 0.2) overlap = true;
        check(overlap, "lobby -> battle: both are heard together for a moment (a crossfade, not a cut)");
        check(t2.get(3)[1] == 0.0, "...the battle music waits 0.15 s before it comes in");
        check(music(sm, SoundManager.Track.MENU) == null && t2.get(t2.size() - 1)[1] >= 1.0, "...the lobby music is gone after 1.4 s, the battle music at full");
        check(jump < 0.03, "...smoothly (biggest step " + String.format("%.4f", jump) + ")");

        // 3. A boss and back: the mission's music carries on where it left off
        run(sm, 3.0, null, null, null);
        int before = (Integer) posF.get(music(sm, SoundManager.Track.LEVEL_EASY));
        change(sm, SoundManager.Track.BOSS_FIGHT);
        run(sm, 0.8, null, null, null);
        check(music(sm, SoundManager.Track.LEVEL_EASY) == null, "a boss arrives: the mission music has gone within 0.8 s");
        check(music(sm, SoundManager.Track.BOSS_FIGHT) != null, "...the boss music is on");
        run(sm, 6.0, null, null, null);
        change(sm, SoundManager.Track.LEVEL_EASY);
        int after = (Integer) posF.get(music(sm, SoundManager.Track.LEVEL_EASY));
        check(after > before && after < before + 2 * RATE, "boss down: the mission music carries on where it was (" + before + " -> " + after + "), not from the start");
        run(sm, 2.5, null, null, null);

        // 4. Changing your mind mid-fade: the same voice comes back, no second copy
        change(sm, SoundManager.Track.MENU);
        run(sm, 0.3, null, null, null);
        Object easy = music(sm, SoundManager.Track.LEVEL_EASY);
        change(sm, SoundManager.Track.LEVEL_EASY);
        int copies = 0;
        for (Object v : voices(sm)) if (trackF.get(v) == SoundManager.Track.LEVEL_EASY) copies++;
        check(music(sm, SoundManager.Track.LEVEL_EASY) == easy && copies == 1 && (Float) targetF.get(easy) == 1f,
              "back to the battle music while it was fading: it comes back up, one copy");
        run(sm, 2.0, null, null, null);
        check(music(sm, SoundManager.Track.MENU) == null, "...and the lobby music that had started goes again");

        // 5. The pause dip: down to 35% and back, gently
        sm.duckMusic(MusicDirector.PAUSED_LEVEL);
        short[] out = new short[BLOCK];
        double lastDuck = (Float) duckF.get(sm), biggestDuck = 0;
        for (int i = 0; i < 25; i++) { sm.mix(out); double d = (Float) duckF.get(sm); biggestDuck = Math.max(biggestDuck, Math.abs(d - lastDuck)); lastDuck = d; }
        check(Math.abs(lastDuck - 0.35) < 1e-4, "paused: the music dips to 35% (" + String.format("%.2f", lastDuck) + ")");
        check(biggestDuck < 0.07, "...over about a third of a second, not at once (biggest step " + String.format("%.3f", biggestDuck) + " per 23 ms)");
        sm.duckMusic(1f);
        for (int i = 0; i < 25; i++) sm.mix(out);
        check((Float) duckF.get(sm) == 1f, "resumed: back to full");

        // 6. Effects can fade out instead of being cut
        sm.play(SoundManager.Sfx.WARNING);
        run(sm, 0.2, null, null, null);
        sm.fadeOutEffects(0.4);
        boolean stillThere = false;
        for (Object v : voices(sm)) if (sfxF.get(v) == SoundManager.Sfx.WARNING) stillThere = true;
        check(stillThere, "the siren is still sounding as it starts to fade");
        run(sm, 0.5, null, null, null);
        stillThere = false;
        for (Object v : voices(sm)) if (sfxF.get(v) == SoundManager.Sfx.WARNING) stillThere = true;
        check(!stillThere && music(sm, SoundManager.Track.LEVEL_EASY) != null, "...gone 0.5 s later, and the music is untouched");

        // 7. Results: the music dies away slowly under the fanfare
        change(sm, SoundManager.Track.NONE);
        run(sm, 1.0, null, null, null);
        Object fading = music(sm, SoundManager.Track.LEVEL_EASY);
        check(fading != null && (Float) gainF.get(fading) > 0.2, "the results: after 1 s the music is still dying away");
        run(sm, 0.8, null, null, null);
        check(music(sm, SoundManager.Track.LEVEL_EASY) == null, "...and has gone after 1.6 s");

        // 8. The fades for each kind of change
        check(MusicDirector.fadeFor(SoundManager.Track.LEVEL_EASY, SoundManager.Track.BOSS_FIGHT)[2] < 0.6, "a boss comes in fast");
        check(MusicDirector.fadeFor(SoundManager.Track.MENU, SoundManager.Track.OPENING)[2] >= 1.8, "the story comes in slowly");

        // 9. In the game: pausing dips the music, going back to the lobby lets the battle's sounds go
        GamePanel p = new GamePanel();
        p.gameTimer.stop();
        p.startGame(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.HARD);
        for (int i = 0; i < 300 && p.currentState != GamePanel.GameState.PLAYING; i++) p.step();
        p.step();
        Field duckTarget = f(SoundManager.class, "duckTarget");
        check((Float) duckTarget.get(p.sound) == 1f, "in battle: the music at full");
        p.currentState = GamePanel.GameState.PAUSED;
        p.step();
        check((Float) duckTarget.get(p.sound) == MusicDirector.PAUSED_LEVEL, "paused: the music dips");
        p.sound.play(SoundManager.Sfx.EXPLODE);
        p.currentState = GamePanel.GameState.MENU;
        p.step();
        boolean fadingOut = false;
        for (Object v : voices(p.sound)) if (sfxF.get(v) == SoundManager.Sfx.EXPLODE && (Float) targetF.get(v) == 0f) fadingOut = true;
        check(fadingOut && (Float) duckTarget.get(p.sound) == 1f, "quit to the lobby: the explosion fades out, the music comes back up");

        // 10. The upgrade station's own theme (Drydock) once a run has begun
        GamePanel q = new GamePanel();
        q.gameTimer.stop();
        q.currentState = GamePanel.GameState.MENU;
        q.station.openHangarFromMenu();
        q.step();
        check(q.sound.wantedMusic() == SoundManager.Track.MENU, "the lobby's hangar keeps the lounge music");
        q.rounds.openLevelStation(GamePanel.Difficulty.EASY);
        q.step();
        check(q.sound.wantedMusic() == SoundManager.Track.HANGAR, "the station before a Level round plays Drydock");
        GamePanel e = new GamePanel();
        e.gameTimer.stop();
        e.achievements.unlock(Achievements.Achievement.SIGNAL_FOUND);
        e.expeditionFlow.startExpedition(false);
        e.step();
        check(e.sound.wantedMusic() == SoundManager.Track.HANGAR, "the station between Expedition sectors plays Drydock");
        e.station.finishUpgradeStation();
        e.step();
        check(e.sound.wantedMusic() == SoundManager.Track.INTRO, "...SET COURSE: the radar's calm music");
        e.expeditionFlow.openOutfit(GamePanel.GameState.RADAR);
        e.step();
        check(e.sound.wantedMusic() == SoundManager.Track.HANGAR, "the spaceman's Outfit screen plays Drydock too");
        short[] dry = SoundSynth.music(SoundManager.Track.HANGAR);
        check(dry.length > 30 * RATE, "Drydock is a full loop (" + String.format("%.1f", dry.length / (double) RATE) + " s)");

        // 11. The robot arms' new sounds; the other metal sounds stay as they were
        List<SoundManager.Sfx> heard = new ArrayList<>();
        q.bay.setSound(heard::add);
        q.hangar.setCredits(5000);
        q.station.buyUpgrade(Upgrades.CANNONS);
        for (int i = 0; i < HangarBay.JOB_TICKS + 10; i++) q.step();
        check(heard.contains(SoundManager.Sfx.BAY_SERVO) && heard.contains(SoundManager.Sfx.BAY_TORCH)
              && heard.contains(SoundManager.Sfx.BAY_LOCK) && heard.contains(SoundManager.Sfx.BAY_RETRACT),
              "fitting a part: hydraulics, the plasma torch, the magnetic lock, and back (" + heard + ")");
        check(!heard.contains(SoundManager.Sfx.BAY_WELD) && !heard.contains(SoundManager.Sfx.BAY_CLUNK), "...not the old welder and clunk");
        heard.clear();
        q.station.sellUpgrade(Upgrades.CANNONS);
        for (int i = 0; i < HangarBay.JOB_TICKS + 10; i++) q.step();
        check(heard.contains(SoundManager.Sfx.BAY_RATCHET), "taking a part off: the power wrench");
        for (SoundManager.Sfx x : new SoundManager.Sfx[]{SoundManager.Sfx.BAY_TORCH, SoundManager.Sfx.BAY_LOCK, SoundManager.Sfx.BAY_BLIP,
                SoundManager.Sfx.BAY_WELD, SoundManager.Sfx.BAY_CLUNK, SoundManager.Sfx.BAY_ZAP}) {
            check(SoundSynth.sfx(x).length > 0, x + " has a sound");
        }

        System.out.println(fails == 0 ? "ALL PASSED" : fails + " FAILED");
        System.exit(fails == 0 ? 0 : 1);
    }
}
