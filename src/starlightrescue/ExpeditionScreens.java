package starlightrescue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;

/**
 * The screens of Expedition mode, drawn in the same pixel-art style as the rest of
 * the game:
 *
 *   RADAR  - the deep-space radar sweeps and finds three planets; pick one to fly to
 *   SCAN   - in orbit, the scanner searches the planet for starships; land or leave
 *   OUTFIT - upgrade the blaster and hire allies for the next landing
 *   PLANET - the landing itself (see PlanetLevel), with its HUD, and the panel when
 *            the planet is cleared
 */
final class ExpeditionScreens {

    private static final int W = GamePanel.SCREEN_WIDTH;
    private static final Color RADAR = new Color(80, 255, 170);
    private static final Color HER = new Color(255, 120, 170);
    static final int SCAN_TICKS = 170;

    private final GamePanel game;

    ExpeditionScreens(GamePanel game) {
        this.game = game;
    }

    private boolean hover(Rectangle r) {
        return game.hoveredButton == r;
    }

    private static String fmt(int n) {
        return String.format("%,d", n);
    }

    // ===============================================================
    // THE RADAR
    // ===============================================================

    void drawRadar(Graphics2D g) {

        Expedition ex = game.expedition;
        int t = game.frame;

        heading(g, "Deep-space radar", "Sector " + ex.round + "  ·  " + ex.planetsLanded + " planets searched  ·  "
                + ex.clues + (ex.clues == 1 ? " clue" : " clues"), 46);

        // The radar itself: rings, a sweeping beam, and a blip for each planet
        int cx = 228;
        int cy = 300;
        int r = 186;
        g.setColor(new Color(4, 14, 16, 236));
        UI.pixelOval(g, cx - r, cy - r, r * 2, r * 2, true);
        g.setStroke(new java.awt.BasicStroke(2f));
        for (int ring = 1; ring <= 4; ring++) {
            int rr = r * ring / 4;
            g.setColor(UI.alpha(RADAR, ring == 4 ? 170 : 60));
            UI.pixelOval(g, cx - rr, cy - rr, rr * 2, rr * 2, false);
        }
        g.setColor(UI.alpha(RADAR, 45));
        g.fillRect(cx - r, cy - 1, r * 2, 2);
        g.fillRect(cx - 1, cy - r, 2, r * 2);
        g.setStroke(new java.awt.BasicStroke(1f));

        double sweep = t * 0.035;
        for (int k = 0; k < 22; k++) {
            double a = sweep - k * 0.035;
            int alpha = 150 - k * 7;
            g.setColor(UI.alpha(RADAR, alpha));
            for (int d = 6; d < r - 4; d += 6) {
                int px = cx + (int) Math.round(Math.cos(a) * d);
                int py = cy + (int) Math.round(Math.sin(a) * d);
                g.fillRect(px - 1, py - 1, 3, 3);
            }
        }

        for (int i = 0; i < ex.choices.length; i++) {
            Planet p = ex.choices[i];
            int bx = cx + (int) Math.round(Math.cos(p.radarAngle) * p.radarDistance * r);
            int by = cy + (int) Math.round(Math.sin(p.radarAngle) * p.radarDistance * r);

            // A blip glows brightly just after the beam passes over it
            double since = Math.floorMod(Math.round((sweep - p.radarAngle) * 1000), Math.round(Math.PI * 2000)) / 1000.0;
            int glow = (int) Math.max(0, 200 - since * 70);
            g.setColor(UI.alpha(RADAR, 40 + glow / 2));
            UI.pixelOval(g, bx - 22, by - 22, 44, 44, true);

            // Her signal: pink rings spread from the strongest blips
            if (p.signal >= 2) {
                int ripple = (t * (p.signal == 3 ? 2 : 1) + i * 20) % 60;
                g.setStroke(new java.awt.BasicStroke(2f));
                g.setColor(UI.alpha(HER, 200 - ripple * 3));
                UI.pixelOval(g, bx - 16 - ripple / 2, by - 16 - ripple / 2, 32 + ripple, 32 + ripple, false);
                g.setStroke(new java.awt.BasicStroke(1f));
            }

            p.drawPortrait(g, bx, by, 14, t);

            boolean selected = (i == ex.selected);
            if (selected) {
                int b = 22 + (int) (2 * Math.sin(t * 0.2));
                g.setColor(Color.WHITE);
                for (int[] c : new int[][]{{-1, -1}, {1, -1}, {-1, 1}, {1, 1}}) {
                    int x0 = bx + c[0] * b;
                    int y0 = by + c[1] * b;
                    g.fillRect(Math.min(x0, x0 - c[0] * 8), y0 - (c[1] > 0 ? 1 : 0), 8, 2);
                    g.fillRect(x0 - (c[0] > 0 ? 1 : 0), Math.min(y0, y0 - c[1] * 8), 2, 8);
                }
            }
            g.setFont(UI.bold(10f));
            g.setColor(selected ? Color.WHITE : UI.alpha(RADAR, 220));
            UI.center(g, p.name, bx, by + 32);
        }

        // The three planets as cards on the right
        for (int i = 0; i < ex.choices.length && i < Layout.RADAR_CARDS.length; i++) {
            drawPlanetCard(g, Layout.RADAR_CARDS[i], ex.choices[i], i == ex.selected, ex, t);
        }

        // What the radar operator says
        Rectangle hint = new Rectangle(450, 448, 320, 38);
        g.setColor(new Color(8, 12, 30, 200));
        UI.pixelFill(g, hint.x, hint.y, hint.width, hint.height, 8);
        g.setColor(UI.alpha(ex.herInRange() ? HER : RADAR, 120));
        UI.pixelEdge(g, hint.x, hint.y, hint.width, hint.height, 1, 2);
        UI.icon(g, ex.herInRange() ? UI.Icon.HEART : UI.Icon.TARGET, hint.x + 18, hint.y + 19, 14,
                ex.herInRange() ? HER : RADAR);
        g.setFont(UI.plain(11f));
        g.setColor(UI.TEXT);
        paragraph(g, ex.radarHint(), hint.x + 34, hint.y + 15, hint.width - 44, 13);

        UI.button(g, Layout.RADAR_LAUNCH, "LAUNCH", UI.CYAN, hover(Layout.RADAR_LAUNCH), true, t);
        UI.button(g, Layout.RADAR_OUTFIT, "OUTFIT", UI.GOLD, hover(Layout.RADAR_OUTFIT), true, t);
        UI.button(g, Layout.RADAR_MENU, "MENU", UI.VIOLET, hover(Layout.RADAR_MENU), true, t);

        statusLine(g, 168, 566);
    }

