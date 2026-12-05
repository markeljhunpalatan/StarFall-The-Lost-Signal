package starlightrescue;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.List;

/**
 * The upgrade station (the hangar): the ship in its bay, its stats and parts, and a card
 * for each upgrade.
 */
final class HangarScreen extends Screen {

    HangarScreen(Screens screens) {
        super(screens);
    }

    @Override
    void draw(Graphics2D g) {
        drawHangar(g);
    }

    private void drawHangar(Graphics2D g) {

        boolean fromMenu = game.hangarFromMenu;

        // Header
        String title = fromMenu ? "Hangar" : "Upgrade station";
        g.setFont(UI.bold(30f));
        g.setColor(Color.WHITE);
        g.drawString(title, 22, 46);
        int titleWidth = UI.width(g, title);

        String subtitle;
        if (fromMenu && game.hangarMode == GamePanel.GameMode.LEVEL) {
            subtitle = game.shipName() + " ship: its own credits, " + priceNote(game.hangar) + ".";
        } else if (fromMenu) {
            subtitle = "Build your ship. Each mode, and each level, keeps its own.";
        } else {
            subtitle = stationSubtitle();
        }
        UI.fit(g, subtitle, false, 13f, 500 - titleWidth - 30);
        g.setColor(UI.MUTED);
        g.drawString(subtitle, 22 + titleWidth + 14, 44);

        // Undo
        Rectangle undo = Layout.UNDO_BUTTON;
        boolean canUndo = !game.undoStack.isEmpty();
        UI.button(g, undo, "", UI.VIOLET, hover(undo) && canUndo, canUndo, game.frame);
        UI.icon(g, UI.Icon.UNDO, undo.x + 24, undo.y + 18, 14, canUndo ? Color.WHITE : UI.MUTED);
        g.setFont(UI.bold(13f));
        g.setColor(canUndo ? Color.WHITE : UI.MUTED);
        g.drawString("UNDO", undo.x + 42, undo.y + 23);

        if (canUndo) {
            g.setFont(UI.bold(10f));
            g.setColor(UI.VIOLET);
            UI.pixelOval(g, undo.x + undo.width - 14, undo.y - 6, 18, 18, true);
            g.setColor(Color.WHITE);
            UI.center(g, String.valueOf(game.undoStack.size()), undo.x + undo.width - 5, undo.y + 7);
        }

        walletChip(g, 636, 14, 148, 40, 18f);

        drawShipBay(g);

        if (fromMenu) {
            drawHangarTabs(g);
        }

        for (int i = 0; i < Upgrades.TRACKS; i++) {
            drawUpgradeCard(g, i);
        }

        // Launch / back
        String launch;
        if (fromMenu) {
            launch = "BACK TO MENU";
        } else if (game.selectedMode == GamePanel.GameMode.HARDCORE) {
            launch = "BACK TO BATTLE";
        } else if (game.selectedMode == GamePanel.GameMode.LEVEL) {
            launch = game.levelStationMidRun ? "BACK TO BATTLE" : "LAUNCH LEVEL";
        } else {
            launch = "LAUNCH MISSION";
        }

        UI.button(g, Layout.LAUNCH_BUTTON, launch, fromMenu ? UI.VIOLET : UI.ORANGE,
                  hover(Layout.LAUNCH_BUTTON), true, game.frame);

        // Key hints
        int x = keyHint(g, 18, 542, "Buy", "1-4");
        keyHint(g, x + 8, 542, "Sell", "Shift", "1-4");
        x = keyHint(g, 18, 570, "Undo", "Z");
        if (!fromMenu && game.selectedMode == GamePanel.GameMode.LEVEL && !game.levelStationMidRun) {
            keyHint(g, x + 8, 570, "Back", "Esc");
        } else if (!fromMenu) {
            keyHint(g, x + 8, 570, "Repair", "R");
        }

        drawHangarToast(g);
    }

    private String stationSubtitle() {

        if (game.selectedMode == GamePanel.GameMode.HARDCORE) {
            return "Boss " + game.hardcoreBossesDefeated + " destroyed. Repair and upgrade.";
        }

        if (game.selectedMode == GamePanel.GameMode.LEVEL && game.levelStationMidRun) {
            return "Round " + game.levelRound + " cleared. Round " + (game.levelRound + 1) + " is tougher.";
        }

        if (game.selectedMode == GamePanel.GameMode.LEVEL) {
            return game.shipName() + " next  ·  its own ship, " + priceNote(game.hangar);
        }

        int next = game.missionIndex + 1;

        if (next < Mission.CAMPAIGN.length) {
            return "Mission " + game.missionNumber + " cleared. Next up: "
                 + capitalizeWords(Mission.CAMPAIGN[next].name) + ".";
        }

        return "Repair and upgrade before launch.";
    }

