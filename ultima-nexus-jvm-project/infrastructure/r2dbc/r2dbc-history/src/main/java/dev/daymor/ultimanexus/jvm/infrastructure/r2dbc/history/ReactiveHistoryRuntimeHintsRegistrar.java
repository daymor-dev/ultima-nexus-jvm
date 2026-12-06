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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.history;

import org.jspecify.annotations.Nullable;
import org.springframework.aot.hint.RuntimeHints;
import org.springframework.aot.hint.RuntimeHintsRegistrar;

/**
 * Registers the trail-table schema script so it survives into a native image.
 *
 * <p>
 * {@link ReactiveHistorySchemaInitializer} loads the script through a
 * {@code classpath:} location built from a string constant. A native image
 * includes only the resources it is told about — a path assembled at runtime is
 * invisible to the closed-world analysis — so without this hint the script is
 * absent from the image and the application fails at start-up with
 * {@code No schema scripts found at location ...}, having worked on the JVM.
 * </p>
 *
 * <p>
 * Registered through {@code META-INF/spring/aot.factories}, so Spring Boot's
 * AOT processing invokes it while the image is being built.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ReactiveHistorySchemaInitializer
 * @since  0.9.0
 */
public final class ReactiveHistoryRuntimeHintsRegistrar implements RuntimeHintsRegistrar {

    /**
     * The script's path inside the jar.
     *
     * <p>
     * Spelled without the {@code classpath:} prefix the initializer uses: a
     * resource hint names a path within the image, not a Spring resource
     * location.
     * </p>
     */
    private static final String SCHEMA_RESOURCE
        = "dev/daymor/ultimanexus/jvm/infrastructure/r2dbc/history/entity-history-schema.sql";

    @Override
    public void registerHints(final RuntimeHints hints, final @Nullable ClassLoader classLoader) {

        hints.resources().registerPattern(SCHEMA_RESOURCE);
    }
}
