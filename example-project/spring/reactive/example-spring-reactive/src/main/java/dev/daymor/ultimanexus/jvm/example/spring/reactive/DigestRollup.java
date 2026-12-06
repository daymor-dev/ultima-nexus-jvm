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

package dev.daymor.ultimanexus.jvm.example.spring.reactive;

import java.time.Duration;
import java.util.Map;

import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduleRunDetail;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ScheduledTaskPort;

/**
 * Registers the one schedule the operator routes list and run in this example.
 *
 * <p>
 * The rollup stands for any periodic job an application owns: it is cheap, pauses a moment so an operator can see it
 * running, and is registered through {@link ScheduledTaskPort} like the schedules the processors generate. Its
 * cadence is an hour with an hour's initial delay, so it only ever runs when an operator asks for it through
 * {@code POST /api/admin/schedules/digest-rollup/run}.
 * </p>
 *
 * <p>
 * The run reports what it did: the answer of run-now carries {@code "detail": {"reason": "COMPLETED", "counts":
 * {"digests": 3}, ...}}, and the same detail is listed with the schedule's last run.
 * </p>
 *
 * {@snippet :
 *
 * // GET /api/admin/schedules (role ADMIN)
 * // -> 200 [{"name":"digest-rollup","kind":"FIXED_DELAY","enabled":true,"runNowInProgress":false,"cadence":"PT1H"}]
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
class DigestRollup {

    /** The schedule name the operator routes use. */
    static final String NAME = "digest-rollup";

    /** The count the run reports. */
    static final String DIGESTS = "digests";

    /** How many digests every run reports. */
    static final long DIGEST_COUNT = 3;

    /** How long a run lasts, so a second run-now request meets a run in progress. */
    private static final Duration RUN_TIME = Duration.ofSeconds(2);

    /** The cadence and the initial delay. */
    private static final Duration CADENCE = Duration.ofHours(1);

    // The run says what it did, so the run-now answer and the schedule listing show "completed, 3 digests" instead of a
    // bare SUCCEEDED; a run with no digest to roll up would say NOTHING_PENDING the same way.
    private static ScheduleRunDetail rolledUp() {

        return ScheduleRunDetail.of(ScheduleRunDetail.Reason.COMPLETED, Map.of(DIGESTS, DIGEST_COUNT));
    }

    /**
     * Registers the schedule once the application has started.
     *
     * @param  schedules the schedule port.
     * @return           the runner registering it.
     */
    @Bean
    ApplicationRunner registerDigestRollup(final ScheduledTaskPort schedules) {

        return arguments -> schedules.registerReactive(ScheduleDefinition.fixedDelay(NAME, CADENCE, CADENCE),
            () -> JdkFlowAdapter.publisherToFlowPublisher(Mono.delay(RUN_TIME).thenReturn(rolledUp())));
    }
}
