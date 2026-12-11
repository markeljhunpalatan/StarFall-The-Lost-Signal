package starlightrescue;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.Composite;
import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.List;

/**
 * The space battle and its HUD: health, score, the objective, ammo, the quick shop, the
 * abilities, the boss warning, the radio and the effects.
 */
final class BattleScreen extends Screen {

    private BufferedImage damageImage;

    BattleScreen(Screens screens) {
        super(screens);
    }

    @Override
    void draw(Graphics2D g) {
        drawGameplay(g);
    }

    void drawGameplay(Graphics2D g) {

        // The world shakes a little when something big happens; the HUD does not
        Graphics2D world = (Graphics2D) g.create();

        if (game.shakeTimer > 0) {
            world.translate(game.random.nextInt(7) - 3, game.random.nextInt(7) - 3);
        }

        // The wormhole's surge: rings closing in, then a shockwave rolling out (in its mission)
        game.surges.draw(world);

        // A solar flare's star swells at the edge of the screen, behind everything
        SolarFlare flare = game.flares.flare;
        if (flare != null) {
            flare.drawBehind(world, game.frame);
        }

        // A nebula drifting across, behind the aliens
        Nebula nebula = game.nebulae.nebula;
        if (nebula != null) {
            nebula.drawBack(world, game.frame);
        }

        for (Hazard hazard : game.hazards) {
            if (!hazard.isWarning()) {
                hazard.draw(world);
            }
        }

        // The TRACTOR BEAM's light goes under the pickups it holds
        for (PowerUp powerUp : game.powerUps) {
            powerUp.drawBeam(world, game.player.getCenterX(), game.player.getCenterY() + 6);
        }

        for (PowerUp powerUp : game.powerUps) {
            powerUp.draw(world);
        }

        for (Enemy enemy : game.enemies) {
            enemy.draw(world);
        }

        if (game.boss != null) {

            int bcx = game.boss.getX() + game.boss.getWidth() / 2;
            int bcy = game.boss.getY() + game.boss.getHeight() / 2;

            for (Guardian guard : game.guardians) {
                guard.draw(world, bcx, bcy);
            }

            game.boss.draw(world);
        }

        // A thin veil of the nebula over the aliens in it (shots and your ship stay clear)
        if (nebula != null) {
            nebula.drawVeil(world);
        }

        if (game.ally != null && game.currentState != GamePanel.GameState.GAME_OVER) {
            game.ally.draw(world);
        }

        for (Bullet bullet : game.bullets) {
            bullet.draw(world);
        }

        if (game.laserFlash > 0 && game.currentState == GamePanel.GameState.PLAYING) {
            drawLaserBeam(world);
        }

        // The max weapons: the Tempest Chain's lightning, and the Starfall Lance's beam and charge
        drawLightning(world);
        if (game.lanceFlash > 0) {
            drawLance(world);
        }
        if (game.lanceCharge > GamePanel.LANCE_TAP && game.currentState == GamePanel.GameState.PLAYING) {
            drawLanceCharge(world);
        }

        for (BossBullet shot : game.enemyBullets) {
            shot.draw(world);
        }

        drawOverdriveTrail(world);

        if (game.currentState != GamePanel.GameState.GAME_OVER) {
            game.shopFx.drawBehind(world, game.player);
            game.player.draw(world);
            game.shopFx.drawFront(world, game.player);

            // Systems a solar flare knocked out crackle with the star's light
            for (int part = 0; part < ShipParts.COUNT; part++) {
                if (game.flares.offline(part) && (game.frame / 5 + part) % 4 != 0) {
                    SolarFlare.drawSparks(world, game.player, part, game.flares.offlineColor(part), game.frame);
                }
            }
        }

        for (Explosion explosion : game.explosions) {
            explosion.draw(world);
        }

        // Picture bursts: weapon impacts and the star-burst explosions
        world.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,
                               java.awt.RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        for (FrameEffect effect : game.effects) {
            effect.draw(world);
        }

        world.setFont(UI.bold(14f));

        for (GamePanel.FloatingText text : game.floatingTexts) {
            int a = Math.min(255, text.life * 6);
            world.setColor(new Color(0, 0, 0, a / 2));
            UI.center(world, text.text, (int) text.x + 1, (int) text.y + 1);
            world.setColor(UI.alpha(text.color, a));
            UI.center(world, text.text, (int) text.x, (int) text.y);
        }

        world.dispose();

        // The flare's wave sweeps over the battle, and the screen lights up as it hits
        if (flare != null) {
            flare.drawFront(g);
        }
        SolarFlare.drawFlash(g, game.flares.flashColor, game.flares.flash / (double) FlareDirector.FLASH_TICKS);

        // Inside a nebula, the edges of the screen take on its colour
        if (nebula != null && game.nebulae.inside) {
            nebula.drawInside(g, game.frame);
        }

        // Meteor warnings sit on the screen edge, so they don't shake
        for (Hazard hazard : game.hazards) {
            if (hazard.isWarning()) {
                hazard.draw(g);
            }
        }

        drawDamageEffects(g);
        drawTopHud(g);
        drawQuestTracker(g);
        drawAbilities(g);
        drawBottomHud(g);

        boolean inPlay = game.currentState == GamePanel.GameState.PLAYING || game.currentState == GamePanel.GameState.PAUSED;
        if (flare != null && inPlay) {
            flare.drawWarning(g, game.frame, game.flares.counterTip());
        } else if (inPlay && game.flares.forecasting()) {
            drawFlareForecast(g);
        }
        if (nebula != null && inPlay && (game.nebulae.inside || nebula.justArrived())) {
            nebula.drawNotice(g, game.nebulae.inside, game.frame);
        }

        if (game.currentState != GamePanel.GameState.PAUSED) {
            if (game.warningTimer <= 0 && game.bossIncoming <= 0) {
                drawBanner(g);              // (it waits until a boss's warning has gone)
            }
            drawBossWarning(g);
        }

        drawAutopilotChip(g);
        drawBossCinematic(g);
        drawMoveWarning(g);
        drawRadio(g);
        drawToasts(g);
    }

