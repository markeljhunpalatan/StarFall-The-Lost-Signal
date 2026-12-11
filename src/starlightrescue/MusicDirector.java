package starlightrescue;

/**
 * Picks the music for what is on screen: the intro, the lobby, the upgrade station, each
 * mission and Level, a boss fight, or the planet you are on (see SoundManager for how it is played).
 *
 * It also keeps the sound smooth from one screen to the next: each change of music blends
 * in its own way (see fadeFor), the music dips while the game is paused, and the sounds of
 * a run still ringing fade away when you go back to the lobby.
 */
final class MusicDirector {

    /** How quiet the music gets while paused (1 = full). */
    static final float PAUSED_LEVEL = 0.35f;

    private final GamePanel game;
    private GamePanel.GameState lastState;

    MusicDirector(GamePanel game) {
        this.game = game;
    }

    /**
     * The music for a battle. Adventure and Hardcore have their own tracks, and switch to the
     * boss fight track while a boss is on screen. LEVEL missions have one track for each
     * difficulty that plays the whole way through, boss included.
     */
    SoundManager.Track battleTrack() {

        if (game.planetLevel != null) {
            return planetTrack();
        }

        if (game.selectedMode == GamePanel.GameMode.ADVENTURE || game.selectedMode == GamePanel.GameMode.HARDCORE || game.selectedMode == GamePanel.GameMode.EXPEDITION) {

            if (game.boss != null) {
                return SoundManager.Track.BOSS_FIGHT;
            }

            if (game.selectedMode == GamePanel.GameMode.HARDCORE) {
                return SoundManager.Track.HARDCORE;
            }

            // Each Adventure mission has its own music (see Mission.CAMPAIGN)
            return (game.mission != null && game.mission.music != null) ? game.mission.music : SoundManager.Track.EARTH_DEFENSE;
        }

        switch (game.selectedDifficulty) {
            case EASY:     return SoundManager.Track.LEVEL_EASY;
            case MODERATE: return SoundManager.Track.LEVEL_MODERATE;
            default:       return SoundManager.Track.LEVEL_HARD;
        }
    }

    /** The music on a planet: its own for each kind of world, and the boss fight track while its monster is up. */
    SoundManager.Track planetTrack() {

        if (game.planetLevel.monster != null && game.planetLevel.monster.alive()) {
            return SoundManager.Track.BOSS_FIGHT;
        }

        switch (game.planetLevel.planet.biome) {
            case EMBER:   return SoundManager.Track.LEVEL_HARD;
            case FROST:   return SoundManager.Track.DEEP_SPACE;
            case VERDANT: return SoundManager.Track.EARTH_DEFENSE;
            case DUNE:    return SoundManager.Track.LEVEL_MODERATE;
            case CRYSTAL: return SoundManager.Track.WORMHOLE;
            default:      return SoundManager.Track.MOTHERSHIP;
        }
    }

    /**
     * How one piece of music gives way to the next, in seconds: {how long the old one takes
     * to fade out, when the new one starts, how long it takes to fade in}.
     */
    static double[] fadeFor(SoundManager.Track from, SoundManager.Track to) {

        if (to == SoundManager.Track.NONE) {
            return new double[]{1.6, 0, 0};             // the results: the music dies away under the fanfare
        }
        if (from == SoundManager.Track.NONE) {
            return new double[]{0, 0.2, 1.6};           // music coming back after the results (or at the start)
        }
        if (to == SoundManager.Track.BOSS_FIGHT) {
            return new double[]{0.7, 0.1, 0.5};         // a boss arrives: quick, but no jolt
        }
        if (from == SoundManager.Track.BOSS_FIGHT) {
            return new double[]{1.2, 0.4, 1.6};         // the boss is down: the mission's music returns where it left off
        }
        if (calm(from) || calm(to)) {
            return new double[]{1.4, 0.3, 1.8};         // into or out of the story, the intro and deep space: slowly
        }
        return new double[]{0.9, 0.15, 0.9};            // everything else: one melts into the other
    }

