package starlightrescue;

/**
 * Picks the music for what is on screen: the intro, the lobby, the upgrade station, each
 * mission and Level, a boss fight, or the planet you are on (see SoundManager for how it is played).
 */
final class MusicDirector {

    private final GamePanel game;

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
                track = SoundManager.Track.OPENING;   // the story pages, the wormhole flight and the ending
                break;

            default:
                track = SoundManager.Track.MENU;      // menus, settings, achievements, help
                break;
        }

        game.sound.setMusic(track);
    }
}
