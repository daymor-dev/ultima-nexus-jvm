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

/**
 * One registered schedule, as an operator sees it.
 *
 * <p>
 * {@code enabled} is {@code true} for every listed schedule: a schedule switched off by configuration is
 * cancelled, so it is not registered and not listed.
 * </p>
 *
 * @param  name             the schedule name.
 * @param  kind             {@code CRON}, {@code FIXED_RATE} or {@code FIXED_DELAY}.
 * @param  enabled          whether the schedule is registered.
 * @param  runNowInProgress whether a run started through the run-now route is still going.
 * @param  cadence          the cron expression of a cron schedule, the ISO-8601 interval of another kind.
 * @param  nextRunAt        when the schedule is next expected to fire, ISO-8601 in UTC, when the backend knows.
 * @param  lastRun          the most recent run on this instance, when there was one.
 * @author                  Malcolm Rozé
 * @since                   0.9.0
 */
public record ScheduleView(
    String name, String kind, boolean enabled, boolean runNowInProgress, @Nullable String cadence,
    @Nullable String nextRunAt, @Nullable RunView lastRun) {}
