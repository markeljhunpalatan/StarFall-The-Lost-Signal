package starlightrescue;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Rectangle;

/**
 * The windows over a run: the pause screen, MISSION COMPLETE and its results, and the
 * ending (victory).
 */
final class ResultsScreen extends Screen {

    private static final int RESULTS_X = 110;

    private static final int RESULTS_Y = 40;

    private static final int RESULTS_W = 580;

    private static final int RESULTS_H = 500;

    ResultsScreen(Screens screens) {
        super(screens);
    }

    /** The pause menu, the mission results, or the victory screen. */
    @Override
    void draw(Graphics2D g) {
        switch (game.currentState) {
            case PAUSED:           screens.drawBattleOrPlanet(g); drawPaused(g); break;
            case MISSION_COMPLETE: screens.battle.drawGameplay(g); drawMissionComplete(g); break;
            case VICTORY:          drawVictory(g); break;
            default:               break;
        }
    }

    private void modalFrame(Graphics2D g, Color accent, String title, String subtitle) {

        g.setColor(new Color(4, 6, 18, 175));
        g.fillRect(0, 0, W, H);

        UI.glass(g, 190, 116, 420, 384, 24, accent);

        g.setPaint(new GradientPaint(190, 116, accent, 610, 116, UI.alpha(accent, 0)));
        UI.pixelFill(g, 206, 116, 388, 3, 3);

        g.setFont(UI.bold(32f));
        UI.title(g, title, W / 2, 172, 1f, Color.WHITE, UI.mix(accent, Color.WHITE, 0.35), 0);

        if (subtitle != null && !subtitle.isEmpty()) {
            UI.fit(g, subtitle, false, 14f, 380);
            g.setColor(UI.MUTED);
            UI.center(g, subtitle, W / 2, 198);
        }
    }

    private void statLine(Graphics2D g, String label, String value, Color valueColor, int y) {

        g.setFont(UI.plain(14f));
        g.setColor(UI.MUTED);
        g.drawString(label, 232, y);

        g.setFont(UI.bold(15f));
        g.setColor(valueColor);
        UI.right(g, value, 568, y);

        g.setColor(UI.alpha(Color.WHITE, 20));
        g.fillRect(232, y + 10, 336, 1);
    }

    private void modalButtons(Graphics2D g, String primary, Color primaryColor, String secondary) {

        UI.button(g, Layout.MODAL_PRIMARY, primary, primaryColor, hover(Layout.MODAL_PRIMARY), true, game.frame);

        if (secondary != null) {
            UI.button(g, Layout.MODAL_SECONDARY, secondary, UI.VIOLET, hover(Layout.MODAL_SECONDARY), true, game.frame);
        }
    }

    String runName() {

        if (game.bossRush.active) {
            return "Boss Rush";
        }

        if (game.selectedMode == GamePanel.GameMode.HARDCORE) {
            return "Hardcore";
        }

        if (game.selectedMode == GamePanel.GameMode.EXPEDITION && game.expedition != null) {
            if (game.planetLevel != null) {
                return "Expedition: " + game.planetLevel.planet.name;
            }
            return "Expedition: sector " + game.expedition.round;
        }

        if (game.selectedMode == GamePanel.GameMode.ADVENTURE && game.mission != null) {
            return "Mission " + game.missionNumber + ": " + capitalizeWords(game.missionName);
        }

        return capitalizeWords(game.missionName);
    }

    int runTicks() {
        return (game.selectedMode == GamePanel.GameMode.HARDCORE) ? game.hardcoreTicks : game.missionTicks;
    }