    private static boolean calm(SoundManager.Track t) {
        return t == SoundManager.Track.INTRO || t == SoundManager.Track.OPENING;
    }

    /** The lobby and its menus (and the title screen): where a run's leftover sounds are let go. */
    private static boolean isMenu(GamePanel.GameState s) {

        switch (s) {
            case OPENING:
            case LAUNCH:
            case MENU:
            case MODE_SELECT:
            case DIFFICULTY_SELECT:
            case SETTINGS:
            case CONTROLS:
            case INSTRUCTIONS:
            case ACHIEVEMENTS:
            case PROGRESS:
            case PAINT_SHOP:
            case UPGRADE:
                return true;
            default:
                return false;
        }
    }

    /** Picks the background music that fits what is on screen. */
    void updateMusic() {

        SoundManager.Track track;

        switch (game.currentState) {

            case PLAYING:
            case PAUSED:
            case TITLE_CARD:
            case PLANET:
            case TAKEOFF:
                track = battleTrack();
                break;

            case RADAR:
            case SCAN:
                track = SoundManager.Track.INTRO;     // the quiet of deep space
                break;

            case UPGRADE:
                // The upgrade station once a run has begun (before Level rounds, between
                // Expedition sectors) has its own theme, Drydock; the lobby's hangar keeps the lounge
                track = game.hangarFromMenu ? SoundManager.Track.MENU : SoundManager.Track.HANGAR;
                break;

            case OUTFIT:
                track = SoundManager.Track.HANGAR;    // the spaceman's outfitting during an Expedition
                break;

            case PROGRESS:
                track = (game.progressReturn == GamePanel.GameState.PAUSED) ? battleTrack() : SoundManager.Track.MENU;
                break;

            case PAINT_SHOP:
                track = SoundManager.Track.MENU;
                break;

            case MISSION_COMPLETE:
            case GAME_OVER:
                track = SoundManager.Track.NONE;
                break;

            case OPENING:
                track = SoundManager.Track.INTRO;     // the intro screen has its own theme (Deep Space)
                break;

            case LAUNCH:
                track = SoundManager.Track.MENU;      // already on its way in (see startLaunch)
                break;

            case STORY:
            case VICTORY:
            case WARP:
            case FINALE:
            case ASCENSION:
            case SHOWCASE:
                track = SoundManager.Track.OPENING;   // the story pages, the wormhole flight and the ending
                break;

            default:
                track = SoundManager.Track.MENU;      // menus, settings, achievements, help
                break;
        }

        // A change of music blends in the way that suits it
        SoundManager.Track playing = game.sound.wantedMusic();
        if (track != playing) {
            double[] f = fadeFor(playing, track);
            game.sound.transitionMusic(track, f[0], f[1], f[2]);
        }

        // Paused (or looking at the Quests from the pause menu): the music dips
        boolean paused = game.currentState == GamePanel.GameState.PAUSED
            || (game.currentState == GamePanel.GameState.PROGRESS && game.progressReturn == GamePanel.GameState.PAUSED);
        game.sound.duckMusic(paused ? PAUSED_LEVEL : 1f);

        // Back to the lobby from a run: whatever is still ringing (a siren, the fanfare) fades away
        if (lastState != null && lastState != game.currentState && isMenu(game.currentState) && !isMenu(lastState)) {
            game.sound.fadeOutEffects(0.4);
        }
        lastState = game.currentState;

        game.sound.setAmbience(ambience());
    }

    /**
     * The looping sound of the place you are in, under the music: the wormhole hums all
     * through its mission (dipping with the music while paused) and the flight through it.
     */
    SoundManager.Sfx ambience() {

        switch (game.currentState) {
            case TITLE_CARD:
            case PLAYING:
            case PAUSED:
                return (game.background.scene() == SpaceBackground.Scene.WORMHOLE) ? SoundManager.Sfx.WORMHOLE_HUM : null;
            case WARP:
                return SoundManager.Sfx.WORMHOLE_HUM;
            default:
                return null;
        }
    }
}
