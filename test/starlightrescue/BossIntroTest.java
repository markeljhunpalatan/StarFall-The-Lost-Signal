package starlightrescue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

/** The alarm before a boss, and its cinematic entrance. BossIntroTest <dir> */
public class BossIntroTest {

    public static void main(String[] a) throws Exception {
        Shots.requireFolder(a);
        String dir = a[0];
        List<BufferedImage> frames = new ArrayList<>();
        List<String> labels = new ArrayList<>();

        for (GamePanel.GameMode mode : new GamePanel.GameMode[]{GamePanel.GameMode.ADVENTURE, GamePanel.GameMode.HARDCORE, GamePanel.GameMode.LEVEL}) {
            GamePanel p;
            if (mode == GamePanel.GameMode.LEVEL) {
                p = new GamePanel();
                p.gameTimer.stop();
                p.currentState = GamePanel.GameState.DIFFICULTY_SELECT;
                p.rounds.openLevelStation(GamePanel.Difficulty.HARD);
                p.station.finishUpgradeStation();
                for (int i = 0; i < 400 && p.currentState != GamePanel.GameState.PLAYING; i++) { if (p.currentState == GamePanel.GameState.TITLE_CARD) p.skipTitleCard(); p.step(); }
            } else {
                p = Shots.battle(mode, GamePanel.Difficulty.EASY);
            }
            if (mode == GamePanel.GameMode.ADVENTURE && p.mission == null) {
                p.beginMission(Mission.CAMPAIGN[0], 0);
                p.skipTitleCard();
                for (int i = 0; i < 300 && p.currentState != GamePanel.GameState.PLAYING; i++) p.step();
            }
            p.lives = 99;
            // Bring the first boss due
            if (mode == GamePanel.GameMode.HARDCORE) p.enemiesSinceBoss = p.bossSpawnThreshold;
            else if (mode == GamePanel.GameMode.LEVEL) { for (int i = 0; i < 400 && p.bosses.nextBossSpec() == null; i++) { p.enemiesDefeated++; } }
            else p.enemiesDefeated = p.mission.bosses.get(0).atKills;
            Mission.BossSpec spec = p.bosses.nextBossSpec();
            if (spec == null) System.out.println("  debug " + p.currentState + " endless=" + p.rounds.endlessLevel() + " kills=" + p.rounds.roundKills() + " bosses=" + p.rounds.roundBosses().size() + " idx=" + p.nextBossIndex);
            Shots.check(spec != null, mode + ": a boss is due");
            p.step();
            Shots.check(p.bossIncoming > 0 && p.boss == null, mode + ": first the alarm, no boss yet");
            int alarm = 0;
            while (p.boss == null && alarm < 400) {
                p.step();
                alarm++;
                if (mode == GamePanel.GameMode.ADVENTURE && alarm % 50 == 10) { frames.add(Shots.paint(p)); labels.add("alarm t" + alarm); }
            }
            Shots.check(Math.abs(alarm - GamePanel.BOSS_ALARM_TICKS) <= 2, mode + ": the boss comes after the countdown (" + alarm + " ticks)");
            Shots.check(p.boss != null && p.boss.isEntering(), mode + ": it makes its entrance");
            Shots.check(p.enemies.isEmpty() && !p.bossEscortsWaiting.isEmpty(), mode + ": its escorts wait for the entrance to end");
            Shots.check(p.battle.invulnerable(), mode + ": the player can't be hurt during the entrance");
            int entrance = 0;
            boolean flashed = false;
            while (p.boss.isEntering() && entrance < 600) {
                p.step();
                entrance++;
                flashed |= p.bossFlash > 0;
                if (mode == GamePanel.GameMode.ADVENTURE && entrance % 20 == 5) { frames.add(Shots.paint(p)); labels.add("enter t" + entrance); }
            }
            Shots.check(!p.boss.isEntering() && entrance < 400, mode + ": the entrance ends (" + entrance + " ticks)");
            Shots.check(flashed, mode + ": it lands with a flash");
            p.step();
            Shots.check(p.bossEscortsWaiting.isEmpty() && !p.enemies.isEmpty(), mode + ": then the escorts join");
            if (mode != GamePanel.GameMode.ADVENTURE) { frames.add(Shots.paint(p)); labels.add(mode + " fight"); }
        }

        // Contact sheet
        int cols = 4, tw = 400, th = 300;
        int rows = (frames.size() + cols - 1) / cols;
        BufferedImage sheet = new BufferedImage(cols * tw, rows * (th + 16), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = sheet.createGraphics();
        for (int i = 0; i < frames.size(); i++) {
            int x = (i % cols) * tw, y = (i / cols) * (th + 16);
            g.drawImage(frames.get(i), x, y + 16, tw, th, null);
            g.setColor(Color.YELLOW);
            g.drawString(labels.get(i), x + 4, y + 12);
        }
        g.dispose();
        Shots.save(sheet, dir + "/boss_intro.png");
        // A full-size frame of the title card
        System.out.println("fails " + Shots.fails);
        System.exit(Shots.fails == 0 ? 0 : 1);
    }
}
