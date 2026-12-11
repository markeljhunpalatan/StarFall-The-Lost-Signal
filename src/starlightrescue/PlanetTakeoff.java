package starlightrescue;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

/**
 * Leaving a planet where she wasn't (Expedition mode): after TAKE OFF, the pilot's ship
 * comes for him and he flies on to the next sector. About six seconds, in two parts,
 * then the radar. (Her planet has its own, longer ending: see ExpeditionFinale.)
 *
 *   ON THE PLANET  his ship comes down out of the sky and lands beside him in a cloud of
 *                  dust; he walks to it and climbs aboard; the engines light with a flash,
 *                  it rises on its jets, tips its nose up and climbs away into the sky
 *   IN ORBIT       the planet falls away below as the ship climbs; then it punches its
 *                  engines and streaks off towards the next sector, and the screen fades
 *
 * The game (GamePanel) runs it: update moves the pilot and makes the dust, draw paints
 * whichever part is playing. It can be skipped with ENTER, SPACE, ESC or a click.
 */
final class PlanetTakeoff {

    static final int DESCEND_END = 80;      // the ship has landed
    static final int BOARD_END = 150;       // he is aboard, and the engines light
    static final int PLANET_END = 250;      // it has climbed out of sight
    static final int PUNCH = 322;           // in orbit, it punches its engines
    static final int TOTAL = 372;

    private static final int W = GamePanel.SCREEN_WIDTH;
    private static final int H = GamePanel.SCREEN_HEIGHT;
    private static final double SHIP_SCALE = 2.2;
    private static final double GROUND = Terrain.ARENA_FLOOR - 34;     // the ship's centre once it has landed
    private static final Color JET = new Color(120, 220, 255);
    static final int PLANET_SIZE = 320;     // the radius the world it left is painted at, in orbit

    private PlanetTakeoff() { }

    /** Which part a tick is in. */
    static String part(int tick) {
        if (tick < DESCEND_END) {
            return "DESCEND";
        } else if (tick < BOARD_END) {
            return "BOARD";
        } else if (tick < PLANET_END) {
            return "LIFT OFF";
        } else if (tick < PUNCH) {
            return "ORBIT";
        }
        return "AWAY";
    }

