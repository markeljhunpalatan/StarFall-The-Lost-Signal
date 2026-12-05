package starlightrescue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;

/**
 * Choosing a mode (Hardcore, Adventure, Level, Expedition) and a Level difficulty.
 */
final class ModeSelectScreen extends Screen {

    ModeSelectScreen(Screens screens) {
        super(screens);
    }

    /** The mode cards, then the difficulty cards. */
    @Override
    void draw(Graphics2D g) {
        if (game.currentState == GamePanel.GameState.MODE_SELECT) {
            drawModeSelect(g);
        } else {
            drawDifficultySelect(g);
        }
    }

    private void drawModeSelect(Graphics2D g) {

        heading(g, "Choose a mode", "Every mode flies the ship you build in the hangar.", 92);

        modeCard(g, Layout.HARDCORE_BUTTON, GamePanel.GameMode.HARDCORE, UI.Icon.SKULL, "Hardcore", UI.RED,
            "Endless waves that keep getting faster. How long can you last?",
            new String[]{"A boss every few waves", "Guardian shields", "Aliens learn to dodge"},
            "hardcore", null);

        modeCard(g, Layout.ADVENTURE_BUTTON, GamePanel.GameMode.ADVENTURE, UI.Icon.PLANET, "Adventure", UI.CYAN,
            "The full story. Follow the signal and bring her home.",
            new String[]{"4 missions, 5 bosses", "Story scenes", "Upgrade between"},
            "adventure", "STORY");

        modeCard(g, Layout.LEVEL_BUTTON, GamePanel.GameMode.LEVEL, UI.Icon.TARGET, "Level", UI.GOLD,
            "Endless rounds, tougher each time. Each difficulty has its own ship.",
            new String[]{"Easy, moderate, hard", "Bosses every round", "Upgrade between"},
            null, null);

        modeCard(g, Layout.EXPEDITION_BUTTON, GamePanel.GameMode.EXPEDITION, UI.Icon.STAR, "Expedition", UI.GREEN,
            "Scan random planets for her ship. Land and fight on foot.",
            new String[]{"New worlds every run", "Giant monsters", "Blaster and allies"},
            "expedition", "NEW");

        UI.button(g, Layout.SELECT_BACK_BUTTON, "BACK", UI.VIOLET, hover(Layout.SELECT_BACK_BUTTON), true, game.frame);
    }

    private void modeCard(Graphics2D g, Rectangle r, GamePanel.GameMode mode, UI.Icon icon, String title, Color accent,
                          String description, String[] features, String bestKey, String badge) {

        if (!game.progression.modeUnlocked(mode)) {
            lockedModeCard(g, r, mode, title, accent, description);
            return;
        }

        boolean hover = hover(r);
        Rectangle c = card(g, r, accent, hover);
        int cx = c.x + c.width / 2;

        iconBadge(g, icon, cx, c.y + 56, 30, accent);

        if (badge != null) {
            g.setFont(UI.bold(10f));
            int bw = UI.width(g, badge) + 12;
            UI.badge(g, badge, c.x + c.width - bw - 12, c.y + 14, accent);
        }

        UI.fit(g, title, true, 22f, c.width - 24);
        g.setColor(Color.WHITE);
        UI.center(g, title, cx, c.y + 122);

        g.setFont(UI.plain(12f));
        g.setColor(UI.alpha(UI.TEXT, 210));
        paragraphCentered(g, description, cx, c.y + 146, c.width - 26, 16);

        g.setColor(UI.alpha(Color.WHITE, 30));
        g.fillRect(c.x + 16, c.y + 200, c.width - 32, 1);

        for (int i = 0; i < features.length; i++) {
            int fy = c.y + 226 + i * 22;
            UI.icon(g, UI.Icon.STAR, c.x + 22, fy - 4, 10, accent);
            UI.fit(g, features[i], false, 12f, c.width - 48);
            g.setColor(UI.TEXT);
            g.drawString(features[i], c.x + 34, fy);
        }

        if (bestKey != null) {
            g.setFont(UI.plain(11f));
            g.setColor(UI.MUTED);
            g.drawString("Best score", c.x + 16, c.y + c.height - 18);
            g.setFont(UI.bold(12f));
            g.setColor(UI.GOLD);
            UI.right(g, fmt(game.saves.bestFor(bestKey)), c.x + c.width - 16, c.y + c.height - 18);
        }
    }

