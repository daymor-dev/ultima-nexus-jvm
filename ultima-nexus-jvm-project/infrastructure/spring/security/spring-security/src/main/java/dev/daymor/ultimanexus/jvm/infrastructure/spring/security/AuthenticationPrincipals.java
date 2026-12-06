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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.security;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.Function;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.core.ClaimAccessor;
import org.springframework.util.ClassUtils;

import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.SystemActor;

/**
 * Turns a Spring Security {@link Authentication} into the framework's
 * {@link Principal}.
 *
 * <p>
 * Shared because the mapping is the same wherever the authentication came from,
 * while the place it is <em>read</em> from differs: a servlet request has it on a
 * thread-local, a reactive request on the Reactor context. Keeping one mapper
 * means "who is acting" cannot answer differently per stack — which it did while
 * each accessor carried its own copy of the role-prefix and anonymous-token rules.
 * </p>
 *
 * <p>
 * A principal authenticated by a token (a resource server's JWT or introspected
 * opaque token, an OpenID Connect login) carries the token's validated claims, so
 * a reader of the neutral seam — the claim a tenant is resolved from, for one —
 * sees them whichever accessor the application wires. The system-actor marker is
 * never taken from a token: only the framework's own system-actor authentication
 * sets it.
 * </p>
 *
 * {@snippet :
 *
 * final Optional<Principal> principal = AuthenticationPrincipals.toPrincipal(authentication);
 * }
 *
 * @author Malcolm Rozé
 * @see    Principal
 * @since  0.9.0
 */
public final class AuthenticationPrincipals {

    /** The Spring Security authority prefix stripped from emitted role names. */
    private static final String ROLE_PREFIX = "ROLE_";

    /** Spring Security's literal principal value used by the anonymous-authentication token. */
    private static final String ANONYMOUS_USER = "anonymousUser";

    /** Whether Spring Security's OAuth2 claim types are on the classpath; the module runs without them. */
    private static final boolean TOKEN_CLAIMS_PRESENT
        = ClassUtils.isPresent("org.springframework.security.oauth2.core.ClaimAccessor", null);

    private AuthenticationPrincipals() {

        // Not instantiable
    }

    /**
     * Maps an authentication to a principal, or empty when nobody is acting; a
     * token-authenticated principal carries the token's claims.
     *
     * @param  authentication the bound authentication, possibly {@code null}.
     * @return                the principal, or empty when unauthenticated or anonymous.
     */
    public static Optional<Principal> toPrincipal(final Authentication authentication) {

        return toPrincipal(authentication, AuthenticationPrincipals::tokenClaims);
    }

    /**
     * Maps an authentication to a principal, taking its claims from the supplied
     * extractor.
     *
     * <p>
     * The claim extractor is a parameter rather than an overridable method because
     * claims are the only part of the mapping that varies: a plain authentication
     * has none, a JWT one carries the token's. Naming that difference here keeps
     * the anonymous and role rules single-sourced.
     * </p>
     *
     * @param  authentication the bound authentication, possibly {@code null}.
     * @param  claims         supplies the principal's claims from the authentication.
     * @return                the principal, or empty when unauthenticated or anonymous.
     */
    public static Optional<Principal> toPrincipal(
        final Authentication authentication, final Function<Authentication, Map<String, Object>> claims) {

        return toPrincipal(authentication, claims, (auth, ignored) -> auth.getName());
    }

    /**
     * Maps an authentication to a principal, taking its claims and its display
     * name from the supplied functions.
     *
     * <p>
     * The name is resolvable separately because a bearer token can authenticate
     * someone the authentication itself cannot name: a JWT whose
     * {@code Authentication#getName()} is blank still identifies its subject
     * through the {@code sub} claim. Anonymous and role handling stay here so
     * they cannot diverge per transport.
     * </p>
     *
     * @param  authentication the bound authentication, possibly {@code null}.
     * @param  claims         supplies the principal's claims from the authentication.
     * @param  name           supplies the display name from the authentication and its claims.
     * @return                the principal, or empty when unauthenticated or anonymous.
     */
    public static Optional<Principal> toPrincipal(
        final Authentication authentication, final Function<Authentication, Map<String, Object>> claims,
        final BiFunction<Authentication, Map<String, Object>, String> name) {

        if (authentication == null
            || !authentication.isAuthenticated()
            || ANONYMOUS_USER.equals(authentication.getPrincipal())) {

            return Optional.empty();
        }
        final Map<String, Object> extracted = withActorMarker(authentication, claims.apply(authentication));
        final String resolved = name.apply(authentication, extracted);
        return Optional.of(new Principal(resolved, resolved, roles(authentication), extracted));
    }

    /**
     * The validated claims of the token an authentication was made from, or none
     * when its principal is not a token.
     *
     * <p>
     * A JWT, an introspected opaque token and an OpenID Connect user all expose
     * their claims through Spring Security's {@code ClaimAccessor}; reading that
     * one type covers each of them.
     * </p>
     *
     * {@snippet :
     *
     * final Object tenant = AuthenticationPrincipals.tokenClaims(authentication).get("tenant_id");
     * }
     *
     * @param  authentication the bound authentication.
     * @return                the token's claims in their order, empty when there is no token.
     */
    public static Map<String, Object> tokenClaims(final Authentication authentication) {

        if (!TOKEN_CLAIMS_PRESENT) {

            return Map.of();
        }
        return TokenClaims.of(authentication.getPrincipal());
    }

    /**
     * The authentication's granted roles, with Spring's {@code ROLE_} prefix
     * stripped.
     *
     * @param  authentication the authentication to read authorities from.
     * @return                the role names an application works in terms of.
     */
    public static Set<String> roles(final Authentication authentication) {

        final Set<String> roles = new LinkedHashSet<>();

        for (final GrantedAuthority authority: authentication.getAuthorities()) {

            roles.add(stripRolePrefix(authority.getAuthority()));
        }
        return roles;
    }

    private static
        Map<String, Object> withActorMarker(final Authentication authentication, final Map<String, Object> claims) {

        if (!(authentication instanceof SystemActorAuthentication)) {

            if (!claims.containsKey(SystemActor.CLAIM)) {

                return claims;
            }
            final Map<String, Object> unmarked = new LinkedHashMap<>(claims);
            unmarked.remove(SystemActor.CLAIM);
            return Collections.unmodifiableMap(unmarked);
        }
        final Map<String, Object> marked = new LinkedHashMap<>(claims);
        marked.put(SystemActor.CLAIM, Boolean.TRUE);
        return marked;
    }

    private static String stripRolePrefix(final String authority) {

        if (authority.startsWith(ROLE_PREFIX)) {

            return authority.substring(ROLE_PREFIX.length());
        }
        return authority;
    }

    /** Reads token claims; loaded only once the OAuth2 claim type is known to be present. */
    private static final class TokenClaims {

        static Map<String, Object> of(final Object principal) {

            if (!(principal instanceof final ClaimAccessor token)) {

                return Map.of();
            }
            return Collections.unmodifiableMap(new LinkedHashMap<>(token.getClaims()));
        }
    }
}
