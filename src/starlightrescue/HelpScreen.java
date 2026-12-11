package starlightrescue;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.geom.Point2D;

/**
 * How to play: the controls, the aliens, the invaders and your ship.
 */
final class HelpScreen extends Screen {

    // Aliens drawn on the "How to play" page
    private final Enemy[] sampleAliens = new Enemy[Enemy.Type.values().length];

    private final Hazard sampleRock = Hazard.asteroid(1, 0, 0, 0, 0);

    HelpScreen(Screens screens) {
        super(screens);

        for (Enemy.Type type : Enemy.Type.values()) {
            sampleAliens[type.ordinal()] = new Enemy(type, 1.0);
        }
    }

    @Override
    void draw(Graphics2D g) {
        drawHelp(g);
    }

    private void drawHelp(Graphics2D g) {

        g.setFont(UI.bold(28f));
        UI.title(g, "How to play", W / 2, 54, 1.5f, Color.WHITE, new Color(200, 220, 255), 0);

        String[] tabs = {"Controls", "Enemies", "More aliens", "Ship and shop", "Solar flares", "Nebulae"};

        for (int i = 0; i < tabs.length; i++) {

            Rectangle r = Layout.HELP_TABS[i];
            boolean selected = (game.helpPage == i);

            if (selected) {
                g.setPaint(new GradientPaint(r.x, r.y, UI.CYAN, r.x, r.y + r.height, UI.mix(UI.CYAN, UI.DARK, 0.5)));
                UI.pixelFill(g, r.x, r.y, r.width, r.height, r.height);
            } else {
                rowBackground(g, r, UI.CYAN, hover(r));
            }

            g.setFont(UI.bold(13f));
            g.setColor(selected ? UI.DARK : UI.TEXT);
            UI.center(g, tabs[i], r.x + r.width / 2, r.y + 22);
        }

        UI.glass(g, 40, 122, 720, 414, 20, UI.CYAN);

        switch (game.helpPage) {
            case 1:  drawHelpEnemies(g); break;
            case 2:  drawHelpInvaders(g); break;
            case 3:  drawHelpShip(g); break;
            case 4:  drawHelpFlares(g); break;
            case 5:  drawHelpNebulae(g); break;
            default: drawHelpControls(g); break;
        }

        UI.button(g, Layout.HELP_BACK_BUTTON, "BACK", UI.VIOLET, hover(Layout.HELP_BACK_BUTTON), true, game.frame);

        g.setFont(UI.plain(12f));
        g.setColor(UI.MUTED);
        UI.right(g, "Left and right arrows change the page", 770, 572);
    }

    private void helpHeading(Graphics2D g, String text, int x, int y) {

        g.setFont(UI.bold(15f));
        g.setColor(UI.CYAN);
        g.drawString(text, x, y);
    }

