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

package dev.daymor.ultimanexus.jvm.configuration.spring.admin;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.job.RunRef;

/**
 * One run of a schedule, as an operator sees it.
 *
 * @param  outcome        how the run ended: {@code SUCCEEDED}, {@code FAILED}, {@code SKIPPED} or {@code NOT_OWNED}.
 * @param  startedAt      when the run started, ISO-8601 in UTC.
 * @param  durationMillis how long the run took, in milliseconds.
 * @param  failure        the failure message of a failed run; only present when
 *                        {@code ultima-nexus.admin.expose-failure-messages} is on.
 * @param  detail         what the run did (reason and counts), when the task reports it; {@code null} for a task that
 *                        does not.
 * @param  run            this run, to follow at {@code GET <admin>/schedules/{name}/runs/{id}}.
 * @param  follows        the background work the run queued (a sweep queues batches that a worker runs later), to
 *                        follow at the route of its kind, or {@code null} when it queued nothing.
 * @author                Malcolm Rozé
 * @since                 0.9.0
 */
public record RunView(
    String outcome, String startedAt, long durationMillis, @Nullable String failure, @Nullable RunDetailView detail,
    @Nullable RunRef run, @Nullable RunRef follows) {}
