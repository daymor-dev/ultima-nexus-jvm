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
 * Thrown when a principal attempts to write a row belonging to another subject,
 * or a shared row they hold no role to write.
 *
 * <p>
 * Carries the fixed error code {@code "row_ownership_violation"} and resolves
 * to HTTP 403 Forbidden via the web-exception mapping. The entity is named; the
 * row's actual owner is not, because telling a caller whose row they just
 * failed to reach is itself a disclosure.
 * </p>
 *
 * <p>
 * Reads do not throw: an owned entity's queries narrow to the rows in scope, so
 * a row belonging to someone else is simply absent, and a lookup by id answers
 * {@code 404} exactly as it would for an id that never existed. Distinguishing
 * "not yours" from "not there" on a read would let a caller enumerate rows they
 * cannot see.
 * </p>
 *
 * {@snippet :
 *
 * if (!scope.mayWriteShared() && model.account() == null) {
 *
 *     throw new RowOwnershipViolationException("Tag");
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    BaseException
 * @since  0.9.0
 */
public class RowOwnershipViolationException extends BaseException {

    /** The fixed error code returned to the client. */
    public static final String ROW_OWNERSHIP_VIOLATION_CODE = "row_ownership_violation";

    @Serial
    private static final long serialVersionUID = 4791320866153048871L;

    /**
     * Constructs a new exception naming the entity whose row was refused.
     *
     * @param entityName the entity the refused row belongs to.
     */
    public RowOwnershipViolationException(final String entityName) {

        this(entityName, null);
    }

    /**
     * Constructs a new exception naming the entity and its underlying cause.
     *
     * @param entityName the entity the refused row belongs to.
     * @param cause      the underlying cause.
     */
    public RowOwnershipViolationException(final String entityName, @Nullable final Throwable cause) {

        super(ROW_OWNERSHIP_VIOLATION_CODE, "A '" + entityName + "' row cannot be written by the current principal",
            cause);
    }
}
