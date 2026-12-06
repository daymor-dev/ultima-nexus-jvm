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
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;

/**
 * Vendor-neutral query-codegen configuration resolved from
 * {@code @Queryable} and {@code @Filter} annotations on a source
 * entity.
 *
 * <p>
 * Captures everything the typed-record generator and downstream
 * backend-specific specifications generators need: the entity's
 * package, its simple name, the ordered list of queryable
 * properties (each carrying its dotted path, Java type, nullability
 * flag, structural shape and resolved operator allowlist), the
 * per-entity baseline list of relationship paths to eagerly
 * fetch on every paginated read, and per-feature toggles
 * ({@code filterable}, {@code countEnabled}) resolved from the
 * source annotation.
 * </p>
 *
 * {@snippet :
 *
 * List<QueryableProperty> properties
 *     = List.of(new QueryableProperty("name", ClassName.get(String.class), false, Set.of("EQ", "LIKE", "STARTS_WITH")),
 *         new QueryableProperty("status", ClassName.get("com.example", "Status"), false, Set.of("EQ", "IN")));
 *
 * QueryConfig config = QueryConfig.of("com.example", "Company", properties);
 *
 * if (config.enabled()) {
 *
 *     // emit generators
 * }
 * }
 *
 * @param  packageName      the entity's package (where generated
 *                          companions land).
 * @param  entitySimpleName the simple name of the source entity
 *                          type (e.g. {@code "Company"}).
 * @param  properties       the ordered list of queryable
 *                          properties; defensively copied;
 *                          empty when filtering is disabled.
 * @param  defaultExpand    the per-entity baseline list of
 *                          relationship paths to eagerly fetch on
 *                          every paginated read; defensively
 *                          copied; empty when no baseline is
 *                          configured.
 * @param  inverses         the inverse relationships pointing AT
 *                          this entity, used by codegen to emit
 *                          a per-entity
 *                          {@code {Entity}InverseRegistry} so the
 *                          runtime compiles inverse-side filter
 *                          paths to {@code EXISTS} subqueries;
 *                          defensively copied; empty when no
 *                          inverses are registered.
 * @param  filterEnabled    {@code true} when the entity opts into
 *                          {@code @Queryable(filterable = true)}
 *                          — drives typed filter-record + spec
 *                          codegen and the
 *                          {@code findAllFiltered} stack.
 * @param  countEnabled     {@code true} when the entity opts into
 *                          {@code @Queryable(count = true)} —
 *                          drives the {@code GET /count} stack.
 *                          Independent of {@code filterEnabled}:
 *                          when enabled alone, only the unfiltered
 *                          count surface is generated; when enabled
 *                          with {@code filterEnabled}, the count
 *                          endpoint accepts the same typed filter
 *                          parameters as the find endpoint.
 * @param  aggregateEnabled {@code true} when the entity opts into
 *                          {@code @Queryable(aggregate = true)} —
 *                          drives the {@code GET /aggregate} stack.
 * @param  aggregable       the closed allowlist of scalar fields
 *                          eligible to appear in
 *                          {@code ?aggregate=...} expressions.
 *                          Field-less {@code count()} is always
 *                          available and does not require an entry.
 * @param  groupable        the closed allowlist of scalar fields
 *                          eligible to appear in {@code ?groupBy=}.
 * @param  hateoasEnabled   {@code true} when the entity opts into
 *                          {@code @Queryable(hateoas = true)} —
 *                          drives per-entity link-builder codegen
 *                          and HATEOAS-aware controller emission.
 * @param  cqrsEnabled      {@code true} when the entity opts into
 *                          {@code @Queryable(cqrs = true)} — splits
 *                          the generated persistence stack into a
 *                          read model
 *                          ({@code {Entity}ReadRepository} /
 *                          {@code {Entity}ReadOutputPort}) and a
 *                          write model
 *                          ({@code {Entity}WriteRepository} /
 *                          {@code {Entity}WriteOutputPort}) over the
 *                          same database. Independent of
 *                          {@link #enabled()}: a bare
 *                          {@code @Queryable(cqrs = true)} splits the
 *                          stack without turning on the filter /
 *                          count / aggregate query surfaces.
 * @param  ownedReads       {@code true} for the configuration an owned
 *                          entity's page read implies when it declares no
 *                          query surface: the filter chain that carries the
 *                          owner narrowing, with no filterable property, no
 *                          count and no aggregate. Never set by
 *                          {@code @Queryable}; see
 *                          {@link #effectiveFor(String, String, CrudOperationSet, boolean)}.
 * @author                  Malcolm Rozé
 * @since                   0.9.0
 */
