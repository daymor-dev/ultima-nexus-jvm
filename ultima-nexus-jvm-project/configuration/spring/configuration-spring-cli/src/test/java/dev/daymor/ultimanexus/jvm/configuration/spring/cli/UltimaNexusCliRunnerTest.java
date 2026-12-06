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

package dev.daymor.ultimanexus.jvm.configuration.spring.cli;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

import org.junit.jupiter.api.Test;
import picocli.CommandLine;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link UltimaNexusCliRunner}: it runs a command only when the application was started with one, and
 * then ends the application with the command's status instead of leaving a server running.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class UltimaNexusCliRunnerTest {

    /** The status the sample command returns. */
    private static final int STATUS = 7;

    /** The word of the sample command. */
    private static final String COMMAND = "sample";

    /** The statuses the exit hook was given. */
    private final List<Integer> exits = new ArrayList<>();

    @Test
    void runsCommandsAndEndsTheApplicationWithTheirStatus() {

        final UltimaNexusCliRunner runner = runner();

        runner.run(COMMAND);

        assertThat(runner.getExitCode()).isEqualTo(STATUS);
        assertThat(exits).containsExactly(STATUS);
    }

    @Test
    void doesNothingWithoutArguments() {

        final UltimaNexusCliRunner runner = runner();

        runner.run();

        assertThat(runner.getExitCode()).isZero();
        assertThat(exits).isEmpty();
    }

    @Test
    void leavesSpringOptionsAloneInsteadOfRejectingThem() {

        final UltimaNexusCliRunner runner = runner();

        runner.run("--server.port=0", "--spring.profiles.active=prod");

        assertThat(runner.getExitCode()).isZero();
        assertThat(exits).isEmpty();
    }

    @Test
    void unknownCommandsAreUsageErrorsThatEndTheApplication() {

        final UltimaNexusCliRunner runner = runner();

        runner.run("nonsense");

        assertThat(runner.getExitCode()).isEqualTo(2);
        assertThat(exits).containsExactly(2);
    }

    @Test
    void helpIsCommandLineRequest() {

        final UltimaNexusCliRunner runner = runner();

        runner.run("--help");

        assertThat(exits).containsExactly(0);
    }

    @Test
    void withoutAnExitHookTheStatusIsOnlyRecorded() {

        final UltimaNexusCliRunner runner
            = new UltimaNexusCliRunner(CommandLine.defaultFactory(), List.of(new Sample()));

        runner.run(COMMAND);

        assertThat(runner.getExitCode()).isEqualTo(STATUS);
    }

    private UltimaNexusCliRunner runner() {

        return new UltimaNexusCliRunner(CommandLine.defaultFactory(), List.of(new Sample()), exits::add);
    }

    /** A command ending with a distinctive status. */
    @CommandLine.Command(name = COMMAND)
    static class Sample implements Callable<Integer> {

        @Override
        public Integer call() {

            return STATUS;
        }
    }
}
