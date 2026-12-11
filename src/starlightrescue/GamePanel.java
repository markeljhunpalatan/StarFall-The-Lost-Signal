package starlightrescue;

import javax.swing.JPanel;
import javax.swing.Timer;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.InputEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.Properties;
import java.util.Random;
import javax.imageio.ImageIO;

import starlightrescue.Achievements.Achievement;

/**
 * The heart of the game: it owns every game object, runs the game loop and
 * draws everything.
 *
 * Quick map of this file:
 *   1. Fields and setup
 *   2. Starting games, missions and story scenes
 *   3. Keyboard and mouse controls
 *   4. Game loop (updateGame and friends)
 *   5. Drawing (menus, HUD, overlays)
 */
public class GamePanel extends JPanel {

    // ===============================================================
    // 1. FIELDS AND SETUP
    // ===============================================================

    static final int SCREEN_WIDTH = 800;
    static final int SCREEN_HEIGHT = 600;

    /** The play field sits between the top HUD bar and the bottom HUD bar. */
    static final int PLAY_TOP = 66;
    static final int PLAY_BOTTOM = 540;

    static final int TICKS_PER_SECOND = 60;
    static final int START_LIVES = 4;
    static final int MAX_LIVES = 6;

    // Laser beam power-up (damage is per pulse; bosses take less)
    static final int LASER_TICKS = 10 * TICKS_PER_SECOND;   // how long the beam lasts
    static final int LASER_INTERVAL = 4;                    // ticks between beam pulses
    static final int LASER_DAMAGE = 8;                      // to each alien or rock it touches
    static final int LASER_BOSS_DAMAGE = 3;                 // to a boss
    static final int LASER_FLASH = 5;                       // how long a pulse stays on screen
    static final int LASER_BEAM_STEP = 6;                   // upgrades bought for each extra laser beam
    static final int MAX_LASER_BEAMS = 4;                   // most beams fired side by side
    static final int LASER_BEAM_SPACING = 14;               // pixels between the beams

    // How much damage the hired ally takes from each kind of hit
    static final int ALLY_CRASH_DAMAGE = 25;                // an alien rams it
    static final int ALLY_HIT_DAMAGE = 12;                  // an alien shot hits it
    static final int ALLY_ROCK_DAMAGE = 20;                 // an asteroid hits it
    static final int ALLY_METEOR_DAMAGE = 30;               // a meteor hits it

    // ADVENTURE twist: ticks between the aliens of an ambush wave
    static final int AMBUSH_SPACING = 50;

    // Laser cannon: built in once CANNONS is fully upgraded. Weaker and slower than the orb.
    static final int CANNON_BEAM_INTERVAL = 8;
    static final int CANNON_BEAM_DAMAGE = 4;
    static final int CANNON_BEAM_BOSS_DAMAGE = 2;

    // Exploding aliens: the blast reaches this far from the centre of the explosion
    static final int BLAST_RADIUS = 80;
    static final int BLAST_DAMAGE = 12;
    static final int CHAIN_FOR_ACHIEVEMENT = 3;   // one blast that destroys this many aliens unlocks an achievement

    // Full-power abilities (every upgrade track maxed): Q = nova blast, E = overdrive
    static final int NOVA_COOLDOWN = 30 * TICKS_PER_SECOND;
    static final int NOVA_DAMAGE = 10;             // kills scouts and weak aliens, leaves gunners and dashers wounded
    static final int NOVA_BOSS_DAMAGE = 30;
    static final int OVERDRIVE_TICKS = 6 * TICKS_PER_SECOND;
    static final int OVERDRIVE_COOLDOWN = 40 * TICKS_PER_SECOND;
    // Overdrive+ (a fully upgraded ship at the top level): it lasts longer, every kill recharges it
    // a second sooner, and the ship leaves a trail of fire that burns what touches it
    static final int OVERDRIVE_TOP_TICKS = 8 * TICKS_PER_SECOND;
    static final int OVERDRIVE_KILL_CHARGE = TICKS_PER_SECOND;
    static final int TRAIL_LIFE = 45;            // how long each blob of the trail burns, in ticks
    static final int TRAIL_DAMAGE = 3;           // what it does to an alien (or a boss) touching it, every 6 ticks

    static final int ENDURANCE_TICKS = 5 * 60 * TICKS_PER_SECOND;   // Hardcore achievement
    static final int TOAST_TICKS = 200;                              // how long an achievement pop-up stays

    /** Each mode keeps its own ship and wallet. The save file uses these as key prefixes. */
    static String profilePrefix(GameMode mode) {
        return mode.name().toLowerCase() + ".";
    }

    /** Where each LEVEL difficulty's own ship is saved, e.g. "level.easy.". */
    static String levelPrefix(Difficulty difficulty) {
        return "level." + difficulty.name().toLowerCase() + ".";
    }

    /** Scouts and Zig-zags start shooting once the mission is this far through (0.0 - 1.0). */

    static final int BANNER_TIME = 170;
    static final String SAVE_FILE = "savedata.properties";

    /** Tests can switch saving off with  -Dstarfall.nosave=true */
    static final boolean NO_SAVE = Boolean.getBoolean("starfall.nosave");

    /** In the save file once the opening story (Story.PROLOGUE) has been seen, so it plays only once. */
    static final String PROLOGUE_SEEN = "prologue_seen";

    enum GameState {
        OPENING,        // the title screen the game starts on
        LAUNCH,         // from the title screen to the lobby: the camera follows your ship up to the stars (see OpeningScreen)
        MENU,
        MODE_SELECT,
        DIFFICULTY_SELECT,
        SETTINGS,
        CONTROLS,       // Settings > CHANGE CONTROLS: pick your own keys (see Controls)
        INSTRUCTIONS,
        ACHIEVEMENTS,
        PROGRESS,       // the pilot level screen: the level bar and every quest (see ProgressScreen)
        PAINT_SHOP,     // a top-level ship's paint shop: hull paints, flames, shot colours and decals (see PaintShop)
        TITLE_CARD,     // before a run: what you are about to play, then it opens into the battle (see TitleCardScreen)
        STORY,
        UPGRADE,        // the hangar (from the menu) and the upgrade station (between fights)
        PLAYING,
        PAUSED,
        GAME_OVER,
        MISSION_COMPLETE,
        VICTORY,
        WARP,           // the flight through the wormhole, after the Wormhole mission (see WormholeWarp)
        FINALE,         // Expedition: they leave her planet together and find a wormhole (see ExpeditionFinale)
        TAKEOFF,        // Expedition: leaving a planet where she wasn't: his ship picks him up (see PlanetTakeoff)
        RADAR,          // Expedition: the deep-space radar finds three planets (see ExpeditionScreens)
        SCAN,           // Expedition: in orbit, scanning the planet for starships
        OUTFIT,         // Expedition: blaster upgrades and allies
        PLANET,         // Expedition: on foot, on the planet (see PlanetLevel)
        ASCENSION,      // the level 10 cinematic: plays once for each ship, and only Esc skips it (see Ascension)
        SHOWCASE        // the fully-upgraded cinematic, in the hangar: plays once for each ship, and only Esc skips it (see Showcase)
    }

    /**
     * The modes, and the pilot level each one opens at (your best level on any ship,
     * see pilotLevel). Adventure is open from the start; the rest unlock as you level up.
     */
    enum GameMode {
        HARDCORE("Hardcore", 5), ADVENTURE("Adventure", 1), LEVEL("Level", 2), EXPEDITION("Expedition", 3);

        final String title;
        final int unlockLevel;

        GameMode(String title, int unlockLevel) {
            this.title = title;
            this.unlockLevel = unlockLevel;
        }
    }

    /** Opens every mode whatever your level (for testing or showing the game): -Dstarfall.unlockall=true */
    static final boolean UNLOCK_ALL = Boolean.getBoolean("starfall.unlockall");

    /** The modes with a single ship each (LEVEL has one per difficulty, see levelProfiles). */
    static final GameMode[] SHIP_MODES = {GameMode.ADVENTURE, GameMode.HARDCORE, GameMode.EXPEDITION};

