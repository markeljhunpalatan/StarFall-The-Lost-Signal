package starlightrescue;

/**
 * Level mode over many rounds: every round starts with aliens, not its boss, even when aliens
 * were destroyed during the last round's boss fight (the boss's escorts, the final wave).
 */
public class LevelRoundsTest {

    static int fails = 0;

    static void check(boolean ok, String what) {
        System.out.println((ok ? "  ok   " : "  FAIL ") + what);
        if (!ok) fails++;
    }

    static void toPlaying(GamePanel p) {
        for (int i = 0; i < 400 && p.currentState != GamePanel.GameState.PLAYING; i++) {
            if (p.currentState == GamePanel.GameState.TITLE_CARD) p.skipTitleCard();
            if (p.currentState == GamePanel.GameState.UPGRADE) p.station.finishUpgradeStation();
            p.step();
        }
    }

    public static void main(String[] a) {
        Shots.requireFolder(a);

        int rounds = 10;
        int extraDuringBoss = 9;          // aliens destroyed while each boss is on screen

        for (GamePanel.Difficulty d : GamePanel.Difficulty.values()) {

            GamePanel p = new GamePanel();
            p.gameTimer.stop();
            p.currentState = GamePanel.GameState.DIFFICULTY_SELECT;
            p.rounds.openLevelStation(d);
            p.station.finishUpgradeStation();
            toPlaying(p);
            System.out.println(d + " (" + p.missionTarget + " aliens a round)");

            boolean allFair = true;
            boolean hudFromZero = true;
            int bossFights = 0;

            for (int r = 0; r < rounds; r++) {

                check(p.levelRound == r, d + " round " + (r + 1) + " has begun");
                if (p.bosses.nextBossSpec() != null) {
                    allFair = false;
                    System.out.println("       round " + (r + 1) + ": its boss is due the moment it starts");
                }
                if (p.rounds.roundProgress() != 0.0) {
                    hudFromZero = false;
                }

                int killsBeforeBoss = 0;
                int firstBossAt = -1;
                int guard = 0;
                while (p.levelRound == r && guard++ < 5000) {
                    p.enemies.clear();
                    Mission.BossSpec spec = p.bosses.nextBossSpec();
                    if (spec != null) {
                        if (firstBossAt < 0) firstBossAt = killsBeforeBoss;
                        p.bosses.spawnBoss(spec);
                        bossFights++;
                        p.enemiesDefeated += extraDuringBoss;        // its escorts and the final wave, shot down meanwhile
                        p.bossDeathTimer = 1;
                        p.bosses.updateBossDeath();
                        continue;
                    }
                    p.enemiesDefeated++;
                    killsBeforeBoss++;
                    p.checkMissionProgress();
                }
                java.util.List<Mission.BossSpec> list = p.rounds.roundBosses();
                if (firstBossAt >= 0 && !list.isEmpty() && firstBossAt < list.get(0).atKills) {
                    allFair = false;
                    System.out.println("       round " + (r + 1) + ": its boss came after only " + firstBossAt + " aliens (should be " + list.get(0).atKills + ")");
                }
                toPlaying(p);
            }

            check(allFair, d + ": no round starts with its boss, and each boss comes after its full count of aliens");
            check(hudFromZero, d + ": each round's alien count starts from 0");
            check(bossFights > 0, d + ": the bosses still come (" + bossFights + " fights in " + rounds + " rounds)");
        }

        System.out.println(fails == 0 ? "ALL PASSED" : fails + " FAILED");
        System.exit(fails == 0 ? 0 : 1);
    }
}
