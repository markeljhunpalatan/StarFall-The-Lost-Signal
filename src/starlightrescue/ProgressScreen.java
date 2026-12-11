package starlightrescue;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.List;

/**
 * The Quests screen: each ship's pilot level bar and all nine quests.
 */
final class ProgressScreen extends Screen {

    ProgressScreen(Screens screens) {
        super(screens);
    }

    @Override
    void draw(Graphics2D g) {
        drawProgress(g);
    }

    /**
     * Your pilot level: a bar across all ten levels, how much XP is left, and the list of
     * quests (one per level) with what is done, what is next, and what each level opens up.
     * Every ship levels up on its own, so the tabs switch between them. From the pause
     * screen the battle stays behind it, frozen.
     */
    private void drawProgress(Graphics2D g) {

        boolean fromPause = game.progressReturn == GamePanel.GameState.PAUSED;

        if (fromPause) {
            screens.battle.drawGameplay(g);
            g.setColor(new Color(5, 7, 18, 242));
            g.fillRect(0, 0, W, H);
        }

        Upgrades ship = game.progression.progressProfile();
        int level = ship.playerLevel();

        g.setFont(UI.bold(26f));
        UI.title(g, "Pilot level", W / 2, 44, 1.5f, Color.WHITE, new Color(200, 220, 255), 0);

        for (int i = 0; i < Layout.PROGRESS_SHIP_TABS.length; i++) {
            if (game.progression.shipOpen(GamePanel.shipModeAt(i))) {
                pillTab(g, Layout.PROGRESS_SHIP_TABS[i], Progression.progressShipName(i), UI.GOLD, game.progressShip == i, 11.5f);
            } else {
                lockedTab(g, Layout.PROGRESS_SHIP_TABS[i], Progression.progressShipName(i), 11.5f);
            }
        }

        drawLevelTrack(g, ship, level);
        if (ship.isTopLevel()) {
            drawEndgame(g, ship, fromPause);         // every quest is done: the end-game takes their place
        } else {
            drawQuestList(g, ship, level);
        }

        UI.button(g, Layout.HELP_BACK_BUTTON, fromPause ? "BACK TO GAME" : "BACK", UI.VIOLET,
                  hover(Layout.HELP_BACK_BUTTON), true, game.frame);
    }

    /** The level bar across all ten levels: reached ones gold, the current one glowing, partly filled by XP. */
    private void drawLevelTrack(Graphics2D g, Upgrades ship, int level) {

        if (ship.isTopLevel()) {
            drawStarTrack(g, ship);
            return;
        }

        UI.glass(g, 40, 98, 720, 118, 18, UI.GOLD);

        g.setFont(UI.bold(20f));
        g.setColor(Color.WHITE);
        String head = "Level " + level;
        g.drawString(head, 60, 130);
        int headWidth = UI.width(g, head);
        g.setFont(UI.plain(12f));
        g.setColor(UI.MUTED);
        g.drawString("of " + Upgrades.MAX_PLAYER_LEVEL + "  ·  " + capitalize(ship.getShipClass()) + " class", 60 + headWidth + 10, 130);

        g.setFont(UI.bold(13f));
        g.setColor(UI.GOLD);
        String xp = ship.isTopLevel() ? ship.getXp() + " XP" : ship.getXp() + " / " + Upgrades.LEVEL_XP[level] + " XP";
        UI.right(g, xp, 740, 130);

        // The track: one node per level, joined by bars that fill as you go
        int n = Upgrades.MAX_PLAYER_LEVEL;
        int x0 = 76;
        int gap = (724 - x0) / (n - 1);
        int cy = 164;

        for (int lv = 1; lv < n; lv++) {
            int ax = x0 + (lv - 1) * gap;
            double fill = (level > lv) ? 1.0 : (level == lv ? ship.levelProgress() : 0.0);
            g.setColor(new Color(255, 255, 255, 28));
            UI.pixelFill(g, ax, cy - 3, gap, 6, 6);
            if (fill > 0) {
                boolean waiting = (level == lv && ship.xpFull() && !ship.questDone());
                g.setColor(waiting ? UI.ORANGE : UI.GOLD);
                UI.pixelFill(g, ax, cy - 3, (int) Math.round(gap * fill), 6, 6);
            }
        }

        for (int lv = 1; lv <= n; lv++) {

            int nx = x0 + (lv - 1) * gap;
            boolean reached = level >= lv;
            boolean current = level == lv;

            if (current) {
                int pulse = (int) (60 + 50 * Math.sin(game.frame * 0.1));
                g.setColor(UI.alpha(UI.GOLD, pulse));
                UI.pixelOval(g, nx - 19, cy - 19, 38, 38, true);
            }

            g.setColor(reached ? UI.GOLD : new Color(40, 46, 72));
            UI.pixelOval(g, nx - 13, cy - 13, 26, 26, true);
            g.setStroke(new BasicStroke(1.5f));
            g.setColor(reached ? UI.mix(UI.GOLD, Color.WHITE, 0.4) : new Color(255, 255, 255, 50));
            UI.pixelOval(g, nx - 13, cy - 13, 26, 26, false);
            g.setStroke(new BasicStroke(1f));

            g.setFont(UI.bold(12f));
            g.setColor(reached ? UI.DARK : UI.MUTED);
            UI.center(g, String.valueOf(lv), nx, cy + 4);
        }

        // What it takes to reach the next level
        String status;
        Color colour;
        if (ship.isTopLevel()) {
            status = "Top level reached: every upgrade is open";
            colour = UI.GOLD;
        } else if (ship.xpFull() && ship.questDone()) {
            status = "Level " + (level + 1) + " is ready!";
            colour = UI.GREEN;
        } else if (ship.xpFull()) {
            status = "XP full: finish the quest to reach level " + (level + 1);
            colour = UI.ORANGE;
        } else if (ship.questDone()) {
            status = "Quest done: earn " + ship.xpToNextLevel() + " more XP to reach level " + (level + 1);
            colour = UI.GREEN;
        } else {
            status = "Earn " + ship.xpToNextLevel() + " more XP and finish the quest to reach level " + (level + 1);
            colour = UI.TEXT;
        }
        g.setFont(UI.plain(12f));
        g.setColor(colour);
        UI.center(g, status, W / 2, 202);
    }

