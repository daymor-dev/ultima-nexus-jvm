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

package dev.daymor.ultimanexus.jvm.application.exception;

import java.io.Serial;

import org.jspecify.annotations.Nullable;

/**
 * Thrown when an authenticated principal explicitly requests a
 * {@code @RestrictedField} they are not authorised to read.
 *
 * <p>
 * Carries the fixed error code {@code "restricted_field_read"}
 * and resolves to HTTP 403 Forbidden via the web-exception
 * mapping. The offending field name is included verbatim in the
 * message so the client can correct the offending request.
 * </p>
 *
 * <p>
 * The exception fires from the on-the-fly projection path
 * ({@code ?fields=}) when the requested field set explicitly
 * names a {@code @RestrictedField(onRead = true)} component the
 * current principal lacks the role to read. The serializer-side
 * read mask still applies to non-on-the-fly paths (regular DTO
 * responses go through Jackson / DSL-JSON modifiers that consult
 * the configured {@code MaskStrategy} silently); the on-the-fly
 * path is the explicit-ask surface where masking would be a silent
 * data drop, so the framework rejects the request instead.
 * </p>
 *
 * {@snippet :
 *
 * if (!fieldAuthorizer.canRead(null, "salary", Set.of("USER"))) {
 *
 *     throw new RestrictedFieldReadException("salary");
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    BaseException
 * @see    RestrictedFieldWriteException
 * @since  0.9.0
 */
public class RestrictedFieldReadException extends BaseException {

    /** The fixed error code returned to the client. */
    public static final String RESTRICTED_FIELD_READ_CODE = "restricted_field_read";

    @Serial
    private static final long serialVersionUID = 1857423129831749502L;

    /**
     * Constructs a new exception naming the offending field.
     *
     * @param fieldName the {@code @RestrictedField}-annotated
     *                  component the principal lacked the role to
     *                  read
     */
    public RestrictedFieldReadException(final String fieldName) {

        this(fieldName, null);
    }

    /**
     * Constructs a new exception naming the offending field and
     * its underlying cause.
     *
     * @param fieldName the {@code @RestrictedField}-annotated
     *                  component the principal lacked the role to
     *                  read
     * @param cause     the underlying cause
     */
    public RestrictedFieldReadException(final String fieldName, @Nullable final Throwable cause) {

        super(RESTRICTED_FIELD_READ_CODE, "Field '" + fieldName + "' cannot be read by the current principal", cause);
    }
}
