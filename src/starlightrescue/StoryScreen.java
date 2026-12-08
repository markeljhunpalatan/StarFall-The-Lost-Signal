package starlightrescue;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.geom.Point2D;
import java.util.List;

/**
 * The story pages, each with its picture.
 */
final class StoryScreen extends Screen {

    StoryScreen(Screens screens) {
        super(screens);
    }

    @Override
    void draw(Graphics2D g) {
        drawStory(g);
    }

    private void drawStory(Graphics2D g) {

        Story.Page page = game.storyPages[game.storyPageIndex];

        g.setColor(new Color(0, 0, 0, 80));
        g.fillRect(0, 0, W, H);

        drawStoryArt(g, page.art);

        // Cinema bars
        g.setColor(Color.BLACK);
        g.fillRect(0, 0, W, 42);
        g.fillRect(0, H - 42, W, 42);

        g.setFont(UI.bold(15f));
        g.setColor(UI.GOLD);
        UI.tracked(g, page.caption, W / 2, 78, 4f);

        // Narration box
        UI.glass(g, 70, 372, 660, 148, 18, UI.mix(UI.GOLD, UI.DARK, 0.3));

        g.setFont(UI.plain(15f));
        List<String> lines = wrap(g, page.text, 600);

        int remaining = (int) game.storyChars;
        int textY = 410;
        g.setColor(new Color(244, 240, 230));

        for (String line : lines) {

            if (remaining <= 0) {
                break;
            }

            int count = Math.min(line.length(), remaining);
            g.drawString(line.substring(0, count), 100, textY);

            remaining -= count + 1;
            textY += 29;
        }

        // Page dots
        int n = game.storyPages.length;

        for (int i = 0; i < n; i++) {
            int dx = W / 2 - (n - 1) * 9 + i * 18;
            boolean current = (i == game.storyPageIndex);
            g.setColor(current ? UI.GOLD : UI.alpha(Color.WHITE, i < game.storyPageIndex ? 140 : 50));
            int size = current ? 9 : 6;
            UI.pixelOval(g, dx - size / 2, 538 - size / 2, size, size, true);
        }

        // Prompts in the bottom bar
        boolean pageDone = game.storyChars >= page.text.length();

        UI.keycap(g, "Esc", 24, 567);
        g.setFont(UI.plain(12f));
        g.setColor(UI.MUTED);
        g.drawString("Skip story", 70, 583);

        int alpha = pageDone ? 150 + (int) (Math.sin(game.frame * 0.12) * 100) : 90;
        g.setColor(UI.alpha(UI.TEXT, alpha));
        UI.right(g, "Continue", 706, 583);
        UI.keycap(g, "Enter", 714, 567);
    }

    /**
     * The lost signal: a faint star far away, its signal rippling out in rings, and below
     * it the trace of those same few notes, coming round again and again.
     */
    private void drawSignal(Graphics2D g, int frame) {

        int cx = 400;
        int cy = 200;
        Color signal = new Color(140, 220, 255);

        g.setPaint(new RadialGradientPaint(new Point2D.Float(cx, cy), 110, new float[]{0f, 1f},
            new Color[]{UI.alpha(signal, 110), UI.alpha(signal, 0)}));
        UI.pixelOval(g, cx - 110, cy - 110, 220, 220, true);

        Graphics2D rings = (Graphics2D) g.create();
        rings.setStroke(new BasicStroke(2f));
        for (int i = 0; i < 4; i++) {
            double p = ((frame + i * 35) % 140) / 140.0;
            int r = (int) (12 + p * 140);
            rings.setColor(UI.alpha(signal, (int) (190 * (1 - p))));
            UI.pixelOval(rings, cx - r, cy - r, r * 2, r * 2, false);
        }
        rings.dispose();

        // The star itself, twinkling
        double twinkle = 0.6 + 0.4 * Math.sin(frame * 0.15);
        int arm = (int) (6 + 6 * twinkle);
        g.setColor(UI.alpha(Color.WHITE, (int) (200 * twinkle)));
        g.fillRect(cx - arm, cy - 1, arm * 2, 2);
        g.fillRect(cx - 1, cy - arm, 2, arm * 2);
        g.setColor(Color.WHITE);
        g.fillRect(cx - 3, cy - 3, 6, 6);

        // The signal's trace: short bursts of notes scrolling past
        Graphics2D trace = (Graphics2D) g.create();
        trace.setStroke(new BasicStroke(1.5f));
        int baseY = 330;
        int lastX = 250;
        int lastY = baseY;
        for (int x = 252; x <= 550; x += 2) {
            double beat = Math.floorMod(x - 250 + frame * 2, 100) / 100.0;
            double burst = (beat < 0.32) ? Math.sin(beat / 0.32 * Math.PI) : 0;
            int y = baseY - (int) Math.round(burst * 16 * Math.sin(x * 0.55));
            double edge = Math.min(1, Math.min(x - 250, 550 - x) / 40.0);
            trace.setColor(UI.alpha(signal, (int) (60 + 150 * edge)));
            trace.drawLine(lastX, lastY, x, y);
            lastX = x;
            lastY = y;
        }
        trace.dispose();
    }

