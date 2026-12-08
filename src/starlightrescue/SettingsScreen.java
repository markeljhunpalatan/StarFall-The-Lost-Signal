package starlightrescue;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Rectangle;

/**
 * The settings (gameplay, audio, controls, save data) and the Controls screen where keys
 * are changed.
 */
final class SettingsScreen extends Screen {

    SettingsScreen(Screens screens) {
        super(screens);
    }

    /** The settings cards, or the key bindings page. */
    @Override
    void draw(Graphics2D g) {
        if (game.currentState == GamePanel.GameState.SETTINGS) {
            drawSettings(g);
        } else {
            drawControls(g);
        }
    }

    private void drawSettings(Graphics2D g) {

        g.setFont(UI.bold(28f));
        UI.title(g, "Settings", W / 2, 50, 1.5f, Color.WHITE, new Color(200, 220, 255), 0);

        drawGameplayCard(g);
        drawAudioCard(g);
        drawControlsCard(g);
        drawSaveCard(g);

        UI.button(g, Layout.BACK_BUTTON, "BACK", UI.VIOLET, hover(Layout.BACK_BUTTON), true, game.frame);
    }

    /** A settings card: a glass panel with a small icon and a heading. */
    private void settingsCard(Graphics2D g, int x, int y, int w, int h, UI.Icon icon, String title, Color accent) {

        UI.glass(g, x, y, w, h, 18, accent);
        iconBadge(g, icon, x + 26, y + 24, 12, accent);
        g.setFont(UI.bold(12f));
        g.setColor(accent);
        UI.trackedLeft(g, title, x + 46, y + 29, 2f);
    }

    /** Gameplay: how many aliens come, picked from FEW, NORMAL or MANY. */
    private void drawGameplayCard(Graphics2D g) {

        settingsCard(g, 40, 70, 350, 200, UI.Icon.TARGET, "GAMEPLAY", UI.GREEN);

        g.setFont(UI.bold(15f));
        g.setColor(Color.WHITE);
        g.drawString("Spawn amount", 60, 130);
        g.setFont(UI.plain(11f));
        g.setColor(UI.MUTED);
        g.drawString("Aliens, ambush waves and asteroids", 60, 150);

        // The three choices, side by side: the one in use is lit
        Rectangle box = Layout.SPAWN_BUTTON;
        g.setColor(new Color(0, 0, 0, 120));
        UI.pixelFill(g, box.x, box.y, box.width, box.height, 14);
        g.setStroke(new BasicStroke(1.2f));
        g.setColor(new Color(255, 255, 255, 40));
        UI.pixelDraw(g, box.x, box.y, box.width, box.height, 14);

        GamePanel.SpawnRate[] rates = GamePanel.SpawnRate.values();
        String[] notes = {"A calmer game: fewer aliens", "The game as it was made", "Busier, with more credits to win"};

        for (int i = 0; i < rates.length; i++) {

            Rectangle seg = Layout.SPAWN_SEGMENTS[i];
            boolean on = (game.spawnRate == rates[i]);
            Color accent = spawnColour(rates[i]);

            if (on) {
                g.setPaint(new GradientPaint(seg.x, seg.y, UI.mix(accent, Color.WHITE, 0.25), seg.x, seg.y + seg.height, UI.mix(accent, UI.DARK, 0.35)));
                UI.pixelFill(g, seg.x, seg.y, seg.width, seg.height, 10);
            } else if (hover(seg)) {
                g.setColor(UI.alpha(accent, 50));
                UI.pixelFill(g, seg.x, seg.y, seg.width, seg.height, 10);
            }

            // Dots showing how many: one, two or three little aliens
            int dots = i + 1;
            int dx = seg.x + seg.width / 2 - (dots * 9) / 2 + 2;
            for (int k = 0; k < dots; k++) {
                g.setColor(on ? UI.DARK : UI.alpha(accent, 200));
                UI.pixelOval(g, dx + k * 9, seg.y + 7, 6, 6, true);
            }

            g.setFont(UI.bold(12f));
            g.setColor(on ? UI.DARK : (hover(seg) ? Color.WHITE : UI.TEXT));
            UI.center(g, rates[i].name(), seg.x + seg.width / 2, seg.y + 28);
        }

        Color now = spawnColour(game.spawnRate);
        g.setFont(UI.bold(12f));
        g.setColor(now);
        g.drawString("x" + game.spawnRate.rate + "  ", 60, 234);
        int lead = UI.width(g, "x" + game.spawnRate.rate + "  ");
        g.setFont(UI.plain(12f));
        g.setColor(UI.TEXT);
        g.drawString(notes[game.spawnRate.ordinal()], 60 + lead, 234);

        g.setFont(UI.plain(10.5f));
        g.setColor(UI.MUTED);
        int kx = 60 + UI.keycap(g, "<", 60, 241) + 3;
        kx += UI.keycap(g, ">", kx, 241) + 6;
        g.setFont(UI.plain(10.5f));
        g.setColor(UI.MUTED);
        g.drawString("keys also change it", kx, 256);
    }

