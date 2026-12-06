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

package dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile;

import java.util.concurrent.Callable;

import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Spec;

/**
 * The {@code files} command group of the framework's command-line transport.
 *
 * <p>
 * Groups the administrator's commands on stored files; today {@code files reconcile}. Registered by the framework
 * like every other command group, so it appears in the application's {@code --help} and runs only when the
 * application is started with a command.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ReconcileCommand
 * @since  0.9.0
 */
@Command(
    name = "files",
    mixinStandardHelpOptions = true,
    description = "Administers the files stored by @StoreFile attachments.",
    subcommands = ReconcileCommand.class)
public final class FilesCommand implements Callable<Integer> {

    /** The exit status of a command that needs a subcommand. */
    private static final int USAGE_EXIT_CODE = 2;

    /** The command's own model, injected by picocli. */
    @Spec
    private CommandSpec spec;

    @Override
    public Integer call() {

        spec.commandLine().usage(spec.commandLine().getOut());
        return USAGE_EXIT_CODE;
    }
}