    /**
     * Every ship, in the order the lobby's arrows and the Quests screen's tabs show them:
     * Adventure, Hardcore, the Easy, Moderate and Hard Level ships, then the Expedition ship.
     */
    static final int SHIP_COUNT = 6;

    /** Where a ship comes in that order (difficulty only counts for LEVEL). */
    static int shipIndex(GameMode mode, Difficulty difficulty) {
        switch (mode) {
            case HARDCORE:   return 1;
            case LEVEL:      return 2 + difficulty.ordinal();
            case EXPEDITION: return 5;
            default:         return 0;
        }
    }

    /** The mode of the ship at this place in that order. */
    static GameMode shipModeAt(int index) {
        switch (index) {
            case 1:  return GameMode.HARDCORE;
            case 2:
            case 3:
            case 4:  return GameMode.LEVEL;
            case 5:  return GameMode.EXPEDITION;
            default: return GameMode.ADVENTURE;
        }
    }

    /** The Level difficulty of the ship at this place, or "otherwise" when it isn't a Level ship. */
    static Difficulty shipDifficultyAt(int index, Difficulty otherwise) {
        return (index >= 2 && index <= 4) ? Difficulty.values()[index - 2] : otherwise;
    }

    enum Difficulty {
        EASY, MODERATE, HARD
    }

    /**
     * How many aliens, ambush aliens and asteroids spawn, chosen on the Settings screen.
     * MANY spawns about 1.6 times as many as NORMAL, and FEW about 0.6 times as many.
     */
    enum SpawnRate {
        FEW(0.6), NORMAL(1.0), MANY(1.6);

        final double rate;

        SpawnRate(double rate) {
            this.rate = rate;
        }

        SpawnRate next() {
            return values()[(ordinal() + 1) % values().length];
        }

        SpawnRate previous() {
            return values()[(ordinal() + values().length - 1) % values().length];
        }
    }

    GameState currentState = GameState.OPENING;
    int openingStart = 0;                       // the frame the title screen began on (its animation starts from there)

    // The parts of the game, each in a class of its own (they share this panel's state)
    final transient MusicDirector music = new MusicDirector(this);
    final transient SaveGame saves = new SaveGame(this);
    final transient Progression progression = new Progression(this);
    final transient UpgradeStation station = new UpgradeStation(this);
    final transient SpacemanGear gear = new SpacemanGear(this);
    final transient LevelRounds rounds = new LevelRounds(this);
    final transient KeyboardInput keyboard = new KeyboardInput(this);
    final transient Navigation navigation = new Navigation(this);
    final transient Autopilot autopilot = new Autopilot(this);
    boolean autopilotOn = false;        // T: the AUTOPILOT flies the ship (once it is fitted, see Upgrades)
    final transient MouseInput mouse = new MouseInput(this);
    final transient ExpeditionFlow expeditionFlow = new ExpeditionFlow(this);
    final transient SpaceBattle battle = new SpaceBattle(this);
    final transient WeaponSystem weapons = new WeaponSystem(this);
    final transient AllyWing allyWing = new AllyWing(this);
    final transient QuickShop quickShop = new QuickShop(this);
    final transient PaintShop paintShop = new PaintShop(this);
    final transient BossRush bossRush = new BossRush(this);
    final transient Ascension ascension = new Ascension(this);      // the level 10 cinematic
    final transient Showcase showcase = new Showcase(this);         // the fully-upgraded cinematic
    final transient Bounties bounties = new Bounties(this);
    final transient SpawnDirector spawner = new SpawnDirector(this);
    final transient BossDirector bosses = new BossDirector(this);
    final transient Transitions transitions = new Transitions(this);   // the animation between screens
    final transient FlareDirector flares = new FlareDirector(this);     // solar flares in battle
    final transient NebulaDirector nebulae = new NebulaDirector(this);  // nebulae drifting through battle
    final transient WormholeSurges surges = new WormholeSurges(this);   // the wormhole's surges, in its mission

    GameMode selectedMode = GameMode.ADVENTURE;
    Difficulty selectedDifficulty = Difficulty.MODERATE;

    // Main-menu artwork and the button under the mouse
    BufferedImage menuBackground;
    Rectangle hoveredButton = null;

    // The keys (see Controls), what each key stroke runs, and the Controls screen
    final transient Controls controls = new Controls();
    Controls.Action rebindAction = null;        // waiting for a key for this action...
    int rebindSlot = 0;                         // ...in this slot (0 = key, 1 = alternate)
    String controlsMessage = null;              // what the last change did
    boolean controlsMessageGood = true;

    /** A little "+25" that floats up from where something happened. */
    static final class FloatingText {
        final String text;
        final Color color;
        double x;
        double y;
        int life = 60;

        FloatingText(String text, double x, double y, Color color) {
            this.text = text;
            this.x = x;
            this.y = y;
            this.color = color;
        }
    }

    /** Everything an undo in the hangar needs to put back. */
    static final class HangarState {
        final int[] levels;
        final int[] gear;           // the spaceman's blaster levels (see SpacemanGear)
        final int credits;
        final double[] parts;
        final int lives;
        final String label;

        HangarState(int[] levels, int[] gear, int credits, double[] parts, int lives, String label) {
            this.levels = levels;
            this.gear = gear;
            this.credits = credits;
            this.parts = parts;
            this.lives = lives;
            this.label = label;
        }
    }

    // Game objects
    final SpaceBackground background =
        new SpaceBackground(SCREEN_WIDTH, SCREEN_HEIGHT);

    Player player;
    Boss boss;
    final Boss storyBoss = new Boss(2, 100, "", 0);   // only used to draw story art
    final Player previewPlayer = new Player();        // the ship in the hangar and menu
    final transient HangarBay bay = new HangarBay();  // the ship's bay on the upgrade screen, with its robot arms
    final transient UpgradePreview preview = new UpgradePreview();   // point at an upgrade card: the bay shows what it does
    final ArrayList<Guardian> guardians = new ArrayList<>();

    final ArrayList<Bullet> bullets = new ArrayList<>();
    final ArrayList<Enemy> enemies = new ArrayList<>();
    final ArrayList<Enemy> pendingAliens = new ArrayList<>();
    final transient ArrayList<Enemy> bossEscortsWaiting = new ArrayList<>();  // a boss's escorts join once its entrance is over
    int bossFlash = 0;                  // the white flash as a boss arrives   // made this tick (jellets, drones): they join in next tick
    final ArrayList<BossBullet> enemyBullets = new ArrayList<>();
    final ArrayList<PowerUp> powerUps = new ArrayList<>();
    final ArrayList<Explosion> explosions = new ArrayList<>();
    final ArrayList<FrameEffect> effects = new ArrayList<>();   // picture bursts: impacts and explosions

    Timer gameTimer;
    int frame = 0;               // counts every tick (for blinking text)
    transient GameMode lockedMode = null;       // a locked mode card that was just clicked (it shakes)
    int lockedClickFrame = -1000;

    boolean shooting = false;

    // Score and lives
    int score = 0;
    int lives = START_LIVES;

    // Timers (all counted in game ticks, 60 ticks = about 1 second)
    int shotCooldown = 0;
    int spawnCooldown = 0;
    int damageCooldown = 0;      // invulnerable while > 0
    int rapidTimer = 0;          // rapid-fire time left (quick shop, power-up or overdrive)
    static final int RAPID_MIN_DELAY = 3;   // ticks: the fastest the guns can fire under rapid fire
    int shieldTimer = 0;         // shield power-up time left
    int bossDeathTimer = 0;      // boss explosion sequence
    int bossSupplyTimer = 0;     // next supply drop during a boss fight
    int bannerTimer = 0;
    int warningTimer = 0;
    int bossIncoming = 0;               // ticks until the next boss arrives: the alarm before it (see BossDirector)
    String bossIncomingName = "";
    static final int BOSS_ALARM_TICKS = 4 * TICKS_PER_SECOND;
    int radioTimer = 0;
    int pickupTimer = 0;
    int shakeTimer = 0;
    int gameOverTimer = 0;
    int deaths = 0;                     // counts each game over (the screen breaks each new ship apart once)

