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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;

/**
 * Resolved structural flags driving which FT, IT and UT interfaces
 * the test-emission orchestrator stamps onto a generated suite.
 *
 * <p>
 * The detector is <strong>structural</strong> — every flag answers
 * "is this surface actually emitted into the generated controller /
 * service / repository?" rather than "is this annotation present?".
 * That way meta-annotation profiles (for example {@code @CrudApi})
 * still drive correct test detection even when the user-visible
 * annotation set changes.
 * </p>
 *
 * <p>
 * The flags are grouped by concern: the single-entity reads, the
 * query-gated read surfaces, the single-entity writes, the bulk and
 * filtered writes, the HTTP contract traits, the runtime behaviour
 * traits and the classpath probes. Most components are derived from
 * {@link dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata}
 * and the resolved
 * {@link dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig}
 * / {@link dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig}
 * blocks. The {@link Classpath} components are probed at processing
 * time so generated tests never reference an FT interface whose module
 * is absent from the user's project.
 * </p>
 *
 * {@snippet :
 *
 * if (flags.reads().hasFindById() && flags.contract().isSecured()) {
 *
 *     // emit the secured find-by-id assertions
 * }
 * }
 *
 * @param  reads     the single-entity read surface
 * @param  queries   the query-gated read surfaces
 * @param  writes    the single-entity write surface
 * @param  bulk      the bulk and filtered write surface
 * @param  contract  the HTTP contract traits
 * @param  behaviour the runtime behaviour traits
 * @param  classpath the optional modules probed on the test classpath
 * @author           Malcolm Rozé
 * @since            0.9.0
 */
