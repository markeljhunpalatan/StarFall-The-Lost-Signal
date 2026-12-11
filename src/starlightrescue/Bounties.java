package starlightrescue;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * The star bounties: three contracts that change every day, for ships at the top level.
 * Two pay credits; the third (the star bounty) is harder and pays a paint that can't be
 * bought in the paint shop (see Paint), or a pile of credits once the ship has them all.
 *
 * The day's contracts come from the date, so they are the same all day and new the next.
 * Only the progress is saved. Progress counts while you fly any ship at the top level,
 * and the reward goes to the ship that finishes the contract.
 */
final class Bounties {

    /** What a contract asks for. */
    enum Kind {
        ALIENS("Destroy %d aliens"),
        ASTEROIDS("Blast %d asteroids"),
        POWER_UPS("Pick up %d power-ups"),
        BOSSES("Defeat %d bosses"),
        STREAK("Destroy %d aliens in a row without losing a life"),
        CLEAN_BOSS("Defeat %d bosses without losing a life in the fight"),
        BOSS_RUSH("Beat %d bosses in one Boss Rush");

        final String text;

        Kind(String text) {
            this.text = text;
        }
    }

    /** One contract: what it asks, how many, and what it pays. */
    static final class Contract {

        final Kind kind;
        final int target;
        final int credits;      // the credits it pays (the star bounty pays a paint instead, while one is left)
        final boolean star;     // the day's star bounty

        Contract(Kind kind, int target, int credits, boolean star) {
            this.kind = kind;
            this.target = target;
            this.credits = credits;
            this.star = star;
        }

        String text() {
            return String.format(kind.text, target).replace("Defeat 1 bosses", "Defeat a boss");
        }
    }

    static final int COUNT = 3;
    static final int STAR_CREDITS = 6000;           // the star bounty's pay once a ship owns every bounty paint

    // The two everyday contracts: what they ask, the lowest and highest target, and the pay
    private static final Object[][] EVERYDAY = {
        {Kind.ALIENS, 150, 300, 1800},
        {Kind.ASTEROIDS, 25, 45, 1600},
        {Kind.POWER_UPS, 10, 18, 1500},
        {Kind.BOSSES, 3, 5, 2200},
        {Kind.STREAK, 40, 70, 2000}
    };

    // The star bounty: harder
    private static final Object[][] STARRED = {
        {Kind.CLEAN_BOSS, 2, 3},
        {Kind.BOSS_RUSH, 5, 7},
        {Kind.STREAK, 90, 120},
        {Kind.BOSSES, 7, 9}
    };

    private final GamePanel game;
    private long dayOverride = -1;          // tests set the day
    private long loadedDay = Long.MIN_VALUE;
    private final Contract[] contracts = new Contract[COUNT];
    private final int[] progress = new int[COUNT];
    private final boolean[] done = new boolean[COUNT];

    Bounties(GamePanel game) {
        this.game = game;
    }

    /** Today, as a day number. */
    long day() {
        return dayOverride >= 0 ? dayOverride : LocalDate.now().toEpochDay();
    }

    /** How long until the next day's contracts, e.g. "5h 12m". */
    static String newIn() {
        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        long minutes = java.time.Duration.between(now, now.toLocalDate().plusDays(1).atStartOfDay()).toMinutes();
        return (minutes / 60) + "h " + (minutes % 60) + "m";
    }

    /** For tests: pretend it is this day (or -1 for the real date). */
    void setDay(long day) {
        dayOverride = day;
        loadedDay = Long.MIN_VALUE;
    }

    /** The day's contracts (a new day brings new ones and clears the progress). */
    Contract[] contracts() {
        refresh();
        return contracts.clone();
    }

    int progress(int i) {
        refresh();
        return progress[i];
    }

    boolean done(int i) {
        refresh();
        return done[i];
    }

    int doneCount() {
        refresh();
        int n = 0;
        for (boolean d : done) {
            if (d) {
                n++;
            }
        }
        return n;
    }

    /** Builds today's contracts, and loads their progress if it was saved today. */
    private void refresh() {

        long today = day();
        if (today == loadedDay) {
            return;
        }
        loadedDay = today;

        Random r = new Random(today * 7919L + 17);
        List<Object[]> pool = new ArrayList<>();
        Collections.addAll(pool, EVERYDAY);
        Collections.shuffle(pool, r);
        for (int i = 0; i < 2; i++) {
            Object[] row = pool.get(i);
            int target = pick(r, (Integer) row[1], (Integer) row[2]);
            contracts[i] = new Contract((Kind) row[0], target, (Integer) row[3], false);
        }
        Object[] star;
        do {
            star = STARRED[r.nextInt(STARRED.length)];
        } while (star[0] == contracts[0].kind || star[0] == contracts[1].kind);
        contracts[2] = new Contract((Kind) star[0], pick(r, (Integer) star[1], (Integer) star[2]), STAR_CREDITS, true);

        // The progress saved today (a save from another day is old: it starts again)
        boolean sameDay = String.valueOf(today).equals(game.saveData.getProperty("bounty.day", ""));
        String[] saved = game.saveData.getProperty("bounty.progress", "").split(",");
        String[] savedDone = game.saveData.getProperty("bounty.done", "").split(",");
        for (int i = 0; i < COUNT; i++) {
            progress[i] = sameDay ? parse(saved, i) : 0;
            done[i] = sameDay && parse(savedDone, i) == 1;
        }
    }