    /** The left panel: your ship docked onboard (see HangarBay), its stats and its condition. */
    private void drawShipBay(Graphics2D g) {

        Upgrades ship = game.hangar;
        int cx = 175;

        UI.glass(g, 16, 72, 318, 450, 20, UI.CYAN);

        // The ship in its bay, with the robot arms that fit your upgrades (below the ship tabs, if they show)
        game.bay.setUnderTabs(!game.hangarFromMenu ? 0 : (game.hangarMode == GamePanel.GameMode.LEVEL ? 2 : 1));
        game.bay.draw(g, game.previewPlayer);

        g.setFont(UI.bold(17f));
        g.setColor(Color.WHITE);
        UI.center(g, capitalize(ship.getShipClass()) + " class", cx, 246);

        // The level bar, then the level and upgrades, then the quest for the next level
        drawLevelBar(g, 40, 255, 270, 7, ship, game.frame);
        g.setFont(UI.plain(11f));
        g.setColor(UI.MUTED);
        String xp = ship.isTopLevel() ? "top level" : (ship.xpFull() ? "XP full" : ship.xpToNextLevel() + " XP to go");
        UI.center(g, "Level " + ship.playerLevel() + "  ·  " + xp + "  ·  " + ship.purchases() + " of "
                     + Upgrades.totalSteps() + " upgrades", cx, 275);
        drawQuestLine(g, ship, cx, 291);

        // Stats
        int volley = ship.getBulletsPerVolley() * ship.getBulletDamage();
        statRow(g, "Firepower", volley / 40.0, String.valueOf(volley), 308);
        statRow(g, "Magazine", ship.getAmmoMax() / 80.0, String.valueOf(ship.getAmmoMax()), 330);
        statRow(g, "Speed", ship.getSpeed() / 8.0, ship.getBoostLevel() > 0 ? ship.getSpeed() + "+" : String.valueOf(ship.getSpeed()), 352);
        int lives = GamePanel.START_LIVES + ship.getHullLevel();
        statRow(g, "Lives", lives / (double) GamePanel.MAX_LIVES, String.valueOf(lives), 374);

        g.setColor(UI.alpha(Color.WHITE, 24));
        g.fillRect(34, 388, 282, 1);

        // Condition of the parts
        g.setFont(UI.bold(13f));
        g.setColor(UI.TEXT);
        g.drawString("Ship condition", 34, 408);

        for (int part = 0; part < ShipParts.COUNT; part++) {
            partRow(g, part, 34, 424 + part * 18, 282);
        }

        if (game.station.canResetShip()) {
            drawResetButton(g);
        } else if (game.hangarFromMenu) {
            g.setFont(UI.plain(12f));
            g.setColor(UI.MUTED);
            UI.center(g, "Repairs happen between missions.", cx, 500);
        } else {
            int cost = game.parts.repairAllCost();
            boolean needed = cost > 0;
            boolean afford = game.hangar.getCredits() >= cost;
            String label = needed ? "REPAIR ALL" : "ALL SYSTEMS AT 100%";

            UI.button(g, Layout.REPAIR_BUTTON, label, UI.GREEN, hover(Layout.REPAIR_BUTTON) && needed, needed, game.frame);

            if (needed) {
                Rectangle r = Layout.REPAIR_BUTTON;
                UI.icon(g, UI.Icon.WRENCH, r.x + 22, r.y + r.height / 2, 14, Color.WHITE);
                UI.icon(g, UI.Icon.COIN, r.x + r.width - 52, r.y + r.height / 2, 12, UI.GOLD);
                g.setFont(UI.bold(13f));
                g.setColor(afford ? UI.GOLD : UI.RED);
                g.drawString(String.valueOf(cost), r.x + r.width - 42, r.y + r.height / 2 + 5);
            }
        }
    }

    /**
     * The ship tabs of the main-menu hangar: Adventure, Hardcore and Level. Under Level,
     * a second row picks the Easy, Moderate or Hard ship (each has its own).
     */
    private void drawHangarTabs(Graphics2D g) {

        Rectangle[] tabs = {Layout.HANGAR_TAB_ADVENTURE, Layout.HANGAR_TAB_HARDCORE, Layout.HANGAR_TAB_LEVEL};
        GamePanel.GameMode[] modes = {GamePanel.GameMode.ADVENTURE, GamePanel.GameMode.HARDCORE, GamePanel.GameMode.LEVEL};

        for (int i = 0; i < tabs.length; i++) {
            pillTab(g, tabs[i], modeName(modes[i]), UI.CYAN, game.hangarMode == modes[i], 12f);
        }

        if (game.hangarMode != GamePanel.GameMode.LEVEL) {
            return;
        }

        Color[] accents = {UI.GREEN, UI.GOLD, UI.RED};
        GamePanel.Difficulty[] levels = GamePanel.Difficulty.values();

        for (int i = 0; i < levels.length; i++) {
            pillTab(g, Layout.LEVEL_SHIP_TABS[i], capitalize(levels[i].name()), accents[i], game.hangarDifficulty == levels[i], 11f);
        }
    }