    private void drawStoryArt(Graphics2D g, Story.Art art) {

        int frame = game.frame;

        switch (art) {

            case LIGHT: {

                double flicker = 0.85 + 0.15 * Math.sin(frame * 0.2);

                g.setPaint(new GradientPaint(
                    0, 70, new Color(255, 255, 230, (int) (210 * flicker)),
                    0, 360, new Color(255, 255, 230, 0)
                ));
                g.fillPolygon(new int[]{330, 470, 600, 200}, new int[]{70, 70, 360, 360}, 4);

                g.setPaint(new RadialGradientPaint(
                    new Point2D.Float(400, 60), 220,
                    new float[]{0f, 1f},
                    new Color[]{new Color(255, 255, 255, (int) (230 * flicker)), new Color(255, 255, 255, 0)}
                ));
                UI.pixelOval(g, 180, -160, 440, 440, true);

                // A small figure floating up the beam
                int figureY = 330 - (int) ((frame % 240) * 0.8);
                g.setColor(new Color(25, 25, 45, 220));
                UI.pixelOval(g, 393, figureY, 14, 14, true);
                UI.pixelOval(g, 390, figureY + 14, 20, 40, true);
                break;
            }

            case MOTHERSHIP: {

                Graphics2D shipGraphics = (Graphics2D) g.create();
                shipGraphics.translate(400, 215);
                shipGraphics.scale(1.5, 1.5);

                game.storyBoss.placeAt(-65, -85 + (int) (Math.sin(frame * 0.05) * 5));
                game.storyBoss.draw(shipGraphics);

                shipGraphics.dispose();
                break;
            }

            case LETTER: {

                g.setPaint(new RadialGradientPaint(
                    new Point2D.Float(400, 215), 200,
                    new float[]{0f, 1f},
                    new Color[]{new Color(255, 220, 140, 90), new Color(255, 220, 140, 0)}
                ));
                UI.pixelOval(g, 200, 15, 400, 400, true);

                g.setColor(new Color(236, 226, 200));
                g.fillRect(300, 150, 200, 130);

                g.setColor(new Color(222, 210, 180));
                g.fillPolygon(new int[]{300, 500, 400}, new int[]{150, 150, 225}, 3);

                g.setStroke(new BasicStroke(1.5f));
                g.setColor(new Color(170, 155, 125));
                g.drawRect(300, 150, 200, 130);
                g.drawLine(300, 150, 400, 225);
                g.drawLine(500, 150, 400, 225);
                g.drawLine(300, 280, 375, 215);
                g.drawLine(500, 280, 425, 215);

                g.setColor(new Color(170, 30, 40));
                UI.pixelOval(g, 386, 211, 28, 28, true);
                g.setColor(new Color(225, 95, 95));
                UI.pixelOval(g, 393, 218, 10, 10, true);
                break;
            }

            case EARTH:
                game.background.drawEarth(g, 400, 220, 120);
                break;

            case POD:
            case EMPTY_POD: {

                Graphics2D podGraphics = (Graphics2D) g.create();
                podGraphics.translate(0, (int) (Math.sin(frame * 0.04) * 6));

                podGraphics.setPaint(new RadialGradientPaint(
                    new Point2D.Float(400, 220), 190,
                    new float[]{0f, 1f},
                    new Color[]{new Color(255, 230, 170, 110), new Color(255, 230, 170, 0)}
                ));
                UI.pixelOval(podGraphics, 210, 30, 380, 380, true);

                podGraphics.setColor(new Color(70, 80, 100));
                UI.pixelFill(podGraphics, 300, 175, 200, 90, 90);

                podGraphics.setColor(new Color(130, 225, 255, 190));
                UI.pixelFill(podGraphics, 318, 188, 164, 64, 64);

                if (art == Story.Art.EMPTY_POD) {
                    // No one inside: dark glass, and her bracelet glinting
                    podGraphics.setColor(new Color(20, 30, 50, 200));
                    UI.pixelFill(podGraphics, 340, 200, 120, 40, 40);
                    podGraphics.setColor(UI.GOLD);
                    UI.pixelOval(podGraphics, 388, 226, 16, 10, false);
                    if (frame % 50 < 10) {
                        podGraphics.setColor(Color.WHITE);
                        podGraphics.fillRect(400, 222, 4, 4);
                    }
                } else {
                    podGraphics.setColor(new Color(255, 240, 200, 160));
                    UI.pixelFill(podGraphics, 340, 200, 120, 40, 40);
                }

                podGraphics.setColor(new Color(255, 90, 90));
                UI.pixelOval(podGraphics, 309, 216, 6, 6, true);
                UI.pixelOval(podGraphics, 485, 216, 6, 6, true);

                podGraphics.dispose();
                break;
            }

            case WORMHOLE:
                game.background.drawWormhole(g, 400, 220, 135);
                break;

            case SIGNAL:
                drawSignal(g, frame);
                break;

            default:
                break;
        }
    }
}