    private void drawHelpControls(Graphics2D g) {

        helpHeading(g, "Flying", 70, 156);
        keyRow(g, 70, 168, new String[]{key(Controls.Action.UP), key(Controls.Action.DOWN)}, "Move up and down");
        keyRow(g, 70, 200, new String[]{key(Controls.Action.LEFT), key(Controls.Action.RIGHT)}, "Move left and right");
        keyRow(g, 70, 232, new String[]{key(Controls.Action.BOOST)}, "Boost dash, unlocked by Engines MK II");

        helpHeading(g, "Fighting", 70, 284);
        keyRow(g, 70, 296, new String[]{key(Controls.Action.FIRE)}, "Hold to shoot");
        keyRow(g, 70, 328, new String[]{key(Controls.Action.RELOAD)}, "Reload early");
        keyRow(g, 70, 360, new String[]{"1-5"}, "Buy from the quick shop, or hire an ally");
        keyRow(g, 70, 392, new String[]{key(Controls.Action.SWITCH_WEAPON)}, "Switch max weapon (Cannons maxed)");

        helpHeading(g, "Everything else", 450, 156);
        keyRow(g, 450, 168, new String[]{key(Controls.Action.PAUSE)}, "Pause");
        keyRow(g, 450, 200, new String[]{"Enter"}, "Confirm or continue");
        keyRow(g, 450, 232, new String[]{"Esc"}, "Back, pause or skip story");
        keyRow(g, 450, 264, new String[]{"H"}, "Open the hangar");
        keyRow(g, 450, 296, new String[]{key(Controls.Action.MUTE)}, "Mute or unmute");
        keyRow(g, 450, 328, new String[]{"Z"}, "Undo in the hangar");
        keyRow(g, 450, 360, new String[]{key(Controls.Action.NOVA)}, "Nova blast (core upgrades)");
        keyRow(g, 450, 392, new String[]{key(Controls.Action.OVERDRIVE)}, "Overdrive (core upgrades)");

        g.setFont(UI.plain(11f));
        g.setColor(UI.MUTED);
        g.drawString("Change any of these keys in Settings > Change controls.", 450, 140);

        g.setColor(UI.alpha(Color.WHITE, 26));
        g.fillRect(70, 422, 660, 1);

        helpHeading(g, "Your goal", 70, 450);
        g.setFont(UI.plain(14f));
        g.setColor(UI.TEXT);
        paragraph(g, "Destroy aliens to earn credits and dodge everything they throw at you. Spend your "
                   + "credits in the hangar to make your ship stronger. Your wallet and upgrades are saved, "
                   + "so every game helps the next one.", 70, 474, 660, 21);
    }

    /** The newer invaders: what each one does, and how to beat them. */
    private void drawHelpInvaders(Graphics2D g) {

        Enemy.Type[] types = Enemy.INVADERS;
        String[] names = {"Jet trooper", "Space jelly", "Saucer rider", "Phantom", "Top spinner", "Watcher",
                          "Brain jar", "Carrier"};
        String[] notes = {
            "Hops on a jetpack. Fires bursts of three.",
            "Swims in pulses. Splits into two jellets.",
            "Hovers and fires a spread of three.",
            "Fades out (shots pass through), then fires.",
            "Shots glance off while it spins.",
            "Aims a red line, then fires a fast bolt.",
            "Heals the aliens around it.",
            "Parks and launches drones. Very tough."
        };

        for (int i = 0; i <= types.length; i++) {

            int x = 64 + (i % 3) * 232;
            int y = 128 + (i / 3) * 72;

            // The ninth spot: the small ones they make
            boolean minis = (i == types.length);
            Graphics2D ag = (Graphics2D) g.create();
            if (minis) {
                drawSample(ag, Enemy.Type.JELLET, x + 20, y + 40);
                drawSample(ag, Enemy.Type.DRONE, x + 46, y + 40);
            } else {
                drawSample(ag, types[i], x + 32, y + 40);
            }
            ag.dispose();

            String name = minis ? "Jellets, drones" : names[i];
            int rank = minis ? 1 : Enemy.rankOf(types[i]);
            g.setFont(UI.bold(15f));
            g.setColor(Color.WHITE);
            g.drawString(name, x + 66, y + 36);
            int nameWidth = UI.width(g, name);

            g.setFont(UI.bold(9f));
            g.setColor(rank == 1 ? UI.GREEN : (rank == 2 ? UI.ORANGE : UI.VIOLET));
            g.drawString(rank == 1 ? "DRONE" : (rank == 2 ? "FIGHTER" : "ELITE"), x + 66 + nameWidth + 8, y + 36);

            g.setFont(UI.plain(12f));
            g.setColor(UI.alpha(UI.TEXT, 210));
            paragraph(g, minis ? "Small and fast. One hit each." : notes[i], x + 66, y + 54, 150, 16);
        }

        g.setColor(UI.alpha(Color.WHITE, 26));
        g.fillRect(64, 352, 672, 1);

        helpHeading(g, "How to beat them", 70, 382);
        String[] tips = {
            "Take out a Brain jar first, or the aliens round it keep healing.",
            "A Watcher's red line shows where its bolt will go: get off it.",
            "Hit a Top spinner when it slows down and wobbles.",
            "Shots pass through a faded Phantom: wait for it to come back.",
            "Shoot a Space jelly from far away, then pick off its jellets.",
            "A Carrier only launches six drones, then flies away."
        };
        g.setFont(UI.plain(12f));
        for (int i = 0; i < tips.length; i++) {
            int tx = 70 + (i % 2) * 336;
            int ty = 406 + (i / 2) * 34;
            g.setColor(UI.GOLD);
            g.fillRect(tx, ty - 7, 4, 4);
            g.setColor(UI.alpha(UI.TEXT, 220));
            paragraph(g, tips[i], tx + 12, ty, 310, 16);
        }
    }

