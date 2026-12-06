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
 * Unit tests for how an {@link OwnershipPolicy} resolves the scope of a
 * subject.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OwnershipPolicyTest {

    /** The subject every scope is resolved for. */
    private static final String ALICE = "alice";

    /** The role allowed to write the shared rows. */
    private static final String ADMIN = "ADMIN";

    /** The owner property of every policy. */
    private static final String OWNER = "owner";

    /** The published-flag property of the publishable policies. */
    private static final String PUBLISHED = "shared";

    @Test
    void shouldNotReadPublishedRowsWhenThePolicyDeclaresNoPublishedProperty() {

        final OwnershipPolicy policy = OwnershipPolicy.direct(OWNER, OWNER, List.of(), false, "");

        assertThat(policy.publishable()).isFalse();
        assertThat(policy.scopeFor(ALICE, List.of()).includesPublished()).isFalse();
    }

    @Test
    void shouldReadPublishedRowsWhenThePolicyDeclaresPublishedProperty() {

        final OwnershipPolicy policy = OwnershipPolicy.direct(OWNER, OWNER, List.of(), false, PUBLISHED);

        final OwnershipScope scope = policy.scopeFor(ALICE, List.of());

        assertThat(policy.publishable()).isTrue();
        assertThat(scope.includesPublished()).isTrue();
        assertThat(scope.owner()).isEqualTo(ALICE);
        assertThat(scope.includesShared()).isFalse();
    }

    @Test
    void shouldNeverLetThePublishedRowsBeWrittenThroughTheSharedWriterRole() {

        final OwnershipPolicy policy = OwnershipPolicy.direct(OWNER, OWNER, List.of(ADMIN), true, PUBLISHED);

        final OwnershipScope writable = policy.scopeFor(ALICE, List.of(ADMIN)).writable();

        assertThat(writable.includesPublished()).isFalse();
        assertThat(writable.mayWriteShared()).isTrue();
    }

    @Test
    void shouldGiveAnAnonymousRequestNoPublishedRows() {

        final OwnershipPolicy publishing = OwnershipPolicy.direct(OWNER, OWNER, List.of(), true, PUBLISHED);
        final OwnershipPolicy closed = OwnershipPolicy.direct(OWNER, OWNER, List.of(), false, PUBLISHED);

        assertThat(publishing.anonymousScope().includesPublished()).isFalse();
        assertThat(publishing.anonymousScope().includesShared()).isTrue();
        assertThat(closed.anonymousScope().matchesNothing()).isTrue();
    }
}