    /**
     * The forecast a few seconds before a solar flare: which star, what it will knock out,
     * and how to beat it with what the ship has.
     */
    private void drawFlareForecast(Graphics2D g) {

        SolarFlare.Star star = game.flares.nextStar;
        int w = 268;
        int x = W / 2 - w / 2;
        int y = 64;
        int h = 58;
        int shown = 230;
        g.setColor(new Color(10, 8, 20, Math.min(200, shown)));
        UI.pixelFill(g, x, y, w, h, 12);
        g.setStroke(new BasicStroke(1.2f));
        g.setColor(UI.alpha(star.color, Math.min(170, shown)));
        UI.pixelDraw(g, x, y, w, h, 12);

        UI.icon(g, UI.Icon.STAR, x + 18, y + 16, 12, star.color);
        String title = "SOLAR FLARE IN " + game.flares.forecastSeconds() + "s";
        g.setFont(UI.bold(12f));
        g.setColor(star.color);
        g.drawString(title, x + 32, y + 20);

        String what = star.title + ": " + star.hitsText().toLowerCase() + " offline for " + star.outageSeconds + "s";
        UI.fit(g, what, false, 10f, w - 44);
        g.setColor(UI.TEXT);
        g.drawString(what, x + 32, y + 34);

        String tip = "Counter: " + game.flares.counterTip();
        UI.fit(g, tip, false, 10f, w - 44);
        g.setColor(UI.GREEN);
        g.drawString(tip, x + 32, y + 48);
    }

    /**
     * While the autopilot is switched on: a chip at the bottom right. Its light blinks green
     * while it flies, orange while it reboots after a hit, and red while damage keeps it down.
     */
    private void drawAutopilotChip(Graphics2D g) {

        if (!game.autopilot.engaged()) {
            return;
        }
        String fault = game.autopilot.fault();
        Color c;
        String note;
        if (fault == null) {
            c = UI.GREEN;
            note = game.controls.keyName(Controls.Action.AUTOPILOT) + " off";
        } else if (fault.equals("REBOOTING")) {
            c = UI.ORANGE;
            note = "Reboot " + game.autopilot.rebootSeconds() + "s";
        } else {
            c = UI.RED;
            String part = fault.substring(0, fault.lastIndexOf(' ')).toLowerCase();
            note = (fault.endsWith("OFFLINE") ? "Flare: " : "Repair ") + part;
        }

        int w = 190;
        int x = W - w - 14;
        int y = GamePanel.PLAY_BOTTOM - 34;
        g.setColor(new Color(8, 14, 30, 200));
        UI.pixelFill(g, x, y, w, 24, 10);
        g.setStroke(new BasicStroke(1.4f));
        g.setColor(UI.alpha(c, 200));
        UI.pixelDraw(g, x, y, w, 24, 10);
        int blink = (fault == null) ? 15 : 6;
        g.setColor((game.frame / blink) % 2 == 0 ? c : UI.alpha(c, 70));
        UI.pixelOval(g, x + 9, y + 8, 8, 8, true);
        g.setFont(UI.bold(11f));
        g.setColor(fault == null ? Color.WHITE : UI.alpha(Color.WHITE, 170));
        g.drawString("AUTOPILOT", x + 24, y + 16);
        g.setFont(UI.plain(10f));
        g.setColor(fault == null ? UI.MUTED : c);
        UI.right(g, note, x + w - 8, y + 16);
    }

    /**
     * A boss's entrance, like a film: black bars close in from the top and bottom, the light
     * falls on the boss as it slides in, it lands with a flash, and its name is shown.
     */
    private void drawBossCinematic(Graphics2D g) {

        Boss boss = game.boss;
        if (boss == null || game.bossDeathTimer > 0) {
            return;
        }
        double share = boss.introShare();
        if (share >= 1.0 && game.bossFlash <= 0) {
            return;
        }
        Rectangle b = boss.getBounds();
        Graphics2D d = (Graphics2D) g.create();
        d.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);

        if (share < 1.0) {
            // How far the bars have closed in: in at the start, out again at the very end
            double bars = (share < 0) ? 1.0 : Math.min(1.0, (1.0 - share) * 5);
            int bar = (int) Math.round(58 * bars);

            // The light on the boss: everything else dims
            float cx = (float) b.getCenterX();
            float cy = (float) b.getCenterY();
            float radius = (float) Math.max(b.width, b.height) * 1.6f + 60;
            d.setPaint(new java.awt.RadialGradientPaint(cx, cy, radius, new float[]{0f, 0.55f, 1f},
                new Color[]{new Color(0, 0, 0, 0), new Color(0, 0, 0, (int) (40 * bars)), new Color(0, 0, 0, (int) (130 * bars))}));
            d.fillRect(0, 0, W, H);

            d.setColor(Color.BLACK);
            d.fillRect(0, 0, W, bar);
            d.fillRect(0, H - bar, W, bar);

            // Its name, once it has landed: the letters spread out as it holds still
            if (share >= 0) {
                double in = Math.min(1.0, share * 4);
                double out = Math.min(1.0, (1.0 - share) * 6);
                int a = (int) (255 * Math.min(in, out));
                int slide = (int) Math.round((1 - in) * -60);
                int tx = Math.max(150, (b.x - 30) / 2) + slide;
                String name = boss.getName().toUpperCase();
                d.setFont(UI.bold(13f));
                d.setColor(UI.alpha(new Color(255, 120, 120), a));
                UI.tracked(d, "- BOSS -", tx, 238, 6f);
                d.setFont(UI.bold(30f));
                UI.fit(d, name, true, 30f, Math.max(200, b.x - 40 - 5 * name.length()));
                UI.title(d, name, tx, 282, (float) (2 + 3 * in), UI.alpha(Color.WHITE, a), UI.alpha(new Color(220, 40, 60), a), 3);
                d.setColor(UI.alpha(new Color(220, 40, 60), a));
                int lw = (int) Math.round(240 * in);
                d.fillRect(tx - lw / 2, 296, lw, 2);
                d.setFont(UI.bold(11f));
                d.setColor(UI.alpha(UI.CYAN, a));
                UI.center(d, boss.abilityText(), tx, 318);
            }
        }