    /** One of the sample aliens, centred on (cx, cy). */
    private void drawSample(Graphics2D g, Enemy.Type type, int cx, int cy) {
        int[] size = Enemy.sizeOf(type);
        Enemy sample = sampleAliens[type.ordinal()];
        sample.placeAt(cx - size[0] / 2.0, cy - size[1] / 2.0);
        sample.draw(g);
    }

    private void drawHelpEnemies(Graphics2D g) {

        String[] names = {"Scout", "Zig-zag", "Gunner", "Diver", "Looper", "Dasher", "Exploder"};
        String[] notes = {
            "Flies at you and fires aimed shots.",
            "Weaves up and down, firing pairs.",
            "Slow and tough. Shoots back.",
            "Steers toward you, then charges.",
            "Flies in loop-the-loops.",
            "Stops, glows, then rockets at you.",
            "Blows up when shot down. Hurts aliens near it."
        };

        for (int i = 0; i < names.length; i++) {

            int x = 64 + (i % 3) * 232;
            int y = 128 + (i / 3) * 72;

            Graphics2D ag = (Graphics2D) g.create();
            sampleAliens[i].placeAt(x + 8, y + 26);
            sampleAliens[i].draw(ag);
            ag.dispose();

            g.setFont(UI.bold(15f));
            g.setColor(Color.WHITE);
            g.drawString(names[i], x + 66, y + 36);
            int nameWidth = UI.width(g, names[i]);

            // The rank: drones, fighters or elites, placed just after the name
            String[] ranks = {"DRONE", "DRONE", "FIGHTER", "FIGHTER", "FIGHTER", "ELITE", "ELITE"};
            Color[] rankColours = {UI.GREEN, UI.GREEN, UI.ORANGE, UI.ORANGE, UI.ORANGE, UI.VIOLET, UI.VIOLET};
            g.setFont(UI.bold(9f));
            g.setColor(rankColours[i]);
            g.drawString(ranks[i], x + 66 + nameWidth + 8, y + 36);

            g.setFont(UI.plain(12f));
            g.setColor(UI.alpha(UI.TEXT, 210));
            paragraph(g, notes[i], x + 66, y + 54, 150, 16);
        }

        g.setColor(UI.alpha(Color.WHITE, 26));
        g.fillRect(64, 352, 672, 1);

        // Hazards and bosses
        Graphics2D rg = (Graphics2D) g.create();
        rg.translate(92, 394);
        sampleRock.draw(rg);
        rg.dispose();

        drawFireball(g, 92, 472);

        g.setFont(UI.bold(14f));
        g.setColor(Color.WHITE);
        g.drawString("Asteroids", 130, 388);
        g.drawString("Meteors", 130, 466);

        g.setFont(UI.plain(12f));
        g.setColor(UI.alpha(UI.TEXT, 210));
        paragraph(g, "Big rocks break into smaller ones. Shoot them for credits.", 130, 406, 210, 16);
        paragraph(g, "Too hot to destroy. A red warning shows where they will strike.", 130, 484, 210, 16);

        iconBadge(g, UI.Icon.SKULL, 400, 394, 20, UI.RED);
        iconBadge(g, UI.Icon.TARGET, 400, 470, 20, UI.CYAN);

        g.setFont(UI.bold(14f));
        g.setColor(Color.WHITE);
        g.drawString("Bosses", 432, 388);
        g.drawString("Smart aliens", 432, 466);

        g.setFont(UI.plain(12f));
        g.setColor(UI.alpha(UI.TEXT, 210));
        paragraph(g, "Every boss has its own special move. Watch for the warning, then get out of the way.",
                  432, 406, 290, 16);
        paragraph(g, "In hardcore, aliens with glowing cyan eyes predict your shots and dodge. Later bosses bring guardians that block your fire.",
                  432, 484, 290, 16);
    }

