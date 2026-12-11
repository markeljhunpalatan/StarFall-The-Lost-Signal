package starlightrescue;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/**
 * GAME OVER: your ship (or pilot) breaks apart, the signal is lost, then the results of
 * the run.
 */
final class GameOverScreen extends Screen {

    private int shardsForDeath = -1;          // which game over the shards below belong to

    private BufferedImage deadShip;           // the ship as it was when it was destroyed

    private final List<double[]> shards = new ArrayList<>();   // per shard: centroid x, y, speed x, y, spin, then the 3 corners

    private double deathX;

    private double deathY;

    GameOverScreen(Screens screens) {
        super(screens);
    }

    /** The wreck of the battle (or the planet) under the game-over card. */
    @Override
    void draw(Graphics2D g) {
        screens.drawBattleOrPlanet(g);
        drawGameOver(g);
    }

    /**
     * Game over, in four parts. The ship shatters: a flash, glowing pieces spinning away
     * in slow motion, embers and shockwaves. The signal drains: the frozen battle darkens,
     * red pulses round the edges, scanlines and static. "SIGNAL LOST" glitches in over a
     * heartbeat line that goes flat. Then the results slide up, the numbers count up,
     * and the buttons appear (from GamePanel.GAMEOVER_READY).
     */
    private void drawGameOver(Graphics2D g) {

        int t = game.gameOverTimer;

        if (shardsForDeath != game.deaths) {
            breakShip();
        }

        drawSignalDrain(g, t);
        drawShatter(g, t);

        double titleOut = 1.0 - clamp01((t - 96) / 16.0);
        if (t >= 44 && titleOut > 0) {
            drawSignalLost(g, t, titleOut);
        }

        if (t >= 96) {
            drawGameOverResults(g, t);
        }

        // The impact flash
        if (t < 8) {
            g.setColor(new Color(255, 250, 240, (int) (210 * (1 - t / 8.0))));
            g.fillRect(0, 0, W, H);
        }
    }

    /** Takes a picture of the ship where it died and cuts it into triangles. */
    private void breakShip() {

        shardsForDeath = game.deaths;
        shards.clear();
        PlanetLevel lv = game.planetLevel;
        if (lv != null) {
            deathX = lv.explorer.centerX() - lv.camX;      // on a planet it is the pilot who breaks apart
            deathY = lv.explorer.centerY();
        } else {
            deathX = game.player.getCenterX();
            deathY = game.player.getCenterY();
        }

        int iw = 200;
        int ih = 140;
        deadShip = new BufferedImage(iw, ih, BufferedImage.TYPE_INT_ARGB);
        Graphics2D sg = deadShip.createGraphics();
        sg.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
        sg.translate(iw / 2.0 - deathX, ih / 2.0 - deathY);
        if (lv != null) {
            lv.explorer.drawSnapshot(sg, lv.camX);
        } else {
            game.player.setBlinking(false);     // the last hit makes it blink: take the picture with it showing
            game.player.drawPlain(sg);          // just the ship: its trail should not break apart with it
        }
        sg.dispose();

        // Where the ship actually is in the picture
        int minX = iw, minY = ih, maxX = 0, maxY = 0;
        for (int y = 0; y < ih; y++) {
            for (int x = 0; x < iw; x++) {
                if ((deadShip.getRGB(x, y) >>> 24) > 40) {
                    minX = Math.min(minX, x);
                    minY = Math.min(minY, y);
                    maxX = Math.max(maxX, x);
                    maxY = Math.max(maxY, y);
                }
            }
        }
        if (maxX <= minX || maxY <= minY) {
            return;                                     // nothing to break (the ship was not drawn)
        }

        // A grid with jittered corners over the ship, each cell split into two triangles
        java.util.Random r = new java.util.Random(game.deaths * 7919L + 11);
        int cols = 5;
        int rows = 3;
        double x0 = minX - 1;
        double y0 = minY - 1;
        double cw = (maxX - minX + 2) / (double) cols;
        double ch = (maxY - minY + 2) / (double) rows;
        double[][][] pt = new double[cols + 1][rows + 1][];
        for (int i = 0; i <= cols; i++) {
            for (int j = 0; j <= rows; j++) {
                boolean edge = (i == 0 || j == 0 || i == cols || j == rows);
                double jx = edge ? 0 : (r.nextDouble() - 0.5) * cw * 0.6;
                double jy = edge ? 0 : (r.nextDouble() - 0.5) * ch * 0.6;
                pt[i][j] = new double[]{x0 + i * cw + jx, y0 + j * ch + jy};
            }
        }

        for (int i = 0; i < cols; i++) {
            for (int j = 0; j < rows; j++) {
                double[][][] tris = {
                    {pt[i][j], pt[i + 1][j], pt[i][j + 1]},
                    {pt[i + 1][j], pt[i + 1][j + 1], pt[i][j + 1]}
                };
                for (double[][] tri : tris) {
                    double cx = (tri[0][0] + tri[1][0] + tri[2][0]) / 3;
                    double cy = (tri[0][1] + tri[1][1] + tri[2][1]) / 3;
                    if (coverage(tri) < 3) {
                        continue;                       // hardly any of the ship in this piece
                    }
                    double dx = cx - iw / 2.0;
                    double dy = cy - ih / 2.0;
                    double len = Math.max(1.0, Math.hypot(dx, dy));
                    double speed = 1.4 + r.nextDouble() * 3.2;
                    double vx = dx / len * speed + (r.nextDouble() - 0.5) * 1.4;
                    double vy = dy / len * speed + (r.nextDouble() - 0.5) * 1.4;
                    double spin = (r.nextDouble() - 0.5) * 0.22;
                    shards.add(new double[]{cx, cy, vx, vy, spin,
                                            tri[0][0], tri[0][1], tri[1][0], tri[1][1], tri[2][0], tri[2][1]});
                }
            }
        }
    }