    /**
     * At the top level the bar becomes the star ranks: ten stars, each earned with more XP,
     * each worth more credits and quicker restocks in the quick shop.
     */
    private void drawStarTrack(Graphics2D g, Upgrades ship) {

        UI.glass(g, 40, 98, 720, 118, 18, UI.GOLD);

        int stars = ship.starRank();
        g.setFont(UI.bold(20f));
        g.setColor(Color.WHITE);
        String head = "Level " + Upgrades.MAX_PLAYER_LEVEL + (stars > 0 ? "  " + ship.starBadge() : "");
        g.drawString(head, 60, 130);
        int headWidth = UI.width(g, head);
        g.setFont(UI.plain(12f));
        g.setColor(UI.MUTED);
        g.drawString("Star ranks  ·  " + capitalize(ship.getShipClass()) + " class", 60 + headWidth + 10, 130);

        g.setFont(UI.bold(13f));
        g.setColor(UI.GOLD);
        UI.right(g, ship.maxStars() ? "Every star earned" : ship.xpToNextStar() + " XP to \u2605" + (stars + 1), 740, 130);

        int n = Upgrades.MAX_STARS;
        int x0 = 76;
        int gap = (724 - x0) / (n - 1);
        int cy = 164;

        // The bars between the stars fill with XP
        for (int i = 1; i < n; i++) {
            int ax = x0 + (i - 1) * gap;
            double fill = (stars > i) ? 1.0 : (stars == i ? ship.starProgress() : 0.0);
            g.setColor(new Color(255, 255, 255, 28));
            UI.pixelFill(g, ax, cy - 3, gap, 6, 6);
            if (fill > 0) {
                g.setColor(UI.GOLD);
                UI.pixelFill(g, ax, cy - 3, (int) Math.round(gap * fill), 6, 6);
            }
        }

        for (int i = 1; i <= n; i++) {
            int nx = x0 + (i - 1) * gap;
            boolean earned = stars >= i;
            boolean next = stars + 1 == i;
            if (next) {
                int pulse = (int) (50 + 50 * Math.sin(game.frame * 0.1));
                g.setColor(UI.alpha(UI.GOLD, pulse));
                UI.pixelOval(g, nx - 17, cy - 17, 34, 34, true);
            }
            star(g, nx, cy, earned ? 15 : 12, earned ? UI.GOLD : new Color(40, 46, 72),
                 earned ? UI.mix(UI.GOLD, Color.WHITE, 0.5) : new Color(255, 255, 255, 60));
            g.setFont(UI.bold(10f));
            g.setColor(earned ? UI.DARK : UI.MUTED);
            UI.center(g, String.valueOf(i), nx, cy + 4);
        }

        g.setFont(UI.plain(12f));
        g.setColor(stars > 0 ? UI.GOLD : UI.TEXT);
        String now = stars > 0 ? "Now +" + ship.starCreditBonus() + "% credits and " + ship.starRestockBonus() + "% quicker restocks"
                               : "Keep earning XP for star ranks";
        UI.center(g, now + "  ·  each star: +" + Upgrades.STAR_CREDIT_BONUS + "% credits, "
                     + Upgrades.STAR_RESTOCK_BONUS + "% quicker quick-shop restocks", W / 2, 202);
    }

