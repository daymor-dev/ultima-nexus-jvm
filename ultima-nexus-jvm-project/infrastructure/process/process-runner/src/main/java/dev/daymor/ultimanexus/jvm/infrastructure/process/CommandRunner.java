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

import java.nio.file.Path;
import java.util.List;

/**
 * Runs an external program to completion and answers how it exited and what it printed.
 *
 * <p>
 * The seam callers depend on instead of the concrete {@link ProcessRunner}, so the command lines a caller builds
 * can be tested against a fake without starting a program.
 * </p>
 *
 * {@snippet :
 *
 * CommandRunner runner = (command, work) -> new ProcessResult(0, "", "");
 * }
 *
 * @author Malcolm Rozé
 * @see    ProcessRunner
 * @since  0.9.0
 */
@FunctionalInterface
public interface CommandRunner {

    /**
     * Runs a program to the end.
     *
     * @param  command        the program and its arguments, one per element; never passed to a shell.
     * @param  workDirectory  where the output streams are collected; it must exist.
     * @return                the exit status and both output streams, whatever the exit status is.
     * @throws ProcessFailure when the program cannot be started, outlives its timeout, is interrupted, or its
     *                        output cannot be collected.
     */
    ProcessResult run(List<String> command, Path workDirectory);
}
