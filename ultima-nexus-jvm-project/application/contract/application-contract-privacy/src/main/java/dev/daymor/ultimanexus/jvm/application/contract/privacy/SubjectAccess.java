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

package dev.daymor.ultimanexus.jvm.application.contract.privacy;

import dev.daymor.ultimanexus.jvm.application.exception.SubjectAccessDeniedException;
import dev.daymor.ultimanexus.jvm.application.exception.SubjectAuthenticationRequiredException;

/**
 * The answer to "may this caller export or erase this data subject".
 *
 * <p>
 * Three outcomes rather than a boolean because the two refusals differ for the caller: an anonymous request can fix
 * itself by signing in, a signed-in one cannot, and answering both with one status either hides the first remedy or
 * invites the second caller to retry.
 * </p>
 *
 * {@snippet :
 *
 * policy.decide(subject, Set.of("ADMIN")).requireAllowed(); // throws unless the caller is the subject or an admin
 * }
 *
 * @author Malcolm Rozé
 * @see    SubjectAccessPolicy
 * @since  0.9.0
 */
public enum SubjectAccess {

    /** The caller may act on the subject. */
    ALLOWED,

    /** Nobody is signed in. */
    UNAUTHENTICATED,

    /** Someone is signed in who is neither the subject nor holds a role admitting them. */
    FORBIDDEN;

    /**
     * Returns normally when access is allowed and otherwise throws the refusal the web layer renders as 401 or 403.
     *
     * @throws SubjectAuthenticationRequiredException when nobody is signed in.
     * @throws SubjectAccessDeniedException           when the caller is signed in but not admitted.
     */
    public void requireAllowed() {

        if (this == UNAUTHENTICATED) {

            throw new SubjectAuthenticationRequiredException();
        }

        if (this == FORBIDDEN) {

            throw new SubjectAccessDeniedException();
        }
    }
}
