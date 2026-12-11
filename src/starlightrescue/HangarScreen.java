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
        if (fromMenu && game.gear.showing()) {
            subtitle = "Spaceman: the blaster for fighting on foot, from the Expedition wallet.";
        } else if (fromMenu && (game.hangarMode == GamePanel.GameMode.LEVEL || game.hangarMode == GamePanel.GameMode.EXPEDITION)) {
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
        if (game.gear.tabsShown()) {
            drawGearTabs(g);
        }

        if (game.gear.showing()) {
            for (int i = 0; i < Blaster.TRACKS; i++) {
                drawGearCard(g, i);
            }
        } else {
            // The upgrades worth buying next get a thumbs up (armour counts for more when the ship is hurting)
            boolean hurting = !fromMenu && (game.lives <= 3 || !game.parts.isPerfect());
            picks = game.hangar.recommended(hurting);
            for (int i = 0; i < Upgrades.TRACKS; i++) {
                drawUpgradeCard(g, i);
            }
            drawAutopilotCard(g);
        }

        // Launch / back
        String launch;
        if (fromMenu) {
            launch = "BACK TO MENU";
        } else if (game.selectedMode == GamePanel.GameMode.HARDCORE) {
            launch = "BACK TO BATTLE";
        } else if (game.selectedMode == GamePanel.GameMode.LEVEL) {
            launch = game.levelStationMidRun ? "BACK TO BATTLE" : "LAUNCH LEVEL";
        } else if (game.selectedMode == GamePanel.GameMode.EXPEDITION) {
            launch = "SET COURSE";
        } else {
            launch = "LAUNCH MISSION";
        }

        UI.button(g, Layout.LAUNCH_BUTTON, launch, fromMenu ? UI.VIOLET : UI.ORANGE,
                  hover(Layout.LAUNCH_BUTTON), true, game.frame);

        // Key hints
        String keys = game.gear.showing() ? "1-" + Blaster.TRACKS : "1-" + Upgrades.TRACKS;
        int x = keyHint(g, 18, 542, "Buy", keys);
        keyHint(g, x + 8, 542, "Sell", "Shift", keys);
        x = keyHint(g, 18, 570, "Undo", "Z");
        if (!fromMenu && game.selectedMode == GamePanel.GameMode.LEVEL && !game.levelStationMidRun) {
            x = keyHint(g, x + 8, 570, "Back", "Esc");
        } else if (!fromMenu) {
            x = keyHint(g, x + 8, 570, "Repair", "R");
        }
        if (!game.gear.showing() && picks.length > 0) {
            thumbsUp(g, x + 12, 572, 2, UI.GREEN);
            g.setFont(UI.plain(12f));
            g.setColor(UI.TEXT);
            g.drawString("Tip", x + 36, 586);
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

        if (game.selectedMode == GamePanel.GameMode.EXPEDITION && game.expedition != null) {
            int searched = game.expedition.round;
            return (searched == 0)
                ? "Fit out your ship before the search."
                : "Sector " + searched + " searched. Sector " + (searched + 1) + " is tougher.";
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

        UI.glass(g, 16, 72, 318, 450, 20, game.gear.showing() ? UI.GREEN : UI.CYAN);

        if (game.gear.showing()) {
            drawSpacemanBay(g, cx);
            drawPanelButton(g, cx);
            return;
        }

        // The ship in its bay, with the robot arms that fit your upgrades (below the ship tabs, if they show).
        // Pointing at an upgrade card turns the bay into a practice range showing what it does (see UpgradePreview).
        game.bay.setUnderTabs(tabRows());
        int bayTop = game.bay.getTop();
        if (game.preview.showing()) {
            game.preview.draw(g, HangarBay.LEFT, bayTop, HangarBay.WIDTH, HangarBay.BAY_BOTTOM - bayTop);
        } else {
            game.bay.draw(g, game.previewPlayer, ship.isTopLevel() && ship.ascended);    // a level 10 ship keeps its cinematic's gold look
        }

        g.setFont(UI.bold(17f));
        g.setColor(Color.WHITE);
        UI.center(g, capitalize(ship.getShipClass()) + " class", cx, 246);

        // The level bar, then the level and upgrades, then the quest for the next level
        drawLevelBar(g, 40, 255, 270, 7, ship, game.frame);
        g.setFont(UI.plain(11f));
        g.setColor(UI.MUTED);
        String xp = ship.isTopLevel() ? (ship.maxStars() ? "every star" : ship.xpToNextStar() + " XP to \u2605" + (ship.starRank() + 1))
                  : (ship.xpFull() ? "XP full" : ship.xpToNextLevel() + " XP to go");
        UI.center(g, "Level " + ship.playerLevel() + (ship.starRank() > 0 ? " " + ship.starBadge() : "") + "  ·  " + xp + "  ·  " + ship.purchases() + " of "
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

        drawPanelButton(g, cx);
    }

    /** How many rows of tabs sit above the bay: mode tabs in the menu hangar, plus Level's or Expedition's second row. */
    private int tabRows() {
        boolean secondRow = game.hangarMode == GamePanel.GameMode.LEVEL || game.gear.tabsShown();
        if (game.hangarFromMenu) {
            return secondRow ? 2 : 1;
        }
        return game.gear.tabsShown() ? 1 : 0;
    }

    /** The button at the bottom of the left panel: reset (menu hangar), or repair (between fights). */
    private void drawPanelButton(Graphics2D g, int cx) {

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
     * The ship tabs of the main-menu hangar: Adventure, Hardcore, Level and Expedition.
     * Under Level, a second row picks the Easy, Moderate or Hard ship (each has its own).
     */
    private void drawHangarTabs(Graphics2D g) {

        Rectangle[] tabs = Layout.HANGAR_TABS;
        GamePanel.GameMode[] modes = Layout.HANGAR_TAB_MODES;

        for (int i = 0; i < tabs.length; i++) {
            if (game.progression.shipOpen(modes[i])) {
                pillTab(g, tabs[i], modeName(modes[i]), UI.CYAN, game.hangarMode == modes[i], 10.5f);
            } else {
                lockedTab(g, tabs[i], modeName(modes[i]), 10.5f);
            }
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
        boolean spaceman = game.gear.showing();
        boolean canReset = spaceman ? game.gear.canReset() : game.hangar.creditsSpent() > 0;

        // A ship at the top level gets the PAINT button beside it (see PaintShop)
        boolean paint = game.mouse.paintButtonShown();
        Rectangle r = paint ? Layout.MENU_RESET_SHORT : Layout.MENU_RESET_BUTTON;
        String label = armed ? (paint ? "CLICK TO CONFIRM" : "CLICK AGAIN TO CONFIRM")
                     : paint ? "RESET UPGRADES" : "RESET " + (spaceman ? "SPACEMAN" : game.shipName().toUpperCase()) + " UPGRADES";
        UI.button(g, r, label, UI.VIOLET, hover(r) && canReset, canReset, game.frame);
        if (paint) {
            UI.button(g, Layout.MENU_PAINT_BUTTON, "PAINT", UI.GOLD, hover(Layout.MENU_PAINT_BUTTON), true, game.frame);
        }
    }

    /** SHIP or SPACEMAN, with the Expedition ship on show (see SpacemanGear). */
    private void drawGearTabs(Graphics2D g) {

        Rectangle[] tabs = game.gear.tabs();
        float size = game.hangarFromMenu ? 11f : 12f;
        pillTab(g, tabs[0], "Ship", UI.CYAN, !game.hangarGear, size);
        pillTab(g, tabs[1], "Spaceman", UI.GREEN, game.hangarGear, size);
    }

    /**
     * The SPACEMAN tab's left panel: the pilot in their suit on a firing range, shooting
     * the way the blaster's upgrades say (how fast, how many bolts, and whether they go
     * through the target), then the weapon's name and stats.
     */
    private void drawSpacemanBay(Graphics2D g, int cx) {

        Blaster b = game.blaster;
        int left = HangarBay.LEFT;
        int width = HangarBay.WIDTH;
        int top = HangarBay.topFor(tabRows());
        int bottom = HangarBay.BAY_BOTTOM;
        int floor = bottom - 14;
        int t = game.frame;

        Graphics2D d = (Graphics2D) g.create();
        d.clip(new Rectangle(left, top, width, bottom - top));

        // The range: a dark wall with ribs, a floor with distance marks and a target at the end
        d.setPaint(new java.awt.GradientPaint(0, top, new Color(28, 36, 50), 0, bottom, new Color(10, 14, 22)));
        d.fillRect(left, top, width, bottom - top);
        for (int x = left + 10; x < left + width; x += 38) {
            d.setColor(new Color(8, 10, 20, 170));
            d.fillRect(x, top, 5, floor - top);
            d.setColor(new Color(80, 110, 100, 70));
            d.fillRect(x + 5, top, 1, floor - top);
        }
        d.setColor(new Color(34, 42, 52));
        d.fillRect(left, floor, width, bottom - floor);
        d.setColor(UI.alpha(UI.GREEN, 140));
        d.fillRect(left, floor, width, 2);
        d.setColor(new Color(255, 255, 255, 34));
        for (int x = left + 120; x < left + width - 40; x += 30) {
            d.fillRect(x, floor + 6, 12, 2);
        }
        d.setFont(UI.bold(9f));
        d.setColor(new Color(150, 190, 170, 150));
        UI.right(d, "SUIT LOCKER  ·  FIRING RANGE", left + width - 8, top + 14);

        // The pilot stands on a lit pad, 2x size, the blaster pointing down the range
        int px = left + 62;
        Explorer pilot = new Explorer(-Explorer.WIDTH / 2.0, -Explorer.HEIGHT, b, game.expeditionFlow.suitColor());
        pilot.onGround = true;
        d.setColor(UI.alpha(UI.GREEN, 60));
        UI.pixelOval(d, px - 30, floor - 5, 60, 10, true);

        int delay = b.fireDelay();
        int sinceShot = Math.floorMod(t, delay);
        boolean flash = sinceShot < 3;

        Graphics2D p = (Graphics2D) d.create();
        p.translate(px, floor);
        p.scale(2, 2);
        p.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        pilot.draw(p, 0, t);
        if (flash) {
            Explorer.drawGun(p, (int) Math.round(pilot.gunX()), (int) Math.round(pilot.gunY()), 0, b, pilot.boltColor(), true);
        }
        p.dispose();

        // The target, and the bolts flying at it: one every shot, in a fan with Spread
        int tipX = px + (int) Math.round((pilot.gunX() + Explorer.gunLength(b) + 2) * 2);
        int tipY = floor + (int) Math.round(pilot.gunY() * 2);
        int targetX = left + width - 26;
        boolean pierce = b.pierce() > 0;

        d.setColor(new Color(60, 66, 84));
        d.fillRect(targetX - 2, floor - 64, 4, 64);
        int[] rings = {18, 13, 8, 3};
        for (int i = 0; i < rings.length; i++) {
            d.setColor(i % 2 == 0 ? new Color(220, 226, 236) : new Color(230, 80, 80));
            UI.pixelOval(d, targetX - rings[i], tipY - rings[i], rings[i] * 2, rings[i] * 2, true);
        }

        Color bolt = pilot.boltColor();
        int n = b.shots();
        double speed = 9;
        for (int volley = 0; volley * delay < 60; volley++) {
            int age = sinceShot + volley * delay;
            for (int i = 0; i < n; i++) {
                double a = (i - (n - 1) / 2.0) * 0.11;
                double bx = tipX + Math.cos(a) * speed * age;
                double by = tipY + Math.sin(a) * speed * age;
                if (!pierce && bx > targetX - 4) {
                    if (bx < targetX + speed) {                      // it just hit: a spark
                        d.setColor(new Color(255, 250, 210, 220));
                        d.fillRect(targetX - 6, (int) by - 4, 8, 8);
                    }
                    continue;
                }
                d.setColor(UI.alpha(bolt, 90));
                d.fillRect((int) Math.round(bx - 9 * Math.cos(a)) - 1, (int) Math.round(by - 9 * Math.sin(a)) - 2, 10, 4);
                d.setColor(Color.WHITE);
                d.fillRect((int) Math.round(bx) - 2, (int) Math.round(by) - 1, 5, 3);
            }
        }
        d.dispose();

        // The weapon's name, its upgrades, and the next weapon
        g.setFont(UI.bold(17f));
        g.setColor(Color.WHITE);
        UI.center(g, b.weaponName(), cx, 254);

        UI.segments(g, 40, 263, 270, 7, Blaster.STEPS, b.purchases(), UI.GREEN);
        g.setFont(UI.plain(11f));
        g.setColor(UI.MUTED);
        UI.center(g, "Spaceman  ·  " + b.purchases() + " of " + Blaster.STEPS + " upgrades  ·  fights on foot", cx, 283);

        g.setFont(UI.plain(11f));
        g.setColor(UI.GOLD);
        String next = b.nextWeaponName();
        UI.center(g, next == null ? "Top weapon: every upgrade bought"
                                  : "Next weapon: " + next + " at " + b.nextWeaponAt() + " upgrades", cx, 299);

        // Stats
        statRow(g, "Damage", b.damage() / 26.0, String.valueOf(b.damage()), 318);
        double perSecond = 60.0 / b.fireDelay();
        statRow(g, "Fire rate", perSecond / 10.0, String.format("%.1f/s", perSecond), 340);
        statRow(g, "Bolts", b.shots() / 5.0, String.valueOf(b.shots()), 362);
        statRow(g, "Pierce", b.pierce() / 4.0, String.valueOf(b.pierce()), 384);

        g.setColor(UI.alpha(Color.WHITE, 24));
        g.fillRect(34, 396, 282, 1);

        g.setFont(UI.bold(13f));
        g.setColor(UI.TEXT);
        g.drawString("On the planet", 34, 414);
        g.setFont(UI.plain(11f));
        g.setColor(UI.MUTED);
        g.drawString("Suit: " + Explorer.MAX_HEALTH + " health, jets to double jump and dash", 34, 432);
        g.drawString("Allies: hire them on the Outfit screen, from the radar", 34, 448);
        g.drawString("Bought with the Expedition ship's credits", 34, 464);
    }

    /** A card for one of the blaster's upgrades (the SPACEMAN tab). */
    private void drawGearCard(Graphics2D g, int track) {

        Blaster b = game.blaster;
        Rectangle r = Layout.GEAR_CARDS[track];
        Rectangle buy = Layout.GEAR_BUY[track];
        Rectangle sell = Layout.GEAR_SELL[track];

        int level = b.level(track);
        boolean maxed = b.maxed(track);
        Color accent = maxed ? UI.GOLD : UI.GREEN;
        boolean active = hover(buy) || hover(sell);

        UI.glass(g, r.x, r.y, r.width, r.height, 18, active ? accent : UI.mix(accent, UI.DARK, 0.45));

        iconBadge(g, Blaster.icon(track), r.x + 30, r.y + 30, 17, accent);
        g.setFont(UI.bold(15f));
        g.setColor(Color.WHITE);
        g.drawString(Blaster.NAMES[track], r.x + 56, r.y + 28);
        g.setFont(UI.plain(11f));
        g.setColor(UI.MUTED);
        g.drawString("Level " + level + " of " + Blaster.MAX, r.x + 56, r.y + 46);
        UI.keycap(g, String.valueOf(track + 1), r.x + r.width - 38, r.y + 14);

        UI.segments(g, r.x + 16, r.y + 60, r.width - 32, 7, Blaster.MAX - 1, level - 1, accent);

        g.setFont(UI.bold(11f));
        g.setColor(UI.MUTED);
        g.drawString("Now", r.x + 16, r.y + 88);
        g.setFont(UI.plain(13f));
        g.setColor(UI.TEXT);
        paragraph(g, Blaster.describe(track, level), r.x + 16, r.y + 104, r.width - 32, 15);

        g.setFont(UI.bold(11f));
        g.setColor(UI.MUTED);
        g.drawString(maxed ? "Status" : "Next", r.x + 16, r.y + 136);
        g.setFont(UI.plain(13f));
        g.setColor(maxed ? UI.GOLD : UI.mix(accent, Color.WHITE, 0.45));
        paragraph(g, maxed ? "Fully upgraded" : Blaster.describe(track, level + 1), r.x + 16, r.y + 152, r.width - 32, 15);

        if (maxed) {
            UI.button(g, buy, "MAXED", UI.GOLD, false, false, game.frame);
        } else {
            boolean afford = game.hangar.getCredits() >= b.nextCost(track);
            UI.button(g, buy, "", UI.GREEN, hover(buy), afford, game.frame);
            g.setFont(UI.bold(13f));
            g.setColor(afford ? Color.WHITE : UI.MUTED);
            g.drawString("BUY", buy.x + 14, buy.y + 22);
            String price = fmt(b.nextCost(track));
            int pw = UI.width(g, price);
            UI.icon(g, UI.Icon.COIN, buy.x + buy.width - 14 - pw - 10, buy.y + 17, 12, UI.GOLD);
            g.setColor(afford ? UI.GOLD : UI.RED);
            g.drawString(price, buy.x + buy.width - 12 - pw, buy.y + 22);
        }

        boolean canSell = b.canSell(track);
        UI.button(g, sell, "", UI.ORANGE, hover(sell) && canSell, canSell, game.frame);
        g.setFont(UI.bold(10f));
        g.setColor(canSell ? Color.WHITE : UI.MUTED);
        UI.center(g, "SELL", sell.x + sell.width / 2, sell.y + 14);
        g.setFont(UI.bold(11f));
        g.setColor(canSell ? UI.GOLD : UI.MUTED);
        UI.center(g, canSell ? "+" + b.refundValue(track) : "-", sell.x + sell.width / 2, sell.y + 27);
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

    /**
     * One of the ship's six upgrade cards (a grid of 2 x 3): the name and its hotkey, the
     * level blocks, what it does now and what the next step adds, then BUY and SELL.
     */
    private int[] picks = new int[0];       // the upgrades the hangar recommends (see Upgrades.recommended)

    private boolean picked(int track) {
        for (int t : picks) {
            if (t == track) {
                return true;
            }
        }
        return false;
    }

    /** A little pixel thumbs up, s pixels to a dot, its top-left at (x, y). */
    static void thumbsUp(Graphics2D g, int x, int y, int s, Color c) {

        String[] rows = {
            "....oo.....",
            "...offo....",
            "...offo....",
            "..offfo....",
            "ooofffooooo",
            "ofoffffffffo",
            "ofofffffffo.",
            "ofoffffffffo",
            "ofofffffffo.",
            "ooooooooooo.",
        };
        Color edge = UI.mix(c, Color.BLACK, 0.55);
        for (int row = 0; row < rows.length; row++) {
            for (int col = 0; col < rows[row].length(); col++) {
                char ch = rows[row].charAt(col);
                if (ch == '.') {
                    continue;
                }
                g.setColor(ch == 'o' ? edge : (row < 4 ? UI.mix(c, Color.WHITE, 0.3) : c));
                g.fillRect(x + col * s, y + row * s, s, s);
            }
        }
    }

    /**
     * The AUTOPILOT's slim card, beside the launch button: what it needs while it is locked,
     * its price once every track is maxed at the top level, and how to switch it on once fitted.
     */
    private void drawAutopilotCard(Graphics2D g) {

        Upgrades ship = game.hangar;
        Rectangle r = Layout.AUTOPILOT_CARD;
        Rectangle buy = Layout.AUTOPILOT_BUY;
        boolean owned = ship.hasAutopilot();
        boolean unlocked = ship.autopilotUnlocked();
        Color accent = owned ? UI.GOLD : unlocked ? UI.GREEN : UI.MUTED;

        boolean active = hover(buy) || game.preview.subject() == UpgradePreview.AUTOPILOT;
        UI.glass(g, r.x, r.y, r.width, r.height, 14, active ? accent : UI.mix(accent, UI.DARK, 0.45));
        iconBadge(g, unlocked || owned ? UI.Icon.SHIP : UI.Icon.LOCK, r.x + 22, r.y + 27, 12, accent);

        g.setFont(UI.bold(13f));
        g.setColor(Color.WHITE);
        g.drawString("Autopilot", r.x + 40, r.y + 20);
        int kx = r.x + 40 + UI.width(g, "Autopilot") + 6;
        UI.badge(g, "HARDEST", kx, r.y + 9, UI.RED);

        String line;
        if (owned) {
            line = "Press " + key(Controls.Action.AUTOPILOT) + " in battle";
        } else if (!ship.isFullyUpgraded()) {
            line = "Max all 6 upgrades first";
        } else if (!ship.isTopLevel()) {
            line = "Reach level " + Upgrades.MAX_PLAYER_LEVEL + " first";
        } else {
            line = "Flies and fires itself  (7)";
        }
        UI.fit(g, line, false, 10f, buy.x - r.x - 46);
        g.setColor(UI.MUTED);
        g.drawString(line, r.x + 40, r.y + 38);

        if (owned) {
            UI.button(g, buy, "FITTED", UI.GOLD, false, false, game.frame);
        } else if (!unlocked) {
            UI.button(g, buy, "LOCKED", UI.MUTED, false, false, game.frame);
        } else {
            boolean afford = ship.canBuyAutopilot();
            UI.button(g, buy, "", UI.GREEN, hover(buy), afford, game.frame);
            g.setFont(UI.bold(11f));
            String price = fmt(ship.autopilotCost());
            int pw = UI.width(g, price);
            UI.icon(g, UI.Icon.COIN, buy.x + (buy.width - pw) / 2 - 8, buy.y + 12, 10, UI.GOLD);
            g.setColor(afford ? UI.GOLD : UI.RED);
            g.drawString(price, buy.x + (buy.width - pw) / 2 + 2, buy.y + 17);
        }
    }

    private void drawUpgradeCard(Graphics2D g, int track) {

        Upgrades ship = game.hangar;
        Rectangle r = Layout.UPGRADE_CARDS[track];
        Rectangle buy = Layout.BUY_BUTTONS[track];
        Rectangle sell = Layout.SELL_BUTTONS[track];

        boolean phase2 = ship.isPhase2(track);
        boolean maxed = ship.isMaxed(track);
        Color accent = maxed ? UI.GOLD : (phase2 ? UI.VIOLET : UI.CYAN);
        boolean active = hover(buy) || hover(sell) || game.preview.subject() == track;
        boolean pick = picked(track);

        UI.glass(g, r.x, r.y, r.width, r.height, 16, active ? accent : pick ? UI.GREEN : UI.mix(accent, UI.DARK, 0.45));
        if (pick) {
            // Recommended: a thumbs up beside the hotkey, bobbing gently
            int bob = (int) Math.round(Math.sin(game.frame * 0.12) * 1.5);
            thumbsUp(g, r.x + r.width - 62, r.y + 9 + bob, 2, UI.GREEN);
        }

        // Name, MK II badge (or "Phase 1") and hotkey
        iconBadge(g, TRACK_ICONS[track], r.x + 24, r.y + 23, 13, accent);

        g.setFont(UI.bold(14f));
        g.setColor(Color.WHITE);
        g.drawString(capitalizeWords(Upgrades.NAMES[track]), r.x + 44, r.y + 20);

        if (phase2) {
            UI.badge(g, maxed ? "MK II  MAX" : "MK II", r.x + 44, r.y + 24, maxed ? UI.GOLD : UI.VIOLET);
        } else {
            g.setFont(UI.plain(11f));
            g.setColor(UI.MUTED);
            boolean fitted = track < Upgrades.CORE_TRACKS || ship.getLevel(track) > 0;    // the support systems start uninstalled
            g.drawString(fitted ? "Phase 1" : "Not fitted", r.x + 44, r.y + 35);
        }

        UI.keycap(g, String.valueOf(track + 1), r.x + r.width - 34, r.y + 9);

        // Level blocks: phase 1 (cyan) then MK II (violet)
        int start = ship.getStartLevel(track);
        int steps1 = ship.getPhase1Max(track) - start;
        int steps2 = ship.getMaxLevel(track) - ship.getPhase1Max(track);
        int bought = ship.getLevel(track) - start;
        int segX = r.x + 12;
        int segW = r.width - 24;
        int gap = 8;
        int w1 = (segW - gap) * steps1 / (steps1 + steps2);

        UI.segments(g, segX, r.y + 44, w1, 6, steps1, Math.min(bought, steps1), UI.CYAN);
        UI.segments(g, segX + w1 + gap, r.y + 44, segW - gap - w1, 6, steps2, Math.max(0, bought - steps1), UI.VIOLET);

        // Now, then next (or its status once maxed), two lines each
        String nextLabel;
        if (maxed) {
            nextLabel = (track == Upgrades.CANNONS) ? "Swap" : "Max";      // a maxed Cannons card swaps its max weapon
        } else {
            nextLabel = (ship.getLevel(track) + 1 > ship.getPhase1Max(track)) ? "MK II" : "Next";
        }

        labelled(g, "Now", ship.currentText(track), UI.TEXT, r.x + 12, r.y + 62, r.width - 24);
        labelled(g, nextLabel, ship.nextText(track), maxed ? UI.GOLD : UI.mix(accent, Color.WHITE, 0.45),
                 r.x + 12, r.y + 91, r.width - 24);

        // Buy (a maxed Cannons card switches the max weapon instead)
        if (maxed && track == Upgrades.CANNONS) {

            UI.button(g, buy, "", UI.GOLD, hover(buy), true, game.frame);
            g.setFont(UI.bold(12f));
            g.setColor(Color.WHITE);
            g.drawString("SWITCH", buy.x + 10, buy.y + 17);
            String sw = key(Controls.Action.SWITCH_WEAPON);
            UI.keycap(g, sw, buy.x + buy.width - 6 - UI.keycapWidth(g, sw), buy.y + 2);

        } else if (maxed) {

            UI.button(g, buy, "MAXED", UI.GOLD, false, false, game.frame);

        } else {

            boolean afford = ship.canBuy(track);
            boolean levelLocked = !ship.levelMet(track);
            Color buyColor = phase2 ? UI.VIOLET : UI.CYAN;

            UI.button(g, buy, "", buyColor, hover(buy), afford, game.frame);

            if (levelLocked) {
                // Needs a higher player level: show the level instead of the price
                g.setFont(UI.bold(11f));
                g.setColor(UI.VIOLET);
                UI.center(g, "NEEDS LEVEL " + ship.levelNeeded(track), buy.x + buy.width / 2, buy.y + 17);
            } else {
                g.setFont(UI.bold(12f));
                g.setColor(afford ? Color.WHITE : UI.MUTED);
                g.drawString("BUY", buy.x + 10, buy.y + 17);

                String price = fmt(ship.nextCost(track));
                int pw = UI.width(g, price);
                UI.icon(g, UI.Icon.COIN, buy.x + buy.width - 12 - pw - 10, buy.y + 12, 11, UI.GOLD);
                g.setColor(afford ? UI.GOLD : UI.RED);
                g.drawString(price, buy.x + buy.width - 10 - pw, buy.y + 17);
            }
        }

        // Sell (refund), on one line
        boolean canSell = ship.canRefund(track);
        UI.button(g, sell, "", UI.ORANGE, hover(sell) && canSell, canSell, game.frame);

        g.setFont(UI.bold(10f));
        String sellText = "SELL";
        String refund = canSell ? " +" + ship.refundValue(track) : "";
        int sx = sell.x + (sell.width - UI.width(g, sellText + refund)) / 2;
        g.setColor(canSell ? Color.WHITE : UI.MUTED);
        g.drawString(sellText, sx, sell.y + 17);
        g.setColor(UI.GOLD);
        g.drawString(refund, sx + UI.width(g, sellText), sell.y + 17);
    }

    /**
     * A small bold label, then the text after it on the same line, wrapped to at most two
     * lines (cut with "..." if it is longer). Used on the compact upgrade cards.
     */
    private static void labelled(Graphics2D g, String label, String text, Color colour, int x, int y, int width) {

        g.setFont(UI.bold(10f));
        g.setColor(UI.MUTED);
        g.drawString(label.toUpperCase(), x, y);
        int indent = UI.width(g, label.toUpperCase()) + 6;

        g.setFont(UI.plain(12f));
        g.setColor(colour);

        java.awt.FontMetrics metrics = g.getFontMetrics();
        String[] words = text.split(" ");
        String[] lines = {"", ""};
        int line = 0;
        boolean cut = false;

        for (String word : words) {

            int room = width - (line == 0 ? indent : 0);
            String attempt = lines[line].isEmpty() ? word : lines[line] + " " + word;

            if (metrics.stringWidth(attempt) <= room || lines[line].isEmpty()) {
                lines[line] = attempt;
            } else if (line == 0) {
                line = 1;
                lines[1] = word;
            } else {
                cut = true;
                break;
            }
        }

        if (cut) {
            String last = lines[1];
            while (!last.isEmpty() && metrics.stringWidth(last + "...") > width) {
                last = last.substring(0, last.length() - 1);
            }
            lines[1] = last.trim() + "...";
        }

        g.drawString(lines[0], x + indent, y);
        if (!lines[1].isEmpty()) {
            g.drawString(lines[1], x, y + 13);
        }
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
        int gap = 15;

        // A long message (like a max weapon's description) gets three smaller lines, so none is cut off
        if (lines.size() > 2) {
            tg.setFont(UI.bold(11f));
            lines = wrap(tg, game.upgradeMessage, 222);
            y = 554;
            gap = 13;
        }

        for (int i = 0; i < Math.min(3, lines.size()); i++) {
            tg.drawString(lines.get(i), 556, y + i * gap);
        }

        tg.dispose();
    }
}
