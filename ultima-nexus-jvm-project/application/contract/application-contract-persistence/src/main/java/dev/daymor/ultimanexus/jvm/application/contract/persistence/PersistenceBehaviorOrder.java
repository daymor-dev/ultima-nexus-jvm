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

/**
 * The order (precedence) values the framework's own {@link PersistenceBehavior}
 * implementations occupy, and the reference points a custom behavior orders
 * itself against.
 *
 * <p>
 * A port's behavior chain is a sorted list: the value returned here (or a
 * custom behavior's own order) decides how far <em>outside</em> the store call a
 * behavior sits. Lower means further out — it wraps everything with a higher
 * value. The store round-trip is the innermost call; a behavior with a lower
 * order therefore observes the retries, routing, and store latency of every
 * behavior ordered after it.
 * </p>
 *
 * <p>
 * The framework pins its built-ins to fixed values and leaves a wide gap in the
 * middle — the default {@code 0} band — for custom behaviors. A custom
 * behavior annotated {@code @Order(...)} (or implementing {@code Ordered})
 * slots into the chain relative to these constants: use a value below
 * {@link #METRICS} to time even the metrics, between {@link #CIRCUIT_BREAKER}
 * and {@link #RETRY} (the default band) to sit inside the breaker but outside
 * the retry, or above {@link #ROUTING} to run per store attempt closest to the
 * datasource.
 * </p>
 *
 * {@snippet :
 * @Component
 * @Order(PersistenceBehaviorOrder.CIRCUIT_BREAKER + 10)
 * public final class AuditPersistenceBehavior implements PersistenceBehavior {
 *
 *     @Override
 *     public <T> T around(PersistenceOperationKind kind, String portName, PersistenceCallable<T> call)
 *         throws Exception {
 *
 *         // runs inside the circuit breaker, outside the retry
 *         return call.call();
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    PersistenceBehavior
 * @since  0.9.0
 */
@SuppressWarnings("PMD.DataClass")
public final class PersistenceBehaviorOrder {

    /**
     * The metrics behavior — outermost, so its timing spans every retry, the
     * routing, and the store round-trip.
     */
    public static final int METRICS = -20_000;

    /**
     * The circuit-breaker behavior — outside the retry, so a tripped breaker
     * short-circuits before any attempt is retried.
     */
    public static final int CIRCUIT_BREAKER = -10_000;

    /**
     * The default order of a custom behavior that declares none: the middle
     * band, inside the circuit breaker and outside the retry.
     */
    public static final int DEFAULT = 0;

    /**
     * The retry behavior — inside the custom band, so a custom behavior wraps
     * (and thus sees every attempt of) the retry unless it orders itself higher.
     */
    public static final int RETRY = 10_000;

    /**
     * The read-replica routing behavior — innermost, closest to the store, so
     * each retried attempt is routed afresh.
     */
    public static final int ROUTING = 20_000;

    private PersistenceBehaviorOrder() {

        // Not instantiable
    }
}
