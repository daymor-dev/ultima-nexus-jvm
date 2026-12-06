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

package dev.daymor.ultimanexus.jvm.application.contract.job;

import java.time.Instant;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link JobStatus}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JobStatusTest {

    /** Why the job's last attempt failed. */
    private static final String FAILURE = "the renderer timed out";

    /** How many attempts the job took. */
    private static final int ATTEMPTS = 3;

    @Test
    void shouldKeepTheStateAttemptsAndLastErrorWhenReadFromJob() {

        // Arrange
        final Job job = new Job("job-1", JobRequest.of("recording.backdrop.derive", "recording-1", "upload-1"),
            JobState.FAILED, ATTEMPTS, FAILURE, Instant.EPOCH, Instant.EPOCH);

        // Act
        final JobStatus status = JobStatus.of(job);

        // Assert
        assertThat(status).isEqualTo(new JobStatus(JobState.FAILED, ATTEMPTS, FAILURE));
    }

    @Test
    void shouldAllowNoLastErrorWhenNoAttemptFailed() {

        // Act
        final JobStatus status = new JobStatus(JobState.SUCCEEDED, 1, null);

        // Assert
        assertThat(status.lastError()).isNull();
    }

    @Test
    void shouldRefuseStatusWithoutState() {

        assertThatThrownBy(() -> new JobStatus(null, 0, null)).isInstanceOf(NullPointerException.class);
    }
}
