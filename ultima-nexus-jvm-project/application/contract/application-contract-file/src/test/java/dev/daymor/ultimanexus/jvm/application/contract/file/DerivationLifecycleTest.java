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

package dev.daymor.ultimanexus.jvm.application.contract.file;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link DerivationLifecycle}: the phases, the bounded and safe reason, and the sink that never lets a
 * listener fail the job.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DerivationLifecycleTest {

    /** The owning entity. */
    private static final String ENTITY = "Track";

    /** The derived attachment. */
    private static final String ATTACHMENT = "stream";

    /** The owner. */
    private static final UUID OWNER = UUID.randomUUID();

    /** The upload. */
    private static final UUID UPLOAD = UUID.randomUUID();

    /** Why an attempt failed. */
    private static final String TIMEOUT = "ffmpeg did not finish";

    /** Why a job was given up. */
    private static final String REFUSED = "refused";

    /** The attempt the tests announce. */
    private static final int ATTEMPT = 2;

    @Test
    void shouldAnnounceTheStartOfAttemptWithoutReason() {

        // Act
        final DerivationLifecycle event = DerivationLifecycle.started(ENTITY, ATTACHMENT, OWNER, UPLOAD, ATTEMPT);

        // Assert
        assertThat(event).returns(DerivationLifecycle.Phase.STARTED, DerivationLifecycle::phase)
            .returns(ENTITY, DerivationLifecycle::entity)
            .returns(ATTACHMENT, DerivationLifecycle::attachment)
            .returns(OWNER, DerivationLifecycle::ownerId)
            .returns(UPLOAD, DerivationLifecycle::uploadId)
            .returns(ATTEMPT, DerivationLifecycle::attempt)
            .returns(null, DerivationLifecycle::reason);
        assertThat(event.isOf(ENTITY, ATTACHMENT)).isTrue();
        assertThat(event.isOf(ENTITY, "audio")).isFalse();
    }

    @Test
    void shouldCarryTheReasonOfRetryAndOfGiveUp() {

        // Act
        final DerivationLifecycle retrying
            = DerivationLifecycle.retrying(ENTITY, ATTACHMENT, OWNER, UPLOAD, ATTEMPT, TIMEOUT);
        final DerivationLifecycle failed
            = DerivationLifecycle.failed(ENTITY, ATTACHMENT, OWNER, UPLOAD, ATTEMPT, REFUSED);

        // Assert
        assertThat(retrying).returns(DerivationLifecycle.Phase.RETRYING, DerivationLifecycle::phase)
            .returns(TIMEOUT, DerivationLifecycle::reason);
        assertThat(failed).returns(DerivationLifecycle.Phase.FAILED, DerivationLifecycle::phase)
            .returns(REFUSED, DerivationLifecycle::reason);
    }

    @Test
    void shouldBoundTheReasonAndStripControlCharacters() {

        // Arrange
        final String hostile = "line one\nline two\u001b[31m" + "x".repeat(DerivationLifecycle.MAX_REASON_LENGTH * 2);

        // Act
        final DerivationLifecycle event
            = DerivationLifecycle.failed(ENTITY, ATTACHMENT, OWNER, UPLOAD, ATTEMPT, hostile);

        // Assert
        assertThat(event.reason()).hasSize(DerivationLifecycle.MAX_REASON_LENGTH)
            .startsWith("line one line two")
            .doesNotContain("\n", "\u001b");
    }

    @Test
    void shouldNeverAnnounceFailureWithoutSayingWhy() {

        // Act
        final DerivationLifecycle event = DerivationLifecycle.failed(ENTITY, ATTACHMENT, OWNER, UPLOAD, ATTEMPT, " \n");

        // Assert
        assertThat(event.reason()).isNotBlank();
    }

    @Test
    void shouldRefuseMissingComponentOrNegativeAttempt() {

        // Act / Assert
        assertThatThrownBy(() -> DerivationLifecycle.started(ENTITY, ATTACHMENT, OWNER, UPLOAD, -1))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> DerivationLifecycle.started(null, ATTACHMENT, OWNER, UPLOAD, 1))
            .isInstanceOf(NullPointerException.class);
    }

    @Test
    void shouldHandTheEventToTheSinkAndSwallowListenerFailure() {

        // Arrange
        final AtomicInteger delivered = new AtomicInteger();
        final DerivationLifecycle event = DerivationLifecycle.started(ENTITY, ATTACHMENT, OWNER, UPLOAD, 1);

        // Act
        DerivationLifecycle.publishQuietly(announced -> delivered.incrementAndGet(), event);
        DerivationLifecycle.publishQuietly(announced -> {

            throw new IllegalStateException("listener broke");
        }, event);

        // Assert
        assertThat(delivered).hasValue(1);
    }
}