    // The game-over animation: the ship shatters, the signal drains away, "SIGNAL LOST"
    // glitches in, then the results slide up. The buttons work from GAMEOVER_READY on;
    // before that, Enter, R or a click skips straight to them.
    static final int GAMEOVER_READY = 120;

    // Upgrades and money.
    //   hangar   = your wallet and your ship. It is SAVED to disk.
    //   upgrades = the ship used in the current run (the hangar ship).
    // ADVENTURE, HARDCORE and EXPEDITION each have a profile, and so does every LEVEL
    // difficulty: Easy, Moderate and Hard each keep their own ship and credits, starting
    // from that difficulty's ship, at that difficulty's prices (see Mission.LEVELS).
    // The Expedition ship starts as a fitted-out ship too (see Expedition.newShip).
    // "hangar" is the profile in use right now.
    final EnumMap<GameMode, Upgrades> profiles = new EnumMap<>(GameMode.class);          // ADVENTURE, HARDCORE and EXPEDITION
    final EnumMap<Difficulty, Upgrades> levelProfiles = new EnumMap<>(Difficulty.class);  // EASY, MODERATE and HARD
    GameMode hangarMode = GameMode.ADVENTURE;     // which profile the hangar shows
    Difficulty hangarDifficulty = Difficulty.EASY;  // ... and which Level ship, when that is LEVEL
    Upgrades hangar;
    Upgrades upgrades;

    final Achievements achievements = new Achievements();
    final ArrayDeque<Achievement> toasts = new ArrayDeque<>();   // achievements waiting for their pop-up
    final transient Set<Achievement> newUnlocks = EnumSet.noneOf(Achievement.class);   // marked NEW until the achievements screen is left
    GameState lastState = GameState.OPENING;
    Achievement currentToast = null;
    int toastTimer = 0;

    // Wear and damage on the ship's parts (cannons, ammo feed, engines)
    final ShipParts parts = new ShipParts();
    double[] missionStartParts = parts.snapshot();

    int ammo = 36;
    int reloadTimer = 0;                // counts down while reloading
    int reloadTotal = 1;
    int emptyClickTimer = 0;
    int bossHitSoundTimer = 0;
    int bossReward = 0;                 // credits for the boss on screen
    int nextBossIndex = 0;              // which boss of the mission (or of this Level round) comes next

    // The launch from the title screen to the lobby, about 2.6 seconds. Your ship climbs
    // away (from CLIMB) and the camera tilts up after it, from the dawn over Earth to the
    // lobby's galaxy, as the title glides up to its place at the top (until ARRIVE). The
    // lobby's panels appear one by one like holograms (from ASSEMBLE), and the ship dives
    // back in (from RETURN) and settles on its stand (at LAND). Enter, Space or a click skips it.
    static final int LAUNCH_CLIMB = 4;
    static final int LAUNCH_ASSEMBLE = 66;
    static final int LAUNCH_ARRIVE = 84;
    static final int LAUNCH_RETURN = 98;
    static final int LAUNCH_LAND = 134;
    static final int LAUNCH_TICKS = 156;
    int launchTimer = 0;
    int launchFrame = 0;                // the frame Enter was pressed on (where the ship was then)

    // The title card before each run (a mission, a Level or Hardcore): about three and a half
    // seconds, the last part opening into the battle. Enter, Space or a click skips ahead.
    static final int CARD_TICKS = 210;
    static final int CARD_OUT = 36;
    int cardTimer = 0;

    // The pilot level screen: which ship it shows (0 Adventure, 1 Hardcore, 2 - 4 the Easy, Moderate
    // and Hard Level ships), and the screen BACK returns to (the main menu, or the pause screen)
    int progressShip = 0;
    GameState progressReturn = GameState.MENU;

    // LEVEL mode runs until the ship is destroyed, in rounds: a round is the level's aliens and
    // bosses, and each one after is faster and tougher (see completeLevelRound)
    int levelRound = 0;                 // 0 = the first round
    int roundStartKills = 0;            // aliens destroyed before this round began (a round counts its own from 0)
    boolean levelStationMidRun = false; // the station between rounds (not the one before a run)
    int boostCooldown = 0;              // SHIFT boost recharge (ENGINES MK II)

    // Laser beam power-up: while laserTimer runs, holding SPACE fires the beam instead of bullets
    int laserTimer = 0;                 // beam time left
    int laserFlash = 0;                 // the beam is drawn while this is above 0
    int laserSoundTimer = 0;            // stops the laser sound from playing on every pulse
    int cannonBeamSoundTimer = 0;       // the same, for the built-in laser cannon's beam
    int laserBeamCount = 1;             // how many beams the last pulse fired (for drawing)

    // The hired ally: at most one at a time, and it stays down once destroyed
    Ally ally = null;
    final transient ShopFx shopFx = new ShopFx();   // what the quick shop's purchases look like on the ship

    // Laser cannon (built in at full CANNONS): its own cooldown, and which colour the beam is
    int beamCooldown = 0;
    boolean laserFromCannon = false;

    // Full-power abilities
    int overdriveTimer = 0;             // overdrive is running (invulnerable)
    int novaCooldown = 0;
    int overdriveCooldown = 0;

    // Exploding aliens: the ones a blast has finished off, destroyed once the loops are done
    final ArrayList<Enemy> pendingKills = new ArrayList<>();
    double exploderAt = 2.0;            // progress at which exploding aliens start to appear
    boolean lifeLostThisMission = false;
    int explodersDestroyed = 0;         // for Bomb Squad (one run)
    int orbKills = 0;                   // aliens killed by the laser orb since it was picked up

    // ADVENTURE twist: the ambush wave
    boolean ambushSprung = false;       // the trap has gone off in this mission
    int ambushSpawnsLeft = 0;           // aliens still to come out of the trap
    int ambushWaveSize = 0;             // how many the trap held this mission (set by the spawn amount)
    int ambushSpawnCooldown = 0;        // ticks until the next one
    boolean finalWaveSprung = false;    // the last push near the end of a mission has started
    int finalWaveLeft = 0;              // aliens still to come in it
    int finalWaveCooldown = 0;          // ticks until the next one

    // Hangar / upgrade station
    String upgradeMessage = "";
    boolean upgradeMessageGood = true;
    int upgradeMessageTimer = 0;
    Runnable upgradeOnFinish;
    boolean hangarGear = false;         // the Expedition hangar shows the spaceman's gear instead of the ship
    boolean hangarFromMenu = false;     // true when opened from the main menu
    final ArrayDeque<HangarState> undoStack = new ArrayDeque<>();

    // Money earned in this run, and the quick shop that works during play
    int creditsEarned = 0;
    int aliensDestroyed = 0;
    int bossesDestroyed = 0;            // in this run (for the results)
    int xpEarned = 0;                   // the same
    int completeTimer = 0;              // ticks since MISSION COMPLETE came up (its results animate in)
    int quickBuyCooldown = 0;
    final int[] quickFlash = new int[Layout.QUICK_SLOTS.length];
    final int[] quickBought = new int[Layout.QUICK_SLOTS.length];     // how many of each item were bought this mission
    final int[] quickCooldown = new int[Layout.QUICK_SLOTS.length];   // ticks until each item can be bought again (see QuickShop)
    int dropCooldown = 0;                     // at most one alien power-up drop every few seconds
    int resetConfirmTimer = 0;
    int helpPage = 0;

    // Space hazards, floating text, and how hard the aliens are right now
    final ArrayList<Hazard> hazards = new ArrayList<>();
    final ArrayList<FloatingText> floatingTexts = new ArrayList<>();
    int asteroidTimer = 0;
    int meteorTimer = 0;
    int asteroidsSpawned = 0;                // asteroids spawned this run (for the tests)
    static final int MIN_ASTEROID_INTERVAL = 12;   // frames: the fastest asteroids can come, even on MANY
    int asteroidEvery = 0;
    int meteorEvery = 0;
    double hazardsFrom = 0.2;
    double baseSpeed = 1.0;
    double speedRamp = 0.3;

    // Boss guardians (HARDCORE) and special-move warnings
    int guardianCount = 0;
    int guardianRespawn = 0;
    boolean guardiansDeployed = false;
    String moveWarning = "";
    int moveWarningTimer = 0;

