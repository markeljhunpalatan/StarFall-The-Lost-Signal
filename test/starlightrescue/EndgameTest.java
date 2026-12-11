package starlightrescue;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Properties;

/**
 * The end-game for ships at the top level: star ranks, the paint shop, the Boss Rush, the
 * daily bounties, weapon mastery, Overdrive+, and the Pilot level screen that leads to them.
 * EndgameTest <dir>
 */
public class EndgameTest {

    /** A Hardcore battle in a fully upgraded ship at the top level. */
    static GamePanel topBattle() {
        GamePanel p = Shots.battle(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.MODERATE);
        AutopilotTest.maxShip(p.upgrades);
        p.enemies.clear();
        p.hazards.clear();
        p.enemyBullets.clear();
        p.spawnCooldown = 99999;
        p.bannerTimer = 0;
        return p;
    }

    static Enemy alien(GamePanel p, double x, double y) {
        Enemy e = p.spawner.makeAlien(Enemy.Type.GUNNER);
        e.placeAt(x, y);
        e.setToughness(40);
        p.enemies.add(e);
        return e;
    }

    /** A picture of the ship as the player sees it, to tell paints apart. */
    static long shipPicture(Player player) {
        BufferedImage img = new BufferedImage(300, 200, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        java.awt.Rectangle b = player.getBounds();
        g.translate(150 - b.x - b.width / 2, 100 - b.y - b.height / 2);
        player.drawPlain(g);
        g.dispose();
        long sum = 0;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                sum = sum * 31 + img.getRGB(x, y);
            }
        }
        return sum;
    }

    /** Clears a boss for the next one (its health gone), and steps until the Boss Rush counts it. */
    static void beatBoss(GamePanel p) {
        int before = p.bossRush.beaten;
        for (int i = 0; i < 60 * 15 && p.boss == null; i++) {
            p.lives = GamePanel.MAX_LIVES;
            p.step();
        }
        for (int i = 0; i < 3000 && p.bossRush.beaten == before; i++) {
            p.lives = GamePanel.MAX_LIVES;
            if (p.boss != null && !p.boss.isEntering() && p.bossDeathTimer == 0) {
                p.boss.takeDamage(9999999);
            }
            p.step();
        }
    }

    public static void main(String[] a) throws Exception {
        Shots.requireFolder(a);
        String dir = a[0];

        // ----- Star ranks: XP past level 10 -----
        GamePanel s = new GamePanel();
        s.gameTimer.stop();
        Upgrades top = s.hangar;
        Shots.check(top.starRank() == 0 && top.xpToNextStar() == 0, "below the top level there are no stars");
        AutopilotTest.maxShip(top);
        int past = top.getXp() - Upgrades.LEVEL_XP[Upgrades.MAX_PLAYER_LEVEL - 1];
        top.addXp(-past);
        Shots.check(top.isTopLevel() && top.starRank() == 0 && top.xpToNextStar() == Upgrades.STAR_XP,
                    "at level 10 the first star is " + Upgrades.STAR_XP + " XP away (" + top.xpToNextStar() + ")");
        int plain = top.withSalvage(1000);
        int restockPlain = s.quickShop.restockTicks(0);
        top.addXp(Upgrades.STAR_XP * 3 + 250);
        Shots.check(top.starRank() == 3, "3,250 XP past the top: star 3 (" + top.starRank() + ")");
        Shots.check(top.xpToNextStar() == 750, "750 XP to star 4 (" + top.xpToNextStar() + ")");
        Shots.check(top.withSalvage(1000) == plain + 60, "+6% credits at star 3 (" + plain + " -> " + top.withSalvage(1000) + ")");
        Shots.check(s.quickShop.restockTicks(0) < restockPlain, "restocks are quicker (" + restockPlain + " -> " + s.quickShop.restockTicks(0) + " ticks)");
        top.addXp(Upgrades.STAR_XP * 50);
        Shots.check(top.starRank() == Upgrades.MAX_STARS && top.maxStars() && top.xpToNextStar() == 0, "the stars stop at " + Upgrades.MAX_STARS);

        // A star rank earned in battle says so
        GamePanel b = topBattle();
        b.upgrades.addXp(-(b.upgrades.getXp() - Upgrades.LEVEL_XP[Upgrades.MAX_PLAYER_LEVEL - 1]) + Upgrades.STAR_XP - 10);
        b.progression.gainXp(20);
        Shots.check(b.bannerTitle.equals("STAR RANK 1"), "earning a star shows a banner (" + b.bannerTitle + ")");

        // ----- The paint shop -----
        GamePanel ps = new GamePanel();
        ps.gameTimer.stop();
        ps.currentState = GamePanel.GameState.MENU;
        Shots.check(!ps.paintShop.open(GamePanel.GameState.MENU) && ps.currentState == GamePanel.GameState.MENU,
                    "a ship below level 10 can't open the paint shop");
        AutopilotTest.maxShip(ps.hangar);
        long factory = shipPicture(ps.previewPlayer);
        Shots.check(ps.paintShop.open(GamePanel.GameState.MENU) && ps.currentState == GamePanel.GameState.PAINT_SHOP, "at level 10 it opens");
        ps.hangar.setCredits(Paint.CRIMSON.price + 100);
        ps.paintShop.choose(Paint.CRIMSON);
        Shots.check(ps.hangar.livery.owns(Paint.CRIMSON) && ps.hangar.livery.fitted(Paint.Slot.HULL) == Paint.CRIMSON,
                    "buying Crimson fits it");
        Shots.check(ps.hangar.getCredits() == 100, "and costs " + Paint.CRIMSON.price + " (" + ps.hangar.getCredits() + " left)");
        Shots.check(shipPicture(ps.previewPlayer) != factory, "the ship looks different in Crimson");
        ps.paintShop.choose(Paint.ARCTIC);
        Shots.check(!ps.hangar.livery.owns(Paint.ARCTIC) && ps.hangar.getCredits() == 100 && ps.paintShop.message.contains("MORE CREDITS"),
                    "too few credits: nothing bought (" + ps.paintShop.message + ")");
        ps.hangar.setCredits(99999);
        ps.paintShop.choose(Paint.GOLD_LEAF);
        Shots.check(!ps.hangar.livery.owns(Paint.GOLD_LEAF) && ps.hangar.getCredits() == 99999 && ps.paintShop.message.contains("BOUNTY"),
                    "a bounty paint can't be bought (" + ps.paintShop.message + ")");
        ps.paintShop.choose(Paint.HULL_FACTORY);
        Shots.check(ps.hangar.livery.fitted(Paint.Slot.HULL) == Paint.HULL_FACTORY && ps.hangar.getCredits() == 99999,
                    "the factory paint is free to go back to");
        ps.paintShop.choose(Paint.CRIMSON);
        Shots.check(ps.hangar.livery.fitted(Paint.Slot.HULL) == Paint.CRIMSON && ps.hangar.getCredits() == 99999, "an owned paint is fitted again for free");
        ps.paintShop.showSlot(Paint.Slot.DECAL);
        ps.paintShop.choose(Paint.DECAL_WINGS);
        ps.paintShop.showSlot(Paint.Slot.SHOTS);
        ps.paintShop.choose(Paint.SHOTS_GREEN);
        ps.paintShop.showSlot(Paint.Slot.FLAME);
        ps.paintShop.choose(Paint.FLAME_ICE);
        for (int i = 0; i < 20; i++) ps.step();
        Shots.save(Shots.paint(ps), dir + "/paint_shop.png");
        // Saved and loaded with the ship; another ship keeps its own paint
        Properties props = new Properties();
        ps.hangar.save(props, "t.");
        Upgrades copy = Upgrades.levelShip(new int[]{1, 1, 1, 0}, ps.hangar.getPriceScale());
        copy.load(props, "t.");
        Shots.check(copy.livery.fitted(Paint.Slot.HULL) == Paint.CRIMSON && copy.livery.fitted(Paint.Slot.DECAL) == Paint.DECAL_WINGS
                    && copy.livery.fitted(Paint.Slot.SHOTS) == Paint.SHOTS_GREEN && copy.livery.fitted(Paint.Slot.FLAME) == Paint.FLAME_ICE
                    && copy.livery.owns(Paint.CRIMSON) && !copy.livery.owns(Paint.ARCTIC), "the paint job is saved and loaded");
        Shots.check(ps.profileFor(GamePanel.GameMode.ADVENTURE, GamePanel.Difficulty.MODERATE) != ps.hangar
                    && ps.profileFor(GamePanel.GameMode.ADVENTURE, GamePanel.Difficulty.MODERATE).livery.isFactory()
                    || ps.hangar == ps.profileFor(GamePanel.GameMode.ADVENTURE, GamePanel.Difficulty.MODERATE),
                    "other ships keep their own paint");
        ps.paintShop.close();
        Shots.check(ps.currentState == GamePanel.GameState.MENU, "BACK returns where it came from");

        // ----- The Boss Rush -----
        GamePanel r = new GamePanel();
        r.gameTimer.stop();
        Shots.check(!r.bossRush.start(1), "a ship below level 10 can't fly the Boss Rush");
        Upgrades rushShip = r.profileFor(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.MODERATE);
        AutopilotTest.maxShip(rushShip);
        r.saveData.setProperty("hardcore", "777");
        Shots.check(r.bossRush.start(1) && r.bossRush.active && r.upgrades == rushShip, "at level 10 it starts, in that ship");
        r.skipTitleCard();
        for (int i = 0; i < 300 && r.currentState != GamePanel.GameState.PLAYING; i++) r.step();
        int spawned = r.enemiesSpawned;
        for (int i = 0; i < 60 * 8; i++) r.step();
        Shots.check(r.boss != null, "the first boss arrives after a breather and the alarm");
        Shots.check(r.enemiesSpawned == spawned, "no aliens are sent (" + (r.enemiesSpawned - spawned) + ")");
        Shots.check(r.bossPower == 1.0 && r.boss.getMaxShield() > 0, "it comes at full power, with an energy shield");
        rushShip.setCredits(5000);
        r.quickBuyCooldown = 0;
        r.quickShop.quickBuy(1);
        Shots.check(rushShip.getCredits() == 5000 && r.shieldTimer == 0, "the quick shop is shut (" + r.pickupText + ")");
        r.parts.damage(ShipParts.ENGINES, 60);
        beatBoss(r);
        Shots.check(r.bossRush.beaten == 1 && r.parts.percent(ShipParts.ENGINES) == 100, "after a boss: repaired (engines " + r.parts.percent(ShipParts.ENGINES) + "%)");
        Shots.check(r.currentState == GamePanel.GameState.PLAYING, "no upgrade station: straight on to the next");
        Shots.save(Shots.paint(r), dir + "/rush_between.png");
        beatBoss(r);
        // Lost at the third: the furthest is kept, Hardcore's best is not touched
        r.lives = 1;
        r.battle.gameOver();
        Shots.check(r.currentState == GamePanel.GameState.GAME_OVER && r.bossRush.furthest() == 2, "lost at boss 3: furthest 2 (" + r.bossRush.furthest() + ")");
        Shots.check(r.saves.bestFor("hardcore") == 777, "Hardcore's best is left alone");
        for (int i = 0; i < 400; i++) r.step();
        Shots.save(Shots.paint(r), dir + "/rush_over.png");
        r.retry();
        Shots.check(r.bossRush.active && r.bossRush.beaten == 0 && r.currentState == GamePanel.GameState.TITLE_CARD, "PLAY AGAIN starts the Boss Rush again");
        r.skipTitleCard();
        for (int i = 0; i < 300 && r.currentState != GamePanel.GameState.PLAYING; i++) r.step();
        for (int k = 0; k < BossRush.BOSSES; k++) {
            beatBoss(r);
        }
        Shots.check(r.bossRush.beaten == BossRush.BOSSES && r.currentState == GamePanel.GameState.MISSION_COMPLETE, "all seven beaten: the results");
        Shots.check(r.bossRush.newBest && r.bossRush.bestTime() == r.hardcoreTicks && r.bossRush.bestTime() > 0, "the time is the best (" + Screen.time(r.bossRush.bestTime()) + ")");
        Shots.check(r.saves.bestFor("hardcore") == 777, "Hardcore's best is still left alone");
        for (int i = 0; i < 300; i++) r.step();
        Shots.save(Shots.paint(r), dir + "/rush_done.png");
        r.continueAfterMission();
        Shots.check(r.bossRush.active && r.bossRush.beaten == 0, "FLY IT AGAIN starts another");
        r.returnToMenu();
        Shots.check(!r.bossRush.active, "the main menu ends it");
        r.startGame(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.MODERATE);
        Shots.check(!r.bossRush.active, "a normal Hardcore game is not a Boss Rush");

        // ----- The bounties -----
        GamePanel bo = topBattle();
        bo.bounties.setDay(20000);
        Bounties.Contract[] day1 = bo.bounties.contracts();
        Bounties.Contract[] again = bo.bounties.contracts();
        Shots.check(day1[0].kind == again[0].kind && day1[2].target == again[2].target, "the same contracts all day");
        Shots.check(day1[2].star && !day1[0].star && !day1[1].star, "the third is the star bounty");
        boolean differs = false;
        for (int d = 20001; d < 20008 && !differs; d++) {
            bo.bounties.setDay(d);
            Bounties.Contract[] other = bo.bounties.contracts();
            for (int i = 0; i < Bounties.COUNT; i++) {
                differs |= other[i].kind != day1[i].kind || other[i].target != day1[i].target;
            }
        }
        Shots.check(differs, "another day brings other contracts");
        // Find a day whose first contract is ALIENS, to play it out
        long aliensDay = -1;
        for (int d = 20000; d < 20200 && aliensDay < 0; d++) {
            bo.bounties.setDay(d);
            if (bo.bounties.contracts()[0].kind == Bounties.Kind.ALIENS) aliensDay = d;
        }
        bo.bounties.setDay(aliensDay);
        bo.saveData.remove("bounty.day");
        Bounties.Contract c = bo.bounties.contracts()[0];
        int credits = bo.upgrades.getCredits();
        bo.progression.questEvent(Quest.Goal.ALIENS, c.target - 1);
        Shots.check(bo.bounties.progress(0) == c.target - 1 && !bo.bounties.done(0), "aliens count toward it (" + bo.bounties.progress(0) + " / " + c.target + ")");
        bo.bounties.save();
        GamePanel fresh = new GamePanel();
        fresh.gameTimer.stop();
        fresh.saveData.putAll(bo.saveData);
        fresh.bounties.setDay(aliensDay);
        Shots.check(fresh.bounties.progress(0) == c.target - 1, "the progress is saved");
        fresh.bounties.setDay(aliensDay + 1);
        Shots.check(fresh.bounties.progress(0) == 0, "a saved day that has passed starts again");
        bo.progression.questEvent(Quest.Goal.ALIENS, 5);
        Shots.check(bo.bounties.done(0) && bo.upgrades.getCredits() == credits + c.credits, "done: +" + c.credits + " credits (" + (bo.upgrades.getCredits() - credits) + ")");
        Shots.check(bo.bannerTitle.equals("BOUNTY COMPLETE"), "with a banner");
        // A ship below the top level doesn't count
        GamePanel low = Shots.battle(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.MODERATE);
        low.bounties.setDay(aliensDay);
        low.saveData.remove("bounty.day");
        low.progression.questEvent(Quest.Goal.ALIENS, 3);
        Shots.check(low.bounties.progress(0) == 0, "a ship below level 10 doesn't count");
        // The star bounty pays a paint you can't buy
        long starDay = -1;
        for (int d = 20000; d < 20400 && starDay < 0; d++) {
            bo.bounties.setDay(d);
            if (bo.bounties.contracts()[2].kind == Bounties.Kind.BOSSES) starDay = d;
        }
        bo.bounties.setDay(starDay);
        bo.saveData.remove("bounty.day");
        Paint reward = bo.bounties.rewardPaint(bo.upgrades);
        Shots.check(reward != null && reward.isBountyOnly(), "the star bounty's reward is a bounty paint (" + reward + ")");
        bo.progression.questEvent(Quest.Goal.BOSSES, bo.bounties.contracts()[2].target);
        Shots.check(bo.bounties.done(2) && bo.upgrades.livery.owns(reward), "done: the ship owns " + reward);
        // A streak bounty starts again when a life is lost
        long streakDay = -1;
        for (int d = 20000; d < 20400 && streakDay < 0; d++) {
            bo.bounties.setDay(d);
            Bounties.Contract[] list = bo.bounties.contracts();
            if (list[0].kind == Bounties.Kind.STREAK || list[1].kind == Bounties.Kind.STREAK) streakDay = d;
        }
        bo.bounties.setDay(streakDay);
        bo.saveData.remove("bounty.day");
        int si = bo.bounties.contracts()[0].kind == Bounties.Kind.STREAK ? 0 : 1;
        bo.progression.questEvent(Quest.Goal.STREAK, 9);
        bo.bounties.lifeLost();
        Shots.check(bo.bounties.progress(si) == 0, "losing a life breaks a streak bounty");

        // ----- Weapon mastery -----
        GamePanel m = topBattle();
        m.upgrades.setMaxWeapon(MaxWeapon.TEMPEST_CHAIN);
        Shots.check(m.upgrades.mastery.progress(MaxWeapon.TEMPEST_CHAIN) == 0, "no mastery yet");
        double by = m.player.getBulletY();
        double bx = m.player.getBulletX();
        for (int i = 0; i < 6; i++) alien(m, bx + 110 + i * 100, Math.max(GamePanel.PLAY_TOP + 90, Math.min(GamePanel.PLAY_BOTTOM - 140, by)) + (i % 2 == 0 ? -20 : 60));
        m.weapons.fireTempest(bx, by, 1);
        Shots.check(m.upgrades.mastery.progress(MaxWeapon.TEMPEST_CHAIN) == 1, "a bolt through all four counts (" + m.upgrades.mastery.progress(MaxWeapon.TEMPEST_CHAIN) + ")");
        m.lightning.clear();
        m.upgrades.mastery.set(MaxWeapon.TEMPEST_CHAIN, Mastery.target(MaxWeapon.TEMPEST_CHAIN) - 1);
        m.weapons.fireTempest(bx, by, 1);
        Shots.check(m.upgrades.mastery.mastered(MaxWeapon.TEMPEST_CHAIN) && m.bannerTitle.contains("MASTERED"), "the last one masters it (" + m.bannerTitle + ")");
        m.lightning.clear();
        m.weapons.fireTempest(bx, by, 1);
        Shots.check(m.lightning.size() == 5, "mastered: it leaps to a fifth target (" + m.lightning.size() + " bolts)");
        Shots.save(Shots.paint(m), dir + "/tempest_mastered.png");
        // Nova: a split counts; mastered, six stars
        m.bullets.clear();
        m.weapons.fireNovaSwarm(bx, by, 4);
        Shots.check(m.bullets.size() == 5, "the Nova Swarm fires five stars (" + m.bullets.size() + ")");
        int novaBefore = m.upgrades.mastery.progress(MaxWeapon.NOVA_SWARM);
        m.weapons.splitNovaStar(m.bullets.get(0), m.enemies.get(0));
        Shots.check(m.upgrades.mastery.progress(MaxWeapon.NOVA_SWARM) == novaBefore + 1, "a split counts toward its mastery");
        m.upgrades.mastery.set(MaxWeapon.NOVA_SWARM, 9999);
        m.bullets.clear();
        m.weapons.fireNovaSwarm(bx, by, 4);
        Shots.check(m.bullets.size() == 6, "mastered: six stars (" + m.bullets.size() + ")");
        // Lance: three in one beam count; mastered, wider
        m.weapons.fireLance(1.0);
        int halfBefore = m.lanceHalf;
        Shots.check(m.upgrades.mastery.progress(MaxWeapon.STARFALL_LANCE) == 1, "a beam through three or more aliens counts");
        m.upgrades.mastery.set(MaxWeapon.STARFALL_LANCE, 9999);
        m.weapons.fireLance(1.0);
        Shots.check(m.lanceHalf > halfBefore, "mastered: the beam is wider (" + halfBefore + " -> " + m.lanceHalf + ")");
        // Saved with the ship; a ship below the top level doesn't count
        Properties mp = new Properties();
        m.upgrades.save(mp, "m.");
        Upgrades mc = Upgrades.levelShip(new int[]{1, 1, 1, 0}, m.upgrades.getPriceScale());
        mc.load(mp, "m.");
        Shots.check(mc.mastery.mastered(MaxWeapon.TEMPEST_CHAIN) && mc.mastery.mastered(MaxWeapon.STARFALL_LANCE), "mastery is saved and loaded");
        GamePanel lowM = Shots.battle(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.MODERATE);
        lowM.weapons.masteryStep(MaxWeapon.NOVA_SWARM);
        Shots.check(lowM.upgrades.mastery.progress(MaxWeapon.NOVA_SWARM) == 0, "below level 10 it doesn't count");

        // ----- Overdrive+ -----
        GamePanel o = topBattle();
        Shots.check(o.weapons.overdrivePlus(), "a maxed ship at level 10 has Overdrive+");
        o.weapons.useOverdrive();
        Shots.check(o.overdriveTimer == GamePanel.OVERDRIVE_TOP_TICKS, "it lasts eight seconds (" + o.overdriveTimer / 60 + "s)");
        Enemy burnt = alien(o, 300, 300);
        int hp = burnt.getHealth();
        for (int i = 0; i < 40; i++) {
            o.player.placeAt(330, 290);
            burnt.placeAt(300, 290);
            o.step();
        }
        Shots.check(!o.overdriveTrail.isEmpty(), "it leaves a trail of fire (" + o.overdriveTrail.size() + ")");
        Shots.check(burnt.isDead() || burnt.getHealth() < hp, "the trail burns an alien in it (" + hp + " -> " + burnt.getHealth() + ")");
        Shots.save(Shots.paint(o), dir + "/overdrive_plus.png");
        o.overdriveTimer = 0;
        o.overdriveCooldown = 20 * GamePanel.TICKS_PER_SECOND;
        Enemy kill = alien(o, 500, 300);
        int cool = o.overdriveCooldown;
        o.battle.destroyEnemy(kill, o.enemies.indexOf(kill));
        Shots.check(o.overdriveCooldown == cool - GamePanel.OVERDRIVE_KILL_CHARGE, "each kill recharges it a second sooner");
        GamePanel plain2 = Shots.battle(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.MODERATE);
        int[] l = plain2.upgrades.levelsSnapshot();
        for (int t = 0; t < Upgrades.TRACKS; t++) l[t] = plain2.upgrades.getMaxLevel(t);
        plain2.upgrades.restoreLevels(l);
        Shots.check(plain2.weapons.hasFullPower() && !plain2.weapons.overdrivePlus(), "fully upgraded but below level 10: the plain Overdrive");
        plain2.weapons.useOverdrive();
        Shots.check(plain2.overdriveTimer == GamePanel.OVERDRIVE_TICKS, "which lasts six seconds");

        // ----- The Pilot level screen: the end-game takes the quests' place -----
        GamePanel h = new GamePanel();
        h.gameTimer.stop();
        AutopilotTest.maxShip(h.profileFor(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.MODERATE));
        h.currentState = GamePanel.GameState.MENU;
        h.progression.openProgress(GamePanel.GameState.MENU);
        h.progression.showProgressShip(1);
        Shots.check(h.screens.progress.hubButtonsShown(), "a level 10 ship's tab shows the paint shop and Boss Rush buttons");
        for (int i = 0; i < 10; i++) h.step();
        Shots.save(Shots.paint(h), dir + "/hub.png");
        h.progression.showProgressShip(0);
        Shots.check(!h.screens.progress.hubButtonsShown(), "a lower ship's tab shows its quests");
        h.progression.showProgressShip(1);
        java.awt.Rectangle pb = Layout.HUB_PAINT_BUTTON;
        h.mouse.handleClick(pb.x + 10, pb.y + 10);
        Shots.check(h.currentState == GamePanel.GameState.PAINT_SHOP && h.hangar == h.profileFor(GamePanel.GameMode.HARDCORE, GamePanel.Difficulty.MODERATE),
                    "PAINT SHOP opens it for that ship");
        h.navigation.handleEscape();
        Shots.check(h.currentState == GamePanel.GameState.PROGRESS, "Esc comes back");
        java.awt.Rectangle rb = Layout.HUB_RUSH_BUTTON;
        h.mouse.handleClick(rb.x + 10, rb.y + 10);
        Shots.check(h.bossRush.active && h.currentState == GamePanel.GameState.TITLE_CARD, "BOSS RUSH starts it");
        // From the pause screen: no buttons (they would leave the battle)
        GamePanel pz = topBattle();
        pz.currentState = GamePanel.GameState.PAUSED;
        pz.progression.openProgress(GamePanel.GameState.PAUSED);
        Shots.check(!pz.screens.progress.hubButtonsShown(), "from the pause screen the buttons are hidden");
        Shots.paint(pz);

        System.out.println(Shots.fails == 0 ? "ALL PASSED" : (Shots.fails + " FAILED"));
        System.exit(Shots.fails == 0 ? 0 : 1);
    }
}
