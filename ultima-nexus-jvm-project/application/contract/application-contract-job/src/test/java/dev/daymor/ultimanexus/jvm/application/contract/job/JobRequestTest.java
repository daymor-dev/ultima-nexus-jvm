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

package dev.daymor.ultimanexus.jvm.application.contract.job;

import java.time.Instant;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link JobRequest} and {@link Job}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JobRequestTest {

    /** The kind every request asks for. */
    private static final String KIND = "track.transcode";

    /** The subject every request is about. */
    private static final String KEY = "track-1";

    /** The handler's input. */
    private static final String PAYLOAD = "file-1";

    /** The tenant a request is recorded under. */
    private static final String ACME = "acme";

    /** The instant a delayed request starts after. */
    private static final Instant START = Instant.parse("2026-10-12T07:00:00Z");

    /** A job identifier. */
    private static final String JOB_ID = "job-1";

    @Test
    void shouldCreateEveryRequestAsNewWhenNoDedupeKeyIsGiven() {

        assertThat(JobRequest.of(KIND, KEY, PAYLOAD).dedupeKey()).isNull();
    }

    @Test
    void shouldCarryTheDedupeKeyWhenOneIsGiven() {

        assertThat(JobRequest.of(KIND, KEY, PAYLOAD).withDedupeKey(PAYLOAD).dedupeKey()).isEqualTo(PAYLOAD);
    }

    @Test
    void shouldBeDueAtOnceWhenNoStartAfterIsGiven() {

        assertThat(JobRequest.of(KIND, KEY, PAYLOAD).startAfter()).isNull();
    }

    @Test
    void shouldCarryTheStartInstantWhenOneIsGiven() {

        final Instant start = START;

        assertThat(JobRequest.of(KIND, KEY, PAYLOAD).withDedupeKey(PAYLOAD).withStartAfter(start))
            .extracting(JobRequest::startAfter, JobRequest::dedupeKey)
            .containsExactly(start, PAYLOAD);
    }

    @Test
    void shouldRefuseTheRequestWhenTheKeyIsLongerThanTheStoreKeeps() {

        final String tooLong = "k".repeat(JobRequest.MAX_IDENTIFIER_LENGTH + 1);

        assertThatThrownBy(() -> new JobRequest(KIND, tooLong, null, PAYLOAD, null, null))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldExposeTheRequestThroughTheJobWhenReadingIt() {

        final Job job = new Job(JOB_ID, JobRequest.of(KIND, KEY, PAYLOAD), JobState.PENDING, 0, null, Instant.EPOCH,
            Instant.EPOCH);

        assertThat(job.kind() + job.key() + job.payload()).isEqualTo(KIND + KEY + PAYLOAD);
    }

    @Test
    void shouldNameNoTenantWhenProducerBuildsTheRequest() {

        assertThat(JobRequest.of(KIND, KEY, PAYLOAD).tenant()).isNull();
    }

    @Test
    void shouldKeepTheTenantThroughEveryAdjustmentWhenRecordedUnderOne() {

        final Instant start = START;

        final JobRequest request
            = JobRequest.of(KIND, KEY, PAYLOAD).underTenant(ACME).withDedupeKey(PAYLOAD).withStartAfter(start);

        assertThat(request.tenant()).isEqualTo(ACME);
        assertThat(new Job(JOB_ID, request, JobState.PENDING, 0, null, start, start).tenant()).isEqualTo(ACME);
    }

    @Test
    void shouldRefuseTheRequestWhenItsTenantIsBlank() {

        final JobRequest request = JobRequest.of(KIND, KEY, PAYLOAD);

        assertThatThrownBy(() -> request.underTenant(" ")).isInstanceOf(IllegalArgumentException.class);
    }
}
