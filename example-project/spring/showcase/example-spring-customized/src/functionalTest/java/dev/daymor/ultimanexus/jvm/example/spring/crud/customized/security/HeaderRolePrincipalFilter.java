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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Test-only servlet filter that establishes a Spring Security
 * {@code SecurityContext} from an {@code X-Test-Role} HTTP request
 * header, so functional tests can exercise role-gated endpoints
 * without configuring an HTTP-level authentication mechanism (JWT,
 * basic auth, sessions).
 *
 * <p>
 * The header is a comma-separated list of role names; each name is
 * prefixed with {@code ROLE_} before being granted, matching
 * Spring Security's {@code hasRole(...)} contract. When the header
 * is absent the filter is a no-op — the request reaches the
 * security filter chain as anonymous and falls through to
 * {@code anyRequest().authenticated()} for a 401.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class HeaderRolePrincipalFilter extends OncePerRequestFilter {

    /** Header carrying the comma-separated role list. */
    static final String ROLES_HEADER = "X-Test-Role";

    /** Username surfaced on the synthetic principal. */
    private static final String TEST_USER = "test-user";

    @Override
    @SuppressWarnings("checkstyle:RightCurly")
    protected void doFilterInternal(
        final HttpServletRequest request, final HttpServletResponse response, final FilterChain chain)
        throws ServletException, IOException {

        final String header = request.getHeader(ROLES_HEADER);

        if (header != null && !header.isBlank()) {

            final List<SimpleGrantedAuthority> authorities = Arrays.stream(header.split(","))
                .map(String::trim)
                .filter(role -> !role.isBlank())
                .map(role -> new SimpleGrantedAuthority("ROLE_" + role))
                .toList();
            final UsernamePasswordAuthenticationToken auth
                = UsernamePasswordAuthenticationToken.authenticated(TEST_USER, "n/a", authorities);
            final SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(auth);
            SecurityContextHolder.setContext(context);
        }

        try {

            chain.doFilter(request, response);
        } finally {

            SecurityContextHolder.clearContext();
        }
    }
}