    private void drawPlanetCard(Graphics2D g, Rectangle r, Planet p, boolean selected, Expedition ex, int t) {

        boolean hot = hover(r) || selected;
        UI.glass(g, r.x, r.y, r.width, r.height, 16, selected ? Color.WHITE : (hot ? UI.CYAN : UI.mix(UI.CYAN, UI.DARK, 0.5)));
        Graphics2D pg = (Graphics2D) g.create();
        pg.clipRect(r.x + 3, r.y + 3, 88, r.height - 6);       // a ringed planet's ring stays inside the card
        p.drawPortrait(pg, r.x + 48, r.y + r.height / 2, 30, t);
        pg.dispose();

        int tx = r.x + 96;
        g.setFont(UI.bold(15f));
        g.setColor(Color.WHITE);
        g.drawString(p.name, tx, r.y + 28);
        g.setFont(UI.plain(10f));
        g.setColor(UI.MUTED);
        g.drawString(p.biome.title + "  ·  " + p.biome.hazardName, tx, r.y + 44);

        // Danger: five pips
        g.setFont(UI.bold(9f));
        g.setColor(UI.MUTED);
        g.drawString("DANGER", tx, r.y + 64);
        for (int k = 0; k < 5; k++) {
            g.setColor(k < p.danger ? UI.mix(UI.ORANGE, UI.RED, k / 4.0) : new Color(255, 255, 255, 30));
            g.fillRect(tx + 50 + k * 12, r.y + 56, 9, 8);
        }

        // Her signal: four bars
        g.setColor(UI.MUTED);
        g.drawString("HER SIGNAL", tx, r.y + 84);
        for (int k = 0; k < 4; k++) {
            boolean on = k < p.signal + (p.signal > 0 ? 1 : 0);
            int bh = 4 + k * 3;
            g.setColor(on ? HER : new Color(255, 255, 255, 30));
            g.fillRect(tx + 74 + k * 9, r.y + 86 - bh, 6, bh);
        }
        String reading = new String[]{"none", "faint", "clear", "strong"}[p.signal];
        g.setFont(UI.bold(10f));
        g.setColor(p.signal >= 2 ? HER : UI.MUTED);
        g.drawString(reading, tx + 116, r.y + 85);

        // What waits on the way there: aliens, and maybe a warship or an asteroid field
        String threats = (p.interceptor ? "  +  WARSHIP" : "") + (p.asteroidField ? "  +  ASTEROIDS" : "");
        String way = "~" + (12 + ex.round * 3 + p.danger * 2) + (threats.isEmpty() ? " aliens on the way" : " aliens");
        int right = r.x + r.width - 14;
        g.setFont(UI.bold(10f));
        int bw = threats.isEmpty() ? 0 : UI.width(g, threats);
        if (!threats.isEmpty()) {
            g.setColor(new Color(255, 130, 110));
            UI.right(g, threats, right, r.y + r.height - 10);
        }
        g.setFont(UI.plain(10f));
        g.setColor(UI.alpha(UI.TEXT, 200));
        UI.right(g, way, right - bw, r.y + r.height - 10);
    }

