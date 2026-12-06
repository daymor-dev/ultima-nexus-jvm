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

import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Reads the configured claim of a JWT principal, for the blocking and the reactive claim auditor alike.
 *
 * <p>
 * Kept apart from the plain auditors so they never load {@link Jwt}, which is on the classpath only with the OAuth2
 * JOSE module.
 * </p>
 *
 * {@snippet :
 *
 * String author = JwtClaimNames.of(authentication, "email");
 * }
 *
 * @author Malcolm Rozé
 * @see    JwtClaimAuditorAware
 * @see    JwtClaimReactiveAuditorAware
 * @since  0.9.0
 */
final class JwtClaimNames {

    private JwtClaimNames() {

        // Not instantiable
    }

    /**
     * Resolves the author of an authentication: the claim of a JWT principal, otherwise the authentication's name.
     *
     * @param  authentication an authentication that names an author.
     * @param  claim          the claim to read.
     * @return                the claim when the principal is a JWT carrying a non-blank text claim of that name,
     *                        otherwise {@link Authentication#getName()}.
     */
    static String of(final Authentication authentication, final String claim) {

        if (authentication.getPrincipal() instanceof final Jwt jwt) {

            final Object value = jwt.getClaim(claim);

            if (value instanceof final String text && !text.isBlank()) {

                return text;
            }
        }
        return authentication.getName();
    }
}
