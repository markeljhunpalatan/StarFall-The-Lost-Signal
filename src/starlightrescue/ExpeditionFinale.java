package starlightrescue;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * The end of an Expedition, once he has found her: they leave her planet together and
 * find the way home. About eleven seconds, in two parts, then the flight through the
 * wormhole (see WormholeWarp) and home.
 *
 *   ON THE PLANET  his ship comes down beside her wreck; the two of them walk to it and
 *                  climb aboard, and it lifts off in a storm of dust
 *   IN ORBIT       the ship climbs away from her world; the radar finds a wormhole and
 *                  locks on, it tears open and the camera pushes in, and the ship is
 *                  pulled into it in a burst of light
 *
 * The game (GamePanel) runs it: update moves the people and the ship on the planet,
 * draw paints whichever part is playing. It can be skipped with ENTER, SPACE, ESC or a
 * click.
 */
final class ExpeditionFinale {

    static final int DESCEND_END = 110;     // the ship has landed
    static final int BOARD_END = 200;       // they are aboard
    static final int PLANET_END = 330;      // it has flown off the top of the screen
    static final int DETECT = 420;          // the radar finds the wormhole
    static final int ENTER = 520;           // the ship reaches the wormhole
    static final int TOTAL = 600;

    private static final int W = GamePanel.SCREEN_WIDTH;
    private static final int H = GamePanel.SCREEN_HEIGHT;
    private static final int SHIP_X = 360;              // where the ship lands, on screen
    private static final int WALK = 72;                 // how long the walk to the ship takes
    private static final double SHIP_SCALE = 2.2;

    private ExpeditionFinale() { }

    /** Which part a tick is in. */
    static String part(int tick) {
        if (tick < DESCEND_END) {
            return "DESCEND";
        } else if (tick < BOARD_END) {
            return "BOARD";
        } else if (tick < PLANET_END) {
            return "LIFT OFF";
        } else if (tick < DETECT) {
            return "ORBIT";
        } else if (tick < ENTER) {
            return "WORMHOLE";
        }
        return "ENTER";
    }

    /** Where the ship is on screen during the planet part (its centre). */
    private static double shipY(int tick) {
        double ground = Terrain.ARENA_FLOOR - 34;
        if (tick < DESCEND_END) {
            double t = tick / (double) DESCEND_END;
            double ease = 1 - Math.pow(1 - t, 3);
            return -80 + (ground + 80) * ease;
        } else if (tick < BOARD_END) {
            return ground + Math.sin(tick * 0.12) * 1.5;
        }
        double t = (tick - BOARD_END) / (double) (PLANET_END - BOARD_END);
        return ground - Math.pow(t, 2.2) * 620;
    }

    private static double shipX(int tick) {
        if (tick < BOARD_END) {
            return SHIP_X;
        }
        double t = (tick - BOARD_END) / (double) (PLANET_END - BOARD_END);
        return SHIP_X + Math.pow(t, 2.6) * 260;
    }

    /** One tick of the planet part: dust from the jets, and the two of them walking to the ship. */
    static void update(int tick, PlanetLevel lv) {

        lv.idle();
        double sx = lv.camX + shipX(tick);
        double sy = shipY(tick);
        double ground = Terrain.ARENA_FLOOR;

        // The jets kick up dust near the ground
        if (tick < PLANET_END && ground - sy < 140 && tick % 2 == 0) {
            lv.dust(sx + (tick % 4 == 0 ? -30 : 30), ground, 3);
        }
        if (tick == DESCEND_END) {
            lv.shake(10);
            lv.dust(sx, ground, 20);
        }
        if (tick == BOARD_END + 4) {
            lv.shake(16);
            lv.dust(sx, ground, 30);
        }

        // On the ground they walk to the ship together, and climb aboard
        Explorer e = lv.explorer;
        e.holstered = true;
        if (tick >= DESCEND_END && tick < BOARD_END && !e.hidden) {
            e.controllable = true;
            e.aiming = false;
            e.fire = false;
            e.right = false;
            e.left = e.centerX() > sx + 8;
            e.update(lv);
            if (e.centerX() <= sx + 10) {
                e.hidden = true;            // aboard
                lv.puff(sx, ground - 30, new Color(255, 220, 140), 10);
            }
        } else if (tick < DESCEND_END) {
            e.controllable = false;
            e.update(lv);
        }
        if (tick >= BOARD_END) {
            e.hidden = true;
        }
    }

    /** Where she is (her left edge, in world pixels) at a tick. */
    private static double herX(int tick, PlanetLevel lv) {
        double start = lv.podX() - 40;
        double ship = lv.camX + SHIP_X - 14;
        if (tick < DESCEND_END) {
            return start;
        }
        double t = Math.min(1, (tick - DESCEND_END) / (double) WALK);
        return start + (ship - start) * t;
    }