    private static Color spawnColour(GamePanel.SpawnRate rate) {
        switch (rate) {
            case FEW:  return UI.CYAN;
            case MANY: return UI.ORANGE;
            default:   return UI.GREEN;
        }
    }

    /** Audio: switches for the sound effects and the music. */
    private void drawAudioCard(Graphics2D g) {

        settingsCard(g, 410, 70, 350, 200, UI.Icon.BOLT, "AUDIO", UI.CYAN);

        audioRow(g, Layout.SOUND_BUTTON, false, "Sound effects", "Shots, explosions and alerts", game.sound.isSoundOn());
        audioRow(g, Layout.MUSIC_BUTTON, true, "Music", "A soundtrack for every screen", game.sound.isMusicOn());

        if (!game.sound.isAvailable()) {
            g.setFont(UI.plain(11f));
            g.setColor(UI.alpha(UI.RED, 230));
            g.drawString("No sound device found: the game stays silent", 430, 256);
        } else {
            int kx = 430 + UI.keycap(g, key(Controls.Action.MUTE), 430, 241) + 6;
            g.setFont(UI.plain(10.5f));
            g.setColor(UI.MUTED);
            g.drawString("mutes or unmutes everything, at any time", kx, 256);
        }
    }

    /** One audio row: an icon, the name and what it covers, and an on/off switch. */
    private void audioRow(Graphics2D g, Rectangle r, boolean music, String title, String note, boolean on) {

        boolean hovered = hover(r);
        g.setColor(new Color(255, 255, 255, hovered ? 22 : 8));
        UI.pixelFill(g, r.x, r.y, r.width, r.height, 14);
        g.setStroke(new BasicStroke(1.2f));
        g.setColor(UI.alpha(UI.CYAN, hovered ? 170 : 50));
        UI.pixelDraw(g, r.x, r.y, r.width, r.height, 14);

        int ix = r.x + 26;
        int iy = r.y + r.height / 2;
        Color icon = on ? UI.CYAN : UI.MUTED;
        g.setColor(icon);
        if (music) {
            // A pair of musical notes
            UI.pixelOval(g, ix - 9, iy + 3, 8, 6, true);
            UI.pixelOval(g, ix + 3, iy + 1, 8, 6, true);
            g.setStroke(new BasicStroke(2f));
            g.drawLine(ix - 2, iy + 5, ix - 2, iy - 9);
            g.drawLine(ix + 10, iy + 3, ix + 10, iy - 11);
            g.drawLine(ix - 2, iy - 9, ix + 10, iy - 11);
        } else {
            // A speaker
            g.fillRect(ix - 9, iy - 4, 5, 8);
            g.fillPolygon(new int[]{ix - 4, ix + 3, ix + 3, ix - 4}, new int[]{iy - 4, iy - 10, iy + 10, iy + 4}, 4);
            if (on) {
                g.setStroke(new BasicStroke(1.8f));
                g.drawArc(ix + 3, iy - 6, 8, 12, -50, 100);
                g.drawArc(ix + 3, iy - 10, 14, 20, -50, 100);
            } else {
                g.setStroke(new BasicStroke(2f));
                g.drawLine(ix + 6, iy - 4, ix + 13, iy + 4);
                g.drawLine(ix + 13, iy - 4, ix + 6, iy + 4);
            }
        }
        g.setStroke(new BasicStroke(1f));

        g.setFont(UI.bold(14f));
        g.setColor(Color.WHITE);
        g.drawString(title, r.x + 50, r.y + 24);
        g.setFont(UI.plain(10.5f));
        g.setColor(UI.MUTED);
        g.drawString(note, r.x + 50, r.y + 41);

        drawSwitch(g, r.x + r.width - 62, r.y + (r.height - 26) / 2, on);
    }

