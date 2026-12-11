package starlightrescue;

import java.awt.Font;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * The game's own pixel font, made to match its pixel-art ships, aliens and bosses.
 *
 * Every character is drawn below as a little picture ('#' = one pixel): capitals are
 * 7 pixels tall, and g, j, p, q and y hang 2 pixels below the line. When the game
 * starts, the pictures are turned into a real TrueType font (built in memory, no file
 * needed), so everything that draws or measures text works just as before.
 *
 * Size 10 draws one font pixel as one screen pixel, size 20 as two, and so on
 * (see UI.font, which keeps text at sizes that stay crisp).
 */
final class PixelFont {

    private PixelFont() { }

    static final int UNIT = 100;                   // font units in one pixel
    private static final int EM = 10 * UNIT;       // so size 10 = 1 screen pixel per font pixel
    private static final int ASCENT = 8 * UNIT;
    private static final int DESCENT = 2 * UNIT;
    private static final int BASELINE_ROW = 6;     // the row that sits on the line

    /** Each entry: the character, then its rows from the top, separated by '/'. */
    private static final String[] GLYPHS = {
        " ...",
        "!#/#/#/#/#/./#",
        "\"#.#/#.#",
        "#...../.#.#./#####/.#.#./#####/.#.#./.....",
        "$..#../.####/#.#../.###./..#.#/####./..#..",
        "%##..#/##.#./...#./..#../.#.../.#.##/#..##",
        "&.##../#..#./#.#../.#.../#.#.#/#..#./.##.#",
        "'#/#",
        "(..#/.#./#../#../#../.#./..#",
        ")#../.#./..#/..#/..#/.#./#..",
        "*...../..#../#.#.#/.###./#.#.#/..#../.....",
        "+...../..#../..#../#####/..#../..#../.....",
        ",../../../../../.#/.#/#.",
        "-..../..../..../####",
        ".././././././#",
        "/....#/...#./...#./..#../.#.../.#.../#....",
        "0.###./#...#/#..##/#.#.#/##..#/#...#/.###.",
        "1.#./##./.#./.#./.#./.#./###",
        "2.###./#...#/....#/...#./..#../.#.../#####",
        "3.###./#...#/....#/..##./....#/#...#/.###.",
        "4...#./..##./.#.#./#..#./#####/...#./...#.",
        "5#####/#..../####./....#/....#/#...#/.###.",
        "6..##./.#.../#..../####./#...#/#...#/.###.",
        "7#####/....#/...#./..#../.#.../.#.../.#...",
        "8.###./#...#/#...#/.###./#...#/#...#/.###.",
        "9.###./#...#/#...#/.####/....#/...#./.##..",
        ":././#/./././#",
        ";../../.#/../../../.#/#.",
        "<...#/..#./.#../#.../.#../..#./...#",
        "=..../..../####/..../####",
        ">#.../.#../..#./...#/..#./.#../#...",
        "?.###./#...#/....#/...#./..#../...../..#..",
        "@.###./#...#/#.###/#.#.#/#.###/#..../.####",
        "A.###./#...#/#...#/#####/#...#/#...#/#...#",
        "B####./#...#/#...#/####./#...#/#...#/####.",
        "C.###./#...#/#..../#..../#..../#...#/.###.",
        "D####./#...#/#...#/#...#/#...#/#...#/####.",
        "E#####/#..../#..../####./#..../#..../#####",
        "F#####/#..../#..../####./#..../#..../#....",
        "G.###./#...#/#..../#.###/#...#/#...#/.###.",
        "H#...#/#...#/#...#/#####/#...#/#...#/#...#",
        "I###/.#./.#./.#./.#./.#./###",
        "J..###/...#./...#./...#./...#./#..#./.##..",
        "K#...#/#..#./#.#../##.../#.#../#..#./#...#",
        "L#..../#..../#..../#..../#..../#..../#####",
        "M#...#/##.##/#.#.#/#.#.#/#...#/#...#/#...#",
        "N#...#/#...#/##..#/#.#.#/#..##/#...#/#...#",
        "O.###./#...#/#...#/#...#/#...#/#...#/.###.",
        "P####./#...#/#...#/####./#..../#..../#....",
        "Q.###./#...#/#...#/#...#/#.#.#/#..#./.##.#",
        "R####./#...#/#...#/####./#.#../#..#./#...#",
        "S.###./#...#/#..../.###./....#/#...#/.###.",
        "T#####/..#../..#../..#../..#../..#../..#..",
        "U#...#/#...#/#...#/#...#/#...#/#...#/.###.",
        "V#...#/#...#/#...#/#...#/.#.#./.#.#./..#..",
        "W#...#/#...#/#...#/#.#.#/#.#.#/##.##/#...#",
        "X#...#/#...#/.#.#./..#../.#.#./#...#/#...#",
        "Y#...#/#...#/.#.#./..#../..#../..#../..#..",
        "Z#####/....#/...#./..#../.#.../#..../#####",
        "[###/#../#../#../#../#../###",
        "\\#..../.#.../.#.../..#../...#./...#./....#",
        "]###/..#/..#/..#/..#/..#/###",
        "^..#../.#.#./#...#",
        "_...../...../...../...../...../...../...../#####",
        "`#./.#",
        "a...../...../.###./....#/.####/#...#/.####",
        "b#..../#..../####./#...#/#...#/#...#/####.",
        "c..../..../.###/#.../#.../#.../.###",
        "d....#/....#/.####/#...#/#...#/#...#/.####",
        "e...../...../.###./#...#/#####/#..../.###.",
        "f..##/.#../####/.#../.#../.#../.#..",
        "g...../...../.####/#...#/#...#/#...#/.####/....#/.###.",
        "h#..../#..../####./#...#/#...#/#...#/#...#",
        "i#/./#/#/#/#/#",
        "j..#/.../..#/..#/..#/..#/..#/#.#/.#.",
        "k#.../#.../#..#/#.#./##../#.#./#..#",
        "l#./#./#./#./#./#./.#",
        "m...../...../##.#./#.#.#/#.#.#/#.#.#/#.#.#",
        "n...../...../####./#...#/#...#/#...#/#...#",
        "o...../...../.###./#...#/#...#/#...#/.###.",
        "p...../...../####./#...#/#...#/#...#/####./#..../#....",
        "q...../...../.####/#...#/#...#/#...#/.####/....#/....#",
        "r..../..../#.##/##../#.../#.../#...",
        "s...../...../.####/#..../.###./....#/####.",
        "t.#../.#../####/.#../.#../.#../..##",
        "u...../...../#...#/#...#/#...#/#...#/.####",
        "v...../...../#...#/#...#/#...#/.#.#./..#..",
        "w...../...../#...#/#...#/#.#.#/#.#.#/.#.#.",
        "x...../...../#...#/.#.#./..#../.#.#./#...#",
        "y...../...../#...#/#...#/#...#/#...#/.####/....#/.###.",
        "z...../...../#####/...#./..#../.#.../#####",
        "{..#/.#./.#./#../.#./.#./..#",
        "|#/#/#/#/#/#/#",
        "}#../.#./.#./..#/.#./.#./#..",
        "~...../...../.#.../#.#.#/...#.",
        "\u00b7./././#",
        "\u2605...#.../...#.../#######/.#####./..###../.##.##./.#...#.",
    };

