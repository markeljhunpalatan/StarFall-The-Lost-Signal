package starlightrescue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.EnumMap;
import java.util.Map;

/**
 * An ally that lands with you (Expedition mode), hired on the outfit screen.
 *
 *   DRONE - a little flying drone that stays by your shoulder and shoots at the
 *           nearest creature (good against flyers)
 *   BOT   - a sturdy walking robot that follows you, jumps after you and fires
 *           harder shots (it can take more hits)
 *
 * Allies fight until they are destroyed; hire them again for the next landing.
 */
final class Buddy extends GroundUnit {

    enum Kind { DRONE, BOT }

    private static final int SCALE = 3;
    private static final Map<Kind, BufferedImage[]> ART = new EnumMap<>(Kind.class);

    final Kind kind;
    private int cooldown = 30;
    private int tick;

    Buddy(Kind kind, double x, double y) {
        super(x, y, kind == Kind.DRONE ? 30 : 30, kind == Kind.DRONE ? 22 : 36, kind == Kind.DRONE ? 60 : 120);
        this.kind = kind;
    }

    @Override
    void update(PlanetLevel level) {

        Terrain t = level.terrain;
        Explorer p = level.explorer;
        tick++;
        if (hurtFlash > 0) {
            hurtFlash--;
        }
        if (cooldown > 0) {
            cooldown--;
        }

        GroundUnit target = level.nearestEnemy(centerX(), centerY(), kind == Kind.DRONE ? 380 : 360);

        if (kind == Kind.DRONE) {
            double tx = p.centerX() + (p.facingRight ? -40 : 40);
            double ty = p.y - 34 + Math.sin(tick * 0.08) * 6;
            x += (tx - centerX()) * 0.09;
            y += (ty - centerY()) * 0.09;
        } else {
            double desired = p.centerX() + (p.facingRight ? -56 : 56);
            vx = Math.max(-3.4, Math.min(3.4, (desired - centerX()) * 0.1));
            if (Math.abs(desired - centerX()) < 6) {
                vx = 0;
            }
            moveOn(t);
            if ((hitWall || t.poolAt(centerX() + Math.signum(vx) * 18)) && onGround) {
                vy = -10;                           // it jumps after you
            }
            if (t.inPool(bounds())) {
                vy = -10;
            }
            if (Math.abs(p.centerX() - centerX()) > 520) {
                x = p.centerX() - 40;               // it catches up if left far behind
                y = p.y;
            }
        }

        if (target != null) {
            facingRight = target.aimX() > centerX();
            if (cooldown == 0) {
                double a = Math.atan2(target.aimY() - centerY(), target.aimX() - centerX());
                Color c = (kind == Kind.DRONE) ? new Color(120, 240, 255) : new Color(150, 255, 170);
                level.shots.add(new PlanetShot(PlanetShot.Kind.BOLT, true, centerX(), centerY(),
                    Math.cos(a) * 10, Math.sin(a) * 10, kind == Kind.DRONE ? 7 : 11, c));
                cooldown = (kind == Kind.DRONE) ? 30 : 24;
            }
        } else {
            facingRight = p.facingRight;
        }
    }

    private static final String[] DRONE = {
        "..kkkkkkkk..",
        "....kssk....",
        "..kkkkkkkk..",
        ".kcccccccck.",
        "kccweeeewcck",
        "kcceppeeccck",
        ".kcccccccck.",
        "..kk.kk.kk..",
    };
    private static final String[] BOT = {
        "...kkkkkk...",
        "..kccccccck.",
        "..kceeepck..",
        "..kccccccck.",
        "...kkkkkk...",
        ".kkssssssk..",
        "kcksssssskck",
        "kcksaasssk.c",
        ".kksssssskk.",
        "...ks..sk...",
        "..kks..skk..",
        "..kkk..kkk..",
        "............",
    };

    private BufferedImage[] art() {
        return ART.computeIfAbsent(kind, k -> {
            String[] rows = (k == Kind.DRONE) ? DRONE : BOT;
            BufferedImage img = new BufferedImage(12, rows.length, BufferedImage.TYPE_INT_ARGB);
            Color body = (k == Kind.DRONE) ? new Color(90, 210, 255) : new Color(120, 230, 150);
            for (int y = 0; y < rows.length; y++) {
                for (int x = 0; x < rows[y].length(); x++) {
                    Color c;
                    switch (rows[y].charAt(x)) {
                        case 'k': c = new Color(14, 18, 34); break;
                        case 'c': c = body; break;
                        case 's': c = new Color(170, 180, 206); break;
                        case 'w': c = new Color(230, 250, 255); break;
                        case 'e': c = new Color(240, 250, 255); break;
                        case 'p': c = new Color(255, 80, 120); break;
                        case 'a': c = UI.GOLD; break;
                        default:  c = null; break;
                    }
                    if (c != null) {
                        img.setRGB(x, y, c.getRGB());
                    }
                }
            }
            return new BufferedImage[]{img, Critter.white(img)};
        });
    }

    @Override
    void draw(Graphics2D g, int camX, int tickNow) {

        BufferedImage img = art()[hurtFlash > 0 ? 1 : 0];
        int sw = img.getWidth() * SCALE;
        int sh = img.getHeight() * SCALE;
        int sx = (int) Math.round(centerX()) - camX - sw / 2;
        int sy = (int) Math.round(y + h) - sh;

        Graphics2D d = (Graphics2D) g.create();
        d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        if (facingRight) {
            d.drawImage(img, sx, sy, sw, sh, null);
        } else {
            d.drawImage(img, sx + sw, sy, -sw, sh, null);
        }
        d.dispose();

        if (kind == Kind.DRONE) {
            // Its rotor spins
            int span = 6 + (int) (Math.abs(Math.cos(tick * 0.9)) * 14);
            g.setColor(new Color(200, 210, 230));
            g.fillRect(sx + sw / 2 - span / 2, sy - 2, span, 2);
        }

        if (health < maxHealth) {
            int bx = sx;
            int by = sy - 6;
            g.setColor(new Color(0, 0, 0, 160));
            g.fillRect(bx, by, sw, 3);
            g.setColor(UI.GREEN);
            g.fillRect(bx, by, (int) Math.round(sw * Math.max(0, health) / (double) maxHealth), 3);
        }
    }
}
