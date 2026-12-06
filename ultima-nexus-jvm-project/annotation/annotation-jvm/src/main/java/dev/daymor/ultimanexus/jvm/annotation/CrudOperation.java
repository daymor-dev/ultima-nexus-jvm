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
 * Enumerates the CRUD operations that can be selectively included
 * in code generation annotations.
 *
 * <p>
 * This enum is used as the element type for the {@code operations}
 * attribute on annotations such as {@link GenerateEntity},
 * {@code @GenerateRepository}, {@code @GenerateService}, and
 * {@code @GenerateStack}. By default all operations are generated;
 * specifying a subset restricts which repository fragments, service
 * interfaces, adapter interfaces, and controller endpoints are
 * included in the generated code.
 * </p>
 *
 * {@snippet :
 * // Generate only save and find operations
 * @GenerateStack(operations = {
 *     CrudOperation.SAVE, CrudOperation.FIND_BY_ID
 * })
 * public record Company(@Nullable UUID id, @Nullable String name) {}
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum CrudOperation {

    /**
     * Create/persist operation (HTTP POST).
     */
    SAVE,

    /**
     * Create/persist operation reachable from inside the application only.
     *
     * <p>
     * Generates the same service save, input port, output port and
     * repository save as {@link #SAVE}, but no transport exposes it: no
     * REST {@code POST}, no typed-client {@code save}, no OpenAPI create
     * operation, and no GraphQL, gRPC, messaging or CLI save. Use it when
     * rows are created by a custom endpoint that decides who may create
     * what (an invitation, an import, a workflow step) and the generated
     * persistence, events, validation and ownership handling should still
     * apply. When both {@code SAVE} and {@code SAVE_INTERNAL} are listed,
     * {@code SAVE} wins and the save is exposed.
     * </p>
     *
     * {@snippet :
     * // The service saves a Share; no POST /shares exists
     * @GenerateStack(operations = {
     *     CrudOperation.SAVE_INTERNAL, CrudOperation.FIND_BY_ID, CrudOperation.FIND_ALL
     * })
     * public record Share(@Nullable UUID id, UUID playlistId) {}
     * }
     */
    SAVE_INTERNAL,

    /**
     * Find by identifier operation (HTTP GET /{id}).
     */
    FIND_BY_ID,

    /**
     * Find all with pagination operation (HTTP GET /).
     *
     * <p>
     * Shape and behaviour (page size, sort, totals gate) are
     * configured via the companion {@code @Queryable} annotation.
     * </p>
     */
    FIND_ALL,

    /**
     * Total row-count operation (HTTP GET /count).
     *
     * <p>
     * Selecting this operation enables the count endpoint
     * unconditionally; the companion
     * {@code @Queryable(count = true)} attribute is the
     * recommended sugar that achieves the same outcome and also
     * pairs naturally with {@code filterable = true} for
     * filter-aware counts.
     * </p>
     */
    COUNT,

    /**
     * Filter-aware aggregation operation (HTTP GET /aggregate).
     *
     * <p>
     * Selecting this operation enables the aggregate endpoint
     * unconditionally; the companion
     * {@code @Queryable(aggregate = true)} attribute is the
     * recommended sugar. Per-property opt-in via
     * {@code @Aggregatable} / {@code @Groupable} is still
     * required to expose any field for aggregation or grouping.
     * </p>
     */
    AGGREGATE,

    /**
     * Existence check operation (HTTP HEAD /{id}).
     */
    EXISTS_BY_ID,

    /**
     * Full update operation (HTTP PUT /{id}).
     */
    UPDATE_BY_ID,

    /**
     * Partial update operation (HTTP PATCH /{id}).
     */
    PATCH_BY_ID,

    /**
     * Delete by identifier operation (HTTP DELETE /{id}).
     */
    DELETE_BY_ID
}
