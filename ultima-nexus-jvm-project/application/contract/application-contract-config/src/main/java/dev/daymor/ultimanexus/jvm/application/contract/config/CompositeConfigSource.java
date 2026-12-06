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

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * {@link ConfigSourcePort} answering from the first of several sources that
 * has the key.
 *
 * <p>
 * Externalized configuration is layered in practice: a central source
 * supplies the defaults for a fleet, and a local override adjusts one
 * deployment or one run. This source expresses that layering explicitly —
 * the delegates are consulted in order and the first hit wins, so the
 * highest-precedence source is listed first.
 * </p>
 *
 * <p>
 * Precedence is positional rather than an ordering attribute on each source,
 * because the same source belongs at different precedences in different
 * applications: a properties file is a fallback behind a Config Server in
 * one deployment and the authoritative source in another.
 * </p>
 *
 * {@snippet :
 *
 * // Environment wins over the mounted ConfigMap, which wins over the packaged defaults
 * ConfigSourcePort config = new CompositeConfigSource(List.of(new EnvironmentConfigSource(),
 *     PropertiesConfigSource.ofFile(Path.of("/etc/config/application.properties")),
 *     PropertiesConfigSource.ofStream(defaults)));
 * }
 *
 * @author Malcolm Rozé
 * @see    ConfigSourcePort
 * @since  0.9.0
 */
public final class CompositeConfigSource implements ConfigSourcePort {

    /** The delegates, highest precedence first. */
    private final List<ConfigSourcePort> sources;

    /**
     * Creates a source over the delegates, highest precedence first.
     *
     * @param delegates the sources to consult in order, never {@code null}.
     */
    public CompositeConfigSource(final List<ConfigSourcePort> delegates) {

        Objects.requireNonNull(delegates, "delegates");
        this.sources = List.copyOf(delegates);
    }

    @Override
    public Optional<String> get(final String key) {

        Objects.requireNonNull(key, "key");

        for (final ConfigSourcePort source: sources) {

            final Optional<String> value = source.get(key);

            if (value.isPresent()) {

                return value;
            }
        }
        return Optional.empty();
    }
}
