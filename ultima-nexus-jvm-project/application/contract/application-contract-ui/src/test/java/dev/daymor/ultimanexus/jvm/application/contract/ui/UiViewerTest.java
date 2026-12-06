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

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link UiViewer}.
 *
 * <p>
 * The cases mirror the multiplatform screens' viewer rules one for one, because
 * both must offer the same actions on the same row.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class UiViewerTest {

    /** The viewer's subject. */
    private static final String ALICE = "alice";

    /** Another subject. */
    private static final String BOB = "bob";

    /** The ordinary role. */
    private static final String USER = "USER";

    /** The shared-write role. */
    private static final String ADMIN = "ADMIN";

    /** The roles an entity lets write a shared row. */
    private static final Set<String> SHARED_ROLES = Set.of(ADMIN);

    @Test
    void shouldWriteOwnRow() {

        assertThat(UiViewer.signedIn(ALICE, Set.of(USER)).canWriteOwned(ALICE, SHARED_ROLES)).isTrue();
    }

    @Test
    void shouldNotWriteAnotherSubjectsRowEvenWithSharedRole() {

        assertThat(UiViewer.signedIn(ALICE, Set.of(USER, ADMIN)).canWriteOwned(BOB, SHARED_ROLES)).isFalse();
    }

    @Test
    void shouldWriteSharedRowOnlyWithSharedRole() {

        assertThat(UiViewer.signedIn(ALICE, Set.of(ADMIN)).canWriteOwned(null, SHARED_ROLES)).isTrue();
        assertThat(UiViewer.signedIn(ALICE, Set.of(USER)).canWriteOwned(null, SHARED_ROLES)).isFalse();
    }

    @Test
    void shouldRefuseSharedWriteWhenEntityNamesNoSharedRole() {

        assertThat(UiViewer.signedIn(ALICE, Set.of(ADMIN)).canWriteShared(Set.of())).isFalse();
    }

    @Test
    void shouldGrantActionNamingNoRole() {

        assertThat(UiViewer.anonymous().canPerform(Set.of())).isTrue();
        assertThat(UiViewer.anonymous().canPerform(Set.of(USER))).isFalse();
    }

    @Test
    void shouldOwnNothingWhenSubjectIsUnknown() {

        assertThat(UiViewer.of(Set.of(USER)).canWriteOwned(ALICE, SHARED_ROLES)).isFalse();
    }

    @Test
    void shouldGrantEverythingWhenUnrestricted() {

        final UiViewer viewer = UiViewer.unrestricted();

        assertThat(viewer.canWriteOwned(BOB, Set.of())).isTrue();
        assertThat(viewer.canWriteShared(Set.of())).isTrue();
        assertThat(viewer.canPerform(Set.of(ADMIN))).isTrue();
    }

    @Test
    void shouldGrantNothingWhenAnonymous() {

        final UiViewer viewer = UiViewer.anonymous();

        assertThat(viewer.canWriteOwned(null, SHARED_ROLES)).isFalse();
        assertThat(viewer.subject()).isNull();
        assertThat(viewer.roles()).isEmpty();
    }

    @Test
    void shouldCompareByValueWhateverTheRoleOrder() {

        assertThat(UiViewer.signedIn(ALICE, List.of(USER, ADMIN)))
            .isEqualTo(UiViewer.signedIn(ALICE, List.of(ADMIN, USER)))
            .hasSameHashCodeAs(UiViewer.signedIn(ALICE, List.of(ADMIN, USER)));
    }

    @Test
    void shouldTellUnrestrictedFromAnonymous() {

        assertThat(UiViewer.unrestricted()).isNotEqualTo(UiViewer.anonymous());
        assertThat(UiViewer.unrestricted().grantsEverything()).isTrue();
    }
}