    // Alerts about damaged parts, and the red flash when you are hit
    String systemAlert = "";
    int systemAlertTimer = 0;
    int hurtFlash = 0;

    final SoundManager sound = SoundManager.get();
    final Screens screens = new Screens(this);

    // Expedition mode (see Expedition, PlanetLevel and ExpeditionScreens)
    transient Expedition expedition;                // the search in progress, or null
    final transient Blaster blaster = new Blaster(); // the pilot's blaster on foot (saved with the rest)
    transient PlanetLevel planetLevel;              // the planet you are on, or null
    final transient ExpeditionScreens expeditionScreens = new ExpeditionScreens(this);
    int scanTimer = 0;
    int planetEndTimer = 0;
    boolean planetRewarded = false;
    int pointerX = -1;                              // where the mouse is on the picture (-1 once it leaves the window)
    int pointerY = -1;
    int planetMouseX = 400;                         // where the mouse is on the picture (to aim the blaster)
    int planetMouseY = 300;
    transient GameState outfitReturn = GameState.RADAR;
    transient GameState pausedFrom = GameState.PLAYING;

    // Enemy spawning
    int baseEnemySpawnInterval = 90;
    int currentEnemySpawnInterval = 90;
    static final int MIN_SPAWN_INTERVAL = 8;     // frames: the fastest aliens can come, even on MANY

    // At the top player level (LV 10) the game is harder. It is decided when a mission starts.
    static final double MAX_LEVEL_SPAWN_BOOST = 1.25;   // 25% more aliens, ambush aliens and asteroids
    static final double MAX_LEVEL_SPEED_BOOST = 1.15;   // 15% faster aliens and asteroids
    static final double MAX_LEVEL_BOSS_HEALTH = 1.3;    // 30% more hits to beat a boss

    // Each LEVEL round after the first (r = rounds cleared):
    static final double ROUND_SPEED = 0.10;         // aliens 10% faster per round ...
    static final double ROUND_SPEED_MAX = 0.8;      // ... up to 80% faster
    static final double ROUND_AGGRESSION = 0.10;    // they shoot more each round, up to +0.6
    static final double ROUND_AGGRESSION_MAX = 0.6;
    static final double ROUND_TOUGHNESS = 0.12;     // 12% more health per round, up to double
    static final double ROUND_TOUGHNESS_MAX = 1.0;
    static final double ROUND_SPAWN = 0.08;         // they come 8% sooner per round, down to half the gap
    static final double ROUND_BOSS_HEALTH = 0.4;    // bosses come back with 40% more health per round

    // Every mode is a little gentler than the numbers above and in Mission make it (the planets too)
    static final double EASE_SPAWN = 1.15;          // regular aliens come 15% less often
    static final double EASE_SPEED = 0.93;          // and fly 7% slower
    static final double EASE_AGGRESSION = 0.88;     // they shoot a little less often
    static final double EASE_TOUGHNESS = 0.88;      // and have a little less health
    static final double EASE_BOSS_HEALTH = 0.85;    // bosses have 15% less health

    // Enemy shots fly faster the longer a game goes on (see SpawnDirector.shotPace)
    static final double SHOT_PACE_PER_MINUTE = 0.05;    // 5% faster for each minute of the battle
    static final double SHOT_PACE_PER_STAGE = 0.03;     // 3% for each boss beaten, mission, round or sector reached
    static final double SHOT_PACE_MAX = 0.4;            // up to 40% faster
    static final double SHOT_TOP_SPEED = 8.0;           // but never past 8 px a tick (the Watcher's bolt, already faster, stays as it is)
    int shotPaceStep = -1;                              // the last +10% step announced (-1 = not yet this battle)
    boolean bossFightClean = true;                      // no life lost since the boss on screen arrived (see Bounties)
    boolean maxLevelRun = false;                        // this mission is at the top player level
    double bossPower = 0.5;                             // the ship's power when the current boss arrived
    SpawnRate spawnRate = SpawnRate.NORMAL;      // how many aliens, ambush aliens and asteroids spawn (Settings)
    int enemiesSpawned = 0;                      // aliens spawned this run (for the tests)
    double zigzagAt = 0.4;
    double gunnerAt = 2.0;
    double diverAt = 2.0;
    double looperAt = 2.0;
    double dasherAt = 2.0;

    // Hardcore progression and boss encounters
    int hardcoreTicks = 0;
    int hardcoreBossesDefeated = 0;
    int enemiesSinceBoss = 0;
    int bossSpawnThreshold = 20;

    // Mission system (ADVENTURE uses the Mission objects, LEVEL uses plain numbers)
    Mission mission = null;
    int missionIndex = 0;
    int missionNumber = 1;
    int enemiesDefeated = 0;
    int missionTarget = 10;
    int missionTicks = 0;
    int missionStartScore = 0;
    int nextRadio = 0;
    String missionName = "";
    String missionSummary = "";

    // On-screen messages
    String bannerTitle = "";
    String bannerSubtitle = "";
    String radioSpeaker = "";
    String radioText = "";
    String pickupText = "";

    // Story scenes
    Story.Page[] storyPages;
    int storyPageIndex = 0;
    double storyChars = 0;
    Runnable storyOnFinish;

    // Save data: best scores, wallet, upgrades and sound settings
    final Properties saveData = new Properties();
    boolean newHighScore = false;

    final Random random = new Random();

    GamePanel() {

        setPreferredSize(
            new Dimension(SCREEN_WIDTH, SCREEN_HEIGHT)
        );

        setBackground(Color.BLACK);
        setFocusable(true);

        for (GameMode mode : SHIP_MODES) {
            profiles.put(mode, (mode == GameMode.EXPEDITION) ? Expedition.newShip() : new Upgrades());
        }

        bay.setSound(sound::play);              // the hangar's robot arms are heard at work

        for (Difficulty difficulty : Difficulty.values()) {
            levelProfiles.put(difficulty, Mission.LEVELS[difficulty.ordinal()].newLevelShip());
        }

        hangar = profiles.get(GameMode.ADVENTURE);
        upgrades = hangar;

        saves.loadSaveData();
        loadMenuBackground();

        // The lobby's galaxy and the Earth are made in the background while the intro
        // plays, so the lobby and the first run never wait for them
        Thread galaxy = new Thread(() -> {
            LobbyBackdrop.prepare();
            PlanetArt.prepare();
            SkyArt.prepare();
        }, "lobby-galaxy");
        galaxy.setDaemon(true);
        galaxy.start();
        initializeGameObjects();
        openGame();

        keyboard.setupControls();
        keyboard.listenForRebinds();
        mouse.setupMouseControls();

        gameTimer = new Timer(16, e -> step());
        gameTimer.start();

        // Save the wallet and ship when the window is closed
        Runtime.getRuntime().addShutdownHook(new Thread(saves::saveProgress));

    }