    // ===============================================================
    // THE ORBIT SCAN
    // ===============================================================

    void drawScan(Graphics2D g) {

        Expedition ex = game.expedition;
        Planet p = ex.current;
        int t = game.frame;
        int s = game.scanTimer;

        heading(g, p.name, p.biome.title + "  ·  danger " + p.danger + " of 5  ·  pools of " + p.biome.hazardName, 46);

        int cx = W / 2;
        int cy = 236;
        int r = 116;
        p.drawPortrait(g, cx, cy, r, t);

        boolean done = s >= SCAN_TICKS;
        if (!done) {
            // The scanner sweeps the planet, top to bottom and back
            double f = (s % 85) / 85.0;
            int sy = cy - r + (int) Math.round(((s / 85) % 2 == 0 ? f : 1 - f) * r * 2);
            g.setColor(UI.alpha(RADAR, 60));
            g.fillRect(cx - r - 20, sy - 10, r * 2 + 40, 20);
            g.setColor(UI.alpha(RADAR, 220));
            g.fillRect(cx - r - 20, sy - 1, r * 2 + 40, 2);
            g.setColor(UI.alpha(RADAR, 40));
            for (int gx = cx - r; gx <= cx + r; gx += 24) {
                g.fillRect(gx, cy - r, 1, r * 2);
            }
            g.setFont(UI.bold(13f));
            g.setColor(RADAR);
            UI.center(g, "SCANNING FOR STARSHIPS" + "...".substring(0, 1 + (t / 15) % 3), cx, 392);
            UI.bar(g, cx - 150, 404, 300, 8, s / (double) SCAN_TICKS, UI.mix(RADAR, UI.DARK, 0.3), RADAR, null);
        } else if (p.herShip) {
            int beat = (t % 40 < 6 || (t % 40 > 10 && t % 40 < 16)) ? 2 : 0;
            g.setColor(UI.alpha(HER, 70));
            UI.pixelOval(g, cx - r - 10 - beat * 4, cy - r - 10 - beat * 4, (r + 10 + beat * 4) * 2, (r + 10 + beat * 4) * 2, false);
            g.setFont(UI.bold(30f));
            UI.title(g, "STARSHIP FOUND!", cx, 398, 3f, Color.WHITE, HER, 4);
            g.setFont(UI.plain(13f));
            g.setColor(UI.TEXT);
            UI.center(g, "It's her ship - crashed, but the beacon is still on. She's down there.", cx, 424);
            g.setFont(UI.plain(11f));
            g.setColor(UI.MUTED);
            UI.center(g, "A giant monster prowls near the wreck. Get through it to reach her.", cx, 444);
        } else if (p.decoy) {
            // The Mimic's world: it looks like her... nearly
            int beat = (t % 40 < 6 || (t % 40 > 10 && t % 40 < 16)) ? 2 : 0;
            g.setColor(UI.alpha(HER, 50));
            UI.pixelOval(g, cx - r - 10 - beat * 4, cy - r - 10 - beat * 4, (r + 10 + beat * 4) * 2, (r + 10 + beat * 4) * 2, false);
            g.setFont(UI.bold(30f));
            UI.title(g, "IS THAT HER?!", cx, 398, 3f, Color.WHITE, HER, 4);
            g.setFont(UI.plain(13f));
            g.setColor(UI.TEXT);
            UI.center(g, "Someone in her flight suit is waving from the surface... but there's no ship.", cx, 424);
            g.setFont(UI.plain(11f));
            g.setColor(UI.MUTED);
            UI.center(g, "Her beacon is on, but it sounds wrong. Land and see - or move on.", cx, 444);
        } else {
            g.setFont(UI.bold(24f));
            UI.title(g, "NO STARSHIPS", cx, 396, 3f, Color.WHITE, UI.MUTED, 0);
            g.setFont(UI.plain(12f));
            g.setColor(UI.TEXT);
            UI.center(g, "Hostile life everywhere, and a giant monster guarding the surface.", cx, 422);
            g.setFont(UI.plain(11f));
            g.setColor(UI.GOLD);
            UI.center(g, "Land for about " + p.salvage() + " credits of salvage and a clue to her signal - or move on.", cx, 442);
        }

        if (done) {
            drawGuardian(g, p, new Rectangle(22, 92, 244, 262));
            drawSurface(g, p, new Rectangle(534, 92, 244, 262));
            if (p.herShip) {
                UI.button(g, Layout.SCAN_LAND_ONLY, "LAND - FIND HER", HER, hover(Layout.SCAN_LAND_ONLY), true, t);
            } else {
                UI.button(g, Layout.SCAN_LAND, "LAND", UI.GREEN, hover(Layout.SCAN_LAND), true, t);
                UI.button(g, Layout.SCAN_LEAVE, "LEAVE", UI.VIOLET, hover(Layout.SCAN_LEAVE), true, t);
            }
            UI.button(g, Layout.SCAN_OUTFIT, "OUTFIT", UI.GOLD, hover(Layout.SCAN_OUTFIT), true, t);
        }
        statusLine(g, 30, 576);
    }

