package starlightrescue;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.Composite;
import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;

/**
 * The title screen (the ship over the horizon, the game's name) and the launch: the camera
 * follows your ship up to the stars and the lobby assembles around it.
 */
final class OpeningScreen extends Screen {

    private IntroShip introShip;

    private java.awt.Shape[] titleLetters;          // the title's letters, built once

    private java.awt.geom.Area titleShape;          // all of them together, for the light that sweeps across

    private int titleBaseline;

    boolean hideLobbyShip = false;     // while the launch flies the ship onto its stand

    private BufferedImage lobbyLayer;          // the lobby drawn on its own, so its panels can appear one by one

    private double titleExtras = 1.0;          // how much of the title's subtitle and ornament to show

    // The lobby's panels, in the order they appear during the launch, and how many frames
    // after LAUNCH_ASSEMBLE each one starts
    private static final Rectangle[] LAUNCH_PANELS = {
        new Rectangle(24, 136, 280, 392),               // your ship
        Layout.PLAY_BUTTON,
        Layout.HANGAR_BUTTON,
        Layout.QUESTS_BUTTON,
        Layout.ACHIEVEMENTS_BUTTON,
        Layout.SETTINGS_BUTTON,
        Layout.HOWTO_BUTTON,
        new Rectangle(324, 426, 452, 102),              // records
        new Rectangle(0, 536, W, 64),                   // the key hints
    };

    private static final int[] LAUNCH_PANEL_DELAY = {0, 8, 15, 21, 27, 34, 40, 48, 58};

    private static final int PANEL_TICKS = 28;          // how long a panel takes to appear

    private static final int LOBBY_TITLE_BOTTOM = 132;  // the lobby's title and subtitle are above this

    OpeningScreen(Screens screens) {
        super(screens);
    }

    /** The opening crawl, then the launch into the lobby. */
    @Override
    void draw(Graphics2D g) {
        if (game.currentState == GamePanel.GameState.OPENING) {
            drawOpening(g);
        } else {
            drawLaunch(g);
        }
    }

    /**
     * The intro: a cinematic sunrise over Earth. The screen fades up from black, the
     * letters of the title fall gently into place in gold, a light sweeps across them,
     * the subtitle and a fine gold ornament appear, stars fall across the sky and your
     * ship circles the Earth (see IntroShip). Press Enter, Space or click to go on.
     */
    private void drawOpening(Graphics2D g) {

        int t = game.frame - game.openingStart;

        drawIntroSky(g, t);
        drawIntroHorizon(g, t);
        drawIntroShip(g, t);
        drawIntroTitle(g, t);

        // The prompt, once the title has arrived
        double ready = clamp01((t - 185) / 40.0);
        if (ready > 0) {
            double pulse = 0.55 + 0.45 * Math.sin(t * 0.07);
            int a = (int) (255 * ready * pulse);
            g.setFont(UI.bold(13f));
            g.setColor(new Color(255, 240, 205, a));
            UI.tracked(g, "PRESS ENTER TO BEGIN", W / 2, 514, 4f);
            int half = UI.trackedWidth(g, "PRESS ENTER TO BEGIN", 4f) / 2;
            introDiamond(g, W / 2 - half - 22, 509, 4, new Color(240, 200, 110, a));
            introDiamond(g, W / 2 + half + 22, 509, 4, new Color(240, 200, 110, a));
            g.setFont(UI.plain(11f));
            g.setColor(new Color(200, 210, 235, (int) (150 * ready)));
            UI.center(g, "or press Space, or click anywhere", W / 2, 536);
        }

        // It all fades up from black
        if (t < 50) {
            g.setColor(new Color(0, 0, 0, (int) (255 * (1 - t / 50.0))));
            g.fillRect(0, 0, W, H);
        }
    }

