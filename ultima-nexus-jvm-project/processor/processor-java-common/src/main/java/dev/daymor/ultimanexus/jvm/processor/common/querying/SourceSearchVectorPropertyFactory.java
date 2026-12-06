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

package dev.daymor.ultimanexus.jvm.processor.common.querying;

import java.util.List;
import java.util.Set;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Registers the synthetic full-text search property, from a language-neutral
 * source model.
 *
 * <p>
 * Full-text search is requested either centrally, by listing fields in
 * {@code @Schema(searchable = {...})}, or per field with {@code @Searchable}.
 * Either spelling contributes the same single synthetic path, so a filter can
 * match the whole document without the entity naming a physical column.
 * </p>
 *
 * {@snippet :
 *
 * SourceSearchVectorPropertyFactory.registerIfEnabled(entity, sink, seenPaths);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class SourceSearchVectorPropertyFactory {

    /** The synthetic path a full-text filter matches on. */
    static final String SEARCH_VECTOR_PATH = "searchVector";

    /** The {@code @Schema} annotation FQN, carrying the central searchable list. */
    private static final String SCHEMA_FQN = "dev.daymor.ultimanexus.jvm.annotation.Schema";

    /** The {@code @Searchable} field-level marker FQN. */
    private static final String SEARCHABLE_FQN = "dev.daymor.ultimanexus.jvm.annotation.Searchable";

    /** The {@code @Schema#searchable} attribute name. */
    private static final String SEARCHABLE_ATTR = "searchable";

    /** The Java type of the synthetic search property. */
    private static final ClassName SEARCH_VECTOR_TYPE = ClassName.get(String.class);

    private SourceSearchVectorPropertyFactory() {

        // Not instantiable
    }

    /**
     * Registers the synthetic search property when the entity asks for
     * full-text search.
     *
     * @param type      the entity being resolved
     * @param sink      the property list being populated
     * @param seenPaths the de-duplication set shared with the query config
     */
    static
        void registerIfEnabled(final SourceType type, final List<QueryableProperty> sink, final Set<String> seenPaths) {

        if (hasFullTextSearch(type) && seenPaths.add(SEARCH_VECTOR_PATH)) {

            sink.add(new QueryableProperty(SEARCH_VECTOR_PATH, SEARCH_VECTOR_TYPE, true,
                PropertyOperatorCategoriser.SEARCHABLE_OPS, QueryableProperty.ShapeKind.SCALAR));
        }
    }

    private static boolean hasFullTextSearch(final SourceType type) {

        final boolean schemaSearchable = type.annotation(SCHEMA_FQN)
            .map(schema -> !schema.stringArrayValue(SEARCHABLE_ATTR).isEmpty())
            .orElse(Boolean.FALSE);

        return schemaSearchable || hasFieldLevelSearchable(type);
    }

    private static boolean hasFieldLevelSearchable(final SourceType type) {

        for (final SourceProperty property: type.properties()) {

            if (property.hasAnnotation(SEARCHABLE_FQN)) {

                return true;
            }
        }
        return false;
    }
}
