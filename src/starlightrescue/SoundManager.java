package starlightrescue;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.SourceDataLine;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Plays every sound effect and the background music.
 *
 * How it works: a background thread mixes all the sounds that are currently
 * playing into ONE audio line. That means any number of sounds can overlap
 * (shooting + explosions + music) and it never runs out of audio channels.
 *
 * If the computer has no sound device, the game simply stays silent.
 *
 * CUSTOM SOUNDS: put a WAV file in  resources/sounds/  and it replaces the
 * built-in sound with the same name, for example:
 *   shoot.wav  explode.wav  big_explode.wav  hit.wav  pickup.wav  upgrade.wav
 *   music_menu.wav  music_game.wav  music_boss.wav   (full list = Sfx / Track below)
 *   music_bridge.wav  (the bridge from the intro theme into the lobby's)
 */
public final class SoundManager {

    public enum Sfx {
        SHOOT, EMPTY, RELOAD_START, RELOAD_DONE, EXPLODE, BIG_EXPLODE, HIT, SHIELD_BREAK,
        PICKUP, UPGRADE, WARNING, BOSS_HIT, CLICK, COIN, ALERT, CHARGE, LASER, MISSILE, BOOST,
        TELEPORT, REFUND, UNDO, MISSION_COMPLETE, GAME_OVER, VICTORY,
        // Metal at work: welding, a part locking in, a spark (the quick shop, the ally, landings)
        BAY_WELD, BAY_CLUNK, BAY_ZAP,
        // The hangar's robot arms at work (see HangarBay)
        BAY_SERVO, BAY_RETRACT, BAY_RATCHET, BAY_TORCH, BAY_LOCK, BAY_BLIP,
        // Solar flares (see FlareDirector): the star swelling, the wave, systems shutting off and coming back
        FLARE_WARN, FLARE_HIT, POWER_DOWN, REBOOT,
        // Nebulae (see NebulaDirector): flying into a cloud, and out of it
        NEBULA_IN, NEBULA_OUT,
        // The wormhole: its hum (looped, see setAmbience), a surge building and bursting
        // (see WormholeSurges), and being swallowed by it (the way into its mission, and the flight through)
        WORMHOLE_HUM, WORMHOLE_CHARGE, WORMHOLE_SURGE, WORMHOLE_ENTER,
        // The support upgrades: a TARGETING critical hit, and the TRACTOR BEAM catching a pickup
        CRIT, TRACTOR
    }

    // INTRO plays on the title screen; OPENING on the story pages, the wormhole flight and the ending;
    // MENU (Starlight Lounge) in the lobby and every menu.
    // LEVEL missions have a track for each difficulty, each Adventure mission has its own
    // (EARTH_DEFENSE, DEEP_SPACE, MOTHERSHIP, WORMHOLE), and Hardcore has one.
    // BOSS_FIGHT takes over in Adventure and Hardcore while a boss is on screen.
    // HANGAR (Drydock) is the upgrade station's theme once a run has begun.
    public enum Track {
        NONE, INTRO, OPENING, MENU, LEVEL_EASY, LEVEL_MODERATE, LEVEL_HARD,
        EARTH_DEFENSE, DEEP_SPACE, MOTHERSHIP, WORMHOLE, HARDCORE, BOSS_FIGHT, HANGAR
    }

    private static final int CHUNK = 512;                 // samples mixed per step
    private static final int MAX_SAME_SOUND = 3;          // limit overlapping copies of one effect
    private static final float MASTER_VOLUME = 0.9f;
    private static final float MUSIC_VOLUME = 0.55f;
    private static final String SOUND_FOLDER = "resources/sounds/";

    /** Start with -Dstarfall.mute=true to keep the game silent (for the automated tests): no sound line is opened. */
    static final boolean MUTE = Boolean.getBoolean("starfall.mute");

    private static SoundManager instance;

    public static synchronized SoundManager get() {

        if (instance == null) {
            instance = new SoundManager(!MUTE);
        }

        return instance;
    }

    private static final class Voice {

        final short[] data;
        final float volume;
        final boolean loop;
        final Sfx sfx;            // null for music
        final Track track;        // the music track it plays (null for effects and the launch bridge)
        boolean ambience;         // a place's looping hum (see setAmbience): it dips with the music while paused
        int pos = 0;

        // Fading (music only): the gain moves towards its target by "step" each sample.
        // A voice can also wait a while before it starts (delay, in samples).
        float gain = 1f;
        float target = 1f;
        float step = 0f;
        int delay = 0;

        Voice(short[] data, float volume, boolean loop, Sfx sfx) {
            this(data, volume, loop, sfx, null);
        }

        Voice(short[] data, float volume, boolean loop, Sfx sfx, Track track) {
            this.data = data;
            this.volume = volume;
            this.loop = loop;
            this.sfx = sfx;
            this.track = track;
        }

        /** Fades in from silence over this many seconds, after waiting this long. */
        void fadeIn(double after, double seconds) {
            delay = (int) (after * SoundSynth.RATE);
            gain = 0f;
            target = 1f;
            step = (float) (1.0 / Math.max(1, seconds * SoundSynth.RATE));
        }

        /** Comes back in from wherever a fade-out has got to, over this many seconds. */
        void fadeBackIn(double seconds) {
            delay = 0;
            target = 1f;
            step = (float) (1.0 / Math.max(1, seconds * SoundSynth.RATE));
        }

        /** Fades out over this many seconds (or keeps a faster fade that has already begun). */
        void fadeOut(double seconds) {
            float s = (float) (1.0 / Math.max(1, seconds * SoundSynth.RATE));
            if (target > 0f || s > step) {
                step = s;
            }
            target = 0f;
        }

        /** Faded right out (or never started): it can go. */
        boolean silent() {
            return target == 0f && (gain == 0f || delay > 0);
        }
    }

    // How a change of music sounds when nothing says otherwise (see transitionMusic and
    // MusicDirector.fadeFor): the old track fades out while the new one fades in a moment
    // later, so one melts into the other instead of cutting over.
    private static final double DEFAULT_FADE_OUT = 0.9;
    private static final double DEFAULT_START_AFTER = 0.15;
    private static final double DEFAULT_FADE_IN = 0.9;

    // A track that comes back within this many seconds carries on where it left off (the
    // mission's music after a boss, the lobby's after a quick look at a story page...)
    private static final double RESUME_WINDOW = 90.0;

    // How fast the music dips (while paused) and comes back
    private static final double DUCK_SECONDS = 0.35;

    private final List<Voice> voices = new ArrayList<>();
    private final short[][] sfxData = new short[Sfx.values().length][];
    private final short[][] musicData = new short[Track.values().length][];

    // The built shot sounds (by ShotSound.key()) and boss sounds, and the effects a WAV file replaces
    private final Map<Integer, short[]> shotData = new HashMap<>();
    private final Map<Integer, short[]> bossData = new HashMap<>();
    private final boolean[] customSfx = new boolean[Sfx.values().length];

    private volatile boolean available = false;
    private volatile boolean soundOn = true;
    private volatile boolean musicOn = true;
    private volatile Track wantedTrack = Track.NONE;
    private Track playingTrack = Track.NONE;
    private short[] bridgeData;           // the bridge from the intro theme into the lobby's

    // How the next change of music fades (set by transitionMusic, back to normal after it)
    private double nextFadeOut = DEFAULT_FADE_OUT;
    private double nextStartAfter = DEFAULT_START_AFTER;
    private double nextFadeIn = DEFAULT_FADE_IN;

    // Where each track was when it last faded out, and when (in samples mixed so far)
    private final int[] resumeAt = new int[Track.values().length];
    private final long[] leftAt = new long[Track.values().length];
    private long mixed = 0;

    // The music's dip while paused: 1 = full, smaller = quieter
    private volatile float duckTarget = 1f;
    private float duck = 1f;

    private SourceDataLine line;

    /** @param openLine false = no real audio output (used for testing the mixer). */
    SoundManager(boolean openLine) {

        if (openLine) {
            startAudioThread();
        } else {
            loadAll();
            available = true;
        }
    }

    // ===============================================================
    // PUBLIC API
    // ===============================================================

    public void play(Sfx sfx) {

        if (!available || !soundOn) {
            return;
        }

        short[] data = sfxData[sfx.ordinal()];

        if (data == null || data.length == 0) {
            return;
        }

        addVoice(data, sfx);
    }

    /**
     * Plays the sound of one shot: its gun, and the ship's class, caliber and cannon
     * condition (see ShotSound). A shoot.wav or laser.wav in resources/sounds replaces
     * the built-in shot sounds, so every shot uses that one file.
     */
    public void playShot(ShotSound shot) {

        if (!available || !soundOn) {
            return;
        }

        boolean beam = shot.gun == ShotSound.Gun.BEAM || shot.gun == ShotSound.Gun.CANNON_BEAM;
        short[] data;

        if (beam && customSfx[Sfx.LASER.ordinal()]) {
            data = sfxData[Sfx.LASER.ordinal()];
        } else if (!beam && customSfx[Sfx.SHOOT.ordinal()]) {
            data = sfxData[Sfx.SHOOT.ordinal()];
        } else {
            data = shotSound(shot);
        }

        if (data == null || data.length == 0) {
            return;
        }

        addVoice(data, beam ? Sfx.LASER : Sfx.SHOOT);
    }

    /** The built sound for one kind of shot. Each kind is built the first time it is needed, then kept. */
    private synchronized short[] shotSound(ShotSound shot) {

        int key = shot.key();
        short[] data = shotData.get(key);

        if (data == null) {
            data = SoundSynth.shot(shot);
            shotData.put(key, data);
        }

        return data;
    }

    /**
     * Plays a boss's own version of a sound effect: each boss design has its own voice
     * (see SoundSynth.bossSfx). A WAV file in resources/sounds still replaces the effect.
     */
    public void playBoss(Sfx sfx, int design) {

        if (!available || !soundOn) {
            return;
        }

        short[] data = customSfx[sfx.ordinal()] ? sfxData[sfx.ordinal()] : bossSound(sfx, design);

        if (data == null || data.length == 0) {
            return;
        }

        addVoice(data, sfx);
    }

    /** One boss's version of an effect. Each is built the first time it is needed, then kept. */
    private synchronized short[] bossSound(Sfx sfx, int design) {

        int key = Math.floorMod(design, Boss.DESIGN_COUNT) * 100 + sfx.ordinal();
        short[] data = bossData.get(key);

        if (data == null) {
            data = SoundSynth.bossSfx(sfx, design);
            bossData.put(key, data);
        }

        return data;
    }

    /** Adds a sound to the mix, unless too many copies of the same effect are already playing. */
    private void addVoice(short[] data, Sfx sfx) {

        synchronized (voices) {

            int same = 0;

            for (Voice v : voices) {
                if (v.sfx == sfx) {
                    same++;
                }
            }

            if (same < MAX_SAME_SOUND) {
                voices.add(new Voice(data, 1.0f, false, sfx));
            }
        }
    }

    /**
     * Switches the background music (does nothing if that track is already playing).
     * The old track fades out quickly under the new one, so there is never a hard cut.
     */
    public void setMusic(Track track) {

        if (track == wantedTrack) {
            return;
        }

        wantedTrack = track;
        applyMusic();
    }

    /**
     * Switches the music slowly: the old track fades out over fadeOut seconds, and the
     * new one starts startAfter seconds from now, fading in over fadeIn seconds.
     */
    public void transitionMusic(Track track, double fadeOut, double startAfter, double fadeIn) {

        synchronized (voices) {
            nextFadeOut = fadeOut;
            nextStartAfter = startAfter;
            nextFadeIn = fadeIn;
            wantedTrack = track;
            applyMusic();
            nextFadeOut = DEFAULT_FADE_OUT;
            nextStartAfter = DEFAULT_START_AFTER;
            nextFadeIn = DEFAULT_FADE_IN;
        }
    }

    /**
     * The bridge from the intro theme into the lobby's, played with the jump to
     * hyperspace (see SoundSynth.launchBridge). It is part of the music: it only plays
     * while the music is on, and it fades out if the music changes again.
     */
    public void playBridge() {

        if (!available || !musicOn || bridgeData == null || bridgeData.length == 0) {
            return;
        }

        synchronized (voices) {
            voices.add(new Voice(bridgeData, MUSIC_VOLUME, false, null));
        }
    }

    public void setSoundOn(boolean on) {
        soundOn = on;
    }

    public void setMusicOn(boolean on) {

        musicOn = on;
        applyMusic();
    }

    /** The track that is playing, or on its way in. */
    public Track wantedMusic() {
        return wantedTrack;
    }

    /** Dips the music to this level (1 = full) or brings it back, smoothly. */
    public void duckMusic(float level) {
        duckTarget = level;
    }

    // The looping hum of the place you are in (see setAmbience), or null
    private Voice ambienceVoice;
    private static final float AMBIENCE_VOLUME = 0.85f;
    private static final double AMBIENCE_FADE_IN = 1.5;
    private static final double AMBIENCE_FADE_OUT = 1.0;

    /**
     * The looping sound of the place you are in (the wormhole's hum), or null for none.
     * Called every frame: a new one fades in, an old one fades out, and if something faded
     * it out meanwhile (going back to the lobby, say) it comes back in. Sound off: none.
     */
    public void setAmbience(Sfx sfx) {

        if (!available || !soundOn) {
            sfx = null;
        }

        synchronized (voices) {

            boolean alive = ambienceVoice != null && ambienceVoice.target > 0f && voices.contains(ambienceVoice);
            if (alive && ambienceVoice.sfx == sfx) {
                return;
            }
            if (alive) {
                ambienceVoice.fadeOut(AMBIENCE_FADE_OUT);
            }
            ambienceVoice = null;

            short[] data = (sfx == null) ? null : sfxData[sfx.ordinal()];
            if (data != null && data.length > 0) {
                Voice v = new Voice(data, AMBIENCE_VOLUME, true, sfx);
                v.ambience = true;
                v.fadeIn(0, AMBIENCE_FADE_IN);
                voices.add(v);
                ambienceVoice = v;
            }
        }
    }

    /** The looping sound playing now (or fading in), or null. */
    public Sfx ambience() {
        synchronized (voices) {
            return (ambienceVoice != null && ambienceVoice.target > 0f && voices.contains(ambienceVoice)) ? ambienceVoice.sfx : null;
        }
    }

    /** Fades out the sound effects still ringing (not the music), over this many seconds. */
    public void fadeOutEffects(double seconds) {

        synchronized (voices) {
            for (Voice v : voices) {
                if (v.sfx != null) {
                    v.fadeOut(seconds);
                }
            }
        }
    }

    public boolean isSoundOn() {
        return soundOn;
    }

    public boolean isMusicOn() {
        return musicOn;
    }

    public boolean isAvailable() {
        return available;
    }

    /** Mutes everything, or turns everything back on. */
    public void toggleAll() {

        boolean turnOn = !(soundOn || musicOn);

        soundOn = turnOn;
        setMusicOn(turnOn);
    }

    // ===============================================================
    // MIXING
    // ===============================================================

    private void applyMusic() {

        synchronized (voices) {

            Track want = (available && musicOn) ? wantedTrack : Track.NONE;

            if (want == playingTrack) {
                return;
            }

            // The music that was playing fades out. If the wanted track is one of them (it is
            // still fading away), it simply comes back from where it has got to.
            Voice back = null;
            Iterator<Voice> it = voices.iterator();
            while (it.hasNext()) {
                Voice v = it.next();
                if (v.sfx != null) {
                    continue;
                }
                if (back == null && want != Track.NONE && v.track == want) {
                    back = v;
                    continue;
                }
                v.fadeOut(nextFadeOut);
                if (v.silent()) {                   // a track still waiting to start just goes
                    remember(v);
                    it.remove();
                }
            }
            playingTrack = want;

            if (back != null) {
                back.fadeBackIn(nextFadeIn);
                return;
            }

            short[] data = musicData[want.ordinal()];

            if (want != Track.NONE && data != null && data.length > 0) {
                Voice v = new Voice(data, MUSIC_VOLUME, true, null, want);
                if (mixed - leftAt[want.ordinal()] < RESUME_WINDOW * SoundSynth.RATE) {
                    v.pos = resumeAt[want.ordinal()];         // it was only just playing: carry on
                }
                v.fadeIn(nextStartAfter, nextFadeIn);
                voices.add(v);
            }
        }
    }

    /** Notes where a music track was as it goes, so it can carry on from there (see RESUME_WINDOW). */
    private void remember(Voice v) {
        if (v.track != null && v.pos > 0) {
            resumeAt[v.track.ordinal()] = v.pos % v.data.length;
            leftAt[v.track.ordinal()] = mixed;
        }
    }

    /** Mixes the next block of audio into "out". */
    void mix(short[] out) {

        float[] sum = new float[out.length];

        // The music's dip, sample by sample, so it never jumps
        float[] dip = new float[out.length];
        float duckStep = (float) (1.0 / (DUCK_SECONDS * SoundSynth.RATE));
        float duckTo = duckTarget;
        for (int i = 0; i < out.length; i++) {
            duck = (duck < duckTo) ? Math.min(duckTo, duck + duckStep) : Math.max(duckTo, duck - duckStep);
            dip[i] = duck;
        }

        synchronized (voices) {

            Iterator<Voice> it = voices.iterator();

            while (it.hasNext()) {

                Voice v = it.next();
                int i = 0;

                // Still waiting to start
                if (v.delay > 0) {
                    int wait = Math.min(v.delay, out.length);
                    v.delay -= wait;
                    i = wait;
                }

                while (i < out.length) {

                    if (v.pos >= v.data.length) {
                        if (v.loop) {
                            v.pos = 0;
                        } else {
                            break;
                        }
                    }

                    if (v.gain != v.target) {
                        v.gain = (v.gain < v.target) ? Math.min(v.target, v.gain + v.step)
                                                     : Math.max(v.target, v.gain - v.step);
                    }

                    // A smooth S-shaped fade: it starts and ends gently
                    float fade = (v.gain >= 1f) ? 1f : v.gain * v.gain * (3f - 2f * v.gain);
                    float level = (v.sfx == null || v.ambience) ? dip[i] : 1f;
                    sum[i++] += v.data[v.pos++] * v.volume * fade * level;
                }

                if ((!v.loop && v.pos >= v.data.length) || v.silent()) {
                    remember(v);
                    it.remove();
                }
            }

            mixed += out.length;
        }

        for (int i = 0; i < out.length; i++) {

            float x = sum[i] * MASTER_VOLUME;
            float magnitude = Math.abs(x);

            // Gentle limiter so lots of explosions at once don't distort
            if (magnitude > 24000f) {
                x = Math.signum(x) * (24000f + (magnitude - 24000f) * 0.25f);
            }

            out[i] = (short) Math.max(-32768, Math.min(32767, x));
        }
    }

    // ===============================================================
    // STARTUP
    // ===============================================================

    private void startAudioThread() {

        Thread thread = new Thread(() -> {

            try {

                AudioFormat format = new AudioFormat(SoundSynth.RATE, 16, 1, true, false);

                line = AudioSystem.getSourceDataLine(format);
                line.open(format, 3072);

                loadAll();

                line.start();
                available = true;
                applyMusic();

                short[] chunk = new short[CHUNK];
                byte[] bytes = new byte[CHUNK * 2];

                while (true) {

                    mix(chunk);

                    for (int i = 0; i < CHUNK; i++) {
                        bytes[i * 2] = (byte) (chunk[i] & 0xFF);
                        bytes[i * 2 + 1] = (byte) ((chunk[i] >> 8) & 0xFF);
                    }

                    line.write(bytes, 0, bytes.length);
                }

            } catch (Throwable e) {

                available = false;
                System.out.println("Sound is not available on this computer: " + e.getMessage());
            }

        }, "audio");

        thread.setDaemon(true);
        thread.start();
    }

    private void loadAll() {

        for (Sfx sfx : Sfx.values()) {
            String name = sfx.name().toLowerCase();
            customSfx[sfx.ordinal()] = new File(SOUND_FOLDER + name + ".wav").exists();
            sfxData[sfx.ordinal()] = loadSound(name, SoundSynth.sfx(sfx));
        }

        for (Track track : Track.values()) {
            if (track != Track.NONE) {
                musicData[track.ordinal()] = loadSound("music_" + track.name().toLowerCase(),
                                                       SoundSynth.music(track));
            }
        }

        bridgeData = loadSound("music_bridge", SoundSynth.launchBridge());
    }

    /** Uses resources/sounds/<name>.wav if it exists, otherwise the built-in sound. */
    private short[] loadSound(String name, short[] builtIn) {

        File file = new File(SOUND_FOLDER + name + ".wav");

        if (file.exists()) {
            try {
                short[] custom = readWav(file);

                if (custom.length > 0) {
                    return custom;
                }
            } catch (Exception e) {
                System.out.println("Could not read " + file.getPath() + ": " + e.getMessage());
            }
        }

        return builtIn;
    }

    /** Reads any normal WAV and converts it to our format (mono, 22050 Hz, 16-bit). */
    static short[] readWav(File file) throws Exception {

        try (AudioInputStream original = AudioSystem.getAudioInputStream(file)) {

            AudioFormat src = original.getFormat();
            int channels = src.getChannels();

            AudioFormat pcm = new AudioFormat(AudioFormat.Encoding.PCM_SIGNED,
                src.getSampleRate(), 16, channels, channels * 2, src.getSampleRate(), false);

            try (AudioInputStream converted = AudioSystem.getAudioInputStream(pcm, original)) {

                ByteArrayOutputStream all = new ByteArrayOutputStream();
                byte[] block = new byte[4096];
                int read;

                while ((read = converted.read(block)) > 0) {
                    all.write(block, 0, read);
                }

                byte[] bytes = all.toByteArray();
                int frames = bytes.length / (2 * channels);

                // Mix all channels down to mono
                float[] mono = new float[frames];

                for (int f = 0; f < frames; f++) {

                    float sum = 0;

                    for (int c = 0; c < channels; c++) {
                        int index = (f * channels + c) * 2;
                        sum += (short) ((bytes[index] & 0xFF) | (bytes[index + 1] << 8));
                    }

                    mono[f] = sum / channels;
                }

                // Resample to our sample rate
                double ratio = src.getSampleRate() / (double) SoundSynth.RATE;
                int outLength = (int) (frames / ratio);
                short[] out = new short[outLength];

                for (int i = 0; i < outLength; i++) {

                    double position = i * ratio;
                    int a = (int) position;
                    int b = Math.min(a + 1, frames - 1);
                    double fraction = position - a;

                    out[i] = (short) (mono[a] * (1 - fraction) + mono[b] * fraction);
                }

                return out;
            }
        }
    }
}
