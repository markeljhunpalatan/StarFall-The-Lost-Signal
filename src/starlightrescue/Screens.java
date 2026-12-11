package starlightrescue;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.EnumMap;
import java.util.Map;

/**
 * Paints the game: it picks the screen for the game's state and lets it draw itself.
 *
 * Each screen is its own class that extends Screen (the lobby, the hangar, the battle
 * HUD, the results, ...), so this class only holds one of each, the background behind
 * them, and the achievement pop-up over everything. GamePanel RUNS the game; the
 * screens only PAINT it. The shared colours, fonts and widgets are in UI.java.
 */
final class Screens {

    private static final int W = GamePanel.SCREEN_WIDTH;
    private static final int H = GamePanel.SCREEN_HEIGHT;

    final GamePanel game;

    // One of each screen (they can draw parts of each other: the results draw over the battle)
    final OpeningScreen opening;
    final LobbyScreen lobby;
    final ModeSelectScreen modeSelect;
    final SettingsScreen settings;
    final HelpScreen help;
    final StoryScreen story;
    final HangarScreen hangar;
    final TitleCardScreen titleCard;
    final BattleScreen battle;
    final ResultsScreen results;
    final GameOverScreen gameOver;
    final AchievementsScreen achievements;
    final ProgressScreen progress;
    final PaintShopScreen paintShop;

    /** Which screen paints each state of the game (the rest are drawn by their own classes, see paint). */
    private final Map<GamePanel.GameState, Screen> byState = new EnumMap<>(GamePanel.GameState.class);

    // Pictures that are painted once and then copied (painting big gradients every frame is slow)
    private BufferedImage menuImage;

    Screens(GamePanel game) {

        this.game = game;

        opening = new OpeningScreen(this);
        lobby = new LobbyScreen(this);
        modeSelect = new ModeSelectScreen(this);
        settings = new SettingsScreen(this);
        help = new HelpScreen(this);
        story = new StoryScreen(this);
        hangar = new HangarScreen(this);
        titleCard = new TitleCardScreen(this);
        battle = new BattleScreen(this);
        results = new ResultsScreen(this);
        gameOver = new GameOverScreen(this);
        achievements = new AchievementsScreen(this);
        progress = new ProgressScreen(this);
        paintShop = new PaintShopScreen(this);

        byState.put(GamePanel.GameState.OPENING, opening);
        byState.put(GamePanel.GameState.LAUNCH, opening);
        byState.put(GamePanel.GameState.MENU, lobby);
        byState.put(GamePanel.GameState.MODE_SELECT, modeSelect);
        byState.put(GamePanel.GameState.DIFFICULTY_SELECT, modeSelect);
        byState.put(GamePanel.GameState.SETTINGS, settings);
        byState.put(GamePanel.GameState.CONTROLS, settings);
        byState.put(GamePanel.GameState.INSTRUCTIONS, help);
        byState.put(GamePanel.GameState.STORY, story);
        byState.put(GamePanel.GameState.UPGRADE, hangar);
        byState.put(GamePanel.GameState.TITLE_CARD, titleCard);
        byState.put(GamePanel.GameState.PLAYING, battle);
        byState.put(GamePanel.GameState.PAUSED, results);
        byState.put(GamePanel.GameState.MISSION_COMPLETE, results);
        byState.put(GamePanel.GameState.VICTORY, results);
        byState.put(GamePanel.GameState.GAME_OVER, gameOver);
        byState.put(GamePanel.GameState.ACHIEVEMENTS, achievements);
        byState.put(GamePanel.GameState.PROGRESS, progress);
        byState.put(GamePanel.GameState.PAINT_SHOP, paintShop);
    }