    /** An on/off switch: a pill with a knob that sits right (green) when on and left (grey) when off. */
    private void drawSwitch(Graphics2D g, int x, int y, boolean on) {

        int w = 50;
        int h = 26;
        if (on) {
            g.setPaint(new GradientPaint(x, y, UI.mix(UI.GREEN, Color.WHITE, 0.2), x, y + h, UI.mix(UI.GREEN, UI.DARK, 0.3)));
        } else {
            g.setColor(new Color(58, 64, 92));
        }
        UI.pixelFill(g, x, y, w, h, h);
        g.setColor(new Color(255, 255, 255, 60));
        UI.pixelDraw(g, x, y, w, h, h);

        int knob = h - 6;
        int kx = on ? x + w - knob - 3 : x + 3;
        g.setColor(new Color(0, 0, 0, 60));
        UI.pixelOval(g, kx, y + 4, knob, knob, true);
        g.setColor(Color.WHITE);
        UI.pixelOval(g, kx, y + 3, knob, knob, true);

        g.setFont(UI.bold(8.5f));
        g.setColor(on ? UI.DARK : new Color(170, 176, 200));
        if (on) {
            g.drawString("ON", x + 8, y + 17);
        } else {
            UI.right(g, "OFF", x + w - 7, y + 17);
        }
    }

    /** Controls: every key, in two columns. */
    private void drawControlsCard(Graphics2D g) {

        settingsCard(g, 40, 282, 350, 238, UI.Icon.GEAR, "CONTROLS", UI.VIOLET);

        if (!game.controls.isDefault()) {
            g.setFont(UI.bold(10f));
            int bw = UI.width(g, "YOUR KEYS") + 12;
            UI.badge(g, "YOUR KEYS", 40 + 350 - bw - 14, 296, UI.VIOLET);
        }

        // Your keys right now (one key each; the Controls screen shows the alternates)
        String move = key(Controls.Action.UP) + " " + key(Controls.Action.LEFT) + " "
                    + key(Controls.Action.DOWN) + " " + key(Controls.Action.RIGHT);
        controlRow(g, 58, 326, move, "Move");
        String[][] left = {
            {key(Controls.Action.FIRE), "Shoot"}, {key(Controls.Action.BOOST), "Boost"},
            {key(Controls.Action.RELOAD), "Reload"}
        };
        String[][] right = {
            {key(Controls.Action.NOVA), "Nova"}, {key(Controls.Action.OVERDRIVE), "Overdrive"},
            {key(Controls.Action.PAUSE), "Pause"}
        };

        for (int i = 0; i < left.length; i++) {
            controlRow(g, 58, 358 + i * 30, left[i][0], left[i][1]);
            controlRow(g, 226, 358 + i * 30, right[i][0], right[i][1]);
        }

        UI.button(g, Layout.CHANGE_CONTROLS_BUTTON, "CHANGE CONTROLS", UI.VIOLET, hover(Layout.CHANGE_CONTROLS_BUTTON), true, game.frame);
    }