    private Planet portraitFor;
    private java.awt.image.BufferedImage portrait;

    /** What the scan found guarding the planet: its picture, its kind, and how tough and strong it is. */
    private void drawGuardian(Graphics2D g, Planet p, Rectangle r) {

        UI.glass(g, r.x, r.y, r.width, r.height, 16, UI.mix(p.hazard(), UI.RED, 0.5));
        g.setFont(UI.bold(10f));
        g.setColor(UI.MUTED);
        g.drawString("GUARDIAN", r.x + 14, r.y + 22);

        if (p.decoy) {
            // Nothing shows up on the scan: it is wearing her face
            g.setFont(UI.bold(48f));
            g.setColor(UI.alpha(UI.MUTED, 150));
            UI.center(g, "?", r.x + r.width / 2, r.y + 104);
            g.setColor(Color.WHITE);
            UI.fit(g, "No guardian found", true, 14f, r.width - 28);
            g.drawString("No guardian found", r.x + 14, r.y + 146);
            g.setFont(UI.plain(10f));
            g.setColor(UI.alpha(UI.TEXT, 210));
            paragraph(g, "Every world out here has a monster guarding it. Not this one? Only a figure, waving.",
                      r.x + 14, r.y + 166, r.width - 28, 13);
            return;
        }
        if (portraitFor != p) {
            portraitFor = p;
            portrait = PlanetBoss.create(p, 0, game.blaster.total()).portrait();
        }
        int maxW = r.width - 40;
        int maxH = 84;
        int scale = Math.max(1, Math.min(maxW / portrait.getWidth(), maxH / portrait.getHeight()));
        int pw = portrait.getWidth() * scale;
        int ph = portrait.getHeight() * scale;
        Graphics2D d = (Graphics2D) g.create();
        d.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION, java.awt.RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        d.drawImage(portrait, r.x + r.width / 2 - pw / 2, r.y + 36 + (maxH - ph), pw, ph, null);
        d.dispose();

        int y = r.y + 146;
        g.setColor(Color.WHITE);
        UI.fit(g, p.monsterName, true, 14f, r.width - 28);
        g.drawString(p.monsterName, r.x + 14, y);
        g.setFont(UI.bold(11f));
        g.setColor(UI.mix(p.hazard(), Color.WHITE, 0.3));
        g.drawString(p.monsterType.title.toUpperCase(), r.x + 14, y + 16);
        g.setFont(UI.plain(10f));
        g.setColor(UI.alpha(UI.TEXT, 210));
        paragraph(g, p.monsterType.about, r.x + 14, y + 33, r.width - 28, 13);

        String[] labels = {"HEALTH", "POWER"};
        int[] pips = {p.monsterType.healthPips(), p.monsterType.powerPips()};
        Color[] colors = {UI.GREEN, UI.ORANGE};
        for (int i = 0; i < 2; i++) {
            int py = r.y + r.height - 34 + i * 16;
            g.setFont(UI.bold(9f));
            g.setColor(UI.MUTED);
            g.drawString(labels[i], r.x + 14, py);
            for (int k = 0; k < 5; k++) {
                g.setColor(k < pips[i] ? colors[i] : new Color(255, 255, 255, 30));
                g.fillRect(r.x + 70 + k * 16, py - 8, 12, 8);
            }
        }
    }

    /** The dangers on the planet's surface besides its creatures. */
    private void drawSurface(Graphics2D g, Planet p, Rectangle r) {

        UI.glass(g, r.x, r.y, r.width, r.height, 16, UI.mix(UI.CYAN, UI.DARK, 0.4));
        g.setFont(UI.bold(10f));
        g.setColor(UI.MUTED);
        g.drawString("ON THE SURFACE", r.x + 14, r.y + 22);

        int y = r.y + 46;
        g.setFont(UI.bold(12f));
        g.setColor(Color.WHITE);
        g.drawString("Pools of " + p.biome.hazardName, r.x + 30, y);
        g.setColor(p.hazard());
        g.fillRect(r.x + 14, y - 9, 8, 8);
        y += 26;

        if (p.conditions.isEmpty()) {
            g.setFont(UI.plain(10f));
            g.setColor(UI.MUTED);
            paragraph(g, "No other dangers: only the creatures, and their guardian.", r.x + 14, y, r.width - 28, 13);
            return;
        }
        for (Planet.Condition c : p.conditions) {
            g.setFont(UI.bold(12f));
            g.setColor(new Color(255, 190, 120));
            g.drawString(c.title, r.x + 30, y);
            UI.icon(g, c.icon, r.x + 19, y - 5, 12, new Color(255, 190, 120));
            g.setFont(UI.plain(10f));
            g.setColor(UI.alpha(UI.TEXT, 210));
            paragraph(g, c.about, r.x + 30, y + 15, r.width - 44, 13);
            y += 58;
        }
    }

