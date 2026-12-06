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

package dev.daymor.ultimanexus.jvm.infrastructure.grpc;

import java.util.HashMap;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.logging.LoggingContext;

/**
 * A per-thread logging context, the shape the MDC-backed one has.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ThreadLoggingContext implements LoggingContext {

    /** The bound keys of each thread. */
    private final ThreadLocal<Map<String, String>> keys = ThreadLocal.withInitial(HashMap::new);

    @Override
    public void bind(final String key, final @Nullable String value) {

        if (value == null) {

            keys.get().remove(key);
        } else {

            keys.get().put(key, value);
        }
    }

    @Override
    public void unbind(final String key) {

        keys.get().remove(key);
    }

    @Override
    public @Nullable String get(final String key) {

        return keys.get().get(key);
    }

    @Override
    public void clear() {

        keys.remove();
    }
}
