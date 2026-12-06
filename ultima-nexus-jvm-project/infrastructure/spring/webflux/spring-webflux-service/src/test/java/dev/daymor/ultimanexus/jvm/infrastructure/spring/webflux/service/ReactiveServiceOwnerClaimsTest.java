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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.service;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.exception.RowOwnershipViolationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the owner an owned service stores a written row with.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveServiceOwnerClaimsTest {

    /** The caller. */
    private static final String ALICE = "alice";

    /** Somebody else. */
    private static final String BOB = "bob";

    /** Resolves every owner decision against a model that is only its owner. */
    private static final ReactiveServiceOwnerClaims<Row> WRITES = new ReactiveServiceOwnerClaims<>() {

        @Override
        public @Nullable Object ownerOf(final Row model) {

            return model.owner();
        }

        @Override
        public Row withOwner(final Row model, final Object owner) {

            return new Row((String) owner);
        }

        @Override
        public String getModelName() {

            return "Row";
        }
    };

    @Test
    void shouldStampOwnerLessRowAsTheCallersOwnWhenTheyMayNotWriteSharedRows() {

        assertThat(WRITES.claimed(OwnershipScope.ownedAndShared(ALICE), new Row(null)).owner()).isEqualTo(ALICE);
    }

    @Test
    void shouldLeaveOwnerLessRowSharedForCallerWhoMayWriteSharedRows() {

        assertThat(WRITES.claimed(OwnershipScope.ownedAndSharedWritable(ALICE), new Row(null)).owner()).isNull();
    }

    @Test
    void shouldRefuseRowNamingSomebodyElse() {

        // A replacement is checked like a create: otherwise it could move a row into another scope.
        assertThatThrownBy(() -> WRITES.claimed(OwnershipScope.ownedAndShared(ALICE), new Row(BOB)))
            .isInstanceOf(RowOwnershipViolationException.class);
    }

    @Test
    void shouldRefuseSharedRowToCallerWithNoOwnerOfTheirOwn() {

        assertThatThrownBy(() -> WRITES.claimed(OwnershipScope.sharedOnly(), new Row(null)))
            .isInstanceOf(RowOwnershipViolationException.class);
    }

    private record Row(@Nullable String owner) {}
}