    // ===============================================================
    // OUTFIT: THE BLASTER AND ALLIES
    // ===============================================================

    void drawOutfit(Graphics2D g) {

        Blaster b = game.blaster;
        Expedition ex = game.expedition;
        int t = game.frame;

        heading(g, "Outfit", "Upgrade your blaster, and hire allies to land with you.", 46);

        g.setFont(UI.bold(15f));
        UI.icon(g, UI.Icon.COIN, 680, 30, 16, UI.GOLD);
        g.setColor(UI.GOLD);
        g.drawString(fmt(game.hangar.getCredits()), 694, 36);

        for (int i = 0; i < Blaster.TRACKS; i++) {
            Rectangle card = Layout.OUTFIT_CARDS[i];
            UI.glass(g, card.x, card.y, card.width, card.height, 16, UI.mix(UI.CYAN, UI.DARK, 0.4));
            UI.icon(g, Blaster.icon(i), card.x + 26, card.y + 26, 18, UI.CYAN);
            g.setFont(UI.bold(14f));
            g.setColor(Color.WHITE);
            g.drawString(Blaster.NAMES[i], card.x + 44, card.y + 31);
            for (int k = 0; k < Blaster.MAX; k++) {
                g.setColor(k < b.level(i) ? UI.CYAN : new Color(255, 255, 255, 28));
                g.fillRect(card.x + 16 + k * 30, card.y + 50, 26, 6);
            }
            g.setFont(UI.plain(10f));
            g.setColor(UI.MUTED);
            g.drawString("Now", card.x + 16, card.y + 78);
            g.setColor(UI.TEXT);
            paragraph(g, Blaster.describe(i, b.level(i)), card.x + 16, card.y + 92, card.width - 28, 13);
            if (!b.maxed(i)) {
                g.setColor(UI.MUTED);
                g.drawString("Next", card.x + 16, card.y + 122);
                g.setColor(UI.CYAN);
                paragraph(g, Blaster.describe(i, b.level(i) + 1), card.x + 16, card.y + 136, card.width - 28, 13);
            }
            Rectangle buy = Layout.OUTFIT_BUY[i];
            boolean afford = !b.maxed(i) && game.hangar.getCredits() >= b.nextCost(i);
            String label = b.maxed(i) ? "MAXED" : "BUY  " + fmt(b.nextCost(i));
            UI.button(g, buy, label, afford ? UI.GREEN : UI.MUTED, hover(buy) && afford, !b.maxed(i), t);
        }

        String[] names = {"Scout drone", "Battle bot"};
        String[] notes = {"Flies at your shoulder and shoots the nearest creature. 60 health.",
                          "Walks with you, jumps after you and hits harder. 120 health."};
        int[] costs = {Expedition.DRONE_COST, Expedition.BOT_COST};
        boolean[] hired = {ex.hireDrone, ex.hireBot};
        for (int i = 0; i < 2; i++) {
            Rectangle card = Layout.OUTFIT_ALLY_CARDS[i];
            UI.glass(g, card.x, card.y, card.width, card.height, 16, hired[i] ? UI.GREEN : UI.mix(UI.GREEN, UI.DARK, 0.5));
            Buddy sample = new Buddy(i == 0 ? Buddy.Kind.DRONE : Buddy.Kind.BOT, 0, 0);
            sample.x = card.x + 44 - sample.w / 2.0 + game.frame % 1;
            sample.y = card.y + 74 - sample.h;
            sample.draw(g, 0, t);
            g.setFont(UI.bold(15f));
            g.setColor(Color.WHITE);
            g.drawString(names[i], card.x + 90, card.y + 30);
            g.setFont(UI.plain(10f));
            g.setColor(UI.alpha(UI.TEXT, 210));
            paragraph(g, notes[i], card.x + 90, card.y + 48, 200, 13);
            Rectangle hire = Layout.OUTFIT_HIRE[i];
            boolean can = hired[i] || game.hangar.getCredits() >= costs[i];
            UI.button(g, hire, hired[i] ? "HIRED" : "HIRE  " + costs[i], hired[i] ? UI.GREEN : (can ? UI.CYAN : UI.MUTED),
                      hover(hire) && can, !hired[i], t);
        }
        g.setFont(UI.plain(11f));
        g.setColor(UI.MUTED);
        UI.center(g, "Allies land with you once. Hire them again for the next planet.", W / 2, 508);

        UI.button(g, Layout.OUTFIT_BACK, "BACK", UI.VIOLET, hover(Layout.OUTFIT_BACK), true, t);
    }

    // ===============================================================
    // ON THE PLANET
    // ===============================================================

