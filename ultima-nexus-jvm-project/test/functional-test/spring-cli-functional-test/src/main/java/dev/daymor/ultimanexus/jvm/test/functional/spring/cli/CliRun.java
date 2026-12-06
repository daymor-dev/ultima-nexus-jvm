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

package dev.daymor.ultimanexus.jvm.test.functional.spring.cli;

/**
 * What one in-process command-line invocation did: its exit code and everything it printed.
 *
 * <p>
 * A read command answers on the output stream and a refusal on the error stream, so the lookup suites assert them
 * apart from the exit code.
 * </p>
 *
 * {@snippet :
 *
 * CliRun run = execute("courier", "find-by-business-key", "CR-1");
 *
 * boolean found = run.exitCode() == 0 && run.out().contains("CR-1");
 * }
 *
 * @param  exitCode the exit code the invocation returned.
 * @param  out      what the invocation printed to its output stream.
 * @param  err      what the invocation printed to its error stream.
 * @author          Malcolm Rozé
 * @see             CliTestHarness
 * @since           0.9.0
 */
public record CliRun(int exitCode, String out, String err) {}
