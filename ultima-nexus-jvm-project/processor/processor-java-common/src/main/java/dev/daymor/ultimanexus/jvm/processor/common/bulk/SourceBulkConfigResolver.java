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

package dev.daymor.ultimanexus.jvm.processor.common.bulk;

import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves {@link BulkConfig} from the {@code @Bulk} annotation on a
 * CRUD-enabled type, reading from a language-neutral source model.
 *
 * <p>
 * Returns {@link BulkConfig#disabled()} when the annotation is absent —
 * entities that do not carry {@code @Bulk} get no bulk surface generated. When
 * the annotation is present, the resolver reads the seven declared attributes,
 * computes the cascade-detection flag from the entity's own
 * {@code @Relationship} declarations, and cross-validates that any selected
 * {@code *_FILTERED} operation has {@code @Queryable(filterable = true)} on the
 * same record (the filtered-write controllers bind a typed-record filter that
 * the query-codegen pipeline must already have generated).
 * </p>
 *
 * <p>
 * The cascade-detection flag is set when at least one {@code @Relationship} on
 * the entity carries either a cascade type from the {@code REMOVE} or
 * {@code ALL} families (a {@code DELETE} via a single-statement criteria delete
 * would silently bypass cascade processing), or {@code orphanRemoval = true} on
 * a collection-valued relationship (same bypass risk for collection element
 * removal).
 * </p>
 *
 * <p>
 * The detection looks only at the source-level {@code @Relationship}
 * attributes — persistence-specific lifecycle hooks are a backend concern and
 * are not visible from this vendor-neutral resolver. A backend that needs
 * lifecycle-hook detection layers it on via the entity-generation extension
 * SPI.
 * </p>
 *
 * {@snippet :
 *
 * BulkConfig info = SourceBulkConfigResolver.resolve(sourceType, environment);
 *
 * if (info.cascadingRelationships()) {
 *
 *     // emit load-then-mutate fallback for filtered DELETE / UPDATE
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    BulkConfig
 * @since  0.9.0
 */
// PMD reads the compiler-diagnostic error(..) calls below as unguarded logger calls.
@SuppressWarnings("PMD.GuardLogStatement")
public final class SourceBulkConfigResolver {

    /** The {@code @Bulk} annotation FQN. */
    private static final String BULK_FQN = "dev.daymor.ultimanexus.jvm.annotation.Bulk";

    /**
     * The {@code @Queryable} annotation FQN — checked for {@code filterable = true} when {@code *_FILTERED} is
     * selected.
     */
    private static final String QUERYABLE_FQN = "dev.daymor.ultimanexus.jvm.annotation.Queryable";

    /** The {@code @Relationship} annotation FQN — scanned for cascade-detection. */
    private static final String RELATIONSHIP_FQN = "dev.daymor.ultimanexus.jvm.annotation.Relationship";

    /** The {@code @Bulk.operations} attribute name. */
    private static final String OPERATIONS_ATTR = "operations";

    /** The {@code @Bulk.defaultStrategy} attribute name. */
    private static final String DEFAULT_STRATEGY_ATTR = "defaultStrategy";

    /** The {@code @Bulk.maxItemsPerRequest} attribute name. */
    private static final String MAX_ITEMS_ATTR = "maxItemsPerRequest";

    /** The {@code @Bulk.maxAffectedRows} attribute name. */
    private static final String MAX_AFFECTED_ROWS_ATTR = "maxAffectedRows";

    /** The {@code @Bulk.filterRequiredPolicy} attribute name. */
    private static final String FILTER_REQUIRED_POLICY_ATTR = "filterRequiredPolicy";

    /** The {@code @Bulk.idempotencyRequired} attribute name. */
    private static final String IDEMPOTENCY_REQUIRED_ATTR = "idempotencyRequired";

    /** The {@code @Bulk.dryRunEnabled} attribute name. */
    private static final String DRY_RUN_ENABLED_ATTR = "dryRunEnabled";

    /** The {@code @Queryable.filterable} attribute name — required-true when {@code *_FILTERED} is selected. */
    private static final String FILTERABLE_ATTR = "filterable";

    /** The {@code @Relationship.cascade} attribute name — scanned for cascade-detection. */
    private static final String CASCADE_ATTR = "cascade";

    /** The {@code @Relationship.orphanRemoval} attribute name — scanned for cascade-detection. */
    private static final String ORPHAN_REMOVAL_ATTR = "orphanRemoval";

    /** The cascade enum names that imply cascading {@code DELETE} / {@code UPDATE} processing. */
    private static final Set<String> CASCADING_OPS = Set.of("REMOVE", "ALL");

    /** The default operation set the framework applies when {@code @Bulk} is bare. */
    private static final Set<BulkOperation> DEFAULT_OPERATIONS = EnumSet.of(BulkOperation.SAVE_ALL,
        BulkOperation.UPDATE_FILTERED, BulkOperation.PATCH_FILTERED, BulkOperation.DELETE_FILTERED);

    /** The {@code *_FILTERED} operations that require {@code @Queryable(filterable = true)}. */
    private static final Set<BulkOperation> FILTERED_OPERATIONS
        = EnumSet.of(BulkOperation.UPDATE_FILTERED, BulkOperation.PATCH_FILTERED, BulkOperation.DELETE_FILTERED);

    /** Collection container FQNs that signal a collection-valued relationship. */
    private static final Set<String> COLLECTION_CONTAINER_FQNS
        = Set.of("java.util.Collection", "java.util.Set", "java.util.List");

    private SourceBulkConfigResolver() {

        // Not instantiable
    }

    /**
     * Resolves the {@link BulkConfig} for the given type.
     *
     * <p>
     * Returns {@link BulkConfig#disabled()} when the type carries no
     * {@code @Bulk} annotation. Otherwise reads the seven declared attributes,
     * computes the cascade-detection flag from the entity's relationship
     * metadata, and reports a compile-time error when a {@code *_FILTERED}
     * operation is selected without {@code @Queryable(filterable = true)} on
     * the same record.
     * </p>
     *
     * @param  type        the source type carrying (or not) the {@code @Bulk}
     *                     annotation.
     * @param  environment the environment used to report validation errors.
     * @return             the resolved {@link BulkConfig} — never
     *                     {@code null}.
     */
    public static BulkConfig resolve(final SourceType type, final SourceEnvironment environment) {

        final Optional<SourceAnnotation> bulk = type.annotation(BULK_FQN);

        if (bulk.isEmpty()) {

            return BulkConfig.disabled();
        }
        final SourceAnnotation annotation = bulk.get();
        final Set<BulkOperation> operations = readOperations(annotation);

        if (operations.isEmpty()) {

            environment.error("@Bulk.operations must list at least one operation; remove the @Bulk annotation entirely"
                + " to disable bulk codegen or list the operations the entity should accept", type);
            return BulkConfig.disabled();
        }

        // DELETE_ALL is the unfiltered use of the one filtered-delete route (DELETE /{collection}): listing it
        // generates that route, and its own safety policy then governs a request that names no filter.
        if (operations.contains(BulkOperation.DELETE_ALL)) {

            operations.add(BulkOperation.DELETE_FILTERED);
        }
        validateFilteredOperations(type, environment, operations);

        final BulkSafetyPolicies safety = new BulkSafetyPolicies(readSafety(annotation, FILTER_REQUIRED_POLICY_ATTR),
            readSafety(annotation, IDEMPOTENCY_REQUIRED_ATTR));

        return new BulkConfig(operations, readStrategy(annotation), annotation.intValue(MAX_ITEMS_ATTR).orElse(-1),
            annotation.intValue(MAX_AFFECTED_ROWS_ATTR).orElse(-1), safety,
            annotation.booleanValue(DRY_RUN_ENABLED_ATTR).orElse(Boolean.TRUE), detectCascadingRelationships(type));
    }

    private static Set<BulkOperation> readOperations(final SourceAnnotation annotation) {

        if (!annotation.hasAttribute(OPERATIONS_ATTR)) {

            return EnumSet.copyOf(DEFAULT_OPERATIONS);
        }
        final Set<BulkOperation> operations = EnumSet.noneOf(BulkOperation.class);

        for (final String name: annotation.enumArrayValue(OPERATIONS_ATTR)) {

            constantOf(BulkOperation.values(), name).ifPresent(operations::add);
        }
        return operations;
    }

    private static BulkStrategy readStrategy(final SourceAnnotation annotation) {

        return annotation.enumValue(DEFAULT_STRATEGY_ATTR)
            .flatMap(name -> constantOf(BulkStrategy.values(), name))
            .orElse(BulkStrategy.PARTIAL);
    }

    private static BulkSafety readSafety(final SourceAnnotation annotation, final String attribute) {

        return annotation.enumValue(attribute)
            .flatMap(name -> constantOf(BulkSafety.values(), name))
            .orElse(BulkSafety.INHERIT);
    }

    private static <E extends Enum<E>> Optional<E> constantOf(final E[] constants, final String name) {

        for (final E constant: constants) {

            if (constant.name().equals(name)) {

                return Optional.of(constant);
            }
        }
        return Optional.empty();
    }

    private static void validateFilteredOperations(
        final SourceType type, final SourceEnvironment environment, final Set<BulkOperation> operations) {

        final Set<BulkOperation> selectedFiltered = EnumSet.copyOf(operations);
        selectedFiltered.retainAll(FILTERED_OPERATIONS);

        if (selectedFiltered.isEmpty()) {

            return;
        }
        final boolean filterable = type.annotation(QUERYABLE_FQN)
            .flatMap(queryable -> queryable.booleanValue(FILTERABLE_ATTR))
            .orElse(Boolean.FALSE);

        if (!filterable) {

            environment.error(
                "@Bulk.operations selects "
                    + selectedFiltered
                    + " but the entity does not declare @Queryable(filterable = true);"
                    + " add @Queryable(filterable = true) to the same record or remove the *_FILTERED operations",
                type);
        }
    }

    private static boolean detectCascadingRelationships(final SourceType type) {

        for (final SourceProperty property: type.properties()) {

            final Optional<SourceAnnotation> relationship = property.annotation(RELATIONSHIP_FQN);

            if (relationship.isPresent() && hasCascadingAttributes(property, relationship.get())) {

                return true;
            }
        }
        return false;
    }

    private static boolean hasCascadingAttributes(final SourceProperty property, final SourceAnnotation relationship) {

        for (final String cascadeName: relationship.enumArrayValue(CASCADE_ATTR)) {

            if (CASCADING_OPS.contains(cascadeName)) {

                return true;
            }
        }
        return relationship.booleanValue(ORPHAN_REMOVAL_ATTR).orElse(Boolean.FALSE)
            && COLLECTION_CONTAINER_FQNS.contains(property.type().qualifiedName());
    }
}
