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

/**
 * Enumerates the bulk write operations the framework can
 * generate, selected per entity via the {@code @Bulk}
 * annotation.
 *
 * <p>
 * Bulk operations split into two families. <b>Body-driven</b>
 * operations carry the items (or IDs) in the request body and
 * iterate them server-side, returning a per-item {@code BulkResult}
 * outcome envelope. <b>Predicate-driven</b> operations carry a
 * single template (or patch document) plus a {@code ?filter=...}
 * query and apply the change to every row matching the filter,
 * returning the affected-row count. The two families share the
 * same {@code BulkResult} envelope but compile to different SQL:
 * body-driven becomes a batched series of single-row statements,
 * predicate-driven compiles to one {@code UPDATE ... WHERE} or
 * {@code DELETE ... WHERE} via JPA {@code CriteriaUpdate} /
 * {@code CriteriaDelete}.
 * </p>
 *
 * {@snippet :
 * // Public API: only filtered writes (safer)
 * @GenerateStack
 * @Bulk(operations = {
 *     BulkOperation.SAVE_ALL, BulkOperation.UPDATE_FILTERED, BulkOperation.PATCH_FILTERED,
 *     BulkOperation.DELETE_FILTERED
 * })
 * public record Company(@Nullable UUID id, String name) {}
 *
 * // Internal admin tool: also expose unfiltered DELETE_ALL
 * @GenerateStack
 * @Bulk(operations = {
 *     BulkOperation.SAVE_ALL, BulkOperation.DELETE_ALL_BY_ID, BulkOperation.DELETE_ALL
 * })
 * public record Notification(@Nullable UUID id, String subject) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    BulkStrategy
 * @see    BulkSafety
 * @since  0.9.0
 */
public enum BulkOperation {

    /**
     * Bulk create operation (HTTP POST {@code /bulk}).
     *
     * <p>
     * Accepts a {@code BulkRequest} body containing an array of
     * items to persist. Honours the JPA batching defaults
     * ({@code hibernate.jdbc.batch_size}, {@code order_inserts});
     * users with {@code IDENTITY}-generated IDs receive a startup
     * warning that batching is defeated and {@code SEQUENCE} should
     * be considered for high-throughput bulk insert workloads.
     * </p>
     */
    SAVE_ALL(false),

    /**
     * Bulk full-replacement update operation (HTTP PUT
     * {@code /bulk}).
     *
     * <p>
     * Accepts a {@code BulkRequest} body containing fully
     * specified replacement items. Each item is matched to an
     * existing row by ID and replaced wholesale. Items without an
     * ID are rejected with HTTP 400 in the per-item outcome.
     * </p>
     */
    UPDATE_ALL(false),

    /**
     * Bulk partial-update operation (HTTP PATCH {@code /bulk}).
     *
     * <p>
     * Accepts a {@code BulkRequest} body where each element is a
     * JSON Patch (RFC 6902) or JSON Merge Patch (RFC 7396)
     * document targeting a specific row by ID. The media type
     * negotiated by the request ({@code application/json-patch+json}
     * or {@code application/merge-patch+json}) determines which
     * patch format is parsed.
     * </p>
     */
    PATCH_ALL(false),

    /**
     * Bulk delete-by-IDs operation (HTTP DELETE {@code /bulk}).
     *
     * <p>
     * Accepts a body of the form {@code {"ids": [...]}} listing
     * the identifiers to delete. Delegates to Spring Data's
     * {@code deleteAllByIdInBatch} where supported, falling back
     * to {@code findAllById + deleteAll} when cascade processing
     * is required by the entity mapping.
     * </p>
     */
    DELETE_ALL_BY_ID(false),

    /**
     * Bulk delete-all operation (HTTP DELETE {@code /bulk-all}).
     *
     * <p>
     * Wipes every row in the table. This is the most dangerous
     * generated endpoint in the framework. The default
     * {@link BulkSafety} policy for unfiltered deletes is
     * {@link BulkSafety#ENFORCE} — meaning the framework rejects
     * this endpoint at request time unless the caller adds
     * {@code ?confirmEmpty=true} or the per-entity policy is
     * relaxed via {@code @Bulk(filterRequiredPolicy = ...)}.
     * Genuine use cases ("wipe my dev seed table") set the
     * per-entity policy to {@link BulkSafety#OFF}.
     * </p>
     */
    DELETE_ALL(true),

    /**
     * Predicate-driven full update operation (HTTP PUT with
     * {@code ?filter=...}).
     *
     * <p>
     * Accepts a single template body and a typed
     * {@code FilterRequest} query and compiles to one
     * {@code UPDATE} statement via JPA {@code CriteriaUpdate}.
     * When the entity is {@code @EntityConfig(versioned = true)},
     * the version column is auto-incremented in the same statement
     * to keep subsequent loads from tripping
     * {@code OptimisticLockException}.
     * </p>
     */
    UPDATE_FILTERED(true),

    /**
     * Predicate-driven partial-update operation (HTTP PATCH with
     * {@code ?filter=...}).
     *
     * <p>
     * Accepts a single JSON Patch (RFC 6902) or JSON Merge Patch
     * (RFC 7396) document and a typed {@code FilterRequest}
     * query. Compiles to one {@code UPDATE} statement listing only
     * the fields explicitly set by the patch document, falling
     * back to a per-row load-mutate-save loop when the patch
     * touches collections, nested objects, cascading
     * relationships, or RFC-6902 structural operations.
     * </p>
     */
    PATCH_FILTERED(true),

    /**
     * Predicate-driven delete operation (HTTP DELETE with
     * {@code ?filter=...}).
     *
     * <p>
     * Compiles to one {@code DELETE} statement via JPA
     * {@code CriteriaDelete}. The default {@link BulkSafety}
     * policy for unfiltered variants is {@link BulkSafety#ENFORCE},
     * but this operation is itself filtered — safety is implicit
     * because the filter is structurally required by the generated
     * controller signature.
     * </p>
     */
    DELETE_FILTERED(true);

    /** Whether the operation's rows are chosen by a predicate, or are the whole collection. */
    private final boolean predicateScoped;

    BulkOperation(final boolean predicateScoped) {

        this.predicateScoped = predicateScoped;
    }

    /**
     * Whether the rows this operation writes are chosen by a filter predicate — or, with no filter, are the whole
     * collection — rather than listed one by one in the request body.
     *
     * <p>
     * Only these operations can become a whole-collection write by omission, so only they are subject to the
     * unfiltered-write guard ({@code @Bulk(filterRequiredPolicy)}). A body-driven operation writes exactly the
     * items or identifiers it was sent, whatever the policy says.
     * </p>
     *
     * {@snippet :
     *
     * boolean guarded = BulkOperation.UPDATE_FILTERED.isPredicateScoped(); // true
     *
     * boolean unguarded = BulkOperation.SAVE_ALL.isPredicateScoped(); // false
     * }
     *
     * @return {@code true} for {@link #DELETE_ALL} and the {@code *_FILTERED} operations.
     */
    public boolean isPredicateScoped() {

        return predicateScoped;
    }
}