    /** True if the Pilot level screen shows the paint shop and Boss Rush buttons (a top-level ship, not from the pause screen). */
    boolean hubButtonsShown() {
        return game.progression.progressProfile().isTopLevel() && game.progressReturn != GamePanel.GameState.PAUSED;
    }

    /**
     * A ship at the top level: the day's star bounties, its weapon mastery, and the buttons to
     * the paint shop and the Boss Rush (not from the pause screen: those leave the battle).
     */
    private void drawEndgame(Graphics2D g, Upgrades ship, boolean fromPause) {

        drawBounties(g);
        drawMastery(g, ship);

        if (fromPause) {
            g.setFont(UI.plain(11.5f));
            g.setColor(UI.MUTED);
            UI.center(g, "The paint shop and the Boss Rush open from this screen in the main menu", W / 2, 506);
            return;
        }

        Rectangle paint = Layout.HUB_PAINT_BUTTON;
        UI.button(g, paint, "PAINT SHOP  ·  " + ship.livery.ownedCount() + " OWNED", UI.GOLD, hover(paint), true, game.frame);

        BossRush rush = game.bossRush;
        String rushText = rush.bestTime() > 0 ? "BOSS RUSH  ·  BEST " + time(rush.bestTime())
                        : rush.furthest() > 0 ? "BOSS RUSH  ·  " + rush.furthest() + " OF " + BossRush.BOSSES + " BEATEN"
                        : "BOSS RUSH  ·  " + BossRush.BOSSES + " BOSSES";
        Rectangle r = Layout.HUB_RUSH_BUTTON;
        UI.button(g, r, rushText, UI.MAGENTA, hover(r), true, game.frame);
    }

    /** The day's three contracts: what each asks, how far it is, and what it pays. */
    private void drawBounties(Graphics2D g) {

        Rectangle box = Layout.HUB_BOUNTIES;
        UI.glass(g, box.x, box.y, box.width, box.height, 18, UI.MAGENTA);

        g.setFont(UI.bold(11f));
        g.setColor(UI.MAGENTA);
        UI.trackedLeft(g, "STAR BOUNTIES", box.x + 20, box.y + 22, 2f);
        g.setFont(UI.plain(10.5f));
        g.setColor(UI.MUTED);
        UI.right(g, "Any level 10 ship  ·  new ones in " + Bounties.newIn(), box.x + box.width - 20, box.y + 22);

        Bounties bounties = game.bounties;
        Bounties.Contract[] list = bounties.contracts();
        Upgrades ship = game.progression.progressProfile();

        for (int i = 0; i < list.length; i++) {

            Bounties.Contract c = list[i];
            int y = box.y + 36 + i * 68;
            boolean done = bounties.done(i);
            Color accent = done ? UI.GREEN : (c.star ? UI.GOLD : UI.MAGENTA);

            g.setColor(UI.alpha(accent, done ? 22 : 14));
            UI.pixelFill(g, box.x + 12, y, box.width - 24, 62, 12);

            int textX = box.x + 26;
            if (c.star) {
                star(g, box.x + 30, y + 15, 8, UI.GOLD, UI.mix(UI.GOLD, Color.WHITE, 0.5));
                textX = box.x + 44;
            }
            g.setFont(UI.bold(12f));
            g.setColor(Color.WHITE);
            UI.fit(g, c.text(), true, 12f, box.x + box.width - 26 - textX);
            g.drawString(c.text(), textX, y + 20);

            // What it pays: the star bounty pays a paint you can't buy (while one is left for this ship)
            Paint paint = c.star ? bounties.rewardPaint(ship) : null;
            String pays = paint != null ? "Pays: " + paint.title + " " + paint.slot.title.toLowerCase() + " (can't be bought)"
                                        : "Pays: +" + fmt(c.credits) + " credits";
            g.setFont(UI.plain(10.5f));
            g.setColor(c.star ? UI.GOLD : UI.MUTED);
            g.drawString(pays, box.x + 26, y + 37);

            String text = done ? "DONE" : bounties.progress(i) + " / " + c.target;
            UI.bar(g, box.x + 26, y + 44, box.width - 52, 12, done ? 1.0 : bounties.progress(i) / (double) c.target,
                   UI.mix(accent, UI.DARK, 0.3), accent, text);
        }
    }

