/*
 * Copyright (C) 2026 daymor.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.daymor.ultimanexus.jvm.test.functional.spring.cli;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

/**
 * Starts an application in a JVM of its own, the way {@code java -jar app.jar <command>} does, and reports how it
 * ended.
 *
 * <p>
 * An in-process test cannot show that a command-line invocation ends the application: the runner that executes the
 * command also ends the JVM, and a test context that never ends looks the same as one that ran nothing. This launcher
 * starts the application's main class on the test's own classpath, so the application sees exactly the modules the
 * test depends on, waits a bounded time for it to end, and stops it (with every process it started) when it does not.
 * Spring settings go in as {@code -D} options, because every argument after the command word belongs to the command.
 * </p>
 *
 * {@snippet :
 * ApplicationRun run = ApplicationProcess.of(ReconcileApplication.class)
 *     .withSetting("server.port", "0")
 *     .run(Duration.ofMinutes(2), "files", "reconcile");
 *
 * assertThat(run.ended()).isTrue();
 * assertThat(run.status()).isZero();
 * }
 *
 * @author Malcolm Rozé
 * @see    ApplicationRun
 * @since  0.9.0
 */
public final class ApplicationProcess {

    /** The heap the started application is given; a test application needs little. */
    private static final String MAX_HEAP = "-Xmx384m";

    /** The prefix of the files the started application's output is captured in. */
    private static final String CAPTURE_PREFIX = "application-process-";

    /** The main class started. */
    private final Class<?> mainClass;

    /** The {@code -D} options passed to the started JVM. */
    private final List<String> settings;

    private ApplicationProcess(final Class<?> mainClass, final List<String> settings) {

        this.mainClass = mainClass;
        this.settings = List.copyOf(settings);
    }

    /**
     * Prepares the start of an application.
     *
     * @param  mainClass the class whose {@code main} method starts the application, on the test's classpath.
     * @return           the launcher, without settings.
     */
    public static ApplicationProcess of(final Class<?> mainClass) {

        return new ApplicationProcess(Objects.requireNonNull(mainClass, "mainClass"), List.of());
    }

    /**
     * Adds a Spring setting, passed as a system property of the started JVM.
     *
     * @param  name  the property name, such as {@code server.port}.
     * @param  value its value.
     * @return       a launcher with the setting added.
     */
    public ApplicationProcess withSetting(final String name, final String value) {

        final List<String> added = new ArrayList<>(settings);

        added.add("-D" + Objects.requireNonNull(name, "name") + "=" + Objects.requireNonNull(value, "value"));
        return new ApplicationProcess(mainClass, added);
    }

    /**
     * Starts the application with the given arguments and waits for it to end.
     *
     * @param  bound                how long the application may run; it is stopped when it runs longer.
     * @param  arguments            the program arguments, such as {@code files reconcile}.
     * @return                      how the application ended, with everything it wrote.
     * @throws IOException          when the JVM cannot be started or its output cannot be read.
     * @throws InterruptedException when the test is interrupted while waiting.
     */
    public ApplicationRun run(final Duration bound, final String... arguments)
        throws IOException, InterruptedException {

        final Path out = Files.createTempFile(CAPTURE_PREFIX, ".out");
        final Path err = Files.createTempFile(CAPTURE_PREFIX, ".err");

        try {

            final Process process = new ProcessBuilder(command(arguments)).redirectOutput(out.toFile())
                .redirectError(err.toFile())
                .start();
            final boolean ended = process.waitFor(bound.toMillis(), TimeUnit.MILLISECONDS);

            if (!ended) {

                process.descendants().forEach(ProcessHandle::destroyForcibly);
                process.destroyForcibly().waitFor();
            }
            return new ApplicationRun(ended, process.exitValue(), Files.readString(out, StandardCharsets.UTF_8),
                Files.readString(err, StandardCharsets.UTF_8));
        } finally {

            Files.deleteIfExists(out);
            Files.deleteIfExists(err);
        }
    }

    private List<String> command(final String... arguments) {

        final List<String> command = new ArrayList<>();

        command.add(Path.of(System.getProperty("java.home"), "bin", "java").toString());
        command.add(MAX_HEAP);
        command.addAll(settings);
        command.add("-cp");
        command.add(System.getProperty("java.class.path"));
        command.add(mainClass.getName());
        command.addAll(List.of(arguments));
        return command;
    }
}