    private void drawFireball(Graphics2D g, int x, int y) {

        for (int i = 8; i >= 1; i--) {
            int r = 8 - i / 2;
            g.setColor(new Color(255, 120 + i * 10, 40, 140 - i * 14));
            UI.pixelOval(g, x + i * 5 - r, y - i * 2 - r, r * 2, r * 2, true);
        }

        g.setPaint(new RadialGradientPaint(new Point2D.Float(x, y), 18f, new float[]{0f, 0.4f, 1f},
            new Color[]{new Color(255, 248, 220), new Color(255, 150, 50, 200), new Color(255, 70, 20, 0)}));
        UI.pixelOval(g, x - 18, y - 18, 36, 36, true);
    }

    private void drawHelpShip(Graphics2D g) {

        helpHeading(g, "Upgrades", 64, 154);

        UI.Icon[] icons = TRACK_ICONS;
        String[] text = {
            "Cannons: new guns, from plasma to homing comets.",
            "Ammo core: a bigger magazine, faster reloads.",
            "Engines make your ship faster.",
            "Hull armor: an extra life every mission.",
            "Targeting: some shots are critical hits (x2).",
            "Tractor beam: pulls pickups to your ship."
        };

        g.setFont(UI.plain(12f));

        for (int i = 0; i < icons.length; i++) {
            int y = 180 + i * 24;
            UI.icon(g, icons[i], 76, y - 4, 16, UI.CYAN);
            g.setColor(UI.TEXT);
            paragraph(g, text[i], 96, y, 290, 15);
        }

        g.setColor(UI.alpha(UI.VIOLET, 220));
        g.setFont(UI.bold(12f));
        g.drawString("MK II", 64, 330);
        g.setFont(UI.plain(12f));
        g.setColor(UI.TEXT);
        paragraph(g, "When an upgrade is maxed out, its second phase unlocks: stronger bullets, faster firing, "
                   + "a boost dash, nano-repair, bigger crits, or salvage (more credits).", 108, 330, 280, 15);

        g.setFont(UI.plain(12f));
        g.setColor(UI.MUTED);
        paragraph(g, "Changed your mind? In the hangar, Z undoes your last purchase, and Sell refunds 70% of "
                   + "an upgrade's price.", 64, 384, 330, 15);

        helpHeading(g, "Full power", 64, 436);

        g.setFont(UI.plain(12f));
        g.setColor(UI.TEXT);
        paragraph(g, "Max out Cannons, Ammo core, Engines and Hull armor to unlock Q (a nova blast that burns "
                   + "enemy shots and hurts every alien on screen) and E (overdrive: rapid fire and no damage "
                   + "for six seconds; at level 10, Overdrive+ lasts eight, leaves a trail of fire, and each kill "
                   + "recharges it a second sooner). A maxed cannon also fires a laser cannon.", 64, 456, 330, 15);

        // Ship damage
        helpHeading(g, "Ship damage", 430, 154);

        g.setFont(UI.plain(12f));
        g.setColor(UI.TEXT);
        paragraph(g, "Parts wear out with use and get damaged when you are hit.", 430, 176, 300, 15);

        UI.Icon[] partIcons = {UI.Icon.CANNON, UI.Icon.AMMO, UI.Icon.ENGINE};
        String[] damage = {
            "Cannons: slower fire, then misfires",
            "Ammo feed: slower reloads",
            "Engines: a slower ship, no boost"
        };

        for (int i = 0; i < 3; i++) {
            int y = 214 + i * 22;
            UI.icon(g, partIcons[i], 440, y - 4, 13, UI.ORANGE);
            g.setColor(UI.TEXT);
            g.drawString(damage[i], 456, y);
        }

        g.setColor(UI.MUTED);
        paragraph(g, "Fix them with a repair kit, green repair pickups, the repair bay between missions, "
                   + "or Hull MK II.", 430, 290, 300, 15);

        // Quick shop
        helpHeading(g, "Quick shop", 430, 348);
        g.setFont(UI.bold(10f));
        g.setColor(UI.MUTED);
        g.drawString("Restock", 660, 348);          // after buying one, how long until the next
        UI.right(g, "Cost", 730, 348);

        UI.Icon[] shopIcons = {UI.Icon.BOLT, UI.Icon.SHIELD, UI.Icon.WRENCH, UI.Icon.AMMO, UI.Icon.SHIP};
        String[] shopText = {"Rapid fire, unlimited ammo", "Shield blocks one hit", "Repair kit, +1 life and parts",
                             "Ammo refill", "Ally wingman. Can't be repaired."};

        for (int i = 0; i < shopText.length; i++) {
            int y = 358 + i * 26;
            UI.keycap(g, String.valueOf(i + 1), 430, y);
            UI.icon(g, shopIcons[i], 474, y + 11, 14, (i == 4) ? UI.MAGENTA : UI.GOLD);
            g.setFont(UI.plain(12f));
            g.setColor(UI.TEXT);
            g.drawString(shopText[i], 490, y + 16);
            UI.icon(g, UI.Icon.CLOCK, 668, y + 11, 10, UI.MUTED);
            g.setFont(UI.bold(11f));
            g.setColor(UI.MUTED);
            g.drawString(QuickShop.QUICK_COOLDOWNS[i] + "s", 676, y + 16);
            g.setFont(UI.bold(12f));
            g.setColor(UI.GOLD);
            UI.right(g, String.valueOf(QuickShop.QUICK_COSTS[i]), 730, y + 16);
        }

        g.setFont(UI.plain(11f));
        g.setColor(UI.MUTED);
        paragraph(g, "Shields and repair kits cost more each time. Violet laser orbs drop from aliens: "
                   + "a 10-second beam that pierces everything.", 430, 504, 330, 14);
    }