    /** One tick of the whole game. The Swing timer calls this about 60 times a second. */
    void step() {

        frame++;

        if (currentState != GameState.PAUSED) {

            background.update();
            battle.updateExplosions();

            if (currentState == GameState.UPGRADE || currentState == GameState.MENU || currentState == GameState.LAUNCH
                || currentState == GameState.PAINT_SHOP) {
                previewPlayer.animate();            // its engines flicker (in the launch too, as it flies to the lobby)
            }
            if (currentState == GameState.PAINT_SHOP) {
                paintShop.update();
            }

            if (currentState == GameState.UPGRADE) {
                bay.update();                       // the robot arms in the ship's bay
                preview.update(UpgradePreview.cardAt(pointerX, pointerY, gear.showing()), hangar,
                               bay.busy(), HangarBay.BAY_BOTTOM - bay.getTop());
            }

            // While a transition is still covering the old screen, the new one waits (see Transitions)
            if (!transitions.covering()) {

                if (currentState == GameState.STORY) {
                    storyChars += 0.9;
                } else if (currentState == GameState.TITLE_CARD) {
                    updateTitleCard();
                } else if (currentState == GameState.LAUNCH) {
                    updateLaunch();
                } else if (currentState == GameState.PLAYING) {
                    battle.updateGame();
                } else if (currentState == GameState.WARP) {
                    updateWarp();
                } else if (currentState == GameState.ASCENSION) {
                    ascension.update();
                } else if (currentState == GameState.SHOWCASE) {
                    showcase.update();
                } else if (currentState == GameState.FINALE) {
                    expeditionFlow.updateFinale();
                } else if (currentState == GameState.TAKEOFF) {
                    expeditionFlow.updateTakeoff();
                } else if (currentState == GameState.PLANET) {
                    expeditionFlow.updatePlanet();
                } else if (currentState == GameState.SCAN) {
                    expeditionFlow.updateScan();
                } else if (currentState == GameState.GAME_OVER) {
                    gameOverTimer++;
                } else if (currentState == GameState.MISSION_COMPLETE) {
                    completeTimer++;
                }
                ascension.watchForCalm();       // a ship that reached level 10 in the battle just ended plays its cinematic
                showcase.watchHangar();         // a ship whose last upgrade has just been fitted plays its cinematic
            }

            if (upgradeMessageTimer > 0) {
                upgradeMessageTimer--;
            }

            if (resetConfirmTimer > 0) {
                resetConfirmTimer--;
            }

            // Achievement pop-ups play one after another, each with a chime (one that comes up as a
            // cinematic starts waits for it to end: see AchievementsScreen.drawAchievementToast)
            if (filmPlaying()) {
                // held
            } else if (toastTimer > 0) {
                toastTimer--;
            } else if (!toasts.isEmpty()) {
                currentToast = toasts.poll();
                toastTimer = TOAST_TICKS;
                sound.play(SoundManager.Sfx.UPGRADE);
            }

            // Medals stay marked NEW until the achievements screen has been seen and left
            if (lastState == GameState.ACHIEVEMENTS && currentState != GameState.ACHIEVEMENTS) {
                newUnlocks.clear();
            }
            lastState = currentState;
        }

        music.updateMusic();
        repaint();
    }

    // ===============================================================
    // 2. STARTING GAMES, MISSIONS AND STORY SCENES
    // ===============================================================

    void initializeGameObjects() {

        player = new Player();

        bullets.clear();
        enemies.clear();
        pendingAliens.clear();
        enemyBullets.clear();
        powerUps.clear();
        explosions.clear();
        effects.clear();
        boss = null;

        hardcoreTicks = 0;
        hardcoreBossesDefeated = 0;
        enemiesSinceBoss = 0;
        bossSpawnThreshold = 20;
        bossRush.active = false;            // (BossRush.start switches it back on)

        score = 0;
        lives = START_LIVES;

        upgrades = hangar;
        parts.reset();
        missionStartParts = parts.snapshot();
        refreshPlayerLoadout();
        emptyClickTimer = 0;
        bossHitSoundTimer = 0;
        boostCooldown = 0;
        resetRunExtras();

        hazards.clear();
        guardians.clear();
        floatingTexts.clear();
        creditsEarned = 0;
        aliensDestroyed = 0;
        bossesDestroyed = 0;
        xpEarned = 0;
        quickBuyCooldown = 0;
        java.util.Arrays.fill(quickBought, 0);
        java.util.Arrays.fill(quickCooldown, 0);
        flares.reset();
        nebulae.reset();
        surges.reset();
        asteroidTimer = 0;
        meteorTimer = 0;
        asteroidEvery = 0;
        meteorEvery = 0;
        baseSpeed = 1.0;
        speedRamp = 0.3;
        diverAt = 2.0;
        looperAt = 2.0;
        dasherAt = 2.0;
        exploderAt = 2.0;
        guardianCount = 0;
        guardianRespawn = 0;
        moveWarningTimer = 0;
        systemAlertTimer = 0;
        hurtFlash = 0;

        shotCooldown = 0;
        spawnCooldown = 0;
        damageCooldown = 0;
        rapidTimer = 0;
        shieldTimer = 0;
        bossDeathTimer = 0;
        bossSupplyTimer = 0;
        bannerTimer = 0;
        warningTimer = 0;
        bossIncoming = 0;
        bossFlash = 0;
        bossEscortsWaiting.clear();
        radioTimer = 0;
        pickupTimer = 0;
        shakeTimer = 0;
        gameOverTimer = 0;

        shooting = false;
        newHighScore = false;

        mission = null;
        missionIndex = 0;
        missionNumber = 1;
        enemiesDefeated = 0;
        missionTarget = 10;
        missionTicks = 0;
        missionStartScore = 0;
        nextRadio = 0;
        nextBossIndex = 0;
        missionName = "";
        missionSummary = "";

        background.setScene(SpaceBackground.Scene.DEFAULT);

    }

    /** The laser, the hired ally, the abilities and the ambush last only for one mission or run. */
    void resetRunExtras() {

        laserTimer = 0;
        laserFlash = 0;
        laserSoundTimer = 0;
        cannonBeamSoundTimer = 0;
        ally = null;
        shopFx.clear();

        beamCooldown = 0;
        laserFromCannon = false;
        overdriveTimer = 0;
        novaCooldown = 0;
        overdriveCooldown = 0;
        pendingKills.clear();
        lifeLostThisMission = false;
        explodersDestroyed = 0;
        orbKills = 0;

        lanceCharge = 0;
        lanceFlash = 0;
        lightning.clear();
        overdriveTrail.clear();
        autopilot.reset();
        shotPaceStep = -1;

        ambushSprung = false;
        ambushSpawnsLeft = 0;
        ambushWaveSize = 0;
        ambushSpawnCooldown = 0;
        finalWaveSprung = false;
        finalWaveLeft = 0;
        finalWaveCooldown = 0;
    }

    /** The ship and wallet of a mode (for LEVEL, of one difficulty). */
    Upgrades profileFor(GameMode mode, Difficulty difficulty) {
        return (mode == GameMode.LEVEL) ? levelProfiles.get(difficulty) : profiles.get(mode);
    }

    /** True while a cinematic is playing (level 10, or fully upgraded): keys and clicks do nothing, but Esc skips it. */
    boolean filmPlaying() {
        return ascension.playing() || showcase.playing();
    }

    /** Esc during a cinematic: it ends there (it still counts as played). */
    void skipFilm() {
        if (ascension.playing()) {
            ascension.skip();
        } else if (showcase.playing()) {
            showcase.skip();
        }
    }

    /** The name of the ship the hangar shows, e.g. "Adventure" or "Easy level". */
    String shipName() {
        return (hangarMode == GameMode.LEVEL)
            ? capitalizeName(hangarDifficulty.name()) + " level"
            : capitalizeName(hangarMode.name());
    }

    private static String capitalizeName(String name) {
        return name.charAt(0) + name.substring(1).toLowerCase();
    }

    // ---------- The opening story and the title screen ----------

    /**
     * The game opens on the title screen. The very first time (and again after the progress
     * is reset, which clears the save), the opening story plays before it.
     */
    void openGame() {
        if (prologueSeen()) {
            showTitleScreen();
        } else {
            showStory(Story.PROLOGUE, this::finishPrologue);
        }
    }

    /**
     * True once the opening story has been seen (or skipped). Tests, which don't save, skip
     * it too, unless they start with  -Dstarfall.prologue=true
     */
    boolean prologueSeen() {
        return "yes".equals(saveData.getProperty(PROLOGUE_SEEN))
            || (NO_SAVE && !Boolean.getBoolean("starfall.prologue"));
    }

    /** The opening story is over (or skipped): it won't play again, and the title screen rises. */
    void finishPrologue() {
        saveData.setProperty(PROLOGUE_SEEN, "yes");
        saves.saveProgress();
        showTitleScreen();
    }

    /** The title screen, starting from its beginning (it fades up from black). */
    void showTitleScreen() {
        openingStart = frame;
        background.setScene(SpaceBackground.Scene.DEFAULT);
        currentState = GameState.OPENING;
    }

    // ---------- The launch from the title screen to the lobby ----------

    void startLaunch() {
        launchTimer = 0;
        launchFrame = frame;
        currentState = GameState.LAUNCH;

        // The music goes with the ship: the intro theme drifts away as it climbs, a bridge
        // swells up as the camera reaches the galaxy, and the lobby's theme fades in
        double arrive = LAUNCH_ARRIVE / (double) TICKS_PER_SECOND;
        sound.transitionMusic(SoundManager.Track.MENU, 1.4, arrive, 2.8);
        sound.playBridge();
    }

