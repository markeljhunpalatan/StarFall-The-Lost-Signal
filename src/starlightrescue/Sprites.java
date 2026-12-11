package starlightrescue;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;

/**
 * Loads the picture art in resources/sprites (ships and their flames, shots and
 * explosions). Each picture is read once and then kept.
 *
 * If a picture is missing, get() returns null and the caller draws simple
 * shapes instead, so the game still runs without the art.
 */
final class Sprites {

    private static final String ROOT = "resources/sprites/";

    private static final Map<String, BufferedImage> CACHE = new HashMap<>();

    private Sprites() { }

    /** One picture, for example get("ship/ship5.png"). Returns null when it is missing. */
    static BufferedImage get(String path) {

        if (CACHE.containsKey(path)) {
            return CACHE.get(path);
        }

        BufferedImage picture = null;
        File file = new File(ROOT + path);

        if (file.exists()) {
            try {
                picture = ImageIO.read(file);
            } catch (Exception e) {
                System.out.println("Could not read " + file + ": " + e.getMessage());
            }
        }

        CACHE.put(path, picture);
        return picture;
    }

    /** Numbered frames, for example range("shots/shot1_", 1, 4) gives shot1_1.png to shot1_4.png. */
    static BufferedImage[] range(String prefix, int first, int last) {

        BufferedImage[] frames = new BufferedImage[last - first + 1];

        for (int i = first; i <= last; i++) {
            frames[i - first] = get(prefix + i + ".png");
        }

        return frames;
    }