    /** Every changeable key: click one, then press the key you want for it. */
    private void drawControls(Graphics2D g) {

        g.setFont(UI.bold(28f));
        UI.title(g, "Controls", W / 2, 50, 1.5f, Color.WHITE, new Color(200, 220, 255), 0);
        g.setFont(UI.plain(12f));
        g.setColor(UI.MUTED);
        UI.center(g, "Click a key, then press the key you want. Esc cancels, Backspace clears it.", W / 2, 72);

        UI.glass(g, 96, 84, 608, 424, 20, UI.VIOLET);

        // The headings
        g.setFont(UI.bold(10f));
        g.setColor(UI.VIOLET);
        UI.trackedLeft(g, "ACTION", 126, 108, 2f);
        for (int s = 0; s < Controls.SLOTS; s++) {
            Rectangle c = Layout.CONTROLS_CELLS[0][s];
            UI.center(g, s == 0 ? "KEY" : "ALTERNATE", c.x + c.width / 2, 108);
        }

        Controls.Action[] actions = Controls.Action.values();
        for (int i = 0; i < actions.length; i++) {

            Controls.Action a = actions[i];
            int y = Layout.CONTROLS_TOP + i * Layout.CONTROLS_ROW;

            if (i % 2 == 0) {
                g.setColor(new Color(255, 255, 255, 8));
                UI.pixelFill(g, 112, y - 2, 576, Layout.CONTROLS_ROW, 8);
            }

            g.setFont(UI.plain(13f));
            g.setColor(Color.WHITE);
            g.drawString(a.label, 126, y + 18);

            for (int s = 0; s < Controls.SLOTS; s++) {
                drawKeyCell(g, Layout.CONTROLS_CELLS[i][s], a, s);
            }
        }

        // The keys that never change
        g.setFont(UI.plain(11f));
        g.setColor(UI.MUTED);
        UI.center(g, "Always the same:  Enter confirm  ·  Esc back / pause  ·  1-6 shop and upgrades  ·  arrow keys in menus", W / 2, 498);

        // What the last change did
        if (game.controlsMessage != null) {
            g.setFont(UI.bold(12f));
            g.setColor(game.rebindAction != null ? UI.GOLD : (game.controlsMessageGood ? UI.GREEN : UI.RED));
            UI.center(g, game.controlsMessage, W / 2, 524);
        }

        UI.button(g, Layout.CONTROLS_RESET, "RESET TO DEFAULT", UI.GOLD, hover(Layout.CONTROLS_RESET), true, game.frame);
        UI.button(g, Layout.CONTROLS_BACK, "BACK", UI.VIOLET, hover(Layout.CONTROLS_BACK), true, game.frame);
    }

    /** One key on the Controls screen: the key itself, or "press a key" while it waits for one. */
    private void drawKeyCell(Graphics2D g, Rectangle r, Controls.Action a, int slot) {

        boolean waiting = game.rebindAction == a && game.rebindSlot == slot;
        boolean hovered = hover(r);
        int code = game.controls.key(a, slot);
        boolean changed = code != (slot == 0 ? a.key : a.alt);

        Color edge = waiting ? UI.GOLD : (hovered ? UI.VIOLET : UI.alpha(UI.VIOLET, 60));
        g.setColor(waiting ? UI.alpha(UI.GOLD, 40) : new Color(0, 0, 0, hovered ? 90 : 60));
        UI.pixelFill(g, r.x, r.y, r.width, r.height, 8);
        g.setStroke(new BasicStroke(1.2f));
        g.setColor(edge);
        UI.pixelDraw(g, r.x, r.y, r.width, r.height, 8);

        if (waiting) {
            if ((game.frame / 18) % 2 == 0) {
                g.setFont(UI.bold(11f));
                g.setColor(UI.GOLD);
                UI.center(g, "PRESS A KEY", r.x + r.width / 2, r.y + 17);
            }
        } else if (code == Controls.NONE) {
            g.setFont(UI.plain(11f));
            g.setColor(UI.alpha(UI.MUTED, 150));
            UI.center(g, "none", r.x + r.width / 2, r.y + 17);
        } else {
            String name = Controls.name(code);
            int kw = UI.keycapWidth(g, name);
            UI.keycap(g, name, r.x + (r.width - kw) / 2, r.y + 2);
            if (changed) {
                g.setColor(UI.VIOLET);
                g.fillRect(r.x + 6, r.y + 11, 4, 4);       // a dot: not the default key
            }
        }
    }