    /** Each max weapon's mastery challenge on this ship: how far it is, and what mastering it gives. */
    private void drawMastery(Graphics2D g, Upgrades ship) {

        Rectangle box = Layout.HUB_MASTERY;
        UI.glass(g, box.x, box.y, box.width, box.height, 18, UI.ORANGE);

        g.setFont(UI.bold(11f));
        g.setColor(UI.ORANGE);
        UI.trackedLeft(g, "WEAPON MASTERY", box.x + 20, box.y + 22, 2f);
        g.setFont(UI.plain(10.5f));
        g.setColor(UI.MUTED);
        UI.right(g, ship.mastery.masteredCount() + " of " + MaxWeapon.values().length, box.x + box.width - 20, box.y + 22);

        boolean armed = ship.isMaxed(Upgrades.CANNONS);

        for (MaxWeapon w : MaxWeapon.values()) {

            int y = box.y + 36 + w.ordinal() * 68;
            boolean done = ship.mastery.mastered(w);
            Color accent = done ? UI.GOLD : UI.ORANGE;

            g.setColor(UI.alpha(accent, done ? 26 : 12));
            UI.pixelFill(g, box.x + 12, y, box.width - 24, 62, 12);

            g.setFont(UI.bold(12f));
            g.setColor(done ? UI.GOLD : Color.WHITE);
            g.drawString(w.title, box.x + 24, y + 17);
            g.setFont(UI.bold(10f));
            g.setColor(done ? UI.GOLD : UI.MUTED);
            UI.right(g, done ? "MASTERED" : ship.mastery.progress(w) + " / " + Mastery.target(w), box.x + box.width - 24, y + 17);

            g.setFont(UI.plain(10f));
            g.setColor(UI.MUTED);
            String line = armed ? Mastery.challenge(w) : "Max out Cannons to fire it";
            UI.fit(g, line, false, 10f, box.width - 48);
            g.drawString(line, box.x + 24, y + 31);

            UI.bar(g, box.x + 24, y + 37, box.width - 48, 6, ship.mastery.progress(w) / (double) Mastery.target(w),
                   UI.mix(accent, UI.DARK, 0.3), accent, null);

            g.setFont(UI.plain(10f));
            g.setColor(done ? UI.GOLD : UI.alpha(UI.GOLD, 170));
            String reward = (done ? "" : "Then: ") + Mastery.reward(w);
            UI.fit(g, reward, false, 10f, box.width - 48);
            g.drawString(reward, box.x + 24, y + 56);
        }
    }

    /** A five-pointed star, r pixels from its middle to a point. */
    static void star(Graphics2D g, double cx, double cy, double r, Color fill, Color edge) {

        java.awt.geom.Path2D p = new java.awt.geom.Path2D.Double();
        for (int i = 0; i < 10; i++) {
            double a = -Math.PI / 2 + i * Math.PI / 5;
            double d = (i % 2 == 0) ? r : r * 0.45;
            if (i == 0) {
                p.moveTo(cx + Math.cos(a) * d, cy + Math.sin(a) * d);
            } else {
                p.lineTo(cx + Math.cos(a) * d, cy + Math.sin(a) * d);
            }
        }
        p.closePath();
        g.setColor(fill);
        g.fill(p);
        g.setStroke(new BasicStroke(1.5f));
        g.setColor(edge);
        g.draw(p);
        g.setStroke(new BasicStroke(1f));
    }

