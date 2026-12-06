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
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Optional;
import java.util.Set;

/**
 * Thrown when a tenant-scoped row is read or written and no tenant is bound to the current unit of work.
 *
 * <p>
 * Carries the fixed error code {@code "tenant_required"} and resolves to HTTP 400 Bad Request through the
 * web-exception mapping (GraphQL {@code BAD_REQUEST}, gRPC {@code INVALID_ARGUMENT}): the request did not name
 * the tenant it acts for, which the caller can fix. A store that confines its rows by an explicit tenant
 * predicate raises it instead of running the statement without one, so a missing tenant never widens a read
 * to every tenant's rows (the fail-closed rule of the OWASP Multi-Tenant Security Cheat Sheet).
 * </p>
 *
 * <p>
 * It is raised from inside the persistence infrastructure too: Hibernate asks for the tenant when a session opens,
 * which a transaction manager does while beginning a transaction and reports wrapped in its own exception. Every
 * transport finds it with {@link #foundIn(Throwable)} so a missing tenant answers the same whoever opened the
 * session.
 * </p>
 *
 * {@snippet :
 *
 * String tenant = tenantContext.getCurrentTenantId();
 *
 * if (tenant == null) {
 *
 *     throw new TenantRequiredException();
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    BaseException
 * @since  0.9.0
 */
public class TenantRequiredException extends BaseException {

    /** The fixed error code returned to the client. */
    public static final String TENANT_REQUIRED_CODE = "tenant_required";

    @Serial
    private static final long serialVersionUID = -3402264951178203165L;

    /** Constructs the exception; the message is fixed. */
    public TenantRequiredException() {

        super(TENANT_REQUIRED_CODE, "The request names no tenant, and the data it reaches belongs to one");
    }

    /**
     * Constructs the exception for a request naming a tenant the store cannot serve, with its own message.
     *
     * <p>
     * The code stays {@code "tenant_required"}: the caller fixes the request by naming a tenant the application
     * serves, whatever the reason the named one was refused, and every transport already answers it.
     * </p>
     *
     * @param message what is wrong with the tenant the request named; carries no secret.
     */
    protected TenantRequiredException(final String message) {

        super(TENANT_REQUIRED_CODE, message);
    }

    /**
     * Finds the missing tenant that caused {@code failure}: the failure itself, or the first of its causes.
     *
     * {@snippet :
     *
     * TenantRequiredException.foundIn(failure).ifPresent(missing -> respondBadRequest(missing.getCode()));
     * }
     *
     * @param  failure the failure a transport is about to answer.
     * @return         the missing tenant along its cause chain, or empty when the failure has another reason.
     */
    public static Optional<TenantRequiredException> foundIn(final Throwable failure) {

        final Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());

        for (Throwable cause = failure; cause != null && seen.add(cause); cause = cause.getCause()) {

            if (cause instanceof final TenantRequiredException missing) {

                return Optional.of(missing);
            }
        }
        return Optional.empty();
    }
}