    /** A key (or two, split by a space) and what it does, compactly. */
    private void controlRow(Graphics2D g, int x, int y, String keys, String action) {

        int kx = x;
        for (String key : keys.split(" ")) {
            kx += UI.keycap(g, key, kx, y) + 4;
        }
        g.setFont(UI.plain(11.5f));
        g.setColor(UI.TEXT);
        g.drawString(action, Math.max(kx + 4, x + 64), y + 16);
    }

    /** Save data: what is saved, and resetting it (two clicks, with a countdown in between). */
    private void drawSaveCard(Graphics2D g) {

        settingsCard(g, 410, 282, 350, 238, UI.Icon.SHIELD, "SAVE DATA", UI.GOLD);

        g.setFont(UI.plain(11.5f));
        g.setColor(UI.TEXT);
        g.drawString("Your progress saves by itself: ships, credits,", 430, 330);
        g.drawString("levels, quests, medals and these settings.", 430, 346);

        // A summary of what is saved
        String[][] stats = {
            {"Adventure", "Level " + game.profiles.get(GamePanel.GameMode.ADVENTURE).playerLevel()},
            {"Hardcore", "Level " + game.profiles.get(GamePanel.GameMode.HARDCORE).playerLevel()},
            {"Level ships", "Lv " + game.levelProfiles.get(GamePanel.Difficulty.EASY).playerLevel()
                            + " · " + game.levelProfiles.get(GamePanel.Difficulty.MODERATE).playerLevel()
                            + " · " + game.levelProfiles.get(GamePanel.Difficulty.HARD).playerLevel()},
            {"Medals", game.achievements.unlockedCount() + " / " + Achievements.total()}
        };
        for (int i = 0; i < stats.length; i++) {
            int sx = 430 + (i % 2) * 160;
            int sy = 374 + (i / 2) * 34;
            g.setColor(new Color(255, 255, 255, 10));
            UI.pixelFill(g, sx, sy - 14, 150, 28, 10);
            g.setFont(UI.plain(10.5f));
            g.setColor(UI.MUTED);
            g.drawString(stats[i][0], sx + 10, sy + 4);
            g.setFont(UI.bold(12f));
            g.setColor(Color.WHITE);
            UI.right(g, stats[i][1], sx + 140, sy + 4);
        }

        // Reset: the first click arms it, a second click within three seconds erases everything
        Rectangle r = Layout.RESET_BUTTON;
        boolean confirming = game.resetConfirmTimer > 0;
        boolean hovered = hover(r);

        if (confirming) {
            int pulse = (int) (40 + 30 * Math.sin(game.frame * 0.3));
            g.setColor(UI.alpha(UI.RED, 140 + pulse));
            UI.pixelFill(g, r.x, r.y, r.width, r.height, 14);
        } else {
            g.setColor(new Color(255, 70, 90, hovered ? 40 : 14));
            UI.pixelFill(g, r.x, r.y, r.width, r.height, 14);
        }
        g.setStroke(new BasicStroke(1.4f));
        g.setColor(UI.alpha(UI.RED, confirming || hovered ? 230 : 120));
        UI.pixelDraw(g, r.x, r.y, r.width, r.height, 14);
        g.setStroke(new BasicStroke(1f));

        g.setFont(UI.bold(13f));
        g.setColor(confirming ? Color.WHITE : UI.RED);
        UI.center(g, confirming ? "CLICK AGAIN TO ERASE EVERYTHING" : "RESET ALL PROGRESS", r.x + r.width / 2, r.y + 27);

        if (confirming) {
            double left = game.resetConfirmTimer / 180.0;
            g.setColor(new Color(0, 0, 0, 120));
            UI.pixelFill(g, r.x, r.y + r.height + 6, r.width, 5, 5);
            g.setColor(UI.RED);
            UI.pixelFill(g, r.x, r.y + r.height + 6, (int) (r.width * left), 5, 5);
        } else {
            g.setFont(UI.plain(10f));
            g.setColor(UI.MUTED);
            UI.center(g, "Asks twice, so it can't happen by accident", r.x + r.width / 2, r.y + r.height + 14);
        }
    }
}
