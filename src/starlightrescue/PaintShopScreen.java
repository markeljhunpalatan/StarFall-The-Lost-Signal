package starlightrescue;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

/**
 * The paint shop's screen (see PaintShop): the ship on a stand on the left, wearing what
 * you point at, firing now and then to show its shots; the slot tabs and the item cards on
 * the right.
 */
final class PaintShopScreen extends Screen {

    // The shots the preview ship fires, to show their colour: x, y
    private final List<double[]> shots = new ArrayList<>();
    private int lastFrame = -1;

    PaintShopScreen(Screens screens) {
        super(screens);
    }

    @Override
    void draw(Graphics2D g) {

        PaintShop shop = game.paintShop;
        Upgrades ship = game.hangar;

        heading(g, "Paint shop", "Make the " + game.shipName() + " ship your own. Each ship keeps its own paint job.", 50);
        walletChip(g, 620, 22, 150, 36, 15f);

        // What is being looked at is tried on the ship in the preview
        Paint looking = shop.looking(game.pointerX, game.pointerY);
        game.previewPlayer.setLoadout(ship);
        game.previewPlayer.tryOn(looking);

        drawStand(g, ship, looking);
        drawTabs(g, shop);
        drawCards(g, shop, ship);

        if (shop.messageTimer > 0) {
            g.setFont(UI.bold(12f));
            g.setColor(UI.alpha(shop.messageGood ? UI.GREEN : UI.RED, Math.min(255, shop.messageTimer * 6)));
            UI.center(g, shop.message, 559, 524);
        } else {
            g.setFont(UI.plain(11f));
            g.setColor(UI.MUTED);
            UI.center(g, "Point at a card to try it on  ·  click (or ENTER) to buy or fit  ·  1-4 change tab", 559, 524);
        }

        UI.button(g, Layout.HELP_BACK_BUTTON, "BACK", UI.VIOLET, hover(Layout.HELP_BACK_BUTTON), true, game.frame);
    }

    /** The ship on its stand, under a spotlight, firing now and then. */
    private void drawStand(Graphics2D g, Upgrades ship, Paint looking) {

        Rectangle r = Layout.PAINT_STAND;
        UI.glass(g, r.x, r.y, r.width, r.height, 18, UI.CYAN);

        // Spotlight and the stand's rings
        int cx = r.x + r.width / 2;
        int cy = r.y + 170;
        for (int i = 5; i >= 1; i--) {
            g.setColor(new Color(80, 160, 255, 10));
            g.fillOval(cx - 40 * i, cy - 14 * i, 80 * i, 28 * i);
        }
        g.setColor(new Color(110, 200, 255, 60));
        g.setStroke(new BasicStroke(2f));
        g.drawOval(cx - 110, cy + 34, 220, 30);
        g.drawOval(cx - 80, cy + 40, 160, 18);
        g.setStroke(new BasicStroke(1f));

        // The ship (it bobs and its engines run), and its shots
        Player p = game.previewPlayer;
        Rectangle b = p.getBounds();
        if (lastFrame != game.frame) {
            lastFrame = game.frame;
            if (game.frame % 34 == 0) {
                shots.add(new double[]{cx + b.width / 2.0 + 6, cy + 2});
            }
            for (double[] s : shots) {
                s[0] += 7;
            }
            shots.removeIf(s -> s[0] > r.x + r.width - 14);
        }
        Graphics2D sg = (Graphics2D) g.create();
        sg.clipRect(r.x + 4, r.y + 4, r.width - 8, r.height - 8);
        Color bolt = WeaponArt.boltColor(p.getShotHue());
        for (double[] s : shots) {
            sg.setColor(UI.alpha(bolt, 90));
            sg.fillRoundRect((int) s[0] - 16, (int) s[1] - 4, 30, 8, 8, 8);
            sg.setColor(bolt);
            sg.fillRoundRect((int) s[0] - 10, (int) s[1] - 2, 20, 4, 4, 4);
            sg.setColor(Color.WHITE);
            sg.fillRoundRect((int) s[0] - 4, (int) s[1] - 1, 8, 2, 2, 2);
        }
        Graphics2D big = (Graphics2D) g.create();
        big.clipRect(r.x + 4, r.y + 4, r.width - 8, r.height - 8);
        big.translate(cx, cy);
        big.scale(1.6, 1.6);
        big.translate(-(b.x + b.width / 2.0), -(b.y + b.height / 2.0));
        p.draw(big);
        big.dispose();
        sg.dispose();

        // What is fitted, slot by slot (the one being tried on is marked)
        int y = r.y + 270;
        g.setFont(UI.bold(10.5f));
        g.setColor(UI.CYAN);
        UI.trackedLeft(g, "FITTED", r.x + 20, y, 1.5f);
        y += 20;
        for (Paint.Slot slot : Paint.Slot.values()) {
            Paint fitted = ship.livery.fitted(slot);
            boolean trying = looking.slot == slot && looking != fitted;
            g.setFont(UI.plain(11.5f));
            g.setColor(UI.MUTED);
            g.drawString(slot.title, r.x + 20, y);
            g.setFont(UI.bold(11.5f));
            g.setColor(trying ? UI.GOLD : UI.TEXT);
            UI.right(g, trying ? "trying " + looking.title : fitted.title, r.x + r.width - 20, y);
            y += 20;
        }
        g.setFont(UI.plain(10.5f));
        g.setColor(UI.MUTED);
        UI.center(g, ship.livery.ownedCount() + " of " + (Paint.values().length - Paint.Slot.values().length) + " items owned", cx, r.y + r.height - 14);
    }

