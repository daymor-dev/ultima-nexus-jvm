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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.querying.BackendFilterShapes;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Says which explicitly requested filter criteria the entity's resolved
 * backend cannot render, rather than dropping them in silence.
 *
 * <p>
 * The filter surface is resolved backend-neutrally, so it offers every criterion
 * the model permits. The relational stores render a criterion as a predicate on
 * the table being read and resolve a path that reaches through a relationship by
 * looking the related rows up first, so what has nothing to render into is a
 * collection's cardinality, a basic collection, and a path into an embeddable.
 * Those are omitted from the generated request.
 * </p>
 *
 * <p>
 * Only a criterion the author asked for by name is reported: a property carrying
 * {@code @Filter}, or one listed in {@code @Queryable(fields = @FilterableFields(include = ...))}.
 * {@code @Queryable(filterable = true)} on its own means "every criterion this
 * backend can serve", so narrowing it is the documented behaviour, not a surprise —
 * reporting it made every compilation of every reactive entity with a collection
 * repeat the same note, which nobody could act on short of listing exclusions.
 * </p>
 *
 * <p>
 * Reported as a note rather than a warning, because a consumer compiling with
 * {@code -Werror} would otherwise fail on a declaration that is legal and merely
 * unsatisfiable on this backend.
 * </p>
 *
 * {@snippet :
 *
 * BackendFilterPrecondition.check(metadata, queryConfig, type, environment);
 * }
 *
 * @author Malcolm Rozé
 * @see    BackendFilterShapes
 * @since  0.9.0
 */
final class BackendFilterPrecondition {

    /** The per-property filter annotation. */
    private static final String FILTER_FQN = "dev.daymor.ultimanexus.jvm.annotation.Filter";

    /** The entity-level query annotation. */
    private static final String QUERYABLE_FQN = "dev.daymor.ultimanexus.jvm.annotation.Queryable";

    /** The {@code @Queryable} attribute carrying the field whitelist. */
    private static final String FIELDS_ATTR = "fields";

    /** The {@code @FilterableFields} whitelist attribute. */
    private static final String INCLUDE_ATTR = "include";

    private BackendFilterPrecondition() {

        // Not instantiable
    }

    /**
     * Reports the criteria this backend cannot serve.
     *
     * @param  metadata    the resolved entity metadata.
     * @param  queryConfig the resolved query configuration.
     * @param  origin      the source entity declaration, read for the explicitly requested
     *                     criteria and used as the diagnostic location.
     * @param  environment the environment diagnostics are reported through.
     * @return             always {@code true}; nothing here blocks generation.
     */
    static boolean check(
        final EntityMetadata metadata, final QueryConfig queryConfig, final SourceType origin,
        final SourceEnvironment environment) {

        if (!BackendFilterShapes.rowLocal(metadata.adapterPlan()) || !queryConfig.filterEnabled()) {

            return true;
        }
        final Set<String> requested = explicitlyRequested(origin);
        final List<String> unservable = BackendFilterShapes.unservablePaths(queryConfig, metadata)
            .stream()
            .filter(path -> requested.contains(topLevelOf(path)))
            .toList();

        if (!unservable.isEmpty()) {

            environment.note(message(storeOf(metadata), unservable), origin);
        }
        return true;
    }

    private static Set<String> explicitlyRequested(final SourceType origin) {

        final Set<String> requested = new LinkedHashSet<>();

        for (final SourceProperty property: origin.properties()) {

            if (property.hasAnnotation(FILTER_FQN)) {

                requested.add(property.simpleName());
            }
        }
        origin.annotation(QUERYABLE_FQN)
            .flatMap(queryable -> queryable.annotationValue(FIELDS_ATTR))
            .ifPresent(fields -> requested.addAll(fields.stringArrayValue(INCLUDE_ATTR)));
        return requested;
    }

    private static String topLevelOf(final String path) {

        final int dot = path.indexOf('.');

        if (dot < 0) {

            return path;
        }
        return path.substring(0, dot);
    }

    private static String storeOf(final EntityMetadata metadata) {

        if (metadata.adapterPlan().hasR2dbcOutput()) {

            return "The reactive relational store (@PersistR2dbc)";
        }

        if (metadata.adapterPlan().hasJooqOutput()) {

            return "The jOOQ store (@PersistJooq)";
        }
        return "The Spring Data JDBC store (@PersistJdbc)";
    }

    private static String message(final String store, final List<String> unservable) {

        return store
            + " filters on the columns of the table it reads and on the rows its relationships reach, so it cannot"
            + " express a filter on a collection's size, on a basic collection or inside an embeddable. These requested"
            + " criteria are therefore not generated: "
            + String.join(", ", unservable)
            + ". Persist the entity through @PersistJpa, whose criteria resolve all of them.";
    }
}
