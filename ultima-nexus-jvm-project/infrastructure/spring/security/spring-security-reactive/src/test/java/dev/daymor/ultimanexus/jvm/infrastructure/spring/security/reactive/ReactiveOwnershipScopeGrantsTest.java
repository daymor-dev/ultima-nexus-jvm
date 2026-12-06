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

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import reactor.core.publisher.Flux;
import reactor.util.context.Context;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy.ReadGrant;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveGrantLookup;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests that {@link ReactiveOwnershipScopeSource} adds the rows other subjects granted the caller to the scope it
 * resolves, on every resolution.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveOwnershipScopeGrantsTest {

    /** The text {@code owner}, which several cases share. */
    private static final String OWNER = "owner";

    /** The signed-in caller. */
    private static final String BOB = "bob";

    /** The grant the policy under test declares. */
    private static final ReadGrant GRANT
        = new ReadGrant("com.acme.PlaylistShareEntity", "playlistId", "invitee", "status", List.of("ACCEPTED"));

    /** A policy whose rows are readable through the grant. */
    private static final OwnershipPolicy POLICY
        = OwnershipPolicy.direct(OWNER, OWNER, List.of(), false, "").withGrants(List.of(GRANT));

    @Test
    void shouldAddTheGrantedRowsToTheCallersScope() {

        final List<Object> asked = new ArrayList<>();
        final ReactiveGrantLookup lookup = (grant, subject) -> {

            asked.add(subject);
            return ReactorFlow.toFlow(Flux.just("p1", "p2", "p1"));
        };
        final ReactiveOwnershipScopeSource source = new ReactiveOwnershipScopeSource(() -> lookup);

        final OwnershipScope scope = source.scopeFor(POLICY).contextWrite(signedInAsBob()).block();

        assertThat(scope).isNotNull();
        assertThat(scope.owner()).isEqualTo(BOB);
        assertThat(scope.grantedIds()).containsExactly("p1", "p2");
        assertThat(asked).containsExactly(BOB);
    }

    @Test
    void shouldAskTheLookupOnEveryResolutionSoOneRevokedGrantStopsOpeningTheRow() {

        final List<List<Object>> answers = new ArrayList<>(List.of(List.of("p1"), List.of()));
        final ReactiveGrantLookup lookup = (grant, subject) -> ReactorFlow.toFlow(Flux.fromIterable(answers.remove(0)));
        final ReactiveOwnershipScopeSource source = new ReactiveOwnershipScopeSource(() -> lookup);

        final OwnershipScope first = source.scopeFor(POLICY).contextWrite(signedInAsBob()).block();
        final OwnershipScope second = source.scopeFor(POLICY).contextWrite(signedInAsBob()).block();

        assertThat(first.grantedIds()).containsExactly("p1");
        assertThat(second.grantedIds()).isEmpty();
    }

    @Test
    void shouldNotAskTheLookupForOnePolicyWithoutGrants() {

        final ReactiveGrantLookup lookup = (grant, subject) -> {

            throw new AssertionError("no grant was declared");
        };
        final ReactiveOwnershipScopeSource source = new ReactiveOwnershipScopeSource(() -> lookup);
        final OwnershipPolicy plain = OwnershipPolicy.direct(OWNER, OWNER, List.of(), false, "");

        final OwnershipScope scope = source.scopeFor(plain).contextWrite(signedInAsBob()).block();

        assertThat(scope.grantedIds()).isEmpty();
    }

    @Test
    void shouldRefuseToResolveWhenGrantsAreDeclaredButNoLookupExists() {

        final ReactiveOwnershipScopeSource source = new ReactiveOwnershipScopeSource();

        assertThatThrownBy(() -> source.scopeFor(POLICY).contextWrite(signedInAsBob()).block())
            .isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("ReactiveGrantLookup");
    }

    @Test
    void shouldNotGrantAnythingToAnAnonymousCaller() {

        final ReactiveGrantLookup lookup = (grant, subject) -> {

            throw new AssertionError("nobody is signed in");
        };
        final ReactiveOwnershipScopeSource source = new ReactiveOwnershipScopeSource(() -> lookup);

        assertThat(source.scopeFor(POLICY).block())
            .isEqualTo(OwnershipPolicy.direct(OWNER, OWNER, List.of(), false, "").anonymousScope());
    }

    private static Context signedInAsBob() {

        return ReactiveSecurityContextHolder
            .withAuthentication(new TestingAuthenticationToken(BOB, "n/a", "ROLE_LISTENER"));
    }
}