    /**
     * From the title screen to the lobby, like one camera move. Your ship climbs away and
     * the camera tilts up after it: the dawn and the Earth sink out of the bottom of the
     * screen, the stars stream past, and the lobby's galaxy comes down into view. The title
     * glides up to its place at the top of the lobby and settles with a flare of light.
     * Then the lobby's panels appear one at a time like holograms (corner marks close in and
     * a scan line prints each one from the top down), and the ship dives back in and settles
     * onto its stand.
     */
    private void drawLaunch(Graphics2D g) {

        int t = game.launchTimer;
        int f = game.frame;
        double arrive = GamePanel.LAUNCH_ARRIVE;
        double rise = ease(t / arrive);                                     // how far the camera has tilted up
        double speed = 640 * 6 * clamp01(t / arrive) * (1 - clamp01(t / arrive)) / arrive;
        double tilt = 640 * rise;

        // The lobby's galaxy comes down into view from above
        double sky = ease((t - 12) / 62.0);
        if (sky > 0) {
            Graphics2D bg = (Graphics2D) g.create();
            bg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) sky));
            bg.translate(0, -200 * (1 - rise));
            LobbyBackdrop.draw(bg, f);
            bg.setColor(new Color(4, 5, 14));
            bg.fillRect(0, H, W, 220);
            bg.dispose();
            Graphics2D vg = (Graphics2D) g.create();
            vg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) sky));
            UI.vignette(vg, W, H);
            vg.dispose();
        }

        // Stars streaming past as the camera swings up
        drawTiltStreaks(g, tilt, speed);

        // The dawn and the Earth sink away below (the planet faster: it is nearer)
        if (tilt < 900) {
            Graphics2D v = (Graphics2D) g.create();
            v.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) (1 - sky)));
            v.translate(0, tilt * 0.45);
            drawIntroSky(v, f);
            v.dispose();
            Graphics2D hz = (Graphics2D) g.create();
            hz.translate(0, tilt);
            drawIntroHorizon(hz, f);
            hz.dispose();
        }

        // The lobby, drawn on its own layer: its title, then its panels one by one
        if (t >= GamePanel.LAUNCH_ASSEMBLE - 4) {
            paintLobbyLayer(g, t);
        }
        drawLaunchTitle(g, t, f);
        drawLaunchPanels(g, t);

        // The ship, flying
        drawLaunchShip(g, t, f);
    }

    /** Draws the whole lobby onto its own layer (the ship on its stand only once it has landed). */
    private void paintLobbyLayer(Graphics2D g, int t) {

        if (lobbyLayer == null) {
            lobbyLayer = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
        }
        Graphics2D lg = lobbyLayer.createGraphics();
        lg.setComposite(AlphaComposite.Clear);
        lg.fillRect(0, 0, W, H);
        lg.setComposite(AlphaComposite.SrcOver);
        lg.setRenderingHints(g.getRenderingHints());
        hideLobbyShip = t < GamePanel.LAUNCH_LAND;
        screens.lobby.drawMainMenu(lg);
        hideLobbyShip = false;
        lg.dispose();
    }

    /** Short streaks of starlight sliding down the screen while the camera tilts up ("speed" in pixels a frame). */
    private void drawTiltStreaks(Graphics2D g, double tilt, double speed) {

        if (speed < 0.6) {
            return;
        }
        java.util.Random r = new java.util.Random(77);
        g.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 0; i < 56; i++) {
            double x = r.nextDouble() * W;
            double depth = 0.2 + r.nextDouble() * 0.8;
            double y = (r.nextDouble() * (H + 200) + tilt * depth) % (H + 200) - 100;
            double len = speed * depth * depth * 3;
            int a = (int) Math.min(150, speed * depth * 13);
            g.setColor((i % 5 == 0) ? new Color(255, 220, 160, a) : new Color(225, 235, 255, a));
            g.drawLine((int) x, (int) y, (int) x, (int) (y - len));
        }
        g.setStroke(new BasicStroke(1f));
    }

    /**
     * The title glides from the middle of the title screen up to the top of the lobby,
     * shrinking to the lobby's size, and becomes the lobby's own title with a flare of light.
     */
    private void drawLaunchTitle(Graphics2D g, int t, int f) {

        if (titleLetters == null) {
            buildIntroTitle(g);
        }

        // How big the lobby's title is next to the title screen's
        g.setFont(UI.bold(48f));
        double lobbyWidth = UI.trackedWidth(g, Story.TITLE, 48f * 0.26f);
        double scale = lobbyWidth / titleShape.getBounds2D().getWidth();

        double move = ease(t / 78.0);
        double gone = clamp01((t - 70) / 16.0);
        if (gone < 1) {
            Graphics2D tg = (Graphics2D) g.create();
            tg.translate(W / 2.0, titleBaseline + (72 - titleBaseline) * move);
            tg.scale(1 + (scale - 1) * move, 1 + (scale - 1) * move);
            tg.translate(-W / 2.0, -titleBaseline);
            tg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) (1 - gone)));
            titleExtras = 1 - clamp01(t / 24.0);
            drawIntroTitle(tg, Math.max(f, 400));
            titleExtras = 1.0;
            tg.dispose();
        }

        // The lobby's own title takes over
        double shown = clamp01((t - 66) / 18.0);
        if (shown > 0 && lobbyLayer != null) {
            Graphics2D lg = (Graphics2D) g.create();
            lg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) shown));
            lg.clipRect(0, 0, W, LOBBY_TITLE_BOTTOM);
            lg.drawImage(lobbyLayer, 0, 0, null);
            lg.dispose();
        }

        // A flare of light as it settles
        double flare = (t - (GamePanel.LAUNCH_ARRIVE - 8)) / 34.0;
        if (flare > 0 && flare < 1) {
            double a = Math.sin(Math.PI * Math.min(1, flare * 2.5)) * (1 - flare);
            Cinematic.streak(g, W / 2.0, 56, 200 + 260 * flare, 2 + 3 * (1 - flare), new Color(255, 214, 140), a * 0.8);
            Cinematic.glow(g, W / 2.0, 56, 120 * (1 - flare * 0.5), new Color(255, 230, 180), a * 0.35);
        }
    }

    /** The lobby's panels, each appearing in turn like a hologram (see materialize). */
    private void drawLaunchPanels(Graphics2D g, int t) {

        if (lobbyLayer == null) {
            return;
        }
        int last = LAUNCH_PANELS.length - 1;
        if (t >= GamePanel.LAUNCH_ASSEMBLE + LAUNCH_PANEL_DELAY[last] + PANEL_TICKS) {
            // All there: the whole lobby at once, exactly as it will look
            Graphics2D lg = (Graphics2D) g.create();
            lg.clipRect(0, LOBBY_TITLE_BOTTOM, W, H - LOBBY_TITLE_BOTTOM);
            lg.drawImage(lobbyLayer, 0, 0, null);
            lg.dispose();
            return;
        }
        for (int i = 0; i < LAUNCH_PANELS.length; i++) {
            double u = (t - GamePanel.LAUNCH_ASSEMBLE - LAUNCH_PANEL_DELAY[i]) / (double) PANEL_TICKS;
            if (u > 0) {
                materialize(g, LAUNCH_PANELS[i], Math.min(1.0, u), t + i * 7);
            }
        }
    }

    /**
     * One panel of the lobby appearing like a hologram ("u" from 0 to 1): corner marks close
     * in on it, then a bright scan line prints it from the top down. Freshly printed, it
     * flickers and shows faint scan lines before it settles.
     */
    private void materialize(Graphics2D g, Rectangle panel, double u, int seed) {

        Rectangle r = new Rectangle(panel.x - 4, panel.y - 4, panel.width + 8, panel.height + 8);

        // The corner marks, closing in and then fading
        double close = ease(u / 0.35);
        double fade = 1 - clamp01((u - 0.65) / 0.35);
        int ma = (int) (230 * close * fade);
        if (ma > 0) {
            int out = (int) Math.round(18 * (1 - close));
            int arm = Math.max(8, Math.min(22, Math.min(r.width, r.height) / 5));
            g.setColor(UI.alpha(UI.CYAN, ma));
            int x0 = r.x - out;
            int y0 = r.y - out;
            int x1 = r.x + r.width + out - 2;
            int y1 = r.y + r.height + out - 2;
            g.fillRect(x0, y0, arm, 2);
            g.fillRect(x0, y0, 2, arm);
            g.fillRect(x1 - arm + 2, y0, arm, 2);
            g.fillRect(x1, y0, 2, arm);
            g.fillRect(x0, y1, arm, 2);
            g.fillRect(x0, y1 - arm + 2, 2, arm);
            g.fillRect(x1 - arm + 2, y1, arm, 2);
            g.fillRect(x1, y1 - arm + 2, 2, arm);
        }

        // Printed from the top down
        double scan = ease((u - 0.12) / 0.7);
        int sy = r.y + (int) Math.round(r.height * scan);
        if (sy > r.y) {
            Graphics2D cg = (Graphics2D) g.create();
            cg.clipRect(r.x, r.y, r.width, sy - r.y);
            float flicker = (scan < 1) ? 0.7f + 0.3f * (float) Math.abs(Math.sin(seed * 12.9898)) : 1f;
            cg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, flicker));
            cg.drawImage(lobbyLayer, 0, 0, null);

            // A hologram tint and scan lines over it, fading as it settles
            double fresh = 1 - clamp01((u - 0.55) / 0.45);
            if (fresh > 0) {
                cg.setComposite(AlphaComposite.SrcOver);
                cg.setColor(UI.alpha(UI.CYAN, (int) (34 * fresh)));
                cg.fillRect(r.x, r.y, r.width, sy - r.y);
                cg.setColor(new Color(0, 0, 0, (int) (60 * fresh)));
                for (int y = r.y + (seed % 3); y < sy; y += 3) {
                    cg.fillRect(r.x, y, r.width, 1);
                }
            }
            cg.dispose();
        }

        // The scan line itself
        if (scan > 0 && scan < 1) {
            g.setPaint(new GradientPaint(0, sy - 16, UI.alpha(UI.CYAN, 0), 0, sy, UI.alpha(UI.CYAN, 110)));
            g.fillRect(r.x, sy - 16, r.width, 16);
            g.setColor(new Color(215, 252, 255, 235));
            g.fillRect(r.x, sy - 1, r.width, 2);
            g.setColor(new Color(255, 255, 255, 255));
            g.fillRect(r.x - 2, sy - 2, 4, 4);
            g.fillRect(r.x + r.width - 2, sy - 2, 4, 4);
        }
    }

    /**
     * The ship during the launch: it climbs away from where it was on the title screen
     * (turning round first if it was flying the other way) and out of the top of the screen;
     * later it dives back in from the top left, levels out and settles on its stand, where
     * a ring of light pulses out as it lands.
     */
    private void drawLaunchShip(Graphics2D g, int t, int f) {

        int land = GamePanel.LAUNCH_LAND;
        if (t >= land) {
            // Landed: the lobby's own ship is on the stand now; a ring of light pulses out
            double pulse = clamp01((t - land) / 22.0);
            if (pulse < 1) {
                int rw = (int) (164 + 130 * pulse);
                int rh = (int) (28 + 26 * pulse);
                g.setStroke(new BasicStroke(2.5f));
                g.setColor(UI.alpha(UI.CYAN, (int) (230 * (1 - pulse))));
                UI.pixelOval(g, 164 - rw / 2, 334 - rh / 2, rw, rh, false);
                g.setStroke(new BasicStroke(1f));
                Cinematic.glow(g, 164, 300, 90, UI.CYAN, 0.35 * (1 - pulse));
            }
            return;
        }

        double[] pose = launchShipPose(t, f);
        if (pose == null) {
            return;
        }

        // Its trail
        int phaseStart = (t < GamePanel.LAUNCH_RETURN) ? 0 : GamePanel.LAUNCH_RETURN;
        int samples = Math.min(18, (t - phaseStart) / 2);
        if (samples >= 2) {
            double[][] points = new double[samples + 1][];
            for (int i = 0; i <= samples; i++) {
                double[] p = launchShipPose(t - i * 2, f);
                double back = 30 * p[2];
                points[i] = new double[]{p[0] - Math.cos(p[3]) * back * Math.signum(p[4]), p[1] - Math.sin(p[3]) * back * Math.signum(p[4])};
            }
            double fadeIn = (t < GamePanel.LAUNCH_RETURN) ? 1 : clamp01((land - t) / 20.0) * 0.8 + 0.2;
            IntroShip.ribbon(g, points, pose[2] * 0.8, fadeIn, Color.getHSBColor(game.previewPlayer.getShotHue(), 0.45f, 1f));
        }

        // The stand reaches up to catch it
        if (t > land - 22) {
            double beam = clamp01((t - (land - 22)) / 22.0);
            g.setPaint(new GradientPaint(164, 334, UI.alpha(UI.CYAN, (int) (120 * beam)), 164, 220, UI.alpha(UI.CYAN, 0)));
            g.fillPolygon(new int[]{164 - 84, 164 + 84, 164 + 52, 164 - 52}, new int[]{334, 334, 220, 220}, 4);
        }

        game.previewPlayer.setLoadout(game.hangar);
        if (t > land - 6 && Math.abs(pose[3]) < 0.03) {
            drawShipAt(g, pose[0], pose[1], pose[2], pose[2]);         // crisp, just as it will sit on the stand
        } else {
            Cinematic.turnedShip(g, game.previewPlayer, pose[0], pose[1], pose[2], pose[3], pose[4]);
        }
    }

    /**
     * Where the ship is during the launch: {x, y, scale, angle, flip} (flip is 1 flying right,
     * -1 flying left, and in between while it turns round), or null while it is out of sight.
     */
    private double[] launchShipPose(int t, int f) {

        int climbEnd = 60;
        int back = GamePanel.LAUNCH_RETURN;
        int land = GamePanel.LAUNCH_LAND;

        double[][] c;
        double u;
        double scale;
        double flip = 1;
        if (t < climbEnd) {
            // Climbing away: speeding up, out of the top of the screen
            double[] start = introShipCenter(game.launchFrame - game.openingStart);
            double x0 = start[0];
            double y0 = start[1];
            double topX = Math.max(260, Math.min(620, x0 + 140));
            c = new double[][]{{x0, y0}, {x0 + 90, y0 - 6}, {topX, y0 - 170}, {topX - 10, -150}};
            u = Math.pow(t / (double) climbEnd, 1.7);
            scale = start[2] * (1 + 0.3 * u);
            if (start[3] < 0) {
                flip = -1 + 2 * ease(t / 12.0);
                flip = (Math.abs(flip) < 0.06) ? Math.copySign(0.06, flip) : flip;
            }
        } else if (t >= back && t < land) {
            // Diving back in from the top left, levelling out over the stand and settling on it
            double p = (t - back) / (double) (land - back);
            double standY = 268 + Math.round(Math.sin(f * 0.045) * 5);
            c = new double[][]{{-90, 30}, {70, 70}, {60, standY}, {164, standY}};
            u = 1 - Math.pow(1 - p, 2.2);
            scale = 2.0 + 0.7 * (1 - u);
        } else {
            return null;
        }

        double m = 1 - u;
        double x = m * m * m * c[0][0] + 3 * m * m * u * c[1][0] + 3 * m * u * u * c[2][0] + u * u * u * c[3][0];
        double y = m * m * m * c[0][1] + 3 * m * m * u * c[1][1] + 3 * m * u * u * c[2][1] + u * u * u * c[3][1];
        double dx = 3 * (m * m * (c[1][0] - c[0][0]) + 2 * m * u * (c[2][0] - c[1][0]) + u * u * (c[3][0] - c[2][0]));
        double dy = 3 * (m * m * (c[1][1] - c[0][1]) + 2 * m * u * (c[2][1] - c[1][1]) + u * u * (c[3][1] - c[2][1]));
        double angle = (Math.abs(dx) + Math.abs(dy) < 1e-6) ? 0 : Math.atan2(dy, dx);
        if (u >= 0.999) {
            angle = 0;
        }
        return new double[]{x, y, scale, angle, flip};
    }

    /** Where the ship was on the title screen at this frame: its middle, its size, and which way it faced. */
    private double[] introShipCenter(int frame) {

        IntroShip.Pose p = IntroShip.pose(frame);
        if (!p.onScreen() || p.x < -20 || p.x > W + 20) {
            return new double[]{-40, 372, 1.0, 1};          // off screen: it comes in from the left
        }
        return new double[]{p.x, p.y, p.scale, p.facing};
    }

    /** Your ship, centred on (cx, cy), scaled (wider than tall when it streaks away). */
    private void drawShipAt(Graphics2D g, double cx, double cy, double scaleX, double scaleY) {

        game.previewPlayer.setLoadout(game.hangar);
        Graphics2D sg = (Graphics2D) g.create();
        sg.translate(cx, cy);
        sg.scale(scaleX, scaleY);
        game.previewPlayer.placeAt(-30, -20);
        game.previewPlayer.draw(sg);
        sg.dispose();
    }

    /** Soft coloured nebulae that breathe slowly, and stars falling across the sky. */
    private void drawIntroSky(Graphics2D g, int t) {

        double breathe = 0.5 + 0.5 * Math.sin(t * 0.012);
        introGlow(g, 210 + (int) (20 * Math.sin(t * 0.004)), 170, 300, new Color(120, 70, 200), (int) (34 + 16 * breathe));
        introGlow(g, 610, 150 + (int) (14 * Math.cos(t * 0.005)), 280, new Color(40, 150, 200), (int) (26 + 14 * (1 - breathe)));
        introGlow(g, 400, 250, 360, new Color(200, 150, 70), 18);

        // Falling stars: three lanes, each streaking across now and then
        for (int lane = 0; lane < 3; lane++) {

            int cycle = 170 + lane * 37;
            int k = (t + lane * 61) / cycle;
            double phase = ((t + lane * 61) % cycle) / 46.0;     // the streak lasts 46 frames

            if (phase > 1.0) {
                continue;
            }

            long seed = k * 7919L + lane * 104729L;
            double x0 = 260 + Math.floorMod(seed * 31, 560);
            double y0 = -10 + Math.floorMod(seed * 17, 170);
            double dx = -1.0;
            double dy = 0.52;
            double travel = phase * 420;
            double hx = x0 + dx * travel;
            double hy = y0 + dy * travel;
            double tail = 120 * Math.min(1.0, phase * 3);
            int fade = (int) (230 * Math.sin(Math.PI * phase));

            g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setPaint(new GradientPaint((float) hx, (float) hy, new Color(255, 245, 215, fade),
                                         (float) (hx - dx * tail), (float) (hy - dy * tail), new Color(255, 210, 140, 0)));
            g.drawLine((int) hx, (int) hy, (int) (hx - dx * tail), (int) (hy - dy * tail));
            g.setColor(new Color(255, 250, 230, fade));
            UI.pixelOval(g, (int) hx - 2, (int) hy - 2, 5, 5, true);
            g.setColor(new Color(255, 230, 170, fade / 4));
            UI.pixelOval(g, (int) hx - 6, (int) hy - 6, 13, 13, true);
        }
        g.setStroke(new BasicStroke(1f));
    }

    /** A soft round glow of colour. */
    private static void introGlow(Graphics2D g, int cx, int cy, int r, Color c, int alpha) {
        g.setPaint(new RadialGradientPaint(new Point2D.Float(cx, cy), r, new float[]{0f, 1f},
            new Color[]{UI.alpha(c, Math.max(0, Math.min(255, alpha))), UI.alpha(c, 0)}));
        UI.pixelOval(g, cx - r, cy - r, r * 2, r * 2, true);
    }

    /** The edge of the Earth across the bottom, at night, with the sun rising behind it. */
    private void drawIntroHorizon(Graphics2D g, int t) {

        int cx = W / 2;
        int r = 860;
        int cy = 404 + r;                                       // the top of the planet sits at y = 404
        double pulse = 0.85 + 0.15 * Math.sin(t * 0.03);

        // The sunrise behind the planet's edge
        introGlow(g, cx, 404, 330, new Color(255, 170, 70), (int) (120 * pulse));
        introGlow(g, cx, 404, 120, new Color(255, 225, 160), (int) (170 * pulse));

        // The atmosphere: a thin blue haze just outside the planet
        g.setPaint(new RadialGradientPaint(new Point2D.Float(cx, cy), r + 46,
            new float[]{0f, (float) r / (r + 46) - 0.004f, (float) r / (r + 46) + 0.012f, 1f},
            new Color[]{new Color(0, 0, 0, 0), new Color(0, 0, 0, 0), new Color(110, 190, 255, 95), new Color(110, 190, 255, 0)}));
        UI.pixelOval(g, cx - r - 46, cy - r - 46, (r + 46) * 2, (r + 46) * 2, true);

        // The night side of the planet
        g.setPaint(new GradientPaint(0, 404, new Color(16, 26, 54), 0, 600, new Color(4, 6, 16)));
        UI.pixelOval(g, cx - r, cy - r, r * 2, r * 2, true);

        // City lights scattered on the night side
        for (int i = 0; i < 70; i++) {
            long s = i * 2654435761L;
            double ax = -0.55 + Math.floorMod(s, 1000) / 1000.0 * 1.1;     // angle across the top of the planet
            double depth = 14 + Math.floorMod(s >> 7, 160);
            int lx = (int) (cx + Math.sin(ax) * (r - depth));
            int ly = (int) (cy - Math.cos(ax) * (r - depth));
            if (ly < 600) {
                int twinkle = (int) (90 + 60 * Math.sin(t * 0.05 + i));
                g.setColor(new Color(255, 205, 130, twinkle));
                g.fillRect(lx, ly, 2, 2);
            }
        }

        // The sunlit rim: gold in the middle, blue towards the sides
        g.setStroke(new BasicStroke(2.6f));
        g.setPaint(new java.awt.LinearGradientPaint(cx - 420, 0, cx + 420, 0,
            new float[]{0f, 0.3f, 0.5f, 0.7f, 1f},
            new Color[]{new Color(110, 190, 255, 0), new Color(130, 200, 255, 170), new Color(255, 236, 190, 255),
                        new Color(130, 200, 255, 170), new Color(110, 190, 255, 0)}));
        UI.pixelOval(g, cx - r, cy - r, r * 2, r * 2, false);
        g.setStroke(new BasicStroke(1f));

        // The sun's first light: a bright point on the edge, and a long thin flare across the screen
        g.setPaint(new java.awt.LinearGradientPaint(0, 0, W, 0, new float[]{0f, 0.5f, 1f},
            new Color[]{new Color(255, 230, 180, 0), new Color(255, 245, 220, (int) (200 * pulse)), new Color(255, 230, 180, 0)}));
        UI.pixelOval(g, 0, 401, W, 6, true);
        g.setPaint(new GradientPaint(cx, 404, new Color(255, 245, 220, (int) (170 * pulse)), cx, 404 - 46, new Color(255, 245, 220, 0)));
        g.fillPolygon(new int[]{cx - 2, cx + 2, cx}, new int[]{404, 404, 404 - 46}, 3);
        introGlow(g, cx, 404, 16, new Color(255, 255, 245), (int) (230 * pulse));
    }

    /** Your own ship in orbit round the Earth at dawn (see IntroShip). */
    private void drawIntroShip(Graphics2D g, int t) {

        if (introShip == null) {
            introShip = new IntroShip();
        }
        introShip.draw(g, t, game.hangar);
    }

    /**
     * The title: each letter falls gently into place in gold, one after another, with a
     * flash as it lands. Then a light sweeps across the letters every few seconds, and the
     * subtitle and a fine gold ornament appear beneath.
     */
    private void drawIntroTitle(Graphics2D g, int t) {

        if (titleLetters == null) {
            buildIntroTitle(g);
        }

        int top = titleBaseline - 64;

        for (int i = 0; i < titleLetters.length; i++) {

            double appear = clamp01((t - 40 - i * 9) / 26.0);
            if (appear <= 0) {
                continue;
            }

            double eased = ease(appear);
            Graphics2D lg = (Graphics2D) g.create();
            lg.translate(0, -(1 - eased) * 26);
            lg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) eased * baseAlpha(g)));
            java.awt.Shape letter = titleLetters[i];

            // A golden glow around the letter
            lg.setStroke(new BasicStroke(12f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            lg.setColor(new Color(255, 190, 80, 22));
            lg.draw(letter);
            lg.setStroke(new BasicStroke(6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            lg.setColor(new Color(255, 200, 100, 46));
            lg.draw(letter);

            // The letter: cream at the top, warm gold, then deep amber at the bottom
            lg.setPaint(new java.awt.LinearGradientPaint(0, top, 0, titleBaseline + 4,
                new float[]{0f, 0.5f, 1f},
                new Color[]{new Color(255, 250, 230), new Color(250, 208, 110), new Color(200, 130, 40)}));
            lg.fill(letter);
            lg.setStroke(new BasicStroke(1.2f));
            lg.setColor(new Color(255, 240, 200, 210));
            lg.draw(letter);

            // A flash as it lands
            double since = (t - 40 - i * 9 - 26) / 14.0;
            if (since >= 0 && since < 1) {
                lg.setColor(new Color(255, 255, 255, (int) (200 * (1 - since))));
                lg.fill(letter);
            }
            lg.dispose();
        }

        // A light sweeping across the letters every few seconds
        if (t > 150) {
            double phase = ((t - 150) % 260) / 110.0;
            if (phase < 1.0) {
                int bx = (int) (-140 + phase * (W + 280));
                Graphics2D sg = (Graphics2D) g.create();
                sg.clip(titleShape);
                sg.setPaint(new GradientPaint(bx - 60, 0, new Color(255, 255, 255, 0), bx, 0, new Color(255, 255, 255, 190), true));
                sg.fillPolygon(new int[]{bx - 70, bx + 10, bx + 70, bx - 10}, new int[]{titleBaseline + 10, titleBaseline + 10, top - 10, top - 10}, 4);
                sg.dispose();
            }
        }

        // The subtitle, with gold lines reaching out on either side
        double sub = clamp01((t - 125) / 40.0) * titleExtras;
        if (sub > 0) {
            int sy = titleBaseline + 48;
            g.setFont(UI.bold(15f));
            g.setColor(new Color(228, 234, 255, (int) (240 * sub)));
            UI.tracked(g, Story.SUBTITLE, W / 2, sy, 9f);
            int half = UI.trackedWidth(g, Story.SUBTITLE, 9f) / 2;
            int reach = (int) (80 * ease(sub));
            g.setPaint(new GradientPaint(W / 2 - half - 18, 0, new Color(240, 200, 110, 220), W / 2 - half - 18 - reach, 0, new Color(240, 200, 110, 0)));
            g.fillRect(W / 2 - half - 18 - reach, sy - 5, reach, 1);
            g.setPaint(new GradientPaint(W / 2 + half + 18, 0, new Color(240, 200, 110, 220), W / 2 + half + 18 + reach, 0, new Color(240, 200, 110, 0)));
            g.fillRect(W / 2 + half + 18, sy - 5, reach, 1);
        }

        // A fine ornament: a diamond between two hairlines, with a dot at each end
        double orn = clamp01((t - 150) / 40.0) * titleExtras;
        if (orn > 0) {
            int oy = titleBaseline + 74;
            int a = (int) (220 * orn);
            int len = (int) (110 * ease(orn));
            g.setPaint(new GradientPaint(W / 2 - 12, 0, new Color(240, 200, 110, a), W / 2 - 12 - len, 0, new Color(240, 200, 110, 0)));
            g.fillRect(W / 2 - 12 - len, oy, len, 1);
            g.setPaint(new GradientPaint(W / 2 + 12, 0, new Color(240, 200, 110, a), W / 2 + 12 + len, 0, new Color(240, 200, 110, 0)));
            g.fillRect(W / 2 + 12, oy, len, 1);
            introDiamond(g, W / 2, oy, 5, new Color(250, 214, 130, a));
            introDiamond(g, W / 2, oy, 2, new Color(255, 250, 230, a));
        }
    }

    /** How see-through a Graphics already draws (its alpha), so drawing on top of it can keep that. */
    private static float baseAlpha(Graphics2D g) {
        java.awt.Composite c = g.getComposite();
        return (c instanceof AlphaComposite) ? ((AlphaComposite) c).getAlpha() : 1f;
    }

    /** Lays out the title's letters once: big, gold, letter-spaced and centred. */
    private void buildIntroTitle(Graphics2D g) {

        java.awt.Font font = UI.bold(84f);
        java.awt.font.FontRenderContext frc = g.getFontRenderContext();
        String title = Story.TITLE;
        float tracking = 84f * 0.2f;

        java.awt.font.GlyphVector[] glyphs = new java.awt.font.GlyphVector[title.length()];
        double total = 0;
        for (int i = 0; i < title.length(); i++) {
            glyphs[i] = font.createGlyphVector(frc, String.valueOf(title.charAt(i)));
            total += glyphs[i].getGlyphMetrics(0).getAdvance();
        }
        total += tracking * (title.length() - 1);

        titleBaseline = 236;
        titleLetters = new java.awt.Shape[title.length()];
        titleShape = new java.awt.geom.Area();
        double x = W / 2.0 - total / 2.0;

        for (int i = 0; i < title.length(); i++) {
            titleLetters[i] = glyphs[i].getOutline((float) x, titleBaseline);
            titleShape.add(new java.awt.geom.Area(titleLetters[i]));
            x += glyphs[i].getGlyphMetrics(0).getAdvance() + tracking;
        }
    }
}
