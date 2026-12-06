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
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipGrantLookup;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy.ReadGrant;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPreviewRow;
import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link PrincipalOwnershipPreviews}: a row is previewed while the grant is in a preview state and
 * leaves the preview when a grant opens it, and only the previewed fields are asked of the store.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PrincipalOwnershipPreviewsTest {

    /** The grant entity's type. */
    private static final String SHARE = "com.acme.ShareEntity";

    /** The subject. */
    private static final String BOB = "bob";

    /** The owner property. */
    private static final String OWNER = "owner";

    /** The grant entity's subject property. */
    private static final String INVITEE = "invitee";

    /** The grant entity's condition property. */
    private static final String STATUS = "status";

    /** The state that opens the row. */
    private static final String ACCEPTED = "ACCEPTED";

    /** The previewed property. */
    private static final String NAME = "name";

    /** The text the previewed value starts with. */
    private static final String NAME_OF = "name of ";

    /** A row opened in full. */
    private static final String OPEN = "open-row";

    /** A row only previewed. */
    private static final String PENDING = "pending-row";

    /** The grant: ACCEPTED opens the row, INVITED previews its name. */
    private static final ReadGrant GRANT = new ReadGrant(SHARE, "row", INVITEE, STATUS, List.of(ACCEPTED), "inviter",
        "com.acme.RowEntity", OWNER, List.of("INVITED"), List.of(NAME));

    /** A policy with the grant. */
    private static final OwnershipPolicy POLICY
        = OwnershipPolicy.direct(OWNER, OWNER, List.of(), false, "").withGrants(List.of(GRANT));

    private static SecurityContextAccessor accessor(final boolean signedIn) {

        return new SecurityContextAccessor() {

            @Override
            public Optional<Principal> currentPrincipal() {

                if (!signedIn) {

                    return Optional.empty();
                }
                return Optional.of(new Principal(BOB, BOB, Set.of(), Map.of()));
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

    private static OwnershipGrantLookup lookup(final List<ReadGrant> fieldsAskedFor) {

        return new OwnershipGrantLookup() {

            @Override
            public boolean supports(final ReadGrant grant) {

                return SHARE.equals(grant.entityType());
            }

            @Override
            public List<Object> grantedTargets(final ReadGrant grant, final Object subject) {

                if (grant.whenValues().contains(ACCEPTED)) {

                    return List.of(OPEN);
                }
                return List.of(OPEN, PENDING);
            }

            @Override
            public List<OwnershipPreviewRow> targetFields(final ReadGrant grant, final List<Object> ids) {

                fieldsAskedFor.add(grant);
                final List<OwnershipPreviewRow> rows = new ArrayList<>();

                for (final Object id: ids) {

                    rows.add(new OwnershipPreviewRow(id, Arrays.asList(NAME_OF + id)));
                }
                return rows;
            }
        };
    }

    @Test
    void shouldPreviewTheRowsGrantedOnlyWhileTheGrantIsPending() {

        final List<ReadGrant> asked = new ArrayList<>();
        final PrincipalOwnershipPreviews previews
            = new PrincipalOwnershipPreviews(accessor(true), () -> List.of(lookup(asked)));

        final List<OwnershipPreviewRow> rows = previews.list(POLICY);

        assertThat(rows).extracting(OwnershipPreviewRow::id).containsExactly(PENDING);
        assertThat(rows.get(0).values()).containsExactly(NAME_OF + PENDING);
        assertThat(asked).singleElement().satisfies(grant -> assertThat(grant.previewFields()).containsExactly(NAME));
    }

    @Test
    void shouldFindOnePreviewAndNothingForRowsTheGrantOpensInFull() {

        final PrincipalOwnershipPreviews previews
            = new PrincipalOwnershipPreviews(accessor(true), () -> List.of(lookup(new ArrayList<>())));

        assertThat(previews.find(POLICY, PENDING)).isPresent();
        assertThat(previews.find(POLICY, OPEN)).isEmpty();
        assertThat(previews.find(POLICY, "unknown")).isEmpty();
    }

    @Test
    void shouldPreviewNothingWhenNobodyIsSignedIn() {

        final PrincipalOwnershipPreviews previews
            = new PrincipalOwnershipPreviews(accessor(false), () -> List.of(lookup(new ArrayList<>())));

        assertThat(previews.list(POLICY)).isEmpty();
        assertThat(previews.find(POLICY, PENDING)).isEmpty();
    }

    @Test
    void shouldPreviewNothingForPoliciesWithoutPreview() {

        final OwnershipPolicy plain = OwnershipPolicy.direct(OWNER, OWNER, List.of(), false, "")
            .withGrants(List.of(new ReadGrant(SHARE, "row", INVITEE, STATUS, List.of(ACCEPTED))));
        final PrincipalOwnershipPreviews previews
            = new PrincipalOwnershipPreviews(accessor(true), () -> List.of(lookup(new ArrayList<>())));

        assertThat(previews.list(plain)).isEmpty();
    }
}
