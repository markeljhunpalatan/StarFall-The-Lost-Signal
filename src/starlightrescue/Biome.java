package starlightrescue;

import java.awt.Color;

/**
 * The kinds of world an Expedition can land on. Each biome has its own sky, hills,
 * ground and hazard (what its pools are filled with), and its creatures and giant
 * monster are coloured to match. A planet then turns the biome's colours a little
 * round the colour wheel (see Planet), so no two worlds look quite the same.
 */
enum Biome {

    //        name              sky top               sky bottom             far hills            near hills           ground               surface              hazard               hazard name    creature tint         roughness
    EMBER   ("Ember world",   c(40, 8, 20),        c(196, 72, 40),        c(92, 30, 36),       c(60, 20, 26),       c(40, 22, 26),       c(96, 46, 40),       c(255, 112, 30),     "lava",        c(255, 120, 60),      0.30),
    FROST   ("Frost world",   c(14, 30, 70),       c(150, 196, 236),      c(120, 150, 196),    c(84, 112, 160),     c(150, 176, 210),    c(236, 246, 255),    c(120, 220, 255),    "frozen spikes", c(130, 210, 255),   0.22),
    VERDANT ("Verdant world", c(10, 40, 50),       c(90, 196, 150),       c(36, 110, 90),      c(24, 80, 60),       c(70, 44, 30),       c(90, 200, 80),      c(150, 255, 60),     "acid swamp",  c(110, 230, 90),      0.24),
    DUNE    ("Dune world",    c(60, 26, 70),       c(250, 170, 90),       c(176, 106, 70),     c(140, 80, 50),      c(176, 120, 70),     c(236, 190, 110),    c(210, 160, 90),     "quicksand",   c(250, 180, 80),      0.16),
    CRYSTAL ("Crystal world", c(30, 10, 60),       c(170, 90, 230),       c(96, 50, 150),      c(70, 34, 116),      c(60, 34, 90),       c(176, 120, 255),    c(255, 120, 230),    "shard fields", c(200, 140, 255),    0.38),
    TOXIC   ("Toxic world",   c(20, 30, 14),       c(150, 176, 60),       c(70, 80, 40),       c(50, 56, 30),       c(56, 44, 60),       c(120, 96, 140),     c(170, 255, 40),     "toxic goo",   c(190, 240, 70),      0.28);

    final String title;
    final Color skyTop;
    final Color skyBottom;
    final Color farHills;
    final Color nearHills;
    final Color ground;
    final Color surface;
    final Color hazard;
    final String hazardName;
    final Color creature;
    final double roughness;     // how often the ground steps up or down

    Biome(String title, Color skyTop, Color skyBottom, Color farHills, Color nearHills, Color ground,
          Color surface, Color hazard, String hazardName, Color creature, double roughness) {
        this.title = title;
        this.skyTop = skyTop;
        this.skyBottom = skyBottom;
        this.farHills = farHills;
        this.nearHills = nearHills;
        this.ground = ground;
        this.surface = surface;
        this.hazard = hazard;
        this.hazardName = hazardName;
        this.creature = creature;
        this.roughness = roughness;
    }

    private static Color c(int r, int g, int b) {
        return new Color(r, g, b);
    }

    /** A colour turned round the colour wheel by "turn" (0 - 1), keeping its brightness. */
    static Color turn(Color c, double turn) {
        if (Math.abs(turn) < 1e-6) {
            return c;
        }
        float[] hsb = Color.RGBtoHSB(c.getRed(), c.getGreen(), c.getBlue(), null);
        float hue = (float) (((hsb[0] + turn) % 1.0 + 1.0) % 1.0);
        return new Color(Color.HSBtoRGB(hue, hsb[1], hsb[2]));
    }
}
