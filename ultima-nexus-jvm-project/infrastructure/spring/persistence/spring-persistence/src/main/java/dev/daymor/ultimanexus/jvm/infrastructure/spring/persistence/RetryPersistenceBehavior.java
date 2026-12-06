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

import java.util.Objects;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;
import org.springframework.core.retry.RetryException;
import org.springframework.core.retry.RetryTemplate;

import dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistenceBehavior;
import dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistenceCallable;
import dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistenceOperationKind;
import dev.daymor.ultimanexus.jvm.application.contract.persistence.RetryPolicy;

/**
 * The retry {@link PersistenceBehavior} backend — wraps a port call in Spring
 * Framework's native {@link RetryTemplate} so a transient store failure (a
 * dropped connection, a deadlock the database asks the caller to retry) is
 * re-attempted with escalating backoff instead of surfacing on the first miss.
 *
 * <p>
 * The behavior is built from a resolved neutral {@link RetryPolicy} — the
 * operator's per-policy values — mapped onto a Spring
 * {@code org.springframework.core.retry.RetryPolicy} by {@link RetryPolicyFactory}.
 * Because a re-run must not double a committed effect, only side-effect-free
 * {@link PersistenceOperationKind#READ reads} and writes whose failure provably
 * rolled the transaction back are retried; the configured retryable-exception set
 * (deadlock / connection failures the store rolls back) enforces that on the
 * write side, so a partial-effect failure is never retried. When the policy is
 * {@link RetryPolicy#enabled() disabled} the framework does not construct this
 * behavior at all — it never wraps a port it would only pass through.
 * </p>
 *
 * <p>
 * On exhaustion the native template raises a {@link RetryException} carrying the
 * last real failure as its cause; this behavior unwraps it so the caller sees the
 * store's own exception, exactly as if no retry had wrapped the call.
 * </p>
 *
 * {@snippet :
 *
 * RetryPolicy policy = new RetryPolicy(3, Duration.ofMillis(100), 2.0, Duration.ofSeconds(1), true);
 *
 * PersistenceBehavior retry = new RetryPersistenceBehavior(RetryPolicyFactory.toSpringPolicy(policy));
 *
 * Company saved = retry.around(PersistenceOperationKind.WRITE, "companyOutputPort", () -> repository.save(company));
 * }
 *
 * @author Malcolm Rozé
 * @see    RetryPolicyFactory
 * @see    PersistenceBehavior
 * @since  0.9.0
 */
public final class RetryPersistenceBehavior implements PersistenceBehavior {

    /** The native retry template configured from the neutral policy. */
    private final RetryTemplate retryTemplate;

    /**
     * Creates a retry behavior driven by the given native retry template.
     *
     * @param retryTemplate the Spring retry template built from the resolved
     *                      policy (see {@link RetryPolicyFactory}).
     */
    public RetryPersistenceBehavior(final RetryTemplate retryTemplate) {

        this.retryTemplate = Objects.requireNonNull(retryTemplate, "retryTemplate");
    }

    @Override
    @SuppressWarnings("checkstyle:IllegalThrows")
    @SuppressFBWarnings(
        value = "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION",
        justification = "The SPI must propagate any store failure unchanged, so a broad throws is intentional.")
    public <T extends @Nullable Object> T around(
        final PersistenceOperationKind kind, final String portName, final PersistenceCallable<T> call)
        throws Exception {

        try {

            return retryTemplate.execute(call::call);
        } catch (final RetryException retryException) {

            throw unwrap(retryException);
        }
    }

    private static Exception unwrap(final RetryException retryException) {

        final Throwable cause = retryException.getCause();

        if (cause instanceof final Exception exception) {

            return exception;
        }
        return retryException;
    }
}
