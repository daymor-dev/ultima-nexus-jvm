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

package dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain;

import java.nio.charset.StandardCharsets;

/**
 * The problem bodies the filter chain answers a refused request with.
 *
 * <p>
 * The chain refuses before any controller runs, so the framework's exception
 * advice never sees the failure and, left alone, the container would answer
 * with an empty {@code 401} or its own error page. These bodies are the same RFC
 * 9457 documents the rest of the framework answers with (see
 * {@code SecurityExceptionHandler}): the title and the {@code code} member carry
 * the same stable identifier, so a client keys on one value whichever layer
 * refused. The details are fixed text that never echoes the exception, because a
 * message such as "Bad credentials" tells an attacker why the sign-in failed.
 * </p>
 *
 * <p>
 * Built from constants rather than a JSON library: nothing here is derived from
 * the request, so there is nothing to escape and no serializer to depend on.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ChainProblems {

    /** The media type of an RFC 9457 document. */
    static final String MEDIA_TYPE = "application/problem+json";

    /** The code, and title, of a refusal for want of a credential. */
    static final String AUTHENTICATION_REQUIRED = "authentication_required";

    /** The code, and title, of a refusal of an authenticated caller. */
    static final String ACCESS_DENIED = "access_denied";

    /** The {@code 401} document. */
    private static final String UNAUTHORIZED_BODY
        = body(401, AUTHENTICATION_REQUIRED, "Authentication is required to access this resource.");

    /** The {@code 403} document. */
    private static final String FORBIDDEN_BODY
        = body(403, ACCESS_DENIED, "The authenticated principal lacks the required authority.");

    private ChainProblems() {

        // Not instantiable
    }

    /**
     * The {@code 401} document.
     *
     * @return The UTF-8 bytes of the body.
     */
    static byte[] authenticationRequired() {

        return UNAUTHORIZED_BODY.getBytes(StandardCharsets.UTF_8);
    }

    /**
     * The {@code 403} document.
     *
     * @return The UTF-8 bytes of the body.
     */
    static byte[] accessDenied() {

        return FORBIDDEN_BODY.getBytes(StandardCharsets.UTF_8);
    }

    private static String body(final int status, final String code, final String detail) {

        return "{\"type\":\"about:blank\",\"title\":\""
            + code
            + "\",\"status\":"
            + status
            + ",\"detail\":\""
            + detail
            + "\",\"code\":\""
            + code
            + "\"}";
    }
}
