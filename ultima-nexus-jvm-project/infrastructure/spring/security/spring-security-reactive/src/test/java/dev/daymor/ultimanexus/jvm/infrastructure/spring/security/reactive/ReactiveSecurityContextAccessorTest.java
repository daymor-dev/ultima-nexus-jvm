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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.security.reactive;

import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import reactor.core.publisher.Hooks;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveSecurityContextAccessor}.
 *
 * <p>
 * Every test reads the principal from inside a reactive pipeline <em>after a
 * scheduler hop</em>. That is not incidental: on the subscribing thread a
 * thread-local read can succeed by accident, so a same-thread test would pass
 * against the servlet accessor too and prove nothing about the reactive stack.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveSecurityContextAccessorTest {

    /** The name of the user the authenticated tests act as. */
    private static final String USER = "malcolm";

    /** The role that user carries. */
    private static final String GRANTED_ROLE = "ADMIN";

    /** A role nobody in these tests carries. */
    private static final String UNGRANTED_ROLE = "SUPERUSER";

    /** A signed-in user carrying one role. */
    private static final Authentication SIGNED_IN = new TestingAuthenticationToken(USER, "n/a", "ROLE_" + GRANTED_ROLE);

    /** The accessor under test. */
    private final SecurityContextAccessor accessor = new ReactiveSecurityContextAccessor();

    // Reactor moves the security context onto the operator's thread only with this hook on; it is
    // what the reactive wiring enables in a running application.
    @BeforeAll
    static void enablePropagation() {

        Hooks.enableAutomaticContextPropagation();
    }

    private <T> T readAfterThreadHop(final Supplier<T> read, final @Nullable Authentication authentication) {

        final Mono<T> hopped = Mono.fromSupplier(read).subscribeOn(Schedulers.boundedElastic());

        if (authentication == null) {

            return hopped.block();
        }
        return hopped.contextWrite(ReactiveSecurityContextHolder.withAuthentication(authentication)).block();
    }

    @Test
    void shouldResolveThePrincipalWhenTheRequestIsAuthenticated() {

        final Optional<Principal> principal = readAfterThreadHop(accessor::currentPrincipal, SIGNED_IN);

        assertThat(principal).isPresent().get().extracting(Principal::name).isEqualTo(USER);
    }

    @Test
    void shouldReportNoPrincipalWhenNothingIsBound() {

        assertThat(readAfterThreadHop(accessor::currentPrincipal, null)).isEmpty();
    }

    @Test
    void shouldStripTheRolePrefixSoApplicationsWorkInPlainRoleNames() {

        assertThat(readAfterThreadHop(accessor::currentRoles, SIGNED_IN)).containsExactly(GRANTED_ROLE);
    }

    @Test
    void shouldConfirmTheGrantedRole() {

        assertThat(readAfterThreadHop(() -> accessor.hasRole(GRANTED_ROLE), SIGNED_IN)).isTrue();
    }

    @Test
    void shouldRefuseTheRoleThePrincipalDoesNotCarry() {

        assertThat(readAfterThreadHop(() -> accessor.hasRole(UNGRANTED_ROLE), SIGNED_IN)).isFalse();
    }

    // An anonymous token reports isAuthenticated() == true, so treating it as a principal would
    // hand every public endpoint a user named "anonymousUser".
    @Test
    void shouldTreatTheAnonymousTokenAsNobody() {

        final Authentication anonymous = new AnonymousAuthenticationToken("key", "anonymousUser",
            AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS"));

        assertThat(readAfterThreadHop(accessor::currentPrincipal, anonymous)).isEmpty();
    }

    @Test
    void shouldReportNoRolesWhenNobodyIsActing() {

        assertThat(readAfterThreadHop(accessor::currentRoles, null)).isEqualTo(Set.of());
    }

    // Outside any reactive pipeline there is no context to read, and the accessor must say so
    // rather than fail: a scheduled job calling into shared code is not an error.
    @Test
    void shouldReportNoPrincipalOffTheReactivePath() {

        assertThat(accessor.currentPrincipal()).isEmpty();
    }

    @Test
    void shouldReportThatPropagationIsEnabled() {

        assertThat(ReactiveSecurityContextAccessor.hasAutomaticContextPropagation()).isTrue();
    }
}
