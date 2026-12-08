package starlightrescue;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.LinearGradientPaint;
import java.awt.Paint;
import java.awt.Polygon;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The look of the whole game in one place: colours, fonts and the little
 * drawing helpers (panels, buttons, bars, icons) that every screen uses.
 *
 * Everything is drawn in chunky pixels to match the pixel-art ships, aliens and
 * bosses: the pixel font (PixelFont), stepped corners instead of round ones,
 * colours in bands instead of smooth gradients, and icons painted on a pixel grid.
 *
 * Want a different colour scheme? Change the colours at the top of this file.
 */
final class UI {

    private UI() { }

    // ---------------------------------------------------------------
    // PALETTE
    // ---------------------------------------------------------------
    static final Color CYAN = new Color(0, 224, 255);
    static final Color BLUE = new Color(80, 140, 255);
    static final Color VIOLET = new Color(150, 105, 255);
    static final Color MAGENTA = new Color(255, 75, 175);
    static final Color GOLD = new Color(255, 207, 72);
    static final Color GREEN = new Color(72, 236, 152);
    static final Color RED = new Color(255, 88, 108);
    static final Color ORANGE = new Color(255, 152, 62);
    static final Color TEXT = new Color(236, 241, 255);
    static final Color MUTED = new Color(138, 153, 190);
    static final Color DARK = new Color(8, 12, 30);

    // ---------------------------------------------------------------
    // FONTS (uses a modern font if the computer has one)
    // ---------------------------------------------------------------
    private static String family;
    private static final Map<Integer, Font> FONTS = new HashMap<>();

    private static synchronized String family() {

        if (family == null) {

            family = Font.SANS_SERIF;

            try {
                Set<String> installed = new HashSet<>(Arrays.asList(
                    GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));

                for (String wanted : new String[]{"Segoe UI", "SF Pro Display", "Helvetica Neue",
                                                  "Inter", "Roboto", "Ubuntu", "Arial"}) {
                    if (installed.contains(wanted)) {
                        family = wanted;
                        break;
                    }
                }
            } catch (Throwable ignored) {
                // keep the default
            }
        }

        return family;
    }

    /**
     * The font at a size. Text uses the game's pixel font, at a size close to the one
     * asked for that keeps its pixels crisp: 10 (one screen pixel per font pixel) for
     * small text, 15, 20, then steps of 10. (Bold and plain are the same pixel font.)
     */
    static synchronized Font font(boolean bold, float size) {

        int key = (int) (size * 10) + (bold ? 100000 : 0);
        Font font = FONTS.get(key);

        if (font == null) {
            Font pixel = PixelFont.get();
            if (pixel != null) {
                font = pixel.deriveFont(pixelSize(size));
            } else {
                font = new Font(family(), bold ? Font.BOLD : Font.PLAIN, 12).deriveFont(size);
            }
            FONTS.put(key, font);
        }

        return font;
    }

    /** The pixel font size used for a wanted size. */
    static float pixelSize(float size) {

        if (size < 13.5f) {
            return 10f;
        }
        if (size < 16f) {
            return 15f;
        }
        if (size < 25f) {
            return 20f;
        }
        return Math.round(size / 10f) * 10f;
    }

    /** How many screen pixels one pixel of the current font is. */
    static int fontPixel(Graphics2D g) {
        return Math.max(1, Math.round(g.getFont().getSize2D() / 10f));
    }

    static Font bold(float size) {
        return font(true, size);
    }

    static Font plain(float size) {
        return font(false, size);
    }