    static void draw(Graphics2D g0, int tick, PlanetLevel lv, Player ship, SpaceBackground space) {

        Graphics2D g = (Graphics2D) g0.create();

        if (tick < PLANET_END) {
            drawPlanet(g, tick, lv, ship);
        } else {
            drawOrbit(g, tick, lv.planet, ship, space);
        }

        // Black bars top and bottom, like a film
        g.setColor(Color.BLACK);
        g.fillRect(0, 0, W, Cinematic.BAR);
        g.fillRect(0, H - Cinematic.BAR, W, Cinematic.BAR);
        g.setFont(UI.plain(11f));
        g.setColor(new Color(150, 160, 190, 160));
        UI.right(g, "ENTER to skip", W - 16, H - 18);

        g.dispose();
    }

    // ---------------------------------------------------------------
    // ON THE PLANET
    // ---------------------------------------------------------------

    private static void drawPlanet(Graphics2D g, int tick, PlanetLevel lv, Player ship) {

        lv.draw(g);         // the arena, her wreck and the pilot (the level is in cinematic mode)

        // She walks beside him to the ship
        if (tick <= DESCEND_END + WALK) {
            lv.drawHer(g, (int) Math.round(herX(tick, lv)) - lv.camX, tick >= DESCEND_END, tick);
        }

        // The ship, its jets firing
        double x = shipX(tick);
        double y = shipY(tick);
        drawJets(g, x, y, tick, tick < DESCEND_END ? 1.0 : (tick < BOARD_END ? 0.35 : 1.4));
        drawShip(g, ship, x, y, SHIP_SCALE);

        if (tick >= BOARD_END && tick < BOARD_END + 10) {
            g.setColor(new Color(255, 240, 200, 120 - (tick - BOARD_END) * 12));
            g.fillRect(0, 0, W, H);
        }

        caption(g, "\"There's our ride.\"", tick, 30, DESCEND_END + 10);
        caption(g, "\"Hold on tight. We're going home.\"", tick, BOARD_END + 10, PLANET_END - 10);
    }

    /** Fire from the ship's jets, downwards (strength 0 - 1.4). */
    private static void drawJets(Graphics2D g, double x, double y, int tick, double strength) {
        for (int side = -1; side <= 1; side += 2) {
            int jx = (int) Math.round(x + side * 34);
            int jy = (int) Math.round(y + 26);
            int len = (int) Math.round((10 + (tick % 3) * 4) * strength);
            g.setColor(new Color(255, 160, 60, 170));
            g.fillRect(jx - 6, jy, 12, len);
            g.setColor(new Color(255, 240, 180, 220));
            g.fillRect(jx - 3, jy, 6, len * 2 / 3);
        }
    }

    // ---------------------------------------------------------------
    // IN ORBIT
    // ---------------------------------------------------------------

