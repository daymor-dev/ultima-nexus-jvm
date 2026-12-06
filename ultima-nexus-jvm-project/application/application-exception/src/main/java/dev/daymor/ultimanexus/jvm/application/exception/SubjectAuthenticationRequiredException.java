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
 * Thrown when nobody is signed in to a request for a data subject's export or erasure.
 *
 * <p>
 * Carries the fixed error code {@code "subject_authentication_required"} and resolves to HTTP 401 Unauthorized via
 * the web-exception mapping. It exists next to {@link SubjectAccessDeniedException} because the two answers differ for
 * the caller: an anonymous request can fix itself by signing in, a signed-in one cannot. The privacy routes refuse by
 * default, so this is also what an application with no security configured at all answers rather than serving the
 * data to everyone.
 * </p>
 *
 * {@snippet :
 *
 * if (access == SubjectAccess.UNAUTHENTICATED) {
 *
 *     throw new SubjectAuthenticationRequiredException();
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    SubjectAccessDeniedException
 * @see    BaseException
 * @since  0.9.0
 */
public class SubjectAuthenticationRequiredException extends BaseException {

    /** The fixed error code returned to the client. */
    public static final String SUBJECT_AUTH_REQUIRED_CODE = "subject_authentication_required";

    @Serial
    private static final long serialVersionUID = 3418870266410099132L;

    /** Constructs the exception; the message is fixed. */
    public SubjectAuthenticationRequiredException() {

        super(SUBJECT_AUTH_REQUIRED_CODE, "Authentication is required to access a data subject's privacy data");
    }
}
