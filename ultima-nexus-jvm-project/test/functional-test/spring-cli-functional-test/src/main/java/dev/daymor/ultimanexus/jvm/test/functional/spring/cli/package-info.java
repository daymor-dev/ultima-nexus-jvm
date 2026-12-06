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

/**
 * Functional test interfaces for the {@code @ExposeCli} command-line input
 * transport.
 *
 * <p>
 * Provides {@link CliTestHarness} — the template hooks a command-line-driven
 * functional test supplies, plus the shared mechanics that assemble the same
 * command tree the startup runner builds and execute it in-process — and
 * {@link FTCliWriteTest}, the write suite asserting a {@code save} invocation
 * persists. A CLI-driven entity returns no response body, so the assertions run
 * against the real table over JDBC.
 * </p>
 *
 * <p>
 * {@link ApplicationProcess} starts an application in a JVM of its own, the
 * way {@code java -jar app.jar <command>} does, so a test can show that a
 * command-line invocation runs the command and then ends the application.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.test.functional.spring.cli;

import org.jspecify.annotations.NullMarked;