public record ControllerSurfaceFlags(
    Reads reads, Queries queries, Writes writes, Bulk bulk, Contract contract, Behaviour behaviour,
    Classpath classpath) {

    /**
     * Returns the surface a reactive controller actually publishes.
     *
     * <p>
     * The reactive stack serves the full per-entity CRUD surface — find-by-id, exists-by-id,
     * find-all (as the framework's page envelope, in either offset or cursor mode), save, update,
     * PATCH and delete — plus the filtered count, the grouped aggregate, the correlation-id filter,
     * the entity's rate limit and the problem-detail error body. What it does not serve is the surfaces built on
     * machinery the
     * reactive stack has no peer for: the filtered-write endpoints and the bulk operations other than
     * {@code SAVE_ALL}, full-text querying, HATEOAS, idempotency keys and the cache provider (the HTTP
     * {@code Cache-Control} header of {@code @Cached} is kept). The reactive bulk create is
     * proven by the example's own suites, because the generated bulk suites drive the blocking transport. A
     * reactive entity's generated test therefore asserts the operations its own application serves and no more;
     * the rest would be asserting a surface that is not there.
     * </p>
     *
     * {@snippet :
     *
     * final ControllerSurfaceFlags served = flags.servedBy(metadata.adapterPlan());
     * }
     *
     * @param  plan the entity's resolved adapter plan.
     * @return      the flags narrowed to what the entity's controller answers on.
     */
    public ControllerSurfaceFlags servedBy(final AdapterPlan plan) {

        if (plan.hasReactiveRestInput()) {

            return reactiveSurface();
        }
        return this;
    }

    private ControllerSurfaceFlags reactiveSurface() {

        final Queries reactiveQueries
            = new Queries(queries.hasFilterable(), queries.hasCount(), queries.hasAggregate(), false, false);
        final Contract reactiveContract = new Contract(contract.isSecured(), contract.isVersioned(),
            contract.isAuditable(), contract.isDeprecated(), false);
        // The Cache-Control header is the whole of @Cached on this stack; there is no cache provider behind it and
        // so no /actuator/cachestats section to assert.
        final Behaviour reactiveBehaviour
            = new Behaviour(behaviour.isCached(), false, false, behaviour.isObserved(), behaviour.isRateLimited());
        final Classpath reactiveClasspath
            = new Classpath(classpath.openapi(), classpath.hateoas(), classpath.vaadin(), null);
        return new ControllerSurfaceFlags(reads, reactiveQueries, writes, Bulk.NONE, reactiveContract,
            reactiveBehaviour, reactiveClasspath);
    }

    /**
     * Returns {@code true} when at least one repository operation
     * surfaces from the resolved metadata. Used as the integration
     * suite gate.
     *
     * @return {@code true} when an IT will be emitted
     */
    public boolean hasAnyRepositoryOperation() {

        return reads.hasFindById()
            || reads.hasExistsById()
            || writes.hasSave()
            || writes.hasUpdateById()
            || writes.hasPatchById()
            || writes.hasDeleteById();
    }

    /**
     * Returns {@code true} when at least one functional surface
     * exists. Used as the functional suite gate.
     *
     * @return {@code true} when an FT will be emitted
     */
    public boolean hasAnyFunctionalSurface() {

        return reads.hasFindById()
            || reads.hasExistsById()
            || reads.hasFindAll()
            || writes.hasSave()
            || writes.hasUpdateById()
            || writes.hasPatchById()
            || writes.hasDeleteById()
            || bulk.hasAny()
            || writes.hasAction();
    }

    /**
     * Returns {@code true} when the entity is cached and the active
     * cache backend exposes a statistics provider on the test
     * classpath, so the {@code /actuator/cachestats} suite can assert
     * the backend section.
     *
     * @return {@code true} when a cache-statistics FT applies
     */
    public boolean hasCacheStatistics() {

        return behaviour.isCached() && classpath.cacheBackendName() != null;
    }

    /**
     * Returns {@code true} when the read controller emits RFC 7232
     * conditional-request validators. The framework stamps an
     * {@code ETag} when the entity is versioned and a
     * {@code Last-Modified} when it is auditable, and short-circuits
     * to {@code 304} on a matching precondition; either flag is enough
     * to make the conditional-request suite meaningful.
     *
     * @return {@code true} when a conditional-request FT applies
     */
    public boolean hasConditionalRequest() {

        return contract.isVersioned() || contract.isAuditable();
    }

    /**
     * The single-entity read operations the generated controller
     * exposes.
     *
     * @param  hasFindById         whether the controller exposes
     *                             {@code findById}
     * @param  hasExistsById       whether the controller exposes
     *                             {@code existsById}
     * @param  hasFindAll          whether the controller exposes
     *                             {@code findAll}
     * @param  hasCursorPagination whether the entity's pagination
     *                             strategy is cursor-based
     * @author                     Malcolm Rozé
     * @since                      0.9.0
     */
    public record Reads(boolean hasFindById, boolean hasExistsById, boolean hasFindAll, boolean hasCursorPagination) {

        /** No read operation exposed — convenience constant. */
        public static final Reads NONE = new Reads(false, false, false, false);
    }

    /**
     * The query-gated read surfaces layered on top of {@code findAll}
     * and {@code findById}.
     *
     * @param  hasFilterable     whether {@code @Queryable(filterable =
     *                           true)} is on
     * @param  hasCount          whether {@code @Queryable(count = true)}
     *                           is on (drives the {@code GET /count}
     *                           surface)
     * @param  hasAggregate      whether {@code @Queryable(aggregate =
     *                           true)} is on (drives the
     *                           {@code GET /aggregate} surface)
     * @param  hasFullTextSearch whether the entity opts into full-text
     *                           search ({@code @Searchable} fields /
     *                           {@code @Schema(searchable = ...)}),
     *                           exposing the {@code searchVectorMatches}
     *                           filter component on {@code findAll}
     * @param  hasQuerySurface   whether the entity opts into querying
     *                           ({@code @Queryable}), enabling the
     *                           query-gated read surfaces — the ad-hoc
     *                           {@code ?fields=} sparse fieldset and the
     *                           {@code ?expand=} fetch-graph — on
     *                           {@code findById} / {@code findAll}
     * @author                   Malcolm Rozé
     * @since                    0.9.0
     */
    public record Queries(
        boolean hasFilterable, boolean hasCount, boolean hasAggregate, boolean hasFullTextSearch,
        boolean hasQuerySurface) {

        /** No query surface exposed — convenience constant. */
        public static final Queries NONE = new Queries(false, false, false, false, false);
    }

    /**
     * The single-entity write operations the generated controller
     * exposes.
     *
     * @param  hasSave       whether the controller exposes {@code save}
     * @param  hasUpdateById whether the controller exposes
     *                       {@code updateById}
     * @param  hasPatchById  whether the controller exposes
     *                       {@code patchById}
     * @param  hasDeleteById whether the controller exposes
     *                       {@code deleteById}
     * @param  hasAction     whether the entity declares at least one
     *                       business action, so the generated
     *                       controller exposes the action-endpoint
     *                       surface
     * @author               Malcolm Rozé
     * @since                0.9.0
     */
    public record Writes(
        boolean hasSave, boolean hasUpdateById, boolean hasPatchById, boolean hasDeleteById, boolean hasAction) {

        /** No write operation exposed — convenience constant. */
        public static final Writes NONE = new Writes(false, false, false, false, false);
    }

    /**
     * The bulk and filtered write operations resolved from
     * {@code @Bulk(operations = ...)}.
     *
     * @param  hasBulkSave        whether {@code SAVE_ALL} is on
     * @param  hasBulkUpdate      whether {@code UPDATE_ALL} is on
     * @param  hasBulkPatch       whether {@code PATCH_ALL} is on
     * @param  hasBulkDeleteByIds whether {@code DELETE_ALL_BY_ID} is on
     * @param  hasFilteredUpdate  whether {@code UPDATE_FILTERED} is on
     * @param  hasFilteredPatch   whether {@code PATCH_FILTERED} is on
     * @param  hasFilteredDelete  whether {@code DELETE_FILTERED} is on
     * @author                    Malcolm Rozé
     * @since                     0.9.0
     */
    public record Bulk(
        boolean hasBulkSave, boolean hasBulkUpdate, boolean hasBulkPatch, boolean hasBulkDeleteByIds,
        boolean hasFilteredUpdate, boolean hasFilteredPatch, boolean hasFilteredDelete) {

        /** No bulk operation on — convenience constant. */
        public static final Bulk NONE = new Bulk(false, false, false, false, false, false, false);

        /**
         * Returns {@code true} when any bulk or filtered write operation
         * is on.
         *
         * @return {@code true} when any bulk-FT is eligible
         */
        public boolean hasAny() {

            return hasBulkSave
                || hasBulkUpdate
                || hasBulkPatch
                || hasBulkDeleteByIds
                || hasFilteredUpdate
                || hasFilteredPatch
                || hasFilteredDelete;
        }
    }

    /**
     * The HTTP contract traits the generated controller advertises —
     * access control, conditional-request validators, deprecation and
     * media-type versioning.
     *
     * @param  isSecured            whether {@code @Secured} is present
     *                              on the entity
     * @param  isVersioned          whether the entity is optimistic-lock
     *                              versioned (drives the {@code ETag}
     *                              validator)
     * @param  isAuditable          whether the entity carries auditing
     *                              timestamps (drives the
     *                              {@code Last-Modified} validator)
     * @param  isDeprecated         whether {@code @ApiMeta(deprecation
     *                              = @Deprecation(deprecated = true))}
     *                              is on
     * @param  isMediaTypeVersioned whether {@code @ApiMeta(versioning =
     *                              @Versioning(strategy = MEDIA_TYPE))}
     *                              is on
     * @author                      Malcolm Rozé
     * @since                       0.9.0
     */
    public record Contract(
        boolean isSecured, boolean isVersioned, boolean isAuditable, boolean isDeprecated,
        boolean isMediaTypeVersioned) {

        /** No contract trait on — convenience constant. */
        public static final Contract NONE = new Contract(false, false, false, false, false);
    }

    /**
     * The runtime behaviour traits layered around the generated
     * controller's request handling.
     *
     * @param  isCached         whether {@code @Cached} is present on the
     *                          entity
     * @param  isIdempotent     whether {@code @ApiMeta(versioning =
     *                          @Versioning(idempotent = true))} is on
     * @param  isHateoasEnabled whether {@code @Queryable(hateoas = true)}
     *                          is on and the HATEOAS starter is present
     * @param  isObserved       whether {@code @Observed} is present on
     *                          the entity (drives the Micrometer
     *                          observation suite)
     * @param  isRateLimited    whether the entity carries a
     *                          {@code @RateLimit}, so the generated
     *                          controller is stamped with the
     *                          {@code @RateLimited} runtime marker
     * @author                  Malcolm Rozé
     * @since                   0.9.0
     */
    public record Behaviour(
        boolean isCached, boolean isIdempotent, boolean isHateoasEnabled, boolean isObserved, boolean isRateLimited) {

        /** No behaviour trait on — convenience constant. */
        public static final Behaviour NONE = new Behaviour(false, false, false, false, false);
    }

    /**
     * The optional modules probed on the test classpath at processing
     * time.
     *
     * @param  openapi          whether the OpenAPI starter is present on
     *                          the test classpath
     * @param  hateoas          whether the HATEOAS starter is present on
     *                          the test classpath
     * @param  vaadin           whether a Vaadin frontend is present on
     *                          the test classpath, in which case the
     *                          application must start in production
     *                          mode
     * @param  cacheBackendName the active cache backend identifier
     *                          ({@code "caffeine"} / {@code "redis"} /
     *                          {@code "hybrid"}) probed from the test
     *                          classpath, or {@code null} when no
     *                          statistics-providing backend is present
     * @author                  Malcolm Rozé
     * @since                   0.9.0
     */
    public record Classpath(boolean openapi, boolean hateoas, boolean vaadin, @Nullable String cacheBackendName) {

        /** No optional module present — convenience constant. */
        public static final Classpath NONE = new Classpath(false, false, false, null);
    }
}