    /** The box drawn for a character the font does not have. */
    private static final String MISSING = "####/#..#/#..#/#..#/#..#/#..#/####";

    private static Font font;
    private static boolean failed;

    /** The pixel font at size 1 (use deriveFont for other sizes), or null if it could not be made. */
    static synchronized Font get() {

        if (font == null && !failed) {
            try {
                font = Font.createFont(Font.TRUETYPE_FONT, new ByteArrayInputStream(build()));
            } catch (Exception | Error e) {
                failed = true;
                System.out.println("The pixel font could not be made: " + e.getMessage());
            }
        }

        return font;
    }

    // ===============================================================
    // THE CHARACTERS AS OUTLINES
    // ===============================================================

    /** One character: its code, how wide it is in pixels, and its pixels as rectangles (in font units). */
    private static final class Glyph {

        final int code;
        final int width;
        final List<int[]> boxes = new ArrayList<>();      // x0, y0, x1, y1 (y goes up from the line)

        Glyph(int code, String picture) {

            this.code = code;
            String[] rows = picture.split("/");
            this.width = rows[0].length();

            // Each run of pixels along a row becomes one rectangle
            for (int r = 0; r < rows.length; r++) {
                String row = rows[r];
                int c = 0;
                while (c < row.length()) {
                    if (row.charAt(c) != '#') {
                        c++;
                        continue;
                    }
                    int start = c;
                    while (c < row.length() && row.charAt(c) == '#') {
                        c++;
                    }
                    int y0 = (BASELINE_ROW - r) * UNIT;
                    boxes.add(new int[]{start * UNIT, y0, c * UNIT, y0 + UNIT});
                }
            }
        }

