package starlightrescue;

import java.awt.Rectangle;

/**
 * Where every button and card is on the screen, in one place. The screens (see Screens)
 * draw them here, and the mouse (see MouseInput) checks clicks against the same rectangles.
 */
final class Layout {

    private Layout() { }

    // Main menu (the lobby): your ship on the left, a big PLAY and five tiles on the right
    static final Rectangle PLAY_BUTTON = new Rectangle(324, 136, 452, 92);

    static final Rectangle HANGAR_BUTTON = new Rectangle(324, 240, 144, 104);

    static final Rectangle QUESTS_BUTTON = new Rectangle(478, 240, 144, 104);

    static final Rectangle ACHIEVEMENTS_BUTTON = new Rectangle(632, 240, 144, 104);

    static final Rectangle SETTINGS_BUTTON = new Rectangle(324, 354, 221, 60);

    static final Rectangle HOWTO_BUTTON = new Rectangle(555, 354, 221, 60);

    // The arrows either side of the ship's name: show another ship (Adventure, Hardcore, Easy, Moderate, Hard, Expedition)
    static final Rectangle LOBBY_SHIP_PREV = new Rectangle(36, 150, 30, 30);

    static final Rectangle LOBBY_SHIP_NEXT = new Rectangle(262, 150, 30, 30);

    // The pilot level screen: one tab per ship (each levels up on its own, see GamePanel.shipIndex),
    // and the button on the pause screen
    static final Rectangle[] PROGRESS_SHIP_TABS = {
        new Rectangle(56, 62, 108, 26), new Rectangle(172, 62, 108, 26), new Rectangle(288, 62, 108, 26),
        new Rectangle(404, 62, 108, 26), new Rectangle(520, 62, 108, 26), new Rectangle(636, 62, 108, 26)
    };

    static final Rectangle PAUSE_QUESTS_BUTTON = new Rectangle(300, 372, 200, 32);

    // The paint shop (see PaintShop): the ship's stand on the left, the slot tabs and the item cards on the right
    static final Rectangle PAINT_STAND = new Rectangle(30, 92, 310, 440);
    static final Rectangle[] PAINT_TABS = {
        new Rectangle(356, 92, 96, 28), new Rectangle(458, 92, 96, 28), new Rectangle(560, 92, 96, 28), new Rectangle(662, 92, 108, 28)
    };
    static final int PAINT_COLUMNS = 3;

    /** The card for item i of a paint shop tab: three to a row. */
    static Rectangle paintCard(int i) {
        return new Rectangle(356 + (i % PAINT_COLUMNS) * 140, 130 + (i / PAINT_COLUMNS) * 94, 134, 86);
    }

    // The Pilot level screen for a ship at the top level: the day's bounties, weapon mastery, and the
    // buttons to the paint shop and the Boss Rush (see ProgressScreen.drawEndgame)
    static final Rectangle HUB_BOUNTIES = new Rectangle(40, 226, 420, 244);
    static final Rectangle HUB_MASTERY = new Rectangle(470, 226, 290, 244);
    static final Rectangle HUB_PAINT_BUTTON = new Rectangle(40, 482, 350, 44);
    static final Rectangle HUB_RUSH_BUTTON = new Rectangle(410, 482, 350, 44);

    // The main-menu hangar's PAINT button, beside the reset (a top-level ship only, see PaintShop)
    static final Rectangle MENU_PAINT_BUTTON = new Rectangle(226, 478, 94, 38);
    static final Rectangle MENU_RESET_SHORT = new Rectangle(30, 478, 190, 38);

    // Mode and difficulty cards
    static final Rectangle HARDCORE_BUTTON = new Rectangle(28, 160, 178, 318);

    static final Rectangle ADVENTURE_BUTTON = new Rectangle(218, 160, 178, 318);

    static final Rectangle LEVEL_BUTTON = new Rectangle(408, 160, 178, 318);

    static final Rectangle EXPEDITION_BUTTON = new Rectangle(598, 160, 178, 318);

    static final Rectangle EASY_BUTTON = new Rectangle(40, 160, 230, 318);

    static final Rectangle MODERATE_BUTTON = new Rectangle(285, 160, 230, 318);

    static final Rectangle HARD_BUTTON = new Rectangle(530, 160, 230, 318);

    static final Rectangle SELECT_BACK_BUTTON = new Rectangle(320, 500, 160, 40);

    // The settings screen: four cards (Gameplay, Audio, Controls, Save data)
    static final Rectangle SPAWN_BUTTON = new Rectangle(60, 170, 310, 40);      // the spawn amount control

    static final Rectangle[] SPAWN_SEGMENTS = new Rectangle[GamePanel.SpawnRate.values().length];   // FEW, NORMAL, MANY

    static final Rectangle SOUND_BUTTON = new Rectangle(430, 112, 310, 56);

    static final Rectangle MUSIC_BUTTON = new Rectangle(430, 174, 310, 56);

    static final Rectangle RESET_BUTTON = new Rectangle(430, 448, 310, 44);