    /** A target between lo and hi, rounded to a tidy number. */
    private static int pick(Random r, int lo, int hi) {
        int v = lo + r.nextInt(hi - lo + 1);
        return v >= 20 ? v / 5 * 5 : v;
    }

    private static int parse(String[] list, int i) {
        try {
            return i < list.length ? Integer.parseInt(list[i].trim()) : 0;
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** Writes today's progress into the save data (SaveGame writes it to disk). */
    void save() {
        refresh();
        StringBuilder p = new StringBuilder();
        StringBuilder d = new StringBuilder();
        for (int i = 0; i < COUNT; i++) {
            p.append(i > 0 ? "," : "").append(progress[i]);
            d.append(i > 0 ? "," : "").append(done[i] ? 1 : 0);
        }
        game.saveData.setProperty("bounty.day", String.valueOf(day()));
        game.saveData.setProperty("bounty.progress", p.toString());
        game.saveData.setProperty("bounty.done", d.toString());
    }

    /** True if bounties count right now: the ship flying is at the top level. */
    boolean counting() {
        return game.hangar != null && game.hangar.isTopLevel();
    }

    /** Something happened in battle (the same events as the quests). */
    void event(Quest.Goal goal, int amount) {

        switch (goal) {
            case ALIENS:    add(Kind.ALIENS, amount);    break;
            case ASTEROIDS: add(Kind.ASTEROIDS, amount); break;
            case POWER_UPS: add(Kind.POWER_UPS, amount); break;
            case BOSSES:    add(Kind.BOSSES, amount);    break;
            case STREAK:    add(Kind.STREAK, amount);    break;
            default:        break;
        }
    }

    /** A boss went down: a clean fight (no life lost since it arrived) counts for CLEAN_BOSS. */
    void bossDown(boolean clean) {
        if (clean) {
            add(Kind.CLEAN_BOSS, 1);
        }
    }

    /** The Boss Rush has beaten this many bosses (its best this run counts). */
    void rushReached(int beaten) {
        set(Kind.BOSS_RUSH, beaten);
    }

    /** A life was lost: an unfinished streak starts again. */
    void lifeLost() {
        refresh();
        for (int i = 0; i < COUNT; i++) {
            if (contracts[i].kind == Kind.STREAK && !done[i]) {
                progress[i] = 0;
            }
        }
    }

    private void add(Kind kind, int amount) {
        refresh();
        for (int i = 0; i < COUNT; i++) {
            if (contracts[i].kind == kind) {
                advance(i, progress[i] + amount);
            }
        }
    }

    private void set(Kind kind, int value) {
        refresh();
        for (int i = 0; i < COUNT; i++) {
            if (contracts[i].kind == kind) {
                advance(i, Math.max(progress[i], value));
            }
        }
    }

    private void advance(int i, int value) {

        if (done[i] || !counting()) {
            return;
        }
        progress[i] = Math.min(contracts[i].target, value);
        if (progress[i] >= contracts[i].target) {
            done[i] = true;
            pay(i);
        }
    }

    /** The paint the star bounty pays this ship: one it doesn't own yet, or null once it owns them all. */
    Paint rewardPaint(Upgrades ship) {
        List<Paint> list = new ArrayList<>(Paint.bountyRewards());
        Collections.shuffle(list, new Random(day()));
        for (Paint p : list) {
            if (!ship.livery.owns(p)) {
                return p;
            }
        }
        return null;
    }

    /** A contract is finished: the ship flying gets the reward, with a banner. */
    private void pay(int i) {

        Contract c = contracts[i];
        Upgrades ship = game.hangar;
        Paint paint = c.star ? rewardPaint(ship) : null;

        if (paint != null) {
            ship.livery.give(paint);
            game.bannerTitle = "STAR BOUNTY COMPLETE";
            game.bannerSubtitle = paint.title.toUpperCase() + " (" + paint.slot.title.toUpperCase() + ") WON: FIT IT IN THE PAINT SHOP";
        } else {
            ship.addCredits(c.credits);
            game.creditsEarned += c.credits;
            game.bannerTitle = c.star ? "STAR BOUNTY COMPLETE" : "BOUNTY COMPLETE";
            game.bannerSubtitle = "+" + Screen.fmt(c.credits) + " CREDITS  ·  " + c.text().toUpperCase();
        }
        game.bannerTimer = GamePanel.BANNER_TIME;
        game.sound.play(SoundManager.Sfx.COIN);
        game.sound.play(SoundManager.Sfx.UPGRADE);
        save();
        game.saves.saveProgress();
    }
}
