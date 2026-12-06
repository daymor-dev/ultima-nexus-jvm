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
 * Unit tests for the rows an {@link OwnershipScope} lets a subject change.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OwnershipScopeTest {

    /** The subject every scope is bound to. */
    private static final String ALICE = "alice";

    @Test
    void shouldDropTheSharedRowsWhenTheSubjectMayOnlyReadThem() {

        final OwnershipScope writable = OwnershipScope.ownedAndShared(ALICE).writable();

        assertThat(writable.includesShared()).isFalse();
        assertThat(writable.owner()).isEqualTo(ALICE);
    }

    @Test
    void shouldKeepTheSharedRowsWhenTheSubjectMayWriteThem() {

        final OwnershipScope scope = OwnershipScope.ownedAndSharedWritable(ALICE);

        assertThat(scope.writable()).isSameAs(scope);
    }

    @Test
    void shouldLeaveNothingWritableToAnAnonymousReaderOfTheSharedRows() {

        assertThat(OwnershipScope.sharedOnly().writable().matchesNothing()).isTrue();
    }

    @Test
    void shouldKeepTheOwnRowsOfScopeThatNeverIncludedSharedOnes() {

        final OwnershipScope scope = OwnershipScope.ownedOnly(ALICE);

        assertThat(scope.writable()).isSameAs(scope);
    }

    @Test
    void shouldDropThePublishedRowsFromTheWritableScope() {

        final OwnershipScope writable = OwnershipScope.ownedOnly(ALICE).withPublished().writable();

        assertThat(writable.includesPublished()).isFalse();
        assertThat(writable.owner()).isEqualTo(ALICE);
    }

    @Test
    void shouldKeepTheSharedRowsWritableAndDropThePublishedOnesWhenBothAreRead() {

        final OwnershipScope writable = OwnershipScope.ownedAndSharedWritable(ALICE).withPublished().writable();

        assertThat(writable.includesShared()).isTrue();
        assertThat(writable.mayWriteShared()).isTrue();
        assertThat(writable.includesPublished()).isFalse();
    }

    @Test
    void shouldReadPublishedRowsEvenWhenTheOnlyOwnerIsAnother() {

        final OwnershipScope scope = OwnershipScope.ownedOnly(ALICE).withPublished();

        assertThat(scope.includesPublished()).isTrue();
        assertThat(scope.matchesNothing()).isFalse();
    }

    @Test
    void shouldMatchNothingWhenNoOwnerAndNoRowsAreInScope() {

        assertThat(OwnershipScope.closed().matchesNothing()).isTrue();
        assertThat(OwnershipScope.closed().includesPublished()).isFalse();
    }
}
