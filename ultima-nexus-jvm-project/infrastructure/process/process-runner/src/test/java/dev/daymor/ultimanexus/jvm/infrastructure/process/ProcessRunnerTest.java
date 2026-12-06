/*
 * Copyright (C) 2025 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.process;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ProcessRunner}, against real child processes.
 *
 * <p>
 * The child is the JVM running the tests, found through {@code java.home}: it is the one program certain to
 * exist wherever the tests run, and it can be made to succeed, fail with a diagnostic, read its input, and
 * hold on for longer than a timeout. No mock can show that a process was really started, waited for and
 * killed.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ProcessRunnerTest {

    /** The JVM running these tests. */
    private static final String JAVA = Path.of(System.getProperty("java.home"), "bin", "java").toString();

    /** Asks the JVM for its version, which it prints to its error stream before exiting. */
    private static final String VERSION = "-version";

    /** An option no JVM knows, which it names in its diagnostic before exiting unsuccessfully. */
    private static final String UNKNOWN_OPTION = "NoSuchUltimaNexusOption";

    /** Enough of the diagnostics to hold the JVM's whole complaint. */
    private static final int TAIL = 1000;

    /** Long enough for a JVM to start and print its version on a loaded machine. */
    private static final Duration GENEROUS = Duration.ofMinutes(1);

    /** Short enough that the test does not wait long for a program told to wait much longer. */
    private static final Duration SHORT = Duration.ofMillis(500);

    /** Where each run's output files go. */
    @TempDir
    private Path workDirectory;

    @Test
    void shouldCollectStandardOutputApartFromTheDiagnosticsWhenTheProgramSucceeds() {

        // Act
        final ProcessResult result = new ProcessRunner(GENEROUS).run(List.of(JAVA, VERSION), workDirectory);

        // Assert
        assertThat(result).returns(true, ProcessResult::succeeded)
            .returns("", ProcessResult::output)
            .extracting(ProcessResult::diagnostics)
            .asString()
            .isNotBlank();
    }

    @Test
    void shouldAnswerTheDiagnosticsAsTheFailureReasonWhenTheProgramExitsUnsuccessfully() {

        // Act
        final ProcessResult result
            = new ProcessRunner(GENEROUS).run(List.of(JAVA, "-XX:+" + UNKNOWN_OPTION, VERSION), workDirectory);

        // Assert
        assertThat(result).returns(false, ProcessResult::succeeded)
            .extracting(ran -> ran.diagnosticsTail(TAIL))
            .asString()
            .contains(UNKNOWN_OPTION);
    }

    @Test
    void shouldEndTheStandardInputWhenTheProgramReadsIt() throws IOException {

        // Arrange
        final Path reader = Files.writeString(workDirectory.resolve("Reader.java"),
            "class Reader { public static void main(String[] a) throws Exception { "
                + "System.out.print(System.in.readAllBytes().length); } }");

        // Act
        final ProcessResult result = new ProcessRunner(GENEROUS).run(List.of(JAVA, reader.toString()), workDirectory);

        // Assert
        assertThat(result).returns(true, ProcessResult::succeeded).returns("0", ProcessResult::output);
    }

    @Test
    void shouldFailAsNotStartedWhenTheProgramDoesNotExist() {

        // Arrange
        final ProcessRunner runner = new ProcessRunner(GENEROUS);
        final List<String> missing = List.of(workDirectory.resolve("no-such-program").toString());

        // Act / Assert
        assertThatThrownBy(() -> runner.run(missing, workDirectory)).isInstanceOfSatisfying(ProcessFailure.class,
            failure -> assertThat(failure.reason()).isEqualTo(ProcessFailure.Reason.NOT_STARTED));
    }

    @Test
    void shouldKillTheProgramWhenItOutlivesTheTimeout() throws IOException {

        // Arrange
        final Path sleeper = Files.writeString(workDirectory.resolve("Sleeper.java"),
            "class Sleeper { public static void main(String[] a) throws Exception { Thread.sleep(60_000); } }");
        final ProcessRunner runner = new ProcessRunner(SHORT);
        final List<String> command = List.of(JAVA, sleeper.toString());

        // Act / Assert
        assertThatThrownBy(() -> runner.run(command, workDirectory)).isInstanceOfSatisfying(ProcessFailure.class,
            failure -> assertThat(failure.reason()).isEqualTo(ProcessFailure.Reason.TIMED_OUT));
    }

    @Test
    void shouldFailOnItsWorkingFilesWhenTheWorkDirectoryDoesNotExist() {

        // Arrange
        final ProcessRunner runner = new ProcessRunner(GENEROUS);
        final Path missing = workDirectory.resolve("missing");
        final List<String> command = List.of(JAVA, VERSION);

        // Act / Assert
        assertThatThrownBy(() -> runner.run(command, missing)).isInstanceOfSatisfying(ProcessFailure.class,
            failure -> assertThat(failure.reason()).isEqualTo(ProcessFailure.Reason.WORKING_FILES));
    }

    @Test
    void shouldCutTheDiagnosticsToTheirEndWhenTheyAreLong() {

        // Arrange
        final ProcessResult result = new ProcessResult(1, "", "first line\nlast line");

        // Act
        final String tail = result.diagnosticsTail("last line".length());

        // Assert
        assertThat(tail).isEqualTo("…last line");
    }

    @Test
    void shouldKeepOnlyTheEndOfAnOutputStreamThatOutgrowsTheBound() throws IOException {

        // Arrange
        final Path chatty = Files.writeString(workDirectory.resolve("Chatty.java"),
            "class Chatty { public static void main(String[] a) { "
                + "StringBuilder line = new StringBuilder(); for (int i = 0; i < 1000; i++) line.append('x'); "
                + "for (int i = 0; i < 4000; i++) System.err.println(line); System.err.print(\"the reason\"); } }");

        // Act
        final ProcessResult result = new ProcessRunner(GENEROUS).run(List.of(JAVA, chatty.toString()), workDirectory);

        // Assert
        assertThat(result.diagnostics()).hasSizeLessThanOrEqualTo(ProcessRunner.MAX_STREAM_BYTES)
            .endsWith("the reason");
    }

    @Test
    void shouldBeUsableThroughTheCommandRunnerSeam() {

        // Arrange
        final CommandRunner runner = new ProcessRunner(GENEROUS);

        // Act
        final ProcessResult result = runner.run(List.of(JAVA, VERSION), workDirectory);

        // Assert
        assertThat(result.succeeded()).isTrue();
    }
}