    private void drawTabs(Graphics2D g, PaintShop shop) {
        Paint.Slot[] slots = Paint.Slot.values();
        for (int i = 0; i < slots.length; i++) {
            pillTab(g, Layout.PAINT_TABS[i], (i + 1) + "  " + slots[i].title, UI.GOLD, shop.slot == slots[i], 11f);
        }
    }

    /** One card per item: its swatch, its name, and whether it is fitted, owned, for sale or a bounty reward. */
    private void drawCards(Graphics2D g, PaintShop shop, Upgrades ship) {

        List<Paint> items = shop.items();
        int mouseCard = shop.cardAt(game.pointerX, game.pointerY);

        for (int i = 0; i < items.size(); i++) {

            Paint p = items.get(i);
            Rectangle r = Layout.paintCard(i);
            boolean fitted = ship.livery.fitted(p.slot) == p;
            boolean owned = ship.livery.owns(p);
            boolean picked = (mouseCard == i) || (mouseCard < 0 && shop.cursor == i);
            Color accent = fitted ? UI.GREEN : (p.isBountyOnly() && !owned ? UI.MAGENTA : (owned ? UI.CYAN : UI.GOLD));

            if (picked) {
                g.setColor(UI.alpha(accent, 40));
                UI.pixelFill(g, r.x - 3, r.y - 3, r.width + 6, r.height + 6, 18);
            }
            UI.glass(g, r.x, r.y, r.width, r.height, 14, picked ? accent : UI.mix(accent, UI.DARK, 0.55));

            swatch(g, p, r.x + 26, r.y + 30);

            g.setFont(UI.bold(12f));
            g.setColor(Color.WHITE);
            UI.fit(g, p.title, true, 12f, r.width - 58);
            g.drawString(p.title, r.x + 50, r.y + 26);

            String status;
            Color statusColour;
            if (fitted) {
                status = "FITTED";
                statusColour = UI.GREEN;
            } else if (owned) {
                status = "OWNED: FIT IT";
                statusColour = UI.CYAN;
            } else if (p.isBountyOnly()) {
                status = "BOUNTY";
                statusColour = UI.MAGENTA;
            } else {
                status = fmt(p.price);
                statusColour = ship.getCredits() >= p.price ? UI.GOLD : UI.RED;
            }
            g.setFont(UI.bold(10f));
            g.setColor(statusColour);
            if (!owned && !p.isBountyOnly()) {
                UI.icon(g, UI.Icon.COIN, r.x + 56, r.y + 43, 10, UI.GOLD);
                g.drawString(status, r.x + 64, r.y + 47);
            } else {
                if (p.isBountyOnly() && !owned) {
                    UI.icon(g, UI.Icon.STAR, r.x + 56, r.y + 43, 10, UI.MAGENTA);
                    g.drawString(status, r.x + 64, r.y + 47);
                } else {
                    g.drawString(status, r.x + 50, r.y + 47);
                }
            }

            g.setFont(UI.plain(9.5f));
            g.setColor(UI.MUTED);
            g.drawString(note(p), r.x + 10, r.y + r.height - 10);
        }
    }

