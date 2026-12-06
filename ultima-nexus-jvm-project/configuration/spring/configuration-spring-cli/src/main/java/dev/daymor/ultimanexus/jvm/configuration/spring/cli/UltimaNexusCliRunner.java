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

package dev.daymor.ultimanexus.jvm.configuration.spring.cli;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.IntConsumer;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.ExitCodeGenerator;
import picocli.CommandLine;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.cli.CliCommandRegistrar;

/**
 * The one-shot command-line runner that assembles the generated entity
 * command groups and executes them against the startup arguments.
 *
 * <p>
 * On startup it registers every generated command-group bean under the
 * top-level command through a {@link CliCommandRegistrar} and, <em>only
 * when the application was started with arguments</em>, parses and runs
 * them — so a web application started with none keeps running untouched.
 * The resulting exit code is exposed through {@link ExitCodeGenerator}, so
 * a genuine command-line invocation terminates with the command's status
 * while a no-argument start leaves the exit code at zero.
 * </p>
 *
 * <p>
 * An invocation is recognised by its first argument being a command word. An
 * argument that starts with {@code -} is a Spring option ({@code --server.port},
 * {@code --spring.profiles.active}) and is none of the runner's business, so an
 * application started with options only keeps running; the help and version
 * flags of the command line itself are the exception. After a command has run
 * the runner hands its status to the exit hook, which by default ends the
 * application: a command run from a shell or a scheduler must not leave a
 * web server listening behind it. Spring settings for such a run are passed as
 * environment variables ({@code SERVER_PORT=0}), since every argument after the
 * command word belongs to the command.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class UltimaNexusCliRunner implements CommandLineRunner, ExitCodeGenerator {

    /** The flags of the command line itself that are commands although they start with a dash. */
    private static final Set<String> COMMAND_LINE_FLAGS = Set.of("-h", "--help", "-V", "--version");

    /** The factory resolving command classes as Spring beans. */
    private final CommandLine.IFactory factory;

    /** The generated per-entity command-group beans. */
    private final List<Object> commandGroups;

    /** What happens with the status once a command has run. */
    private final IntConsumer afterCommand;

    /** The exit code captured from the executed command, zero when none ran. */
    private int exitCode;

    /**
     * Creates the runner over the generated command-group beans.
     *
     * @param commandFactory the picocli factory resolving command beans,
     *                       never {@code null}.
     * @param groups         the generated command-group beans, never
     *                       {@code null}.
     */
    public UltimaNexusCliRunner(final CommandLine.IFactory commandFactory, final List<Object> groups) {

        this(commandFactory, groups, status -> {

            // The status is only recorded: the caller decides what ends the application.
        });
    }

    /**
     * Creates the runner over the generated command-group beans, handing the status of a command that ran to a hook.
     *
     * @param commandFactory the picocli factory resolving command beans, never {@code null}.
     * @param groups         the generated command-group beans, never {@code null}.
     * @param exit           receives the status once a command has run; it normally ends the application.
     */
    public UltimaNexusCliRunner(
        final CommandLine.IFactory commandFactory, final List<Object> groups, final IntConsumer exit) {

        this.factory = Objects.requireNonNull(commandFactory, "commandFactory");
        this.commandGroups = List.copyOf(groups);
        this.afterCommand = Objects.requireNonNull(exit, "exit");
    }

    @Override
    public void run(final String... args) {

        if (!isCommandLine(args)) {

            return;
        }
        exitCode = new CliCommandRegistrar(factory, commandGroups).build().execute(args);
        afterCommand.accept(exitCode);
    }

    // A command word first; Spring's own options (--server.port=0) are not ours, the help flags are.
    private static boolean isCommandLine(final String... args) {

        return args.length > 0 && (!args[0].startsWith("-") || COMMAND_LINE_FLAGS.contains(args[0]));
    }

    @Override
    public int getExitCode() {

        return exitCode;
    }
}
