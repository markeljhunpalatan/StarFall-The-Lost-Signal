package starlightrescue;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

/**
 * The card before a run: what you are about to play, then it opens into the battle.
 */
final class TitleCardScreen extends Screen {

    TitleCardScreen(Screens screens) {
        super(screens);
    }

    @Override
    void draw(Graphics2D g) {
        drawTitleCard(g);
    }

    /**
     * What you are about to play, over the mission's own scenery: the mode, the title
     * spreading out in big letters, the objective, then where you are going, the bosses
     * and your ship. Letterbox bars frame it, and at the end the title zooms through and
     * the card opens into the battle waiting behind it.
     */
    private void drawTitleCard(Graphics2D g) {

        int t = game.cardTimer;
        int opensAt = GamePanel.CARD_TICKS - GamePanel.CARD_OUT;
        double leave = ease(clamp01((t - opensAt) / (double) GamePanel.CARD_OUT));
        Color accent = cardAccent();

        // As it opens, the battle shows through from underneath
        if (leave > 0) {
            screens.battle.drawGameplay(g);
        }

        Graphics2D c = (Graphics2D) g.create();
        c.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) (1 - leave)));

        // Darken the scenery, more round the edges
        c.setColor(new Color(4, 6, 16, 150));
        c.fillRect(0, 0, W, H);
        c.setPaint(new RadialGradientPaint(new Point2D.Float(W / 2f, 280), 460, new float[]{0f, 1f},
            new Color[]{new Color(0, 0, 0, 0), new Color(0, 0, 0, 150)}));
        c.fillRect(0, 0, W, H);

        String[] text = titleCardText();

        // The title's size: as big as fits, its letters spreading apart as it fades in
        double in = ease(clamp01((t - 16) / 44.0));
        float size = 52f;
        float tracking = (float) (3 + 9 * in);
        c.setFont(UI.bold(size));
        while (size > 24 && UI.trackedWidth(c, text[1], 12f) > 720) {
            size -= 2;
            c.setFont(UI.bold(size));
        }
        int titleHalf = UI.trackedWidth(c, text[1], tracking) / 2;

        // A soft glow behind the title, and light streaming out from either side of it
        double streak = ease(clamp01((t - 6) / 30.0));
        Graphics2D eg = (Graphics2D) c.create();
        eg.translate(W / 2.0, 250);
        eg.scale(1.0, 0.24);
        eg.setPaint(new RadialGradientPaint(new Point2D.Float(0, 0), 330, new float[]{0f, 1f},
            new Color[]{UI.alpha(accent, (int) (80 * streak)), UI.alpha(accent, 0)}));
        UI.pixelOval(eg, -330, -330, 660, 660, true);
        eg.dispose();

        int reach = (int) ((W / 2 - titleHalf - 18) * streak);
        int edge = titleHalf + 18;
        c.setPaint(new GradientPaint(W / 2f - edge, 0, new Color(255, 255, 255, (int) (210 * streak)), W / 2f - edge - reach, 0, UI.alpha(accent, 0)));
        c.fillRect(W / 2 - edge - reach, 249, Math.max(1, reach), 2);
        c.setPaint(new GradientPaint(W / 2f + edge, 0, new Color(255, 255, 255, (int) (210 * streak)), W / 2f + edge + reach, 0, UI.alpha(accent, 0)));
        c.fillRect(W / 2 + edge, 249, Math.max(1, reach), 2);

        // The kicker: which mode, small and spaced out
        double kick = clamp01((t - 10) / 24.0);
        c.setFont(UI.bold(13f));
        c.setColor(UI.alpha(accent, (int) (255 * kick)));
        UI.tracked(c, text[0], W / 2, 200 - (int) (8 * (1 - ease(kick))), 5f);

        // The title, zooming through at the end
        Graphics2D tg = (Graphics2D) c.create();
        double zoom = 1.0 + 0.35 * leave;
        tg.translate(W / 2.0, 250);
        tg.scale(zoom, zoom);
        tg.translate(-W / 2.0, -250);
        tg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) (in * (1 - leave))));
        tg.setFont(UI.bold(size));
        UI.title(tg, text[1], W / 2, 268, tracking, Color.WHITE, UI.mix(accent, Color.WHITE, 0.55), 4);
        tg.dispose();

        // A fine line under it, drawing outwards from the middle
        double line = ease(clamp01((t - 40) / 30.0));
        int lw = (int) (190 * line);
        c.setPaint(new GradientPaint(W / 2f, 0, UI.alpha(accent, 230), W / 2f - lw, 0, UI.alpha(accent, 0)));
        c.fillRect(W / 2 - lw, 288, lw, 1);
        c.setPaint(new GradientPaint(W / 2f, 0, UI.alpha(accent, 230), W / 2f + lw, 0, UI.alpha(accent, 0)));
        c.fillRect(W / 2, 288, lw, 1);
        introDiamond(c, W / 2, 288, 3, UI.alpha(accent, (int) (255 * line)));

        // The objective
        double goal = clamp01((t - 50) / 30.0);
        c.setFont(UI.plain(16f));
        c.setColor(new Color(230, 236, 255, (int) (235 * goal)));
        UI.center(c, text[2], W / 2, 322);

        // Where you are going, the bosses, and your ship
        double info = clamp01((t - 78) / 30.0);
        if (info > 0) {
            Graphics2D ig = (Graphics2D) c.create();
            ig.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) (info * (1 - leave))));
            ig.translate(0, (int) (10 * (1 - ease(info))));
            drawCardChips(ig, accent);
            ig.dispose();
        }

        c.dispose();

        // Letterbox bars: they slide in at the start and open out as the battle begins
        int bar = (int) (64 * ease(clamp01(t / 22.0)) * (1 - leave));
        g.setColor(Color.BLACK);
        g.fillRect(0, 0, W, bar);
        g.fillRect(0, H - bar, W, bar);

        if (bar > 20) {
            // A thin line along the bottom bar fills up until the battle begins, and how to skip
            double until = clamp01(t / (double) opensAt);
            g.setColor(new Color(255, 255, 255, 30));
            g.fillRect(0, H - bar, W, 1);
            g.setColor(UI.alpha(accent, 200));
            g.fillRect(0, H - bar, (int) (W * until), 1);
            g.setFont(UI.plain(11f));
            g.setColor(new Color(180, 190, 220, (int) (200 * clamp01((t - 30) / 30.0) * (1 - leave))));
            UI.center(g, "Press Enter to start now", W / 2, H - bar / 2 + 4);
        }

        // It comes up out of black
        if (t < 14) {
            g.setColor(new Color(0, 0, 0, (int) (255 * (1 - t / 14.0))));
            g.fillRect(0, 0, W, H);
        }
    }

    /** The card's colour: cyan for the Adventure, red for Hardcore, and each Level's own colour. */
    private Color cardAccent() {

        if (game.bossRush.active) {
            return UI.MAGENTA;
        }

        if (game.selectedMode == GamePanel.GameMode.HARDCORE) {
            return UI.RED;
        }

        if (game.selectedMode == GamePanel.GameMode.LEVEL) {
            Color[] colours = {UI.GREEN, UI.GOLD, UI.RED};
            return colours[game.selectedDifficulty.ordinal()];
        }

        return UI.CYAN;
    }

    /** The kicker (which mode), the title, and the objective. */
    private String[] titleCardText() {

        Mission m = game.mission;

        if (game.bossRush.active) {
            return new String[]{"BOSS RUSH  ·  " + BossRush.BOSSES + " BOSSES", "BOSS RUSH",
                                "Every boss at full power, back to back. Repairs between fights, but no lives back."};
        }

        if (game.selectedMode == GamePanel.GameMode.HARDCORE || m == null) {
            return new String[]{"HARDCORE  ·  ENDLESS", "ENDLESS SURVIVAL", "Survive the waves. A boss arrives every few waves."};
        }

        if (game.selectedMode == GamePanel.GameMode.LEVEL) {
            return new String[]{"LEVEL MODE  ·  ENDLESS", m.name, "Survive as long as you can: every round is faster and tougher."};
        }

        if (game.selectedMode == GamePanel.GameMode.EXPEDITION && game.expedition != null) {
            return new String[]{"EXPEDITION  ·  SECTOR " + game.expedition.round, m.name,
                                "Destroy " + m.target + " aliens to reach orbit."};
        }

        String goal = (m.objective == Mission.Objective.SURVIVE)
            ? "Survive " + m.target + " seconds"
            : "Destroy " + m.target + " aliens";

        if (m.bosses.size() == 1) {
            goal += (m.objective == Mission.Objective.SURVIVE ? ", then face the " : ", then defeat the ")
                  + capitalizeWords(m.bosses.get(0).name);
        } else if (m.bosses.size() > 1) {
            goal += " and defeat " + m.bosses.size() + " bosses";
        }

        return new String[]{"MISSION " + game.missionNumber + " OF " + Mission.CAMPAIGN.length, m.name, goal + "."};
    }

    /** The chips under the objective: where you are going, the bosses (or the best), and your ship. */
    private void drawCardChips(Graphics2D g, Color accent) {

        Mission m = game.mission;
        Upgrades ship = game.upgrades;
        List<Object[]> chips = new ArrayList<>();

        chips.add(new Object[]{UI.Icon.PLANET, sceneName(game.currentScene())});

        if (game.bossRush.active) {
            int best = game.bossRush.bestTime();
            chips.add(new Object[]{UI.Icon.SKULL, BossRush.BOSSES + " bosses  ·  no quick shop"});
            chips.add(new Object[]{UI.Icon.CLOCK, best > 0 ? "Best " + time(best) : "Furthest: boss " + Math.min(BossRush.BOSSES, game.bossRush.furthest() + 1)});
        } else if (game.selectedMode == GamePanel.GameMode.HARDCORE || m == null) {
            int best = game.saves.bestFor("hardcore");
            chips.add(new Object[]{UI.Icon.STAR, best > 0 ? "Best " + fmt(best) : "No record yet"});
        } else if (game.selectedMode == GamePanel.GameMode.EXPEDITION && game.expedition != null) {
            Planet p = game.expedition.current;
            if (p != null) {
                chips.add(new Object[]{UI.Icon.PLANET, p.name + "  ·  danger " + p.danger});
            }
            chips.add(new Object[]{UI.Icon.HEART, game.expedition.clues + (game.expedition.clues == 1 ? " clue" : " clues")});
        } else if (game.selectedMode == GamePanel.GameMode.LEVEL) {
            chips.add(new Object[]{UI.Icon.TARGET, m.target + " aliens a round"});
            int best = game.saves.bestFor(game.saves.scoreKey() + "_round");
            chips.add(new Object[]{UI.Icon.STAR, best > 0 ? "Best: round " + best : "First run"});
        } else {
            for (Mission.BossSpec spec : m.bosses) {
                chips.add(new Object[]{UI.Icon.SKULL, capitalizeWords(spec.name)});
            }
        }

        chips.add(new Object[]{UI.Icon.SHIP, capitalize(ship.getShipClass()) + "  ·  Lv " + ship.playerLevel()
                                             + "  ·  " + (GamePanel.START_LIVES + ship.getHullLevel()) + " lives"});

        // Lay them out in rows, centred, wrapping if they do not fit
        g.setFont(UI.bold(12f));
        int y = 350;
        int i = 0;
        while (i < chips.size()) {
            int rowWidth = 0;
            int j = i;
            while (j < chips.size()) {
                int w = UI.width(g, (String) chips.get(j)[1]) + 46;
                if (j > i && rowWidth + 10 + w > 700) {
                    break;
                }
                rowWidth += (j > i ? 10 : 0) + w;
                j++;
            }
            int x = W / 2 - rowWidth / 2;
            for (int k = i; k < j; k++) {
                String label = (String) chips.get(k)[1];
                int w = UI.width(g, label) + 46;
                g.setColor(new Color(10, 14, 32, 190));
                UI.pixelFill(g, x, y, w, 30, 30);
                g.setColor(UI.alpha(accent, 120));
                UI.pixelDraw(g, x, y, w, 30, 30);
                UI.icon(g, (UI.Icon) chips.get(k)[0], x + 18, y + 15, 12, accent);
                g.setFont(UI.bold(12f));
                g.setColor(new Color(235, 240, 255));
                g.drawString(label, x + 32, y + 20);
                x += w + 10;
            }
            y += 40;
            i = j;
        }

        // At the top player level the run is harder: say so
        if (game.maxLevelRun) {
            g.setFont(UI.bold(11f));
            int bw = UI.width(g, "MAX LEVEL: HARDER") + 12;
            UI.badge(g, "MAX LEVEL: HARDER", W / 2 - bw / 2, y + 2, UI.RED);
        }
    }

    private static String sceneName(SpaceBackground.Scene scene) {
        switch (scene) {
            case EARTH:      return "Earth orbit";
            case DEEP_SPACE: return "Deep space";
            case MOTHERSHIP: return "The alien mothership";
            case WORMHOLE:   return "The wormhole";
            case BLACK_HOLE: return "The black hole";
            case ALIEN_SPACE: return "Uncharted space";
            default:         return "Open space";
        }
    }
}
