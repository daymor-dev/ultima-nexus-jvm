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

package dev.daymor.ultimanexus.jvm.application.contract.logging;

import org.jspecify.annotations.Nullable;

/**
 * Vendor-neutral port for binding correlation keys (request id,
 * tenant id, trace id, ...) to the current execution scope. Bridged
 * to SLF4J's {@code MDC} by the Spring infrastructure, but the
 * contract carries no SLF4J import so a future Quarkus / Micronaut
 * implementation can bind to its native context.
 *
 * <p>
 * The framework's correlation-id filter populates the context at
 * the start of every request and clears it on the way out;
 * generated code does not call this port itself. Application code
 * that wants to add a custom correlation key for the duration of a
 * call uses {@link #bind(String, String)} inside a try-finally that
 * calls {@link #unbind(String)} on the way out:
 * </p>
 *
 * {@snippet :
 * LoggingContext context = injectedBean;
 * context.bind("order.id", orderId.toString());
 *
 * try {
 *
 *     processOrder();
 * } finally {
 *
 *     context.unbind("order.id");
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    CorrelationKeys
 * @since  0.9.0
 */
public interface LoggingContext {

    /**
     * Binds a correlation key on the current execution scope.
     * Replaces any prior binding for the same key.
     *
     * @param key   the canonical key name (see
     *              {@link CorrelationKeys}).
     * @param value the value to bind; {@code null} is treated as
     *              {@link #unbind(String)}.
     */
    void bind(String key, @Nullable String value);

    /**
     * Removes a binding previously established by
     * {@link #bind(String, String)}.
     *
     * @param key the key to remove.
     */
    void unbind(String key);

    /**
     * Returns the value bound for the given key on the current
     * execution scope, or {@code null} when nothing is bound.
     *
     * @param  key the key to look up.
     * @return     the bound value or {@code null}.
     */
    @Nullable
    String get(String key);

    /**
     * Clears every binding on the current execution scope. The
     * framework filter calls this on request completion so a
     * pooled-thread reuse does not leak prior-request context.
     */
    void clear();
}
