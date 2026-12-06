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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.security.jwt;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.AuthenticationPrincipals;

/**
 * JWT-aware {@link SecurityContextAccessor} that hydrates
 * {@link Principal#claims()} from the bound
 * {@link Jwt} principal when present, and falls back to the
 * vendor-neutral
 * {@code authentication.getName()} resolution otherwise.
 *
 * <p>
 * When the active {@link Authentication}'s principal is a
 * {@link Jwt}, the accessor extracts:
 * </p>
 * <ul>
 * <li>{@code id} — the {@code sub} (subject) claim when present
 * and non-blank; falls back to {@code authentication.getName()};</li>
 * <li>{@code name} — {@code authentication.getName()} (which
 * Spring Security maps to the configured principal-claim, defaulting
 * to {@code sub});</li>
 * <li>{@code roles} — derived from
 * {@link Authentication#getAuthorities()} with the standard
 * {@code "ROLE_"} prefix stripped, mirroring the base accessor;</li>
 * <li>{@code claims} — the full JWT claim set as an
 * insertion-order-preserving immutable {@link Map}.</li>
 * </ul>
 *
 * <p>
 * For non-JWT principals (e.g. {@code UsernamePasswordAuthenticationToken}
 * carrying a {@code String} or {@code UserDetails}), the result
 * matches the base {@code SpringSecurityContextAccessor} exactly —
 * the claim map is empty and {@code id == name ==
 * authentication.getName()}. This makes the JWT accessor a safe
 * superset replacement: applications can register it as their
 * {@code SecurityContextAccessor} bean without losing the
 * non-JWT path.
 * </p>
 *
 * {@snippet :
 *
 * SecurityContextAccessor accessor = new SpringJwtSecurityContextAccessor();
 *
 * // When the active Authentication carries a JWT, claims hydrate:
 * accessor.currentPrincipal().ifPresent(p -> {
 *
 *     String tenant = (String) p.claims().get("tenant_id");
 *     String email = (String) p.claims().get("email");
 * });
 * }
 *
 * @author Malcolm Rozé
 * @see    Jwt
 * @since  0.9.0
 */
public class SpringJwtSecurityContextAccessor implements SecurityContextAccessor {

    /** JWT subject claim name. */
    private static final String SUB_CLAIM = "sub";

    @Override
    public Optional<Principal> currentPrincipal() {

        return AuthenticationPrincipals.toPrincipal(SecurityContextHolder.getContext().getAuthentication(),
            SpringJwtSecurityContextAccessor::claimsOf, SpringJwtSecurityContextAccessor::resolveName);
    }

    @Override
    public boolean hasRole(final String role) {

        return currentPrincipal().map(principal -> principal.hasRole(role)).orElse(false);
    }

    @Override
    public Set<String> currentRoles() {

        return currentPrincipal().map(Principal::roles).orElseGet(Set::of);
    }

    /**
     * The bound token's claims, or empty when the principal is not a JWT.
     *
     * @param  authentication the bound authentication.
     * @return                the token's claims.
     */
    protected static Map<String, Object> claimsOf(final Authentication authentication) {

        return AuthenticationPrincipals.tokenClaims(authentication);
    }

    /**
     * The name to show for the token's holder.
     *
     * <p>
     * A bearer token can identify someone the {@link Authentication} cannot name:
     * the subject then lives only in the {@code sub} claim. Falling through to it
     * keeps a valid token from producing a nameless principal.
     * </p>
     *
     * @param  authentication the bound authentication.
     * @param  claims         the token's claims.
     * @return                the resolved display name.
     */
    protected static String resolveName(final Authentication authentication, final Map<String, Object> claims) {

        final String raw = authentication.getName();

        if (raw != null && !raw.isBlank()) {

            return raw;
        }

        if (claims.get(SUB_CLAIM) instanceof final String sub && !sub.isBlank()) {

            return sub;
        }
        return Objects.toString(authentication.getPrincipal(), "anonymous");
    }
}
