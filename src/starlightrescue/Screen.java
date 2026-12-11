package starlightrescue;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

/**
 * One screen of the game (the lobby, the hangar, the battle HUD, ...). Each kind of screen
 * extends this class and paints itself in draw(); the widgets and text helpers they share
 * are here. Screens picks the right screen for the game's state.
 */
abstract class Screen {

    protected static final int W = GamePanel.SCREEN_WIDTH;
    protected static final int H = GamePanel.SCREEN_HEIGHT;

    protected final GamePanel game;
    protected final Screens screens;

    /** Paints this screen for the game's current state. */
    abstract void draw(Graphics2D g);

    protected static final UI.Icon[] TRACK_ICONS =
        {UI.Icon.CANNON, UI.Icon.AMMO, UI.Icon.ENGINE, UI.Icon.ARMOR, UI.Icon.TARGET, UI.Icon.MAGNET};

    protected static final UI.Icon[] PART_ICONS = {UI.Icon.CANNON, UI.Icon.AMMO, UI.Icon.ENGINE};

    protected static final UI.Icon[] QUICK_ICONS = {UI.Icon.BOLT, UI.Icon.SHIELD, UI.Icon.WRENCH, UI.Icon.AMMO, UI.Icon.SHIP};

    protected static final Color[] QUICK_COLORS = {UI.ORANGE, UI.CYAN, UI.GREEN, UI.GOLD, UI.MAGENTA};

    protected static final String[] QUICK_LABELS = {"Rapid", "Shield", "Repair", "Ammo", "Ally"};

    Screen(Screens screens) {
        this.screens = screens;
        this.game = screens.game;
    }

    protected boolean hover(Rectangle r) {
        return game.hoveredButton == r;
    }

    /** The key the player has set for an action (see Controls), e.g. "Space". */
    protected String key(Controls.Action action) {
        return game.controls.keyName(action);
    }

    protected static String fmt(int n) {
        return String.format("%,d", n);
    }

    protected static String time(int ticks) {
        int seconds = ticks / GamePanel.TICKS_PER_SECOND;
        return (seconds / 60) + ":" + String.format("%02d", seconds % 60);
    }

    /** Splits text into lines that fit inside maxWidth pixels (uses the current font). */
    protected static List<String> wrap(Graphics2D g, String text, int maxWidth) {

        FontMetrics metrics = g.getFontMetrics();
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();

        for (String word : text.split(" ")) {

            String attempt = (line.length() == 0) ? word : line + " " + word;

            if (metrics.stringWidth(attempt) > maxWidth && line.length() > 0) {
                lines.add(line.toString());
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(attempt);
            }
        }

        if (line.length() > 0) {
            lines.add(line.toString());
        }

        return lines;
    }

    /** Draws wrapped text and returns the y position after the last line. */
    protected static int paragraph(Graphics2D g, String text, int x, int y, int maxWidth, int lineHeight) {

        for (String line : wrap(g, text, maxWidth)) {
            g.drawString(line, x, y);
            y += lineHeight;
        }

        return y;
    }

    protected static void paragraphCentered(Graphics2D g, String text, int cx, int y, int maxWidth, int lineHeight) {

        for (String line : wrap(g, text, maxWidth)) {
            UI.center(g, line, cx, y);
            y += lineHeight;
        }
    }

    /** The big letter-spaced game title, shrunk to fit if the name is long. */
    protected void drawTitle(Graphics2D g, int baseline, float size) {

        String title = Story.TITLE;
        float tracking = size * 0.26f;
        g.setFont(UI.bold(size));

        while (size > 20 && UI.trackedWidth(g, title, tracking) > 700) {
            size -= 2;
            tracking = size * 0.26f;
            g.setFont(UI.bold(size));
        }

        UI.title(g, title, W / 2, baseline, tracking, new Color(255, 246, 214), UI.GOLD, (int) (size / 10));

        g.setFont(UI.bold(Math.max(11f, size * 0.24f)));
        float subTracking = 5f;
        int sw = UI.trackedWidth(g, Story.SUBTITLE, subTracking);
        int sy = baseline + (int) (size * 0.62f);

        g.setColor(UI.alpha(UI.TEXT, 225));
        UI.tracked(g, Story.SUBTITLE, W / 2, sy, subTracking);

        g.setColor(UI.alpha(UI.GOLD, 140));
        g.fillRect(W / 2 - sw / 2 - 58, sy - 5, 42, 1);
        g.fillRect(W / 2 + sw / 2 + 16, sy - 5, 42, 1);
    }

    /** A screen heading: a title and a quieter line under it. */
    protected void heading(Graphics2D g, String title, String subtitle, int y) {

        g.setFont(UI.bold(30f));
        UI.title(g, title, W / 2, y, 1.5f, Color.WHITE, new Color(200, 220, 255), 0);

        if (subtitle != null) {
            g.setFont(UI.plain(14f));
            g.setColor(UI.MUTED);
            UI.center(g, subtitle, W / 2, y + 26);
        }
    }