        int advance() {
            return (width + 1) * UNIT;                    // one pixel of space after each character
        }

        int xMin() { return boxes.stream().mapToInt(b -> b[0]).min().orElse(0); }
        int yMin() { return boxes.stream().mapToInt(b -> b[1]).min().orElse(0); }
        int xMax() { return boxes.stream().mapToInt(b -> b[2]).max().orElse(0); }
        int yMax() { return boxes.stream().mapToInt(b -> b[3]).max().orElse(0); }

        /** The glyph in TrueType's simple-glyph format: each rectangle is one clockwise contour. */
        byte[] outline() throws IOException {

            if (boxes.isEmpty()) {
                return new byte[0];
            }

            Out o = new Out();
            o.s16(boxes.size());
            o.s16(xMin());
            o.s16(yMin());
            o.s16(xMax());
            o.s16(yMax());
            for (int i = 0; i < boxes.size(); i++) {
                o.u16(i * 4 + 3);                         // the last point of each contour
            }
            o.u16(0);                                     // no instructions

            for (int i = 0; i < boxes.size() * 4; i++) {
                o.u8(1);                                  // every point is on the outline
            }

            int[] xs = new int[boxes.size() * 4];
            int[] ys = new int[boxes.size() * 4];
            int k = 0;
            for (int[] b : boxes) {
                xs[k] = b[0]; ys[k++] = b[1];
                xs[k] = b[0]; ys[k++] = b[3];
                xs[k] = b[2]; ys[k++] = b[3];
                xs[k] = b[2]; ys[k++] = b[1];
            }
            int last = 0;
            for (int x : xs) {
                o.s16(x - last);
                last = x;
            }
            last = 0;
            for (int y : ys) {
                o.s16(y - last);
                last = y;
            }

            o.pad4();
            return o.bytes();
        }
    }

    // ===============================================================
    // BUILDING THE TRUETYPE FONT
    // ===============================================================

    /** Writes big-endian numbers, the way TrueType files store them. */
    private static final class Out {

        private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        private final DataOutputStream out = new DataOutputStream(bytes);

        void u8(int v) throws IOException { out.writeByte(v); }
        void u16(int v) throws IOException { out.writeShort(v); }
        void s16(int v) throws IOException { out.writeShort(v); }
        void u32(long v) throws IOException { out.writeInt((int) v); }
        void raw(byte[] b) throws IOException { out.write(b); }
        void tag(String t) throws IOException { out.write(t.getBytes(StandardCharsets.US_ASCII)); }

        void pad4() throws IOException {
            while (bytes.size() % 4 != 0) {
                out.writeByte(0);
            }
        }

        int size() { return bytes.size(); }
        byte[] bytes() { return bytes.toByteArray(); }
    }