    static final Rectangle BACK_BUTTON = new Rectangle(320, 532, 160, 40);

    static final Rectangle CHANGE_CONTROLS_BUTTON = new Rectangle(58, 464, 314, 40);   // in the Settings' controls card

    // The Controls screen: a key and an alternate for each action, then RESET and BACK
    static final int CONTROLS_TOP = 118;

    static final int CONTROLS_ROW = 30;

    static final Rectangle[][] CONTROLS_CELLS = new Rectangle[Controls.Action.values().length][Controls.SLOTS];

    static {
        for (int i = 0; i < CONTROLS_CELLS.length; i++) {
            for (int s = 0; s < Controls.SLOTS; s++) {
                CONTROLS_CELLS[i][s] = new Rectangle(426 + s * 134, CONTROLS_TOP + i * CONTROLS_ROW, 122, 26);
            }
        }
    }

    static final Rectangle CONTROLS_RESET = new Rectangle(190, 534, 200, 40);

    static final Rectangle CONTROLS_BACK = new Rectangle(410, 534, 200, 40);

    static {
        int w = (SPAWN_BUTTON.width - 8) / SPAWN_SEGMENTS.length;
        for (int i = 0; i < SPAWN_SEGMENTS.length; i++) {
            SPAWN_SEGMENTS[i] = new Rectangle(SPAWN_BUTTON.x + 4 + i * w, SPAWN_BUTTON.y + 4, w, SPAWN_BUTTON.height - 8);
        }
    }

    // How to play: six tabs and a back button
    static final Rectangle[] HELP_TABS = {
        new Rectangle(68, 76, 104, 34), new Rectangle(180, 76, 104, 34), new Rectangle(292, 76, 104, 34),
        new Rectangle(404, 76, 104, 34), new Rectangle(516, 76, 104, 34), new Rectangle(628, 76, 104, 34)
    };

    static final Rectangle HELP_BACK_BUTTON = new Rectangle(320, 546, 160, 40);

    /** The medals on the achievements screen: a grid of 5 x 4 tiles (they light up under the mouse). */
    static final Rectangle[] ACHIEVEMENT_TILES = new Rectangle[Achievements.total()];

    static {
        for (int i = 0; i < ACHIEVEMENT_TILES.length; i++) {
            ACHIEVEMENT_TILES[i] = new Rectangle(40 + (i % 5) * 146, 126 + (i / 5) * 102, 136, 96);
        }
    }

    // Hangar: one card per upgrade (each with BUY and SELL), undo, repair and launch.
    // The ship's six upgrades fill a grid of 2 x 3 cards.
    static final Rectangle[] UPGRADE_CARDS = new Rectangle[Upgrades.TRACKS];

    static final Rectangle[] BUY_BUTTONS = new Rectangle[Upgrades.TRACKS];

    static final Rectangle[] SELL_BUTTONS = new Rectangle[Upgrades.TRACKS];

    // The Expedition's SPACEMAN tab: the blaster's four upgrades, on bigger 2 x 2 cards
    static final Rectangle[] GEAR_CARDS = new Rectangle[Blaster.TRACKS];

    static final Rectangle[] GEAR_BUY = new Rectangle[Blaster.TRACKS];

    static final Rectangle[] GEAR_SELL = new Rectangle[Blaster.TRACKS];

    static final Rectangle UNDO_BUTTON = new Rectangle(520, 16, 104, 36);

    static final Rectangle REPAIR_BUTTON = new Rectangle(30, 478, 290, 38);

    static final Rectangle LAUNCH_BUTTON = new Rectangle(300, 540, 200, 46);

    // The AUTOPILOT, the hardest upgrade: a slim card of its own beside the launch button
    static final Rectangle AUTOPILOT_CARD = new Rectangle(514, 536, 270, 54);

    static final Rectangle AUTOPILOT_BUY = new Rectangle(514 + 270 - 104, 536 + 15, 94, 26);

    // The hangar's profile tabs (main-menu hangar only): one per mode, in this order
    static final Rectangle[] HANGAR_TABS = {
        new Rectangle(32, 80, 68, 28), new Rectangle(106, 80, 68, 28),
        new Rectangle(180, 80, 68, 28), new Rectangle(254, 80, 68, 28)
    };

    static final GamePanel.GameMode[] HANGAR_TAB_MODES = {
        GamePanel.GameMode.ADVENTURE, GamePanel.GameMode.HARDCORE, GamePanel.GameMode.LEVEL, GamePanel.GameMode.EXPEDITION
    };

    // With the Expedition ship on show: SHIP or SPACEMAN (see SpacemanGear). In the menu hangar
    // they sit under the mode tabs; at the upgrade station between sectors, at the top.
    static final Rectangle[] GEAR_TABS = {new Rectangle(32, 113, 142, 22), new Rectangle(180, 113, 142, 22)};

    static final Rectangle[] GEAR_TABS_STATION = {new Rectangle(32, 80, 142, 28), new Rectangle(180, 80, 142, 28)};