    void drawPlanetHud(Graphics2D g) {

        PlanetLevel lv = game.planetLevel;
        Explorer e = lv.explorer;
        int t = game.frame;

        UI.glass(g, 8, 6, 784, 52, 16, UI.mix(lv.planet.creature(), UI.CYAN, 0.4));

        // Suit health
        g.setFont(UI.bold(10f));
        g.setColor(UI.MUTED);
        int spare = Math.max(0, game.lives - 1);
        g.drawString("SUIT", 22, 24);
        g.setColor(spare > 0 ? UI.alpha(UI.RED, 220) : UI.MUTED);
        g.drawString(spare == 0 ? "no spare" : spare + (spare == 1 ? " spare" : " spares"), 60, 24);
        UI.icon(g, UI.Icon.HEART, 30, 42, 16, UI.RED);
        UI.bar(g, 44, 34, 150, 12, e.health() / (double) Explorer.MAX_HEALTH, new Color(170, 20, 40), UI.RED,
               e.health() + " / " + Explorer.MAX_HEALTH);

        g.setColor(UI.MUTED);
        g.drawString("CREDITS", 214, 24);
        UI.icon(g, UI.Icon.COIN, 220, 41, 14, UI.GOLD);
        g.setFont(UI.bold(15f));
        g.setColor(UI.GOLD);
        g.drawString(fmt(game.hangar.getCredits()), 232, 47);

        // The middle: how far to the monster, or the monster's health
        int barX = 330;
        int barW = 240;
        g.setFont(UI.bold(12f));
        if (lv.monster != null && lv.monster.alive()) {
            PlanetBoss m = lv.monster;
            String status = m.status();
            g.setColor(new Color(255, 200, 200));
            UI.fit(g, m.name + (status != null ? "  ·  " + status : ""), true, 12f, barW + 40);
            UI.center(g, m.name + (status != null ? "  ·  " + status : ""), barX + barW / 2, 24);
            UI.bar(g, barX, 31, barW, 15, m.health() / (double) m.maxHealth(), new Color(170, 20, 40), UI.RED,
                   fmt(Math.max(0, m.health())) + " / " + fmt(m.maxHealth()));
            if (m.maxArmor() > 0) {
                // Crystal armour: a thin bar over the health
                g.setColor(new Color(0, 0, 0, 170));
                g.fillRect(barX, 47, barW, 5);
                g.setColor(new Color(150, 235, 255));
                g.fillRect(barX, 47, (int) Math.round(barW * m.armor() / (double) m.maxArmor()), 5);
            }
        } else {
            g.setColor(UI.TEXT);
            UI.center(g, lv.planet.name + "  ·  " + lv.planet.biome.title, barX + barW / 2, 24);
            String text = lv.monsterSlain ? (lv.planet.herShip ? "Reach her ship" : "Pick up the clue")
                        : lv.fakeInArena ? "Go to her"
                        : lv.revealTimer > 0 ? "Something is wrong..."
                        : lv.planet.decoy ? "Her signal: straight ahead" : "The monster's lair ahead";
            UI.bar(g, barX, 31, barW, 15, lv.monsterSlain ? 1.0 : lv.progress(), UI.BLUE, UI.CYAN, text);
        }

        // Allies, and the blaster's upgrades
        int ax = 600;
        g.setFont(UI.bold(10f));
        g.setColor(UI.MUTED);
        g.drawString("ALLIES", ax, 24);
        if (lv.buddies.isEmpty()) {
            g.setFont(UI.plain(10f));
            g.drawString("none", ax, 44);
        }
        for (int i = 0; i < lv.buddies.size(); i++) {
            Buddy b = lv.buddies.get(i);
            UI.icon(g, b.kind == Buddy.Kind.DRONE ? UI.Icon.SHIP : UI.Icon.ARMOR, ax + 8 + i * 40, 40, 14, UI.GREEN);
            g.setColor(new Color(0, 0, 0, 160));
            g.fillRect(ax + 18 + i * 40, 38, 16, 4);
            g.setColor(UI.GREEN);
            g.fillRect(ax + 18 + i * 40, 38, (int) Math.round(16 * Math.max(0, b.health()) / (double) b.maxHealth()), 4);
        }
        g.setColor(UI.MUTED);
        g.drawString("BLASTER", 690, 24);
        for (int k = 0; k < Blaster.TRACKS; k++) {
            UI.icon(g, Blaster.icon(k), 696 + k * 22, 41, 12, UI.CYAN);
            g.setFont(UI.bold(9f));
            g.setColor(Color.WHITE);
            g.drawString(String.valueOf(game.blaster.level(k)), 703 + k * 22, 49);
        }

        // Where the mouse aims the blaster
        if (e.aiming && lv.phase != PlanetLevel.Phase.DONE && lv.phase != PlanetLevel.Phase.DEAD) {
            int mx = game.planetMouseX;
            int my = game.planetMouseY;
            g.setColor(new Color(10, 12, 26, 200));
            g.fillRect(mx - 9, my - 2, 6, 4);
            g.fillRect(mx + 3, my - 2, 6, 4);
            g.fillRect(mx - 2, my - 9, 4, 6);
            g.fillRect(mx - 2, my + 3, 4, 6);
            g.setColor(Color.WHITE);
            g.fillRect(mx - 8, my - 1, 4, 2);
            g.fillRect(mx + 4, my - 1, 4, 2);
            g.fillRect(mx - 1, my - 8, 2, 4);
            g.fillRect(mx - 1, my + 4, 2, 4);
        }

        // The big banner (the planet's name as you land, the monster's as it arrives...)
        if (lv.bannerTimer > 0 && lv.banner != null) {
            int alpha = Math.min(255, lv.bannerTimer * 6);
            g.setFont(UI.bold(30f));
            UI.title(g, lv.banner, W / 2, 140, 3f, UI.alpha(Color.WHITE, alpha), UI.alpha(lv.planet.hazard(), alpha), 4);
            if (lv.bannerSub != null) {
                g.setFont(UI.plain(13f));
                g.setColor(UI.alpha(UI.TEXT, alpha));
                UI.center(g, lv.bannerSub, W / 2, 166);
            }
        }

        // The controls, until you have had time to learn them
        if (lv.tick < 520 && lv.phase == PlanetLevel.Phase.EXPLORE && !lv.briefing) {
            int alpha = Math.min(220, (520 - lv.tick) * 3);
            g.setColor(new Color(8, 12, 30, alpha * 3 / 4));
            UI.pixelFill(g, 120, 548, 560, 30, 8);
            g.setFont(UI.plain(11f));
            g.setColor(UI.alpha(UI.TEXT, alpha));
            Controls c = game.controls;
            UI.center(g, c.keyName(Controls.Action.LEFT) + " / " + c.keyName(Controls.Action.RIGHT) + " run   ·   "
                       + c.keyName(Controls.Action.UP) + " jump (again in the air)   ·   "
                       + c.keyName(Controls.Action.FIRE) + " or mouse: shoot   ·   "
                       + c.keyName(Controls.Action.BOOST) + " dash   ·   " + c.keyName(Controls.Action.DOWN) + " drop", W / 2, 567);
        }

        if (lv.phase == PlanetLevel.Phase.DONE && !lv.rescued) {
            drawCleared(g, lv, t);
        }
        if (lv.briefing) {
            drawBriefing(g, lv, t);
        }
    }

