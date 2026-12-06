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

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import reactor.core.publisher.Flux;
import reactor.util.context.Context;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy.ReadGrant;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPreviewRow;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveGrantLookup;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactivePreviewLookup;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests that {@link ReactiveOwnershipPreviewSource} previews the rows a grant holds in a preview state, drops the
 * rows another grant opens in full, and previews nothing to an anonymous caller.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveOwnershipPreviewSourceTest {

    /** The owner property. */
    private static final String OWNER = "owner";

    /** The signed-in caller. */
    private static final String BOB = "bob";

    /** A row opened in full. */
    private static final String OPEN = "open-row";

    /** A row only previewed. */
    private static final String PENDING = "pending-row";

    /** The grant entity's subject property. */
    private static final String INVITEE = "invitee";

    /** The grant entity's condition property. */
    private static final String STATUS = "status";

    /** The state that opens the row. */
    private static final String ACCEPTED = "ACCEPTED";

    /** The text the previewed value starts with. */
    private static final String NOTE_OF = "note of ";

    /** The grant: ACCEPTED opens the row, INVITED previews its note. */
    private static final ReadGrant GRANT = new ReadGrant("com.acme.ShareEntity", "rowId", INVITEE, STATUS,
        List.of(ACCEPTED), "inviter", "com.acme.RowEntity", OWNER, List.of("INVITED"), List.of("note"));

    /** A policy with the grant. */
    private static final OwnershipPolicy POLICY
        = OwnershipPolicy.direct(OWNER, OWNER, List.of(), false, "").withGrants(List.of(GRANT));

    /** Finds the rows the grant opens, in full or as a preview. */
    private static final ReactiveGrantLookup GRANTS = (grant, subject) -> {

        if (grant.whenValues().contains(ACCEPTED)) {

            return ReactorFlow.toFlow(Flux.just(OPEN));
        }
        return ReactorFlow.toFlow(Flux.just(OPEN, PENDING));
    };

    /** Reads the preview fields. */
    private static final ReactivePreviewLookup FIELDS = (grant, ids) -> ReactorFlow
        .toFlow(Flux.fromIterable(ids).map(id -> new OwnershipPreviewRow(id, Arrays.asList(NOTE_OF + id))));

    @Test
    void shouldPreviewTheRowsGrantedOnlyWhileTheGrantIsPending() {

        final ReactiveOwnershipPreviewSource source = new ReactiveOwnershipPreviewSource(() -> GRANTS, () -> FIELDS);

        final List<OwnershipPreviewRow> rows = ReactorFlow.<OwnershipPreviewRow>toFlux(source.list(POLICY))
            .contextWrite(signedInAsBob())
            .collectList()
            .block();

        assertThat(rows).extracting(OwnershipPreviewRow::id).containsExactly(PENDING);
        assertThat(rows.get(0).values()).containsExactly(NOTE_OF + PENDING);
    }

    @Test
    void shouldFindOnePreviewAndNothingForRowsTheGrantOpensInFull() {

        final ReactiveOwnershipPreviewSource source = new ReactiveOwnershipPreviewSource(() -> GRANTS, () -> FIELDS);

        assertThat(ReactorFlow.<OwnershipPreviewRow>toFlux(source.find(POLICY, PENDING))
            .contextWrite(signedInAsBob())
            .collectList()
            .block()).hasSize(1);
        assertThat(ReactorFlow.<OwnershipPreviewRow>toFlux(source.find(POLICY, OPEN))
            .contextWrite(signedInAsBob())
            .collectList()
            .block()).isEmpty();
    }

    @Test
    void shouldPreviewNothingToAnAnonymousCaller() {

        final ReactiveOwnershipPreviewSource source = new ReactiveOwnershipPreviewSource(() -> GRANTS, () -> FIELDS);

        assertThat(ReactorFlow.<OwnershipPreviewRow>toFlux(source.list(POLICY)).collectList().block()).isEmpty();
    }

    @Test
    void shouldRefuseToPreviewWhenNoLookupExists() {

        final ReactiveOwnershipPreviewSource source = new ReactiveOwnershipPreviewSource(() -> null, () -> null);

        final Flux<OwnershipPreviewRow> rows
            = ReactorFlow.<OwnershipPreviewRow>toFlux(source.list(POLICY)).contextWrite(signedInAsBob());

        assertThatThrownBy(rows::blockLast).isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("ReactivePreviewLookup");
    }

    private static Context signedInAsBob() {

        return ReactiveSecurityContextHolder
            .withAuthentication(new TestingAuthenticationToken(BOB, "n/a", "ROLE_LISTENER"));
    }
}