    private void drawPaused(Graphics2D g) {

        modalFrame(g, UI.CYAN, "Paused", runName());

        if (game.planetLevel != null) {
            PlanetLevel lv = game.planetLevel;
            statLine(g, "Score", fmt(game.score), Color.WHITE, 248);
            statLine(g, "Credits found", "+" + fmt(lv.creditsFound), UI.GOLD, 284);
            statLine(g, "Suit", lv.explorer.health() + " / " + Explorer.MAX_HEALTH
                     + "  \u00b7  " + Math.max(0, game.lives - 1) + " spare", UI.RED, 320);
            statLine(g, "Creatures", String.valueOf(lv.kills), Color.WHITE, 356);
        } else {
            statLine(g, "Score", fmt(game.score), Color.WHITE, 248);
            statLine(g, "Credits earned", "+" + fmt(game.creditsEarned), UI.GOLD, 284);
            statLine(g, "Lives", String.valueOf(game.lives), UI.RED, 320);
            statLine(g, "Time", time(runTicks()), Color.WHITE, 356);
        }

        // Your level and quests, without leaving the battle
        Rectangle q = Layout.PAUSE_QUESTS_BUTTON;
        UI.button(g, q, "", UI.GREEN, hover(q), true, game.frame);
        UI.icon(g, UI.Icon.TARGET, q.x + 22, q.y + q.height / 2, 12, hover(q) ? Color.WHITE : UI.GREEN);
        g.setFont(UI.bold(12f));
        g.setColor(hover(q) ? Color.WHITE : UI.TEXT);
        g.drawString("LEVEL & QUESTS", q.x + 40, q.y + 21);
        UI.keycap(g, "Q", q.x + q.width - 30, q.y + 5);

        g.setFont(UI.plain(11f));
        g.setColor(UI.MUTED);
        UI.center(g, "Press " + key(Controls.Action.PAUSE) + " to resume. Your credits are already saved.", W / 2, 422);

        modalButtons(g, "RESUME", UI.CYAN, "MAIN MENU");
    }

    private void drawMissionComplete(Graphics2D g) {

        if (game.bossRush.active) {
            drawBossRushComplete(g);
            return;
        }

        boolean level = game.selectedMode == GamePanel.GameMode.LEVEL;

        ResultStat[] stats = {
            new ResultStat(UI.Icon.TARGET, UI.CYAN, "Aliens", game.aliensDestroyed, false, ""),
            new ResultStat(UI.Icon.SKULL, UI.MAGENTA, "Bosses", game.bossesDestroyed, false, ""),
            new ResultStat(UI.Icon.COIN, UI.GOLD, "Credits earned", game.creditsEarned, false, "+"),
            new ResultStat(UI.Icon.CLOCK, UI.BLUE, "Mission time", game.missionTicks, true, "")
        };

        boolean flight = game.selectedMode == GamePanel.GameMode.EXPEDITION;
        String title = flight ? "Sector cleared" : (level ? "Level complete" : "Mission complete");
        drawResults(g, game.completeTimer, UI.GREEN, title, runName(),
                    UI.Icon.STAR, UI.GREEN, capitalizeWords(game.missionSummary), -1,
                    stats, flight ? "TO ORBIT" : "CONTINUE", 0, false);
    }

    /** The results when all seven bosses of the Boss Rush are down: the time, and whether it is the best. */
    private void drawBossRushComplete(Graphics2D g) {

        BossRush rush = game.bossRush;
        ResultStat[] stats = {
            new ResultStat(UI.Icon.SKULL, UI.MAGENTA, "Bosses", rush.beaten, false, ""),
            new ResultStat(UI.Icon.TARGET, UI.CYAN, "Escorts", game.aliensDestroyed, false, ""),
            new ResultStat(UI.Icon.COIN, UI.GOLD, "Credits earned", game.creditsEarned, false, "+"),
            new ResultStat(UI.Icon.CLOCK, UI.BLUE, "Time", game.hardcoreTicks, true, "")
        };
        String chip = rush.newBest ? "New best time: " + time(game.hardcoreTicks)
                                   : "Best time " + time(rush.bestTime()) + (rush.bestShip().isEmpty() ? "" : " (" + rush.bestShip() + ")");
        drawResults(g, game.completeTimer, UI.MAGENTA, "Boss Rush complete", "All " + BossRush.BOSSES + " bosses destroyed",
                    UI.Icon.STAR, rush.newBest ? UI.GOLD : UI.MAGENTA, chip, -1, stats, "FLY IT AGAIN", 0, false);
    }

