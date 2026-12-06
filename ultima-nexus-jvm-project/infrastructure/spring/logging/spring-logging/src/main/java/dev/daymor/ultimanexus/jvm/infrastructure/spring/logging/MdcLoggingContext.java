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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.logging;

import org.jspecify.annotations.Nullable;
import org.slf4j.MDC;

import dev.daymor.ultimanexus.jvm.application.contract.logging.LoggingContext;

/**
 * SLF4J-{@link MDC}-backed implementation of {@link LoggingContext}.
 *
 * <p>
 * Every binding made through this implementation lands on SLF4J's
 * {@link MDC} so every log record emitted on the current request
 * thread (via the framework's {@link LoggingObservationHandler}, a
 * user-written {@code log.info(...)} call, or the Spring framework
 * itself) carries the correlation keys without further plumbing. The
 * framework's {@link MdcCorrelationIdFilter} installs the request
 * id on the way in and clears every binding on the way out so a
 * pooled-thread reuse does not leak prior-request context.
 * </p>
 *
 * <p>
 * SLF4J 2.x's MDC is thread-scoped: a binding made on the request
 * thread is visible to log records emitted from that same thread
 * but not from a thread the request hands work off to. Code that
 * dispatches onto {@code @Async} executors or onto virtual-thread
 * pools must propagate the MDC snapshot explicitly (Spring's
 * {@code TaskDecorator} or {@code MDC.getCopyOfContextMap()} +
 * {@code MDC.setContextMap(...)} pattern).
 * </p>
 *
 * @author Malcolm Rozé
 * @see    LoggingContext
 * @see    MdcCorrelationIdFilter
 * @since  0.9.0
 */
public final class MdcLoggingContext implements LoggingContext {

    @Override
    public void bind(final String key, final @Nullable String value) {

        if (value == null) {

            MDC.remove(key);
        } else {

            MDC.put(key, value);
        }
    }

    @Override
    public void unbind(final String key) {

        MDC.remove(key);
    }

    @Override
    public @Nullable String get(final String key) {

        return MDC.get(key);
    }

    @Override
    public void clear() {

        MDC.clear();
    }
}