    /** The card after touching down: the keys for getting about on foot, and what this planet holds. */
    private void drawBriefing(Graphics2D g, PlanetLevel lv, int t) {

        double in = Math.min(1.0, lv.briefingTicks / 12.0);
        g.setColor(new Color(4, 6, 18, (int) (150 * in)));
        g.fillRect(0, 0, W, 600);

        List<Planet.Condition> conds = lv.planet.conditions;
        int x = 150;
        int w = 500;
        int h = 356 + Math.max(1, conds.size()) * 18;
        int y = Math.max(66, 316 - h / 2) + (int) Math.round((1 - in) * 30);
        int rowsTop = y + 82;
        UI.glass(g, x, y, w, h, 22, lv.planet.hazard());

        g.setFont(UI.bold(22f));
        UI.title(g, "ON FOOT: " + lv.planet.name.toUpperCase(), W / 2, y + 38, 2f, Color.WHITE, lv.planet.hazard(), 0);
        g.setFont(UI.plain(12f));
        g.setColor(UI.MUTED);
        UI.center(g, "Cross the planet to the monster's lair at the far end, and defeat it", W / 2, y + 60);

        Controls c = game.controls;
        String[][] rows = {
            {c.keyName(Controls.Action.LEFT) + "|" + c.keyName(Controls.Action.RIGHT), "Run left and right"},
            {c.keyName(Controls.Action.UP), "Jump. Press it again in the air to jet up higher"},
            {c.keyName(Controls.Action.DOWN), "Drop down through a ledge"},
            {c.keyName(Controls.Action.FIRE) + "|Click", "Shoot. The blaster aims itself at the nearest creature"},
            {"Mouse", "Point to aim by hand instead"},
            {c.keyName(Controls.Action.BOOST), "Dash. Nothing can hurt you mid-dash"},
            {"Esc", "Pause"}
        };
        for (int i = 0; i < rows.length; i++) {
            int ry = rowsTop + i * 30;
            int kx = x + 34;
            String[] keys = rows[i][0].split("\\|");
            for (int k = 0; k < keys.length; k++) {
                kx += UI.keycap(g, keys[k], kx, ry - 15) + 6;
            }
            g.setFont(UI.plain(12f));
            g.setColor(UI.TEXT);
            g.drawString(rows[i][1], x + 160, ry);
        }

        // What waits on this planet
        int cy = rowsTop + rows.length * 30 + 4;
        g.setFont(UI.bold(10f));
        g.setColor(lv.planet.hazard());
        g.drawString(conds.isEmpty() ? "NO SPECIAL DANGERS HERE" : "ON THIS PLANET", x + 34, cy);
        for (int i = 0; i < conds.size(); i++) {
            Planet.Condition k = conds.get(i);
            int ly = cy + 18 + i * 18;
            UI.icon(g, k.icon, x + 42, ly - 4, 11, lv.planet.hazard());
            g.setFont(UI.bold(11f));
            g.setColor(Color.WHITE);
            g.drawString(k.title, x + 56, ly);
            g.setFont(UI.plain(11f));
            g.setColor(UI.MUTED);
            g.drawString(k.about, x + 160, ly);
        }

        // How to close it
        boolean blink = (t / 24) % 2 == 0;
        g.setFont(UI.bold(13f));
        g.setColor(blink ? Color.WHITE : UI.alpha(Color.WHITE, 150));
        UI.center(g, "PRESS ENTER, " + c.keyName(Controls.Action.FIRE).toUpperCase() + " OR CLICK TO START", W / 2, y + h - 20);
    }