    /** One number on the results: an icon, the number (it counts up), and what it is. */
    static final class ResultStat {

        final UI.Icon icon;
        final Color color;
        final String label;
        final int value;
        final boolean isTime;       // a number of ticks, shown as m:ss
        final String prefix;
        final String text;          // shown as it is instead of a number (or null)

        ResultStat(UI.Icon icon, Color color, String label, int value, boolean isTime, String prefix) {
            this.icon = icon;
            this.color = color;
            this.label = label;
            this.value = value;
            this.isTime = isTime;
            this.prefix = prefix;
            this.text = null;
        }

        ResultStat(UI.Icon icon, Color color, String label, String text) {
            this.icon = icon;
            this.color = color;
            this.label = label;
            this.value = 0;
            this.isTime = false;
            this.prefix = "";
            this.text = text;
        }

        /** The number part of the way through counting up (k from 0 to 1). */
        String shown(double k) {
            if (text != null) {
                return text;
            }
            int v = (int) Math.round(value * k);
            return isTime ? time(v) : prefix + fmt(v);
        }
    }

    /** How much bigger than normal something popping in is (overshoots a little, then settles). */
    private static double pop(double a) {
        double c = 1.7;
        double x = a - 1;
        return 1 + (c + 1) * x * x * x + c * x * x;
    }

