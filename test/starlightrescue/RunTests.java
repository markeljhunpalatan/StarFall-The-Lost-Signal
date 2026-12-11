package starlightrescue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * Runs the game's tests and prints what passed and what failed. Start it from the project
 * folder (the game loads its pictures and sounds from there), with test/run-tests.sh or
 * test\run-tests.bat, which compile everything first:
 *
 *   test/run-tests.sh                       every test
 *   test/run-tests.sh BossTest NebulaTest   just these
 *   test/run-tests.sh --jobs 1              one at a time (slower, but easier to follow)
 *
 * Every class in test/starlightrescue whose name ends in "Test" is a test. Each one runs in
 * its own Java process, because the tests end by calling System.exit. They always run with
 * saving, sound and the window switched off, so they never touch your saved progress.
 * A test passes if it exits normally and prints no FAIL line. Its full output, and any
 * pictures it takes, go to build/test-output.
 */
public class RunTests {

    private static final String TEST_FOLDER = "test/starlightrescue";
    private static final File OUTPUT = new File("build/test-output");
    private static final long TIME_LIMIT_MINUTES = 15;

    /** The settings every test runs with (the briefings are left on for the tests that check them). */
    private static final String[] SAFE_SETTINGS = {
        "-Dstarfall.nosave=true",       // never read or write savedata.properties
        "-Dstarfall.mute=true",         // no sound
        "-Djava.awt.headless=true",     // no window
        "-Dstarfall.nobriefing=true"    // skip the mission briefings
    };

    public static void main(String[] args) throws Exception {

        if (!new File(TEST_FOLDER).isDirectory()) {
            System.out.println("Run this from the project folder (the one with src, test and resources in it).");
            System.exit(2);
        }

        int jobs = Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors() / 2));
        List<String> chosen = new ArrayList<>();
        for (int i = 0; i < args.length; i++) {
            if (args[i].equals("--jobs") && i + 1 < args.length) {
                jobs = Math.max(1, Integer.parseInt(args[++i]));
            } else {
                chosen.add(args[i]);
            }
        }

        List<String> tests = chosen.isEmpty() ? allTests() : chosen;
        OUTPUT.mkdirs();
        System.out.println("Running " + tests.size() + (tests.size() == 1 ? " test" : " tests") + ", " + jobs + " at a time...");

        long start = System.currentTimeMillis();
        ExecutorService pool = Executors.newFixedThreadPool(jobs);
        List<Future<Boolean>> results = new ArrayList<>();
        for (String test : tests) {
            results.add(pool.submit(() -> run(test)));
        }
        pool.shutdown();

        List<String> failed = new ArrayList<>();
        for (int i = 0; i < tests.size(); i++) {
            if (!results.get(i).get()) {
                failed.add(tests.get(i));
            }
        }

        long seconds = (System.currentTimeMillis() - start) / 1000;
        System.out.println();
        System.out.println((tests.size() - failed.size()) + " passed, " + failed.size() + " failed  ("
                + seconds / 60 + " min " + seconds % 60 + " s)");
        if (!failed.isEmpty()) {
            System.out.println("Failed: " + String.join(", ", failed));
            System.out.println("Full output: " + OUTPUT.getPath() + File.separator + "<test name>.log");
        }
        System.exit(failed.isEmpty() ? 0 : 1);
    }

    /** Every class in the test folder whose name ends in "Test", in alphabetical order. */
    private static List<String> allTests() {

        List<String> tests = new ArrayList<>();
        String[] files = new File(TEST_FOLDER).list();
        for (String file : files == null ? new String[0] : files) {
            if (file.endsWith("Test.java")) {
                tests.add(file.substring(0, file.length() - ".java".length()));
            }
        }
        Collections.sort(tests);
        return tests;
    }

    /** Tests that check the mission briefings and the controls card, so they need them shown. */
    private static final List<String> WITH_BRIEFINGS = Arrays.asList("PlanetFixTest", "PopOnceTest");

    /** The settings a test runs with: the safe ones, and whatever else it needs. */
    private static List<String> settings(String test) {
        List<String> settings = new ArrayList<>(Arrays.asList(SAFE_SETTINGS));
        if (WITH_BRIEFINGS.contains(test)) {
            settings.remove("-Dstarfall.nobriefing=true");
        }
        if (test.equals("ExpeditionTest")) {
            settings.add("-Dstarfall.unlockall=true");           // it plays Expedition from the start
        }
        return settings;
    }

    /** What a test is given after its picture folder. */
    private static List<String> extraArguments(String test) {
        if (test.equals("AllScreensTest")) {
            return Arrays.asList("screen");                       // the start of each picture's name
        }
        return Collections.emptyList();
    }

    /** Runs one test in its own Java process. True if it passed. */
    private static boolean run(String test) {

        long start = System.currentTimeMillis();
        File pictures = new File(OUTPUT, test);
        pictures.mkdirs();
        File log = new File(OUTPUT, test + ".log");

        List<String> command = new ArrayList<>();
        command.add(System.getProperty("java.home") + File.separator + "bin" + File.separator + "java");
        command.addAll(settings(test));
        command.add("-cp");
        command.add(System.getProperty("java.class.path"));
        command.add("starlightrescue." + test);
        command.add(pictures.getPath());
        command.addAll(extraArguments(test));

        String verdict;
        List<String> problems = new ArrayList<>();
        try {
            Process process = new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(log).start();
            boolean finished = process.waitFor(TIME_LIMIT_MINUTES, TimeUnit.MINUTES);
            if (!finished) {
                process.destroyForcibly();
                problems.add("did not finish within " + TIME_LIMIT_MINUTES + " minutes");
            }
            for (String line : Files.readAllLines(log.toPath(), StandardCharsets.UTF_8)) {
                String t = line.trim();
                if (t.startsWith("FAIL") || t.contains("FAILED") || t.startsWith("Exception in thread")
                        || t.startsWith("Error:") || t.startsWith("Caused by:")) {
                    problems.add(t);
                }
            }
            if (finished && process.exitValue() != 0 && problems.isEmpty()) {
                problems.add("exited with code " + process.exitValue());
            }
        } catch (IOException | InterruptedException e) {
            problems.add("could not run: " + e.getMessage());
        }

        verdict = problems.isEmpty() ? "PASS" : "FAIL";
        long seconds = (System.currentTimeMillis() - start) / 1000;
        StringBuilder report = new StringBuilder(String.format("%s  %-24s %4d s", verdict, test, seconds));
        for (String problem : problems.subList(0, Math.min(problems.size(), 8))) {
            report.append(System.lineSeparator()).append("        ").append(problem);
        }
        synchronized (RunTests.class) {
            System.out.println(report);
        }
        return problems.isEmpty();
    }
}
