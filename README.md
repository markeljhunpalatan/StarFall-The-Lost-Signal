# STARFALL: The Lost Signal

An original 2D side-view space shooter made with Java Swing.

One quiet night an alien ship appears over the city and takes an office worker's wife. Nobody believes him. Months later, a letter with no return address leads him to a hidden launch bay and a single fighter. His mission: defend Earth from the alien fleet, then follow the signal to wherever they took her.

## How to run

You need **Java 8 or newer**. From the project folder, compile:

```bash
javac -d out src/starlightrescue/*.java
```

Then start the game:

```bash
java -cp out starlightrescue.SpaceShooter
```

Run it from the project folder so the game can find the `resources` folder. The window can be resized; the game scales to fit.

### Tests

The tests are in `test/starlightrescue`, one class per test (`SmokeTest`, `BossTest`, `ExpeditionTest`, ...). Each one plays part of the game by itself, with no window, and checks what happens. To build the game and run them all, from the project folder:

```bash
test/run-tests.sh
```

On Windows, run `test\run-tests.bat`. Name tests to run only those (`test/run-tests.sh BossTest SmokeTest`), and add `--jobs 1` to run one at a time. Each test runs on its own with no sound, without saving (your progress is never touched) and without the briefing cards. A test passes when none of its checks fail; the script lists each test, then how many passed. Each test's full output, and any pictures it takes, go in `build/test-output`.

The very first time the game is opened, a short opening story plays before the title screen: a faint signal from beyond the charted stars, people vanishing, a fleet gathering, and one man listening. It plays only once (Enter goes through it, Esc skips it); after that the game opens straight on the title screen. Resetting the progress in Settings brings it back for the next time the game is opened.

## Game modes

| Mode | Opens at | What it is |
|---|---|---|
| **Adventure** | from the start | The story campaign: four missions with story scenes, an upgrade station between missions, a flight through the wormhole and an ending. There is a chance she is not in the escape pod, and he flies home alone; the ending then offers **FIND HER**, which takes him straight back out on an Expedition to search for her. |
| **Level** | pilot level 2 | Easy, Moderate or Hard. Each runs until your ship is destroyed, in rounds that get faster and tougher, with the upgrade station between rounds. Each difficulty has its own ship, credits and upgrade prices. |
| **Expedition** | pilot level 3, or finishing Adventure | Search uncharted planets for her ship. The radar finds planets, you fight your way there in space, scan them from orbit, then land and fight on foot. Every planet, creature and monster is made at random, so no two runs are the same. Expedition has its own ship, credits and pilot level, with the upgrade station before the first sector and between sectors. |
| **Hardcore** | pilot level 5 | Endless survival. A boss arrives every few waves, taking turns through all seven bosses and coming back stronger (MK-2, MK-3, ...). Guardians shield later bosses and aliens learn to dodge. |

A new pilot can only play Adventure. Your **pilot level** is the highest level of any of your ships, and each mode opens once it is high enough. Finishing Adventure also opens Expedition, whatever your level. Locked modes show a lock, the level they open at and how close you are; the level-up banner tells you when a new mode opens. To open every mode at once (for testing or showing the game), start it with `java -Dstarfall.unlockall=true -cp out starlightrescue.SpaceShooter`. To play without any sound (for example while testing), add `-Dstarfall.mute=true`. To switch off the animations between screens, add `-Dstarfall.notransitions=true`. The levels are set in one place, the `GameMode` enum in `GamePanel.java`.

### Adventure missions

1. **Earth Defense**: destroy 15 aliens, then the Alien Vanguard
2. **Deep-Space Pursuit**: destroy 20 aliens, then the Deep-Space Warship
3. **The Mothership**: 30 aliens, the Undead Executioner, then the Alien Mothership
4. **The Wormhole**: survive for 60 seconds, then face the Mecha-Stone Golem

When the mothership falls there is a 30% chance that her escape pod is empty. The story, the radio and the flight through the wormhole change, and the ending ("The End?") points to Expedition mode, where her signal is still calling.

After the last mission the ship flies home through the wormhole, in a cut scene shot like a film. Letterbox bars slide in and the camera pushes in on the wormhole. Starlight bends round it, rocks are pulled in, and the ship is stretched and split into red and blue as it crosses the edge. Then comes a tunnel of light whose colours drift from violet to gold, with a jolt halfway through. Last, Earth rises with the sun flaring past its edge. ENTER skips it.

