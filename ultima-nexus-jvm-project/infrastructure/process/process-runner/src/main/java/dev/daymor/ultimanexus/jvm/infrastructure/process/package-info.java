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
 * Runs an external program to completion, fenced: its arguments as a list and never through a shell, its
 * standard input empty, both output streams collected in files rather than pipes, and a hard timeout after
 * which it is killed.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.process.ProcessRunner} runs the program and answers a
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.process.ProcessResult}; a run that cannot reach the end
 * raises a {@link dev.daymor.ultimanexus.jvm.infrastructure.process.ProcessFailure} naming why. It has no
 * dependency, so any adapter wrapping a command-line tool — an image renderer, an audio transcoder — shares
 * one tested runner.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.process;

import org.jspecify.annotations.NullMarked;