    static byte[] build() throws IOException {

        // The glyphs: the "missing" box first (TrueType wants it at 0), then every character in order
        List<Glyph> glyphs = new ArrayList<>();
        glyphs.add(new Glyph(-1, MISSING));
        List<Glyph> chars = new ArrayList<>();
        for (String entry : GLYPHS) {
            chars.add(new Glyph(entry.charAt(0), entry.substring(1)));
        }
        chars.sort((a, b) -> Integer.compare(a.code, b.code));
        glyphs.addAll(chars);

        // glyf and loca: the outlines, and where each one starts
        Out glyf = new Out();
        Out loca = new Out();
        int maxContours = 0;
        int xMin = 0, yMin = 0, xMax = 0, yMax = 0, advanceMax = 0;
        long advanceSum = 0;
        for (Glyph g : glyphs) {
            loca.u32(glyf.size());
            glyf.raw(g.outline());
            maxContours = Math.max(maxContours, g.boxes.size());
            xMin = Math.min(xMin, g.xMin());
            yMin = Math.min(yMin, g.yMin());
            xMax = Math.max(xMax, g.xMax());
            yMax = Math.max(yMax, g.yMax());
            advanceMax = Math.max(advanceMax, g.advance());
            advanceSum += g.advance();
        }
        loca.u32(glyf.size());

        // hmtx: how far each character moves the pen
        Out hmtx = new Out();
        for (Glyph g : glyphs) {
            hmtx.u16(g.advance());
            hmtx.s16(g.xMin());
        }

        // head
        Out head = new Out();
        head.u32(0x00010000L);
        head.u32(0x00010000L);          // font revision 1.0
        head.u32(0);                    // checksum adjustment (filled in at the end)
        head.u32(0x5F0F3CF5L);          // magic number
        head.u16(0x000B);               // baseline at 0, left edge at 0, whole-pixel sizes
        head.u16(EM);
        head.u32(0); head.u32(0);       // created
        head.u32(0); head.u32(0);       // modified
        head.s16(xMin); head.s16(yMin); head.s16(xMax); head.s16(yMax);
        head.u16(0);                    // regular style
        head.u16(8);                    // smallest readable size
        head.s16(2);
        head.s16(1);                    // loca uses 32-bit offsets
        head.s16(0);

        // hhea
        Out hhea = new Out();
        hhea.u32(0x00010000L);
        hhea.s16(ASCENT);
        hhea.s16(-DESCENT);
        hhea.s16(UNIT);                 // line gap
        hhea.u16(advanceMax);
        hhea.s16(0);
        hhea.s16(0);
        hhea.s16(xMax);
        hhea.s16(1); hhea.s16(0); hhea.s16(0);
        hhea.s16(0); hhea.s16(0); hhea.s16(0); hhea.s16(0);
        hhea.s16(0);
        hhea.u16(glyphs.size());

        // maxp
        Out maxp = new Out();
        maxp.u32(0x00010000L);
        maxp.u16(glyphs.size());
        maxp.u16(maxContours * 4);
        maxp.u16(maxContours);
        maxp.u16(0); maxp.u16(0);
        maxp.u16(2);
        for (int i = 0; i < 8; i++) {
            maxp.u16(0);
        }

        // OS/2 (version 4)
        Out os2 = new Out();
        os2.u16(4);
        os2.s16((int) (advanceSum / glyphs.size()));
        os2.u16(400);                   // regular weight
        os2.u16(5);                     // normal width
        os2.u16(0);                     // may be embedded freely
        int[] sub = {650, 600, 0, 75, 650, 600, 0, 350};
        for (int v : sub) {
            os2.s16(v);
        }
        os2.s16(UNIT);                  // strikeout size
        os2.s16(3 * UNIT);              // strikeout position
        os2.s16(0);
        for (int i = 0; i < 10; i++) {
            os2.u8(0);
        }
        os2.u32(3);                     // Basic Latin and Latin-1
        os2.u32(0); os2.u32(0); os2.u32(0);
        os2.tag("SFPX");
        os2.u16(0x40);                  // regular
        os2.u16(chars.get(0).code);
        os2.u16(chars.get(chars.size() - 1).code);
        os2.s16(ASCENT);
        os2.s16(-DESCENT);
        os2.s16(UNIT);
        os2.u16(ASCENT);
        os2.u16(DESCENT);
        os2.u32(1);                     // Latin 1 code page
        os2.u32(0);
        os2.s16(5 * UNIT);              // x-height
        os2.s16(7 * UNIT);              // capital height
        os2.u16(0);
        os2.u16(' ');
        os2.u16(1);

        // cmap: character codes to glyphs, one segment for each run of codes in a row
        List<int[]> segments = new ArrayList<>();        // first code, last code, first glyph
        for (int i = 0; i < chars.size(); i++) {
            int code = chars.get(i).code;
            int[] lastSeg = segments.isEmpty() ? null : segments.get(segments.size() - 1);
            if (lastSeg != null && lastSeg[1] == code - 1) {
                lastSeg[1] = code;
            } else {
                segments.add(new int[]{code, code, i + 1});
            }
        }
        segments.add(new int[]{0xFFFF, 0xFFFF, 0});
        int segCount = segments.size();
        int searchRange = 2 * Integer.highestOneBit(segCount);
        int entrySelector = Integer.numberOfTrailingZeros(Integer.highestOneBit(segCount));

        Out format4 = new Out();
        format4.u16(4);
        format4.u16(16 + segCount * 8);
        format4.u16(0);
        format4.u16(segCount * 2);
        format4.u16(searchRange);
        format4.u16(entrySelector);
        format4.u16(segCount * 2 - searchRange);
        for (int[] s : segments) {
            format4.u16(s[1]);
        }
        format4.u16(0);
        for (int[] s : segments) {
            format4.u16(s[0]);
        }
        for (int[] s : segments) {
            format4.u16(s[0] == 0xFFFF ? 1 : (s[2] - s[0]) & 0xFFFF);
        }
        for (int i = 0; i < segCount; i++) {
            format4.u16(0);
        }
        byte[] subtable = format4.bytes();

        Out cmap = new Out();
        cmap.u16(0);
        cmap.u16(2);
        cmap.u16(0); cmap.u16(3); cmap.u32(20);        // Unicode
        cmap.u16(3); cmap.u16(1); cmap.u32(20);        // Windows Unicode
        cmap.raw(subtable);

        // name
        String[][] names = {
            {"1", "StarFall Pixel"}, {"2", "Regular"}, {"3", "StarFall Pixel Regular"},
            {"4", "StarFall Pixel"}, {"5", "Version 1.0"}, {"6", "StarFallPixel-Regular"}
        };
        Out strings = new Out();
        Out name = new Out();
        name.u16(0);
        name.u16(names.length);
        name.u16(6 + names.length * 12);
        for (String[] n : names) {
            byte[] text = n[1].getBytes(StandardCharsets.UTF_16BE);
            name.u16(3); name.u16(1); name.u16(0x0409); name.u16(Integer.parseInt(n[0]));
            name.u16(text.length);
            name.u16(strings.size());
            strings.raw(text);
        }
        name.raw(strings.bytes());

        // post (version 3: no glyph names)
        Out post = new Out();
        post.u32(0x00030000L);
        post.u32(0);
        post.s16(-UNIT);
        post.s16(UNIT);
        post.u32(0);
        post.u32(0); post.u32(0); post.u32(0); post.u32(0);

        // The file: a table directory, then the tables (in tag order), each on a 4-byte boundary
        String[] tags = {"OS/2", "cmap", "glyf", "head", "hhea", "hmtx", "loca", "maxp", "name", "post"};
        byte[][] tables = {os2.bytes(), cmap.bytes(), glyf.bytes(), head.bytes(), hhea.bytes(),
                           hmtx.bytes(), loca.bytes(), maxp.bytes(), name.bytes(), post.bytes()};

        Out file = new Out();
        int count = tags.length;
        int range = 16 * Integer.highestOneBit(count);
        file.u32(0x00010000L);
        file.u16(count);
        file.u16(range);
        file.u16(Integer.numberOfTrailingZeros(Integer.highestOneBit(count)));
        file.u16(count * 16 - range);

        int offset = 12 + count * 16;
        int headOffset = 0;
        for (int i = 0; i < count; i++) {
            file.tag(tags[i]);
            file.u32(checksum(tables[i]));
            file.u32(offset);
            file.u32(tables[i].length);
            if (tags[i].equals("head")) {
                headOffset = offset;
            }
            offset += (tables[i].length + 3) / 4 * 4;
        }
        for (byte[] t : tables) {
            file.raw(t);
            file.pad4();
        }

        byte[] font = file.bytes();
        long adjust = (0xB1B0AFBAL - checksum(font)) & 0xFFFFFFFFL;
        font[headOffset + 8] = (byte) (adjust >>> 24);
        font[headOffset + 9] = (byte) (adjust >>> 16);
        font[headOffset + 10] = (byte) (adjust >>> 8);
        font[headOffset + 11] = (byte) adjust;
        return font;
    }

    private static long checksum(byte[] data) {

        long sum = 0;
        for (int i = 0; i < data.length; i += 4) {
            long v = 0;
            for (int k = 0; k < 4; k++) {
                v = (v << 8) | (i + k < data.length ? data[i + k] & 0xFF : 0);
            }
            sum = (sum + v) & 0xFFFFFFFFL;
        }
        return sum;
    }
}