    /** A selectable card with a coloured top edge. It lifts a little under the mouse. */
    protected Rectangle card(Graphics2D g, Rectangle r, Color accent, boolean hover) {

        int lift = hover ? 5 : 0;
        Rectangle c = new Rectangle(r.x, r.y - lift, r.width, r.height);

        if (hover) {
            for (int i = 6; i >= 1; i--) {
                g.setColor(UI.alpha(accent, 10));
                UI.pixelFill(g, c.x - i * 2, c.y - i * 2, c.width + i * 4, c.height + i * 4, 22 + i * 4);
            }
        }

        UI.glass(g, c.x, c.y, c.width, c.height, 20, hover ? accent : UI.mix(accent, UI.DARK, 0.45));

        g.setPaint(new GradientPaint(c.x, c.y, accent, c.x + c.width, c.y, UI.alpha(accent, 0)));
        UI.pixelFill(g, c.x + 14, c.y, c.width - 28, 3, 3);

        return c;
    }

    /** A round badge with an icon inside. */
    protected static void iconBadge(Graphics2D g, UI.Icon icon, int cx, int cy, int radius, Color accent) {

        g.setPaint(new RadialGradientPaint(new Point2D.Float(cx, cy - radius / 3f), radius * 1.2f,
            new float[]{0f, 1f}, new Color[]{UI.alpha(accent, 110), UI.alpha(accent, 25)}));
        UI.pixelOval(g, cx - radius, cy - radius, radius * 2, radius * 2, true);

        g.setStroke(new BasicStroke(1.5f));
        g.setColor(UI.alpha(accent, 200));
        UI.pixelOval(g, cx - radius, cy - radius, radius * 2, radius * 2, false);

        UI.icon(g, icon, cx, cy, (int) (radius * 1.05), Color.WHITE);
    }

    /** A small glass chip showing the wallet. */
    protected void walletChip(Graphics2D g, int x, int y, int w, int h, float textSize) {

        UI.glass(g, x, y, w, h, h, UI.GOLD);
        UI.icon(g, UI.Icon.COIN, x + h / 2 + 2, y + h / 2, h - 18, UI.GOLD);

        g.setFont(UI.bold(textSize));
        g.setColor(Color.WHITE);
        g.drawString(fmt(game.hangar.getCredits()), x + h - 2, y + h / 2 + (int) (textSize * 0.36f));
    }

    protected static double clamp01(double v) {
        return Math.max(0.0, Math.min(1.0, v));
    }

    /** A small gold diamond, the ornament used around the title and the prompt. */
    protected static void introDiamond(Graphics2D g, int cx, int cy, int r, Color c) {
        g.setColor(c);
        g.fillPolygon(new int[]{cx, cx + r, cx, cx - r}, new int[]{cy - r, cy, cy + r, cy}, 4);
    }

    protected static String capitalize(String text) {
        return text.charAt(0) + text.substring(1).toLowerCase();
    }

    protected static String modeName(GamePanel.GameMode mode) {
        return capitalize(mode.name());
    }

    /** The colour of a medal tier. */
    protected static Color tierColor(Achievements.Tier tier) {
        switch (tier) {
            case GOLD:   return new Color(255, 207, 72);
            case SILVER: return new Color(205, 215, 232);
            default:     return new Color(220, 145, 78);
        }
    }

    protected static double ease(double v) {
        v = Math.max(0, Math.min(1, v));
        return v * v * (3 - 2 * v);
    }

    /** How a ship's prices compare to the usual ones: "20% off", "usual prices", "25% pricier". */
    protected static String priceNote(Upgrades ship) {

        int percent = (int) Math.round((ship.getPriceScale() - 1.0) * 100);

        if (percent < 0) {
            return (-percent) + "% off";
        } else if (percent > 0) {
            return percent + "% pricier";
        }

        return "usual prices";
    }

    /** Credits in a few characters, for small spaces: 950, 12.4K, 5.0M. */
    protected static String fmtShort(int amount) {

        if (amount >= 1_000_000) {
            return String.format(java.util.Locale.ROOT, "%.1fM", amount / 1_000_000.0);
        } else if (amount >= 10_000) {
            return String.format(java.util.Locale.ROOT, "%.1fK", amount / 1_000.0);
        }

        return fmt(amount);
    }

    protected static String capitalizeWords(String text) {

        StringBuilder out = new StringBuilder();

        for (String word : text.toLowerCase().split(" ")) {
            if (out.length() > 0) {
                out.append(' ');
            }
            out.append(word.isEmpty() ? word : Character.toUpperCase(word.charAt(0)) + word.substring(1));
        }

        return out.toString();
    }

    /** Keyboard keys followed by what they do. Returns the x after the text. */
    protected int keyRow(Graphics2D g, int x, int y, String[] keys, String action) {

        int kx = x;

        for (String key : keys) {
            kx += UI.keycap(g, key, kx, y) + 5;
        }

        g.setFont(UI.plain(14f));
        g.setColor(UI.TEXT);
        g.drawString(action, Math.max(kx + 6, x + 64), y + 16);

        return kx;
    }

