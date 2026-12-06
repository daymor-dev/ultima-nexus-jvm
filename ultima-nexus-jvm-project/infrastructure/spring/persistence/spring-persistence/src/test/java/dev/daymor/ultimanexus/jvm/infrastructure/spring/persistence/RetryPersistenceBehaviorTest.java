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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.persistence;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.core.retry.RetryTemplate;

import dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistenceBehavior;
import dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistenceOperationKind;
import dev.daymor.ultimanexus.jvm.application.contract.persistence.RetryPolicy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link RetryPersistenceBehavior}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RetryPersistenceBehaviorTest {

    /** The wrapped output-port bean name. */
    private static final String PORT = "companyOutputPort";

    /** The number of attempts before the retrying call finally succeeds. */
    private static final int SUCCESS_ATTEMPT = 3;

    /** A three-attempt, fixed-tiny-backoff retry policy. */
    private static final RetryPolicy THREE_ATTEMPTS
        = new RetryPolicy(SUCCESS_ATTEMPT, Duration.ofMillis(1), 1.0, Duration.ofMillis(1), false);

    private static PersistenceBehavior behavior(final List<Class<? extends Throwable>> retryOn) {

        final RetryTemplate template = RetryPolicyFactory.toRetryTemplate(THREE_ATTEMPTS, retryOn);
        return new RetryPersistenceBehavior(template);
    }

    @Test
    void shouldReturnResultWithoutRetryWhenCallSucceeds() throws Exception {

        final AtomicInteger attempts = new AtomicInteger();
        final PersistenceBehavior behavior = behavior(List.of());

        final String result = behavior.around(PersistenceOperationKind.WRITE, PORT, () -> {

            attempts.incrementAndGet();
            return "ok";
        });

        assertThat(result).isEqualTo("ok");
        assertThat(attempts).hasValue(1);
    }

    @Test
    void shouldRetryUntilSuccessWhenTransientFailureThenSucceeds() throws Exception {

        final AtomicInteger attempts = new AtomicInteger();
        final PersistenceBehavior behavior = behavior(List.of(IllegalStateException.class));
        final String recovered = "recovered";

        final String result = behavior.around(PersistenceOperationKind.WRITE, PORT, () -> {

            if (attempts.incrementAndGet() < SUCCESS_ATTEMPT) {

                throw new IllegalStateException("transient");
            }
            return recovered;
        });

        assertThat(result).isEqualTo(recovered);
        assertThat(attempts).hasValue(SUCCESS_ATTEMPT);
    }

    @Test
    void shouldPropagateOriginalExceptionWhenRetriesExhausted() {

        final AtomicInteger attempts = new AtomicInteger();
        final PersistenceBehavior behavior = behavior(List.of(IllegalStateException.class));
        final String message = "still failing";

        assertThatThrownBy(() -> behavior.around(PersistenceOperationKind.WRITE, PORT, () -> {

            attempts.incrementAndGet();
            throw new IllegalStateException(message);
        })).isInstanceOf(IllegalStateException.class).hasMessage(message);

        assertThat(attempts).hasValue(SUCCESS_ATTEMPT);
    }

    @Test
    void shouldNotRetryWhenExceptionNotInRetryOnSet() {

        final AtomicInteger attempts = new AtomicInteger();
        final PersistenceBehavior behavior = behavior(List.of(IllegalStateException.class));

        assertThatThrownBy(() -> behavior.around(PersistenceOperationKind.WRITE, PORT, () -> {

            attempts.incrementAndGet();
            throw new IllegalArgumentException("not retryable");
        })).isInstanceOf(IllegalArgumentException.class);

        assertThat(attempts).hasValue(1);
    }
}
