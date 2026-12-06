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
 * Thrown when a read of an owned entity cannot be narrowed to the caller's rows because the entity's ownership scope
 * is not available.
 *
 * <p>
 * Carries the fixed error code {@code "ownership_unavailable"} and resolves to HTTP 503 Service Unavailable via the
 * web-exception mapping. A read that cannot be narrowed is refused rather than served unnarrowed; the answer names the
 * entity and nothing about the cause, which is for the operator's log.
 * </p>
 *
 * {@snippet :
 *
 * throw new OwnershipUnavailableException("Note");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public class OwnershipUnavailableException extends BaseException {

    /** The fixed error code returned to the client. */
    public static final String OWNERSHIP_UNAVAILABLE_CODE = "ownership_unavailable";

    @Serial
    private static final long serialVersionUID = 6204417785510926153L;

    /**
     * Creates the exception for an entity whose ownership scope is unavailable.
     *
     * @param entityName the entity's simple name.
     */
    public OwnershipUnavailableException(final String entityName) {

        super(OWNERSHIP_UNAVAILABLE_CODE,
            "The '" + entityName + "' rows cannot be read for the current principal right now");
    }
}
