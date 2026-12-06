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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Configures bulk and filtered write operations on the generated
 * CRUD surface.
 *
 * <p>
 * Bulk operations come in two families:
 * </p>
 * <ul>
 * <li><b>Body-driven</b> — the client sends an array of items
 * (or IDs) and the server iterates them. {@code SAVE_ALL},
 * {@code UPDATE_ALL}, {@code PATCH_ALL}, {@code DELETE_ALL_BY_ID},
 * {@code DELETE_ALL}.</li>
 * <li><b>Predicate-driven</b> — the client sends a single
 * template (or patch document) and a {@code ?filter=...} query;
 * the server applies the change to every matching row in one SQL
 * statement. {@code UPDATE_FILTERED}, {@code PATCH_FILTERED},
 * {@code DELETE_FILTERED}.</li>
 * </ul>
 *
 * <p>
 * Both families share the same {@code BulkResult} response
 * envelope: per-item outcomes for body-driven, an aggregate
 * affected-row count for predicate-driven. Predicate-driven
 * operations reuse the same typed {@code FilterRequest} contract
 * the read endpoints already use; opting an entity into bulk
 * therefore requires {@code @Queryable(filterable = true)} on the
 * same record for the {@code *_FILTERED} operations to bind. The
 * body-driven operations have no such prerequisite.
 * </p>
 *
 * <p>
 * <b>The user owns the safety posture, not the framework.</b>
 * Defaults are conservative — unfiltered {@code DELETE_ALL} is
 * rejected with HTTP 422 unless the policy is relaxed — but
 * every default is overridable per-entity via this annotation
 * and globally via the {@code ultima-nexus.bulk.*} runtime
 * properties. An {@code @Bulk} annotation with no attributes
 * accepts every framework default; a fully-specified annotation
 * lets a single entity diverge from the application policy.
 * </p>
 *
 * {@snippet :
 * // Default bulk surface: filtered writes only, conservative safety
 * @GenerateStack
 * @Queryable(filterable = true)
 * @Bulk
 * public record Company(@Nullable UUID id, String name) {}
 *
 * // Public API: enforce both protections, cap affected rows at 1000
 * @GenerateStack
 * @Queryable(filterable = true)
 * @Bulk(operations = {
 *     BulkOperation.SAVE_ALL, BulkOperation.UPDATE_FILTERED, BulkOperation.PATCH_FILTERED,
 *     BulkOperation.DELETE_FILTERED
 * }, maxAffectedRows = 1000, filterRequiredPolicy = BulkSafety.ENFORCE, idempotencyRequired = BulkSafety.ENFORCE)
 * public record Order(@Nullable UUID id, BigDecimal total) {}
 *
 * // Internal admin tool: also expose unfiltered DELETE_ALL, accept the risk
 * @GenerateStack
 * @Bulk(operations = {
 *     BulkOperation.SAVE_ALL, BulkOperation.DELETE_ALL_BY_ID, BulkOperation.DELETE_ALL
 * }, filterRequiredPolicy = BulkSafety.OFF)
 * public record DevSeed(@Nullable UUID id, String label) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    BulkOperation
 * @see    BulkStrategy
 * @see    BulkSafety
 * @see    Queryable#filterable()
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface Bulk {

    /**
     * The bulk operations to generate on this entity.
     *
     * <p>
     * Defaults to the safe public-API set: body-driven
     * {@link BulkOperation#SAVE_ALL} plus the three
     * predicate-driven variants
     * ({@link BulkOperation#UPDATE_FILTERED},
     * {@link BulkOperation#PATCH_FILTERED},
     * {@link BulkOperation#DELETE_FILTERED}). Body-driven
     * {@link BulkOperation#UPDATE_ALL},
     * {@link BulkOperation#PATCH_ALL},
     * {@link BulkOperation#DELETE_ALL_BY_ID}, and
     * {@link BulkOperation#DELETE_ALL} are opt-in because they
     * either require client-known IDs (rare in public APIs) or
     * carry blast-radius risk that should be a deliberate choice.
     * </p>
     *
     * <p>
     * Selecting a {@code *_FILTERED} operation requires
     * {@link Queryable#filterable()} to be {@code true} on the
     * same record; the framework rejects the build at compile
     * time otherwise with an actionable error pointing at both
     * sources.
     * </p>
     *
     * @return the bulk operations to generate
     */
    BulkOperation[] operations() default {
        BulkOperation.SAVE_ALL, BulkOperation.UPDATE_FILTERED, BulkOperation.PATCH_FILTERED,
        BulkOperation.DELETE_FILTERED
    };

    /**
     * The default transaction strategy for body-driven bulk
     * operations on this entity.
     *
     * <p>
     * Predicate-driven operations ignore this value — they
     * compile to one SQL statement whose atomicity is intrinsic.
     * Body-driven operations honour the value as the per-request
     * default; clients can request a different strategy per
     * request via the {@code BulkRequest.strategyOverride}
     * field.
     * </p>
     *
     * <p>
     * Defaults to {@link BulkStrategy#PARTIAL} (per-item
     * transactions, partial success), the right choice for the
     * common case of independent or idempotent items. Switch to
     * {@link BulkStrategy#ALL_OR_NOTHING} for accounting / payment
     * flows or {@link BulkStrategy#BEST_EFFORT} for the savepoint
     * compromise.
     * </p>
     *
     * @return the default transaction strategy
     */
    BulkStrategy defaultStrategy() default BulkStrategy.PARTIAL;

    /**
     * The maximum number of items accepted in a single
     * body-driven bulk request.
     *
     * <p>
     * Requests exceeding the cap are rejected with HTTP 422 and a
     * {@code application/problem+json} (RFC 7807) body naming the
     * limit and the actual count. A negative value (the default)
     * defers to the global
     * {@code ultima-nexus.bulk.safety.max-items-per-request} property
     * (default {@code 100}, hard upper bound {@code 1000}). Set
     * an explicit positive value to override per-entity.
     * </p>
     *
     * @return the per-request item cap, or a negative value to
     *         inherit from runtime config
     */
    int maxItemsPerRequest() default -1;

    /**
     * The maximum number of rows a single predicate-driven bulk
     * request may affect.
     *
     * <p>
     * Before executing the {@code UPDATE} / {@code DELETE} the
     * framework runs a {@code SELECT count(*)} with the same
     * filter and rejects the request with HTTP 422 if the count
     * exceeds the cap. A negative value (the default) defers to
     * the global {@code ultima-nexus.bulk.safety.max-affected-rows}
     * property (default {@code 10000}). The pre-flight count
     * adds one round-trip per request; setting the value to
     * {@code Integer.MAX_VALUE} disables the check entirely
     * (not recommended for externally-exposed endpoints).
     * </p>
     *
     * @return the per-request affected-row cap, or a negative
     *         value to inherit from runtime config
     */
    int maxAffectedRows() default -1;

    /**
     * Whether the framework requires an explicit
     * {@code ?filter=...} on otherwise-unfiltered bulk write
     * operations ({@link BulkOperation#UPDATE_ALL},
     * {@link BulkOperation#PATCH_ALL},
     * {@link BulkOperation#DELETE_ALL}).
     *
     * <p>
     * Defaults to {@link BulkSafety#INHERIT} which falls back to
     * the global {@code ultima-nexus.bulk.safety.filter-required-by-op.<operation>}
     * property. The global default is {@link BulkSafety#ENFORCE}
     * for {@code DELETE_ALL} (matches the PostgREST
     * {@code pg-safeupdate} pattern), {@link BulkSafety#WARN} for
     * {@code UPDATE_ALL} / {@code PATCH_ALL}, and
     * {@link BulkSafety#OFF} for {@code SAVE_ALL} (creates can
     * never accidentally affect the wrong rows).
     * </p>
     *
     * <p>
     * The {@code ?confirmEmpty=true} query parameter is the
     * documented escape hatch — even under
     * {@link BulkSafety#ENFORCE} a request carrying
     * {@code ?confirmEmpty=true} is allowed to omit the filter,
     * acknowledging the blast radius explicitly.
     * </p>
     *
     * @return the per-entity policy, or
     *         {@link BulkSafety#INHERIT} to defer to runtime
     *         config
     */
    BulkSafety filterRequiredPolicy() default BulkSafety.INHERIT;

    /**
     * Whether the framework requires an {@code Idempotency-Key}
     * header on bulk write requests for this entity.
     *
     * <p>
     * Defaults to {@link BulkSafety#INHERIT} which falls back to
     * the global
     * {@code ultima-nexus.bulk.safety.idempotency-required}
     * property (default {@link BulkSafety#OFF}). Set to
     * {@link BulkSafety#ENFORCE} for payment / financial flows
     * where retries must not produce duplicate effects.
     * </p>
     *
     * <p>
     * The framework ships an in-memory key store with a 5-minute
     * TTL — adequate for single-instance deployments. Multi-
     * instance deployments need a durable store (Redis or DB),
     * which the framework's idempotency support module provides
     * behind the same SPI without controller-signature changes.
     * </p>
     *
     * @return the per-entity policy, or
     *         {@link BulkSafety#INHERIT} to defer to runtime
     *         config
     */
    BulkSafety idempotencyRequired() default BulkSafety.INHERIT;

    /**
     * Whether the framework accepts {@code ?dryRun=true} on this
     * entity's bulk endpoints.
     *
     * <p>
     * When {@code true} (the default), every bulk endpoint
     * accepts {@code ?dryRun=true} as a preview switch: the
     * request runs through validation, the affected-row count is
     * computed, and the response carries the same
     * {@code BulkResult} envelope as a real run — but the
     * transaction is rolled back unconditionally before
     * returning. Useful for client-side "preview before commit"
     * UX. Set to {@code false} to remove the preview surface
     * (rare — typically only for endpoints whose pre-flight
     * cost is itself prohibitive).
     * </p>
     *
     * @return {@code true} to accept {@code ?dryRun=true}
     *         previews
     */
    boolean dryRunEnabled() default true;
}