    /**
     * A mode you can't play yet: greyed out, with a lock, the pilot level it opens at and
     * how close you are. It shakes when clicked.
     */
    private void lockedModeCard(Graphics2D g, Rectangle r, GamePanel.GameMode mode, String title, Color accent,
                                String description) {

        int age = game.frame - game.lockedClickFrame;
        int shake = (game.lockedMode == mode && age < 24) ? (int) Math.round(Math.sin(age * 1.7) * (24 - age) / 3.0) : 0;
        Color dim = UI.mix(accent, new Color(70, 74, 92), 0.7);
        Rectangle c = card(g, new Rectangle(r.x + shake, r.y, r.width, r.height), dim, false);
        int cx = c.x + c.width / 2;

        iconBadge(g, UI.Icon.LOCK, cx, c.y + 56, 30, dim);

        g.setFont(UI.bold(10f));
        int bw = UI.width(g, "LOCKED") + 12;
        UI.badge(g, "LOCKED", c.x + c.width - bw - 12, c.y + 14, (shake != 0) ? UI.RED : dim);

        UI.fit(g, title, true, 22f, c.width - 24);
        g.setColor(UI.alpha(Color.WHITE, 150));
        UI.center(g, title, cx, c.y + 122);

        g.setFont(UI.plain(12f));
        g.setColor(UI.alpha(UI.TEXT, 120));
        paragraphCentered(g, description, cx, c.y + 146, c.width - 26, 16);

        g.setColor(UI.alpha(Color.WHITE, 30));
        g.fillRect(c.x + 16, c.y + 200, c.width - 32, 1);

        // The level it opens at, and how close you are
        int need = mode.unlockLevel;
        int have = Math.min(need, game.progression.pilotLevel());
        g.setFont(UI.bold(10f));
        g.setColor(UI.alpha(accent, 210));
        UI.center(g, "UNLOCKS AT", cx, c.y + 226);
        g.setFont(UI.bold(22f));
        g.setColor(Color.WHITE);
        UI.center(g, "LEVEL " + need, cx, c.y + 252);

        int barW = c.width - 44;
        UI.segments(g, cx - barW / 2, c.y + 264, barW, 8, need, have, accent);

        g.setFont(UI.plain(11f));
        g.setColor(UI.MUTED);
        UI.center(g, "Your pilot level: " + game.progression.pilotLevel(), cx, c.y + 290);
        String how = (mode == GamePanel.GameMode.EXPEDITION) ? "or finish Adventure" : "Level up any ship to open it";
        UI.fit(g, how, false, 11f, c.width - 24);
        g.setColor(UI.alpha(UI.MUTED, 170));
        UI.center(g, how, cx, c.y + c.height - 14);
    }

    private void drawDifficultySelect(Graphics2D g) {

        heading(g, "Choose a difficulty", "Every level runs until your ship is destroyed, in rounds that get harder. Each has its own ship.", 92);

        Color[] accents = {UI.GREEN, UI.GOLD, UI.RED};
        Rectangle[] cards = {Layout.EASY_BUTTON, Layout.MODERATE_BUTTON, Layout.HARD_BUTTON};
        String[] names = {"Easy", "Moderate", "Hard"};
        int[] threat = {1, 3, 5};

        for (int i = 0; i < 3; i++) {
            levelCard(g, cards[i], names[i], accents[i], Mission.LEVELS[i], threat[i],
                      "level_" + GamePanel.Difficulty.values()[i].name().toLowerCase());
        }

        UI.button(g, Layout.SELECT_BACK_BUTTON, "BACK", UI.VIOLET, hover(Layout.SELECT_BACK_BUTTON), true, game.frame);
    }

