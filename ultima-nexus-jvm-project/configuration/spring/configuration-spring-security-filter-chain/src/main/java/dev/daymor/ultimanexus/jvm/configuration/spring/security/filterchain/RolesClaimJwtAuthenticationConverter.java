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

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;

/**
 * Builds a {@link JwtAuthenticationConverter} that reads a list-valued
 * roles claim and grants one {@code ROLE_<role>} authority per entry.
 *
 * <p>
 * The framework's opt-in {@code SecurityFilterChain} authorises
 * requests with {@code hasAnyRole(...)} (the form emitted from
 * {@code @Secured(readRoles = ..., writeRoles = ...)}), which requires
 * {@code ROLE_}-prefixed granted authorities. Spring's default
 * converter instead maps the {@code scope} / {@code scp} claim to
 * {@code SCOPE_} authorities, which would never satisfy those rules.
 * This converter bridges the gap: a token carrying
 * {@code "roles": ["USER", "ADMIN"]} yields {@code ROLE_USER} and
 * {@code ROLE_ADMIN}.
 * </p>
 *
 * <p>
 * Registered as a {@code @ConditionalOnMissingBean} default by
 * {@code SecurityFilterChainAutoConfig}, so applications using a
 * different claim shape simply declare their own
 * {@link JwtAuthenticationConverter} bean.
 * </p>
 *
 * {@snippet :
 *
 * JwtAuthenticationConverter converter = RolesClaimJwtAuthenticationConverter.forClaim("roles");
 * // token { "roles": ["USER"] } -> authority "ROLE_USER"
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class RolesClaimJwtAuthenticationConverter {

    /** Prefix Spring Security's {@code hasRole(...)} expects. */
    private static final String ROLE_PREFIX = "ROLE_";

    private RolesClaimJwtAuthenticationConverter() {

        // Not instantiable
    }

    /**
     * Creates a converter granting {@code ROLE_<role>} authorities
     * from the named list-valued claim.
     *
     * @param  rolesClaim The JWT claim name holding the role list.
     * @return            A configured {@link JwtAuthenticationConverter}.
     */
    public static JwtAuthenticationConverter forClaim(final String rolesClaim) {

        final JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> extractAuthorities(jwt, rolesClaim));
        return converter;
    }

    private static Collection<GrantedAuthority> extractAuthorities(final Jwt jwt, final String rolesClaim) {

        final List<String> roles = jwt.getClaimAsStringList(rolesClaim);

        if (roles == null) {

            return List.of();
        }
        final Collection<GrantedAuthority> authorities = new ArrayList<>(roles.size());

        for (final String role: roles) {

            authorities.add(new SimpleGrantedAuthority(ROLE_PREFIX + role));
        }
        return authorities;
    }
}