    /** How many of nine points spread inside a triangle land on the ship. */
    private int coverage(double[][] tri) {

        int n = 0;
        double[][] weights = {{1, 1, 1}, {4, 1, 1}, {1, 4, 1}, {1, 1, 4}, {2, 2, 1}, {2, 1, 2}, {1, 2, 2}, {6, 1, 1}, {1, 6, 1}};
        for (double[] w : weights) {
            double sum = w[0] + w[1] + w[2];
            double x = (tri[0][0] * w[0] + tri[1][0] * w[1] + tri[2][0] * w[2]) / sum;
            double y = (tri[0][1] * w[0] + tri[1][1] * w[1] + tri[2][1] * w[2]) / sum;
            if (solid(x, y)) {
                n++;
            }
        }
        return n;
    }

    private boolean solid(double x, double y) {
        int ix = (int) x;
        int iy = (int) y;
        return ix >= 0 && iy >= 0 && ix < deadShip.getWidth() && iy < deadShip.getHeight()
            && ((deadShip.getRGB(ix, iy) >>> 24) > 40);
    }

    /** How far something has drifted after t frames at this speed, slowing as it goes (slow motion). */
    private static double drift(int t) {
        double k = 0.955;
        return (1 - Math.pow(k, t)) / (1 - k);
    }

