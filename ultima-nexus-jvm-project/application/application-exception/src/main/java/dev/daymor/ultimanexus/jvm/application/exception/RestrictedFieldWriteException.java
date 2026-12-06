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
 * Thrown when an authenticated principal attempts to populate a
 * {@code @RestrictedField} they are not authorised to write.
 *
 * <p>
 * Carries the fixed error code {@code "restricted_field_write"}
 * and resolves to HTTP 403 Forbidden via the web-exception
 * mapping. The field name is included verbatim in the message so
 * the client can correct the offending request body.
 * </p>
 *
 * <p>
 * The exception fires from the request-side write guard generated
 * on the DTO mapper for entities carrying
 * {@code @Secured(fieldAccess = true)} alongside a
 * {@code @RestrictedField(onWrite = true)}-annotated component.
 * Read-side mask hooks do <em>not</em> throw — they consult the
 * field's {@code MaskStrategy} and drop or rewrite the value
 * instead.
 * </p>
 *
 * {@snippet :
 *
 * if (!fieldAuthorizer.canWrite(model, "salary", Set.of("PAYROLL"))) {
 *
 *     throw new RestrictedFieldWriteException("salary");
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    BaseException
 * @since  0.9.0
 */
public class RestrictedFieldWriteException extends BaseException {

    /** The fixed error code returned to the client. */
    public static final String RESTRICTED_FIELD_WRITE_CODE = "restricted_field_write";

    @Serial
    private static final long serialVersionUID = 8137423129831749502L;

    /**
     * Constructs a new exception naming the offending field.
     *
     * @param fieldName the {@code @RestrictedField}-annotated
     *                  component the principal lacked the role to
     *                  write
     */
    public RestrictedFieldWriteException(final String fieldName) {

        this(fieldName, null);
    }

    /**
     * Constructs a new exception naming the offending field and
     * its underlying cause.
     *
     * @param fieldName the {@code @RestrictedField}-annotated
     *                  component the principal lacked the role to
     *                  write
     * @param cause     the underlying cause
     */
    public RestrictedFieldWriteException(final String fieldName, @Nullable final Throwable cause) {

        super(RESTRICTED_FIELD_WRITE_CODE, "Field '" + fieldName + "' cannot be written by the current principal",
            cause);
    }
}