    void updateLaunch() {

        launchTimer++;

        if (launchTimer == LAUNCH_CLIMB || launchTimer == LAUNCH_RETURN) {
            sound.play(SoundManager.Sfx.BOOST);         // the engines: climbing away, then diving back in
        } else if (launchTimer == LAUNCH_LAND) {
            sound.play(SoundManager.Sfx.BAY_CLUNK);     // the stand's clamps take hold
        }

        if (launchTimer >= LAUNCH_TICKS) {
            currentState = GameState.MENU;
        }
    }

    // ---------- The title card before a run ----------

    /** Shows what you are about to play. The battle is ready behind it and waits until it opens. */
    void showTitleCard() {

        cardTimer = 0;
        bannerTimer = 0;            // the card says it all: no banner over the battle as well
        shooting = false;

        // A ship flown at the top level for the first time plays the level 10 cinematic first
        if (ascension.due()) {
            ascension.start(GameState.TITLE_CARD);
            return;
        }
        currentState = GameState.TITLE_CARD;
    }

    /** One frame of the card. When it has finished opening, the battle begins. */
    void updateTitleCard() {

        cardTimer++;

        if (cardTimer >= CARD_TICKS) {
            currentState = GameState.PLAYING;
        }
    }

    /** Enter, Space or a click: skip straight to the card opening into the battle. */
    void skipTitleCard() {

        if (cardTimer < CARD_TICKS - CARD_OUT) {
            cardTimer = CARD_TICKS - CARD_OUT - 1;
        }
    }

    /**
     * Each mode's sky in battle (see SkyArt): landmarks to see on the Adventure missions,
     * the band of the galaxy in Hardcore, and clouds of glowing gas in Level mode and on
     * Expedition flights (in the colours of the planet you left).
     */
    SkyArt.Style battleSky() {
        switch (selectedMode) {
            case ADVENTURE: return SkyArt.Style.LANDMARKS;
            case HARDCORE:  return SkyArt.Style.GALAXY;
            default:        return SkyArt.Style.NEBULA;
        }
    }

    void startGame(GameMode mode, Difficulty difficulty) {

        if (mode == GameMode.EXPEDITION) {
            expeditionFlow.startExpedition(true);
            return;
        }

        selectedMode = mode;
        selectedDifficulty = difficulty;
        station.setHangarShip(mode, difficulty);

        initializeGameObjects();

        if (mode == GameMode.ADVENTURE) {

            adventureFoundHer = true;

            // Story intro first, then Mission 1
            showStory(Story.INTRO, () -> startMission(0));
            return;
        }

        if (mode == GameMode.LEVEL) {

            // Each difficulty is its own Mission (see Mission.LEVELS)
            beginMission(Mission.LEVELS[difficulty.ordinal()], 0);
            return;
        }

        // HARDCORE: endless survival, a boss every few kills
        missionName = "ENDLESS SURVIVAL";
        missionTarget = Integer.MAX_VALUE;

        baseEnemySpawnInterval = 95;
        currentEnemySpawnInterval = baseEnemySpawnInterval;
        // Over time: more alien types, more asteroids and meteors, faster aliens
        zigzagAt = 0.12;
        gunnerAt = 0.30;
        diverAt = 0.45;
        looperAt = 0.60;
        dasherAt = 0.80;

        asteroidEvery = 480;
        meteorEvery = 1100;
        hazardsFrom = 0.15;
        asteroidTimer = 600;
        meteorTimer = 1500;
        exploderAt = 0.35;

        bannerTitle = "HARDCORE";
        bannerSubtitle = "SURVIVE AS LONG AS YOU CAN";
        background.setSky(battleSky());
        bannerTimer = BANNER_TIME;
        spawnCooldown = 120;

        refreshPlayerLoadout();

        showTitleCard();
        requestFocusInWindow();
    }

    /** Begins one mission of the ADVENTURE campaign (index 0 = Mission 1). */
    void startMission(int index) {

        missionIndex = index;
        missionNumber = index + 1;

        beginMission(Mission.CAMPAIGN[index], index);
    }

    /** Starts any Mission: a campaign mission or one of the LEVEL difficulties. */
    void beginMission(Mission m, int index) {

        mission = m;

        // You fly the ship you built: the campaign's, or this LEVEL difficulty's own ship.
        // A Level run always starts with every part at 100%.
        upgrades = hangar;
        if (m.preset != null) {
            parts.reset();
        }

        // A retry puts the ship parts back the way they were when the mission began
        missionStartParts = parts.snapshot();

        missionName = m.name;
        missionTarget = (m.objective == Mission.Objective.KILLS) ? m.target : 0;
        enemiesDefeated = 0;
        missionTicks = 0;
        missionSummary = "";
        nextBossIndex = 0;
        levelRound = 0;
        roundStartKills = 0;
        nextRadio = 0;

        zigzagAt = m.zigzagAt;
        gunnerAt = m.gunnerAt;
        diverAt = m.diverAt;
        looperAt = m.looperAt;
        dasherAt = m.dasherAt;
        exploderAt = m.exploderAt;

        asteroidEvery = m.asteroidEvery;
        meteorEvery = m.meteorEvery;
        hazardsFrom = m.hazardsFrom;
        asteroidTimer = m.asteroidEvery;
        meteorTimer = m.meteorEvery;
        baseSpeed = m.baseSpeed;
        speedRamp = m.speedRamp;
        baseEnemySpawnInterval = m.spawnInterval;
        currentEnemySpawnInterval = m.spawnInterval;

        player = new Player();
        bullets.clear();
        enemies.clear();
        pendingAliens.clear();
        enemyBullets.clear();
        powerUps.clear();
        hazards.clear();
        guardians.clear();
        floatingTexts.clear();
        creditsEarned = 0;
        aliensDestroyed = 0;
        bossesDestroyed = 0;
        xpEarned = 0;
        java.util.Arrays.fill(quickBought, 0);
        java.util.Arrays.fill(quickCooldown, 0);
        flares.reset();
        nebulae.reset();
        surges.reset();
        guardianCount = 0;
        boostCooldown = 0;
        resetRunExtras();
        moveWarningTimer = 0;
        systemAlertTimer = 0;
        hurtFlash = 0;
        boss = null;

        // 4 lives, plus 1 per hull upgrade, plus a bonus life after the first campaign mission
        int bonus = (selectedMode == GameMode.ADVENTURE && index > 0) ? 1 : 0;
        lives = Math.min(MAX_LIVES,
                         Math.max(lives, START_LIVES + upgrades.getHullLevel()) + bonus);

        missionStartScore = score;

        shotCooldown = 0;
        damageCooldown = 0;
        rapidTimer = 0;
        shieldTimer = 0;
        bossDeathTimer = 0;
        warningTimer = 0;
        bossIncoming = 0;
        bossFlash = 0;
        bossEscortsWaiting.clear();
        radioTimer = 0;
        pickupTimer = 0;
        shakeTimer = 0;
        gameOverTimer = 0;
        emptyClickTimer = 0;
        spawnCooldown = 150;           // a short breather while the banner shows

        shooting = false;
        newHighScore = false;

        refreshPlayerLoadout();

        // At the top player level the game is harder for the whole mission
        maxLevelRun = upgrades.playerLevel() >= Upgrades.MAX_PLAYER_LEVEL;
        String harder = maxLevelRun ? "  ·  MAX LEVEL: HARDER" : "";

        if (selectedMode == GameMode.ADVENTURE) {
            bannerTitle = "MISSION " + missionNumber;
            bannerSubtitle = m.name + harder;
        } else {
            bannerTitle = m.name;
            bannerSubtitle = describeGoal(m) + harder;
        }

        bannerTimer = BANNER_TIME;

        background.setScene(m.scene);
        background.setSky(battleSky());

        showTitleCard();
        requestFocusInWindow();
    }

