/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.semanticsearch;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Indexes the {@link SemanticCollection} beans by route segment and refuses a bad or duplicated name at startup, so a
 * collection can never be reached under a path the application did not mean.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class SemanticCollections {

    /** What a route segment may be. */
    private static final Pattern SEGMENT = Pattern.compile("[a-z0-9][a-z0-9-]{0,62}");

    private SemanticCollections() {

        // Not instantiable
    }

    /**
     * Indexes collections by name.
     *
     * @param  collections the collections.
     * @return             the collections by route segment.
     */
    static Map<String, SemanticCollection<?>> byName(final Stream<SemanticCollection<?>> collections) {

        final Map<String, SemanticCollection<?>> byName = new LinkedHashMap<>();

        collections.forEach(collection -> {

            if (!SEGMENT.matcher(collection.name()).matches()) {

                throw new IllegalStateException("A SemanticCollection name must be lower-case letters, digits and "
                    + "hyphens: '"
                    + collection.name()
                    + "'");
            }

            if (byName.putIfAbsent(collection.name(), collection) != null) {

                throw new IllegalStateException("Two SemanticCollection beans are named '" + collection.name() + "'");
            }
        });
        return byName;
    }
}
