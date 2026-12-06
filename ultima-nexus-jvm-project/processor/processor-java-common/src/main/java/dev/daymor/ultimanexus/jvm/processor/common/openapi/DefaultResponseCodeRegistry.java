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

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Default {@link ResponseCodeRegistry} implementing the §7.2 matrix
 * from the framework's OpenAPI design contract. Stateless,
 * thread-safe, exposed as a singleton via {@link #INSTANCE}.
 *
 * <p>
 * The returned {@link java.util.Set} is an unmodifiable view over a
 * {@link LinkedHashSet} populated in ascending HTTP-status order so
 * downstream {@code @ApiResponses} emission is deterministic across
 * runs (avoiding the {@code Set.copyOf} iteration-order trap
 * documented in the framework's code-style rule).
 * </p>
 *
 * <p>
 * Success codes per kind (§7.2):
 * </p>
 * <ul>
 * <li>{@code FIND_BY_ID}, {@code FIND_ALL}, {@code COUNT},
 * {@code AGGREGATE} → {@code 200}.</li>
 * <li>{@code SAVE} → {@code 201}.</li>
 * <li>{@code UPDATE}, {@code PATCH} → {@code 200}.</li>
 * <li>{@code DELETE_BY_ID} → {@code 204} (no body).</li>
 * <li>All bulk and filtered-bulk kinds ({@code SAVE_ALL},
 * {@code UPDATE_ALL}, {@code PATCH_ALL},
 * {@code DELETE_ALL_BY_ID}, {@code UPDATE_FILTERED},
 * {@code PATCH_FILTERED}, {@code DELETE_FILTERED}) →
 * {@code 200} (every item written) and {@code 207 Multi-Status} (some items refused), both with a
 * {@code BulkResult} body, since partial success is a normative outcome of these endpoints.</li>
 * </ul>
 *
 * <p>
 * Conditional-GET handling (RFC 7232): when
 * {@link OperationDescriptor#hasEtagSupport()} is {@code true} and
 * the operation is {@link OperationKind#FIND_BY_ID FIND_BY_ID}, the
 * matrix also emits {@code 304 Not Modified} — returned when an
 * {@code If-None-Match} or {@code If-Modified-Since} precondition
 * matches the resource's current validator. {@code FIND_ALL} /
 * {@code COUNT} / {@code AGGREGATE} do not get 304: list endpoints
 * have no stable per-resource validator (the list changes when any
 * member changes), and adding 304 to them would mislead clients
 * about what cache validators they can rely on.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ResponseCodeRegistry
 * @since  0.9.0
 */
public final class DefaultResponseCodeRegistry implements ResponseCodeRegistry {

    /** Shared singleton — the registry is stateless. */
    public static final DefaultResponseCodeRegistry INSTANCE = new DefaultResponseCodeRegistry();

    /** {@code 200 OK} — successful response with a body. */
    private static final int OK = 200;

    /** {@code 201 Created} — resource creation success. */
    private static final int CREATED = 201;

    /** {@code 204 No Content} — successful response with no body. */
    private static final int NO_CONTENT = 204;

    /** {@code 207 Multi-Status} (RFC 4918) — per-item bulk-outcome envelope. */
    private static final int MULTI_STATUS = 207;

    /** {@code 400 Bad Request} — malformed or invalid request body. */
    private static final int BAD_REQUEST = 400;

    /** {@code 401 Unauthorized} — authentication is required. */
    private static final int UNAUTHORIZED = 401;

    /** {@code 403 Forbidden} — principal lacks the required authority. */
    private static final int FORBIDDEN = 403;

    /** {@code 404 Not Found} — addressed resource does not exist. */
    private static final int NOT_FOUND = 404;

    /** {@code 405 Method Not Allowed} — write on an immutable entity. */
    private static final int METHOD_NOT_ALLOWED = 405;

    /** {@code 409 Conflict} — conflicting state (e.g. unique-constraint violation). */
    private static final int CONFLICT = 409;

    /** {@code 412 Precondition Failed} — conditional-request precondition not met. */
    private static final int PRECONDITION_FAILED = 412;

    /** {@code 415 Unsupported Media Type} — request body content type not supported. */
    private static final int UNSUPPORTED_MEDIA_TYPE = 415;

    /** {@code 422 Unprocessable Entity} — semantically invalid request. */
    private static final int UNPROCESSABLE_ENTITY = 422;

    /** {@code 500 Internal Server Error} — generic catch-all. */
    private static final int INTERNAL_SERVER_ERROR = 500;

    private DefaultResponseCodeRegistry() {

        // Singleton — use INSTANCE
    }

    @Override
    public Set<ResponseCode> codesFor(final OperationDescriptor descriptor) {

        final Set<ResponseCode> codes = new LinkedHashSet<>();
        codes.add(successFor(descriptor.kind()));
        addBulkFullSuccess(codes, descriptor);
        addBulkSafetyRefusal(codes, descriptor);
        addNotModified(codes, descriptor);
        addRequestErrors(codes, descriptor);
        addSecurityErrors(codes, descriptor);
        addResourceErrors(codes, descriptor);
        addImmutableMethodNotAllowed(codes, descriptor);
        addConflictApplicable(codes, descriptor);
        addPreconditionErrors(codes, descriptor);
        addMediaErrors(codes, descriptor);
        addSemanticallyValidatable(codes, descriptor);
        codes.add(ResponseCode.problem(INTERNAL_SERVER_ERROR, "Internal server error"));
        return Collections.unmodifiableSet(codes);
    }

    // A bulk request answers 200 when every item was written (and always for a filtered write, whose answer is the
    // affected-row count) and 207 when some were refused, both carrying the same BulkResult.
    private static void addBulkFullSuccess(final Set<ResponseCode> codes, final OperationDescriptor descriptor) {

        if (descriptor.kind().isBulk()) {

            codes.add(ResponseCode.bulkResult(OK, "Every item was written, or the affected-row count"));
        }
    }

    // A filtered write is refused whole with 422 when it names no filter and the unfiltered-write policy forbids
    // that, and when it matches more rows than the affected-row cap allows; nothing is written in either case.
    private static void addBulkSafetyRefusal(final Set<ResponseCode> codes, final OperationDescriptor descriptor) {

        if (isFilteredBulk(descriptor.kind())) {

            codes.add(ResponseCode.problem(UNPROCESSABLE_ENTITY,
                "Refused by the unfiltered-write policy or the affected-row cap; nothing was written"));
        }
    }

    private static boolean isFilteredBulk(final OperationKind kind) {

        return kind == OperationKind.UPDATE_FILTERED
            || kind == OperationKind.PATCH_FILTERED
            || kind == OperationKind.DELETE_FILTERED;
    }

    private static void addNotModified(final Set<ResponseCode> codes, final OperationDescriptor descriptor) {

        if (descriptor.hasEtagSupport() && descriptor.kind() == OperationKind.FIND_BY_ID) {

            codes.add(ResponseCode.notModified());
        }
    }

    @SuppressWarnings("PMD.CyclomaticComplexity")
    private static ResponseCode successFor(final OperationKind kind) {

        return switch (kind) {

            case FIND_BY_ID, FIND_ALL, COUNT, AGGREGATE -> ResponseCode.bodyless(OK, "Successful response");
            case SAVE -> ResponseCode.bodyless(CREATED, "Resource created");
            case UPDATE, PATCH -> ResponseCode.bodyless(OK, "Resource updated");
            case DELETE_BY_ID -> ResponseCode.bodyless(NO_CONTENT, "Resource deleted");
            case SAVE_ALL, UPDATE_ALL, PATCH_ALL, DELETE_ALL_BY_ID, UPDATE_FILTERED, PATCH_FILTERED, DELETE_FILTERED
                -> ResponseCode.bulkResult(MULTI_STATUS, "Per-item bulk-outcome envelope");
        };
    }

    private static void addRequestErrors(final Set<ResponseCode> codes, final OperationDescriptor descriptor) {

        if (descriptor.hasValidatedBody()) {

            codes.add(ResponseCode.problem(BAD_REQUEST, "Malformed or invalid request body"));
        }
    }

    private static void addSecurityErrors(final Set<ResponseCode> codes, final OperationDescriptor descriptor) {

        if (descriptor.securityEnabled()) {

            codes.add(ResponseCode.problem(UNAUTHORIZED, "Authentication is required"));
        }

        if (descriptor.hasRoleOrFieldGating()) {

            codes.add(ResponseCode.problem(FORBIDDEN, "Authenticated principal lacks the required authority"));
        }
    }

    private static void addResourceErrors(final Set<ResponseCode> codes, final OperationDescriptor descriptor) {

        if (descriptor.hasPathId()) {

            codes.add(ResponseCode.problem(NOT_FOUND, "Resource not found"));
        }
    }

    private static void addConflictApplicable(final Set<ResponseCode> codes, final OperationDescriptor descriptor) {

        if (isConflictApplicable(descriptor.kind())) {

            codes.add(ResponseCode.problem(CONFLICT, "Conflicting state (e.g. unique-constraint violation)"));
        }
    }

    private static
        void addSemanticallyValidatable(final Set<ResponseCode> codes, final OperationDescriptor descriptor) {

        if (isSemanticallyValidatable(descriptor.kind())) {

            codes.add(ResponseCode.problem(UNPROCESSABLE_ENTITY, "Semantically invalid request"));
        }
    }

    private static void addPreconditionErrors(final Set<ResponseCode> codes, final OperationDescriptor descriptor) {

        if (descriptor.hasEtagSupport() && descriptor.kind().isWrite()) {

            codes.add(ResponseCode.problem(PRECONDITION_FAILED, "Conditional request precondition failed"));
        }
    }

    private static void addMediaErrors(final Set<ResponseCode> codes, final OperationDescriptor descriptor) {

        if (descriptor.kind().acceptsRequestBody()) {

            codes.add(ResponseCode.problem(UNSUPPORTED_MEDIA_TYPE, "Unsupported media type"));
        }
    }

    private static
        void addImmutableMethodNotAllowed(final Set<ResponseCode> codes, final OperationDescriptor descriptor) {

        if (descriptor.immutableEntity() && descriptor.kind().isWrite()) {

            codes.add(ResponseCode.problem(METHOD_NOT_ALLOWED, "Method not allowed on immutable entity"));
        }
    }

    @SuppressWarnings("PMD.CyclomaticComplexity")
    private static boolean isConflictApplicable(final OperationKind kind) {

        return switch (kind) {

            case SAVE, UPDATE, PATCH, SAVE_ALL, UPDATE_ALL, PATCH_ALL, UPDATE_FILTERED, PATCH_FILTERED -> true;
            case FIND_BY_ID, FIND_ALL, COUNT, AGGREGATE, DELETE_BY_ID, DELETE_ALL_BY_ID, DELETE_FILTERED -> false;
        };
    }

    @SuppressWarnings("PMD.CyclomaticComplexity")
    private static boolean isSemanticallyValidatable(final OperationKind kind) {

        return switch (kind) {

            case SAVE, UPDATE, PATCH -> true;
            case FIND_BY_ID, FIND_ALL, COUNT, AGGREGATE, DELETE_BY_ID, SAVE_ALL, UPDATE_ALL, PATCH_ALL,
                DELETE_ALL_BY_ID, UPDATE_FILTERED, PATCH_FILTERED, DELETE_FILTERED -> false;
        };
    }
}
