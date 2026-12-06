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

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves the query surface an entity exposes, from a language-neutral source
 * model.
 *
 * <p>
 * The entity opts in with the query annotation, and each capability it turns on
 * — filtering, counting, aggregation, hypermedia, command-query separation —
 * contributes independently. Filtering additionally walks the entity's
 * properties, so an entity that asks for filtering but declares nothing filter-
 * able ends up with filtering off rather than an empty filter request.
 * </p>
 *
 * <p>
 * The identifier is excluded from the top-level surface: a lookup by identifier
 * is already served by the dedicated finder, and offering it as a filter invites
 * a slower query for the same answer.
 * </p>
 *
 * {@snippet :
 *
 * QueryConfig config = SourceQueryConfigResolver.resolve(entity, packageName, simpleName, extensions, resolver);
 * }
 *
 * @author Malcolm Rozé
 * @see    SourceQueryablePropertyWalker
 * @since  0.9.0
 */
public final class SourceQueryConfigResolver {

    /** The entity-level query annotation. */
    private static final String QUERYABLE_FQN = "dev.daymor.ultimanexus.jvm.annotation.Queryable";

    /** The annotation marking a property as aggregable. */
    private static final String AGGREGATABLE_FQN = "dev.daymor.ultimanexus.jvm.annotation.Aggregatable";

    /** The annotation marking a property as groupable. */
    private static final String GROUPABLE_FQN = "dev.daymor.ultimanexus.jvm.annotation.Groupable";

    /** The filtering opt-in attribute. */
    private static final String FILTERABLE_ATTR = "filterable";

    /** The counting opt-in attribute. */
    private static final String COUNT_ATTR = "count";

    /** The aggregation opt-in attribute. */
    private static final String AGGREGATE_ATTR = "aggregate";

    /** The hypermedia opt-in attribute. */
    private static final String HATEOAS_ATTR = "hateoas";

    /** The command-query-separation opt-in attribute. */
    private static final String CQRS_ATTR = "cqrs";

    /** The eagerly-expanded relationship attribute. */
    private static final String DEFAULT_EXPAND_ATTR = "defaultExpand";

    private SourceQueryConfigResolver() {

        // Not instantiable
    }

    /**
     * Resolves the query configuration with no extensions and no inverse graph.
     *
     * @param  type             the entity being resolved
     * @param  packageName      the package the generated companions land in
     * @param  entitySimpleName the entity's simple name
     * @return                  the resolved configuration, disabled when the
     *                          entity asks for nothing
     */
    public static QueryConfig resolve(final SourceType type, final String packageName, final String entitySimpleName) {

        return resolve(type, packageName, entitySimpleName, EntityGenerationExtensions.empty());
    }

    /**
     * Resolves the query configuration with extensions but no inverse graph.
     *
     * @param  type             the entity being resolved
     * @param  packageName      the package the generated companions land in
     * @param  entitySimpleName the entity's simple name
     * @param  extensions       the registered persistence extensions
     * @return                  the resolved configuration, disabled when the
     *                          entity asks for nothing
     */
    public static QueryConfig resolve(
        final SourceType type, final String packageName, final String entitySimpleName,
        final EntityGenerationExtensions extensions) {

        return resolve(type, packageName, entitySimpleName, extensions, SourceInverseRelationshipResolver.empty());
    }

    /**
     * Resolves the query configuration, including the filter paths other
     * entities in the round contribute by pointing at this one.
     *
     * @param  type             the entity being resolved
     * @param  packageName      the package the generated companions land in
     * @param  entitySimpleName the entity's simple name
     * @param  extensions       the registered persistence extensions
     * @param  inverseResolver  the round-scoped inverse-relationship graph
     * @return                  the resolved configuration, disabled when the
     *                          entity asks for nothing
     */
    public static QueryConfig resolve(
        final SourceType type, final String packageName, final String entitySimpleName,
        final EntityGenerationExtensions extensions, final SourceInverseRelationshipResolver inverseResolver) {

        final Optional<SourceAnnotation> queryable = type.annotation(QUERYABLE_FQN);

        if (queryable.isEmpty()) {

            return QueryConfig.disabled();
        }
        return resolveEnabled(type, packageName, entitySimpleName, extensions, inverseResolver, queryable.get());
    }

    private static QueryConfig resolveEnabled(
        final SourceType type, final String packageName, final String entitySimpleName,
        final EntityGenerationExtensions extensions, final SourceInverseRelationshipResolver inverseResolver,
        final SourceAnnotation queryable) {

        final boolean countEnabled = flag(queryable, COUNT_ATTR);
        final boolean aggregateEnabled = flag(queryable, AGGREGATE_ATTR);
        final boolean hateoasEnabled = flag(queryable, HATEOAS_ATTR);
        final boolean cqrsEnabled = flag(queryable, CQRS_ATTR);
        final List<QueryableProperty> properties
            = resolveProperties(type, extensions, inverseResolver, flag(queryable, FILTERABLE_ATTR), queryable);
        final boolean filterEnabled = !properties.isEmpty();

        if (!filterEnabled && !countEnabled && !aggregateEnabled && !hateoasEnabled && !cqrsEnabled) {

            return QueryConfig.disabled();
        }
        final List<SourceInverseRelationship> inverses = resolveInverses(type, filterEnabled, inverseResolver);

        return new QueryConfig(packageName, entitySimpleName, properties,
            queryable.stringArrayValue(DEFAULT_EXPAND_ATTR), inverses, filterEnabled, countEnabled, aggregateEnabled,
            annotated(type, AGGREGATABLE_FQN), annotated(type, GROUPABLE_FQN), hateoasEnabled, cqrsEnabled, false);
    }

    private static List<QueryableProperty> resolveProperties(
        final SourceType type, final EntityGenerationExtensions extensions,
        final SourceInverseRelationshipResolver inverseResolver, final boolean filterable,
        final SourceAnnotation queryable) {

        final List<QueryableProperty> properties = new ArrayList<>();

        if (filterable) {

            final Set<String> seenPaths = new LinkedHashSet<>();
            new SourceQueryablePropertyWalker(extensions).walk(type, type, properties, seenPaths, "", false);
            SourceInverseRelationshipPropertyFactory.register(type, inverseResolver, extensions, properties, seenPaths);
            SourceQueryableFieldsFilter.apply(properties, queryable);
            SourceSearchVectorPropertyFactory.registerIfEnabled(type, properties, seenPaths);
        }
        return properties;
    }

    private static List<SourceInverseRelationship> resolveInverses(
        final SourceType type, final boolean filterEnabled, final SourceInverseRelationshipResolver inverseResolver) {

        if (filterEnabled) {

            return inverseResolver.inversesOf(type);
        }
        return List.of();
    }

    private static boolean flag(final SourceAnnotation queryable, final String attribute) {

        return queryable.booleanValue(attribute).orElse(Boolean.FALSE);
    }

    private static Set<String> annotated(final SourceType type, final String annotationFqn) {

        final Set<String> result = new LinkedHashSet<>();

        for (final SourceProperty property: type.properties()) {

            if (property.hasAnnotation(annotationFqn)) {

                result.add(property.simpleName());
            }
        }
        return Collections.unmodifiableSet(result);
    }
}
