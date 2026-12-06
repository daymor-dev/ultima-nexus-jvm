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

package dev.daymor.ultimanexus.jvm.application.contract.persistence;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;

/**
 * Vendor-neutral SPI for a behavior woven <em>around</em> a generated output
 * port — the persistence-path counterpart of an around-advice, letting retry,
 * read-replica routing, and port-boundary metrics change <em>how persistence
 * behaves</em> without touching the use case that drives it.
 *
 * <p>
 * The framework wraps each generated {@code {Entity}OutputPort} bean so every
 * store call flows through {@link #around}: a behavior receives the call's
 * {@link PersistenceOperationKind kind}, the port's bean name (a stable,
 * low-cardinality tag), and a {@link PersistenceCallable deferred invocation} of
 * the real port method. It may invoke the callable once, retry it, time it, or
 * route it, then return the result or propagate the failure. The contract
 * carries no Spring / Resilience4j / datasource type; a Spring binding supplies
 * the concrete retry engine (the framework's native
 * {@code org.springframework.core.retry.RetryTemplate} backend), the routing
 * datasource, and the metrics recorder, and a future non-Spring base supplies
 * its own — exactly the seam every other framework feature uses.
 * </p>
 *
 * <p>
 * This is an open extension point. A Spring application contributes its own
 * behavior simply by declaring a {@code @Component} that implements this
 * interface: the framework folds it into every generated port's chain
 * automatically — a circuit breaker, per-tenant datasource routing, a
 * write-side field encryptor, an audit-trail recorder, or a port-level cache all
 * arrive as one small bean, with no change to generated code. Custom behaviors
 * apply globally by default; order them relative to the built-ins with
 * {@code @Order} (or by implementing {@code Ordered}) against the reference
 * points in {@link PersistenceBehaviorOrder} — lower means further out.
 * </p>
 *
 * <p>
 * Behaviors compose: the framework sorts them by order (metrics outermost, then
 * the circuit breaker, then the custom band, then retry, then routing innermost)
 * and folds the chain so each behavior's callable is the next behavior in line,
 * with the real port at the tail. An implementation that does not apply to a call
 * must invoke the callable unchanged — never swallow the result or the exception.
 * A behavior that opts out entirely for a given kind (for example, a write-only
 * retry policy asked to wrap a read) returns {@code call.call()} directly.
 * </p>
 *
 * {@snippet :
 * public final class TimingBehavior implements PersistenceBehavior {
 *
 *     @Override
 *     public <T> T around(PersistenceOperationKind kind, String portName, PersistenceCallable<T> call)
 *         throws Exception {
 *
 *         long startNanos = System.nanoTime();
 *
 *         try {
 *
 *             return call.call();
 *         } finally {
 *
 *             recordDuration(portName, System.nanoTime() - startNanos);
 *         }
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    PersistenceCallable
 * @see    PersistenceBehaviorOrder
 * @see    PersistencePolicy
 * @since  0.9.0
 */
@FunctionalInterface
public interface PersistenceBehavior {

    /**
     * Runs the wrapped port call under this behavior.
     *
     * @param  <T>       the port method's return type
     * @param  kind      whether the call reads or writes the store
     * @param  portName  the Spring bean name of the wrapped output port — a
     *                   stable, low-cardinality identifier for tagging and logging
     * @param  call      the deferred invocation of the real port method
     * @return           the port method's result, which may be {@code null}
     * @throws Exception the store failure, propagated unchanged when the behavior
     *                   does not (or can no longer) recover from it
     */
    @SuppressWarnings({
        "checkstyle:IllegalThrows", "PMD.SignatureDeclareThrowsException"
    })
    @SuppressFBWarnings(
        value = "THROWS_METHOD_THROWS_CLAUSE_BASIC_EXCEPTION",
        justification = "The SPI must propagate any store failure unchanged, so a broad throws is intentional.")
    <T extends @Nullable Object> T around(PersistenceOperationKind kind, String portName, PersistenceCallable<T> call)
        throws Exception;
}
