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

package dev.daymor.ultimanexus.jvm.application.contract.security;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests the second-subject and read-grant members of {@link OwnershipPolicy} and {@link OwnershipScope}: what a
 * scope reads, what it may write, and what a transition may move.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OwnershipNamedSubjectsTest {

    /** The text {@code playlistId}, which several cases share. */
    private static final String PLAYLIST_ID = "playlistId";

    /** The text {@code playlist}, which several cases share. */
    private static final String PLAYLIST = "playlist";

    /** The text {@code inviter}, which several cases share. */
    private static final String INVITER = "inviter";

    /** The text {@code invitee}, which several cases share. */
    private static final String INVITEE = "invitee";

    /** The text {@code owner}, which several cases share. */
    private static final String OWNER = "owner";

    /** The subject the scopes are built for. */
    private static final String BOB = "bob";

    /** The persistence type of the grant entity. */
    private static final String SHARE = "com.acme.PlaylistShareEntity";

    @Test
    void shouldReadSecondSubjectRowsWhenThePolicyNamesOneSecondSubject() {

        final OwnershipPolicy policy
            = OwnershipPolicy.direct(INVITER, INVITER, List.of(), false, "").withParty(INVITEE);

        final OwnershipScope scope = policy.scopeFor(BOB, List.of());

        assertThat(scope.includesParty()).isTrue();
        assertThat(scope.owner()).isEqualTo(BOB);
        assertThat(scope.excludesOwner()).isFalse();
    }

    @Test
    void shouldNotReadSecondSubjectRowsWhenThePolicyHasNoSecondSubject() {

        final OwnershipScope scope
            = OwnershipPolicy.direct(OWNER, OWNER, List.of(), false, "").scopeFor(BOB, List.of());

        assertThat(scope.includesParty()).isFalse();
    }

    @Test
    void shouldKeepTheSecondSubjectWhenOneScopeIsWidenedToTheTransitionsItMayMove() {

        final OwnershipScope read = OwnershipScope.ownedOnly(BOB).withParty();

        assertThat(read.transitionable().includesParty()).isTrue();
        assertThat(read.transitionable().includesPublished()).isFalse();
        assertThat(read.writable().includesParty()).isFalse();
    }

    @Test
    void shouldMoveOnlyTheSecondSubjectRowsWhenOneTransitionIsReservedToTheParty() {

        final OwnershipScope party = OwnershipScope.ownedOnly(BOB).withParty().partyOnly();

        assertThat(party.includesParty()).isTrue();
        assertThat(party.excludesOwner()).isTrue();
        assertThat(party.includesShared()).isFalse();
    }

    @Test
    void shouldMatchNothingWhenOnePartyOnlyTransitionIsAskedOfOneScopeWithoutOneSecondSubject() {

        assertThat(OwnershipScope.ownedOnly(BOB).partyOnly().matchesNothing()).isTrue();
    }

    @Test
    void shouldMoveOnlyTheOwnersRowsWhenOneTransitionIsReservedToTheOwner() {

        final OwnershipScope owner = OwnershipScope.ownedOnly(BOB).withParty().ownerOnly();

        assertThat(owner.includesParty()).isFalse();
        assertThat(owner.excludesOwner()).isFalse();
    }

    @Test
    void shouldDropGrantedRowsWhenOneScopeIsNarrowedToWhatItMayWrite() {

        final OwnershipScope read = OwnershipScope.ownedOnly(BOB).withGranted(List.of("a", "b"));

        assertThat(read.grantedIds()).containsExactly("a", "b");
        assertThat(read.writable().grantedIds()).isEmpty();
        assertThat(read.transitionable().grantedIds()).isEmpty();
        assertThat(read.matchesNothing()).isFalse();
    }

    @Test
    void shouldCarryThePartyAndTheGrantsToOneChildOwnedThroughThePolicy() {

        final OwnershipPolicy.ReadGrant grant
            = new OwnershipPolicy.ReadGrant(SHARE, PLAYLIST, INVITEE, "status", List.of("ACCEPTED"));
        final OwnershipPolicy parent
            = OwnershipPolicy.direct(OWNER, OWNER, List.of(), false, "").withParty(INVITEE).withGrants(List.of(grant));

        final OwnershipPolicy child = parent.reachedThrough(PLAYLIST, "Playlist");

        assertThat(child.hasGrants()).isTrue();
        assertThat(child.grants()).containsExactly(grant);
        assertThat(child.hasParty()).isTrue();
        assertThat(child.parentView().grants()).containsExactly(grant);
        assertThat(grant.conditional()).isTrue();
    }

    @Test
    void shouldDescribeAnUnconditionalGrant() {

        final OwnershipPolicy.ReadGrant grant = new OwnershipPolicy.ReadGrant(SHARE, PLAYLIST, INVITEE, "", List.of());

        assertThat(grant.conditional()).isFalse();
        assertThat(OwnershipPolicy.direct(OWNER, OWNER, List.of(), false, "").hasGrants()).isFalse();
    }

    @Test
    void shouldRecognizeTheEntityStoringOneGrantThroughItsReference() {

        final OwnershipPolicy.ReadGrant grant
            = new OwnershipPolicy.ReadGrant(SHARE, PLAYLIST_ID, INVITEE, "", List.of());
        final OwnershipPolicy policy
            = OwnershipPolicy.direct(OWNER, OWNER, List.of(), false, "").withGrants(List.of(grant));

        assertThat(policy.grantedBy(SHARE, PLAYLIST_ID)).isTrue();
        assertThat(policy.grantedBy(SHARE, "otherId")).isFalse();
        assertThat(policy.grantedBy("com.acme.OtherEntity", PLAYLIST_ID)).isFalse();
        assertThat(OwnershipPolicy.direct(OWNER, OWNER, List.of(), false, "").grantedBy(SHARE, PLAYLIST_ID)).isFalse();
    }
}