### Level difficulties

| | Each round | Bosses | Starting ship | Upgrade prices |
|---|---|---|---|---|
| Easy | 12 aliens | from round 2 | Vanguard class | 20% off |
| Moderate | 22 aliens | 1 each round | Vanguard class | usual |
| Hard | 32 aliens | 2 each round | Starhawk class | 25% higher |

### Expedition

Expedition flies its **own ship**, like the Level difficulties: it starts fitted out (cannons 2, ammo core 2, engines 2, hull armour 1) at the usual prices, with its own wallet, upgrades and pilot level, and it is saved with the others. Everything earned on the flights and planets goes into its wallet, which also pays for blaster upgrades and allies. The **upgrade station** opens before the first sector and again each time you move on to a new sector (after taking off from a planet, or leaving one without landing); SET COURSE then opens the radar. In the main-menu hangar its tab sits next to Adventure, Hardcore and Level, and it can be reset there too. The lobby's arrows and the Quests screen show it as the sixth ship. Like the mode, the ship stays **locked** until Expedition opens (pilot level 3, or finishing Adventure): the lobby's arrows step over it, and its hangar and Quests tabs show a lock and say when it opens.

1. **Radar**: the deep-space radar finds three planets. Each card shows the planet's kind of world, its danger (1 - 5), how strong her signal looks there, and what waits on the way (a warship, an asteroid field). Stray echoes can fool the radar. Behind it hangs the last planet you reached, whether you landed on it or not (Earth before your first trip).
2. **Flight**: a space battle on the way to the planet you picked, longer and fiercer in every new sector. The planet you left falls behind you and the one you are flying to grows ahead.
3. **Orbit scan**: the scanner searches the planet for starships, and shows its guardian (kind, health and power) and the dangers on its surface. If her ship is there, you land to find her. If not, land for salvage and a clue, or leave for the next sector.
4. **On the planet**: you go on foot as an astronaut in a white space suit (the panel on its chest is the colour of your ship). A side-on run across the planet's surface, past its creatures, hazard pools and ledges, to an arena where its guardian arrives. Beat it to get a clue (each clue makes the radar more reliable), or to reach her ship: she climbs out of the wreck in her blue flight suit and waves you over. If she isn't there, TAKE OFF calls your ship down beside you: you climb aboard, it lifts off in a storm of dust, climbs to orbit and streaks away to the next sector (ENTER skips it).
5. **Home**: when you find her, the two of you walk to your ship and take off together. The radar finds a wormhole and locks on, the camera pushes in, and the ship is pulled through in a burst of light, then flies the tunnel home.

- Six kinds of world (ember, frost, verdant, dune, crystal and toxic), each with its own colours, hazard and scenery.
- Eleven kinds of creature, three to five on each planet. Six have a generated look (crawler, hopper, spitter, flyer, brute and swarmer). Five are hand-drawn, each with a move of its own:
  - **Scuttler**: a crab that raises its claws to guard, so shots from the front bounce off. Hit it from above or behind, or when it snaps at you.
  - **Saucer**: floats high and fires a beam straight down; a ring on the ground shows where.
  - **Gazer**: one great eye. It stares you down (a line shows its aim), then fires a laser.
  - **Weaver**: a spider that spits web. Webbed, you run slowly and jump low until you dash free, and missed webs leave sticky patches.
  - **Splitter**: a bouncing blob that splits into two quick halves when shot down.

  Every creature takes its colours from its planet: its body from the planet's creature colour, its glow from the planet's hazard.
- Eight kinds of planet guardian, each with its own attacks, health and power. Below 40% health every guardian is enraged. Their colours come from their planet too.

