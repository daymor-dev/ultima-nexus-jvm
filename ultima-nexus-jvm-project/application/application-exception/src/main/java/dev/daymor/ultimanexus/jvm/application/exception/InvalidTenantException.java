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

/**
 * Thrown when the tenant a request names cannot select a tenant's own database schema.
 *
 * <p>
 * Under the {@code SCHEMA} strategy the tenant identifier becomes a schema name, so an identifier that is not a plain
 * name, or that names a schema every tenant shares ({@code public}, {@code information_schema}, {@code pg_*}, the
 * application's default schema), is refused before any connection is routed: a caller choosing its tenant with a
 * header must never reach shared data. It is a {@link TenantRequiredException}, so every transport answers it as the
 * same bad request ({@code 400}, code {@code tenant_required}, GraphQL {@code BAD_REQUEST}, gRPC
 * {@code INVALID_ARGUMENT}); its message never echoes the identifier.
 * </p>
 *
 * {@snippet :
 *
 * throw new InvalidTenantException("The tenant is not a valid schema name");
 * }
 *
 * @author Malcolm Rozé
 * @see    TenantRequiredException
 * @since  0.9.0
 */
public class InvalidTenantException extends TenantRequiredException {

    @Serial
    private static final long serialVersionUID = 7390216620413365201L;

    /**
     * Constructs the exception.
     *
     * @param message what is wrong with the tenant; must not repeat the identifier a caller chose.
     */
    public InvalidTenantException(final String message) {

        super(message);
    }
}