    // ---------------------------------------------------------------
    // COLOUR HELPERS
    // ---------------------------------------------------------------
    static Color alpha(Color c, int a) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, a)));
    }

    static Color mix(Color a, Color b, double t) {

        t = Math.max(0, Math.min(1, t));

        return new Color(
            (int) (a.getRed() + (b.getRed() - a.getRed()) * t),
            (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * t),
            (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }

    // ---------------------------------------------------------------
    // TEXT
    // ---------------------------------------------------------------
    static int width(Graphics2D g, String s) {
        return g.getFontMetrics().stringWidth(s);
    }

    static void center(Graphics2D g, String s, int cx, int y) {
        g.drawString(s, cx - width(g, s) / 2, y);
    }

    static void right(Graphics2D g, String s, int rx, int y) {
        g.drawString(s, rx - width(g, s), y);
    }

    /** Text with a soft dark shadow so it stays readable on any background. */
    static void shadow(Graphics2D g, String s, int x, int y, Color c) {

        g.setColor(new Color(0, 0, 0, 150));
        g.drawString(s, x + 1, y + 2);
        g.setColor(c);
        g.drawString(s, x, y);
    }

    static void centerShadow(Graphics2D g, String s, int cx, int y, Color c) {
        shadow(g, s, cx - width(g, s) / 2, y, c);
    }

    /** Shrinks the font until the text fits inside maxWidth. */
    static void fit(Graphics2D g, String s, boolean bold, float size, int maxWidth) {

        g.setFont(font(bold, size));

        while (size > 9 && width(g, s) > maxWidth) {
            size -= 1;
            g.setFont(font(bold, size));
        }
    }

    static int trackedWidth(Graphics2D g, String s, float tracking) {

        FontMetrics fm = g.getFontMetrics();
        float total = 0;

        for (int i = 0; i < s.length(); i++) {
            total += fm.charWidth(s.charAt(i)) + (i < s.length() - 1 ? tracking : 0);
        }

        return Math.round(total);
    }

    /**
     * Letter-spaced title text centred on cx, coloured from top to bottom in bands, with a
     * pixel drop shadow. With a glow, it also gets a dark pixel outline so it stands out.
     */
    static void title(Graphics2D g, String s, int cx, int baseline, float tracking,
                      Color top, Color bottom, int glowRadius) {

        FontMetrics fm = g.getFontMetrics();
        int track = Math.round(tracking);
        int px = fontPixel(g);
        int x0 = cx - trackedWidth(g, s, track) / 2;
        Paint fill = bands(baseline - 7 * px, baseline, top, bottom, 4);
        Color edge = alpha(mix(bottom, DARK, 0.8), Math.min(230, bottom.getAlpha()));
        Color shade = new Color(0, 0, 0, Math.min(170, top.getAlpha()));

        int x = x0;
        for (int i = 0; i < s.length(); i++) {
            String ch = String.valueOf(s.charAt(i));
            if (glowRadius > 0) {
                g.setColor(edge);
                g.drawString(ch, x - px, baseline);
                g.drawString(ch, x + px, baseline);
                g.drawString(ch, x, baseline - px);
                g.drawString(ch, x, baseline + px);
                g.drawString(ch, x + px, baseline + 2 * px);
            }
            g.setColor(shade);
            g.drawString(ch, x, baseline + px);
            x += fm.charWidth(s.charAt(i)) + track;
        }

        x = x0;
        g.setPaint(fill);
        for (int i = 0; i < s.length(); i++) {
            g.drawString(String.valueOf(s.charAt(i)), x, baseline);
            x += fm.charWidth(s.charAt(i)) + track;
        }
    }

    /** A top-to-bottom colour change in a few flat bands (the pixel-art way to shade). */
    static Paint bands(int y0, int y1, Color top, Color bottom, int count) {

        if (y1 <= y0 + 1 || count < 2) {
            return top;
        }

        float[] at = new float[count * 2];
        Color[] colors = new Color[count * 2];
        for (int i = 0; i < count; i++) {
            Color c = mixAlpha(top, bottom, i / (double) (count - 1));
            at[i * 2] = i / (float) count;
            at[i * 2 + 1] = (i + 1) / (float) count - (i == count - 1 ? 0f : 0.0005f);
            colors[i * 2] = c;
            colors[i * 2 + 1] = c;
        }
        return new LinearGradientPaint(0, y0, 0, y1, at, colors);
    }

    /** Like mix, but blends the transparency too. */
    static Color mixAlpha(Color a, Color b, double t) {

        t = Math.max(0, Math.min(1, t));
        return new Color(
            (int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
            (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
            (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t),
            (int) Math.round(a.getAlpha() + (b.getAlpha() - a.getAlpha()) * t));
    }

    /** Plain letter-spaced text, centred. */
    static void tracked(Graphics2D g, String s, int cx, int baseline, float tracking) {
        trackedLeft(g, s, cx - trackedWidth(g, s, Math.round(tracking)) / 2, baseline, tracking);
    }

    /** Letter-spaced text starting at x. */
    static void trackedLeft(Graphics2D g, String s, int x, int baseline, float tracking) {

        FontMetrics fm = g.getFontMetrics();
        int track = Math.round(tracking);
        int cx = x;

        for (int i = 0; i < s.length(); i++) {
            g.drawString(String.valueOf(s.charAt(i)), cx, baseline);
            cx += fm.charWidth(s.charAt(i)) + track;
        }
    }

    // ---------------------------------------------------------------
    // PANELS, BUTTONS AND BARS
    // ---------------------------------------------------------------

    /** One UI pixel is this many screen pixels (about as chunky as the aliens' pixels). */
    static final int P = 2;

    /** How many pixel steps a corner gets, for what used to be a rounded corner this big. */
    static int steps(int arc, int w, int h) {

        int s = (arc <= 4) ? 0 : (arc <= 10) ? 1 : (arc <= 20) ? 2 : 3;
        return Math.max(0, Math.min(s, (Math.min(w, h) - 1) / (2 * P)));
    }

    /** A rectangle whose corners are cut in pixel steps (the pixel-art version of a rounded corner). */
    static Polygon pixelShape(int x, int y, int w, int h, int steps) {

        Polygon p = new Polygon();
        int s = steps;
        p.addPoint(x + s * P, y);
        for (int i = 0; i < s; i++) {
            int a = (s - i) * P;
            p.addPoint(x + w - a, y + i * P);
            p.addPoint(x + w - a, y + (i + 1) * P);
        }
        p.addPoint(x + w, y + s * P);
        p.addPoint(x + w, y + h - s * P);
        for (int i = 0; i < s; i++) {
            int a = (i + 1) * P;
            p.addPoint(x + w - a, y + h - (s - i) * P);
            p.addPoint(x + w - a, y + h - (s - i - 1) * P);
        }
        p.addPoint(x + s * P, y + h);
        for (int i = 0; i < s; i++) {
            int a = (s - i) * P;
            p.addPoint(x + a, y + h - i * P);
            p.addPoint(x + a, y + h - (i + 1) * P);
        }
        p.addPoint(x, y + h - s * P);
        p.addPoint(x, y + s * P);
        for (int i = 0; i < s; i++) {
            int a = (i + 1) * P;
            p.addPoint(x + a, y + (s - i) * P);
            p.addPoint(x + a, y + (s - i - 1) * P);
        }
        return p;
    }

    /** Fills a pixel-cornered rectangle (in place of fillRoundRect). A gradient paint is drawn in flat bands. */
    static void pixelFill(Graphics2D g, int x, int y, int w, int h, int arc) {

        if (w > 0 && h > 0) {
            fillShape(g, pixelShape(x, y, w, h, steps(arc, w, h)));
        }
    }

    /** The edge of a pixel-cornered rectangle (in place of drawRoundRect), as thick as the current line. */
    static void pixelDraw(Graphics2D g, int x, int y, int w, int h, int arc) {

        float width = (g.getStroke() instanceof BasicStroke) ? ((BasicStroke) g.getStroke()).getLineWidth() : 1f;
        pixelEdge(g, x, y, w, h, steps(arc, w, h), Math.max(1, Math.round(width)));
    }

    /** A pixel-cornered frame "thickness" pixels wide, just inside x, y, w, h. */
    static void pixelEdge(Graphics2D g, int x, int y, int w, int h, int steps, int thickness) {

        if (w <= 0 || h <= 0) {
            return;
        }
        Area edge = new Area(pixelShape(x, y, w, h, steps));
        if (w > thickness * 2 && h > thickness * 2) {
            edge.subtract(new Area(pixelShape(x + thickness, y + thickness, w - thickness * 2, h - thickness * 2, steps)));
        }
        fillShape(g, edge);
    }

    /**
     * An oval in pixel steps (in place of fillOval and drawOval). Bigger ones are built
     * from rows two pixels tall; small ones from single pixels, so they stay round.
     * The whole oval is one shape, so a gradient is only set up once, and its edges
     * are straight and on whole pixels, so it comes out sharp.
     */
    static void pixelOval(Graphics2D g, int x, int y, int w, int h, boolean fill) {

        if (w <= 0 || h <= 0) {
            return;
        }

        if (w <= 3 || h <= 3) {
            g.fillRect(x, y, w, h);
            return;
        }

        int u = (w >= 12 && h >= 12) ? P : 1;
        int t = 1;
        if (!fill && g.getStroke() instanceof BasicStroke) {
            t = Math.max(1, Math.round(((BasicStroke) g.getStroke()).getLineWidth()));
        }
        t = Math.max(t, u);

        // Only the rows that can be seen (a planet's edge can be a huge oval, mostly off the screen)
        int first = 0;
        int last = h;
        Rectangle clip = g.getClipBounds();
        if (clip != null) {
            first = Math.max(0, Math.floorDiv(clip.y - y, u) * u);
            last = Math.min(h, clip.y + clip.height - y + u);
        }
        if (first >= last) {
            return;
        }

        Path2D.Float shape = new Path2D.Float(Path2D.WIND_EVEN_ODD);
        ovalRows(shape, x + w / 2.0, y, w / 2.0, h / 2.0, 0, u, first, last);
        if (!fill && w > 2 * t && h > 2 * t) {
            ovalRows(shape, x + w / 2.0, y, w / 2.0 - t, h / 2.0 - t, t, u, first, last);
        }

        g.fill(shape);
    }

    /**
     * Adds an oval in pixel rows to a path, as one outline: down its left side, then back
     * up its right side. "inset" moves its top and bottom in (for the hole in a frame).
     */
    private static void ovalRows(Path2D.Float path, double cx, int y, double rx, double ry,
                                 int inset, int u, int first, int last) {

        int h = (int) Math.round(ry * 2) + inset * 2;
        List<int[]> rows = new ArrayList<>();                 // top, bottom, left, right
        for (int row = first; row < Math.min(last, h); row += u) {
            int rh = Math.min(u, h - row);
            double yc = row + rh / 2.0 - (ry + inset);
            double half = span(rx, ry, yc, u);
            if (half > 0) {
                rows.add(new int[]{y + row, y + row + rh, (int) Math.round(cx - half), (int) Math.round(cx + half)});
            }
        }
        if (rows.isEmpty()) {
            return;
        }

        int[] top = rows.get(0);
        path.moveTo(top[2], top[0]);
        for (int[] r : rows) {
            path.lineTo(r[2], r[0]);
            path.lineTo(r[2], r[1]);
        }
        for (int i = rows.size() - 1; i >= 0; i--) {
            int[] r = rows.get(i);
            path.lineTo(r[3], r[1]);
            path.lineTo(r[3], r[0]);
        }
        path.closePath();
    }

    /** Half the width of an oval at height yc from its middle, rounded to whole pixel steps. */
    private static double span(double rx, double ry, double yc, int u) {

        if (rx <= 0 || ry <= 0) {
            return 0;
        }
        double k = 1 - (yc * yc) / (ry * ry);
        if (k <= 0) {
            return 0;
        }
        return Math.max(u / 2.0, Math.round(rx * Math.sqrt(k) / u * 2) * u / 2.0);
    }

    /** Fills a shape. A (straight) gradient is drawn as flat bands, the pixel-art way. */
    private static void fillShape(Graphics2D g, Shape shape) {

        // (Every edge is straight and on a whole pixel, so the shape comes out sharp even with smoothing on)
        Paint paint = g.getPaint();

        if (!(paint instanceof GradientPaint) || ((GradientPaint) paint).isCyclic()) {
            g.fill(shape);
            return;
        }

        GradientPaint gp = (GradientPaint) paint;
        Rectangle b = shape.getBounds();
        Point2D p1 = gp.getPoint1();
        Point2D p2 = gp.getPoint2();
        boolean vertical = Math.abs(p2.getY() - p1.getY()) >= Math.abs(p2.getX() - p1.getX());
        double from = vertical ? p1.getY() : p1.getX();
        double span = vertical ? p2.getY() - p1.getY() : p2.getX() - p1.getX();
        int levels = (int) Math.max(2, Math.min(6, Math.abs(span) / 8));
        int band = 2 * P;
        int start = vertical ? b.y : b.x;
        int end = vertical ? b.y + b.height : b.x + b.width;
        Shape clip = g.getClip();

        // Each run of bands that share a colour is filled in one go. The last step always
        // lands exactly on the far edge (even when the size isn't a whole number of bands),
        // so the last run is always filled too.
        int runStart = start;
        int runLevel = -1;
        for (int pos = start; ; pos = Math.min(pos + band, end)) {
            int level = -1;
            if (pos < end) {
                double t = (span == 0) ? 0 : ((pos + band / 2.0) - from) / span;
                level = (int) Math.round(Math.max(0, Math.min(1, t)) * (levels - 1));
            }
            if (level != runLevel) {
                if (runLevel >= 0) {
                    g.setClip(clip);
                    g.clip(vertical ? new Rectangle(b.x, runStart, b.width, pos - runStart)
                                    : new Rectangle(runStart, b.y, pos - runStart, b.height));
                    g.setColor(mixAlpha(gp.getColor1(), gp.getColor2(), runLevel / (double) (levels - 1)));
                    g.fill(shape);
                }
                runStart = pos;
                runLevel = level;
            }
            if (pos >= end) {
                break;
            }
        }
        g.setClip(clip);
        g.setPaint(paint);
    }

    /** Room around a panel for its shadow. */
    private static final int GLASS_MARGIN = 8;

    /** Panels are painted once per size and colour, then copied. */
    private static final Map<String, BufferedImage> GLASS = new HashMap<>();

    /** A panel: a dark window with pixel corners, a dark rim, a coloured frame and a light top edge. */
    static void glass(Graphics2D g, int x, int y, int w, int h, int arc, Color accent) {

        String key = w + "x" + h + "/" + arc + "/" + accent.getRGB();
        BufferedImage picture = GLASS.get(key);

        if (picture == null) {
            if (GLASS.size() > 300) {
                GLASS.clear();
            }

            picture = renderGlass(w, h, arc, accent);
            GLASS.put(key, picture);
        }

        g.drawImage(picture, x - GLASS_MARGIN, y - GLASS_MARGIN, null);
    }

    private static BufferedImage renderGlass(int w, int h, int arc, Color accent) {

        BufferedImage picture = new BufferedImage(w + GLASS_MARGIN * 2, h + GLASS_MARGIN * 2,
                                                  BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = picture.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        g.translate(GLASS_MARGIN, GLASS_MARGIN);
        int s = steps(arc, w, h);

        // A hard shadow, down and to the right
        g.setColor(new Color(0, 0, 0, 95));
        g.fill(pixelShape(P, P * 2, w, h, s));

        // The window, shaded in bands from top to bottom
        g.setPaint(new GradientPaint(0, 0, new Color(28, 38, 82, 228), 0, h, new Color(8, 12, 32, 238)));
        fillShape(g, pixelShape(0, 0, w, h, s));

        // A dark rim, then a coloured frame inside it
        g.setColor(new Color(4, 6, 16, 240));
        pixelEdge(g, 0, 0, w, h, s, P);
        if (w > 4 * P && h > 4 * P) {
            g.setColor(alpha(accent, 175));
            pixelEdge(g, P, P, w - 2 * P, h - 2 * P, s, P);

            // A light line along the inside top, a darker one along the bottom
            int inset = 2 * P + s * P;
            g.setColor(new Color(255, 255, 255, 46));
            g.fillRect(inset, 2 * P, w - inset * 2, P);
            g.setColor(new Color(0, 0, 0, 70));
            g.fillRect(inset, h - 3 * P, w - inset * 2, P);
        }

        g.dispose();
        return picture;
    }

    static void glass(Graphics2D g, Rectangle r, int arc, Color accent) {
        glass(g, r.x, r.y, r.width, r.height, arc, accent);
    }

    /** Room round a button's body for its shadow. */
    private static final int BUTTON_MARGIN = 4;

    /** Button bodies, painted once each. */
    private static final Map<String, BufferedImage> BUTTONS = new HashMap<>();

    /** A chunky pixel button: a coloured frame, a face with a light top edge, and a darker lip along the bottom. */
    private static BufferedImage renderButtonBody(int w, int h, Color accent, boolean hover, boolean enabled) {

        BufferedImage picture = new BufferedImage(w + BUTTON_MARGIN * 2, h + BUTTON_MARGIN * 2,
                                                  BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = picture.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        g.translate(BUTTON_MARGIN, BUTTON_MARGIN);
        int s = (h >= 24) ? 2 : 1;

        Color face = enabled ? (hover ? mix(accent, DARK, 0.18) : mix(accent, DARK, 0.62)) : new Color(40, 46, 70);
        Color lip = mix(face, Color.BLACK, 0.5);
        Color light = mix(face, Color.WHITE, hover ? 0.4 : 0.22);
        Color frame = enabled ? (hover ? mix(accent, Color.WHITE, 0.55) : mix(accent, DARK, 0.2)) : new Color(80, 88, 120);

        g.setColor(new Color(0, 0, 0, 120));
        g.fill(pixelShape(0, P, w, h, s));                       // shadow
        g.setColor(frame);
        g.fill(pixelShape(0, 0, w, h, s));                       // frame
        g.setColor(lip);
        g.fill(pixelShape(P, P, w - 2 * P, h - 2 * P, s));       // lip
        g.setColor(face);
        g.fill(pixelShape(P, P, w - 2 * P, h - 4 * P, s));       // face
        g.setColor(light);
        g.fillRect(P + s * P, P, w - 2 * P - 2 * s * P, P);      // light top edge

        g.dispose();
        return picture;
    }

    static void button(Graphics2D g, Rectangle r, String label, Color accent,
                       boolean hover, boolean enabled, int tick) {

        int x = r.x;
        int y = r.y;
        int w = r.width;
        int h = r.height;
        int s = (h >= 24) ? 2 : 1;

        // Hovered: a frame of light that pulses round it
        if (hover && enabled) {
            int pulse = 120 + (int) (Math.sin(tick * 0.18) * 70);
            g.setColor(alpha(accent, pulse));
            pixelEdge(g, x - 2 * P, y - 2 * P, w + 4 * P, h + 4 * P, s + 1, P);
        }

        String key = w + "x" + h + "/" + accent.getRGB() + "/" + hover + "/" + enabled;
        BufferedImage body = BUTTONS.get(key);

        if (body == null) {
            if (BUTTONS.size() > 120) {
                BUTTONS.clear();
            }

            body = renderButtonBody(w, h, accent, hover, enabled);
            BUTTONS.put(key, body);
        }

        g.drawImage(body, x - BUTTON_MARGIN, y - BUTTON_MARGIN, null);

        // The label, centred on the face, with a pixel shadow
        fit(g, label, true, h > 40 ? 20f : (h > 30 ? 15f : 10f), w - 16);
        int px = fontPixel(g);
        int ty = y + P + (h - 4 * P + 7 * px) / 2;
        g.setColor(new Color(0, 0, 0, 150));
        center(g, label, x + w / 2, ty + px);
        g.setColor(enabled ? (hover ? Color.WHITE : TEXT) : MUTED);
        center(g, label, x + w / 2, ty);
    }

    /** A progress bar: a dark trough and a fill in flat colour bands, with a light top edge. */
    static void bar(Graphics2D g, int x, int y, int w, int h, double fraction,
                    Color c1, Color c2, String text) {

        fraction = Math.max(0, Math.min(1, fraction));
        int arc = (h >= 8) ? 6 : 0;

        g.setColor(new Color(0, 0, 0, 150));
        pixelFill(g, x, y, w, h, arc);

        if (fraction > 0) {
            int fw = Math.max(P, (int) Math.round(w * fraction / P) * P);
            fw = Math.min(fw, w);
            g.setPaint(new GradientPaint(x, y, c1, x + w, y, c2));
            pixelFill(g, x, y, fw, h, arc);
            if (h >= 6) {
                int inset = (arc > 0) ? P : 0;
                g.setColor(new Color(255, 255, 255, 80));
                g.fillRect(x + inset, y, Math.max(0, fw - inset * 2), P);
                if (h >= 10) {
                    g.setColor(new Color(0, 0, 0, 55));
                    g.fillRect(x + inset, y + h - P, Math.max(0, fw - inset * 2), P);
                }
            }
        }

        if (h >= 10) {
            g.setColor(new Color(255, 255, 255, 60));
            pixelEdge(g, x, y, w, h, steps(arc, w, h), 1);
        }

        if (text != null) {
            g.setFont(bold(Math.max(9f, h - 4f)));
            int px = fontPixel(g);
            int ty = y + (h + 7 * px) / 2;
            g.setColor(new Color(0, 0, 0, 170));
            center(g, text, x + w / 2, ty + px);
            g.setColor(Color.WHITE);
            center(g, text, x + w / 2, ty);
        }
    }

    /** A row of little square blocks (like a level indicator). */
    static void segments(Graphics2D g, int x, int y, int w, int h, int count, int filled, Color on) {

        int gap = 2;
        int segmentWidth = (w - gap * (count - 1)) / Math.max(1, count);

        for (int i = 0; i < count; i++) {
            int sx = x + i * (segmentWidth + gap);
            if (i < filled) {
                g.setColor(mix(on, DARK, 0.35));
                g.fillRect(sx, y, segmentWidth, h);
                g.setColor(on);
                g.fillRect(sx, y, segmentWidth, Math.max(1, h - P));
                g.setColor(mix(on, Color.WHITE, 0.45));
                g.fillRect(sx, y, segmentWidth, Math.min(P, h));
            } else {
                g.setColor(new Color(255, 255, 255, 28));
                g.fillRect(sx, y, segmentWidth, h);
            }
        }
    }

    /** How wide keycap(...) draws a key, without drawing it. */
    static int keycapWidth(Graphics2D g, String label) {
        g.setFont(bold(12f));
        return Math.max(24, width(g, label) + 16);
    }

    /** A keyboard key badge. Returns how wide it was. */
    static int keycap(Graphics2D g, String label, int x, int y) {

        g.setFont(bold(12f));
        int w = Math.max(24, width(g, label) + 16);

        Graphics2D k = (Graphics2D) g.create();
        k.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_OFF);
        k.setColor(new Color(150, 170, 230));
        k.fill(pixelShape(x, y, w, 22, 1));
        k.setColor(new Color(30, 36, 66));
        k.fill(pixelShape(x + P, y + P, w - 2 * P, 22 - 2 * P, 1));
        k.setColor(new Color(70, 84, 130));
        k.fill(pixelShape(x + P, y + P, w - 2 * P, 22 - 4 * P, 1));
        k.setColor(new Color(110, 126, 180));
        k.fillRect(x + 2 * P, y + P, w - 4 * P, P);
        k.dispose();

        g.setColor(TEXT);
        center(g, label, x + w / 2, y + 14);

        return w;
    }

    /** A small label with pixel corners, like "MK II" or "NEW". Returns how wide it was. */
    static int badge(Graphics2D g, String label, int x, int y, Color c) {

        g.setFont(bold(10f));
        int w = width(g, label) + 12;

        g.setColor(alpha(c, 55));
        pixelFill(g, x, y, w, 16, 8);
        g.setColor(alpha(c, 220));
        pixelEdge(g, x, y, w, 16, 1, P);
        center(g, label, x + w / 2 + 1, y + 12);

        return w;
    }

    // ---------------------------------------------------------------
    // VIGNETTE (darkens the screen edges)
    // ---------------------------------------------------------------
    private static BufferedImage vignette;

    static void vignette(Graphics2D g, int w, int h) {

        if (vignette == null) {

            vignette = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            Graphics2D v = vignette.createGraphics();

            v.setPaint(new RadialGradientPaint(
                new Point2D.Float(w / 2f, h / 2f), Math.max(w, h) * 0.78f,
                new float[]{0f, 0.55f, 1f},
                new Color[]{new Color(0, 0, 0, 0), new Color(0, 0, 0, 0), new Color(0, 0, 8, 175)}
            ));
            v.fillRect(0, 0, w, h);
            v.dispose();
        }

        g.drawImage(vignette, 0, 0, null);
    }

    // ---------------------------------------------------------------
    // ICONS (pixel art, like the ships: no image files are needed)
    // ---------------------------------------------------------------
    enum Icon {
        HEART, COIN, BOLT, SHIELD, REPAIR, AMMO, CANNON, ENGINE, ARMOR, WRENCH,
        PLAY, SHIP, GEAR, HELP, PLANET, SKULL, TARGET, ROCK, UNDO, STAR, CLOCK, LOCK, MAGNET
    }

    /**
     * Each icon as a little picture, rows separated by '/', in the same order as Icon.
     * '#' is the icon's colour, '+' a lighter shade of it, '-' a darker one,
     * 'k' near-black (like the skull's eyes) and '.' is empty.
     */
    private static final String[] ICON_PIXELS = {
        ".##...##./#++#.####/#+#######/#########/.#######./..#####../...###.../....#....",
        "..-----../.-+++##-./-+##-###-/-+##-###-/-###-###-/-###-###-/-###-###-/.-#####-./..-----..",
        "...####/..####./.####../#######/...###./..###../.###.../.##..../##.....",
        "#########/#+++####-/#+######-/#+######-/.#+####-./.#+####-./..#+##-../...##-.../....#....",
        "...###.../...#+#.../...###.../#########/#+#######/#########/...###.../...###.../...###...",
        "++.++.++/##.##.##/##.##.##/##.##.##/##.##.##/--.--.--/--.--.--",
        "......###/.....###./....###../..#####../.#+#####./#########/-#-#-#-#-",
        "...#.../..###../.##+##./.#+++#./##+++##/#+++++#/#+++++#/.#+++#./..###..",
        "##.###.##/#+#+++#+#/#########/#+#####-#/.#######./.#+###-#./..#####..",
        ".#...#.../.##.##.../..###..../...###.../....###../.....###./......###/.......#.",
        "#......../###....../#####..../#######../#########/#######../#####..../###....../#........",
        "..#....../..##...../.####..../-######../-##++####/-######../.####..../..##...../..#......",
        "...###.../.#.###.#./.#######./###...###/###...###/###...###/.#######./.#.###.#./...###...",
        "..####../.##..##./.....##./....##../...##.../...##.../......../...##.../...##...",
        "...#####.../..#+#####../.#+#######./+---------+/.+#######+./..#######../...#####...",
        "..#####../.#######./#########/#kk###kk#/#kk###kk#/.###k###./..#####../..#.#.#..",
        "..#####../.#.....#./#..###..#/#.#...#.#/#.#.#.#.#/#.#...#.#/#..###..#/.#.....#./..#####..",
        "..####.../.#+####../#+######./#####-##./.###--###/.#######./..####...",
        "...#...../..##...../.######../..##...#./...#....#/........#/.......#./.######..",
        "....#..../...###.../...#+#.../####+####/.#######./..#####../..##.##../.##...##./.#.....#.",
        "..#####../.#.....#./#...#...#/#...#...#/#...###.#/#.......#/#.......#/.#.....#./..#####..",
        "...###.../..#...#../..#...#../.#######./.#+++++#./.#++k++#./.#++k++#./.#######./.-------.",
        "..#####../.##+++##./##-...-##/##.....##/##.....##/##.....##/++.....++/++.....++",
    };

    /** Icons, painted once per kind, size and colour, then copied. */
    private static final Map<Long, BufferedImage> ICONS = new HashMap<>();

    /**
     * Draws an icon centred on cx, cy, about "size" pixels across. Each icon pixel is
     * a square of whole screen pixels (2 x 2 for most icons), with a dark outline round it.
     */
    static void icon(Graphics2D g, Icon icon, int cx, int cy, int size, Color c) {

        if (size <= 0) {
            return;
        }

        int scale = Math.max(1, (int) Math.round(size / 9.0));
        long key = ((long) (c.getRGB() & 0xFFFFFF) << 24) | ((long) scale << 8) | icon.ordinal();
        BufferedImage picture = ICONS.get(key);

        if (picture == null) {
            if (ICONS.size() > 600) {
                ICONS.clear();
            }
            picture = renderIcon(icon, new Color(c.getRGB() & 0xFFFFFF));
            ICONS.put(key, picture);
        }

        Graphics2D ig = (Graphics2D) g.create();
        if (c.getAlpha() < 255) {
            Composite comp = ig.getComposite();
            float base = (comp instanceof AlphaComposite) ? ((AlphaComposite) comp).getAlpha() : 1f;
            ig.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, base * c.getAlpha() / 255f));
        }
        int w = picture.getWidth() * scale;
        int h = picture.getHeight() * scale;
        ig.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        ig.drawImage(picture, cx - w / 2, cy - h / 2, w, h, null);
        ig.dispose();
    }

    /** One icon at one pixel per icon pixel, with a one-pixel dark outline round it. */
    private static BufferedImage renderIcon(Icon icon, Color c) {

        String[] rows = ICON_PIXELS[icon.ordinal()].split("/");
        int w = rows[0].length() + 2;
        int h = rows.length + 2;
        BufferedImage picture = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);

        int main = c.getRGB();
        int light = mix(c, Color.WHITE, 0.5).getRGB();
        int dark = mix(c, Color.BLACK, 0.38).getRGB();
        int black = new Color(10, 14, 34).getRGB();

        for (int y = 0; y < rows.length; y++) {
            for (int x = 0; x < rows[y].length(); x++) {
                switch (rows[y].charAt(x)) {
                    case '#': picture.setRGB(x + 1, y + 1, main); break;
                    case '+': picture.setRGB(x + 1, y + 1, light); break;
                    case '-': picture.setRGB(x + 1, y + 1, dark); break;
                    case 'k': picture.setRGB(x + 1, y + 1, black); break;
                    default: break;
                }
            }
        }

        outline(picture, new Color(4, 6, 16, 170));
        return picture;
    }

    /** Adds a one-pixel outline round everything drawn on a picture. */
    private static void outline(BufferedImage picture, Color color) {

        int w = picture.getWidth();
        int h = picture.getHeight();
        boolean[] solid = new boolean[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                solid[y * w + x] = (picture.getRGB(x, y) >>> 24) > 100;
            }
        }
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (solid[y * w + x]) {
                    continue;
                }
                boolean next = (x > 0 && solid[y * w + x - 1]) || (x < w - 1 && solid[y * w + x + 1])
                            || (y > 0 && solid[(y - 1) * w + x]) || (y < h - 1 && solid[(y + 1) * w + x]);
                if (next) {
                    picture.setRGB(x, y, color.getRGB());
                }
            }
        }
    }
}
