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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves the searchable text field an entity exposes to PostgreSQL
 * full-text search, so the {@code FTFullTextSearchTest} mixin can seed
 * matching / non-matching rows on it and assert the relevance ranking
 * against it.
 *
 * <p>
 * The field is taken from {@code @Schema(searchable = {...})} (its
 * first listed name) or, failing that, the first record component or
 * field carrying {@code @Searchable}. Both declaration styles feed the
 * same {@code search_vector}; the mixin needs only one concrete,
 * writable text field to anchor the dataset on. When neither is present
 * the plan is {@code null} and the suite is skipped.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class FullTextSearchPlanResolver {

    /** The {@code @Schema} annotation FQN (carries {@code searchable = {...}}). */
    private static final String SCHEMA_FQN = "dev.daymor.ultimanexus.jvm.annotation.Schema";

    /** The {@code @Searchable} annotation FQN (field-level marker). */
    private static final String SEARCHABLE_FQN = "dev.daymor.ultimanexus.jvm.annotation.Searchable";

    /** The {@code @Schema#searchable} attribute name. */
    private static final String SEARCHABLE_ATTR = "searchable";

    private FullTextSearchPlanResolver() {

        // Not instantiable
    }

    /**
     * Resolves the full-text-search plan, or {@code null} when the
     * entity exposes no searchable text field.
     *
     * @param  element the entity source element
     * @return         the plan, or {@code null}
     */
    public static @Nullable FullTextSearchPlan resolve(final SourceType element) {

        final String schemaField = firstSchemaSearchableField(element);

        if (schemaField != null) {

            return new FullTextSearchPlan(schemaField);
        }
        final String fieldLevel = firstFieldLevelSearchableField(element);

        if (fieldLevel != null) {

            return new FullTextSearchPlan(fieldLevel);
        }
        return null;
    }

    private static @Nullable String firstSchemaSearchableField(final SourceType element) {

        return element.annotation(SCHEMA_FQN)
            .map(schema -> schema.stringArrayValue(SEARCHABLE_ATTR))
            .filter(names -> !names.isEmpty())
            .map(names -> names.get(0))
            .orElse(null);
    }

    private static @Nullable String firstFieldLevelSearchableField(final SourceType element) {

        for (final SourceProperty property: element.properties()) {

            if (property.hasAnnotation(SEARCHABLE_FQN)) {

                return property.simpleName();
            }
        }
        return null;
    }
}
