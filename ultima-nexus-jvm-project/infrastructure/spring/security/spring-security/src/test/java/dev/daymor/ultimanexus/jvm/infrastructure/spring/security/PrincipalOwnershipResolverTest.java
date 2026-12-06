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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipGrantLookup;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy.ReadGrant;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPreviewRow;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

/**
 * Unit tests for the grant resolution of {@link PrincipalOwnershipResolver}: the granted identifiers are asked on
 * every resolution, a grant nobody answers fails the request, and the refresh a long-lived subscription holds
 * sees a revoked grant.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PrincipalOwnershipResolverTest {

    /** A granted row. */
    private static final String ROW = "row-1";

    /** The owner property. */
    private static final String OWNER = "owner";

    /** The subject. */
    private static final String BOB = "bob";

    /** The grant entity's type. */
    private static final String SHARE = "com.acme.ShareEntity";

    /** The declared grant. */
    private static final ReadGrant GRANT = new ReadGrant(SHARE, "row", "invitee", "status", List.of("ACCEPTED"));

    /** A policy with the grant. */
    private static final OwnershipPolicy POLICY
        = OwnershipPolicy.direct(OWNER, OWNER, List.of(), false, "").withGrants(List.of(GRANT));

    private static SecurityContextAccessor accessorFor(final String name) {

        return new SecurityContextAccessor() {

            @Override
            public Optional<Principal> currentPrincipal() {

                return Optional.of(new Principal(name, name, Set.of(), Map.of()));
            }

            @Override
            public boolean hasRole(final String role) {

                return false;
            }

            @Override
            public Set<String> currentRoles() {

                return Set.of();
            }
        };
    }

    private static OwnershipGrantLookup lookup(final List<Object> granted, final List<Object> asked) {

        return new OwnershipGrantLookup() {

            @Override
            public boolean supports(final ReadGrant grant) {

                return SHARE.equals(grant.entityType());
            }

            @Override
            public List<Object> grantedTargets(final ReadGrant grant, final Object subject) {

                asked.add(subject);
                return granted;
            }

            @Override
            public List<OwnershipPreviewRow> targetFields(final ReadGrant grant, final List<Object> ids) {

                return List.of();
            }
        };
    }

    @Test
    void shouldResolveTheRowsGrantedToTheCallerOnEveryResolution() {

        final List<Object> asked = new ArrayList<>();
        final PrincipalOwnershipResolver resolver
            = new PrincipalOwnershipResolver(accessorFor(BOB), () -> List.of(lookup(List.of(ROW), asked)));

        final OwnershipScope first = resolver.resolve(POLICY);
        resolver.resolve(POLICY);

        assertThat(first.grantedIds()).containsExactly(ROW);
        assertThat(asked).containsExactly(BOB, BOB);
    }

    @Test
    void shouldFailTheRequestWhenNoLookupAnswersForOneGrant() {

        final PrincipalOwnershipResolver resolver = new PrincipalOwnershipResolver(accessorFor(BOB), List::of);

        assertThatIllegalStateException().isThrownBy(() -> resolver.resolve(POLICY)).withMessageContaining(SHARE);
    }

    @Test
    void shouldNotAskAnyLookupForOnePolicyWithoutGrants() {

        final List<Object> asked = new ArrayList<>();
        final PrincipalOwnershipResolver resolver
            = new PrincipalOwnershipResolver(accessorFor(BOB), () -> List.of(lookup(List.of(ROW), asked)));

        final OwnershipScope scope = resolver.resolve(OwnershipPolicy.direct(OWNER, OWNER, List.of(), false, ""));

        assertThat(scope.grantedIds()).isEmpty();
        assertThat(asked).isEmpty();
    }

    @Test
    void shouldLetOneSubscriptionSeeRevokedGrantWithoutTheRequestThatOpenedIt() {

        final List<Object> granted = new ArrayList<>(List.of(ROW));
        final PrincipalOwnershipResolver resolver
            = new PrincipalOwnershipResolver(accessorFor(BOB), () -> List.of(lookup(granted, new ArrayList<>())));
        final OwnershipScope scope = resolver.resolve(POLICY);

        assertThat(resolver.grantRefresh(POLICY, scope).get()).containsExactly(ROW);

        granted.clear();

        assertThat(resolver.grantRefresh(POLICY, scope).get()).isEmpty();
    }
}
