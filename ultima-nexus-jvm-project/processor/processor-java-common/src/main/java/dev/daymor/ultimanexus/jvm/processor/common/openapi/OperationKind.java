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

package dev.daymor.ultimanexus.jvm.processor.common.openapi;

/**
 * Enumeration of the CRUD operation kinds the framework's
 * controller generator can emit. Drives the
 * {@link ResponseCodeRegistry} status-code policy and the
 * Swagger {@code @ApiResponses} emission on every generated
 * controller method.
 *
 * <p>
 * The values cover both the single-resource surface
 * ({@link #FIND_BY_ID} / {@link #SAVE} / ...) and the bulk
 * envelope surface ({@link #SAVE_ALL} / {@link #DELETE_ALL_BY_ID} /
 * the filtered-write trio). The filtered read surface
 * ({@link #FIND_ALL} / {@link #COUNT} / {@link #AGGREGATE}) is
 * represented by a single kind per shape: filtered and unfiltered
 * variants share the same response-code profile because both branch
 * the same {@code 200} success and the same error matrix.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ResponseCodeRegistry
 * @since  0.9.0
 */
public enum OperationKind {

    /** {@code GET /<rest-path>/{id}} — read a single resource by identifier. */
    FIND_BY_ID,

    /** {@code GET /<rest-path>} — list resources, optionally filtered + paginated. */
    FIND_ALL,

    /** {@code GET /<rest-path>/count} — count matching resources (always filtered). */
    COUNT,

    /** {@code GET /<rest-path>/aggregate} — aggregate matching resources (always filtered). */
    AGGREGATE,

    /** {@code POST /<rest-path>} — create a single resource. */
    SAVE,

    /** {@code PUT /<rest-path>/{id}} — full replacement of a single resource. */
    UPDATE,

    /** {@code PATCH /<rest-path>/{id}} — partial update of a single resource. */
    PATCH,

    /** {@code DELETE /<rest-path>/{id}} — remove a single resource. */
    DELETE_BY_ID,

    /** {@code POST /<rest-path>/bulk} — create many resources in one envelope. */
    SAVE_ALL,

    /** {@code PUT /<rest-path>/bulk} — replace many resources in one envelope. */
    UPDATE_ALL,

    /** {@code PATCH /<rest-path>/bulk} — partially update many resources in one envelope. */
    PATCH_ALL,

    /** {@code DELETE /<rest-path>/bulk} — delete many resources by identifier in one envelope. */
    DELETE_ALL_BY_ID,

    /** {@code PUT /<rest-path>} — replace every resource matching a filter (filtered write). */
    UPDATE_FILTERED,

    /** {@code PATCH /<rest-path>} — partially update every resource matching a filter. */
    PATCH_FILTERED,

    /** {@code DELETE /<rest-path>} — delete every resource matching a filter. */
    DELETE_FILTERED;

    /**
     * Returns {@code true} when the operation mutates server state.
     * Used by {@link ResponseCodeRegistry} to gate write-only codes
     * (e.g. {@code 409 Conflict}, {@code 412 Precondition Failed})
     * and by callers that need to distinguish read vs write surfaces.
     *
     * @return {@code true} for SAVE / UPDATE / PATCH / DELETE
     *         variants; {@code false} for FIND / COUNT / AGGREGATE.
     */
    @SuppressWarnings("PMD.CyclomaticComplexity")
    public boolean isWrite() {

        return switch (this) {

            case FIND_BY_ID, FIND_ALL, COUNT, AGGREGATE -> false;
            case SAVE, UPDATE, PATCH, DELETE_BY_ID, SAVE_ALL, UPDATE_ALL, PATCH_ALL, DELETE_ALL_BY_ID, UPDATE_FILTERED,
                PATCH_FILTERED, DELETE_FILTERED -> true;
        };
    }

    /**
     * Returns {@code true} when the operation envelopes many
     * resources in a single request, so partial-failure semantics
     * ({@code 207 Multi-Status}) are applicable.
     *
     * @return {@code true} for SAVE_ALL / UPDATE_ALL / PATCH_ALL /
     *         DELETE_ALL_BY_ID and the filtered-write trio.
     */
    @SuppressWarnings("PMD.CyclomaticComplexity")
    public boolean isBulk() {

        return switch (this) {

            case SAVE_ALL, UPDATE_ALL, PATCH_ALL, DELETE_ALL_BY_ID, UPDATE_FILTERED, PATCH_FILTERED, DELETE_FILTERED
                -> true;
            case FIND_BY_ID, FIND_ALL, COUNT, AGGREGATE, SAVE, UPDATE, PATCH, DELETE_BY_ID -> false;
        };
    }

    /**
     * Returns {@code true} when the operation accepts a request body
     * that participates in HTTP content negotiation, and therefore
     * can plausibly return {@code 415 Unsupported Media Type}.
     *
     * <p>
     * DELETE-by-id has no body; DELETE-filtered binds its filter as
     * a {@code @ModelAttribute} (query parameters); read operations
     * never have request bodies. Bulk DELETE-by-id DOES have a body
     * (the JSON envelope of identifiers to remove).
     * </p>
     *
     * @return {@code true} for every kind whose generated handler
     *         binds a {@code @RequestBody}.
     */
    @SuppressWarnings("PMD.CyclomaticComplexity")
    public boolean acceptsRequestBody() {

        return switch (this) {

            case SAVE, UPDATE, PATCH, SAVE_ALL, UPDATE_ALL, PATCH_ALL, DELETE_ALL_BY_ID, UPDATE_FILTERED, PATCH_FILTERED
                -> true;
            case FIND_BY_ID, FIND_ALL, COUNT, AGGREGATE, DELETE_BY_ID, DELETE_FILTERED -> false;
        };
    }
}