    /** Every quest, one per level: done ones ticked, the current one with its progress, later ones locked. */
    private void drawQuestList(Graphics2D g, Upgrades ship, int level) {

        UI.glass(g, 40, 226, 720, 306, 18, UI.CYAN);

        g.setFont(UI.bold(11f));
        g.setColor(UI.CYAN);
        UI.trackedLeft(g, "QUESTS", 60, 248, 2f);
        g.setFont(UI.plain(10.5f));
        g.setColor(UI.MUTED);
        UI.right(g, "One per level: earn the XP, then finish the quest to level up", 740, 248);

        for (int i = 0; i < Quest.count(); i++) {

            int from = i + 1;                       // the quest at this level ...
            int to = i + 2;                         // ... leads to this one
            Quest quest = Quest.forLevel(from);
            int y = 258 + i * 30;
            boolean done = level > from;
            boolean current = level == from;

            if (current) {
                g.setColor(UI.alpha(UI.GOLD, 26));
                UI.pixelFill(g, 52, y, 696, 28, 12);
                g.setColor(UI.alpha(UI.GOLD, 90));
                UI.pixelDraw(g, 52, y, 696, 28, 12);
            }

            // The status mark: a tick, a glowing ring, or a lock
            int cx = 70;
            int cy = y + 14;
            if (done) {
                g.setColor(UI.GREEN);
                UI.pixelOval(g, cx - 9, cy - 9, 18, 18, true);
                g.setColor(UI.DARK);
                g.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g.drawPolyline(new int[]{cx - 4, cx - 1, cx + 5}, new int[]{cy, cy + 4, cy - 4}, 3);
            } else if (current) {
                g.setColor(UI.GOLD);
                g.setStroke(new BasicStroke(2f));
                UI.pixelOval(g, cx - 8, cy - 8, 16, 16, false);
                int dot = 4 + (int) Math.round(2 * (0.5 + 0.5 * Math.sin(game.frame * 0.15)));
                UI.pixelOval(g, cx - dot / 2, cy - dot / 2, dot, dot, true);
            } else {
                g.setColor(new Color(40, 46, 72));
                UI.pixelOval(g, cx - 9, cy - 9, 18, 18, true);
                g.setColor(UI.MUTED);
                g.setStroke(new BasicStroke(1.4f));
                g.drawArc(cx - 3, cy - 6, 6, 7, 0, 180);
                UI.pixelFill(g, cx - 4, cy - 2, 8, 6, 2);
            }
            g.setStroke(new BasicStroke(1f));

            g.setFont(UI.bold(12f));
            g.setColor(done ? UI.GREEN : (current ? UI.GOLD : UI.MUTED));
            g.drawString("Level " + to, 88, y + 18);

            g.setFont(UI.plain(12.5f));
            g.setColor(done ? UI.TEXT : (current ? Color.WHITE : UI.MUTED));
            g.drawString(quest.text, 152, y + 13);

            g.setFont(UI.plain(10f));
            g.setColor(UI.MUTED);
            List<String> opens = ship.unlocksAt(to);
            String note = Upgrades.LEVEL_XP[to - 1] + " XP";
            if (!opens.isEmpty()) {
                note = "Opens " + upgradeNames(opens) + "  ·  " + note;
            }
            g.drawString(note, 152, y + 25);

            // On the right: done, the progress so far, or locked
            if (done) {
                g.setFont(UI.bold(11f));
                g.setColor(UI.GREEN);
                UI.right(g, "DONE", 736, y + 18);
            } else if (current) {
                double fraction = ship.getQuestProgress() / (double) quest.target;
                Color bar = ship.questDone() ? UI.GREEN : UI.GOLD;
                g.setColor(new Color(0, 0, 0, 110));
                UI.pixelFill(g, 566, y + 10, 120, 8, 8);
                g.setColor(bar);
                UI.pixelFill(g, 566, y + 10, (int) Math.round(120 * Math.min(1.0, fraction)), 8, 8);
                g.setFont(UI.bold(11f));
                g.setColor(bar);
                UI.right(g, ship.questDone() ? "DONE" : ship.getQuestProgress() + "/" + quest.target, 736, y + 18);
            } else {
                g.setFont(UI.plain(11f));
                g.setColor(UI.MUTED);
                UI.right(g, "Locked", 736, y + 18);
            }
        }
    }

    /** Upgrade names for a short line: "Cannons, Ammo core and Hull MK II". */
    private static String upgradeNames(List<String> names) {

        StringBuilder out = new StringBuilder();

        for (int i = 0; i < names.size(); i++) {
            String name = names.get(i);
            boolean mk2 = name.endsWith(" MK II");
            String base = mk2 ? name.substring(0, name.length() - 6) : name;
            base = base.charAt(0) + base.substring(1).toLowerCase();
            if (i > 0) {
                out.append(i == names.size() - 1 ? " and " : ", ");
            }
            out.append(base).append(mk2 ? " MK II" : "");
        }

        return out.toString();
    }
}