    /** Paints the world it leaves at its orbit size now, so the switch to orbit doesn't stutter. */
    static void prepare(Planet planet) {
        java.awt.image.BufferedImage scratch = new java.awt.image.BufferedImage(1, 1, java.awt.image.BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = scratch.createGraphics();
        planet.drawPortrait(g, 0, 0, PLANET_SIZE, 0);
        g.dispose();
    }

    /** Where the ship lands, on screen: beside the pilot, on whichever side has more room. */
    static double landingX(PlanetLevel lv) {
        double pilot = lv.explorer.centerX() - lv.camX;
        double x = (pilot < W / 2.0) ? pilot + 170 : pilot - 170;
        return Math.max(130, Math.min(W - 130, x));
    }

    // ---------- The ship's flight on the planet ----------

    /** Its centre on screen, and how far its nose is tipped up (radians, negative = up): {x, y, angle}. */
    private static double[] pose(int tick, double landX) {

        if (tick < DESCEND_END) {
            // Down out of the sky, braking as it nears the ground
            double t = tick / (double) DESCEND_END;
            double ease = 1 - Math.pow(1 - t, 3);
            return new double[]{landX - 60 * (1 - ease), -90 + (GROUND + 90) * ease, 0.18 * (1 - ease)};
        }
        if (tick < BOARD_END) {
            return new double[]{landX, GROUND + Math.sin(tick * 0.12) * 1.2, 0};
        }

        int u = tick - BOARD_END;
        if (u < 34) {
            // Up on its jets, rocking a little
            double rise = ExpeditionFinale.ease(Math.max(0, u - 6) / 28.0);
            return new double[]{landX + Math.sin(u * 0.35) * 1.5, GROUND - 78 * rise, Math.sin(u * 0.4) * 0.03};
        }
        // Nose up, and away into the sky
        double p = (u - 34) / (double) (PLANET_END - BOARD_END - 34);
        double angle = -0.62 * ExpeditionFinale.ease(Math.min(1, (u - 34) / 22.0));
        return new double[]{landX + 420 * Math.pow(p, 2.3), GROUND - 78 - 660 * Math.pow(p, 2.0), angle};
    }

    /** How strongly its jets fire (0 - 1.6). */
    private static double jets(int tick) {
        if (tick < DESCEND_END) {
            return 1.0;
        } else if (tick < BOARD_END) {
            return 0.3;
        }
        return 1.6;
    }

    /** One tick of the planet part: dust from the jets, and the pilot walking to the ship. */
    static void update(int tick, PlanetLevel lv, double landX) {

        lv.idle();
        double[] p = pose(tick, landX);
        double sx = lv.camX + p[0];
        double ground = Terrain.ARENA_FLOOR;

        // The jets kick up dust near the ground: a storm of it as it lifts off
        if (tick < PLANET_END && ground - p[1] < 160 && tick % 2 == 0) {
            int amount = (tick >= BOARD_END) ? 5 : 3;
            lv.dust(sx + (tick % 4 == 0 ? -34 : 34), ground, amount);
        }
        if (tick == DESCEND_END) {
            lv.shake(10);
            lv.dust(sx, ground, 22);
        }
        if (tick == BOARD_END + 2) {
            lv.shake(18);
            lv.dust(sx, ground, 34);
        }

        // On the ground he walks to the ship and climbs aboard. The ship shelters him: the wind
        // can't blow him off course while it comes down, and no web holds him back, and he hops
        // up any step in the ground in his way, so he always reaches it before the engines light.
        // (The weather keeps the wind for its looks.)
        Explorer e = lv.explorer;
        e.aiming = false;
        e.fire = false;
        e.clearWeb();
        double wind = lv.wind;
        lv.wind = 0;
        if (tick >= DESCEND_END && tick < BOARD_END && !e.hidden) {
            e.controllable = true;
            e.right = e.centerX() < sx - 8;
            e.left = e.centerX() > sx + 8;
            double was = e.centerX();
            e.update(lv);
            if ((e.left || e.right) && Math.abs(e.centerX() - was) < 0.5) {
                e.pressJump();              // blocked by a step: hop up it
            } else if (e.jumpHeld) {
                e.releaseJump();
            }
            if (Math.abs(e.centerX() - sx) <= 12) {
                e.hidden = true;            // aboard
                e.left = false;
                e.right = false;
                lv.puff(sx, ground - 30, new Color(255, 220, 140), 12);
            }
        } else if (tick < DESCEND_END) {
            e.controllable = false;
            e.left = false;
            e.right = false;
            e.update(lv);
        }
        lv.wind = wind;
        if (tick >= BOARD_END) {
            e.hidden = true;
        }
    }

    /** True on the tick he climbs aboard (the game plays a sound). */
    static boolean boardedNow(PlanetLevel lv, boolean wasHidden) {
        return !wasHidden && lv.explorer.hidden;
    }

    // ---------- Drawing ----------

    static void draw(Graphics2D g0, int tick, PlanetLevel lv, double landX, Player ship, SpaceBackground space) {

        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        if (tick < PLANET_END) {
            drawPlanet(g, tick, lv, landX, ship);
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

        // Fading to the radar
        if (tick > TOTAL - 22) {
            float dark = (float) Math.min(1.0, (tick - (TOTAL - 22)) / 20.0);
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, dark));
            g.setColor(Color.BLACK);
            g.fillRect(0, 0, W, H);
            g.setComposite(AlphaComposite.SrcOver);
        }
        g.dispose();
    }

    private static void drawPlanet(Graphics2D g, int tick, PlanetLevel lv, double landX, Player ship) {

        lv.draw(g);         // the arena and the pilot (the level is in cinematic mode)

        double[] p = pose(tick, landX);

        // Its shadow on the ground, sharper as it nears it
        double height = Terrain.ARENA_FLOOR - p[1];
        if (height < 260) {
            double k = 1 - height / 260.0;
            int sw = (int) Math.round(70 + 50 * k);
            g.setColor(new Color(0, 0, 0, (int) (90 * k)));
            g.fillOval((int) Math.round(p[0] - sw / 2.0), Terrain.ARENA_FLOOR - 4, sw, 8);
        }

        // The ship, its jets firing (and, climbing away, its main engine too)
        Graphics2D s = (Graphics2D) g.create();
        s.translate(p[0], p[1]);
        s.rotate(p[2]);
        drawJets(s, tick, jets(tick));
        if (tick >= BOARD_END + 30) {
            double burn = Math.min(1, (tick - BOARD_END - 30) / 16.0);
            Cinematic.engineTrail(s, -30 * SHIP_SCALE * 0.6, 0, SHIP_SCALE * 0.75, 60 + 70 * burn, tick, JET, burn);
        }
        s.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        s.scale(SHIP_SCALE, SHIP_SCALE);
        ship.placeAt(-30, -20);
        ship.draw(s);
        s.dispose();

        // The engines light: a flash, and a ring of hot air along the ground
        if (tick >= BOARD_END && tick < BOARD_END + 18) {
            double q = (tick - BOARD_END) / 18.0;
            Cinematic.shockwave(g, landX, Terrain.ARENA_FLOOR - 4, 40 + 260 * q, 0.18, new Color(255, 220, 160), 1 - q);
            if (q < 0.5) {
                Cinematic.flash(g, new Color(255, 240, 210), 0.3 * (1 - q * 2));
            }
        }
        // Climbing away: speed lines streaming past it
        if (tick >= BOARD_END + 50) {
            double a = Math.min(1, (tick - BOARD_END - 50) / 20.0);
            Cinematic.speedLines(g, p[0], p[1], tick, 16, 0.03, Color.WHITE, 0.35 * a);
        }

        ExpeditionFinale.caption(g, "\"She's not here...\"", tick, 24, DESCEND_END + 40);
        ExpeditionFinale.caption(g, "\"...but she's out there. I'll find her.\"", tick, BOARD_END + 14, PLANET_END - 6);
    }

