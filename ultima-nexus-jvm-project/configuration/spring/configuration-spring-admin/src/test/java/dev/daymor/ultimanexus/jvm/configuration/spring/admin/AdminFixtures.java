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

import java.time.Duration;
import java.util.Map;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRunDetail;

/**
 * The values the tests of the operator routes share.
 */
final class AdminFixtures {

    /** The role every group requires in the tests. */
    static final String OPERATOR = "OPERATOR";

    /** The authority of the role every group requires. */
    static final String OPERATOR_AUTHORITY = "ROLE_OPERATOR";

    /** The authority of a caller without the role. */
    static final String USER_AUTHORITY = "ROLE_USER";

    /** A schedule name no schedule has. */
    static final String UNKNOWN = "unknown";

    /** The route prefix. */
    static final String PATH = "/admin";

    /** The duration of the fake run, in milliseconds. */
    static final long RUN_MILLIS = 412;

    /** When the fake run started. */
    static final String STARTED_TEXT = "2026-10-31T02:00:00Z";

    /** How a run that worked is reported. */
    static final String SUCCEEDED = "SUCCEEDED";

    /** The counts of a run that queued nothing. */
    static final Map<String, Long> NONE_QUEUED = Map.of("batches", 0L, "queued", 0L);

    /** The detail of a run that found nothing pending, as the routes show it. */
    static final ScheduleRunDetail NOTHING_PENDING
        = ScheduleRunDetail.of(ScheduleRunDetail.Reason.NOTHING_PENDING, NONE_QUEUED);

    /** The view of {@link #NOTHING_PENDING}. */
    static final RunDetailView NOTHING_PENDING_VIEW
        = new RunDetailView("NOTHING_PENDING", "ultima-nexus.schedule.run.nothing-pending", NONE_QUEUED, null);

    /** The wait of a request. */
    static final Duration WAIT = Duration.ofSeconds(5);

    /** How long a run can be followed. */
    static final Duration RETENTION = Duration.ofHours(1);

    /** The longest wait the settings accept, in minutes. */
    private static final long LONGEST_MINUTES = 5;

    /** A wait just beyond the longest the settings accept. */
    static final Duration TOO_LONG = Duration.ofMinutes(LONGEST_MINUTES).plusMillis(1);

    /** The settings with every group open to the role. */
    static final AdminProperties OPEN = new AdminProperties(PATH, new AdminProperties.Group(OPERATOR),
        new AdminProperties.Group(OPERATOR), new AdminProperties.Group(OPERATOR), WAIT, false, RETENTION);

    private AdminFixtures() {

        // Not instantiable
    }
}