| Guardian | Health | Power | How it fights |
|---|---|---|---|
| Behemoth | 1.0x | 1.0x | A different beast on every world, with three of six attacks: stomp shockwaves, goo volleys, charges, summoning swarmers, falling rocks and an eye beam |
| Brood Mother | 1.45x | 0.8x | Lays eggs that hatch swarmers, lobs acid that leaves burning puddles, slams and skitters across the arena |
| Storm Ray | 0.85x | 1.1x | Flies over the arena: lightning strikes (marked on the ground first), dives, gusts of wind and darts. It glides low to rest: that is the time to hit it |
| Sand Wyrm | 1.1x | 1.15x | Tunnels under the arena where shots can't reach it, bursts out beneath you, and rears up to spit rocks |
| Crystal Colossus | 1.0x + armour | 1.3x | Crystal armour soaks up shots. Break it and the giant is stunned and takes extra damage, until the crystals grow back. Throws shards and raises lines of crystal spikes |
| Shade Stalker | 0.75x | 1.35x | Fast and deadly: lunges, sends shadow slashes, blinks into the shadows (where shots can't touch it) and splits off shadow copies |
| Coil Serpent | 1.2x | 1.15x | Lies coiled on the arena floor. Its armoured coil takes less than half damage, so aim for its head. Its head strikes (and lies stunned after), it breathes a stream of the planet's hazard, flings spines over the arena and sweeps its tail along the ground (the tip rattles on your side first). Every few attacks it slithers across the arena |
| Bone Drake | 1.25x | 1.25x | A winged dragon with horns and spines of bone. It breathes along the ground, beats up a gale full of bone shards, and hovers to rain bone spears. It also flies out of sight (shots can't reach it): its shadow hunts you, then it dives where the shadow stops and lies winded after |

- Planets in later sectors have more dangers on their surface (up to three): meteor showers, endless night, storms that push you about, low gravity, elite creatures (glowing, twice as tough, with better drops) and nests that hatch swarmers.
- The **blaster** (the spaceman's weapon) has four upgrade tracks (Power, Rate of fire, Spread and Pierce), kept between runs. Buy them in the hangar: with the Expedition ship on show, a second row of tabs picks **Ship** or **Spaceman** (in the main-menu hangar, and at the upgrade station between sectors). Spaceman shows the pilot on a firing range, shooting the way the upgrades say, with a card for each track. They can be sold back for 70% of their price, undone and reset, like the ship's upgrades, and are paid from the Expedition wallet. The Outfit screen sells them too, during a run.
- The weapon's name changes as the upgrades add up (Pulse pistol, Ion blaster at 3 upgrades, Plasma carbine at 7, Photon rifle at 11, Nova lance at all 16), and every upgrade shows on the gun in the pilot's hand: Power makes the barrel longer, Rate of fire adds cooling rings, Spread adds prongs round the muzzle and Pierce lights a core along the barrel.
- **Allies** can be hired for a landing: a scout drone that flies at your shoulder, or a battle bot that walks and jumps with you.
- Spare ships become spare suits on a planet: lose your suit and you drop back in, until none are left.
- Her ship is in a random sector (the 2nd to the 6th), on a random one of its three planets. With a clue, the radar can tell when she is one sector away. Go to the wrong planet in her sector and her signal moves on, up to two sectors further. The run ends when you find her, or when you fall.

## Controls

These are the keys the game comes with. **Every key in this first table except 1 - 5 and Esc can be changed**: open Settings, then **CHANGE CONTROLS**, click a key and press the one you want (each action can have a second, alternate key too). Giving a key that another action already uses swaps the two. Backspace clears a key, **RESET TO DEFAULT** puts them all back, and your keys are saved with the game. On-screen hints (How to play, the pause screen, the planet tips) always show your keys.

Some keys never change: Enter (confirm), Esc (back, pause or skip), 1 - 5 (quick shop), Space (skips story scenes) and the arrow keys in the menus.

| Key | Action |
|---|---|
| W / S or ↑ / ↓ | Move up / down |
| A / D or ← / → | Move left / right |
| Space (hold) | Shoot |
| Shift | Boost (needs Engines MK II) |
| R | Reload (repair at the upgrade station, retry after a game over) |
| C | Switch max weapon |
| 1 - 5 | Quick shop in battle |
| Q | Nova blast in battle; opens Quests from the menu or the pause screen |
| E | Overdrive |
| P | Pause |
| V | Mute or unmute |
| Esc | Back / skip |

On a **planet** (Expedition):

| Key | Action |
|---|---|
| A / D or ← / → | Run |
| W or ↑ | Jump (press again in the air to jump with the suit's jets) |
| Space or the mouse button | Shoot (the mouse aims) |
| Shift | Dash (nothing can hurt you while dashing) |
| S or ↓ | Drop down through a ledge |
| P or Esc | Pause |

On the **radar**: 1 - 3 or W / S pick a planet, Enter launch. On the **Outfit** screen: 1 - 4 buy a blaster upgrade.

In the **hangar**: 1 - 6 buy an upgrade, Shift + 1 - 6 sell one, Z undo (on the Spaceman tab, 1 - 4 and Shift + 1 - 4 work the blaster).
In the **lobby**: Enter play, H hangar, Q quests, I how to play, ← / → switch ship.

## Features

### Your ship and upgrades
- Six upgrade tracks, each with a basic phase and an **MK II** phase: the four core systems (Cannons, Ammo Core, Engines and Hull Armor) and two support systems that start uninstalled (Targeting and Tractor Beam). The station shows them as six cards, two across and three down. Every upgrade changes how the ship looks and plays, and the ship class goes up as you buy more (Scout up to Celestial).
- **Targeting** (from pilot level 2): 8%, 15% then 22% of your shots are **critical hits** for double damage. A critical shot glows gold with a twinkle at its tip, bursts in gold when it lands, and a "CRIT!" pops up with a bright ping. **Targeting MK II** raises a critical hit to x2.5, then x3. The ship gets a sight beam with a reticle ahead of its nose (red, gold for MK II).
- **Tractor Beam**: pickups within 150, then 260 pixels are caught with a warble and pulled to your ship along a beam of light, faster as they get closer. Its MK II, the **Salvage Beam**, adds 15%, then 30% to the credits from everything you destroy (aliens, bosses, rocks and shot-down missiles). The ship gets an emitter dish under its belly, with a second ring for the Salvage Beam. Old saves keep their upgrades and start these two at zero.
- **HD ship**: wherever the ship is shown large (the hangar bay, the paint shop and the cinematics), its pixel art and engine flames are drawn in HD: smoothed with a pixel-art upscaler (Scale2x) so edges and curves come out clean instead of blocky. In battle it is drawn as before.
- Upgrades can be sold back and undone. Robot arms in the hangar fit each part onto the ship, and you can hear them: hydraulics, a plasma torch, a power wrench and a magnetic lock.
- **Fully upgraded**: when the arms fit a ship's very last upgrade (all six tracks maxed), a 13-second film plays in the hangar. The arms fold away, each of the six systems is checked and reads MAX, the hangar's lights slam on, the clamps let go, the bay doors open onto space under "FULLY UPGRADED", and the ship launches through them. Esc skips it (no other key or click does). It plays once for each ship, and skipping it counts; a ship that was already fully upgraded plays it the next time its hangar is opened. An achievement that unlocks with the last upgrade waits until it ends.
- **Previews**: point at an upgrade card (or the Autopilot) and the ship's bay turns into a small practice range that shows the ship with that upgrade bought: the next gun or max weapon firing at practice aliens, the magazine and reload, dodging at the new speed, extra lives and nano-repair, critical hits, the tractor beam's reach and the salvage bonus.
- With Cannons maxed you pick a **max weapon** and can switch it any time: **Tempest Chain** (lightning that leaps from alien to alien), **Nova Swarm** (homing stars that split) or **Starfall Lance** (hold to charge a beam).
- With the four core tracks maxed you unlock two abilities: **Nova blast** (Q) and **Overdrive** (E). The Fully Loaded medal needs all six. At pilot level 10 Overdrive becomes **Overdrive+** (see [Level 10 and beyond](#level-10-and-beyond)).
- The **Autopilot** is the hardest upgrade: it unlocks once all six tracks are maxed at the top pilot level, and T switches it on in battle to fly, dodge and fire for you. It can be knocked out: a hit that costs a life sends it offline for 5 seconds while it reboots, and while a part of the ship is critical or broken (below 30%), or a solar flare has one offline, it stays down until that is fixed. It comes back by itself if it is still switched on, and a chip at the bottom right shows which it is.
- Ship parts (cannons, ammo feed, engines) wear down in battle and are repaired at the upgrade station.
- **Solar flares** in the space battles of every mode. A star swells at the edge of the screen, a warning says which kind it is and which systems it will hit, then a wave of its light sweeps the screen. The stars have their own colours and strength, like real ones: a red dwarf (M) shuts the engines down for 6 s, an orange star (K) the ammo feed, a yellow star (G) the cannons, a white star (A) any two systems and a blue giant (O) all three. The cooler ones only shut a system down; the hotter ones also damage it. With the cannons down the guns can't fire, with the ammo feed down the magazine can't reload, and with the engines down the ship only drifts and can't boost. A shield soaks up a flare and a boost dash or overdrive flies through it. A repair kit or a green repair pickup reboots everything at once, and Hull Armor level 2 adds auto-repair (systems reboot twice as fast; four times with Hull MK II). Cooler stars flare most often; hotter ones come later in Adventure and Expedition, on harder Level difficulties and all through Hardcore. The How to play screen has a page on them.
- **Nebulae** drift slowly across the battles of every mode, one cloud at a time, and each kind does something while your ship is inside it, so you choose whether to fly in or keep out. An **ion cloud** (emission nebula, glowing pink) charges your shots for 50% more damage, and they glow pink, but its static wears the cannons down. In a **dust cloud** (dark nebula, brown) enemy shots fly at half speed, but so does your ship. An **ice cloud** (reflection nebula, blue) cools your systems so reloads and the boost recharge go twice as fast. A **remnant cloud** (planetary nebula, teal), what is left of a dying star, repairs your parts and makes systems a solar flare knocked out reboot twice as fast. Aliens inside a cloud are harder to see, a notice above the quick shop names each cloud as it drifts in, and the edges of the screen take on its colour while you are in it. The How to play screen has a page on them.
- **Painted skies** for each mode's battles. The Adventure missions have something to see on each one: the Sun and the Moon near the Earth, a ringed giant planet in deep space, a red giant star and the alien fleet round the mothership, and gas spiralling into the wormhole. Level mode flies through great clouds of glowing gas, Hardcore under the band of our galaxy, and each Expedition flight through clouds in the colours of the planet you just left. The skies are painted on a background thread (most of them while you are in the lobby) and fade in, so a battle never waits for one.
- **The wormhole** (Adventure mission 4) comes alive: ribbons of glowing gas spiral into it, ripples of space spread out from its edge, lightning crackles round its throat, and the starlight streaking past is bent round it. Every half minute or so it **surges**: rings of light close in and its gas whirls faster as it charges, then its throat blazes and a shockwave, split into colours like light through a prism, rolls out across the screen while the stars race past (a sight and a sound only, it never harms you). It has its own sounds: a shimmering hum under the music all through its mission and the flight through it, the surge charging and bursting, and a swirling whoosh as it swallows you. Going into its mission, the screen you left swirls round and pours into the wormhole before its title card.
- Quick shop in battle: rapid fire, shield, repair kit, ammo and hiring an ally ship. After you buy one, that item restocks before you can buy it again (rapid fire 20 s, shield 30 s, repair kit 30 s, ammo 12 s, ally 45 s): its button shows a shade draining away and the seconds left. Buying shows on the ship: rapid fire charges the guns and fires a burst of chevrons, the shield's ring closes in and snaps on, rounds of ammo fly out of the gauge into the ship, the repair kit scans and welds the hull, and a hired wingman streaks in out of hyperspace.

### Enemies and bosses
- Seven alien types: Scout, Zig-zag, Gunner, Diver, Looper, Dasher and Exploder, plus asteroids and meteors.
- Eight newer invaders, each with its own health, movement and skill: Jet Trooper (jetpack hops, three-shot bursts), Space Jelly (swims in pulses, splits into jellets), Saucer Rider (hovers, fires spreads), Phantom (fades out so shots pass through), Top Spinner (shots glance off while it spins), Watcher (aims a red line, then a fast bolt), Brain Jar (heals nearby aliens) and Drone Carrier (launches drones). Missions, Hardcore and the Levels bring them in as they go on.
- Seven bosses: Alien Vanguard, Deep-Space Warship, Alien Mothership, Dreadnought, Hive Queen, Mecha-Stone Golem and Undead Executioner. Bosses scale to your ship (a stronger ship faces a tougher boss with more abilities) and bring escorts.
- The five ship bosses each come in three versions, and the look tells you how it fights. An **Assault** has curved blades and a ram on its nose; it attacks faster, and its blades glow hot while it winds up a charge. A **Battery** has two gun turrets that turn to follow your ship and flash as they fire. A **Carrier** sits inside a honeycomb shield shell on two generator pylons; it takes less damage and launches drones. Against a strong ship any of them adds an energy shield, a ring of segments round the ship that go dark as you wear it down.
- Aliens get faster and shoot more as a mission goes on, and every mission ends with a final wave.
- **Enemy shots speed up** the longer a game goes on: 5% faster for each minute of the battle and 3% for each boss beaten (Hardcore), mission reached (Adventure), round cleared (Level) or sector searched (Expedition), up to 40% faster, but never past 8 px a tick, so an already fast shot like the Watcher's bolt stays as it is. Each extra 10% is announced.

### Progress
- **Pilot level 1 - 10** for each ship. Earn XP, then finish that level's **quest** to level up. Higher levels open more upgrades.
- The **Quests** screen shows the level bar and all nine quests: done, in progress or locked.
- **20 achievements** as bronze, silver and gold medals (510 points in all).
- Six ships, each with its own credits, upgrades and pilot level: Adventure, Hardcore, the Easy, Moderate and Hard Level ships, and the Expedition ship.
- Best scores (Adventure, Hardcore and Expedition), the furthest round in each Level difficulty, and the best Boss Rush time.
- Progress saves by itself to `savedata.properties`, which stays on your computer and is not uploaded to GitHub.

### Level 10 and beyond
The first time a ship flies at pilot level 10 (or just after the battle in which it gets there), a 14-second film marks it: ten sparks light a ring of levels round the ship, it bursts into gold under "MAX LEVEL", and what it has unlocked is listed before it flies off. Esc skips it (no other key or click does). It plays once for each ship, and skipping it counts. From then on the ship keeps a gold glow, light rays and a passing gold shine in its hangar bay.

Once a ship reaches pilot level 10, its Pilot level screen swaps the finished quests for the end-game, and the XP keeps counting:
- **Star ranks**: every 1,000 XP past level 10 earns a star, up to ★10. Each star gives 2% more credits from everything you destroy and 2% quicker quick-shop restocks. The stars show next to the level in the lobby, the hangar and the Pilot level screen, and a banner says when you earn one.
- **Paint shop** (the PAINT SHOP button on the Pilot level screen, or PAINT in the hangar): spend credits on hull paints, engine flames, shot colours and decals painted on the hull (a star, a skull, a lightning bolt, wings). Point at an item and the ship on the stand tries it on, firing so you can see the shot colour. Each ship keeps its own paint job. A few items (Gold leaf, Stealth and Prism hull paints, a rainbow flame and a crown decal) can't be bought: they are won from star bounties.
- **Star bounties**: three contracts that change every day, such as destroying 150 aliens or picking up 12 power-ups. They count while you fly any ship at level 10, and the ship that finishes one gets the reward. Two pay credits; the third, the star bounty, is harder (beat bosses without losing a life, get far in the Boss Rush, a long streak) and pays one of the paints that can't be bought, or 6,000 credits once the ship has them all.
- **Weapon mastery**: each max weapon has a challenge of its own on each ship: chain the Tempest Chain's lightning through all four targets 40 times, split Nova Swarm stars 200 times, or hit three or more aliens with one Starfall Lance beam 30 times. Mastering one turns it gold (or white-hot for the Lance) and adds an extra: one more leap (a fifth target), a sixth star, or a beam 25% wider.
- **Boss Rush** (the BOSS RUSH button on the Pilot level screen): all seven bosses back to back, each at full power with its energy shield, in the ship of that tab. There are no aliens in between, only each boss's escorts. After each boss the ship is repaired and reloaded, but lost lives don't come back and the quick shop is shut. The best time to beat all seven is kept (with the ship that set it), and so is the furthest boss reached. It doesn't count as a Hardcore score.
- **Overdrive+**: on a fully upgraded ship at level 10, Overdrive (E) lasts 8 seconds instead of 6 and leaves a trail of fire behind the ship that burns any alien or boss that touches it. Each alien you destroy while it recharges brings it back a second sooner.

### Settings
Spawn amount (Few, Normal or Many), sound effects, music, your keys (CHANGE CONTROLS), and reset all progress.

## Project structure

All the code is in `src/starlightrescue`:

| Area | Classes |
|---|---|
| Start and window | `SpaceShooter` (main), `GameFrame` |
| Game loop and state | `GamePanel` (the loop, the game's state and the story flow; it is built from the parts below) |
| Game rules | `SpaceBattle` (a battle in space: hits, scoring, game over), `WeaponSystem` (shooting, reloading, the max weapons and abilities), `SpawnDirector` (which aliens and hazards come, and when), `BossDirector` (bosses and guardians), `FlareDirector` (when solar flares come, what they knock out, and reboots), `NebulaDirector` (when nebulae drift in, and what they do to your ship), `WormholeSurges` (the wormhole's surges in its mission), `AllyWing` (the hired ally), `QuickShop`, `LevelRounds` (Level mode's rounds), `ExpeditionFlow` (radar, flight, scan, landing and takeoff), `MusicDirector` |
| Progress and saving | `Progression` (pilot level, unlocks and quests), `UpgradeStation` (buying, selling and undo in the hangar), `SpacemanGear` (the hangar's Spaceman tab: the blaster's upgrades), `SaveGame` |
| Level 10 and beyond | `BossRush` (the seven bosses back to back, and its records), `Bounties` (the day's three contracts and their rewards), `Mastery` (each ship's progress toward mastering the max weapons), `Paint` (every paint, flame, shot colour and decal, and its price), `Livery` (what a ship owns and has fitted), `PaintShop` (buying and fitting), `DecalArt` (the decals' pixel emblems) |
| Input | `KeyboardInput`, `MouseInput`, `Navigation` (Enter, Esc and pause), `Controls` (the changeable keys), `Layout` (where every button is, for the screens and the mouse) |
| Screens | `Screens` (picks the screen for the game's state), the abstract `Screen`, and one class per screen: `OpeningScreen`, `LobbyScreen`, `ModeSelectScreen`, `SettingsScreen`, `HelpScreen`, `StoryScreen`, `HangarScreen`, `TitleCardScreen`, `BattleScreen` (the battle and its HUD), `ResultsScreen` (pause, mission results and victory), `GameOverScreen`, `AchievementsScreen`, `ProgressScreen` (the pilot level, quests and the end-game), `PaintShopScreen` |
| Drawing helpers | `UI`, `PixelFont` (the game's own pixel font), `IntroShip` (your ship circling the Earth on the title screen) |
| Screen transitions | `Transitions` (notices when the screen changes and plays the effect), the abstract `Transition` and its kinds: `Pixelate` (between menus), `HyperJump` (starting a run), `Swallow` (into the wormhole's mission) and `DiamondWipe` (every other change) |
| Ship, enemies and shots | `Player`, `Ally`, `ShopFx` (what quick-shop purchases look like on the ship), `Enemy`, `Boss`, `Guardian`, `Bullet`, `BossBullet`, `PowerUp`, `Hazard`, `SolarFlare` (a flare's star, wave and warning; `SolarFlare.Star` is the kinds of star), `Nebula` (a drifting cloud; `Nebula.Kind` is the kinds of nebula), `Explosion`, `FrameEffect` |
| Missions and story | `Mission`, `Story`, `WormholeWarp`, `ExpeditionFinale`, `PlanetTakeoff` (leaving a planet where she wasn't), `Cinematic` (the cut scenes' camera moves and lens effects), `Ascension` and `AscensionScene` (the level 10 film), `Showcase` and `ShowcaseScene` (the fully-upgraded film in the hangar) |
| Expedition mode | `Expedition`, `Planet`, `Biome`, `Terrain`, `PlanetLevel`, `GroundUnit`, `Explorer`, `Critter`, `Buddy`, `PlanetShot`, `Blaster`, `CreatureArt`, `CritterArt` (the hand-drawn creatures), `MonsterArt`, `ExpeditionScreens` |
| Planet guardians | `PlanetBoss`, `Behemoth`, `BroodMother`, `StormRay`, `SandWyrm`, `CrystalColossus`, `ShadeStalker`, `CoilSerpent`, `BoneDrake` |
| Upgrades and progress | `Upgrades`, `Weapon`, `MaxWeapon`, `WeaponArt` (the lightning and the lance's beam), `ShipParts`, `Quest`, `Achievements`, `HangarBay`, `UpgradePreview` (the hangar's previews) |
| Sound | `SoundManager`, `SoundSynth`, `ShotSound` |
| Art | `SpaceBackground`, `SkyArt` (each mode's painted sky), `WormholeArt` (the wormhole's gas, ripples and lightning, and the starlight bent round it), `PlanetArt`, `BlackHoleArt`, `MothershipArt`, `AlienArt`, `AsteroidArt`, `BossArt`, `GolemArt`, `ExecutionerArt`, `AllyArt`, `ShieldArt`, `LobbyBackdrop` (the lobby's spiral galaxy), `Sprites` |

Sprites are in `resources/sprites`. All sound effects and music are generated in code, so there are no audio files. The tests are in `test/starlightrescue`, with `RunTests` (which runs them) and two helpers, `Shots` and `ResultShots`, that set up a battle and take pictures (see [Tests](#tests)).

The upgrade station has its own theme once a run has begun (Drydock, a steady workshop groove, also on the Expedition's Outfit screen); the hangar you open from the lobby keeps the lobby's music. The sound moves smoothly through the game. Each change of music blends into the next in its own way: one track melts into the other between screens, a boss's music comes in fast, the story and the radar's calm music come in slowly, and the music dies away under the fanfare at the results. A track that comes back soon after (the mission's music after a boss, for example) carries on where it left off instead of starting over. The music dips while the game is paused, and sounds still ringing from a run fade away when you go back to the lobby. `MusicDirector` picks the music and how it blends, and `SoundManager` mixes the fades.

### Object-oriented design
- **Classes and objects**: each thing in the game is its own class (the player's ship, each alien, each boss, bullets, power-ups, hazards).
- **Encapsulation**: classes keep their data private and expose methods, for example `Upgrades` keeps levels and credits private behind `buy`, `refund` and `nextCost`.
- **Inheritance and overriding**: `GameFrame` extends `JFrame` and `GamePanel` extends `JPanel`, overriding `paintComponent` to draw the game.
- **Polymorphic screens**: every screen extends the abstract `Screen` and overrides `draw`. `Screen` holds what they all use (the cards, headings, key hints and text helpers), so each screen class only paints its own page. `Screens` keeps a map from each game state to its screen and paints whichever it is with one call, `screen.draw(g)`.
- **Abstract classes and polymorphism**: everything that walks on a planet extends the abstract `GroundUnit`, which gives them all the same physics and health. `Explorer`, `Critter`, `Buddy` and the guardians each override `update` and `draw` with their own behaviour and look, and the planet level treats them alike as `GroundUnit`s (for example when an ally looks for the nearest enemy).
- **Screen transitions**: every change of screen plays an animation. The abstract `Transition` says how long it lasts and how much of it hides the old screen, and each kind overrides `draw` (and `sound`) with its own effect. `Transition.forChange` picks the kind for each change (a factory method; it also looks at where you are going, so the wormhole's mission gets its own), and `Transitions` only ever talks to a `Transition`: it keeps the last picture of the old screen and draws the effect over the new one.
- **A class hierarchy**: the eight guardians extend the abstract `PlanetBoss` (which extends `GroundUnit`). It holds what they share (health and power from their `PlanetBoss.Type`, being enraged, arriving in the arena) and asks each kind to fill in `act`, `draw` and `portrait`. Some override more: `SandWyrm`, `ShadeStalker` and `BoneDrake` override `vulnerable` (shots can't reach them underground, in the shadows or up in the sky), `CrystalColossus` overrides `takeHit` for its armour, and `CoilSerpent` overrides `hitBy` and `takeHit` so its head takes full damage and its coil less. `PlanetLevel` only ever talks to a `PlanetBoss`, and `PlanetBoss.create` picks the kind (a factory method).
- **Interfaces**: `PlanetLevel.Host` is what a planet level needs from the game around it (credits, score and sounds), so `PlanetLevel` does not depend on `GamePanel` directly.
- **Composition**: `GamePanel` is built from objects such as the `Player`, lists of `Enemy`, `Bullet` and `PowerUp`, the `Upgrades` profiles and `Achievements`. It is also split into parts that each do one job (`SpaceBattle`, `WeaponSystem`, `SpawnDirector`, `BossDirector`, `KeyboardInput`, `MouseInput`, `SaveGame`, `Progression` and the rest). Each part is given the panel when it is made and works on the game's shared state, so `GamePanel` itself only runs the loop and moves between states.
- **Enums with behaviour**: for example `MaxWeapon`, `Weapon`, `Paint` (each item knows its slot, price and how it recolours the ship), `Bounties.Kind`, `Enemy.Type`, `SolarFlare.Star` (each star knows its colour, how long it shuts systems down, its damage and which systems it hits), `Nebula.Kind` (each cloud knows its colours and what it does to your ship) and the game states.

## Art credits

- Ally ship: *Void - Main Ship* by Baldur, distributed by Foozle (www.foozle.io), CC0. See `resources/sprites/ally/LICENSE-Foozle-Void-Main-Ship.txt`.
- Mecha-Stone Golem and Undead Executioner bosses: free sprite packs.
- Shots, explosions and enemy bullets: free sprite packs.
- Aliens, asteroids, planets, the mothership, the black hole and the backgrounds are drawn in code.

## Development environment
- Programming language: Java (8 or newer)
- GUI framework: Java Swing
- IDE: Visual Studio Code
- Version control: Git and GitHub

## Submission deadline
December 15, 2026
