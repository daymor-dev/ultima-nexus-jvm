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

package dev.daymor.ultimanexus.jvm.processor.common;

import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;

/**
 * The read surfaces an entity's generated stack serves: a filtered page, and a
 * count.
 *
 * <p>
 * A read served on another entity's path — a parent's collection of this
 * entity's rows, the owners a target is linked to — goes through exactly these
 * surfaces, so every generator deciding whether it can serve one, and every
 * generated test deciding whether to exercise it, asks here rather than
 * re-deriving the rule the stack applied.
 * </p>
 *
 * {@snippet :
 *
 * QuerySurfaces surfaces = QuerySurfaces.of(metadata, queryConfig);
 *
 * if (surfaces.filtered()) {
 *
 *     // the input adapter answers findAllFiltered(FilterRequest, ...)
 * }
 * }
 *
 * @param  filtered whether the stack serves a filtered page.
 * @param  counted  whether the stack serves a count.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
public record QuerySurfaces(boolean filtered, boolean counted) {

    /**
     * Resolves the surfaces an entity's stack generates from its operations
     * and query configuration.
     *
     * <p>
     * An entity that declares no query surface yet counts or aggregates still
     * gets the filter chain those run through, which is why the count and the
     * aggregate each switch it on. So does an owned entity that serves a page
     * (see {@link #ownedPage(EntityMetadata)}), because the owner predicate
     * reaches a page read only through that chain.
     * </p>
     *
     * @param  metadata    the entity.
     * @param  queryConfig its resolved query configuration.
     * @return             the surfaces its stack generates.
     */
    public static QuerySurfaces of(final EntityMetadata metadata, final QueryConfig queryConfig) {

        final CrudOperationSet operations = metadata.operations();
        final QueryConfig effective = effectiveConfig(metadata, queryConfig);
        final boolean counted = effective.countEnabled() || operations.hasCount();
        final boolean aggregated = effective.aggregateEnabled() || operations.hasAggregate();

        return new QuerySurfaces(effective.enabled() || aggregated || counted, counted);
    }

    /**
     * Resolves the query configuration the entity's stack is generated from:
     * the declared one, or the one its operations and ownership imply.
     *
     * <p>
     * Every generator that decides what to emit from the configuration asks
     * here, so none of them re-derives which implied configuration applies.
     * </p>
     *
     * @param  metadata    the entity.
     * @param  queryConfig its resolved query configuration.
     * @return             the effective configuration.
     */
    public static QueryConfig effectiveConfig(final EntityMetadata metadata, final QueryConfig queryConfig) {

        return queryConfig.effectiveFor(metadata.packageName(), metadata.entitySimpleName(), metadata.operations(),
            ownedPage(metadata));
    }

    /**
     * Returns whether the entity serves a page of rows that must be narrowed to
     * the caller's own.
     *
     * <p>
     * A JPA, JDBC or jOOQ stack narrows a page only through the filter chain, so
     * an owned entity that serves one gets the chain even when it declares no
     * {@code @Queryable}; leaving it out would return every owner's rows. A
     * reactive stack narrows its page in its own owned find-all port and is not
     * routed through the chain.
     * </p>
     *
     * @param  metadata the entity.
     * @return          whether its page read is owner-narrowed.
     */
    public static boolean ownedPage(final EntityMetadata metadata) {

        return metadata.owned() && metadata.operations().hasFindAll() && !metadata.adapterPlan().isReactive();
    }
}
