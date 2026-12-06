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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy;

import java.util.HashMap;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.logging.LoggingContext;

/**
 * A logging context recording its bindings in memory, so a test can read what a filter bound.
 *
 * @author Malcolm Rozé
 */
final class RecordingLoggingContext implements LoggingContext {

    /** Captured key/value bindings. */
    private final Map<String, String> bindings = new HashMap<>();

    @Override
    public void bind(final String key, final @Nullable String value) {

        if (value == null) {

            bindings.remove(key);
        } else {

            bindings.put(key, value);
        }
    }

    @Override
    public void unbind(final String key) {

        bindings.remove(key);
    }

    @Override
    public @Nullable String get(final String key) {

        return bindings.get(key);
    }

    @Override
    public void clear() {

        bindings.clear();
    }
}