    /** Adventure's reset, in the main-menu hangar. It needs two clicks, like the settings reset. */
    private void drawResetButton(Graphics2D g) {

        boolean armed = game.resetConfirmTimer > 0;
        boolean canReset = game.hangar.creditsSpent() > 0;

        String label = armed ? "CLICK AGAIN TO CONFIRM" : "RESET " + game.shipName().toUpperCase() + " UPGRADES";
        UI.button(g, Layout.MENU_RESET_BUTTON, label, UI.VIOLET,
                  hover(Layout.MENU_RESET_BUTTON) && canReset, canReset, game.frame);
    }

    private void statRow(Graphics2D g, String label, double fraction, String value, int y) {

        g.setFont(UI.plain(12f));
        g.setColor(UI.MUTED);
        g.drawString(label, 34, y);

        UI.bar(g, 110, y - 9, 170, 8, fraction, UI.mix(UI.CYAN, UI.BLUE, 0.3), UI.CYAN, null);

        g.setFont(UI.bold(12f));
        g.setColor(Color.WHITE);
        UI.right(g, value, 316, y);
    }

    /** One ship part: icon, name, a coloured bar and the percentage. */
    private void partRow(Graphics2D g, int part, int x, int y, int width) {

        ShipParts.State state = game.parts.state(part);
        Color c = stateColor(state);

        UI.icon(g, PART_ICONS[part], x + 6, y - 4, 11, c);

        g.setFont(UI.plain(12f));
        g.setColor(UI.TEXT);
        g.drawString(capitalizeWords(ShipParts.NAMES[part]), x + 18, y);

        UI.bar(g, x + 104, y - 9, width - 150, 8, game.parts.get(part) / 100.0, UI.mix(c, UI.DARK, 0.3), c, null);

        g.setFont(UI.bold(11f));
        g.setColor(c);
        UI.right(g, game.parts.percent(part) + "%", x + width, y);
    }

