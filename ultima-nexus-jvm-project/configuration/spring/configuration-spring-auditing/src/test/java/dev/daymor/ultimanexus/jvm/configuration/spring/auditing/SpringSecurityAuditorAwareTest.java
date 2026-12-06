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

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SpringSecurityAuditorAware}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SpringSecurityAuditorAwareTest {

    /** The principal name used across authenticated-user tests. */
    private static final String PRINCIPAL_NAME = "alice@example.com";

    /** Shared key required by {@link AnonymousAuthenticationToken}. */
    private static final String ANONYMOUS_KEY = "anonymousKey";

    /** Shared principal used by the anonymous token. */
    private static final String ANONYMOUS_PRINCIPAL = "anonymousUser";

    /** System under test. */
    private final SpringSecurityAuditorAware auditorAware = new SpringSecurityAuditorAware();

    @AfterEach
    void clearSecurityContext() {

        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldReturnEmptyWhenSecurityContextHasNoAuthentication() {

        final Optional<String> current = auditorAware.getCurrentAuditor();

        assertThat(current).isEmpty();
    }

    @Test
    void shouldReturnPrincipalNameWhenAuthenticated() {

        final UsernamePasswordAuthenticationToken token = UsernamePasswordAuthenticationToken
            .authenticated(PRINCIPAL_NAME, null, List.of(new SimpleGrantedAuthority("ROLE_USER")));
        SecurityContextHolder.getContext().setAuthentication(token);

        final Optional<String> current = auditorAware.getCurrentAuditor();

        assertThat(current).contains(PRINCIPAL_NAME);
    }

    @Test
    void shouldReturnEmptyWhenAuthenticationIsAnonymous() {

        final AnonymousAuthenticationToken anonymous = new AnonymousAuthenticationToken(ANONYMOUS_KEY,
            ANONYMOUS_PRINCIPAL, List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS")));
        SecurityContextHolder.getContext().setAuthentication(anonymous);

        final Optional<String> current = auditorAware.getCurrentAuditor();

        assertThat(current).isEmpty();
    }

    @Test
    void shouldReturnEmptyWhenAuthenticationIsNotAuthenticated() {

        final UsernamePasswordAuthenticationToken unauthenticated
            = UsernamePasswordAuthenticationToken.unauthenticated(PRINCIPAL_NAME, null);
        SecurityContextHolder.getContext().setAuthentication(unauthenticated);

        final Optional<String> current = auditorAware.getCurrentAuditor();

        assertThat(current).isEmpty();
    }
}
