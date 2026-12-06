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

import java.util.List;
import java.util.Objects;

import org.springframework.core.retry.RetryTemplate;

import dev.daymor.ultimanexus.jvm.application.contract.persistence.RetryPolicy;

// The framework's own RetryPolicy is the imported/dominant type here; Spring's
// identically-named org.springframework.core.retry.RetryPolicy is referenced by
// FQN because Java has no import-as for the unavoidable simple-name collision.
/**
 * Maps a vendor-neutral {@link RetryPolicy} onto a configured
 * {@link RetryTemplate} built on Spring Framework's native
 * {@code org.springframework.core.retry.RetryPolicy}.
 *
 * <p>
 * This is the one place the neutral retry values (attempt count, backoff,
 * multiplier, ceiling, jitter) meet the concrete retry engine — the seam that
 * keeps the {@code application-contract-persistence} contract free of any Spring
 * retry type. The neutral {@code maxAttempts} counts the first try; Spring's
 * {@code maxRetries} counts only the re-tries, so the mapping subtracts one. The
 * retryable-exception set is supplied by the caller (the configuration layer,
 * which knows Spring's data-access exception hierarchy) so this factory names no
 * concrete store exception either.
 * </p>
 *
 * {@snippet :
 *
 * RetryPolicy policy = new RetryPolicy(5, Duration.ofMillis(200), 2.0, Duration.ofSeconds(2), true);
 *
 * RetryTemplate template = RetryPolicyFactory.toRetryTemplate(policy, List.of(TransientDataAccessException.class));
 * }
 *
 * @author Malcolm Rozé
 * @see    RetryPersistenceBehavior
 * @since  0.9.0
 */
public final class RetryPolicyFactory {

    private RetryPolicyFactory() {

        // Not instantiable
    }

    /**
     * Builds a native {@link RetryTemplate} from the neutral policy and the
     * retryable-exception allowlist.
     *
     * @param  policy  the resolved neutral retry policy (must be
     *                 {@link RetryPolicy#enabled() enabled}).
     * @param  retryOn the exception types a failure must match to be retried; an
     *                 empty list retries any exception the store raises.
     * @return         a retry template configured from the policy.
     */
    public static
        RetryTemplate toRetryTemplate(final RetryPolicy policy, final List<Class<? extends Throwable>> retryOn) {

        Objects.requireNonNull(policy, "policy");
        Objects.requireNonNull(retryOn, "retryOn");

        final org.springframework.core.retry.RetryPolicy.Builder builder
            = org.springframework.core.retry.RetryPolicy.builder()
                .maxRetries(policy.maxAttempts() - 1L)
                .delay(policy.initialBackoff())
                .multiplier(policy.multiplier())
                .maxDelay(policy.maxBackoff());

        if (policy.jitter()) {

            builder.jitter(policy.initialBackoff());
        }

        if (!retryOn.isEmpty()) {

            builder.includes(retryOn);
        }
        return new RetryTemplate(builder.build());
    }
}
