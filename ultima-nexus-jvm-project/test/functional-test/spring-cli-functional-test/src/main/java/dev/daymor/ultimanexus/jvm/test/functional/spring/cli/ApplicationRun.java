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

package dev.daymor.ultimanexus.jvm.test.functional.spring.cli;

/**
 * How an application started by {@link ApplicationProcess} ended.
 *
 * {@snippet :
 * assertThat(run.ended()).as("the application ends after the command:%n%s", run.output()).isTrue();
 * }
 *
 * @param  ended  whether the application ended by itself within the bound; {@code false} when it had to be stopped,
 *                as a web application left listening is.
 * @param  status the exit status of the JVM; when the application had to be stopped, the status of the forced stop.
 * @param  output what the application wrote to standard output.
 * @param  errors what the application wrote to standard error.
 * @author        Malcolm Rozé
 * @see           ApplicationProcess
 * @since         0.9.0
 */
public record ApplicationRun(boolean ended, int status, String output, String errors) {}