    /** The panel when a planet is cleared: what you found, and the way back to the ship. */
    private void drawCleared(Graphics2D g, PlanetLevel lv, int t) {

        g.setColor(new Color(4, 6, 18, 150));
        g.fillRect(0, 0, W, 600);
        UI.glass(g, 200, 170, 400, 300, 22, UI.GREEN);
        g.setFont(UI.bold(26f));
        UI.title(g, "PLANET CLEARED", W / 2, 218, 3f, Color.WHITE, UI.GREEN, 0);
        g.setFont(UI.plain(12f));
        g.setColor(UI.MUTED);
        UI.center(g, lv.planet.name + " is safe to leave", W / 2, 240);

        String[][] rows = {
            {"Creatures destroyed", String.valueOf(lv.kills)},
            {"Credits found", "+" + fmt(lv.creditsFound)},
            {"Salvage", "+" + fmt(lv.planet.salvage())},
            {"Clue to her signal", lv.clueFound ? "Found" : "None"}
        };
        for (int i = 0; i < rows.length; i++) {
            int y = 276 + i * 28;
            g.setFont(UI.plain(13f));
            g.setColor(UI.MUTED);
            g.drawString(rows[i][0], 236, y);
            g.setFont(UI.bold(14f));
            g.setColor(i == 3 ? (lv.clueFound ? new Color(120, 240, 255) : UI.MUTED) : (i == 0 ? Color.WHITE : UI.GOLD));
            UI.right(g, rows[i][1], 564, y);
            g.setColor(UI.alpha(Color.WHITE, 20));
            g.fillRect(236, y + 9, 328, 1);
        }
        UI.button(g, Layout.PLANET_TAKEOFF, "TAKE OFF", UI.CYAN, hover(Layout.PLANET_TAKEOFF), true, t);
    }

    // ===============================================================
    // HELPERS
    // ===============================================================

    private void heading(Graphics2D g, String title, String subtitle, int y) {
        g.setFont(UI.bold(30f));
        UI.title(g, title, W / 2, y, 2f, Color.WHITE, new Color(200, 220, 255), 0);
        g.setFont(UI.plain(12f));
        g.setColor(UI.MUTED);
        UI.fit(g, subtitle, false, 12f, 700);
        UI.center(g, subtitle, W / 2, y + 24);
    }

    /** Credits, the ship and the blaster, in one line at the bottom. */
    private void statusLine(Graphics2D g, int x, int y) {
        g.setFont(UI.plain(11f));
        g.setColor(UI.MUTED);
        UI.icon(g, UI.Icon.COIN, x + 6, y - 4, 12, UI.GOLD);
        String text = fmt(game.hangar.getCredits()) + " credits   ·   " + capitalize(game.hangar.getShipClass())
                    + " ship   ·   blaster " + game.blaster.total() + " / " + (Blaster.TRACKS * Blaster.MAX);
        g.drawString(text, x + 18, y);
    }

    private static String capitalize(String s) {
        return s.isEmpty() ? s : s.substring(0, 1).toUpperCase() + s.substring(1).toLowerCase();
    }

    private static void paragraph(Graphics2D g, String text, int x, int y, int width, int lineHeight) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            String next = line.length() == 0 ? word : line + " " + word;
            if (UI.width(g, next) > width && line.length() > 0) {
                lines.add(line.toString());
                line = new StringBuilder(word);
            } else {
                line = new StringBuilder(next);
            }
        }
        lines.add(line.toString());
        for (int i = 0; i < lines.size(); i++) {
            g.drawString(lines.get(i), x, y + i * lineHeight);
        }
    }
}
