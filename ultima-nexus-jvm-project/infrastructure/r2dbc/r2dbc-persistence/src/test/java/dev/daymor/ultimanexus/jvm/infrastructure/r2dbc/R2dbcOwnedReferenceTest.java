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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.data.relational.core.query.Query;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipRegistry;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

/**
 * Unit tests for {@link R2dbcOwnedReference}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class R2dbcOwnedReferenceTest {

    /** The text {@code granted-1}, which several cases share. */
    private static final String GRANTED = "granted-1";

    /** The referenced entity's simple name. */
    private static final String TARGET = "Playlist";

    /** The identifier a write names. */
    private static final String PLAYLIST_ID = "playlist-1";

    /** The caller every scope is built for. */
    private static final String ALICE = "alice";

    /** The referenced entity's owner column. */
    private static final String OWNER = "owner";

    /** The entity template. */
    @Mock
    private R2dbcEntityTemplate template;

    /** The registry the ownership resolver consults. */
    @Mock
    private OwnershipRegistry registry;

    /** Captures the query the lookup runs. */
    @Captor
    private ArgumentCaptor<Query> queryCaptor;

    @Test
    void shouldCompleteWithoutLookupWhenNoReferenceIsNamed() {

        final Mono<Void> checked = reference().require(Mono.just(OwnershipScope.ownedOnly(ALICE)), null);

        assertThat(checked.blockOptional()).isEmpty();
        then(template).shouldHaveNoInteractions();
    }

    @Test
    void shouldCompleteWhenTheReferencedRowIsInTheCallersReadScope() {

        givenPolicyRegistered();
        given(template.exists(any(Query.class), eq(Object.class))).willReturn(Mono.just(true));

        final Mono<Void> checked = reference().require(Mono.just(OwnershipScope.ownedOnly(ALICE)), PLAYLIST_ID);

        assertThat(checked.blockOptional()).isEmpty();
        then(template).should().exists(queryCaptor.capture(), eq(Object.class));
        assertThat(queryCaptor.getValue().getCriteria()).get().asString().contains("id").contains(OWNER);
    }

    @Test
    void shouldAnswerNotFoundWhenTheReferencedRowIsOutsideTheScope() {

        givenPolicyRegistered();
        given(template.exists(any(Query.class), eq(Object.class))).willReturn(Mono.just(false));

        final Mono<Void> checked = reference().require(Mono.just(OwnershipScope.ownedOnly(ALICE)), PLAYLIST_ID);

        assertThatThrownBy(checked::block).isInstanceOf(NotFoundException.class).hasMessageContaining(TARGET);
    }

    @Test
    void shouldLeaveOutTheRowsOnlyReadableWhenTheReferenceStoresOneGrant() {

        givenPolicyRegistered();
        given(template.exists(any(Query.class), eq(Object.class))).willReturn(Mono.just(true));
        final OwnershipScope readScope = OwnershipScope.ownedOnly(ALICE).withGranted(List.of(GRANTED));

        reference().requireOwned(Mono.just(readScope), PLAYLIST_ID).block();

        then(template).should().exists(queryCaptor.capture(), eq(Object.class));
        assertThat(queryCaptor.getValue().getCriteria()).get().asString().contains(OWNER).doesNotContain(GRANTED);
    }

    @Test
    void shouldAnswerNotFoundToOneCallerWhoOnlyReadsTheRowWhenTheReferenceStoresOneGrant() {

        givenPolicyRegistered();
        given(template.exists(any(Query.class), eq(Object.class))).willReturn(Mono.just(false));
        final OwnershipScope grantee = OwnershipScope.closed().withGranted(List.of(PLAYLIST_ID));

        final Mono<Void> checked = reference().requireOwned(Mono.just(grantee), PLAYLIST_ID);

        assertThatThrownBy(checked::block).isInstanceOf(NotFoundException.class);
        then(template).should().exists(queryCaptor.capture(), eq(Object.class));
        assertThat(queryCaptor.getValue().getCriteria()).get()
            .asString()
            .contains("owner IS NULL AND owner IS NOT NULL");
    }

    private void givenPolicyRegistered() {

        given(registry.policyFor(TARGET))
            .willReturn(Optional.of(OwnershipPolicy.direct(OWNER, OWNER, List.of(), false, "")));
    }

    private R2dbcOwnedReference reference() {

        return new R2dbcOwnedReference(template, new R2dbcOwnershipResolver(registry), TARGET, Object.class, OWNER, "");
    }
}
