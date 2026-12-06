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

package dev.daymor.ultimanexus.jvm.application.contract.ui;

import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link UiOwnership} and {@link UiSharing}.
 *
 * <p>
 * The update cases are the ones that matter most: an absent owner means "shared"
 * to a shared-role holder, so every path that saves an existing row has to submit
 * an owner that leaves the row where it was unless the viewer chose otherwise.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class UiOwnershipTest {

    /** The viewer's subject. */
    private static final String ALICE = "alice";

    /** Another subject. */
    private static final String BOB = "bob";

    /** The shared-write role. */
    private static final String ADMIN = "ADMIN";

    /** An entity whose owner is the principal's name. */
    private static final UiOwnership SUBJECT_OWNED = new UiOwnership(Set.of(ADMIN), true);

    /** A shared-role holder. */
    private static final UiViewer CURATOR = UiViewer.signedIn(ALICE, Set.of(ADMIN));

    /** A viewer holding no shared role. */
    private static final UiViewer LISTENER = UiViewer.signedIn(ALICE, Set.of("USER"));

    @Test
    void shouldOfferWriteOnlyOnRowsTheServerLetsTheViewerWrite() {

        assertThat(SUBJECT_OWNED.canWrite(LISTENER, ALICE)).isTrue();
        assertThat(SUBJECT_OWNED.canWrite(LISTENER, BOB)).isFalse();
        assertThat(SUBJECT_OWNED.canWrite(LISTENER, null)).isFalse();
        assertThat(SUBJECT_OWNED.canWrite(CURATOR, null)).isTrue();
    }

    @Test
    void shouldKeepEveryRowWritableWhenOwnerCannotBeComparedWithTheViewer() {

        final UiOwnership opaque = new UiOwnership(Set.of(ADMIN), false);

        assertThat(opaque.canWrite(LISTENER, UUID.randomUUID())).isTrue();
        assertThat(opaque.offersSharing(CURATOR)).isFalse();
    }

    @Test
    void shouldOfferSharingOnlyToKnownSharedRoleHolder() {

        assertThat(SUBJECT_OWNED.offersSharing(CURATOR)).isTrue();
        assertThat(SUBJECT_OWNED.offersSharing(LISTENER)).isFalse();
        assertThat(SUBJECT_OWNED.offersSharing(UiViewer.of(Set.of(ADMIN)))).isFalse();
        assertThat(new UiOwnership(Set.of(), true).offersSharing(CURATOR)).isFalse();
    }

    @Test
    void shouldStartNewRowPrivateAndExistingRowWhereItIs() {

        assertThat(SUBJECT_OWNED.newRowSharing()).isEqualTo(UiSharing.PRIVATE);
        assertThat(SUBJECT_OWNED.storedRowSharing(ALICE)).isEqualTo(UiSharing.PRIVATE);
        assertThat(SUBJECT_OWNED.storedRowSharing(null)).isEqualTo(UiSharing.EVERYONE);
    }

    @Test
    void shouldSubmitHoldersChoice() {

        assertThat(SUBJECT_OWNED.ownerToSubmit(CURATOR, UiSharing.PRIVATE, null)).isEqualTo(ALICE);
        assertThat(SUBJECT_OWNED.ownerToSubmit(CURATOR, UiSharing.EVERYONE, ALICE)).isNull();
    }

    @Test
    void shouldCarryStoredOwnerThroughUpdateWhenNoChoiceIsOffered() {

        assertThat(SUBJECT_OWNED.ownerToSubmit(LISTENER, UiSharing.EVERYONE, ALICE)).isEqualTo(ALICE);
        assertThat(SUBJECT_OWNED.ownerToSubmit(LISTENER, UiSharing.PRIVATE, null)).isNull();
    }

    @Test
    void shouldReadMissingOrUnknownChoiceAsPrivate() {

        assertThat(UiSharing.fromParameter(null)).isEqualTo(UiSharing.PRIVATE);
        assertThat(UiSharing.fromParameter("anything")).isEqualTo(UiSharing.PRIVATE);
        assertThat(UiSharing.fromParameter("EVERYONE")).isEqualTo(UiSharing.EVERYONE);
    }

    @Test
    void shouldLabelEachChoiceWithTheSharedWords() {

        assertThat(UiSharing.PRIVATE.label()).isEqualTo(UiText.SHARING_PRIVATE);
        assertThat(UiSharing.EVERYONE.label()).isEqualTo(UiText.SHARING_EVERYONE);
    }
}
