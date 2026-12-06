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

package dev.daymor.ultimanexus.jvm.configuration.spring.tenancy;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.logging.LoggingContext;

/**
 * A logging context that records nothing, for boot-context tests of the tenancy runtime, which binds the tenant to
 * the logging context.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class NoOpLoggingContext implements LoggingContext {

    @Override
    public void bind(final String key, final @Nullable String value) {

        // no-op test stub
    }

    @Override
    public void unbind(final String key) {

        // no-op test stub
    }

    @Override
    public @Nullable String get(final String key) {

        return null;
    }

    @Override
    public void clear() {

        // no-op test stub
    }
}