public record QueryConfig(
    String packageName, String entitySimpleName, List<QueryableProperty> properties, List<String> defaultExpand,
    List<SourceInverseRelationship> inverses, boolean filterEnabled, boolean countEnabled, boolean aggregateEnabled,
    Set<String> aggregable, Set<String> groupable, boolean hateoasEnabled, boolean cqrsEnabled, boolean ownedReads) {

    /** Marker value of {@link #disabled()}. */
    private static final QueryConfig DISABLED = new QueryConfig("", "", List.of(), List.of(), List.of(), false, false,
        false, Set.of(), Set.of(), false, false, false);

    /**
     * Canonical constructor performing null validation and
     * defensively copying {@code properties}, {@code defaultExpand},
     * {@code inverses}, {@code aggregable}, and {@code groupable}.
     */
    public QueryConfig {

        Objects.requireNonNull(packageName, "packageName");
        Objects.requireNonNull(entitySimpleName, "entitySimpleName");
        Objects.requireNonNull(properties, "properties");
        Objects.requireNonNull(defaultExpand, "defaultExpand");
        Objects.requireNonNull(inverses, "inverses");
        Objects.requireNonNull(aggregable, "aggregable");
        Objects.requireNonNull(groupable, "groupable");
        properties = Collections.unmodifiableList(new ArrayList<>(properties));
        defaultExpand = Collections.unmodifiableList(new ArrayList<>(defaultExpand));
        inverses = Collections.unmodifiableList(new ArrayList<>(inverses));
        aggregable = Collections.unmodifiableSet(new LinkedHashSet<>(aggregable));
        groupable = Collections.unmodifiableSet(new LinkedHashSet<>(groupable));
    }

    /**
     * Returns the disabled-querying configuration. Use this
     * when {@code @Queryable(filterable = false)} or no
     * {@code @Queryable} is present.
     *
     * @return a configuration with no properties and empty names.
     */
    public static QueryConfig disabled() {

        return DISABLED;
    }

    /**
     * Returns this configuration with a different property set.
     *
     * <p>
     * The one mutation the surface needs: narrowing it to the criteria the
     * entity's resolved backend can actually render, which is decided after the
     * surface is resolved because resolution is backend-neutral.
     * </p>
     *
     * {@snippet :
     *
     * QueryConfig servable = config.withProperties(renderable);
     * }
     *
     * @param  replacement the property set to carry instead.
     * @return             a configuration identical but for its properties.
     */
    public QueryConfig withProperties(final List<QueryableProperty> replacement) {

        return new QueryConfig(packageName, entitySimpleName, replacement, defaultExpand, inverses, filterEnabled,
            countEnabled, aggregateEnabled, aggregable, groupable, hateoasEnabled, cqrsEnabled, ownedReads);
    }

    /**
     * Convenience factory creating a filter-only configuration
     * with no baseline {@code defaultExpand} paths, no inverse
     * relationships, and no count surface. Kept for tests that
     * exercise the filter stack only.
     *
     * @param  packageName      the entity's package.
     * @param  entitySimpleName the simple name of the source
     *                          entity type.
     * @param  properties       the ordered list of queryable
     *                          properties.
     * @return                  a new filter-only configuration.
     */
    public static QueryConfig of(
        final String packageName, final String entitySimpleName, final List<QueryableProperty> properties) {

        return new QueryConfig(packageName, entitySimpleName, properties, List.of(), List.of(), true, false, false,
            Set.of(), Set.of(), false, false, false);
    }

    /**
     * Convenience factory creating a count-only configuration with
     * no queryable properties, no baseline {@code defaultExpand}
     * paths, and no inverse relationships. Used when an entity has
     * count enabled (e.g. via {@code @GenerateApplication} pulling
     * in {@code CrudOperationSet.all()}) without an explicit
     * {@code @Queryable} annotation, so the count chain still has
     * a typed (empty) filter request to bind against.
     *
     * @param  packageName      the entity's package.
     * @param  entitySimpleName the simple name of the source
     *                          entity type.
     * @return                  a new count-only configuration.
     */
    public static QueryConfig countOnly(final String packageName, final String entitySimpleName) {

        return new QueryConfig(packageName, entitySimpleName, List.of(), List.of(), List.of(), false, true, false,
            Set.of(), Set.of(), false, false, false);
    }

    /**
     * Returns whether querying is enabled for the entity (i.e.
     * filtering, counting, or aggregation is opted in).
     *
     * @return {@code true} when at least one of
     *         {@link #filterEnabled()},
     *         {@link #countEnabled()},
     *         {@link #aggregateEnabled()}, or
     *         {@link #ownedReads()} is {@code true}.
     */
    public boolean enabled() {

        return filterEnabled || countEnabled || aggregateEnabled || ownedReads;
    }

    /**
     * Returns the simple name of the generated typed
     * aggregate-request record:
     * {@code {entitySimpleName}AggregateRequest}.
     *
     * @return the generated aggregate-record class simple name.
     */
    public String aggregateRequestSimpleName() {

        return entitySimpleName + "AggregateRequest";
    }

    /**
     * Returns the simple name of the generated typed
     * filter-request record:
     * {@code {entitySimpleName}FilterRequest}.
     *
     * @return the generated typed-record class simple name.
     */
    public String filterRequestSimpleName() {

        return entitySimpleName + "FilterRequest";
    }

    /**
     * Returns the simple name of the generated specifications
     * utility class: {@code {entitySimpleName}Specifications}.
     *
     * @return the generated specifications utility class simple
     *         name.
     */
    public String specificationsSimpleName() {

        return entitySimpleName + "Specifications";
    }

    /**
     * Returns the simple name of the generated custom-spec
     * resolver bean: {@code {entitySimpleName}CustomSpecResolver}.
     *
     * @return the generated resolver bean simple name.
     */
    public String customSpecResolverSimpleName() {

        return entitySimpleName + "CustomSpecResolver";
    }

    /**
     * Returns the simple name of the generated entity class:
     * {@code {entitySimpleName}Entity}.
     *
     * @return the entity class simple name.
     */
    public String entityClassSimpleName() {

        return entitySimpleName + "Entity";
    }

    /**
     * Returns the simple name of the generated path-constants
     * utility class: {@code {entitySimpleName}Paths}.
     *
     * @return the generated path-constants utility class simple
     *         name.
     */
    public String pathsSimpleName() {

        return entitySimpleName + "Paths";
    }

    /**
     * Returns the simple name of the generated fetch-paths
     * constants utility class: {@code {entitySimpleName}FetchPaths}.
     *
     * @return the generated fetch-paths constants utility class
     *         simple name.
     */
    public String fetchPathsSimpleName() {

        return entitySimpleName + "FetchPaths";
    }

    /**
     * Returns the simple name of the generated inverse-relationship
     * registry class: {@code {entitySimpleName}InverseRegistry}.
     *
     * @return the generated inverse-registry class simple name.
     */
    public String inverseRegistrySimpleName() {

        return entitySimpleName + "InverseRegistry";
    }

    /**
     * Returns the simple name of the generated projection-leaf
     * registry class:
     * {@code {entitySimpleName}ProjectionLeafRegistry}.
     *
     * @return the generated projection-leaf registry class simple
     *         name.
     */
    public String projectionLeafRegistrySimpleName() {

        return entitySimpleName + "ProjectionLeafRegistry";
    }

    /**
     * Returns the simple name of the generated CQRS read repository:
     * {@code {entitySimpleName}ReadRepository}.
     *
     * @return the generated read-repository class simple name.
     */
    public String readRepositorySimpleName() {

        return entitySimpleName + "ReadRepository";
    }

    /**
     * Returns the simple name of the generated CQRS write repository:
     * {@code {entitySimpleName}WriteRepository}.
     *
     * @return the generated write-repository class simple name.
     */
    public String writeRepositorySimpleName() {

        return entitySimpleName + "WriteRepository";
    }

    /**
     * Returns the simple name of the generated CQRS read output port:
     * {@code {entitySimpleName}ReadOutputPort}.
     *
     * @return the generated read output-port class simple name.
     */
    public String readOutputPortSimpleName() {

        return entitySimpleName + "ReadOutputPort";
    }

    /**
     * Returns the simple name of the generated CQRS write output port:
     * {@code {entitySimpleName}WriteOutputPort}.
     *
     * @return the generated write output-port class simple name.
     */
    public String writeOutputPortSimpleName() {

        return entitySimpleName + "WriteOutputPort";
    }

    /**
     * Convenience view exposing the operator allowlist keyed by
     * dotted property path, in declaration order. Mirrors the
     * pre-typed-record contract for callers that don't need the
     * full {@link QueryableProperty} metadata (Java type,
     * nullability, structural shape).
     *
     * @return the operator map keyed by dotted property path;
     *         iteration order preserved.
     */
    public Map<String, Set<String>> operatorsByField() {

        final Map<String, Set<String>> map = new LinkedHashMap<>(properties.size());

        for (final QueryableProperty property: properties) {

            map.put(property.dottedPath(), property.operators());
        }
        return Collections.unmodifiableMap(map);
    }

    /**
     * Convenience view returning the dotted property paths in
     * declaration order.
     *
     * @return the queryable dotted property paths.
     */
    public Set<String> fields() {

        final Set<String> result = new LinkedHashSet<>(properties.size());

        for (final QueryableProperty property: properties) {

            result.add(property.dottedPath());
        }
        return Collections.unmodifiableSet(result);
    }

    /**
     * Returns the configuration an entity's stack is generated from, given
     * its operations and whether its page read must be owner-narrowed.
     *
     * <p>
     * An entity that declares no query surface yet counts or aggregates still
     * needs the filter chain those run through, so it gets the count-only
     * configuration — carrying over the HATEOAS and CQRS opt-ins, which are
     * orthogonal to whether a query surface is declared and would otherwise
     * be dropped.
     * </p>
     *
     * <p>
     * An entity whose page read is owner-narrowed needs the same chain even
     * with no count or aggregate, because the owner predicate joins a page read
     * only through it: a plain {@code findAll} takes no predicate, so without
     * the chain the page would return every owner's rows. Such an entity gets
     * the owned-read configuration, which carries the chain and nothing else —
     * no filterable property, no count route, no aggregate route.
     * </p>
     *
     * <p>
     * The entity is named by the caller because an entity that declares no
     * query surface carries the unnamed {@link #disabled()} marker, and the
     * implied configurations name every class they generate after the entity.
     * </p>
     *
     * {@snippet :
     *
     * QueryConfig effective = queryConfig.effectiveFor(metadata.packageName(), metadata.entitySimpleName(),
     *     metadata.operations(), metadata.owned());
     * }
     *
     * @param  entityPackage the entity's package.
     * @param  entityName    the entity's simple name.
     * @param  operations    the entity's operations.
     * @param  ownedPage     whether the entity serves a page of rows that is
     *                       narrowed to the caller's own.
     * @return               this configuration, or the one it implies.
     */
    public QueryConfig effectiveFor(
        final String entityPackage, final String entityName, final CrudOperationSet operations,
        final boolean ownedPage) {

        if (enabled()) {

            return this;
        }
        final QueryConfig effective;

        if (operations.hasCount() || operations.hasAggregate()) {

            final QueryConfig countOnly = countOnly(entityPackage, entityName);
            effective = new QueryConfig(countOnly.packageName(), countOnly.entitySimpleName(), countOnly.properties(),
                countOnly.defaultExpand(), countOnly.inverses(), countOnly.filterEnabled(), countOnly.countEnabled(),
                countOnly.aggregateEnabled(), countOnly.aggregable(), countOnly.groupable(), hateoasEnabled,
                cqrsEnabled, false);
        } else if (ownedPage) {

            effective = new QueryConfig(entityPackage, entityName, List.of(), List.of(), List.of(), false, false, false,
                Set.of(), Set.of(), hateoasEnabled, cqrsEnabled, true);
        } else {

            effective = this;
        }
        return effective;
    }
}
