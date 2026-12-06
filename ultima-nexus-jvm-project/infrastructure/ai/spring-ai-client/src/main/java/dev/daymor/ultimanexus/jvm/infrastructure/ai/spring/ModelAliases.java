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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.spring;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import org.jspecify.annotations.Nullable;

/**
 * Resolves the model name of a call to the provider model id it is sent to.
 *
 * <p>
 * A name configured as an alias maps to its provider id; any other non-blank
 * name is taken as a provider id as it stands; a blank name resolves to
 * {@code null}, which leaves the model the Spring AI starter is configured with.
 * </p>
 *
 * {@snippet :
 *
 * ModelAliases aliases = new ModelAliases(Map.of("summarizer", "gemini-3.5-flash-lite"));
 *
 * String id = aliases.resolve("summarizer");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ModelAliases {

    /** No aliases: every name is a provider id. */
    public static final ModelAliases NONE = new ModelAliases(Map.of());

    /** The alias to provider id mapping, in configuration order. */
    private final Map<String, String> aliases;

    /**
     * Creates the resolver.
     *
     * @param configured the alias to provider id mapping.
     */
    public ModelAliases(final Map<String, String> configured) {

        this.aliases = Collections.unmodifiableMap(new LinkedHashMap<>(configured));
    }

    /**
     * Resolves a call's model name.
     *
     * @param  name the name on the call, possibly {@code null} or blank.
     * @return      the provider model id, or {@code null} for the configured default.
     */
    public @Nullable String resolve(final @Nullable String name) {

        if (name == null || name.isBlank()) {

            return null;
        }

        return aliases.getOrDefault(name, name);
    }
}
