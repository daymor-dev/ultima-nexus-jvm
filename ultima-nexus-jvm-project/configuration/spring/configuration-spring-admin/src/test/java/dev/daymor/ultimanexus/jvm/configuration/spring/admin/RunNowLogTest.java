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

import java.time.Instant;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The log of run-now requests stays bounded and forgets the oldest request first.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RunNowLogTest {

    /** The schedule of the requests. */
    private static final String SCHEDULE = "nightly";

    /** The first request. */
    private static final Instant FIRST = Instant.parse("2026-11-18T10:00:00Z");

    @Test
    void shouldDropTheOldestRequestWhenMoreThanTheCapacityWereMade() {

        final RunNowLog log = new RunNowLog();

        for (int index = 0; index <= RunNowLog.CAPACITY; index++) {

            log.begin(SCHEDULE, FIRST.plusMillis(index));
        }

        assertThat(log.find(SCHEDULE, FIRST)).isEmpty();
        assertThat(log.find(SCHEDULE, FIRST.plusMillis(1))).isPresent();
        assertThat(log.find(SCHEDULE, FIRST.plusMillis(RunNowLog.CAPACITY))).isPresent();
    }

    @Test
    void shouldKeepRequestGoingUntilItEnds() {

        final RunNowLog log = new RunNowLog();

        log.begin(SCHEDULE, FIRST);
        assertThat(log.find(SCHEDULE, FIRST).orElseThrow().ended()).isFalse();
        log.finish(SCHEDULE, FIRST, null);

        assertThat(log.find(SCHEDULE, FIRST).orElseThrow().ended()).isTrue();
        assertThat(log.find(SCHEDULE, FIRST).orElseThrow().outcome()).isEmpty();
    }
}
