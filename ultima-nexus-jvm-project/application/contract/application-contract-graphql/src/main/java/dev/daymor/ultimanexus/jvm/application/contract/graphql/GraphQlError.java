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

package dev.daymor.ultimanexus.jvm.application.contract.graphql;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * One failure a GraphQL resolver reports, classified and safe to send.
 *
 * <p>
 * The {@code type} is what a client branches on; the {@code message} is
 * what a developer reads. Extensions carry any additional machine-readable
 * detail — a field name, a conflicting version — without widening the
 * contract for every future need.
 * </p>
 *
 * <p>
 * Insertion order of the extensions is preserved so a rendered error is
 * byte-stable across runs, which keeps generated snapshots and client
 * tests from flapping.
 * </p>
 *
 * {@snippet :
 *
 * GraphQlError error
 *     = GraphQlError.of(GraphQlErrorType.CONFLICT, "Version 3 is stale").withExtension("currentVersion", 4);
 * }
 *
 * @param  type       how the failure is classified.
 * @param  message    the human-readable explanation.
 * @param  extensions additional machine-readable detail, iteration-stable.
 * @author            Malcolm Rozé
 * @see               GraphQlErrorType
 * @since             0.9.0
 */
public record GraphQlError(GraphQlErrorType type, String message, Map<String, Object> extensions) {

    /**
     * Canonical constructor copying the extensions into an
     * iteration-stable, unmodifiable map.
     *
     * <p>
     * A {@code LinkedHashMap} copy rather than {@code Map.copyOf}: the
     * JDK leaves the iteration order of {@code Map.copyOf} unspecified,
     * which would make a rendered error's extension order vary between
     * runs.
     * </p>
     *
     * @param type       the classification.
     * @param message    the explanation.
     * @param extensions the additional detail.
     */
    public GraphQlError {

        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(message, "message");
        Objects.requireNonNull(extensions, "extensions");
        extensions = Collections.unmodifiableMap(new LinkedHashMap<>(extensions));
    }

    /**
     * Creates an error carrying no extensions.
     *
     * @param  type    the classification.
     * @param  message the explanation.
     * @return         the error.
     */
    public static GraphQlError of(final GraphQlErrorType type, final String message) {

        return new GraphQlError(type, message, Map.of());
    }

    /**
     * Returns a copy of this error with one more extension entry.
     *
     * @param  key   the extension key.
     * @param  value the extension value.
     * @return       a new error carrying the added entry.
     */
    public GraphQlError withExtension(final String key, final Object value) {

        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(value, "value");

        final Map<String, Object> merged = new LinkedHashMap<>(extensions);
        merged.put(key, value);
        return new GraphQlError(type, message, merged);
    }
}
