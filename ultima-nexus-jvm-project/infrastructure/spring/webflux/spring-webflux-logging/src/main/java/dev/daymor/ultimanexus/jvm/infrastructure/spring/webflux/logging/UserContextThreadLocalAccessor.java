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
 * Carries the authenticated principal's name across the thread hops a
 * reactive request makes, mirroring it into the MDC on each one.
 *
 * <p>
 * A reactive request is not confined to a thread, so binding the principal
 * into the MDC once — as the servlet filter does — would leave every log
 * record emitted after the first scheduler hop without it. Registering this
 * accessor lets Reactor restore the value around each hop instead, so the
 * whole request logs under the same identity.
 * </p>
 *
 * {@snippet :
 *
 * ContextRegistry.getInstance().registerThreadLocalAccessor(new UserContextThreadLocalAccessor());
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveUserContextFilter
 * @see    CorrelationIdThreadLocalAccessor
 * @since  0.9.0
 */
public final class UserContextThreadLocalAccessor implements ThreadLocalAccessor<String> {

    /**
     * The Reactor-context key the principal name is stored under. It is the
     * same name as the MDC key, so a context dump and a log line agree.
     */
    public static final String CONTEXT_KEY = CorrelationKeys.USER;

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
