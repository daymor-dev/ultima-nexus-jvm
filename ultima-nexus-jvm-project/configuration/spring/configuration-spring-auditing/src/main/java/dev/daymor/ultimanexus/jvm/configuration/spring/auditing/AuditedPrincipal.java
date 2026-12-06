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

package dev.daymor.ultimanexus.jvm.configuration.spring.auditing;

import org.jspecify.annotations.Nullable;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;

/**
 * Decides which authentications the audit columns record, for the blocking and the reactive auditor alike.
 *
 * <p>
 * Only an authenticated, non-anonymous principal is an author: an anonymous caller is nobody, and a placeholder
 * written in its place would pass for a real author.
 * </p>
 *
 * {@snippet :
 *
 * boolean records = AuditedPrincipal.records(SecurityContextHolder.getContext().getAuthentication());
 * }
 *
 * @author Malcolm Rozé
 * @see    SpringSecurityAuditorAware
 * @see    SpringSecurityReactiveAuditorAware
 * @since  0.9.0
 */
final class AuditedPrincipal {

    private AuditedPrincipal() {

        // Not instantiable
    }

    /**
     * Returns whether the authentication names an author.
     *
     * @param  authentication the authentication, or {@code null} when there is none.
     * @return                {@code true} when it is authenticated and not anonymous.
     */
    static boolean records(final @Nullable Authentication authentication) {

        return authentication != null
            && authentication.isAuthenticated()
            && !(authentication instanceof AnonymousAuthenticationToken);
    }
}
