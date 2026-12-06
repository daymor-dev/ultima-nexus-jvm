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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.logging;

import io.micrometer.context.ThreadLocalAccessor;
import org.jspecify.annotations.Nullable;
import org.slf4j.MDC;

import dev.daymor.ultimanexus.jvm.application.contract.logging.CorrelationKeys;

/**
 * Bridges the request id between the Reactor context, which follows a
 * reactive request across threads, and SLF4J's {@link MDC}, which does not.
 *
 * <p>
 * A servlet request runs on one thread, so binding the request id to a
 * thread-local is enough for every log record it emits to carry it. A
 * reactive request has no such thread: it is a chain of operators that Netty
 * may run on different event-loop threads, and any one of them may be handed
 * off to a scheduler. A thread-local set at the start of the request is simply
 * not there by the time a later operator logs.
 * </p>
 *
 * <p>
 * The value therefore lives in the Reactor context — the one thing that does
 * travel with the request — and this accessor is what lets it appear as a
 * thread-local anyway. Reactor's context-propagation hook consults every
 * registered accessor around each operator: it reads the value out of the
 * context, {@link #setValue(String) writes} it into the MDC for the duration
 * of that operator, and {@link #restore(Object) puts back} whatever was there
 * before. Ordinary {@code log.info(...)} calls, the framework's observation
 * handler, and Spring's own logging all then see the request id without any of
 * them knowing the request is reactive.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ReactiveCorrelationIdFilter
 * @see    CorrelationKeys#REQUEST_ID
 * @since  0.9.0
 */
public final class CorrelationIdThreadLocalAccessor implements ThreadLocalAccessor<String> {

    /**
     * The Reactor-context key the request id is stored under. It is the same
     * name as the MDC key, so a context dump and a log line agree.
     */
    public static final String CONTEXT_KEY = CorrelationKeys.REQUEST_ID;

    @Override
    public Object key() {

        return CONTEXT_KEY;
    }

    @Override
    public @Nullable String getValue() {

        return MDC.get(CONTEXT_KEY);
    }

    @Override
    public void setValue(final String value) {

        MDC.put(CONTEXT_KEY, value);
    }

    @Override
    public void setValue() {

        MDC.remove(CONTEXT_KEY);
    }
}
