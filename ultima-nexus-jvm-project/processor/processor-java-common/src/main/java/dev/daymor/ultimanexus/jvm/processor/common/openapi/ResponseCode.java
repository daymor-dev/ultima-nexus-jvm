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

import java.util.Comparator;
import java.util.Objects;

/**
 * One entry in the response-code matrix the framework attaches to
 * every generated controller method via Swagger
 * {@code @ApiResponses}. Carries the numeric HTTP status, a human
 * description ready for the OpenAPI spec, and the JSON schema name
 * of the body. The body schema is named, not typed, so the
 * vendor-neutral {@code processor-java-common} module never imports
 * a Spring {@code ProblemDetail} class.
 *
 * <p>
 * Two well-known schema names are provided as constants for the
 * common cases: {@link #SCHEMA_PROBLEM_DETAIL} for the RFC 9457
 * problem-detail body and {@link #SCHEMA_NONE} for responses with no
 * body (typically {@code 204 No Content}).
 * </p>
 *
 * @param  status      the HTTP status code (100-599).
 * @param  description a short human description suitable for the
 *                     OpenAPI spec.
 * @param  schemaName  the JSON schema name of the response body, or
 *                     {@link #SCHEMA_NONE} when the body is empty.
 * @author             Malcolm Rozé
 * @see                ResponseCodeRegistry
 * @since              0.9.0
 */
public record ResponseCode(int status, String description, String schemaName) {

    /** Marker for response codes that carry no body. */
    public static final String SCHEMA_NONE = "";

    /**
     * Logical schema-name token for an RFC 9457 problem-detail
     * body. Backend-specific OpenAPI weaves resolve this token to a
     * concrete type (e.g. Spring Framework's
     * {@code org.springframework.http.ProblemDetail}) when emitting
     * the {@code @Schema} reference. The vendor-neutral common
     * module deliberately does not name the resolved class.
     */
    public static final String SCHEMA_PROBLEM_DETAIL = "problem-detail";

    /**
     * Logical schema-name token for the framework's {@code BulkResult}
     * envelope (the per-item-indexed outcome envelope every bulk and
     * filtered-bulk endpoint returns when partial success is
     * possible). Backend-specific OpenAPI weaves resolve this token
     * to the concrete framework type
     * {@code dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult}.
     */
    public static final String SCHEMA_BULK_RESULT = "bulk-result";

    /** Ordering by ascending HTTP status. */
    public static final Comparator<ResponseCode> BY_STATUS = Comparator.comparingInt(ResponseCode::status);

    /** RFC 7232 §4.1 {@code 304 Not Modified} status code. */
    private static final int NOT_MODIFIED = 304;

    /** Smallest valid HTTP status code per RFC 9110 §15. */
    private static final int MIN_STATUS = 100;

    /** Largest valid HTTP status code per RFC 9110 §15. */
    private static final int MAX_STATUS = 599;

    /**
     * Compact canonical constructor enforcing non-null + non-empty
     * description, non-null schema name (use {@link #SCHEMA_NONE} for
     * bodyless responses), and a valid HTTP status range (100-599
     * per RFC 9110 §15).
     *
     * @param status      the HTTP status code; must be in [100, 599].
     * @param description a short human description; must be non-blank.
     * @param schemaName  the JSON schema name; may be empty
     *                    ({@link #SCHEMA_NONE}) but must not be null.
     */
    public ResponseCode {

        Objects.requireNonNull(description, "description");
        Objects.requireNonNull(schemaName, "schemaName");

        if (description.isBlank()) {

            throw new IllegalArgumentException("description must not be blank");
        }

        if (status < MIN_STATUS || status > MAX_STATUS) {

            throw new IllegalArgumentException(
                "status out of range [" + MIN_STATUS + "," + MAX_STATUS + "]: " + status);
        }
    }

    /**
     * Convenience factory for a {@code ProblemDetail}-bodied response.
     *
     * @param  status      the HTTP status code.
     * @param  description a short human description.
     * @return             a response code carrying the RFC 9457
     *                     problem-detail body schema.
     */
    public static ResponseCode problem(final int status, final String description) {

        return new ResponseCode(status, description, SCHEMA_PROBLEM_DETAIL);
    }

    /**
     * Convenience factory for a {@code BulkResult}-bodied response
     * (typically {@code 207 Multi-Status} on bulk and filtered-bulk
     * endpoints).
     *
     * @param  status      the HTTP status code.
     * @param  description a short human description.
     * @return             a response code carrying the framework's
     *                     {@code BulkResult} envelope schema.
     */
    public static ResponseCode bulkResult(final int status, final String description) {

        return new ResponseCode(status, description, SCHEMA_BULK_RESULT);
    }

    /**
     * Convenience factory for a bodyless response (typically
     * {@code 204 No Content}).
     *
     * @param  status      the HTTP status code.
     * @param  description a short human description.
     * @return             a response code carrying no body schema.
     */
    public static ResponseCode bodyless(final int status, final String description) {

        return new ResponseCode(status, description, SCHEMA_NONE);
    }

    /**
     * Convenience factory for the RFC 7232 {@code 304 Not Modified}
     * response returned by a conditional {@code GET} whose
     * {@code If-None-Match} or {@code If-Modified-Since} precondition
     * matched the resource's current validator. Always bodyless per
     * RFC 7232 §4.1.
     *
     * @return a response code for {@code 304 Not Modified}.
     */
    public static ResponseCode notModified() {

        return bodyless(NOT_MODIFIED, "Resource not modified since the supplied validator");
    }

    /**
     * Returns {@code true} when the body is empty (typically
     * {@code 204 No Content}).
     *
     * @return {@code true} when {@link #schemaName()} equals
     *         {@link #SCHEMA_NONE}.
     */
    public boolean isBodyless() {

        return SCHEMA_NONE.equals(schemaName);
    }
}