        // The flash as it lands
        if (game.bossFlash > 0) {
            d.setColor(new Color(255, 255, 255, Math.min(150, game.bossFlash * 12)));
            d.fillRect(0, 0, W, H);
        }
        d.dispose();
    }

    /** Overdrive+'s trail of fire: glowing blobs that shrink and redden as they burn out. */
    private void drawOverdriveTrail(Graphics2D g) {

        for (double[] p : game.overdriveTrail) {
            double life = 1.0 - p[2] / GamePanel.TRAIL_LIFE;
            int r = (int) Math.round(5 + 9 * life);
            int x = (int) p[0];
            int y = (int) p[1];
            g.setColor(new Color(255, 120, 30, (int) (70 * life)));
            UI.pixelOval(g, x - r - 5, y - r - 5, (r + 5) * 2, (r + 5) * 2, true);
            g.setColor(new Color(255, (int) (150 + 90 * life), 70, (int) (190 * life)));
            UI.pixelOval(g, x - r, y - r, r * 2, r * 2, true);
            if (life > 0.5) {
                g.setColor(new Color(255, 250, 220, (int) (230 * life)));
                UI.pixelOval(g, x - r / 3, y - r / 3, r * 2 / 3 + 1, r * 2 / 3 + 1, true);
            }
        }
    }

    /** The Tempest Chain's lightning (see WeaponArt.drawBolt). */
    private void drawLightning(Graphics2D g) {

        if (game.lightning.isEmpty()) {
            return;
        }
        Graphics2D d = (Graphics2D) g.create();
        d.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
        // (a mastered Tempest Chain's lightning is gold)
        Color ship = game.weapons.mastered(MaxWeapon.TEMPEST_CHAIN) ? WeaponArt.boltColor(Mastery.GOLD_HUE)
                   : WeaponArt.boltColor(game.player != null ? game.player.getShotHue() : -1f);
        for (double[] bolt : game.lightning) {
            WeaponArt.drawBolt(d, bolt, ship);
        }
        d.dispose();
    }

    /** The Starfall Lance's beam, right across the screen, fading out after it fires. */
    private void drawLance(Graphics2D g) {
        WeaponArt.drawLanceBeam(g, game.lanceStartX, W, game.lanceY, game.lanceHalf,
                                game.lanceFlash / (double) GamePanel.LANCE_FLASH, game.weapons.mastered(MaxWeapon.STARFALL_LANCE));
    }

    /** The Starfall Lance charging: a growing light at the ship's nose, sparks drawn into it, and a charge bar. */
    private void drawLanceCharge(Graphics2D g) {

        double power = Math.min(1.0, game.lanceCharge / (double) GamePanel.LANCE_FULL);
        boolean full = power >= 1.0;
        WeaponArt.drawLanceCharge(g, game.player.getBulletX(), game.player.getBulletY(), power, game.frame);

        // The charge bar above the ship (it flashes when full)
        Rectangle ship = game.player.getBounds();
        int bw = 56;
        int bx = ship.x + ship.width / 2 - bw / 2;
        int by = ship.y - 14;
        g.setColor(new Color(0, 0, 0, 150));
        UI.pixelFill(g, bx, by, bw, 6, 6);
        g.setColor(full && (game.frame / 4) % 2 == 0 ? Color.WHITE : UI.GOLD);
        UI.pixelFill(g, bx, by, (int) (bw * power), 6, 6);
        g.setStroke(new BasicStroke(1f));
    }

    /**
     * The laser beam, from the nose of the ship to the right edge, fading between pulses.
     * The orb's beam is violet and thick; the built-in laser cannon's beam is cyan and thinner.
     */
    private void drawLaserBeam(Graphics2D g) {

        int x0 = game.player.getBulletX();
        double fade = game.laserFlash / (double) GamePanel.LASER_FLASH;

        boolean cannon = game.laserFromCannon;

        Color outer = cannon ? new Color(90, 230, 255) : new Color(200, 90, 255);
        Color body  = cannon ? new Color(150, 245, 255) : new Color(255, 120, 245);

        // The beams sit side by side, centred on the ship
        int beams = game.laserBeamCount;

        for (int b = 0; b < beams; b++) {

            int y = (int) Math.round(game.player.getCenterY()
                                     + (b - (beams - 1) / 2.0) * GamePanel.LASER_BEAM_SPACING);

            // The thin cannon beam has no wide glow
            if (!cannon) {
                g.setColor(new Color(outer.getRed(), outer.getGreen(), outer.getBlue(), (int) (70 * fade)));
                g.fillRect(x0, y - 9, W - x0, 18);
            }

            g.setColor(new Color(body.getRed(), body.getGreen(), body.getBlue(), (int) ((cannon ? 170 : 200) * fade)));
            g.fillRect(x0, y - (cannon ? 2 : 3), W - x0, cannon ? 4 : 6);

            g.setColor(new Color(255, 255, 255, (int) (255 * fade)));
            g.fillRect(x0, y - 1, W - x0, 2);

            // Glowing emitter at the nose of the ship
            g.setColor(new Color(255, 200, 250, (int) (200 * fade)));
            UI.pixelOval(g, x0 - 5, y - 5, 12, 12, true);
        }
    }

    /** The two full-power abilities, shown in the top-right corner once every upgrade track is maxed. */
    private void drawAbilities(Graphics2D g) {

        if (!game.weapons.hasFullPower()) {
            return;
        }

        drawAbility(g, Layout.ABILITY_SLOTS[0], key(Controls.Action.NOVA), "Nova", UI.ORANGE,
                    game.novaCooldown, GamePanel.NOVA_COOLDOWN, false);
        drawAbility(g, Layout.ABILITY_SLOTS[1], key(Controls.Action.OVERDRIVE),
                    game.weapons.overdrivePlus() ? "Overdrive+" : "Overdrive", UI.CYAN,
                    game.overdriveCooldown, GamePanel.OVERDRIVE_COOLDOWN, game.overdriveTimer > 0);
    }

    private void drawAbility(Graphics2D g, Rectangle r, String key, String name, Color accent,
                             int cooldown, int total, boolean active) {

        boolean ready = (cooldown == 0);
        Color glassColor = ready ? accent : new Color(90, 98, 130);

        UI.glass(g, r.x, r.y, r.width, r.height, 12, glassColor);

        if (active) {
            g.setColor(UI.alpha(accent, 50));
            UI.pixelFill(g, r.x, r.y, r.width, r.height, 12);
        }

        // Key badge, name and status
        g.setColor(new Color(255, 255, 255, 36));
        UI.pixelFill(g, r.x + 4, r.y + 4, 14, 14, 5);
        g.setFont(UI.bold(10f));
        g.setColor(Color.WHITE);
        UI.center(g, key, r.x + 11, r.y + 15);

        g.setFont(UI.bold(10f));
        g.setColor(ready ? Color.WHITE : UI.MUTED);
        g.drawString(name, r.x + 22, r.y + 15);

        String status;

        if (active) {
            status = "ACTIVE " + (int) Math.ceil(game.overdriveTimer / (double) GamePanel.TICKS_PER_SECOND) + "s";
        } else if (ready) {
            status = "READY";
        } else {
            status = (int) Math.ceil(cooldown / (double) GamePanel.TICKS_PER_SECOND) + "s";
        }

        g.setFont(UI.bold(9f));
        g.setColor(ready || active ? accent : UI.MUTED);
        g.drawString(status, r.x + 22, r.y + 28);

        // Recharge bar along the bottom
        double fraction = ready ? 1.0 : 1.0 - cooldown / (double) total;
        g.setColor(new Color(255, 255, 255, 40));
        UI.pixelFill(g, r.x + 6, r.y + r.height - 6, r.width - 12, 3, 3);
        g.setColor(accent);
        UI.pixelFill(g, r.x + 6, r.y + r.height - 6, (int) ((r.width - 12) * fraction), 3, 3);
    }

    /** A red flash when you are hit, and a red pulse while you are on your last life. */
    private void drawDamageEffects(Graphics2D g) {

        int alpha = game.hurtFlash * 7;

        if (game.lives == 1 && game.currentState == GamePanel.GameState.PLAYING) {
            alpha = Math.max(alpha, 50 + (int) (Math.sin(game.frame * 0.12) * 40));
        }

        if (alpha <= 0) {
            return;
        }

        // The red edge is painted once; here it is only faded in and out
        if (damageImage == null) {
            damageImage = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
            Graphics2D d = damageImage.createGraphics();
            d.setPaint(new RadialGradientPaint(new Point2D.Float(W / 2f, H / 2f), W * 0.72f,
                new float[]{0f, 0.6f, 1f},
                new Color[]{new Color(255, 30, 50, 0), new Color(255, 30, 50, 0), new Color(255, 30, 50, 200)}));
            d.fillRect(0, 0, W, H);
            d.dispose();
        }

        Composite old = g.getComposite();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.min(200, alpha) / 200f));
        g.drawImage(damageImage, 0, 0, null);
        g.setComposite(old);
    }

    private void drawTopHud(Graphics2D g) {

        UI.glass(g, 8, 6, 784, 54, 16, UI.CYAN);

        hudLabel(g, "Score", 24, 24);
        g.setFont(UI.bold(11f));
        g.setColor(UI.GOLD);
        g.drawString("LV " + game.hangar.playerLevel(), 66, 24);
        g.setFont(UI.bold(20f));
        g.setColor(Color.WHITE);
        g.drawString(fmt(game.score), 24, 48);

        hudLabel(g, "Credits", 132, 24);
        UI.icon(g, UI.Icon.COIN, 140, 41, 13, UI.GOLD);
        g.setFont(UI.bold(18f));
        g.setColor(UI.GOLD);
        g.drawString(fmt(game.hangar.getCredits()), 152, 48);

        // The level bar: the XP earned towards the next level
        drawLevelBar(g, 24, 53, 226, 4, game.hangar, game.frame);

        drawObjective(g);

        // Lives
        for (int i = 0; i < GamePanel.MAX_LIVES; i++) {
            boolean full = i < game.lives;
            UI.icon(g, UI.Icon.HEART, 624 + i * 26, 22, 18, full ? UI.RED : new Color(70, 52, 78));
        }

        // Threat: goes up as the aliens get faster
        int threat = game.spawner.threatLevel();
        hudLabel(g, "Threat", 612, 51);

        for (int i = 0; i < 8; i++) {
            Color c = (i < threat) ? UI.mix(UI.GREEN, UI.RED, i / 7.0) : new Color(255, 255, 255, 28);
            g.setColor(c);
            UI.pixelFill(g, 654 + i * 16, 44, 12, 7, 7);
        }
    }

    /**
     * The current quest, under the top bar: what it asks for and how far you are.
     * It fades out of the way while your ship flies behind it. Hidden at the top level.
     */
    private void drawQuestTracker(Graphics2D g) {

        Upgrades ship = game.hangar;
        Quest quest = ship.currentQuest();

        if (quest == null) {
            return;
        }

        int x = 14;
        int y = 66;
        int w = 240;
        int h = 40;
        boolean done = ship.questDone();
        Color accent = done ? UI.GREEN : UI.GOLD;

        Composite old = g.getComposite();
        if (game.player.getBounds().intersects(new Rectangle(x - 6, y - 6, w + 12, h + 12))) {
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.3f));
        }

        UI.glass(g, x, y, w, h, 12, accent);
        UI.icon(g, done ? UI.Icon.STAR : UI.Icon.TARGET, x + 14, y + 14, 12, accent);

        g.setFont(UI.bold(10f));
        g.setColor(accent);
        g.drawString("QUEST FOR LEVEL " + (ship.playerLevel() + 1) + (done ? "  ·  DONE" : ""), x + 26, y + 17);

        g.setFont(UI.bold(11f));
        g.setColor(Color.WHITE);
        UI.right(g, Math.min(ship.getQuestProgress(), quest.target) + " / " + quest.target, x + w - 10, y + 17);

        g.setFont(UI.plain(11f));
        g.setColor(UI.TEXT);
        String text = done ? "Earn " + ship.xpToNextLevel() + " more XP to level up" : quest.text;
        g.drawString(text, x + 10, y + 31);

        UI.bar(g, x + 10, y + 34, w - 20, 3, ship.getQuestProgress() / (double) quest.target,
               accent, done ? UI.GREEN : UI.ORANGE, null);

        g.setComposite(old);
    }

    private void hudLabel(Graphics2D g, String text, int x, int y) {

        g.setFont(UI.bold(11f));
        g.setColor(UI.MUTED);
        g.drawString(text, x, y);
    }

    /** The centre of the top bar: the boss's health, or how far through the mission you are. */
    private void drawObjective(Graphics2D g) {

        int cx = 412;
        int barX = 262;
        int barW = 300;

        if (game.boss != null) {

            Boss boss = game.boss;
            g.setFont(UI.bold(13f));
            g.setColor(new Color(255, 200, 200));
            String rushStep = game.bossRush.active
                ? (game.bossRush.beaten + 1) + "/" + BossRush.BOSSES + "  " : "";
            UI.center(g, rushStep + capitalizeWords(boss.getName()), cx, 24);

            UI.bar(g, barX, 31, barW, 15, boss.getHealth() / (double) boss.getMaxHealth(),
                   new Color(170, 20, 40), UI.RED, fmt(boss.getHealth()) + " / " + fmt(boss.getMaxHealth()));

            // Phase markers at two-thirds and one-third health
            g.setColor(new Color(255, 255, 255, 120));
            g.fillRect(barX + barW / 3, 31, 2, 15);
            g.fillRect(barX + barW * 2 / 3, 31, 2, 15);

            // Its energy shield (against a strong ship): a cyan bar under the health bar
            if (boss.getMaxShield() > 0) {
                UI.bar(g, barX, 49, barW, 4, boss.getShield() / (double) boss.getMaxShield(),
                       new Color(60, 170, 255), UI.CYAN, null);
            }

            if (!game.guardians.isEmpty()) {
                UI.icon(g, UI.Icon.SHIELD, barX + barW + 16, 38, 14, UI.CYAN);
                g.setFont(UI.bold(12f));
                g.setColor(UI.CYAN);
                g.drawString("x" + game.guardians.size(), barX + barW + 26, 43);
            }

            return;
        }

        String label;
        String barText;
        double fraction;
        Color c1;
        Color c2;

        if (game.bossRush.active) {

            label = "Boss Rush  " + time(game.hardcoreTicks);
            fraction = game.bossRush.beaten / (double) BossRush.BOSSES;
            barText = game.bossRush.beaten + " of " + BossRush.BOSSES + " bosses down";
            c1 = UI.MAGENTA;
            c2 = UI.VIOLET;

        } else if (game.selectedMode == GamePanel.GameMode.HARDCORE) {

            label = "Endless survival  " + time(game.hardcoreTicks);
            fraction = Math.min(1.0, game.enemiesSinceBoss / (double) game.bossSpawnThreshold);
            barText = "Next boss";
            c1 = UI.ORANGE;
            c2 = UI.RED;

        } else {

            if (game.selectedMode == GamePanel.GameMode.ADVENTURE && game.mission != null) {
                label = "Mission " + game.missionNumber + ": " + capitalizeWords(game.missionName);
            } else if (game.rounds.endlessLevel()) {
                label = capitalizeWords(game.missionName) + "  ·  Round " + (game.levelRound + 1);
            } else {
                label = capitalizeWords(game.missionName);
            }

            fraction = game.rounds.endlessLevel() ? game.rounds.roundProgress() : game.progress();
            c1 = UI.BLUE;
            c2 = UI.CYAN;

            if (game.rounds.endlessLevel()) {
                int inRound = Math.max(0, game.rounds.roundKills());
                barText = (inRound >= game.missionTarget)
                    ? "Destroy the boss to end the round"
                    : inRound + " / " + game.missionTarget + " aliens this round";
            } else if (game.mission != null && game.mission.objective == Mission.Objective.SURVIVE) {
                int left = Math.max(0, game.mission.target - game.missionTicks / GamePanel.TICKS_PER_SECOND);
                barText = left + "s to the wormhole";
            } else {
                barText = Math.min(game.enemiesDefeated, game.missionTarget) + " / " + game.missionTarget + " aliens";
            }
        }

        g.setFont(UI.bold(13f));
        g.setColor(UI.TEXT);
        UI.center(g, label, cx, 24);
        UI.bar(g, barX, 31, barW, 15, fraction, c1, c2, barText);
    }

    private void drawBottomHud(Graphics2D g) {

        UI.glass(g, 8, 544, 336, 52, 16, UI.CYAN);

        drawAmmo(g);
        drawBoostGauge(g);
        drawSystems(g);

        for (int i = 0; i < Layout.QUICK_SLOTS.length; i++) {
            drawQuickSlot(g, i);
        }

        if (game.currentState != GamePanel.GameState.GAME_OVER) {
            game.shopFx.drawHud(g, game.player);     // bought ammo flying out of the gauge into the ship
        }
    }

    private void drawAmmo(Graphics2D g) {

        // While the laser beam lasts, its timer takes the place of the ammo gauge
        if (game.laserTimer > 0) {

            double left = game.laserTimer / (double) GamePanel.LASER_TICKS;

            hudLabel(g, "Laser  " + game.controls.keyName(Controls.Action.SWITCH_WEAPON) + " off", 20, 563);
            g.setFont(UI.bold(12f));
            g.setColor(UI.MAGENTA);
            UI.right(g, "Beam " + (int) Math.ceil(game.laserTimer / (double) GamePanel.TICKS_PER_SECOND) + "s", 168, 563);
            UI.bar(g, 20, 572, 148, 11, left, UI.mix(UI.VIOLET, UI.DARK, 0.3), UI.MAGENTA, null);
            return;
        }

        int max = game.upgrades.getAmmoMax();
        double fraction;
        String value;
        Color c1;
        Color c2;

        if (game.rapidTimer > 0) {
            fraction = 1.0;
            value = "Unlimited";
            c1 = UI.ORANGE;
            c2 = UI.GOLD;
        } else if (game.reloadTimer > 0) {
            boolean stalled = game.flares.offline(ShipParts.FEED);       // a solar flare stopped the reload
            fraction = 1.0 - game.reloadTimer / (double) game.reloadTotal;
            value = stalled ? "Feed offline" : "Reloading";
            c2 = stalled ? game.flares.offlineColor(ShipParts.FEED) : UI.GOLD;
            c1 = UI.mix(c2, UI.DARK, 0.3);
        } else {
            fraction = game.ammo / (double) max;
            value = game.ammo + " / " + max;
            Color c = fraction > 0.5 ? UI.GREEN : (fraction > 0.25 ? UI.GOLD : UI.RED);
            c1 = UI.mix(c, UI.DARK, 0.3);
            c2 = c;
        }

        // With CANNONS maxed, the label names the max weapon in use (C switches it)
        hudLabel(g, game.upgrades.maxWeaponReady() ? game.upgrades.getMaxWeapon().title : "Ammo", 20, 563);

        boolean low = game.reloadTimer == 0 && game.rapidTimer == 0 && game.ammo <= max / 4
                      && !game.flares.offline(ShipParts.FEED);

        if (low && (game.frame / 20) % 2 == 0) {
            g.setFont(UI.bold(11f));
            g.setColor(UI.RED);
            UI.right(g, "Press " + key(Controls.Action.RELOAD) + " to reload", 168, 563);
        } else {
            g.setFont(UI.bold(12f));
            g.setColor(Color.WHITE);
            UI.right(g, value, 168, 563);
        }

        UI.bar(g, 20, 572, 148, 11, fraction, c1, c2, null);
    }

    private void drawBoostGauge(Graphics2D g) {

        int cx = 192;
        int cy = 566;

        if (game.upgrades.getBoostLevel() == 0) {
            UI.icon(g, UI.Icon.ENGINE, cx, cy, 16, new Color(80, 88, 120));
            g.setFont(UI.bold(9f));
            g.setColor(new Color(90, 98, 130));
            UI.center(g, "Boost", cx, 591);
            return;
        }

        int total = Math.max(1, game.upgrades.getBoostCooldown());
        double ready = 1.0 - game.boostCooldown / (double) total;
        boolean broken = game.parts.enginesBroken();
        boolean offline = game.flares.offline(ShipParts.ENGINES);        // a solar flare knocked the engines out
        Color c = offline ? game.flares.offlineColor(ShipParts.ENGINES)
                : broken ? UI.RED : (ready >= 1.0 ? UI.CYAN : UI.MUTED);

        g.setStroke(new BasicStroke(3f));
        g.setColor(new Color(255, 255, 255, 30));
        UI.pixelOval(g, cx - 13, cy - 13, 26, 26, false);
        g.setColor(c);
        g.drawArc(cx - 13, cy - 13, 26, 26, 90, (int) (-360 * Math.min(1.0, ready)));

        UI.icon(g, UI.Icon.ENGINE, cx, cy, 14, c);

        g.setFont(UI.bold(9f));
        g.setColor(c);
        UI.center(g, offline ? "Offline" : broken ? "Broken" : "Shift", cx, 591);
    }

    private void drawSystems(Graphics2D g) {

        for (int part = 0; part < ShipParts.COUNT; part++) {

            int y = 557 + part * 14;
            ShipParts.State state = game.parts.state(part);
            Color c = stateColor(state);

            boolean blink = (state == ShipParts.State.BROKEN || state == ShipParts.State.CRITICAL)
                            && (game.frame / 15) % 2 == 0;

            if (game.flares.offline(part)) {
                drawOfflineSystem(g, part, y);
                continue;
            }

            UI.icon(g, PART_ICONS[part], 220, y + 1, 10, blink ? Color.WHITE : c);
            UI.bar(g, 232, y - 3, 76, 7, game.parts.get(part) / 100.0, UI.mix(c, UI.DARK, 0.3), c, null);

            g.setFont(UI.bold(10f));
            g.setColor(c);
            UI.right(g, game.parts.percent(part) + "%", 338, y + 4);
        }
    }

    /**
     * A system a solar flare knocked out: its row turns the star's colour, the bar fills as it
     * reboots (faster with AUTO-REPAIR), and the seconds left show where the percent was.
     */
    private void drawOfflineSystem(Graphics2D g, int part, int y) {

        Color c = game.flares.offlineColor(part);
        boolean blink = (game.frame / 12) % 2 == 0;
        boolean auto = game.flares.autoRepair() > 0;

        UI.icon(g, PART_ICONS[part], 220, y + 1, 10, blink ? Color.WHITE : c);

        // The label, with a thin line under it filling up as the system reboots
        g.setFont(UI.bold(9f));
        g.setColor(blink ? Color.WHITE : c);
        g.drawString(auto ? "AUTO-REBOOT" : "OFFLINE", 232, y + 2);
        g.setColor(UI.mix(c, UI.DARK, 0.7));
        g.fillRect(232, y + 4, 76, 2);
        g.setColor(c);
        g.fillRect(232, y + 4, (int) Math.round(76 * game.flares.rebootProgress(part)), 2);

        g.setFont(UI.bold(10f));
        g.setColor(c);
        UI.right(g, game.flares.secondsOffline(part) + "s", 338, y + 4);
    }

    private void drawQuickSlot(Graphics2D g, int i) {

        Rectangle r = Layout.QUICK_SLOTS[i];

        // The Boss Rush shuts the quick shop
        if (game.bossRush.active) {
            UI.glass(g, r.x, r.y, r.width, r.height, 14, new Color(70, 76, 104));
            UI.icon(g, QUICK_ICONS[i], r.x + 29, r.y + 27, 17, UI.alpha(UI.MUTED, 120));
            g.setFont(UI.bold(10f));
            g.setColor(UI.alpha(UI.MUTED, 170));
            g.drawString(QUICK_LABELS[i], r.x + 42, r.y + 20);
            UI.icon(g, UI.Icon.LOCK, r.x + 48, r.y + 32, 9, UI.alpha(UI.MUTED, 170));
            g.drawString("Shut", r.x + 56, r.y + 36);
            return;
        }

        int cost = game.quickShop.quickCost(i);
        boolean onWing = (i == 4 && game.ally != null);      // already hired: nothing to buy
        boolean cooling = !onWing && game.quickShop.coolingDown(i);
        boolean afford = !onWing && !cooling && game.hangar.getCredits() >= cost;
        Color accent = QUICK_COLORS[i];

        UI.glass(g, r.x, r.y, r.width, r.height, 14, afford ? accent : new Color(90, 98, 130));

        if (hover(r) && afford) {
            g.setColor(UI.alpha(accent, 40));
            UI.pixelFill(g, r.x, r.y, r.width, r.height, 14);
        }

        if (game.quickFlash[i] > 0) {
            g.setColor(new Color(255, 255, 255, game.quickFlash[i] * 8));
            UI.pixelFill(g, r.x, r.y, r.width, r.height, 14);
        }

        // Time left on rapid fire / shield, or the ally's health (which never refills)
        double active = 0;
        Color barColor = accent;

        if (i == 0 && game.rapidTimer > 0) {
            active = game.rapidTimer / (double) Math.max(10 * GamePanel.TICKS_PER_SECOND, game.rapidTimer);
        } else if (i == 1 && game.shieldTimer > 0) {
            active = game.shieldTimer / (15.0 * GamePanel.TICKS_PER_SECOND);
        } else if (onWing) {
            active = game.ally.getHealth() / (double) Ally.MAX_HEALTH;
            barColor = (active > 0.5) ? UI.GREEN : (active > 0.25 ? UI.GOLD : UI.RED);
        }

        // Restocking: a dark shade that drains away from the bottom up as the item gets ready
        if (cooling) {
            int shade = (int) Math.ceil(r.height * game.quickShop.cooldownLeft(i));
            Graphics2D d = (Graphics2D) g.create();
            d.clipRect(r.x, r.y, r.width, shade);
            d.setColor(new Color(4, 6, 16, 195));
            UI.pixelFill(d, r.x, r.y, r.width, r.height, 14);
            d.setColor(UI.alpha(accent, 90));
            d.fillRect(r.x + 8, r.y + shade - 2, r.width - 16, 2);           // the edge of the shade
            d.dispose();
        }

        if (active > 0) {
            g.setColor(barColor);
            UI.pixelFill(g, r.x + 10, r.y + r.height - 6, (int) ((r.width - 20) * active), 3, 3);
        }

        // Hotkey
        g.setColor(new Color(255, 255, 255, 36));
        UI.pixelFill(g, r.x + 5, r.y + 5, 15, 15, 6);
        g.setFont(UI.bold(10f));
        g.setColor(Color.WHITE);
        UI.center(g, String.valueOf(i + 1), r.x + 12, r.y + 16);

        UI.icon(g, QUICK_ICONS[i], r.x + 29, r.y + 27, 17, afford ? accent : UI.MUTED);

        g.setFont(UI.bold(10f));
        g.setColor((afford || onWing) ? Color.WHITE : UI.MUTED);
        g.drawString(QUICK_LABELS[i], r.x + 42, r.y + 20);

        if (onWing) {
            g.setFont(UI.bold(10f));
            g.setColor(UI.GREEN);
            g.drawString("On wing", r.x + 42, r.y + 36);
        } else if (cooling) {
            UI.icon(g, UI.Icon.CLOCK, r.x + 47, r.y + 32, 9, UI.alpha(accent, 220));
            g.setFont(UI.bold(11f));
            g.setColor(UI.TEXT);
            g.drawString(game.quickShop.cooldownSeconds(i) + "s", r.x + 55, r.y + 36);
        } else {
            UI.icon(g, UI.Icon.COIN, r.x + 47, r.y + 32, 9, UI.GOLD);
            g.setFont(UI.bold(11f));
            g.setColor(afford ? UI.GOLD : UI.RED);
            g.drawString(String.valueOf(cost), r.x + 55, r.y + 36);
        }
    }

    private void drawBanner(Graphics2D g) {

        if (game.bannerTimer <= 0) {
            return;
        }

        double fade = Math.min(1.0, Math.min(game.bannerTimer / 40.0,
                                             (GamePanel.BANNER_TIME - game.bannerTimer) / 30.0));
        int a = (int) (255 * Math.max(0.0, fade));

        g.setFont(UI.bold(16f));
        g.setColor(UI.alpha(UI.GOLD, a));
        UI.tracked(g, game.bannerTitle, W / 2, 238, 6f);

        g.setColor(UI.alpha(Color.WHITE, a / 4));
        g.fillRect(W / 2 - 150, 252, 300, 1);

        UI.fit(g, capitalizeWords(game.bannerSubtitle), true, 38f, 700);
        g.setColor(new Color(0, 0, 0, a / 2));
        UI.center(g, capitalizeWords(game.bannerSubtitle), W / 2 + 2, 298);
        g.setColor(UI.alpha(Color.WHITE, a));
        UI.center(g, capitalizeWords(game.bannerSubtitle), W / 2, 296);
    }

    /** The alarm before a boss: red at the edges of the screen, a warning band, and a countdown. */
    private void drawBossWarning(Graphics2D g) {

        if (game.bossIncoming <= 0) {
            return;
        }

        int shown = GamePanel.BOSS_ALARM_TICKS - game.bossIncoming;
        int a = Math.min(255, Math.min(shown, game.bossIncoming) * 12);
        double pulse = 0.5 + 0.5 * Math.sin(game.frame * 0.16);

        // Red light pulsing in from the edges of the screen
        Graphics2D v = (Graphics2D) g.create();
        int edge = (int) (90 * pulse * a / 255);
        for (int k = 0; k < 6; k++) {
            int alpha = Math.max(0, edge - k * 15);
            v.setColor(new Color(220, 20, 40, alpha));
            int inset = k * 10;
            v.fillRect(inset, inset, W - 2 * inset, 10);
            v.fillRect(inset, H - inset - 10, W - 2 * inset, 10);
            v.fillRect(inset, inset + 10, 10, H - 2 * inset - 20);
            v.fillRect(W - inset - 10, inset + 10, 10, H - 2 * inset - 20);
        }
        v.dispose();

        // A red band with moving hazard stripes
        g.setColor(new Color(120, 10, 25, Math.min(180, a)));
        g.fillRect(0, 150, W, 56);
        int offset = (game.frame * 2) % 28;
        g.setColor(new Color(255, 70, 80, Math.min(210, a)));
        for (int x = -28 + offset; x < W; x += 28) {
            g.fillPolygon(new int[]{x, x + 12, x + 20, x + 8}, new int[]{150, 150, 158, 158}, 4);
            g.fillPolygon(new int[]{x, x + 12, x + 20, x + 8}, new int[]{198, 198, 206, 206}, 4);
        }
        if ((game.bossIncoming / 10) % 2 == 0) {
            g.setFont(UI.bold(26f));
            g.setColor(UI.alpha(Color.WHITE, a));
            UI.tracked(g, "WARNING", W / 2, 186, 10f);
        }

        g.setFont(UI.bold(14f));
        g.setColor(UI.alpha(new Color(255, 190, 190), a));
        UI.center(g, "BOSS APPROACHING:  " + game.bossIncomingName.toUpperCase(), W / 2, 228);

        // The countdown, each number popping in
        int seconds = (int) Math.ceil(game.bossIncoming / (double) GamePanel.TICKS_PER_SECOND);
        double pop = 1.0 + 0.5 * Math.max(0, (game.bossIncoming % GamePanel.TICKS_PER_SECOND) - 45) / 15.0;
        g.setFont(UI.bold((float) (34 * pop)));
        g.setColor(UI.alpha(UI.ORANGE, a));
        UI.center(g, String.valueOf(seconds), W / 2, 274);
        g.setFont(UI.plain(11f));
        g.setColor(UI.alpha(UI.TEXT, a));
        UI.center(g, "Reload, repair and grab what you can: it brings escorts", W / 2, 298);
    }

    private void drawMoveWarning(Graphics2D g) {

        if (game.moveWarningTimer <= 0 || game.boss == null) {
            return;
        }

        g.setFont(UI.bold(13f));
        int tw = UI.width(g, game.moveWarning);
        int x = W / 2 - tw / 2 - 30;
        int width = tw + 50;
        double pulse = 0.5 + 0.5 * Math.sin(game.frame * 0.3);

        // Under a solar flare's warning while it shows
        Graphics2D d = (Graphics2D) g.create();
        if (game.flares.flare != null && game.flares.flare.warning()) {
            d.translate(0, 60);
        }

        d.setColor(new Color(40, 12, 10, 210));
        UI.pixelFill(d, x, 74, width, 28, 28);
        d.setStroke(new BasicStroke(1.6f));
        d.setColor(UI.alpha(UI.ORANGE, (int) (120 + 135 * pulse)));
        UI.pixelDraw(d, x, 74, width, 28, 28);

        d.setColor(UI.ORANGE);
        UI.pixelOval(d, x + 9, 80, 16, 16, true);
        d.setColor(UI.DARK);
        d.fillRect(x + 16, 83, 2, 6);
        d.fillRect(x + 16, 91, 2, 2);

        d.setColor(Color.WHITE);
        d.drawString(game.moveWarning, x + 34, 93);
        d.dispose();
    }

    private void drawRadio(Graphics2D g) {

        if (game.radioTimer <= 0) {
            return;
        }

        float alpha = (float) Math.min(1.0, game.radioTimer / 40.0);
        Graphics2D rg = (Graphics2D) g.create();
        rg.setComposite(java.awt.AlphaComposite.getInstance(java.awt.AlphaComposite.SRC_OVER, alpha));

        Color accent;

        if ("COMMAND".equals(game.radioSpeaker)) {
            accent = UI.CYAN;
        } else if ("PILOT".equals(game.radioSpeaker)) {
            accent = UI.GOLD;
        } else if ("WARNING".equals(game.radioSpeaker)) {
            accent = UI.RED;
        } else {
            accent = UI.MAGENTA;
        }

        // A long message gets a second line: the panel grows upward to fit it
        rg.setFont(UI.plain(13f));
        List<String> lines = wrap(rg, game.radioText, 420);
        int shown = Math.min(2, lines.size());
        int lift = (shown > 1) ? 18 : 0;
        int textWidth = 0;
        for (int i = 0; i < shown; i++) {
            textWidth = Math.max(textWidth, UI.width(rg, lines.get(i)));
        }
        int width = Math.max(220, Math.min(420, textWidth) + 74);

        UI.glass(rg, 16, 476 - lift, width, 56 + lift, 16, accent);

        // Speaker avatar with a little signal wave
        int mid = 504 - lift / 2;
        rg.setColor(UI.alpha(accent, 60));
        UI.pixelOval(rg, 26, mid - 16, 32, 32, true);
        rg.setStroke(new BasicStroke(1.6f));
        rg.setColor(accent);

        for (int i = 0; i < 5; i++) {
            int h = 4 + (int) (Math.abs(Math.sin(game.frame * 0.25 + i)) * 10);
            rg.drawLine(33 + i * 4, mid - h / 2, 33 + i * 4, mid + h / 2);
        }

        rg.setFont(UI.bold(11f));
        rg.setColor(accent);
        UI.trackedLeft(rg, game.radioSpeaker, 68, 498 - lift, 1.5f);

        rg.setFont(UI.plain(13f));
        rg.setColor(Color.WHITE);
        for (int i = 0; i < shown; i++) {
            String line = lines.get(i) + ((i == shown - 1 && lines.size() > shown) ? "..." : "");
            rg.drawString(line, 68, 518 - lift + i * 18);
        }

        rg.dispose();
    }

    private void drawToasts(Graphics2D g) {

        if (game.pickupTimer > 0) {
            int a = (int) (255 * Math.min(1.0, game.pickupTimer / 30.0));
            boolean flareWarning = game.flares.flare != null && game.flares.flare.warning();
            int y = flareWarning ? 186 : 128;               // below a solar flare's warning while it shows
            g.setFont(UI.bold(15f));
            g.setColor(new Color(0, 0, 0, a / 2));
            UI.center(g, game.pickupText, W / 2 + 1, y + 1);
            g.setColor(UI.alpha(Color.WHITE, a));
            UI.center(g, game.pickupText, W / 2, y);
        }

        if (game.systemAlertTimer > 0) {

            int a = (int) (255 * Math.min(1.0, game.systemAlertTimer / 30.0));
            g.setFont(UI.bold(12f));
            int tw = UI.width(g, game.systemAlert);
            int x = W / 2 - tw / 2 - 26;

            g.setColor(new Color(60, 10, 18, Math.min(220, a)));
            UI.pixelFill(g, x, 140, tw + 44, 24, 24);

            boolean blink = (game.frame / 8) % 2 == 0;
            g.setStroke(new BasicStroke(1.4f));
            g.setColor(UI.alpha(UI.RED, blink ? a : a / 2));
            UI.pixelDraw(g, x, 140, tw + 44, 24, 24);

            UI.icon(g, UI.Icon.WRENCH, x + 14, 152, 12, UI.alpha(UI.RED, a));
            g.setColor(UI.alpha(Color.WHITE, a));
            g.drawString(game.systemAlert, x + 28, 157);
        }
    }
}
