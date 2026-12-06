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

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link JobFailures}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JobFailuresTest {

    /** The reason a non-retryable failure carries. */
    private static final String NOT_AUDIO = "not audio";

    /** A message. */
    private static final String WRAPPED = "wrapped";

    /** Another message. */
    private static final String PLAIN = "plain";

    /** A sentence a provider failure says. */
    private static final String BUSY = "Busy.";

    /** A reason key. */
    private static final String KEY = RunFailure.KEY_PREFIX + "ai-provider-unavailable";

    @Test
    void shouldRetryWhenTheFailureIsOrdinary() {

        assertThat(JobFailures.isRetryable(new IllegalStateException("busy"))).isTrue();
    }

    @Test
    void shouldNotRetryWhenTheNonRetryableFailureIsWrapped() {

        final RuntimeException wrapped = new IllegalStateException(WRAPPED, new NonRetryableJobException(NOT_AUDIO));

        assertThat(JobFailures.isRetryable(wrapped)).isFalse();
    }

    @Test
    void shouldDescribeTheFailureByItsMessageWhenItHasOne() {

        assertThat(JobFailures.describe(new NonRetryableJobException(NOT_AUDIO))).isEqualTo(NOT_AUDIO);
    }

    @Test
    void shouldDescribeTheFailureByItsTypeWhenItHasNoMessage() {

        assertThat(JobFailures.describe(new IllegalStateException())).isEqualTo(IllegalStateException.class.getName());
    }

    @Test
    void shouldTrimTheReasonWhenItIsLongerThanTheStoreKeeps() {

        assertThat(JobFailures.fitted("x".repeat(Job.MAX_ERROR_LENGTH + 1))).hasSize(Job.MAX_ERROR_LENGTH);
    }

    @Test
    void shouldRecordTheReasonKeyWithTheMessageWhenTheFailureNamesIt() {

        final ReasonedJobException failure = new ReasonedJobException(KEY, "The provider is busy.", null);

        assertThat(JobFailures.describe(new IllegalStateException(WRAPPED, failure)))
            .isEqualTo("[" + KEY + "] The provider is busy.");
        assertThat(JobFailures.reasonKey(new IllegalStateException(failure))).contains(KEY);
        assertThat(JobFailures.reasonKey(new IllegalStateException(PLAIN))).isEmpty();
    }

    @Test
    void shouldReadTheStoredReasonBackAndRefuseAnyOtherText() {

        assertThat(JobFailures.storedReason(JobFailures.describe(new ReasonedJobException(KEY, BUSY, null))))
            .contains(new RunFailure(KEY, BUSY));
        assertThat(JobFailures.storedReason("[not-ours] Busy.")).isEmpty();
        assertThat(JobFailures.storedReason("plain text")).isEmpty();
        assertThat(JobFailures.storedReason(null)).isEmpty();
    }

    @Test
    void shouldNameTheReasonOfRetryAtFailureToo() {

        final JobRetryAtException failure
            = new JobRetryAtException("The quota is spent.", java.time.Instant.EPOCH, KEY, null);

        assertThat(JobFailures.describe(failure)).isEqualTo("[" + KEY + "] The quota is spent.");
        assertThat(JobFailures.describe(new JobRetryAtException(PLAIN, java.time.Instant.EPOCH))).isEqualTo(PLAIN);
    }
}