    void paint(Graphics2D g) {

        if (!onPlanet()) {
            drawBackground(g);
        }

        Screen screen = byState.get(game.currentState);
        if (screen != null) {
            screen.draw(g);
        } else {
            // The cut scenes and the Expedition's screens draw themselves
            switch (game.currentState) {
                case WARP:    WormholeWarp.draw(g, game.warpTick, game.previewPlayer, game.background, game.warpPassenger); break;
                case ASCENSION: AscensionScene.draw(g, game.ascension, game.previewPlayer); break;
                case SHOWCASE:  ShowcaseScene.draw(g, game.showcase, game.previewPlayer); break;
                case FINALE:  ExpeditionFinale.draw(g, game.finaleTick, game.planetLevel, game.previewPlayer, game.background); break;
                case TAKEOFF: PlanetTakeoff.draw(g, game.takeoffTick, game.planetLevel, game.takeoffLandX, game.previewPlayer, game.background); break;
                case RADAR:   game.expeditionScreens.drawRadar(g); break;
                case SCAN:    game.expeditionScreens.drawScan(g); break;
                case OUTFIT:  game.expeditionScreens.drawOutfit(g); break;
                case PLANET:  game.planetLevel.draw(g); game.expeditionScreens.drawPlanetHud(g); break;
                default:      break;
            }
        }

        achievements.drawAchievementToast(g);
    }

    /** On a planet the planet's own sky fills the screen, so the space background is skipped. */
    boolean onPlanet() {
        return game.planetLevel != null
            && (game.currentState == GamePanel.GameState.PLANET
                || game.currentState == GamePanel.GameState.PAUSED
                || game.currentState == GamePanel.GameState.GAME_OVER);
    }

    /** What is behind the pause and game-over screens: the space battle, or the planet you are on. */
    void drawBattleOrPlanet(Graphics2D g) {

        if (!onPlanet()) {
            battle.drawGameplay(g);
            return;
        }

        game.planetLevel.draw(g);
        if (game.currentState == GamePanel.GameState.PAUSED) {
            game.expeditionScreens.drawPlanetHud(g);
        }
    }

    // ===============================================================
    // BACKGROUND
    // ===============================================================

    private boolean isMenuScreen() {

        switch (game.currentState) {
            case OPENING:
            case LAUNCH:
            case MENU:
            case MODE_SELECT:
            case DIFFICULTY_SELECT:
            case SETTINGS:
            case CONTROLS:
            case INSTRUCTIONS:
                return true;
            default:
                return false;
        }
    }

    private void drawBackground(Graphics2D g) {

        if (isMenuScreen() && game.menuBackground != null) {

            // The menu picture is scaled and darkened once, then copied each frame
            if (menuImage == null) {
                menuImage = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
                Graphics2D m = menuImage.createGraphics();

                double scale = Math.max((double) W / game.menuBackground.getWidth(),
                                        (double) H / game.menuBackground.getHeight());
                int dw = (int) (game.menuBackground.getWidth() * scale);
                int dh = (int) (game.menuBackground.getHeight() * scale);
                m.drawImage(game.menuBackground, (W - dw) / 2, (H - dh) / 2, dw, dh, null);

                // Darken the picture so every menu stays easy to read
                m.setPaint(new GradientPaint(0, 0, new Color(4, 6, 22, 120), 0, H, new Color(4, 6, 22, 200)));
                m.fillRect(0, 0, W, H);
                m.dispose();
            }

            g.drawImage(menuImage, 0, 0, null);

        } else {

            boolean still = isMenuScreen()
                || game.currentState == GamePanel.GameState.UPGRADE
                || game.currentState == GamePanel.GameState.STORY
                || game.currentState == GamePanel.GameState.VICTORY
                || game.currentState == GamePanel.GameState.RADAR
                || game.currentState == GamePanel.GameState.SCAN
                || game.currentState == GamePanel.GameState.OUTFIT;

            game.background.draw(g, still ? 0.0 : game.progress());

            // The lobby and the mode and difficulty choices share the spiral galaxy
            if (game.currentState == GamePanel.GameState.MENU
                    || game.currentState == GamePanel.GameState.MODE_SELECT
                    || game.currentState == GamePanel.GameState.DIFFICULTY_SELECT) {
                LobbyBackdrop.draw(g, game.frame);
            }
        }

        if (isMenuScreen() || game.currentState == GamePanel.GameState.UPGRADE) {
            UI.vignette(g, W, H);
        }
    }
}