    /** The ship coming apart: glowing pieces, embers and two shockwaves. */
    private void drawShatter(Graphics2D g, int t) {

        if (t > 96) {
            return;
        }

        // Shockwaves
        double w1 = clamp01(t / 40.0);
        if (w1 < 1) {
            int r1 = (int) (12 + 230 * ease(w1));
            g.setStroke(new BasicStroke((float) (6 * (1 - w1) + 1)));
            g.setColor(new Color(255, 200, 140, (int) (220 * (1 - w1))));
            UI.pixelOval(g, (int) deathX - r1, (int) deathY - r1, r1 * 2, r1 * 2, false);
        }
        double w2 = clamp01(t / 28.0);
        if (w2 < 1) {
            int r2 = (int) (20 + 330 * ease(w2));
            g.setStroke(new BasicStroke(1.6f));
            g.setColor(new Color(200, 230, 255, (int) (160 * (1 - w2))));
            UI.pixelOval(g, (int) deathX - r2, (int) deathY - r2, r2 * 2, r2 * 2, false);
        }
        g.setStroke(new BasicStroke(1f));

        // Embers
        java.util.Random r = new java.util.Random(game.deaths * 31L + 5);
        double heat = clamp01(1 - t / 55.0);
        if (heat > 0) {
            double k = 0.93;
            double far = (1 - Math.pow(k, t)) / (1 - k);
            for (int i = 0; i < 46; i++) {
                double a = r.nextDouble() * Math.PI * 2;
                double sp = 2 + r.nextDouble() * 6;
                int ex = (int) (deathX + Math.cos(a) * sp * far);
                int ey = (int) (deathY + Math.sin(a) * sp * far);
                Color c = UI.mix(new Color(255, 120, 50), new Color(255, 240, 200), heat);
                g.setColor(UI.alpha(c, (int) (255 * heat)));
                int size = 2 + (i % 3 == 0 ? 1 : 0);
                g.fillRect(ex, ey, size, size);
            }
        }

        // The pieces of the ship, spinning away and fading out
        double fade = 1 - clamp01((t - 50) / 40.0);
        if (fade <= 0) {
            return;
        }
        double f = drift(t);
        double glow = clamp01(1 - t / 50.0);
        for (double[] s : shards) {
            Graphics2D sg = (Graphics2D) g.create();
            sg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) fade));
            sg.translate(deathX + (s[0] - deadShip.getWidth() / 2.0) + s[2] * f,
                         deathY + (s[1] - deadShip.getHeight() / 2.0) + s[3] * f);
            sg.rotate(s[4] * f);
            sg.translate(-s[0], -s[1]);
            java.awt.geom.Path2D tri = new java.awt.geom.Path2D.Double();
            tri.moveTo(s[5], s[6]);
            tri.lineTo(s[7], s[8]);
            tri.lineTo(s[9], s[10]);
            tri.closePath();
            Graphics2D clip = (Graphics2D) sg.create();
            clip.clip(tri);
            clip.drawImage(deadShip, 0, 0, null);
            clip.dispose();
            if (glow > 0) {
                sg.setStroke(new BasicStroke(1.4f));
                sg.setColor(new Color(255, 170, 70, (int) (220 * glow)));
                sg.draw(tri);
            }
            sg.dispose();
        }
    }

    /** The signal draining away: the battle darkens, red pulses round the edges, scanlines and static. */
    private void drawSignalDrain(Graphics2D g, int t) {

        double dark = ease(clamp01((t - 6) / 64.0));
        g.setColor(new Color(8, 10, 20, (int) (165 * dark)));
        g.fillRect(0, 0, W, H);

        double red = clamp01((t - 10) / 40.0);
        if (red > 0) {
            int a = (int) ((70 + 35 * Math.sin(t * 0.12)) * red);
            g.setPaint(new RadialGradientPaint(new Point2D.Float(W / 2f, H / 2f), 520, new float[]{0.45f, 1f},
                new Color[]{new Color(200, 20, 40, 0), new Color(200, 20, 40, a)}));
            g.fillRect(0, 0, W, H);
        }

        double lines = clamp01((t - 20) / 30.0);
        if (lines > 0) {
            g.setColor(new Color(0, 0, 0, (int) (45 * lines)));
            for (int y = 0; y < H; y += 3) {
                g.fillRect(0, y, W, 1);
            }
        }

        // Static: a burst now and then, with a torn band across the screen
        if (t > 28 && t % 37 < 3) {
            java.util.Random r = new java.util.Random(t * 131L);
            for (int i = 0; i < 380; i++) {
                int v = 120 + r.nextInt(135);
                g.setColor(new Color(v, v, v, 70 + r.nextInt(90)));
                g.fillRect(r.nextInt(W), r.nextInt(H), 2, 1);
            }
            int band = r.nextInt(H - 40);
            g.setColor(new Color(255, 255, 255, 26));
            g.fillRect(0, band, W, 8 + r.nextInt(18));
        }
    }

    /** "SIGNAL LOST": glitching letters with a red and cyan split, and a heartbeat line that goes flat. */
    private void drawSignalLost(Graphics2D g, int t, double alpha) {

        String text = "SIGNAL LOST";
        double appear = clamp01((t - 46) / 18.0);
        double glitch = Math.max(1.0 - clamp01((t - 46) / 26.0) * 0.8, (t % 41 < 3) ? 1.0 : 0.0);
        double split = 1.5 + 8 * glitch;

        g.setFont(UI.bold(62f));
        float tracking = 10f;
        int total = UI.trackedWidth(g, text, tracking);
        java.awt.FontMetrics fm = g.getFontMetrics();
        int baseline = 286;

        // Which letters show: they flicker in one by one
        boolean[] on = new boolean[text.length()];
        for (int i = 0; i < text.length(); i++) {
            double h = ((i * 73 + t * 31) % 100) / 100.0;
            on[i] = appear >= 1.0 || h < appear;
        }

        Color[] passes = {new Color(255, 40, 70), new Color(40, 220, 255), Color.WHITE};
        double[] shift = {-split, split, 0};
        int[] passAlpha = {150, 150, 255};
        for (int pass = 0; pass < 3; pass++) {
            float x = W / 2f - total / 2f;
            g.setColor(UI.alpha(passes[pass], (int) (passAlpha[pass] * alpha)));
            for (int i = 0; i < text.length(); i++) {
                String ch = String.valueOf(text.charAt(i));
                if (on[i]) {
                    g.drawString(ch, (float) (x + shift[pass]), baseline);
                }
                x += fm.stringWidth(ch) + tracking;
            }
        }

        // When the glitch is strong, a few bands of the title tear sideways
        if (glitch > 0.6) {
            java.util.Random r = new java.util.Random(t * 17L);
            for (int band = 0; band < 3; band++) {
                int by = baseline - 52 + r.nextInt(52);
                int bh = 4 + r.nextInt(8);
                int dx = (r.nextInt(25) - 12);
                Graphics2D bg = (Graphics2D) g.create();
                bg.clipRect(0, by, W, bh);
                bg.translate(dx, 0);
                bg.setColor(new Color(255, 255, 255, (int) (230 * alpha)));
                float x = W / 2f - total / 2f;
                for (int i = 0; i < text.length(); i++) {
                    String ch = String.valueOf(text.charAt(i));
                    if (on[i]) {
                        bg.drawString(ch, x, baseline);
                    }
                    x += fm.stringWidth(ch) + tracking;
                }
                bg.dispose();
            }
        }

        // The heartbeat line: it draws across, beats once, then goes flat
        double head = clamp01((t - 50) / 40.0);
        int lx0 = 120;
        int lx1 = 680;
        int ly = 330;
        int hx = (int) (lx0 + (lx1 - lx0) * head);
        java.awt.geom.Path2D line = new java.awt.geom.Path2D.Double();
        line.moveTo(lx0, ly);
        for (int x = lx0 + 4; x <= hx; x += 4) {
            double y = ly;
            double beat = x - 330;
            if (beat > 0 && beat < 44) {
                double[] shape = {0, -6, 4, -30, 26, -10, 0, 0, 0, 0, 0, 0};
                y = ly + shape[(int) (beat / 4)];
            }
            line.lineTo(x, y);
        }
        g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(255, 70, 90, (int) (210 * alpha)));
        g.draw(line);
        g.setStroke(new BasicStroke(1f));
        if (head < 1) {
            g.setPaint(new RadialGradientPaint(new Point2D.Float(hx, ly), 10, new float[]{0f, 1f},
                new Color[]{new Color(255, 200, 210, (int) (255 * alpha)), new Color(255, 70, 90, 0)}));
            UI.pixelOval(g, hx - 10, ly - 10, 20, 20, true);
        }

        g.setFont(UI.plain(14f));
        g.setColor(new Color(220, 226, 245, (int) (220 * alpha * appear)));
        UI.center(g, (game.planetLevel != null ? "Suit destroyed  ·  " : "Ship destroyed  ·  ") + screens.results.runName(), W / 2, 372);
    }

    /** The results, once "SIGNAL LOST" makes way for them (see drawResults). */
    private void drawGameOverResults(Graphics2D g, int t) {

        // How far you got
        UI.Icon icon;
        Color color;
        String chip;
        double bar = -1;

        if (game.selectedMode == GamePanel.GameMode.EXPEDITION && game.expedition != null) {
            drawExpeditionOver(g, t);
            return;
        }

        if (game.bossRush.active) {
            BossRush rush = game.bossRush;
            int reached = Math.min(BossRush.BOSSES, rush.beaten + 1);
            icon = UI.Icon.SKULL;
            color = UI.MAGENTA;
            chip = "Fell at boss " + reached + " of " + BossRush.BOSSES + "  ·  furthest " + Math.max(rush.beaten, rush.furthest()) + " beaten";
            bar = rush.beaten / (double) BossRush.BOSSES;
        } else if (game.selectedMode == GamePanel.GameMode.HARDCORE) {
            icon = UI.Icon.BOLT;
            color = UI.ORANGE;
            chip = "Threat level " + game.spawner.threatLevel() + " of 8 reached";
            bar = game.spawner.threatLevel() / 8.0;
        } else if (game.rounds.endlessLevel()) {
            int best = Math.max(game.levelRound + 1, game.saves.bestFor(game.saves.scoreKey() + "_round"));
            icon = UI.Icon.STAR;
            color = UI.GOLD;
            chip = "Reached round " + (game.levelRound + 1) + "  \u00b7  best round " + best;
        } else if (game.boss != null) {
            Boss boss = game.boss;
            int left = (int) Math.ceil(100.0 * boss.getHealth() / Math.max(1, boss.getMaxHealth()));
            icon = UI.Icon.SKULL;
            color = UI.RED;
            chip = capitalizeWords(boss.getName()) + " had " + left + "% health left";
            bar = left / 100.0;
        } else if (game.mission != null && game.mission.objective == Mission.Objective.SURVIVE) {
            icon = UI.Icon.CLOCK;
            color = UI.CYAN;
            chip = "Held on for " + (game.missionTicks / GamePanel.TICKS_PER_SECOND) + "s of " + game.mission.target + "s";
            bar = game.progress();
        } else if (game.missionTarget > 0) {
            icon = UI.Icon.TARGET;
            color = UI.CYAN;
            chip = "Mission progress  " + Math.min(game.enemiesDefeated, game.missionTarget) + " / " + game.missionTarget + " aliens";
            bar = game.progress();
        } else {
            icon = UI.Icon.TARGET;
            color = UI.CYAN;
            chip = "";
        }

        int bosses = (game.selectedMode == GamePanel.GameMode.HARDCORE && !game.bossRush.active)
            ? Math.max(game.hardcoreBossesDefeated, game.bossesDestroyed) : game.bossesDestroyed;

        ResultsScreen.ResultStat[] stats = {
            new ResultsScreen.ResultStat(UI.Icon.TARGET, UI.CYAN, "Aliens", game.aliensDestroyed, false, ""),
            new ResultsScreen.ResultStat(UI.Icon.SKULL, UI.MAGENTA, "Bosses", bosses, false, ""),
            new ResultsScreen.ResultStat(UI.Icon.COIN, UI.GOLD, "Credits kept", game.creditsEarned, false, "+"),
            new ResultsScreen.ResultStat(UI.Icon.CLOCK, UI.BLUE, "Time survived", screens.results.runTicks(), true, "")
        };

        boolean adventure = game.selectedMode == GamePanel.GameMode.ADVENTURE && game.mission != null;
        screens.results.drawResults(g, t - 96, UI.RED, "Signal lost", "Ship destroyed  \u00b7  " + screens.results.runName(),
                    icon, color, chip, bar, stats, adventure ? "RETRY MISSION" : "PLAY AGAIN", 16, true);
    }

    /** The results when an expedition ends: how far the search got. */
    private void drawExpeditionOver(Graphics2D g, int t) {

        Expedition ex = game.expedition;
        boolean planet = game.planetLevel != null;
        int aliens = ex.aliensDestroyed + (planet ? 0 : game.aliensDestroyed);
        int credits = ex.creditsEarned + (planet ? 0 : game.creditsEarned);

        String chip = "Sector " + ex.round + "  \u00b7  " + ex.clues + (ex.clues == 1 ? " clue" : " clues") + " to her signal";
        ResultsScreen.ResultStat[] stats = {
            new ResultsScreen.ResultStat(UI.Icon.TARGET, UI.CYAN, "Aliens", aliens + ex.creaturesKilled + (planet ? game.planetLevel.kills : 0), false, ""),
            new ResultsScreen.ResultStat(UI.Icon.SKULL, UI.MAGENTA, "Monsters", ex.monstersSlain, false, ""),
            new ResultsScreen.ResultStat(UI.Icon.COIN, UI.GOLD, "Credits kept", credits, false, "+"),
            new ResultsScreen.ResultStat(UI.Icon.PLANET, UI.GREEN, "Planets searched", ex.planetsLanded, false, "")
        };

        String subtitle = planet ? "Fell on " + game.planetLevel.planet.name : "Ship destroyed  \u00b7  " + screens.results.runName();
        screens.results.drawResults(g, t - 96, UI.RED, "Signal lost", subtitle, UI.Icon.HEART, UI.MAGENTA, chip,
                    -1, stats, "NEW EXPEDITION", 16, true);
    }
}