    protected void rowBackground(Graphics2D g, Rectangle r, Color accent, boolean hover) {

        g.setColor(new Color(255, 255, 255, hover ? 26 : 10));
        UI.pixelFill(g, r.x, r.y, r.width, r.height, 14);
        g.setStroke(new BasicStroke(1.2f));
        g.setColor(UI.alpha(accent, hover ? 190 : 70));
        UI.pixelDraw(g, r.x, r.y, r.width, r.height, 14);
    }

    /** Draws key badges followed by a label. Returns the x after the label. */
    protected int keyHint(Graphics2D g, int x, int y, String label, String... keys) {

        for (int i = 0; i < keys.length; i++) {
            x += UI.keycap(g, keys[i], x, y) + 3;
            if (i < keys.length - 1) {
                g.setFont(UI.plain(11f));
                g.setColor(UI.MUTED);
                g.drawString("+", x, y + 15);
                x += 10;
            }
        }

        g.setFont(UI.plain(12f));
        g.setColor(UI.TEXT);
        g.drawString(label, x + 3, y + 16);

        return x + 3 + UI.width(g, label);
    }

    /** A rounded tab: filled with its colour when picked, a soft outline otherwise. */
    protected void pillTab(Graphics2D g, Rectangle r, String label, Color accent, boolean selected, float size) {

        if (selected) {
            g.setPaint(new GradientPaint(r.x, r.y, accent, r.x, r.y + r.height, UI.mix(accent, UI.DARK, 0.5)));
            UI.pixelFill(g, r.x, r.y, r.width, r.height, r.height);
        } else {
            rowBackground(g, r, accent, hover(r));
        }

        g.setFont(UI.bold(size));
        g.setColor(selected ? UI.DARK : UI.TEXT);
        UI.center(g, label, r.x + r.width / 2, r.y + r.height / 2 + (int) (size * 0.36f));
    }

    /** A tab that can't be picked yet: dim, with a lock before its label. */
    protected void lockedTab(Graphics2D g, Rectangle r, String label, float size) {

        g.setColor(new Color(255, 255, 255, 6));
        UI.pixelFill(g, r.x, r.y, r.width, r.height, 14);
        g.setStroke(new BasicStroke(1.2f));
        g.setColor(UI.alpha(UI.MUTED, 60));
        UI.pixelDraw(g, r.x, r.y, r.width, r.height, 14);

        int iconSize = Math.round(size);
        UI.fit(g, label, true, size, r.width - iconSize - 14);
        int textW = UI.width(g, label);
        int left = r.x + (r.width - (iconSize + 4 + textW)) / 2;
        UI.icon(g, UI.Icon.LOCK, left + iconSize / 2, r.y + r.height / 2, iconSize, UI.alpha(UI.MUTED, 200));
        g.setColor(UI.alpha(UI.MUTED, 170));
        g.drawString(label, left + iconSize + 4, r.y + r.height / 2 + (int) (size * 0.36f));
    }

    protected static Color stateColor(ShipParts.State state) {

        switch (state) {
            case DAMAGED:  return UI.GOLD;
            case CRITICAL: return UI.ORANGE;
            case BROKEN:   return UI.RED;
            default:       return UI.GREEN;
        }
    }

    /**
     * The level bar: how much of the next level's XP is earned. Once the XP is all there
     * but the quest is not done, it turns orange and pulses. At the top level it stays full.
     */
    protected static void drawLevelBar(Graphics2D g, int x, int y, int w, int h, Upgrades ship, int tick) {

        Color c1 = new Color(255, 170, 40);
        Color c2 = UI.GOLD;

        if (ship.xpFull() && !ship.questDone()) {
            int pulse = (int) (70 + 60 * Math.sin(tick * 0.12));
            g.setColor(UI.alpha(UI.ORANGE, pulse));
            UI.pixelFill(g, x - 2, y - 2, w + 4, h + 4, h + 4);
            c1 = UI.ORANGE;
            c2 = new Color(255, 110, 50);
        }

        UI.bar(g, x, y, w, h, ship.isTopLevel() ? ship.starProgress() : ship.levelProgress(), c1, c2, null);
    }

    /** The quest for the next level in one line, centred on cx (green once it is done). */
    protected static void drawQuestLine(Graphics2D g, Upgrades ship, int cx, int y) {

        Quest quest = ship.currentQuest();

        if (quest == null) {
            g.setFont(UI.bold(11f));
            g.setColor(UI.GOLD);
            UI.center(g, "Every level reached", cx, y);
            return;
        }

        g.setFont(UI.bold(11f));

        if (ship.questDone()) {
            g.setColor(UI.GREEN);
            UI.center(g, "Quest done: " + quest.text, cx, y);
        } else {
            g.setColor(UI.GOLD);
            UI.center(g, "Quest: " + quest.text + "  " + ship.getQuestProgress() + "/" + quest.target, cx, y);
        }
    }
}
