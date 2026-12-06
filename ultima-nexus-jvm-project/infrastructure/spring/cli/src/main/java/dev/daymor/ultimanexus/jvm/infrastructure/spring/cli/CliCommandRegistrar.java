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

import java.util.Collection;
import java.util.List;
import java.util.Objects;

import picocli.CommandLine;

/**
 * Builds the application's single {@link CommandLine} by registering every
 * generated per-entity command group as a subcommand of the top-level
 * {@link UltimaNexusCli} command.
 *
 * <p>
 * The framework's command-line runner uses this registrar to assemble the
 * command tree once, so a caller — the startup runner or a test — can parse
 * arguments against the full set of entity command groups. Each command
 * group is a Spring bean carrying picocli's {@code @Command}; the injected
 * {@link CommandLine.IFactory} resolves any nested subcommand class as a
 * Spring bean too, so command collaborators are autowired.
 * </p>
 *
 * {@snippet :
 *
 * CommandLine cli = new CliCommandRegistrar(factory, commandGroups).build();
 *
 * int exitCode = cli.execute("dispatch", "save", "--body", "{...}");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class CliCommandRegistrar {

    /** The factory resolving command classes as Spring beans. */
    private final CommandLine.IFactory factory;

    /** The generated per-entity command-group beans registered as subcommands. */
    private final List<Object> commandGroups;

    /**
     * Creates a registrar over the generated command-group beans.
     *
     * @param commandFactory the picocli factory resolving command beans,
     *                       never {@code null}.
     * @param groups         the generated command-group beans, never
     *                       {@code null}.
     */
    public CliCommandRegistrar(final CommandLine.IFactory commandFactory, final Collection<Object> groups) {

        this.factory = Objects.requireNonNull(commandFactory, "commandFactory");
        this.commandGroups = List.copyOf(groups);
    }

    /**
     * Builds the command tree rooted at {@link UltimaNexusCli}, with each
     * command group registered as a subcommand under it.
     *
     * @return the assembled command line.
     */
    public CommandLine build() {

        final CommandLine root = new CommandLine(new UltimaNexusCli(), factory);

        for (final Object group: commandGroups) {

            root.addSubcommand(group);
        }
        return root;
    }
}