    /** A few words under each card. */
    private static String note(Paint p) {
        switch (p.slot) {
            case HULL:  return p.isFactory() ? "The class's own colours" : "Shots and trail follow it";
            case FLAME: return p.isFactory() ? "The engine's own flame" : "Recolours the exhaust";
            case SHOTS: return p.isFactory() ? "Shots match the hull" : "Every gun fires in it";
            default:    return p.isFactory() ? "A clean hull" : "Painted on the hull";
        }
    }

    /** A swatch of the item: a ball of the colour, or the decal's emblem. */
    private void swatch(Graphics2D g, Paint p, int cx, int cy) {

        if (p.slot == Paint.Slot.DECAL) {
            g.setColor(new Color(30, 34, 54));
            UI.pixelOval(g, cx - 17, cy - 17, 34, 34, true);
            String[] art = DecalArt.emblem(p);
            if (art != null) {
                int size = 3;
                DecalArt.draw(g, art, cx - art[0].length() * size / 2, cy - art.length * size / 2, size, DecalArt.colour(p));
            } else {
                g.setColor(UI.MUTED);
                g.setStroke(new BasicStroke(2f));
                g.drawLine(cx - 8, cy + 8, cx + 8, cy - 8);
                g.setStroke(new BasicStroke(1f));
            }
            return;
        }

        int r = 16;
        switch (p.style) {
            case RAINBOW: {
                Color[] colours = new Color[7];
                float[] stops = new float[7];
                for (int i = 0; i < 7; i++) {
                    colours[i] = Color.getHSBColor(i / 7f, 0.75f, 1f);
                    stops[i] = i / 6f;
                }
                g.setPaint(new LinearGradientPaint(new Point2D.Double(cx - r, cy - r), new Point2D.Double(cx + r, cy + r), stops, colours));
                break;
            }
            case GOLD:
                g.setPaint(new GradientPaint(cx - r, cy - r, new Color(255, 236, 150), cx + r, cy + r, new Color(176, 116, 24)));
                break;
            case DARK:
                g.setPaint(new GradientPaint(cx - r, cy - r, new Color(90, 96, 110), cx + r, cy + r, new Color(20, 22, 30)));
                break;
            case WHITE:
                g.setPaint(new GradientPaint(cx - r, cy - r, Color.WHITE, cx + r, cy + r, Color.getHSBColor(p.hue, 0.25f, 0.8f)));
                break;
            case HUE:
                g.setPaint(new GradientPaint(cx - r, cy - r, Color.getHSBColor(p.hue, 0.45f, 1f), cx + r, cy + r, Color.getHSBColor(p.hue, 0.9f, 0.55f)));
                break;
            default:
                // The factory look: the ship's own colours, shown as a split ball
                g.setPaint(new GradientPaint(cx - r, cy, new Color(120, 130, 160), cx + r, cy, new Color(60, 70, 100)));
                break;
        }
        UI.pixelOval(g, cx - r, cy - r, r * 2, r * 2, true);
        g.setStroke(new BasicStroke(1.5f));
        g.setColor(new Color(255, 255, 255, 120));
        UI.pixelOval(g, cx - r, cy - r, r * 2, r * 2, false);
        g.setStroke(new BasicStroke(1f));
        if (p.isFactory()) {
            g.setFont(UI.bold(9f));
            g.setColor(Color.WHITE);
            UI.center(g, "STD", cx, cy + 3);
        }
    }
}
