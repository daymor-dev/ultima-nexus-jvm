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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.cli;

import java.util.concurrent.Callable;

import org.jspecify.annotations.Nullable;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Spec;

/**
 * The top-level command the generated per-entity command groups are nested
 * under, forming the application's single command-line entry point.
 *
 * <p>
 * The framework's command-line runner builds a {@link CommandLine} around
 * this command with the {@link SpringCommandFactory}, then registers every
 * generated {@code {Entity}Cli} command-group bean as a subcommand. Invoked
 * with no subcommand it prints the usage help listing the available entity
 * command groups and returns a usage exit code, so {@code <app>} with no
 * arguments is self-documenting.
 * </p>
 *
 * {@snippet :
 *
 * CommandLine cli = new CommandLine(new UltimaNexusCli(), factory);
 * cli.addSubcommand(dispatchCli);
 * int exitCode = cli.execute(args);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Command(
    name = "ultima-nexus",
    mixinStandardHelpOptions = true,
    description = "Drives the application's write use cases from the command line.")
public final class UltimaNexusCli implements Callable<Integer> {

    /** The exit code returned when the command is invoked with no subcommand. */
    private static final int USAGE_EXIT_CODE = 2;

    /** The command spec picocli injects, used to print the usage help. */
    @Spec
    private @Nullable CommandSpec spec;

    @Override
    public Integer call() {

        if (spec != null) {

            spec.commandLine().usage(spec.commandLine().getOut());
        }
        return USAGE_EXIT_CODE;
    }
}