    private void drawUpgradeCard(Graphics2D g, int track) {

        Upgrades ship = game.hangar;
        Rectangle r = Layout.UPGRADE_CARDS[track];
        Rectangle buy = Layout.BUY_BUTTONS[track];
        Rectangle sell = Layout.SELL_BUTTONS[track];

        boolean phase2 = ship.isPhase2(track);
        boolean maxed = ship.isMaxed(track);
        Color accent = maxed ? UI.GOLD : (phase2 ? UI.VIOLET : UI.CYAN);
        boolean active = hover(buy) || hover(sell);

        UI.glass(g, r.x, r.y, r.width, r.height, 18, active ? accent : UI.mix(accent, UI.DARK, 0.45));

        // Name, MK II badge and hotkey
        iconBadge(g, TRACK_ICONS[track], r.x + 30, r.y + 30, 17, accent);

        g.setFont(UI.bold(15f));
        g.setColor(Color.WHITE);
        g.drawString(capitalizeWords(Upgrades.NAMES[track]), r.x + 56, r.y + 28);

        if (phase2) {
            UI.badge(g, maxed ? "MK II  MAX" : "MK II", r.x + 56, r.y + 34, maxed ? UI.GOLD : UI.VIOLET);
        } else {
            g.setFont(UI.plain(11f));
            g.setColor(UI.MUTED);
            g.drawString("Phase 1", r.x + 56, r.y + 46);
        }

        UI.keycap(g, String.valueOf(track + 1), r.x + r.width - 38, r.y + 14);

        // Level blocks: phase 1 (cyan) then MK II (violet)
        int start = ship.getStartLevel(track);
        int steps1 = ship.getPhase1Max(track) - start;
        int steps2 = ship.getMaxLevel(track) - ship.getPhase1Max(track);
        int bought = ship.getLevel(track) - start;
        int segX = r.x + 16;
        int segW = r.width - 32;
        int gap = 10;
        int w1 = (segW - gap) * steps1 / (steps1 + steps2);

        UI.segments(g, segX, r.y + 60, w1, 7, steps1, Math.min(bought, steps1), UI.CYAN);
        UI.segments(g, segX + w1 + gap, r.y + 60, segW - gap - w1, 7, steps2, Math.max(0, bought - steps1), UI.VIOLET);

        // Now and next
        g.setFont(UI.bold(11f));
        g.setColor(UI.MUTED);
        g.drawString("Now", r.x + 16, r.y + 88);

        g.setFont(UI.plain(13f));
        g.setColor(UI.TEXT);
        paragraph(g, ship.currentText(track), r.x + 16, r.y + 104, r.width - 32, 15);

        g.setFont(UI.bold(11f));
        g.setColor(UI.MUTED);
        g.drawString(maxed ? "Status" : (ship.getLevel(track) + 1 > ship.getPhase1Max(track) ? "Next (MK II)" : "Next"),
                     r.x + 16, r.y + 136);

        g.setFont(UI.plain(13f));
        g.setColor(maxed ? UI.GOLD : UI.mix(accent, Color.WHITE, 0.45));
        paragraph(g, ship.nextText(track), r.x + 16, r.y + 152, r.width - 32, 15);

        // Buy (a maxed Cannons card switches the max weapon instead)
        if (maxed && track == Upgrades.CANNONS) {

            UI.button(g, buy, "", UI.GOLD, hover(buy), true, game.frame);
            g.setFont(UI.bold(12f));
            g.setColor(Color.WHITE);
            g.drawString("SWITCH", buy.x + 14, buy.y + 22);
            String sw = key(Controls.Action.SWITCH_WEAPON);
            UI.keycap(g, sw, buy.x + buy.width - 8 - UI.keycapWidth(g, sw), buy.y + 7);

        } else if (maxed) {

            UI.button(g, buy, "MAXED", UI.GOLD, false, false, game.frame);

        } else {

            boolean afford = ship.canBuy(track);
            boolean levelLocked = !ship.levelMet(track);
            Color buyColor = phase2 ? UI.VIOLET : UI.CYAN;

            UI.button(g, buy, "", buyColor, hover(buy), afford, game.frame);

            if (levelLocked) {
                // Needs a higher player level: show the level instead of the price
                g.setFont(UI.bold(12f));
                g.setColor(UI.VIOLET);
                UI.center(g, "NEEDS LEVEL " + ship.levelNeeded(track), buy.x + buy.width / 2, buy.y + 22);
            } else {
                g.setFont(UI.bold(13f));
                g.setColor(afford ? Color.WHITE : UI.MUTED);
                g.drawString("BUY", buy.x + 14, buy.y + 22);

                String price = fmt(ship.nextCost(track));
                g.setFont(UI.bold(13f));
                int pw = UI.width(g, price);
                UI.icon(g, UI.Icon.COIN, buy.x + buy.width - 14 - pw - 10, buy.y + 17, 12, UI.GOLD);
                g.setColor(afford ? UI.GOLD : UI.RED);
                g.drawString(price, buy.x + buy.width - 12 - pw, buy.y + 22);
            }
        }

        // Sell (refund)
        boolean canSell = ship.canRefund(track);
        UI.button(g, sell, "", UI.ORANGE, hover(sell) && canSell, canSell, game.frame);

        g.setFont(UI.bold(10f));
        g.setColor(canSell ? Color.WHITE : UI.MUTED);
        UI.center(g, "SELL", sell.x + sell.width / 2, sell.y + 14);

        g.setFont(UI.bold(11f));
        g.setColor(canSell ? UI.GOLD : UI.MUTED);
        UI.center(g, canSell ? "+" + ship.refundValue(track) : "-", sell.x + sell.width / 2, sell.y + 27);
    }

    private void drawHangarToast(Graphics2D g) {

        if (game.upgradeMessageTimer <= 0) {
            return;
        }

        float alpha = Math.min(1f, game.upgradeMessageTimer / 30f);
        Graphics2D tg = (Graphics2D) g.create();
        tg.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER, alpha));

        Color c = game.upgradeMessageGood ? UI.GREEN : UI.RED;
        UI.glass(tg, 514, 540, 270, 46, 16, c);

        tg.setColor(c);
        UI.pixelOval(tg, 526, 553, 20, 20, true);
        tg.setColor(UI.DARK);
        tg.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

        if (game.upgradeMessageGood) {
            tg.drawPolyline(new int[]{531, 535, 541}, new int[]{563, 567, 558}, 3);
        } else {
            tg.drawLine(536, 557, 536, 563);
            UI.pixelOval(tg, 535, 566, 3, 3, true);
        }

        tg.setFont(UI.bold(12f));
        tg.setColor(Color.WHITE);
        List<String> lines = wrap(tg, game.upgradeMessage, 220);
        int y = (lines.size() > 1) ? 559 : 567;

        for (int i = 0; i < Math.min(2, lines.size()); i++) {
            tg.drawString(lines.get(i), 556, y + i * 15);
        }

        tg.dispose();
    }
}