    /** Solar flares: the kinds of star, what they shut down, and how to stay safe and get going again. */
    private void drawHelpFlares(Graphics2D g) {

        helpHeading(g, "Solar flares", 64, 154);

        g.setFont(UI.plain(12f));
        g.setColor(UI.TEXT);
        paragraph(g, "In every mode, stars flare up during battles. A warning shows the star and what it will "
                   + "hit. Then a wave of light sweeps the screen, and the systems it reaches shut down for a while.",
                  64, 176, 330, 15);

        // The kinds of star, coolest first
        g.setFont(UI.bold(10f));
        g.setColor(UI.MUTED);
        g.drawString("Star", 64, 252);
        g.drawString("Shuts down", 200, 252);
        UI.right(g, "Offline", 350, 252);
        UI.right(g, "Damage", 398, 252);

        SolarFlare.Star[] stars = SolarFlare.Star.values();
        for (int i = 0; i < stars.length; i++) {
            SolarFlare.Star star = stars[i];
            int y = 276 + i * 28;
            SolarFlare.drawStarIcon(g, star, 74, y - 4, 7);
            g.setFont(UI.bold(12f));
            g.setColor(star.color);
            g.drawString(star.title + " (" + star.spectral + ")", 90, y);
            g.setFont(UI.plain(12f));
            g.setColor(UI.TEXT);
            g.drawString(star.hitsText(), 200, y);
            UI.right(g, star.outageSeconds + "s", 350, y);
            g.setColor(star.damages() ? UI.ORANGE : UI.MUTED);
            UI.right(g, star.damages() ? "-" + (int) star.damage + "%" : "None", 398, y);
        }

        g.setFont(UI.plain(11f));
        g.setColor(UI.MUTED);
        paragraph(g, "Cool stars flare most often. Hotter ones come later in Adventure and Expedition, on harder "
                   + "Level difficulties, and all through Hardcore.", 64, 432, 330, 14);

        // What shuts down
        helpHeading(g, "What shuts down", 430, 154);

        UI.Icon[] partIcons = {UI.Icon.CANNON, UI.Icon.AMMO, UI.Icon.ENGINE};
        String[] down = {"Cannons: the guns can't fire", "Ammo feed: no reloading", "Engines: the ship drifts, no boost"};

        g.setFont(UI.plain(12f));
        for (int i = 0; i < down.length; i++) {
            int y = 180 + i * 22;
            UI.icon(g, partIcons[i], 440, y - 4, 13, UI.ORANGE);
            g.setColor(UI.TEXT);
            g.drawString(down[i], 456, y);
        }

        // Staying safe, and getting going again
        helpHeading(g, "Staying safe", 430, 270);

        UI.Icon[] icons = {UI.Icon.SHIELD, UI.Icon.ENGINE, UI.Icon.WRENCH, UI.Icon.ARMOR, UI.Icon.ARMOR};
        Color[] colors = {UI.GOLD, UI.CYAN, UI.GREEN, UI.CYAN, UI.VIOLET};
        String[] safe = {
            "A shield soaks up the flare, then breaks.",
            "Boost dash or overdrive: fly through the wave unharmed.",
            "A repair kit (3) or a green repair pickup reboots everything at once.",
            "Hull armor level 2: auto-repair, systems reboot twice as fast.",
            "Hull MK II: fast auto-repair, four times as fast."
        };

        for (int i = 0; i < safe.length; i++) {
            int y = 296 + i * 36;
            UI.icon(g, icons[i], 440, y - 4, 13, colors[i]);
            g.setFont(UI.plain(12f));
            g.setColor(UI.TEXT);
            paragraph(g, safe[i], 456, y, 284, 15);
        }

        g.setFont(UI.plain(11f));
        g.setColor(UI.MUTED);
        paragraph(g, "Otherwise each system comes back by itself when its timer runs out.", 430, 486, 310, 14);
    }

