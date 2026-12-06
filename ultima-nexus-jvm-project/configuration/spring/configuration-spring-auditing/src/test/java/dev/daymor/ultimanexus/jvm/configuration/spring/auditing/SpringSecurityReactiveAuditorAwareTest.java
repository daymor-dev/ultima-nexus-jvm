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

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContextImpl;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SpringSecurityReactiveAuditorAware}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SpringSecurityReactiveAuditorAwareTest {

    /** The principal name used across authenticated-user tests. */
    private static final String PRINCIPAL_NAME = "alice@example.com";

    /** System under test. */
    private final SpringSecurityReactiveAuditorAware auditorAware = new SpringSecurityReactiveAuditorAware();

    @Test
    void shouldReturnPrincipalNameWhenTheReactorContextHoldsAnAuthenticatedPrincipal() {

        final Authentication token = UsernamePasswordAuthenticationToken.authenticated(PRINCIPAL_NAME, null,
            List.of(new SimpleGrantedAuthority("ROLE_USER")));

        assertThat(inContextOf(token)).isEqualTo(PRINCIPAL_NAME);
    }

    @Test
    void shouldReturnEmptyWhenTheReactorContextHoldsNoSecurityContext() {

        assertThat(auditorAware.getCurrentAuditor().block()).isNull();
    }

    @Test
    void shouldReturnEmptyWhenTheSecurityContextHoldsNoAuthentication() {

        final Mono<String> auditor = auditorAware.getCurrentAuditor()
            .contextWrite(ReactiveSecurityContextHolder.withSecurityContext(Mono.just(new SecurityContextImpl())));

        assertThat(auditor.block()).isNull();
    }

    @Test
    void shouldReturnEmptyWhenAuthenticationIsAnonymous() {

        final Authentication anonymous = new AnonymousAuthenticationToken("anonymousKey", "anonymousUser",
            List.of(new SimpleGrantedAuthority("ROLE_ANONYMOUS")));

        assertThat(inContextOf(anonymous)).isNull();
    }

    @Test
    void shouldReturnEmptyWhenAuthenticationIsNotAuthenticated() {

        assertThat(inContextOf(UsernamePasswordAuthenticationToken.unauthenticated(PRINCIPAL_NAME, null))).isNull();
    }

    @Test
    void shouldReadThePrincipalOfTheSubscriptionNotOfTheThread() {

        final Authentication token = UsernamePasswordAuthenticationToken.authenticated(PRINCIPAL_NAME, null, List.of());
        final Mono<String> auditor = Mono.defer(auditorAware::getCurrentAuditor)
            .subscribeOn(Schedulers.boundedElastic())
            .contextWrite(ReactiveSecurityContextHolder.withAuthentication(token));

        assertThat(auditor.block()).isEqualTo(PRINCIPAL_NAME);
    }

    private String inContextOf(final Authentication authentication) {

        return auditorAware.getCurrentAuditor()
            .contextWrite(ReactiveSecurityContextHolder.withAuthentication(authentication))
            .block();
    }
}