    /**
     * The results after a game. The panel slides up over the dimmed battle, the score
     * counts up, a line about how far you got appears, the four stat tiles pop in one
     * after another with their numbers counting, the pilot's XP bar fills, and the
     * buttons appear (from buttonsFrom). t = ticks since the results began.
     * chipBar is how full the little bar in that line is (below 0 = no bar).
     */
    void drawResults(Graphics2D g0, int t, Color accent, String title, String subtitle,
                             UI.Icon chipIcon, Color chipColor, String chip, double chipBar,
                             ResultStat[] stats, String primary, int buttonsFrom, boolean gameOver) {

        double in = ease(clamp01(t / 26.0));
        Graphics2D g = (Graphics2D) g0.create();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) in));

        g.setColor(new Color(4, 6, 18, 175));
        g.fillRect(0, 0, W, H);

        g.translate(0, (int) Math.round(64 * (1 - in)));

        int x = RESULTS_X;
        int y = RESULTS_Y;
        UI.glass(g, x, y, RESULTS_W, RESULTS_H, 26, accent);

        // A bright line along the top, fading out at both ends
        g.setPaint(new java.awt.LinearGradientPaint(x + 24, y, x + RESULTS_W - 24, y, new float[]{0f, 0.5f, 1f},
            new Color[]{UI.alpha(accent, 0), accent, UI.alpha(accent, 0)}));
        g.fillRect(x + 24, y, RESULTS_W - 48, 3);

        // The title and what was played
        g.setFont(UI.bold(30f));
        UI.title(g, title.toUpperCase(), W / 2, y + 54, 4f, Color.WHITE, UI.mix(accent, Color.WHITE, 0.35), 0);

        UI.fit(g, subtitle, false, 14f, RESULTS_W - 60);
        g.setColor(UI.MUTED);
        UI.center(g, subtitle, W / 2, y + 80);

        // The score, counting up
        double count = ease(clamp01((t - 8) / 36.0));
        g.setFont(UI.bold(11f));
        g.setColor(UI.MUTED);
        UI.tracked(g, "FINAL SCORE", W / 2, y + 112, 3f);

        g.setFont(UI.bold(46f));
        UI.fit(g, fmt((int) Math.round(game.score * count)), true, 46f, RESULTS_W - 80);
        UI.title(g, fmt((int) Math.round(game.score * count)), W / 2, y + 160, 1f,
                 Color.WHITE, UI.mix(UI.GOLD, Color.WHITE, 0.45), 4);

        if (gameOver) {
            drawResultsBest(g, t, y + 188);
        } else {
            drawResultsLives(g, t, y + 188);
        }

        // How far you got, in one line (with a little bar)
        double chipIn = clamp01((t - 14) / 10.0);
        if (chip != null && !chip.isEmpty() && chipIn > 0) {
            drawResultsChip(g, chipIn, chipIcon, chipColor, chip, chipBar, y + 204);
        }

        // The stat tiles, one after another
        int tw = 128;
        int gap = 12;
        int tx = W / 2 - (stats.length * tw + (stats.length - 1) * gap) / 2;
        for (int i = 0; i < stats.length; i++) {
            double appear = clamp01((t - 16 - 5 * i) / 12.0);
            double k = ease(clamp01((t - 18 - 5 * i) / 24.0));
            drawResultTile(g, tx + i * (tw + gap), y + 246, tw, 94, stats[i], appear, k);
        }

        // The pilot's level: the XP bar fills, with the XP this run beside it
        drawResultsPilot(g, t, y + 352);

        // The buttons
        double buttons = clamp01((t - buttonsFrom) / 10.0);
        if (buttons > 0) {
            Graphics2D b = (Graphics2D) g.create();
            b.translate(0, -(int) Math.round(64 * (1 - in)));     // the buttons are clicked where they are
            b.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) (in * buttons)));
            UI.button(b, Layout.RESULTS_PRIMARY, primary, accent, hover(Layout.RESULTS_PRIMARY), true, game.frame);
            UI.button(b, Layout.RESULTS_SECONDARY, "MAIN MENU", UI.VIOLET, hover(Layout.RESULTS_SECONDARY), true, game.frame);
            b.dispose();
        }

        g.dispose();
    }

    /** Under the score after a game over: your best, or NEW BEST SCORE popping in once the score has counted up. */
    private void drawResultsBest(Graphics2D g, int t, int baseline) {

        double a = clamp01((t - 40) / 10.0);
        if (a <= 0) {
            return;
        }

        if (game.newHighScore) {
            double scale = pop(a);
            Graphics2D bg = (Graphics2D) g.create();
            bg.translate(W / 2.0, baseline - 5);
            bg.scale(scale, scale);
            bg.translate(-W / 2.0, -(baseline - 5));
            bg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) a));
            bg.setFont(UI.bold(10f));
            int bw = UI.width(bg, "NEW BEST SCORE") + 12;
            UI.badge(bg, "NEW BEST SCORE", W / 2 - bw / 2, baseline - 13, UI.GOLD);

            // Sparkles twinkling either side of it
            int[][] spots = {{-14, -6}, {-26, 3}, {-38, -3}};
            for (int i = 0; i < spots.length * 2; i++) {
                int side = (i < spots.length) ? -1 : 1;
                int[] sp = spots[i % spots.length];
                double twinkle = 0.5 + 0.5 * Math.sin(game.frame * 0.13 + i * 1.7);
                int sx = W / 2 + side * (bw / 2 - sp[0]);
                int sy = baseline - 5 + sp[1];
                UI.icon(bg, UI.Icon.STAR, sx, sy, (int) Math.round(5 + 4 * twinkle),
                        UI.alpha(UI.GOLD, (int) (110 + 140 * twinkle)));
            }
            bg.dispose();
            return;
        }

        String label = "PERSONAL BEST  ";
        String value = fmt(game.saves.bestFor(game.saves.scoreKey()));
        if (game.bossRush.active) {
            int best = game.bossRush.bestTime();
            label = "BOSS RUSH BEST  ";
            value = best > 0 ? time(best) : "not beaten yet";
        }
        g.setFont(UI.bold(10f));
        int lw = UI.trackedWidth(g, label, 1.5f);
        g.setFont(UI.bold(13f));
        int vw = UI.width(g, value);
        int left = W / 2 - (lw + vw) / 2;

        Graphics2D lg = (Graphics2D) g.create();
        lg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER,
            (float) (a * ((AlphaComposite) g.getComposite()).getAlpha())));
        lg.setFont(UI.bold(10f));
        lg.setColor(UI.MUTED);
        UI.trackedLeft(lg, label, left, baseline, 1.5f);
        lg.setFont(UI.bold(13f));
        lg.setColor(UI.GOLD);
        lg.drawString(value, left + lw, baseline);
        lg.dispose();
    }

    /** Under the score after a mission: the lives you came home with. */
    private void drawResultsLives(Graphics2D g, int t, int baseline) {

        double a = clamp01((t - 10) / 10.0);
        if (a <= 0) {
            return;
        }

        int n = GamePanel.MAX_LIVES;
        int step = 22;
        g.setFont(UI.bold(10f));
        int lw = UI.trackedWidth(g, "LIVES LEFT", 1.5f) + 12;
        int left = W / 2 - (lw + n * step) / 2;

        Graphics2D lg = (Graphics2D) g.create();
        lg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER,
            (float) (a * ((AlphaComposite) g.getComposite()).getAlpha())));
        lg.setColor(UI.MUTED);
        UI.trackedLeft(lg, "LIVES LEFT", left, baseline, 1.5f);
        for (int i = 0; i < n; i++) {
            boolean full = i < game.lives;
            UI.icon(lg, UI.Icon.HEART, left + lw + i * step + 8, baseline - 4, 15, full ? UI.RED : new Color(70, 52, 78));
        }
        lg.dispose();
    }

    /** The line about how far you got: a rounded pill with an icon, the words, and maybe a little bar. */
    private void drawResultsChip(Graphics2D g, double a, UI.Icon icon, Color c, String text, double bar, int y) {

        Graphics2D cg = (Graphics2D) g.create();
        cg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER,
            (float) (a * ((AlphaComposite) g.getComposite()).getAlpha())));
        cg.translate(0, (int) Math.round(8 * (1 - ease(a))));

        cg.setFont(UI.bold(12.5f));
        int textW = Math.min(UI.width(cg, text), 380);
        int barW = (bar >= 0) ? 96 : 0;
        int w = 40 + textW + (barW > 0 ? barW + 14 : 0) + 16;
        int h = 28;
        int x = W / 2 - w / 2;

        cg.setColor(UI.alpha(c, 30));
        UI.pixelFill(cg, x, y, w, h, h);
        cg.setStroke(new BasicStroke(1.2f));
        cg.setColor(UI.alpha(c, 140));
        UI.pixelDraw(cg, x, y, w, h, h);

        UI.icon(cg, icon, x + 20, y + h / 2, 13, c);
        UI.fit(cg, text, true, 12.5f, 380);
        cg.setColor(UI.TEXT);
        cg.drawString(text, x + 36, y + 19);

        if (barW > 0) {
            UI.bar(cg, x + 36 + textW + 14, y + 11, barW, 6, bar * ease(a), UI.mix(c, UI.DARK, 0.3), c, null);
        }
        cg.dispose();
    }

    /** One stat tile: it pops in (appear 0 to 1) and its number counts up (k 0 to 1). */
    private void drawResultTile(Graphics2D g, int x, int y, int w, int h, ResultStat stat, double appear, double k) {

        if (appear <= 0) {
            return;
        }

        Graphics2D tg = (Graphics2D) g.create();
        double scale = 0.82 + 0.18 * pop(appear);
        tg.translate(x + w / 2.0, y + h / 2.0);
        tg.scale(scale, scale);
        tg.translate(-(x + w / 2.0), -(y + h / 2.0));
        tg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER,
            (float) (appear * ((AlphaComposite) g.getComposite()).getAlpha())));

        tg.setPaint(new GradientPaint(x, y, new Color(22, 30, 64, 220), x, y + h, new Color(8, 12, 30, 230)));
        UI.pixelFill(tg, x, y, w, h, 18);
        tg.setStroke(new BasicStroke(1.2f));
        tg.setColor(UI.alpha(stat.color, 90));
        UI.pixelDraw(tg, x, y, w, h, 18);
        tg.setPaint(new GradientPaint(x + 14, y, UI.alpha(stat.color, 0), x + w / 2f, y, stat.color, true));
        tg.fillRect(x + 14, y, w - 28, 2);

        // The icon in a soft glowing circle
        int cx = x + w / 2;
        tg.setColor(UI.alpha(stat.color, 36));
        UI.pixelOval(tg, cx - 17, y + 12, 34, 34, true);
        tg.setColor(UI.alpha(stat.color, 90));
        UI.pixelOval(tg, cx - 17, y + 12, 34, 34, false);
        UI.icon(tg, stat.icon, cx, y + 29, 17, stat.color);

        String value = stat.shown(k);
        UI.fit(tg, value, true, 21f, w - 14);
        tg.setColor(k >= 1 ? Color.WHITE : UI.TEXT);
        UI.center(tg, value, cx, y + 70);

        tg.setFont(UI.bold(9.5f));
        tg.setColor(UI.MUTED);
        String label = stat.label.toUpperCase();
        float tracking = UI.trackedWidth(tg, label, 1.4f) <= w - 12 ? 1.4f : 0.4f;
        UI.tracked(tg, label, cx, y + 86, tracking);
        tg.dispose();
    }

    /** The pilot's level after a game: the XP bar filling up, the quest for the next level, and the XP this run. */
    private void drawResultsPilot(Graphics2D g, int t, int y) {

        double a = clamp01((t - 30) / 10.0);
        if (a <= 0) {
            return;
        }

        Upgrades pilot = game.hangar;
        Graphics2D pg = (Graphics2D) g.create();
        pg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER,
            (float) (a * ((AlphaComposite) g.getComposite()).getAlpha())));

        int x = 126;
        int w = 548;
        int h = 58;
        pg.setColor(new Color(8, 12, 30, 170));
        UI.pixelFill(pg, x, y, w, h, 18);
        pg.setStroke(new BasicStroke(1f));
        pg.setColor(UI.alpha(UI.GOLD, 60));
        UI.pixelDraw(pg, x, y, w, h, 18);

        // The level
        UI.icon(pg, UI.Icon.STAR, x + 26, y + h / 2, 22, UI.GOLD);
        pg.setFont(UI.bold(9.5f));
        pg.setColor(UI.MUTED);
        UI.trackedLeft(pg, "PILOT", x + 46, y + 23, 1.5f);
        pg.setFont(UI.bold(18f));
        pg.setColor(UI.GOLD);
        pg.drawString("LV " + pilot.playerLevel(), x + 46, y + 44);

        // The bar, filling up
        double fill = ease(clamp01((t - 34) / 30.0));
        int barX = x + 118;
        int barW = 300;
        boolean waiting = pilot.xpFull() && !pilot.questDone();
        Color c1 = waiting ? UI.ORANGE : new Color(255, 170, 40);
        Color c2 = waiting ? new Color(255, 110, 50) : UI.GOLD;
        UI.bar(pg, barX, y + 16, barW, 9, pilot.levelProgress() * fill, c1, c2, null);

        Quest quest = pilot.currentQuest();
        String line;
        if (quest == null) {
            line = "Every level reached";
        } else if (pilot.questDone()) {
            line = "Quest done: " + quest.text;
        } else {
            line = "Next level: " + quest.text + "  " + pilot.getQuestProgress() + "/" + quest.target;
        }
        UI.fit(pg, line, false, 11f, barW);
        pg.setColor(quest != null && pilot.questDone() ? UI.GREEN : UI.TEXT);
        pg.drawString(line, barX, y + 44);

        // The XP this run
        double k = ease(clamp01((t - 34) / 30.0));
        pg.setFont(UI.bold(17f));
        pg.setColor(UI.GOLD);
        UI.right(pg, "+" + fmt((int) Math.round(game.xpEarned * k)) + " XP", x + w - 18, y + 28);
        pg.setFont(UI.plain(11f));
        pg.setColor(UI.MUTED);
        UI.right(pg, "this run", x + w - 18, y + 45);
        pg.dispose();
    }

    private void drawVictory(Graphics2D g) {

        g.setColor(new Color(0, 0, 0, 90));
        g.fillRect(0, 0, W, H);

        boolean alone = game.selectedMode == GamePanel.GameMode.ADVENTURE && !game.adventureFoundHer;
        boolean expedition = game.selectedMode == GamePanel.GameMode.EXPEDITION;

        g.setFont(UI.bold(64f));
        UI.title(g, alone ? "The End?" : "The End", W / 2, 150, 4f, new Color(255, 246, 214), UI.GOLD, 6);

        g.setFont(UI.plain(20f));
        g.setColor(new Color(244, 240, 230));
        UI.center(g, alone ? "You made it home - but she is still out there."
                           : (expedition ? "You found her, and brought her home." : "You brought her home."), W / 2, 200);

        UI.glass(g, 110, 232, 580, 150, 24, UI.GOLD);

        ResultStat[] stats = {
            new ResultStat(UI.Icon.STAR, UI.GOLD, "Final score", game.score, false, ""),
            new ResultStat(UI.Icon.STAR, UI.CYAN,
                           game.selectedMode == GamePanel.GameMode.EXPEDITION ? "Best expedition" : "Best adventure",
                           game.saves.bestFor(game.selectedMode == GamePanel.GameMode.EXPEDITION ? "expedition" : "adventure"), false, ""),
            new ResultStat(UI.Icon.COIN, UI.GOLD, "Wallet", game.hangar.getCredits(), false, ""),
            new ResultStat(UI.Icon.SHIP, UI.VIOLET, "Ship class", capitalize(game.hangar.getShipClass()))
        };
        for (int i = 0; i < stats.length; i++) {
            drawResultTile(g, 126 + i * 140, 248, 128, 94, stats[i], 1, 1);
        }

        if (game.newHighScore) {
            g.setFont(UI.bold(10f));
            int bw = UI.width(g, "NEW BEST SCORE") + 12;
            UI.badge(g, "NEW BEST SCORE", W / 2 - bw / 2, 356, UI.GOLD);
        }

        if (alone) {
            // Her signal is still out there: go and find her (Expedition mode), or stop here
            Color pink = new Color(255, 140, 185);
            g.setFont(UI.bold(14f));
            g.setColor(pink);
            UI.center(g, "Her signal still calls from beyond the charted stars.", W / 2, 416);
            g.setFont(UI.plain(12f));
            g.setColor(UI.alpha(UI.TEXT, 220));
            UI.center(g, "Go back out on an Expedition and search the uncharted worlds for her.", W / 2, 438);

            g.setFont(UI.plain(11f));
            g.setColor(UI.MUTED);
            UI.center(g, "Enter: find her   ·   M: main menu", W / 2, 468);

            UI.button(g, Layout.VICTORY_FIND_BUTTON, "FIND HER", pink, hover(Layout.VICTORY_FIND_BUTTON), true, game.frame);
            UI.button(g, Layout.VICTORY_MENU_SIDE, "MAIN MENU", UI.GOLD, hover(Layout.VICTORY_MENU_SIDE), true, game.frame);
            return;
        }

        g.setFont(UI.plain(13f));
        g.setColor(UI.MUTED);
        UI.center(g, "Thank you for playing " + capitalize(Story.TITLE) + ".", W / 2, 456);

        UI.button(g, Layout.VICTORY_BUTTON, "MAIN MENU", UI.GOLD, hover(Layout.VICTORY_BUTTON), true, game.frame);
    }
}