    /** Nebulae: the four kinds of cloud, and what each does while your ship is inside it. */
    private void drawHelpNebulae(Graphics2D g) {

        helpHeading(g, "Nebulae", 64, 154);

        g.setFont(UI.plain(12f));
        g.setColor(UI.TEXT);
        paragraph(g, "Clouds of gas and dust drift slowly across battles in every mode. Each kind does something "
                   + "while your ship is inside it, so fly in when it helps and keep out when it doesn't. A notice "
                   + "above the quick shop says which kind is passing, and aliens inside a cloud are harder to see.",
                  64, 176, 672, 15);

        Nebula.Kind[] kinds = Nebula.Kind.values();
        for (int i = 0; i < kinds.length; i++) {

            Nebula.Kind kind = kinds[i];
            int y = 238 + i * 72;

            g.setColor(new Color(255, 255, 255, 10));
            g.fillRect(56, y - 6, 688, 64);
            g.drawImage(Nebula.sample(kind), 64, y - 2, 96, 56, null);

            Color c = UI.mix(kind.color, kind.glow, 0.4);
            g.setFont(UI.bold(14f));
            g.setColor(c);
            g.drawString(kind.title, 176, y + 14);
            int tw = UI.width(g, kind.title);
            g.setFont(UI.plain(11f));
            g.setColor(UI.MUTED);
            g.drawString(kind.type, 184 + tw, y + 14);

            g.setFont(UI.plain(12f));
            g.setColor(UI.GREEN);
            g.drawString("+", 176, y + 33);
            g.setColor(UI.TEXT);
            g.drawString(kind.good, 190, y + 33);
            if (kind.bad != null) {
                g.setColor(UI.RED);
                g.drawString("-", 177, y + 50);
                g.setColor(UI.TEXT);
                g.drawString(kind.bad, 190, y + 50);
            }
        }
    }
}
