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

import java.util.function.IntConsumer;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * Ends the process with a command's status once the command has run.
 *
 * <p>
 * A command run from a shell or a scheduler must not leave an application behind it: a web application would go on
 * listening. The context is closed in order first ({@link SpringApplication#exit}), then the JVM ends with the
 * command's own status. This is the one place the framework ends the process, and it does so only after a command
 * line was recognised as a command invocation.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    UltimaNexusCliRunner
 * @since  0.9.0
 */
final class ProcessExit implements IntConsumer {

    /** The context closed before the process ends. */
    private final ConfigurableApplicationContext context;

    ProcessExit(final ConfigurableApplicationContext context) {

        this.context = context;
    }

    @Override
    @SuppressFBWarnings(
        value = "DM_EXIT",
        justification = "Ending the process with the command's status is the purpose of this class: a command run "
            + "from a shell or a scheduler must not leave the application running. It is reached only after a "
            + "command line was recognised, and the context is closed first.")
    @SuppressWarnings("PMD.DoNotTerminateVM")
    public void accept(final int status) {

        System.exit(SpringApplication.exit(context, () -> status));
    }
}