    private static void drawOrbit(Graphics2D g, int tick, Planet planet, Player ship, SpaceBackground space) {

        int local = tick - PLANET_END;
        int hx = 610;
        int hy = 230;
        double open = (tick >= DETECT) ? Math.min(1.0, (tick - DETECT) / 70.0) : 0;
        int radius = (int) Math.round(10 + 150 * (1 - Math.pow(1 - open, 3)));
        if (tick >= ENTER) {
            radius += (tick - ENTER) * 3;
        }

        // Once the radar finds the wormhole, the camera pushes in on it, shaking as its pull takes the ship
        double push = (tick >= DETECT) ? ease((tick - DETECT) / (double) (ENTER + 30 - DETECT)) : 0;
        double pull = Math.max(0, Math.min(1.0, (tick - (ENTER - 40)) / 70.0));
        double shake = pull * pull * 7;
        Graphics2D c = Cinematic.camera(g, 1 + 0.22 * push, hx, hy, push * 0.04,
                                        Cinematic.shakeX(tick, shake), Cinematic.shakeY(tick, shake));
        c.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        space.draw(c, 0.0);

        // Her world below, falling away
        double fall = Math.min(1.0, local / 200.0);
        int r = (int) Math.round(330 - 90 * fall) / 4 * 4;
        planet.drawPortrait(c, 300, (int) Math.round(720 + 160 * fall), r, tick);

        // The wormhole tearing open, light pouring out of it
        if (tick >= DETECT) {
            Cinematic.rays(c, hx, hy, radius * 3.2, 14, tick * 0.004, new Color(150, 120, 255), 0.1 + 0.3 * open);
            space.drawWormhole(c, hx, hy, radius);
            Cinematic.speedLines(c, hx, hy, tick, 22, 0.02, Color.WHITE, pull * 0.5);
        }

        // The ship: up from the planet, then into the wormhole - stretched and split into red
        // and blue as it crosses the edge, and gone
        double x;
        double y;
        double s;
        double edge = 0;
        if (tick < DETECT) {
            double t = local / (double) (DETECT - PLANET_END);
            x = 200 + t * 160;
            y = 520 - t * 220;
            s = 1.5 - 0.2 * t;
        } else {
            double t = Math.min(1.0, (tick - DETECT) / (double) (ENTER - DETECT + 30));
            x = 360 + (hx - 360) * ease(t);
            y = 300 + (hy - 300) * ease(t);
            s = 1.3 * (1 - 0.85 * Math.pow(t, 1.6));
            edge = Math.max(0, (t - 0.7) / 0.3);
        }
        y += Math.sin(tick * 0.08) * 3 * (1 - edge);
        double stretch = edge * edge * 1.3;
        double fade = 1 - Math.max(0, (edge - 0.66) / 0.34);
        Cinematic.engineTrail(c, x - 26 * s * (1 + stretch * 2.4), y, s, (tick < DETECT) ? 50 : 70 + 90 * edge,
                              tick, new Color(120, 220, 255), fade);
        Cinematic.ship(c, ship, x, y, s, stretch, edge * 7 + shake * 0.3, fade);

        // The radar's lock closing round the wormhole
        if (tick >= DETECT && tick < ENTER + 15) {
            double close = ease((tick - DETECT) / 50.0);
            double size = radius * 0.8 + 18 + (1 - close) * 240;
            double a = Math.min(1.0, (tick - DETECT) / 10.0) * ((tick < ENTER) ? 1 : 1 - (tick - ENTER) / 15.0);
            boolean locked = close >= 1;
            boolean blink = !locked || (tick / 8) % 2 == 0;
            Cinematic.lockOn(c, hx, hy, size, new Color(80, 255, 170), a * (blink ? 1 : 0.5),
                             locked ? "WORMHOLE - LOCKED" : "TRACKING...");
        }

        c.dispose();

        // The lens: the wormhole's flare and dark corners
        if (tick >= DETECT) {
            Cinematic.flare(g, hx, hy, 0.2 + 0.5 * open + 0.3 * pull, new Color(140, 170, 255));
        }
        Cinematic.vignette(g, (float) (0.5 + 0.35 * pull));

        // "WORMHOLE DETECTED", radar-style
        if (tick >= DETECT && tick < ENTER) {
            boolean on = (tick - DETECT) % 30 < 20;
            if (on) {
                g.setFont(UI.bold(22f));
                UI.title(g, "WORMHOLE DETECTED", W / 2, 96, 3f, Color.WHITE, new Color(80, 255, 170), 3);
            }
        }

        caption(g, "She's safe. Now to find a way back...", local, 10, DETECT - PLANET_END - 6);
        caption(g, "\"There - a wormhole! That's our way home.\"", tick - DETECT, 20, ENTER - DETECT + 10);

        // Crossing the edge: a burst of light and a shockwave, then into the white
        if (tick >= ENTER + 30) {
            double sp = Math.min(1.0, (tick - ENTER - 30) / 40.0);
            Cinematic.shockwave(g, hx, hy, radius * 0.5 + sp * 700, 0.85, new Color(170, 140, 255), 1 - sp);
            Cinematic.flash(g, Color.WHITE, (1 - sp) * 0.8);
        }
        if (tick >= ENTER + 40) {
            float white = (float) Math.min(1.0, (tick - ENTER - 40) / 40.0);
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, white));
            g.setColor(Color.WHITE);
            g.fillRect(0, 0, W, H);
            g.setComposite(AlphaComposite.SrcOver);
        }
    }

    static double ease(double t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    // ---------------------------------------------------------------
    // HELPERS
    // ---------------------------------------------------------------

    /** The ship at (x, y) facing right, at a scale. */
    private static void drawShip(Graphics2D g, Player ship, double x, double y, double scale) {
        Graphics2D sg = (Graphics2D) g.create();
        sg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        sg.translate(x, y);
        sg.scale(scale, scale);
        ship.placeAt(-30, -20);
        ship.draw(sg);
        sg.dispose();
    }

    /** A line of speech in the bottom bar, fading in and out between two ticks. */
    static void caption(Graphics2D g, String text, int tick, int from, int to) {
        if (tick < from || tick > to) {
            return;
        }
        float a = (float) Math.min(1.0, Math.min(tick - from, to - tick) / 15.0);
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0f, a)));
        g.setFont(UI.bold(15f));
        g.setColor(UI.GOLD);
        UI.center(g, text, W / 2, H - 70);
        g.setComposite(AlphaComposite.SrcOver);
    }
}
