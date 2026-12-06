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

package dev.daymor.ultimanexus.jvm.infrastructure.relational;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.data.relational.core.query.Criteria;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the second-subject and read-grant branches of {@link RelationalOwnershipCriteria}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RelationalOwnershipNamedSubjectsTest {

    /** The text {@code  OR }, which several cases share. */
    private static final String OR = " OR ";

    /** The text {@code invitee = 'bob'}, which several cases share. */
    private static final String INVITEE_BOB = "invitee = 'bob'";

    /** The text {@code inviter = 'bob'}, which several cases share. */
    private static final String INVITER_BOB = "inviter = 'bob'";

    /** The text {@code owner}, which several cases share. */
    private static final String OWNER = "owner";

    /** The column holding the row's owner. */
    private static final String OWNER_COLUMN = "inviter";

    /** The column holding the second subject. */
    private static final String PARTY_COLUMN = "invitee";

    /** The subject the scopes under test belong to. */
    private static final String BOB = "bob";

    @Test
    void shouldAdmitTheRowsNamingTheSubjectInTheSecondSubjectColumn() {

        final Criteria criteria = RelationalOwnershipCriteria.scoped(OwnershipScope.ownedOnly(BOB).withParty(),
            OWNER_COLUMN, "", PARTY_COLUMN);

        assertThat(criteria.toString()).contains(INVITER_BOB).contains(OR).contains(INVITEE_BOB);
    }

    @Test
    void shouldIgnoreTheSecondSubjectColumnWhenTheScopeDoesNotReadIt() {

        final Criteria criteria
            = RelationalOwnershipCriteria.scoped(OwnershipScope.ownedOnly(BOB), OWNER_COLUMN, "", PARTY_COLUMN);

        assertThat(criteria.toString()).isEqualTo(INVITER_BOB);
    }

    @Test
    void shouldLeaveTheOwnersRowsOutWhenOneTransitionIsReservedToTheSecondSubject() {

        final Criteria criteria = RelationalOwnershipCriteria
            .scoped(OwnershipScope.ownedOnly(BOB).withParty().partyOnly(), OWNER_COLUMN, "", PARTY_COLUMN);

        assertThat(criteria.toString()).isEqualTo(INVITEE_BOB);
    }

    @Test
    void shouldAdmitTheRowsGrantedToTheSubjectByIdentifier() {

        final Criteria criteria = RelationalOwnershipCriteria
            .scoped(OwnershipScope.ownedOnly(BOB).withGranted(List.of("p1", "p2")), OWNER, "", "");

        assertThat(criteria.toString()).contains("owner = 'bob'").contains(OR).contains("id IN ('p1', 'p2')");
    }

    @Test
    void shouldAdmitOnlyTheGrantedRowsWhenTheSubjectOwnsNoneAndNoSubjectIsBound() {

        final Criteria criteria
            = RelationalOwnershipCriteria.scoped(OwnershipScope.closed().withGranted(List.of("p1")), OWNER, "", "");

        assertThat(criteria.toString()).isEqualTo("id IN ('p1')");
    }

    @Test
    void shouldMatchNothingWhenNeitherOwnerPartyNorGrantIsBound() {

        final Criteria criteria = RelationalOwnershipCriteria.scoped(OwnershipScope.closed(), OWNER, "", "");

        assertThat(criteria.toString()).isEqualTo("owner IS NULL AND owner IS NOT NULL");
    }
}
