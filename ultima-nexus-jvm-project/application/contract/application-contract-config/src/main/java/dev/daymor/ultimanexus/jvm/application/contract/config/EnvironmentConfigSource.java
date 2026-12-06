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

package dev.daymor.ultimanexus.jvm.application.contract.config;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

/**
 * {@link ConfigSourcePort} reading from environment variables and system
 * properties.
 *
 * <p>
 * The source every JVM application has without adding anything, and the one
 * a container platform populates — Kubernetes injects ConfigMap and Secret
 * entries as environment variables, so an application on any JVM stack reads
 * centralized configuration through this source with no framework involved.
 * </p>
 *
 * <p>
 * A dotted key is also matched against its shouting-snake-case form
 * ({@code ultima-nexus.http.timeout} → {@code ULTIMA_NEXUS_HTTP_TIMEOUT}),
 * because environment variables cannot contain dots or dashes on most
 * platforms. Without that translation every caller would have to know which
 * spelling its deployment used, which is exactly the coupling this port
 * exists to remove.
 * </p>
 *
 * <p>
 * System properties win over environment variables: a {@code -D} flag is the
 * more specific, more deliberate override of the two, and is how a single
 * run is adjusted without changing the environment it runs in.
 * </p>
 *
 * {@snippet :
 *
 * ConfigSourcePort config = new EnvironmentConfigSource();
 *
 * // Reads ULTIMA_NEXUS_HTTP_SERVICES_BILLING_BASE_URL when the dotted key is unset
 * String url = config.getOrDefault("ultima-nexus.http.services.billing.base-url", "http://localhost:8080");
 * }
 *
 * @author Malcolm Rozé
 * @see    ConfigSourcePort
 * @since  0.9.0
 */
public final class EnvironmentConfigSource implements ConfigSourcePort {

    /** The characters a dotted key uses that an environment variable cannot. */
    private static final String SEPARATORS = "[.-]";

    /** The separator an environment variable uses instead. */
    private static final String ENVIRONMENT_SEPARATOR = "_";

    /** The environment variables this source reads. */
    private final Map<String, String> environment;

    /**
     * Creates a source over the process environment and system properties.
     */
    public EnvironmentConfigSource() {

        this(System.getenv());
    }

    /**
     * Creates a source over the given environment, for tests and for an
     * application that supplies its own variable map.
     *
     * @param variables the environment variables, never {@code null}.
     */
    public EnvironmentConfigSource(final Map<String, String> variables) {

        Objects.requireNonNull(variables, "variables");
        this.environment = Collections.unmodifiableMap(new LinkedHashMap<>(variables));
    }

    @Override
    public Optional<String> get(final String key) {

        Objects.requireNonNull(key, "key");
        final @Nullable String fromSystemProperty = System.getProperty(key);

        if (fromSystemProperty != null) {

            return Optional.of(fromSystemProperty);
        }
        final @Nullable String exact = environment.get(key);

        if (exact != null) {

            return Optional.of(exact);
        }
        return Optional.ofNullable(environment.get(toEnvironmentName(key)));
    }

    private static String toEnvironmentName(final String key) {

        return key.replaceAll(SEPARATORS, ENVIRONMENT_SEPARATOR).toUpperCase(Locale.ROOT);
    }
}
