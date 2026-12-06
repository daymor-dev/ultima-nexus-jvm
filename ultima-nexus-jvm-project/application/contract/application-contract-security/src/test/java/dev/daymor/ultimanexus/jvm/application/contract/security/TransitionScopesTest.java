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

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link TransitionScopes}: the scope narrows only while a transition runs and is restored when it
 * ends.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TransitionScopesTest {

    /** The subject. */
    private static final String BOB = "bob";

    @Test
    void shouldLeaveTheScopeAloneOutsideTransitions() {

        final OwnershipScope resolved = OwnershipScope.ownedOnly(BOB).withParty();

        assertThat(TransitionScopes.read(resolved)).isEqualTo(resolved);
        assertThat(TransitionScopes.writable(resolved)).isEqualTo(resolved.writable());
    }

    @Test
    void shouldNarrowToTheSecondSubjectWhilePartyTransitionRuns() {

        final OwnershipScope resolved = OwnershipScope.ownedOnly(BOB).withParty();

        final OwnershipScope[] seen = TransitionScopes.call(TransitionScopes.Party.PARTY, () -> new OwnershipScope[] {
            TransitionScopes.read(resolved), TransitionScopes.writable(resolved)
        });

        assertThat(seen[0]).isEqualTo(resolved.partyOnly());
        assertThat(seen[1]).isEqualTo(resolved.partyOnly());
        assertThat(seen[0].excludesOwner()).isTrue();
    }

    @Test
    void shouldAdmitBothPartiesWhileEitherTransitionRunsAndRestoreAfterwards() {

        final OwnershipScope resolved = OwnershipScope.ownedOnly(BOB).withParty();

        final OwnershipScope inside
            = TransitionScopes.call(TransitionScopes.Party.EITHER, () -> TransitionScopes.read(resolved));

        assertThat(inside).isEqualTo(resolved.transitionable());
        assertThat(TransitionScopes.read(resolved)).isEqualTo(resolved);
    }

    @Test
    void shouldNarrowToTheOwnerWhileOwnerTransitionRuns() {

        final OwnershipScope resolved = OwnershipScope.ownedOnly(BOB).withParty();

        final OwnershipScope inside
            = TransitionScopes.call(TransitionScopes.Party.OWNER, () -> TransitionScopes.writable(resolved));

        assertThat(inside).isEqualTo(resolved.ownerOnly());
        assertThat(inside.includesParty()).isFalse();
    }
}
