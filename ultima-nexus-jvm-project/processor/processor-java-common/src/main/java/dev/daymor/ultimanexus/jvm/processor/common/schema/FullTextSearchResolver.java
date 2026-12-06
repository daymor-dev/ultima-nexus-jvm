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

package dev.daymor.ultimanexus.jvm.processor.common.schema;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves the PostgreSQL full-text search configuration from
 * the type-level {@code @Schema(searchable = ...)} annotation and
 * the field-level {@code @Searchable} markers, merging them into
 * a single {@link SchemaConfig.FullTextSearchConfig}.
 *
 * <p>
 * Merge order: type-level {@code @Schema(searchable = ...)} is
 * taken first (in its declared order); field-level
 * {@code @Searchable} record components are appended in
 * declaration order, duplicates removed.
 * </p>
 *
 * <p>
 * The matching {@code GIN} index is created at runtime by
 * {@code FullTextSearchAdditionalMappingContributor} in
 * {@code spring-data-filter}; this resolver does not carry an
 * index-type knob.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings("PMD.GuardLogStatement")
public final class FullTextSearchResolver {

    /** The annotation package prefix. */
    private static final String ANN_PKG = "dev.daymor.ultimanexus.jvm.annotation.";

    /** The FQN of {@code @Schema}. */
    private static final String SCHEMA_FQN = ANN_PKG + "Schema";

    /** The FQN of {@code @Searchable}. */
    private static final String SEARCHABLE_FQN = ANN_PKG + "Searchable";

    /** The {@code searchable} attribute on {@code @Schema}. */
    private static final String SEARCHABLE_ATTR = "searchable";

    private FullTextSearchResolver() {

        // Not instantiable
    }

    /**
     * Resolves the full-text search configuration.
     *
     * @param  typeElement     the annotated declaration
     * @param  validFieldNames the set of record-component names,
     *                         used to validate type-level
     *                         {@code searchable} entries
     * @param  environment     the host compiler services, used
     *                         to emit validation errors
     * @return                 the resolved config, or
     *                         {@link SchemaConfig.FullTextSearchConfig#EMPTY}
     *                         when disabled
     */
    public static SchemaConfig.FullTextSearchConfig resolve(
        final SourceType typeElement, final Set<String> validFieldNames, final SourceEnvironment environment) {

        final SourceAnnotation schema = typeElement.annotation(SCHEMA_FQN).orElse(null);
        final List<String> typeLevelFields;

        if (schema == null) {

            typeLevelFields = List.of();
        } else {

            typeLevelFields = readStringArrayAttr(schema, SEARCHABLE_ATTR);
            validateColumns(typeLevelFields, validFieldNames, typeElement, environment);
        }

        final List<String> fieldLevelFields = readFieldLevelSearchable(typeElement);

        if (typeLevelFields.isEmpty() && fieldLevelFields.isEmpty()) {

            return SchemaConfig.FullTextSearchConfig.EMPTY;
        }
        return new SchemaConfig.FullTextSearchConfig(mergeFields(typeLevelFields, fieldLevelFields));
    }

    private static List<String> readFieldLevelSearchable(final SourceType typeElement) {

        final List<String> fields = new ArrayList<>();

        for (final SourceProperty component: typeElement.properties()) {

            if (component.annotation(SEARCHABLE_FQN).isPresent()) {

                fields.add(component.simpleName());
            }
        }
        return fields;
    }

    private static List<String> mergeFields(final List<String> typeLevel, final List<String> fieldLevel) {

        final List<String> merged = new ArrayList<>(typeLevel);

        for (final String fieldName: fieldLevel) {

            if (!merged.contains(fieldName)) {

                merged.add(fieldName);
            }
        }
        return merged;
    }

    private static void validateColumns(
        final List<String> columns, final Set<String> validFieldNames, final SourceType typeElement,
        final SourceEnvironment environment) {

        if (validFieldNames.isEmpty()) {

            return;
        }

        for (final String column: columns) {

            if (!validFieldNames.contains(column)) {

                environment.error("@Schema(searchable) references unknown column '"
                    + column
                    + "'. Expected one of: "
                    + validFieldNames, typeElement);
            }
        }
    }

    private static List<String> readStringArrayAttr(final SourceAnnotation mirror, final String attributeName) {

        return mirror.stringArrayValue(attributeName);
    }
}