    private void levelCard(Graphics2D g, Rectangle r, String title, Color accent, Mission m, int threat, String bestKey) {

        boolean hover = hover(r);
        Rectangle c = card(g, r, accent, hover);
        int cx = c.x + c.width / 2;

        g.setFont(UI.bold(26f));
        g.setColor(Color.WHITE);
        UI.center(g, title, cx, c.y + 50);

        UI.segments(g, cx - 60, c.y + 64, 120, 8, 5, threat, accent);

        GamePanel.Difficulty difficulty = GamePanel.Difficulty.values()[java.util.Arrays.asList(Mission.LEVELS).indexOf(m)];
        Upgrades ship = game.levelProfiles.get(difficulty);

        String hazards = (m.meteorEvery > 0) ? "Rocks, meteors" : (m.asteroidEvery > 0 ? "Asteroids" : "None");

        String[][] rows = {
            {"Each round", m.target + " aliens"},
            {"Bosses", roundBossText(m)},
            {"Hazards", hazards}
        };

        for (int i = 0; i < rows.length; i++) {
            int ry = c.y + 104 + i * 28;
            g.setFont(UI.plain(13f));
            g.setColor(UI.MUTED);
            g.drawString(rows[i][0], c.x + 22, ry);
            g.setFont(UI.bold(13f));
            g.setColor(Color.WHITE);
            UI.right(g, rows[i][1], c.x + c.width - 22, ry);

            g.setColor(UI.alpha(Color.WHITE, 18));
            g.fillRect(c.x + 22, ry + 10, c.width - 44, 1);
        }

        // This difficulty's own ship: its class, level, weapon and lives, and its credits
        int sy = c.y + 178;
        g.setColor(new Color(0, 0, 0, 70));
        UI.pixelFill(g, c.x + 14, sy, c.width - 28, 82, 14);
        g.setColor(UI.alpha(accent, 70));
        UI.pixelDraw(g, c.x + 14, sy, c.width - 28, 82, 14);

        // Header: "YOUR SHIP · 20% off" on the left, its credits on the right
        g.setFont(UI.bold(10f));
        g.setColor(accent);
        UI.trackedLeft(g, "YOUR SHIP", c.x + 26, sy + 18, 1.5f);
        int hx = c.x + 26 + UI.width(g, "YOUR SHIP") + (int) (1.5f * 8);
        g.setFont(UI.plain(10.5f));
        g.setColor(UI.MUTED);
        g.drawString("  ·  " + priceNote(ship), hx, sy + 18);

        g.setFont(UI.bold(12f));
        String credits = fmtShort(ship.getCredits());
        int cw = UI.width(g, credits);
        UI.icon(g, UI.Icon.COIN, c.x + c.width - 26 - cw - 9, sy + 14, 8, UI.GOLD);
        g.setColor(UI.GOLD);
        UI.right(g, credits, c.x + c.width - 26, sy + 18);

        // The ship itself, then its class, level, weapon, lives and upgrades
        game.previewPlayer.setLoadout(ship);
        Graphics2D sg = (Graphics2D) g.create();
        sg.clipRect(c.x + 16, sy + 24, 74, 56);
        sg.translate(c.x + 60, sy + 52);
        sg.scale(0.8, 0.8);
        game.previewPlayer.placeAt(-30, -20);
        game.previewPlayer.draw(sg);
        sg.dispose();

        g.setFont(UI.bold(14f));
        g.setColor(Color.WHITE);
        g.drawString(capitalize(ship.getShipClass()), c.x + 96, sy + 42);
        g.setFont(UI.plain(11f));
        g.setColor(UI.TEXT);
        g.drawString("Lv " + ship.playerLevel() + "  ·  " + weaponName(ship.getWeaponLevel()), c.x + 96, sy + 58);
        g.setColor(UI.MUTED);
        g.drawString((GamePanel.START_LIVES + ship.getHullLevel()) + " lives  ·  " + ship.purchases() + "/" + Upgrades.totalSteps() + " upgrades", c.x + 96, sy + 73);

        g.setFont(UI.plain(12f));
        g.setColor(UI.alpha(accent, 230));
        if (firstRoundBosses(m) == 0) {
            UI.center(g, "A gentle start: round 1 has no boss", cx, c.y + 280);
        } else {
            UI.center(g, bossList(m), cx, c.y + 280);
        }

        g.setFont(UI.plain(12f));
        g.setColor(UI.MUTED);
        g.drawString("Best", c.x + 20, c.y + c.height - 16);
        int bestRound = game.saves.bestFor(bestKey + "_round");
        g.setFont(UI.bold(13f));
        g.setColor(UI.GOLD);
        String best = fmt(game.saves.bestFor(bestKey));
        UI.right(g, best, c.x + c.width - 20, c.y + c.height - 16);
        if (bestRound > 0) {
            int bw = UI.width(g, best);
            g.setFont(UI.plain(12f));
            g.setColor(UI.TEXT);
            UI.right(g, "round " + bestRound + "  ·  ", c.x + c.width - 20 - bw, c.y + c.height - 16);
        }
    }

    /** How many bosses a level's first round has. */
    private static int firstRoundBosses(Mission m) {

        int n = 0;

        for (Mission.BossSpec spec : m.bosses) {
            if (spec.fromRound == 0) {
                n++;
            }
        }

        return n;
    }

    /** "2 each round", "1 each round", or "From round 2". */
    private static String roundBossText(Mission m) {

        int first = firstRoundBosses(m);

        if (first > 0) {
            return first + " each round";
        }

        return m.bosses.isEmpty() ? "None" : "From round " + (m.bosses.get(0).fromRound + 1);
    }

    private static String bossList(Mission m) {

        StringBuilder text = new StringBuilder();

        for (Mission.BossSpec spec : m.bosses) {
            if (text.length() > 0) {
                text.append(" then ");
            }
            text.append(capitalizeWords(spec.name));
        }

        return text.toString();
    }

    private static String weaponName(int level) {
        String[] names = {"Single shot", "Twin shot", "Triple spread", "5-way spread"};
        return names[Math.max(0, Math.min(3, level - 1))];
    }
}