    /** Fire from the ship's jets, downwards from its belly (strength 0 - 1.6), in the ship's own frame. */
    private static void drawJets(Graphics2D g, int tick, double strength) {
        for (int side = -1; side <= 1; side += 2) {
            int jx = side * 34;
            int jy = 26;
            int len = (int) Math.round((10 + ((tick + (side > 0 ? 1 : 0)) % 3) * 4) * strength);
            g.setColor(new Color(255, 160, 60, 150));
            g.fillRect(jx - 7, jy, 14, len);
            g.setColor(new Color(255, 200, 110, 190));
            g.fillRect(jx - 5, jy, 10, len * 4 / 5);
            g.setColor(new Color(255, 245, 200, 230));
            g.fillRect(jx - 2, jy, 4, len * 3 / 5);
        }
    }

    private static void drawOrbit(Graphics2D g, int tick, Planet planet, Player ship, SpaceBackground space) {

        int local = tick - PLANET_END;
        double punch = Math.max(0, (tick - PUNCH) / (double) (TOTAL - PUNCH));
        double shake = (punch > 0 && punch < 0.4) ? 4 * (1 - punch / 0.4) : 0;
        Graphics2D c = Cinematic.camera(g, 1, W / 2.0, H / 2.0, 0, Cinematic.shakeX(tick, shake), Cinematic.shakeY(tick, shake));
        c.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

        space.drawBackdrop(c);       // (the nebula takes the colours of the world it left: see GamePanel.takeOff)

        // The world it left, falling away below (painted once, at one size, and scaled)
        double fall = Math.min(1.0, local / (double) (TOTAL - PLANET_END));
        Graphics2D pg = (Graphics2D) c.create();
        pg.translate(260, 700 + 190 * fall);
        pg.scale(1 - 0.34 * fall, 1 - 0.34 * fall);
        planet.drawPortrait(pg, 0, 0, PLANET_SIZE, tick);
        pg.dispose();

        // The ship: climbing away from the planet, then streaking off to the next sector
        double x;
        double y;
        double s;
        double stretch = 0;
        if (tick < PUNCH) {
            double t = local / (double) (PUNCH - PLANET_END);
            double e = 1 - Math.pow(1 - t, 2);
            x = 170 + 250 * e;
            y = 520 - 230 * e;
            s = 1.6 - 0.3 * e;
        } else {
            double pe = punch * punch;
            x = 420 + 900 * pe;
            y = 290 - 120 * pe;
            s = 1.3;
            stretch = Math.min(1.3, punch * 2.6);
        }
        y += Math.sin(tick * 0.08) * 3 * (1 - punch);
        double tilt = (tick < PUNCH) ? -0.45 : -0.45 + 0.25 * Math.min(1, punch * 3);
        Graphics2D sg = (Graphics2D) c.create();
        sg.translate(x, y);
        sg.rotate(tilt);
        Cinematic.engineTrail(sg, -26 * s * (1 + stretch * 2.4), 0, s, (tick < PUNCH) ? 50 : 80 + 160 * punch, tick, JET, 1);
        Cinematic.ship(sg, ship, 0, 0, s, stretch, stretch * 3, 1);
        sg.dispose();

        // Punching it: a flash at the engines and lines of speed
        if (tick >= PUNCH) {
            if (punch < 0.35) {
                double q = punch / 0.35;
                Cinematic.glow(c, x - 30, y, 60 + 80 * q, new Color(170, 230, 255), 0.8 * (1 - q));
                Cinematic.shockwave(c, x - 20, y, 30 + 200 * q, 0.5, JET, 1 - q);
            }
            Cinematic.speedLines(c, x, y, tick, 26, 0.05, Color.WHITE, 0.5 * Math.min(1, punch * 3));
        }
        c.dispose();

        Cinematic.vignette(g, 0.55f);

        // Course set, radar-style
        if (local >= 16 && tick < PUNCH + 6) {
            boolean on = (local - 16) % 30 < 21;
            if (on) {
                g.setFont(UI.bold(20f));
                UI.title(g, "COURSE SET - NEXT SECTOR", W / 2, 96, 3f, Color.WHITE, new Color(80, 255, 170), 3);
            }
        }
        ExpeditionFinale.caption(g, "\"Hold on. I'm coming.\"", local, 22, TOTAL - PLANET_END - 8);
    }
}
