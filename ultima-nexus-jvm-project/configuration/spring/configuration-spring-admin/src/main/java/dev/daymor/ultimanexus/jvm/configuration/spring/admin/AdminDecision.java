/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.configuration.spring.admin;

import org.jspecify.annotations.Nullable;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

/**
 * Whether the caller of an operator route may proceed.
 *
 * <p>
 * Decided from the {@link Authentication} alone, without method security, so the routes need no proxy and no
 * expression: no caller is {@link #UNAUTHENTICATED}, a caller without the authority is {@link #FORBIDDEN}.
 * </p>
 *
 * {@snippet :
 *
 * AdminDecision decision = AdminDecision.of(authentication, "ROLE_OPERATOR");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum AdminDecision {

    /** The caller holds the authority. */
    ALLOWED,

    /** Nobody is signed in. */
    UNAUTHENTICATED,

    /** A caller is signed in but lacks the authority. */
    FORBIDDEN;

    /**
     * Decides for a caller.
     *
     * @param  caller    the authentication, or {@code null} when there is none.
     * @param  authority the authority the route group requires.
     * @return           the decision.
     */
    public static AdminDecision of(final @Nullable Authentication caller, final String authority) {

        if (caller == null || !caller.isAuthenticated() || caller instanceof AnonymousAuthenticationToken) {

            return UNAUTHENTICATED;
        }

        for (final GrantedAuthority granted: caller.getAuthorities()) {

            if (authority.equals(granted.getAuthority())) {

                return ALLOWED;
            }
        }
        return FORBIDDEN;
    }
}