    String describeGoal(Mission m) {

        // A LEVEL run is endless: it goes on in rounds until the ship is destroyed
        if (m.preset != null) {
            return "ENDLESS: SURVIVE AS LONG AS YOU CAN";
        }

        String text = "DESTROY " + m.target + " ALIENS";

        if (m.bosses.size() == 1) {
            text += " AND A BOSS";
        } else if (m.bosses.size() > 1) {
            text += " AND " + m.bosses.size() + " BOSSES";
        }

        return text;
    }

    /** Gives the ship its current upgrades and a full magazine. */
    void refreshPlayerLoadout() {

        player.setLoadout(upgrades);
        ammo = upgrades.getAmmoMax();
        reloadTimer = 0;
    }

    /** What happens after "GAME OVER": retry the mission, or restart the mode. */
    void retry() {

        if (bossRush.active) {
            explosions.clear();
            effects.clear();
            bossRush.restart();
            return;
        }

        if (selectedMode == GameMode.EXPEDITION) {
            explosions.clear();
            effects.clear();
            expeditionFlow.startExpedition(false);             // a new expedition (the story only plays the first time)
            return;
        }

        if (selectedMode == GameMode.ADVENTURE && mission != null) {

            // Money you earned is yours to keep. The score and the ship's parts
            // go back to how they were when the mission began.
            score = missionStartScore;
            lives = START_LIVES;
            parts.restore(missionStartParts);
            explosions.clear();
            effects.clear();
        effects.clear();
            startMission(missionIndex);

        } else {

            startGame(selectedMode, selectedDifficulty);
        }
    }

    /** Called when the player presses ENTER on the MISSION COMPLETE screen. */
    void continueAfterMission() {

        if (bossRush.active) {
            explosions.clear();
            effects.clear();
            bossRush.restart();                 // FLY IT AGAIN (MAIN MENU is the other button)
            return;
        }

        if (selectedMode == GameMode.EXPEDITION && expedition != null && expedition.current != null) {
            expedition.aliensDestroyed += aliensDestroyed;
            expedition.creditsEarned += creditsEarned;
            expeditionFlow.startScan();
            return;
        }

        if (selectedMode == GameMode.ADVENTURE && mission != null) {

            final int finished = missionIndex;

            // The mothership falls and he finds her pod... but she may not be in it
            if (finished == 2) {
                adventureFoundHer = random.nextInt(100) >= herMissingChance;
            }
            final Story.Page[] pages = Story.afterMission(finished, adventureFoundHer);

            // After the last mission: the flight through the wormhole first, then the ending
            if (finished + 1 >= Mission.CAMPAIGN.length) {
                startWarp(() -> showStory(pages, this::showVictory), 0,
                          adventureFoundHer ? WormholeWarp.Passenger.POD : WormholeWarp.Passenger.ALONE);
                return;
            }

            showStory(pages, () -> {
                if (finished + 1 < Mission.CAMPAIGN.length) {
                    final int next = finished + 1;
                    station.openUpgradeStation(() -> startMission(next), false);
                } else {
                    showVictory();
                }
            });

        } else {

            returnToMenu();
        }
    }

    // ---------- The flight through the wormhole ----------

    int warpTick = 0;
    transient Runnable warpOnFinish;
    transient WormholeWarp.Passenger warpPassenger = WormholeWarp.Passenger.POD;

    // ADVENTURE: whether she was in the pod when the mothership fell. Most of the time she
    // is; herMissingChance percent of the time the pod is empty, and he goes home alone.
    boolean adventureFoundHer = true;
    int herMissingChance = 30;

    /** Plays the flight through the wormhole (see WormholeWarp), towing her pod, then runs onFinish. */
    void startWarp(Runnable onFinish) {
        startWarp(onFinish, 0, WormholeWarp.Passenger.POD);
    }

    /** The flight through the wormhole from a tick (0 = from the start), with whoever is with him. */
    void startWarp(Runnable onFinish, int fromTick, WormholeWarp.Passenger who) {

        previewPlayer.setLoadout(hangar);       // the ship you flew
        warpTick = fromTick;
        warpPassenger = who;
        warpOnFinish = onFinish;
        shooting = false;
        currentState = GameState.WARP;
        sound.play(fromTick > 0 ? SoundManager.Sfx.BOOST : SoundManager.Sfx.CHARGE);
    }

    void updateWarp() {

        warpTick++;
        previewPlayer.animate();

        if (warpTick == WormholeWarp.APPROACH_END - 80) {
            sound.play(SoundManager.Sfx.WORMHOLE_CHARGE);   // the wormhole's pull takes hold
        } else if (warpTick == WormholeWarp.APPROACH_END) {
            sound.play(SoundManager.Sfx.BIG_EXPLODE);       // through the edge in a flash...
            sound.play(SoundManager.Sfx.WORMHOLE_ENTER);    // ...swallowed into the tunnel
        } else if (warpTick == WormholeWarp.JOLT) {
            sound.play(SoundManager.Sfx.HIT);           // the jolt halfway through
        } else if (warpTick == WormholeWarp.TUNNEL_END) {
            sound.play(SoundManager.Sfx.TELEPORT);      // the light at the end
        }

        if (warpTick >= WormholeWarp.TOTAL) {
            finishWarp();
        }
    }

    /** Ends the flight (at its end, or when skipped) and goes on to what comes next. */
    void finishWarp() {

        if (currentState != GameState.WARP) {
            return;
        }

        Runnable next = warpOnFinish;
        warpOnFinish = null;

        if (next != null) {
            next.run();
        } else {
            returnToMenu();
        }
    }

    // ---------- Hangar / upgrade station ----------

    void showVictory() {

        sound.play(SoundManager.Sfx.VICTORY);
        shooting = false;
        mission = null;
        saves.recordScore();

        if (selectedMode == GameMode.ADVENTURE || selectedMode == GameMode.EXPEDITION) {
            progression.unlock(Achievement.SIGNAL_FOUND);
        }

        background.setScene(SpaceBackground.Scene.EARTH);
        currentState = GameState.VICTORY;
    }

    void returnToMenu() {

        shooting = false;
        boss = null;
        bossRush.active = false;
        mission = null;
        storyOnFinish = null;
        planetLevel = null;
        expedition = null;

        bullets.clear();
        enemies.clear();
        pendingAliens.clear();
        enemyBullets.clear();
        powerUps.clear();
        hazards.clear();
        guardians.clear();
        floatingTexts.clear();
        resetRunExtras();

        parts.reset();
        upgrades = hangar;
        previewPlayer.setLoadout(hangar);
        saves.saveProgress();

        background.setScene(SpaceBackground.Scene.DEFAULT);
        currentState = GameState.MENU;

    }

    // ---------- Story scenes ----------

    void showStory(Story.Page[] pages, Runnable onFinish) {

        storyPages = pages;
        storyPageIndex = 0;
        storyChars = 0;
        storyOnFinish = onFinish;

        shooting = false;
        bullets.clear();
        enemyBullets.clear();

        background.setScene(SpaceBackground.Scene.DEFAULT);
        currentState = GameState.STORY;
    }

    /** First press finishes the typing; the next press moves to the next page. */
    void advanceStory() {

        Story.Page page = storyPages[storyPageIndex];

        if (storyChars < page.text.length()) {
            storyChars = page.text.length();
            return;
        }

        storyPageIndex++;
        storyChars = 0;

        if (storyPageIndex >= storyPages.length) {
            finishStory();
        }
    }

    void finishStory() {

        Runnable next = storyOnFinish;
        storyOnFinish = null;

        if (next != null) {
            next.run();
        }
    }

    // LOAD THE EARTH BACKGROUND IMAGE (optional - the game works without it)

    void loadMenuBackground() {

        try {
            File imageFile = new File("resources/backgrounds/earth-background.jpg");

            if (!imageFile.exists()) {
                imageFile = new File("resources/backgrounds/earth-background.jpeg");
            }

            if (imageFile.exists()) {
                menuBackground = ImageIO.read(imageFile);
            } else {
                System.out.println("Menu background not found. Using the starfield fallback.");
            }

        } catch (Exception e) {
            System.out.println("Could not load menu background: " + e.getMessage());
        }

    }

    // ===============================================================
    // 3. KEYBOARD AND MOUSE CONTROLS
    // ===============================================================