    // Under the LEVEL tab, when it is picked: the Easy, Moderate and Hard ships
    static final Rectangle[] LEVEL_SHIP_TABS = {
        new Rectangle(32, 113, 92, 22), new Rectangle(130, 113, 92, 22), new Rectangle(228, 113, 94, 22)
    };

    static final Rectangle MENU_RESET_BUTTON = new Rectangle(30, 478, 290, 38);

    // Full-power abilities: Q and E, shown in the top-right corner (click them too)
    static final Rectangle[] ABILITY_SLOTS = {new Rectangle(642, 68, 72, 36), new Rectangle(720, 68, 72, 36)};

    // Pop-up windows (pause, mission complete, game over, the end)
    static final Rectangle MODAL_PRIMARY = new Rectangle(215, 432, 180, 46);

    static final Rectangle MODAL_SECONDARY = new Rectangle(405, 432, 180, 46);

    static final Rectangle RESULTS_PRIMARY = new Rectangle(215, 474, 180, 46);     // the results after a game

    static final Rectangle RESULTS_SECONDARY = new Rectangle(405, 474, 180, 46);

    static final Rectangle VICTORY_BUTTON = new Rectangle(310, 480, 180, 46);

    static final Rectangle VICTORY_FIND_BUTTON = new Rectangle(206, 480, 190, 46);    // the lonely ending: go and find her

    static final Rectangle VICTORY_MENU_SIDE = new Rectangle(408, 480, 186, 46);      // ...or back to the menu

    // Expedition mode (drawn by ExpeditionScreens)
    static final Rectangle[] RADAR_CARDS = {
        new Rectangle(450, 92, 320, 108), new Rectangle(450, 210, 320, 108), new Rectangle(450, 328, 320, 108)
    };

    static final Rectangle RADAR_LAUNCH = new Rectangle(450, 500, 150, 44);

    static final Rectangle RADAR_OUTFIT = new Rectangle(612, 500, 158, 44);

    static final Rectangle RADAR_MENU = new Rectangle(30, 540, 110, 36);

    static final Rectangle SCAN_LAND = new Rectangle(214, 488, 180, 46);

    static final Rectangle SCAN_LEAVE = new Rectangle(406, 488, 180, 46);

    static final Rectangle SCAN_LAND_ONLY = new Rectangle(250, 488, 300, 46);

    static final Rectangle SCAN_OUTFIT = new Rectangle(620, 540, 150, 40);

    static final Rectangle[] OUTFIT_CARDS = {
        new Rectangle(28, 92, 178, 206), new Rectangle(218, 92, 178, 206),
        new Rectangle(408, 92, 178, 206), new Rectangle(598, 92, 178, 206)
    };

    static final Rectangle[] OUTFIT_BUY = {
        new Rectangle(42, 252, 150, 34), new Rectangle(232, 252, 150, 34),
        new Rectangle(422, 252, 150, 34), new Rectangle(612, 252, 150, 34)
    };

    static final Rectangle[] OUTFIT_ALLY_CARDS = {
        new Rectangle(28, 314, 368, 146), new Rectangle(408, 314, 368, 146)
    };

    static final Rectangle[] OUTFIT_HIRE = {
        new Rectangle(238, 412, 144, 34), new Rectangle(618, 412, 144, 34)
    };

    static final Rectangle OUTFIT_BACK = new Rectangle(320, 530, 160, 40);

    static final Rectangle PLANET_TAKEOFF = new Rectangle(310, 408, 180, 46);

    // In-game quick shop (bottom bar): rapid fire, shield, repair kit, ammo.
    // Shields and repair kits cost more every time you buy one in the same mission.
    static final Rectangle[] QUICK_SLOTS = new Rectangle[5];

    static {
        for (int i = 0; i < Upgrades.TRACKS; i++) {

            UPGRADE_CARDS[i] = new Rectangle(345 + (i % 2) * 226, 72 + (i / 2) * 153, 214, 144);

            Rectangle c = UPGRADE_CARDS[i];
            BUY_BUTTONS[i] = new Rectangle(c.x + 10, c.y + c.height - 33, c.width - 20 - 74, 25);
            SELL_BUTTONS[i] = new Rectangle(c.x + c.width - 10 - 68, c.y + c.height - 33, 68, 25);
        }

        for (int i = 0; i < Blaster.TRACKS; i++) {

            GEAR_CARDS[i] = new Rectangle(345 + (i % 2) * 226, 72 + (i / 2) * 230, 214, 220);

            Rectangle c = GEAR_CARDS[i];
            GEAR_BUY[i] = new Rectangle(c.x + 12, c.y + c.height - 46, c.width - 24 - 72, 34);
            GEAR_SELL[i] = new Rectangle(c.x + c.width - 12 - 66, c.y + c.height - 46, 66, 34);
        }

        // Five quick-shop slots share the bottom bar, right of the ammo and systems panel
        for (int i = 0; i < QUICK_SLOTS.length; i++) {
            QUICK_SLOTS[i] = new Rectangle(352 + i * 89, 548, 83, 46);
        }
    }
}