    /**
     * An HD copy of a pixel-art picture, twice its size, for drawing it large (the hangar
     * bay, the paint shop and the cinematics): its pixels are smoothed out the way pixel-art
     * upscalers do it (Scale2x, twice, to four times the size), then shrunk back to twice the
     * size, which softens the remaining steps into clean edges. Corners and curves come out
     * round instead of blocky, and nothing is blurred.
     */
    static BufferedImage hd(BufferedImage source) {

        if (source == null) {
            return null;
        }
        BufferedImage four = scale2x(scale2x(source));
        int w = source.getWidth() * 2;
        int h = source.getHeight() * 2;
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                // The average of the 2x2 pixels under this one (colours weighted by how solid they are)
                int a = 0, r = 0, g = 0, b = 0;
                for (int dy = 0; dy < 2; dy++) {
                    for (int dx = 0; dx < 2; dx++) {
                        int c = four.getRGB(x * 2 + dx, y * 2 + dy);
                        int ca = (c >>> 24) & 255;
                        a += ca;
                        r += ((c >> 16) & 255) * ca;
                        g += ((c >> 8) & 255) * ca;
                        b += (c & 255) * ca;
                    }
                }
                if (a > 0) {
                    out.setRGB(x, y, ((a / 4) << 24) | ((r / a) << 16) | ((g / a) << 8) | (b / a));
                }
            }
        }
        return out;
    }

    /** Scale2x: each pixel becomes four, following the picture's own edges (no new colours). */
    private static BufferedImage scale2x(BufferedImage in) {

        int w = in.getWidth();
        int h = in.getHeight();
        BufferedImage out = new BufferedImage(w * 2, h * 2, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int e = in.getRGB(x, y);
                int up = (y > 0) ? in.getRGB(x, y - 1) : e;
                int down = (y < h - 1) ? in.getRGB(x, y + 1) : e;
                int left = (x > 0) ? in.getRGB(x - 1, y) : e;
                int right = (x < w - 1) ? in.getRGB(x + 1, y) : e;
                int e0 = e, e1 = e, e2 = e, e3 = e;
                if (up != down && left != right) {
                    e0 = (left == up) ? left : e;
                    e1 = (up == right) ? right : e;
                    e2 = (left == down) ? left : e;
                    e3 = (down == right) ? right : e;
                }
                out.setRGB(x * 2, y * 2, e0);
                out.setRGB(x * 2 + 1, y * 2, e1);
                out.setRGB(x * 2, y * 2 + 1, e2);
                out.setRGB(x * 2 + 1, y * 2 + 1, e3);
            }
        }
        return out;
    }

    /**
     * The picture cropped to the pixels that are actually drawn. The shot pictures
     * have wide empty margins, so without this a bolt is only a few pixels big.
     */
    static BufferedImage trim(BufferedImage source) {

        if (source == null) {
            return null;
        }

        int minX = source.getWidth();
        int minY = source.getHeight();
        int maxX = -1;
        int maxY = -1;

        for (int y = 0; y < source.getHeight(); y++) {
            for (int x = 0; x < source.getWidth(); x++) {
                if ((source.getRGB(x, y) >>> 24) > 20) {
                    minX = Math.min(minX, x);
                    maxX = Math.max(maxX, x);
                    minY = Math.min(minY, y);
                    maxY = Math.max(maxY, y);
                }
            }
        }

        if (maxX < 0) {
            return source;
        }

        return source.getSubimage(minX, minY, maxX - minX + 1, maxY - minY + 1);
    }

    /**
     * The same picture with its colours turned round the colour wheel. Used to give
     * each ship class its own colour scheme. Greys and blacks keep their colour.
     */
    static BufferedImage tinted(String path, double degrees) {

        String key = path + "@" + degrees;

        if (CACHE.containsKey(key)) {
            return CACHE.get(key);
        }

        BufferedImage source = get(path);
        BufferedImage result = null;

        if (source != null) {

            float shift = (float) (degrees / 360.0);
            result = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_ARGB);

            for (int y = 0; y < source.getHeight(); y++) {
                for (int x = 0; x < source.getWidth(); x++) {

                    int argb = source.getRGB(x, y);
                    int alpha = argb >>> 24;

                    if (alpha == 0) {
                        continue;
                    }

                    float[] hsb = Color.RGBtoHSB((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, null);

                    if (hsb[1] > 0.2f) {
                        hsb[0] = (hsb[0] + shift) % 1f;
                        if (hsb[0] < 0f) {
                            hsb[0] += 1f;
                        }
                    }

                    int rgb = Color.HSBtoRGB(hsb[0], hsb[1], hsb[2]) & 0xFFFFFF;
                    result.setRGB(x, y, (alpha << 24) | rgb);
                }
            }
        }

        CACHE.put(key, result);
        return result;
    }

    private static final Map<String, BufferedImage> PAINTED = new HashMap<>();

    /**
     * A picture recoloured by a paint (see Paint.Style): a hull paint, or an engine flame's
     * colour. Made once for each picture and paint, and kept. The factory paint gives the
     * picture back as it is.
     *
     * @param key a name for the picture, for the cache
     */
    static BufferedImage painted(BufferedImage source, Paint paint, String key) {

        if (source == null || paint.style == Paint.Style.NONE) {
            return source;
        }
        String id = key + "#" + paint.name();
        BufferedImage done = PAINTED.get(id);
        if (done != null) {
            return done;
        }

        int w = source.getWidth();
        int h = source.getHeight();
        BufferedImage result = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        float[] hsb = new float[3];

        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {

                int argb = source.getRGB(x, y);
                int alpha = argb >>> 24;
                if (alpha == 0) {
                    continue;
                }
                Color.RGBtoHSB((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, hsb);
                float hue = hsb[0];
                float sat = hsb[1];
                float light = hsb[2];
                boolean vivid = sat > 0.2f;

                switch (paint.style) {
                    case HUE:
                        if (vivid) {
                            hue = paint.hue;
                            sat = Math.max(sat, 0.55f);
                        }
                        break;
                    case WHITE:
                        if (vivid || light > 0.55f) {
                            hue = paint.hue;
                            sat = sat * 0.18f;
                            light = Math.min(1f, light * 1.12f + 0.12f);
                        }
                        break;
                    case GOLD:
                        hue = 0.10f + 0.04f * light;                       // the highlights more yellow
                        sat = 0.45f + 0.35f * (1f - light) + (vivid ? 0.1f : 0f);
                        light = Math.min(1f, 0.12f + light * 1.08f);
                        break;
                    case DARK:
                        hue = paint.hue;
                        sat = sat * (vivid ? 0.35f : 0.1f);
                        light = light * 0.55f;
                        break;
                    case RAINBOW:
                        if (vivid || light > 0.6f) {
                            hue = ((x / (float) w) * 0.9f + (y / (float) h) * 0.25f) % 1f;
                            sat = Math.max(sat, 0.65f);
                        }
                        break;
                    default:
                        break;
                }

                int rgb = Color.HSBtoRGB(hue, Math.min(1f, sat), Math.min(1f, light)) & 0xFFFFFF;
                result.setRGB(x, y, (alpha << 24) | rgb);
            }
        }

        PAINTED.put(id, result);
        return result;
    }

    /** Each picture in a list recoloured by a paint (see painted). */
    static BufferedImage[] painted(BufferedImage[] sources, Paint paint, String key) {

        if (sources == null || paint.style == Paint.Style.NONE) {
            return sources;
        }
        BufferedImage[] out = new BufferedImage[sources.length];
        for (int i = 0; i < sources.length; i++) {
            out[i] = painted(sources[i], paint, key + "/" + i);
        }
        return out;
    }

    /**
     * The hue (0 - 1 round the colour wheel) that most of a picture's vivid pixels share,
     * counting the more vivid ones more. -1 if the picture has no vivid colour at all.
     */
    static float mainHue(BufferedImage picture) {

        if (picture == null) {
            return -1f;
        }

        double[] bins = new double[36];
        double total = 0;
        for (int y = 0; y < picture.getHeight(); y++) {
            for (int x = 0; x < picture.getWidth(); x++) {
                int argb = picture.getRGB(x, y);
                if ((argb >>> 24) < 128) {
                    continue;
                }
                float[] hsb = Color.RGBtoHSB((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, null);
                if (hsb[1] < 0.25f || hsb[2] < 0.25f) {
                    continue;
                }
                bins[(int) (hsb[0] * 36) % 36] += hsb[1] * hsb[2];
                total += hsb[1] * hsb[2];
            }
        }

        if (total == 0) {
            return -1f;
        }
        int best = 0;
        for (int i = 1; i < bins.length; i++) {
            if (bins[i] > bins[best]) {
                best = i;
            }
        }
        return (best + 0.5f) / bins.length;
    }

    /** How bright a colour looks to the eye (0 - 255): green looks brightest, blue darkest. */
    static double luminance(int r, int g, int b) {
        return 0.299 * r + 0.587 * g + 0.114 * b;
    }

    /**
     * A colour lifted towards white until it looks at least as bright as "wanted". Turning
     * a colour to blue or violet makes it look darker, so shots in those colours would get
     * lost against space; this keeps them bright enough to see.
     */
    static int keepBrightness(int rgb, double wanted) {

        int r = (rgb >> 16) & 0xFF;
        int g = (rgb >> 8) & 0xFF;
        int b = rgb & 0xFF;
        double now = luminance(r, g, b);
        if (now >= wanted || now >= 254) {
            return rgb & 0xFFFFFF;
        }
        double t = (wanted - now) / (255 - now);
        r = (int) Math.round(r + (255 - r) * t);
        g = (int) Math.round(g + (255 - g) * t);
        b = (int) Math.round(b + (255 - b) * t);
        return (r << 16) | (g << 8) | b;
    }

    /** A bright colour of a hue (0 - 1) and saturation that stands out against space, whatever the hue. */
    static Color vivid(float hue, float saturation) {
        int rgb = Color.HSBtoRGB(hue, saturation, 1f);
        return new Color(keepBrightness(rgb, MIN_SHOT_LIGHT));
    }

    /**
     * How bright (see luminance) a recoloured shot is kept at least: enough for blue and
     * violet to stand out against space, not so much that red turns pink.
     */
    static final double MIN_SHOT_LIGHT = 125;

    /** Recoloured pictures, by picture and by hue (in whole degrees). */
    private static final Map<BufferedImage, Map<Integer, BufferedImage>> RECOLOURED = new java.util.IdentityHashMap<>();

    /**
     * The same picture with its colours turned round the colour wheel so that its main
     * colour becomes "hue" (0 - 1). Greys, whites and blacks stay as they are, so a shot
     * keeps its white-hot core and its shape, only in a new colour. Made once, then kept.
     */
    static synchronized BufferedImage recoloured(BufferedImage source, float hue) {

        if (source == null || hue < 0) {
            return source;
        }

        int degrees = Math.round(hue * 360) % 360;
        Map<Integer, BufferedImage> byHue = RECOLOURED.computeIfAbsent(source, k -> new HashMap<>());
        BufferedImage result = byHue.get(degrees);
        if (result != null) {
            return result;
        }

        float from = mainHue(source);
        float shift = (from < 0) ? 0f : degrees / 360f - from;
        result = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_ARGB);

        for (int y = 0; y < source.getHeight(); y++) {
            for (int x = 0; x < source.getWidth(); x++) {
                int argb = source.getRGB(x, y);
                int alpha = argb >>> 24;
                if (alpha == 0) {
                    continue;
                }
                int r = (argb >> 16) & 0xFF;
                int gr = (argb >> 8) & 0xFF;
                int b = argb & 0xFF;
                float[] hsb = Color.RGBtoHSB(r, gr, b, null);
                int rgb = argb & 0xFFFFFF;
                if (hsb[1] > 0.2f) {
                    hsb[0] = ((hsb[0] + shift) % 1f + 1f) % 1f;
                    rgb = keepBrightness(Color.HSBtoRGB(hsb[0], hsb[1], hsb[2]), Math.min(MIN_SHOT_LIGHT, luminance(r, gr, b)));
                }
                result.setRGB(x, y, (alpha << 24) | (rgb & 0xFFFFFF));
            }
        }

        byHue.put(degrees, result);
        return result;
    }
}