    // The modifier keys a changeable key still works with: held Shift, Ctrl, Alt or Cmd
    // (one of them may be the boost key) must not stop you moving or shooting
    static final int[] MODIFIERS = {
        0, InputEvent.SHIFT_DOWN_MASK, InputEvent.CTRL_DOWN_MASK, InputEvent.ALT_DOWN_MASK, InputEvent.META_DOWN_MASK
    };

    // ===============================================================
    // EXPEDITION MODE: radar -> flight -> orbit scan -> landing -> radar ...
    // ===============================================================

    // ---------- The ending: they leave her planet together ----------

    int finaleTick = 0;

    int takeoffTick = 0;
    double takeoffLandX;

    // ===============================================================
    // 4. GAME LOOP
    // ===============================================================

    /** The scene of the mission being played (HARDCORE has no scene, so it gets the default mix). */
    SpaceBackground.Scene currentScene() {
        return (mission != null) ? mission.scene : SpaceBackground.Scene.DEFAULT;
    }

    /** 0.0 - 1.0: how far through the current mission / run we are. */
    double progress() {

        if (selectedMode == GameMode.HARDCORE) {
            // Time based: used only to bring in tougher aliens as the run goes on
            return Math.min(1.0, hardcoreTicks / 12000.0);
        }

        if (mission != null && mission.objective == Mission.Objective.SURVIVE) {
            return Math.min(1.0, missionTicks / (double) (mission.target * TICKS_PER_SECOND));
        }

        if (missionTarget <= 0) {
            return 0.0;
        }

        return Math.min(1.0, enemiesDefeated / (double) missionTarget);
    }

    // ---------- The max weapons (CANNONS fully upgraded, see MaxWeapon) ----------

    static final int TEMPEST_DAMAGE = 32;           // the Tempest Chain's first strike (CANNONS MK II adds to it)
    static final double TEMPEST_DELAY = 1.4;        // its guns cool down this much longer than the plain gun's
    static final int TEMPEST_LEAPS = 3;             // how many more targets the lightning leaps to
    static final double TEMPEST_FALLOFF = 0.7;      // each leap does this share of the one before
    static final int TEMPEST_REACH = 560;           // how far ahead its first strike can find a target
    static final int TEMPEST_LEAP = 180;            // how far it can leap from one target to the next
    static final int TEMPEST_FLASH = 12;            // ticks a bolt stays on screen
    static final int LANCE_TAP = 10;                // ticks: a shorter press is a tap (a small shot)
    static final int LANCE_FULL = 70;               // ticks of holding fire for a full charge
    static final int LANCE_COOLDOWN = 20;           // ticks after a lance before the next charge can start
    static final int LANCE_FLASH = 18;              // ticks the beam stays on screen

    int lanceCharge = 0;                            // how long fire has been held (the lance's charge)
    int lanceFlash = 0;                             // the beam on screen, fading
    int lanceY = 0;
    int lanceStartX = 0;
    int lanceHalf = 0;
    double lancePower = 0;
    final transient List<double[]> overdriveTrail = new ArrayList<>();  // Overdrive+'s trail of fire: x, y, age
    final transient List<double[]> lightning = new ArrayList<>();    // the Tempest Chain's bolts: x1, y1, x2, y2, age, seed, critical

    // ---------- How fast, aggressive and tough the aliens are ----------

    static final double ALIEN_SPEED_BOOST = 1.15;    // aliens move 15% faster than the asteroids' pace

    // ---------- The final wave ----------

    static final double FINAL_WAVE_AT = 0.85;       // how far through a mission the final wave comes
    static final int FINAL_WAVE_SIZE = 6;           // aliens in it (changed by the spawn amount)

    // ---------- The newer invaders ----------

    /** In Hardcore, when each newer invader joins in (see progress), in the order of Enemy.INVADERS. */
    static final double[] HARDCORE_INVADERS_AT = {0.05, 0.12, 0.2, 0.3, 0.4, 0.5, 0.62, 0.75};

    // ---------- Radio messages and mission progress ----------

    void showRadio(String speaker, String text) {

        radioSpeaker = speaker;
        radioText = text;
        radioTimer = 5 * TICKS_PER_SECOND;
    }

    void updateRadio() {

        if (mission == null || nextRadio >= mission.radioLines.size() || radioTimer > 0) {
            return;
        }

        Mission.Radio line = mission.radioLines.get(nextRadio);

        if (progress() >= line.at) {
            boolean alone = selectedMode == GameMode.ADVENTURE && !adventureFoundHer && line.alone != null;
            showRadio(line.speaker, alone ? line.alone : line.text);
            nextRadio++;
        }
    }

    void checkMissionProgress() {

        if (currentState != GameState.PLAYING || selectedMode == GameMode.HARDCORE
                || mission == null) {
            return;
        }

        if (boss != null || bossDeathTimer > 0) {
            return;
        }

        // LEVEL: never over while the ship flies. A round without a boss left ends on its last alien.
        if (rounds.endlessLevel()) {

            if (nextBossIndex >= rounds.roundBosses().size() && enemiesDefeated >= rounds.roundEnd()) {
                rounds.completeLevelRound("ROUND " + (levelRound + 1) + " CLEARED!");
            }

            return;
        }

        // Survive-for-N-seconds missions (one with a boss ends when the boss is destroyed, in updateBossDeath)
        if (mission.objective == Mission.Objective.SURVIVE) {

            if (missionTicks >= mission.target * TICKS_PER_SECOND && nextBossIndex >= mission.bosses.size()) {
                completeMission("YOU MADE IT THROUGH THE WORMHOLE!");
            }

            return;
        }

        // Kill-N-aliens missions without a boss. (Missions WITH bosses end in
        // updateBossDeath when the last boss is destroyed.)
        if (mission.bosses.isEmpty() && enemiesDefeated >= missionTarget) {
            completeMission("ALIENS DEFEATED: " + Math.min(enemiesDefeated, missionTarget)
                            + " / " + missionTarget);
        }
    }

    void completeMission(String summary) {

        missionSummary = summary;
        shooting = false;
        enemyBullets.clear();

        sound.play(SoundManager.Sfx.MISSION_COMPLETE);
        progression.gainXp(80);
        completeTimer = 0;

        if (!lifeLostThisMission) {
            progression.unlock(Achievement.UNTOUCHABLE);
        }

        if (selectedMode == GameMode.ADVENTURE && missionIndex == 1 && ambushSprung) {
            progression.unlock(Achievement.THROUGH_TRAP);
        }

        currentState = GameState.MISSION_COMPLETE;
    }

    // ===============================================================
    // 5. DRAWING  (everything you can see is drawn by Screens.java and the Screen classes)
    // ===============================================================

    private transient BufferedImage frameImage;   // the 800 x 600 picture each frame is drawn on

    @Override
    protected void paintComponent(Graphics g) {

        super.paintComponent(g);

        // The game is drawn on an 800 x 600 picture first...
        if (frameImage == null) {
            frameImage = new BufferedImage(SCREEN_WIDTH, SCREEN_HEIGHT, BufferedImage.TYPE_INT_RGB);
        }

        // (The picture still holds the last frame: if the screen has changed, a transition keeps a copy of it)
        transitions.beforePaint(frameImage);

        Graphics2D fg = frameImage.createGraphics();
        fg.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        fg.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        fg.setClip(0, 0, SCREEN_WIDTH, SCREEN_HEIGHT);
        screens.paint(fg);
        transitions.paintOver(fg);
        fg.dispose();

        // ...then scaled to fit the window, centred, with black bars. Scaling up keeps every
        // pixel a sharp square (the pixel-art look); scaling down smooths it so nothing is lost.
        Graphics2D g2 = (Graphics2D) g.create();
        double scale = mouse.pictureScale();
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, (scale >= 1.0)
            ? RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR
            : RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g2.drawImage(frameImage, mouse.pictureX(), mouse.pictureY(),
                     (int) Math.round(SCREEN_WIDTH * scale), (int) Math.round(SCREEN_HEIGHT * scale), null);
        g2.dispose();

        // (The Toolkit.sync() call that used to be here made every frame wait for the
        // window system. Swing already repaints on its own, so it is not needed.)
    }

}
