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
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Reads the {@code @Schema} annotation, field-level
 * {@code @Indexed}/{@code @Unique}/{@code @Check} annotations,
 * and type-level {@code @Check} annotations, then merges them
 * into a single {@link SchemaConfig}.
 *
 * <p>
 * Column names in {@code @Schema(indexes = ...)} and
 * {@code @Schema(uniqueConstraints = ...)} are validated against
 * record components — unknown column names emit a compile-time
 * error at compile time.
 * </p>
 *
 * {@snippet :
 *
 * SchemaConfig config = SchemaConfigResolver.resolve(typeElement, environment);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings({
    "PMD.GodClass", "PMD.TooManyMethods", "PMD.GuardLogStatement"
})
public final class SchemaConfigResolver {

    /** The annotation package prefix. */
    private static final String ANN_PKG = "dev.daymor.ultimanexus.jvm.annotation.";

    /** The FQN of the {@code @Schema} annotation. */
    private static final String SCHEMA_FQN = ANN_PKG + "Schema";

    /** The FQN of the {@code @Indexed} annotation. */
    private static final String INDEXED_FQN = ANN_PKG + "Indexed";

    /** The FQN of the {@code @Unique} annotation. */
    private static final String UNIQUE_FQN = ANN_PKG + "Unique";

    /** The FQN of the {@code @Check} annotation. */
    private static final String CHECK_FQN = ANN_PKG + "Check";

    /** The FQN of the {@code @Check.Checks} container. */
    private static final String CHECKS_FQN = CHECK_FQN + ".Checks";

    /** The {@code indexes} attribute name. */
    private static final String INDEXES_ATTR = "indexes";

    /** The {@code uniqueConstraints} attribute name. */
    private static final String UNIQUE_CONSTRAINTS_ATTR = "uniqueConstraints";

    /** The {@code checkConstraints} attribute name. */
    private static final String CHECK_CONSTRAINTS_ATTR = "checkConstraints";

    /** The {@code name} attribute name. */
    private static final String NAME_ATTR = "name";

    /** The {@code columns} attribute name. */
    private static final String COLUMNS_ATTR = "columns";

    /** The {@code unique} attribute name. */
    private static final String UNIQUE_ATTR = "unique";

    /** The {@code @Index} row-predicate attribute name. */
    private static final String WHERE_ATTR = "where";

    /** The {@code group} attribute name. */
    private static final String GROUP_ATTR = "group";

    /** The {@code value} attribute name. */
    private static final String VALUE_ATTR = "value";

    /** The {@code expression} attribute name. */
    private static final String EXPRESSION_ATTR = "expression";

    /** Minimum number of business-key fields that constitutes a compound natural id. */
    private static final int COMPOUND_BK_MIN = 2;

    private SchemaConfigResolver() {}

    /**
     * Resolves the schema configuration from a type element.
     *
     * @param  typeElement the annotated type element
     * @param  environment the processing environment, used to
     *                     emit validation errors
     * @return             the merged schema config, or
     *                     {@link SchemaConfig#EMPTY} if no
     *                     schema-related annotations are
     *                     present
     */
    public static SchemaConfig resolve(final SourceType typeElement, final SourceEnvironment environment) {

        return resolve(typeElement, environment, BusinessKeyConfig.EMPTY);
    }

    /**
     * Resolves the schema configuration from a type element,
     * additionally merging in an auto-derived unique constraint
     * for compound business keys.
     *
     * <p>
     * A compound business key (2+ fields marked
     * {@code @BusinessKey} or {@code @NaturalId}) auto-emits a
     * named table-level {@code uniqueConstraints} entry.
     * Single-field business keys are handled column-side via
     * {@code @Column(unique = true)} in
     * {@code ScalarFieldBuilder} and are not merged here.
     * </p>
     *
     * @param  typeElement       the annotated type element
     * @param  environment       the processing environment, used
     *                           to emit validation errors
     * @param  businessKeyConfig the resolved business-key config
     * @return                   the merged schema config
     */
    public static SchemaConfig resolve(
        final SourceType typeElement, final SourceEnvironment environment, final BusinessKeyConfig businessKeyConfig) {

        final Set<String> validFieldNames = collectFieldNames(typeElement);

        final List<SchemaConfig.IndexDefinition> indexes = new ArrayList<>();
        final List<SchemaConfig.UniqueConstraintDefinition> uniqueConstraints = new ArrayList<>();
        final List<SchemaConfig.CheckConstraintDefinition> tableChecks = new ArrayList<>();
        final Map<String, List<SchemaConfig.CheckConstraintDefinition>> columnChecks = new HashMap<>();

        readTypeLevelSchema(typeElement, indexes, uniqueConstraints, tableChecks, validFieldNames, environment);
        readTypeLevelChecks(typeElement, tableChecks);
        readFieldLevelAnnotations(typeElement, indexes, uniqueConstraints, columnChecks);

        if (businessKeyConfig.fieldNames().size() >= COMPOUND_BK_MIN) {

            uniqueConstraints.add(new SchemaConfig.UniqueConstraintDefinition(
                "uk_" + NamingConventions.toSnakeCase(typeElement.simpleName()) + "_naturalid",
                businessKeyConfig.fieldNames()));
        }

        final SchemaConfig.FullTextSearchConfig fullTextSearch
            = FullTextSearchResolver.resolve(typeElement, validFieldNames, environment);

        if (indexes.isEmpty()
            && uniqueConstraints.isEmpty()
            && tableChecks.isEmpty()
            && columnChecks.isEmpty()
            && fullTextSearch.isEmpty()) {

            return SchemaConfig.EMPTY;
        }
        return new SchemaConfig(indexes, uniqueConstraints, tableChecks, columnChecks, fullTextSearch);
    }

    private static Set<String> collectFieldNames(final SourceType typeElement) {

        final Set<String> names = new HashSet<>();

        for (final SourceProperty property: typeElement.properties()) {

            names.add(property.simpleName());
        }
        return names;
    }

    private static void readTypeLevelSchema(
        final SourceType typeElement, final List<SchemaConfig.IndexDefinition> indexes,
        final List<SchemaConfig.UniqueConstraintDefinition> uniqueConstraints,
        final List<SchemaConfig.CheckConstraintDefinition> tableChecks, final Set<String> validFieldNames,
        final SourceEnvironment environment) {

        final SourceAnnotation schema = typeElement.annotation(SCHEMA_FQN).orElse(null);

        if (schema == null) {

            return;
        }

        for (final SourceAnnotation indexMirror: readNestedAnnotationArray(schema, INDEXES_ATTR)) {

            final String name = readStringAttr(indexMirror, NAME_ATTR, "");
            final List<String> columns = readStringArrayAttr(indexMirror, COLUMNS_ATTR);
            final boolean unique = readBooleanAttr(indexMirror, UNIQUE_ATTR);
            final String where = readStringAttr(indexMirror, WHERE_ATTR, "");
            validateColumns(columns, validFieldNames, typeElement, "@Index", environment);
            indexes.add(new SchemaConfig.IndexDefinition(name, columns, unique, where));
        }

        for (final SourceAnnotation ucMirror: readNestedAnnotationArray(schema, UNIQUE_CONSTRAINTS_ATTR)) {

            final String name = readStringAttr(ucMirror, NAME_ATTR, "");
            final List<String> columns = readStringArrayAttr(ucMirror, COLUMNS_ATTR);
            validateColumns(columns, validFieldNames, typeElement, "@UniqueConstraint", environment);
            uniqueConstraints.add(new SchemaConfig.UniqueConstraintDefinition(name, columns));
        }

        for (final SourceAnnotation checkMirror: readNestedAnnotationArray(schema, CHECK_CONSTRAINTS_ATTR)) {

            addCheckIfValid(checkMirror, tableChecks);
        }
    }

    private static void readTypeLevelChecks(
        final SourceType typeElement, final List<SchemaConfig.CheckConstraintDefinition> tableChecks) {

        for (final SourceAnnotation mirror: typeElement.composedAnnotations()) {

            final String mirrorFqn = mirror.qualifiedName();

            if (CHECK_FQN.equals(mirrorFqn)) {

                addCheckIfValid(mirror, tableChecks);
            } else if (CHECKS_FQN.equals(mirrorFqn)) {

                for (final SourceAnnotation inner: readNestedAnnotationArray(mirror, VALUE_ATTR)) {

                    addCheckIfValid(inner, tableChecks);
                }
            }
        }
    }

    private static void readFieldLevelAnnotations(
        final SourceType typeElement, final List<SchemaConfig.IndexDefinition> indexes,
        final List<SchemaConfig.UniqueConstraintDefinition> uniqueConstraints,
        final Map<String, List<SchemaConfig.CheckConstraintDefinition>> columnChecks) {

        final FieldScanState state = new FieldScanState();

        for (final SourceProperty component: typeElement.properties()) {

            processFieldAnnotations(component, component.simpleName(), state, indexes, uniqueConstraints, columnChecks);
        }

        flushGroupedIndexes(indexes, state);
        flushGroupedUniques(uniqueConstraints, state);
    }

    private static void processFieldAnnotations(
        final SourceProperty component, final String fieldName, final FieldScanState state,
        final List<SchemaConfig.IndexDefinition> indexes,
        final List<SchemaConfig.UniqueConstraintDefinition> uniqueConstraints,
        final Map<String, List<SchemaConfig.CheckConstraintDefinition>> columnChecks) {

        for (final SourceAnnotation mirror: component.annotations()) {

            final String mirrorFqn = mirror.qualifiedName();

            if (INDEXED_FQN.equals(mirrorFqn)) {

                handleIndexed(mirror, fieldName, indexes, state);
            } else if (UNIQUE_FQN.equals(mirrorFqn)) {

                handleUnique(mirror, fieldName, uniqueConstraints, state);
            } else if (CHECK_FQN.equals(mirrorFqn)) {

                addColumnCheck(mirror, fieldName, columnChecks);
            } else if (CHECKS_FQN.equals(mirrorFqn)) {

                for (final SourceAnnotation inner: readNestedAnnotationArray(mirror, VALUE_ATTR)) {

                    addColumnCheck(inner, fieldName, columnChecks);
                }
            }
        }
    }

    private static void handleIndexed(
        final SourceAnnotation mirror, final String fieldName, final List<SchemaConfig.IndexDefinition> indexes,
        final FieldScanState state) {

        final String group = readStringAttr(mirror, GROUP_ATTR, "");
        final String name = readStringAttr(mirror, NAME_ATTR, "");
        final boolean unique = readBooleanAttr(mirror, UNIQUE_ATTR);

        if (group.isEmpty()) {

            indexes.add(new SchemaConfig.IndexDefinition(name, List.of(fieldName), unique, ""));
        } else {

            state.indexGroups.computeIfAbsent(group, k -> new ArrayList<>()).add(fieldName);

            if (!name.isEmpty()) {

                state.indexGroupNames.putIfAbsent(group, name);
            }

            if (unique) {

                state.indexGroupUnique.put(group, Boolean.TRUE);
            }
        }
    }

    private static void handleUnique(
        final SourceAnnotation mirror, final String fieldName,
        final List<SchemaConfig.UniqueConstraintDefinition> uniqueConstraints, final FieldScanState state) {

        final String group = readStringAttr(mirror, GROUP_ATTR, "");
        final String name = readStringAttr(mirror, NAME_ATTR, "");

        if (group.isEmpty()) {

            uniqueConstraints.add(new SchemaConfig.UniqueConstraintDefinition(name, List.of(fieldName)));
        } else {

            state.uniqueGroups.computeIfAbsent(group, k -> new ArrayList<>()).add(fieldName);

            if (!name.isEmpty()) {

                state.uniqueGroupNames.putIfAbsent(group, name);
            }
        }
    }

    private static
        void flushGroupedIndexes(final List<SchemaConfig.IndexDefinition> indexes, final FieldScanState state) {

        for (final Map.Entry<String, List<String>> entry: state.indexGroups.entrySet()) {

            final String group = entry.getKey();
            final String name = state.indexGroupNames.getOrDefault(group, group);
            final boolean unique = Boolean.TRUE.equals(state.indexGroupUnique.get(group));
            indexes.add(new SchemaConfig.IndexDefinition(name, entry.getValue(), unique, ""));
        }
    }

    private static void flushGroupedUniques(
        final List<SchemaConfig.UniqueConstraintDefinition> uniqueConstraints, final FieldScanState state) {

        for (final Map.Entry<String, List<String>> entry: state.uniqueGroups.entrySet()) {

            final String group = entry.getKey();
            final String name = state.uniqueGroupNames.getOrDefault(group, group);
            uniqueConstraints.add(new SchemaConfig.UniqueConstraintDefinition(name, entry.getValue()));
        }
    }

    private static
        void addCheckIfValid(final SourceAnnotation mirror, final List<SchemaConfig.CheckConstraintDefinition> target) {

        final SchemaConfig.CheckConstraintDefinition def = buildCheck(mirror);

        if (!def.expression().isEmpty()) {

            target.add(def);
        }
    }

    private static void addColumnCheck(
        final SourceAnnotation mirror, final String fieldName,
        final Map<String, List<SchemaConfig.CheckConstraintDefinition>> columnChecks) {

        final SchemaConfig.CheckConstraintDefinition def = buildCheck(mirror);

        if (!def.expression().isEmpty()) {

            columnChecks.computeIfAbsent(fieldName, k -> new ArrayList<>()).add(def);
        }
    }

    private static SchemaConfig.CheckConstraintDefinition buildCheck(final SourceAnnotation mirror) {

        final String explicit = readStringAttr(mirror, EXPRESSION_ATTR, "");
        final String alias = readStringAttr(mirror, VALUE_ATTR, "");
        final String expression;

        if (explicit.isEmpty()) {

            expression = alias;
        } else {

            expression = explicit;
        }
        final String name = readStringAttr(mirror, NAME_ATTR, "");
        return new SchemaConfig.CheckConstraintDefinition(name, expression);
    }

    private static void validateColumns(
        final List<String> columns, final Set<String> validFieldNames, final SourceType typeElement,
        final String annotationLabel, final SourceEnvironment environment) {

        if (validFieldNames.isEmpty()) {

            return;
        }

        for (final String column: columns) {

            if (!validFieldNames.contains(column)) {

                environment.error(annotationLabel
                    + " references unknown column '"
                    + column
                    + "'. Expected one of: "
                    + validFieldNames, typeElement);
            }
        }
    }

    private static
        List<SourceAnnotation> readNestedAnnotationArray(final SourceAnnotation parent, final String attributeName) {

        return parent.annotationArrayValue(attributeName);
    }

    @SuppressWarnings("unchecked")
    private static
        String readStringAttr(final SourceAnnotation mirror, final String attributeName, final String defaultValue) {

        return mirror.stringValue(attributeName).orElse(defaultValue);
    }

    private static boolean readBooleanAttr(final SourceAnnotation mirror, final String attributeName) {

        return mirror.booleanValue(attributeName).orElse(false);
    }

    private static List<String> readStringArrayAttr(final SourceAnnotation mirror, final String attributeName) {

        return mirror.stringArrayValue(attributeName);
    }

    /** Transient state used while scanning record components. */
    private static final class FieldScanState {

        /** Field names per group for indexes. */
        private final Map<String, List<String>> indexGroups = new LinkedHashMap<>();

        /** Explicit name per group for indexes. */
        private final Map<String, String> indexGroupNames = new HashMap<>();

        /** Unique flag per group for indexes. */
        private final Map<String, Boolean> indexGroupUnique = new HashMap<>();

        /** Field names per group for unique constraints. */
        private final Map<String, List<String>> uniqueGroups = new LinkedHashMap<>();

        /** Explicit name per group for unique constraints. */
        private final Map<String, String> uniqueGroupNames = new HashMap<>();
    }
}
