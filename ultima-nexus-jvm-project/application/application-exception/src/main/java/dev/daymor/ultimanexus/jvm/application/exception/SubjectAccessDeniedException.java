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
 * Thrown when a signed-in caller asks for a data subject's export or erasure and is neither that subject nor holds
 * a role the application granted for such requests.
 *
 * <p>
 * Carries the fixed error code {@code "subject_access_denied"} and resolves to HTTP 403 Forbidden via the
 * web-exception mapping. The message names neither the subject nor the roles that would have admitted the caller:
 * telling a refused caller which roles open the door is a disclosure of its own, and echoing the subject would
 * confirm that a person with that identifier exists.
 * </p>
 *
 * {@snippet :
 *
 * if (access == SubjectAccess.FORBIDDEN) {
 *
 *     throw new SubjectAccessDeniedException();
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    SubjectAuthenticationRequiredException
 * @see    BaseException
 * @since  0.9.0
 */
public class SubjectAccessDeniedException extends BaseException {

    /** The fixed error code returned to the client. */
    public static final String SUBJECT_ACCESS_DENIED_CODE = "subject_access_denied";

    @Serial
    private static final long serialVersionUID = 6204113987402217751L;

    /** Constructs the exception; the message is fixed and discloses nothing about the subject. */
    public SubjectAccessDeniedException() {

        super(SUBJECT_ACCESS_DENIED_CODE, "The current principal may not access this data subject's privacy data");
    }
}
