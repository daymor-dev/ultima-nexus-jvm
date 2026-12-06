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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import java.util.EnumSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.AsyncMode;
import dev.daymor.ultimanexus.jvm.annotation.AsyncOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.processor.common.async.AsyncConfig;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkSafetyPolicies;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link BulkOverrideClaims}, the resolution of which bulk and
 * filtered-write handlers the async weave overrides.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BulkOverrideClaimsTest {

    private static BulkConfig bulk(final Set<BulkOperation> operations) {

        return new BulkConfig(operations, BulkStrategy.PARTIAL, -1, -1, BulkSafetyPolicies.inheritAll(), true, false);
    }

    private static AsyncConfig async(final Set<AsyncOperation> selected) {

        return new AsyncConfig(true, selected, AsyncMode.POLL);
    }

    @Test
    void shouldClaimNothingWhenAsyncDisabled() {

        // Act
        final BulkOverrideClaims claims
            = BulkOverrideClaims.resolve(AsyncConfig.disabled(), bulk(EnumSet.allOf(BulkOperation.class)));

        // Assert
        assertThat(claims.any()).isFalse();
    }

    @Test
    void shouldClaimEveryEnabledBulkOperationWhenSelectionEmpty() {

        // Arrange — empty selection means "all eligible".
        final AsyncConfig async = async(EnumSet.noneOf(AsyncOperation.class));

        // Act
        final BulkOverrideClaims claims = BulkOverrideClaims.resolve(async, bulk(EnumSet.allOf(BulkOperation.class)));

        // Assert
        assertThat(claims.saveAll()).isTrue();
        assertThat(claims.updateAll()).isTrue();
        assertThat(claims.patchAll()).isTrue();
        assertThat(claims.deleteAllById()).isTrue();
        assertThat(claims.updateFiltered()).isTrue();
        assertThat(claims.patchFiltered()).isTrue();
        assertThat(claims.deleteFiltered()).isTrue();
    }

    @Test
    void shouldClaimOnlyListedBulkOperationsTheEntityEnables() {

        // Arrange — async selects SAVE_ALL and DELETE_ALL_BY_ID, the entity enables only SAVE_ALL.
        final AsyncConfig async = async(EnumSet.of(AsyncOperation.SAVE_ALL, AsyncOperation.DELETE_ALL_BY_ID));

        // Act
        final BulkOverrideClaims claims = BulkOverrideClaims.resolve(async, bulk(EnumSet.of(BulkOperation.SAVE_ALL)));

        // Assert — DELETE_ALL_BY_ID is selected but not enabled, so it is not claimed.
        assertThat(claims.saveAll()).isTrue();
        assertThat(claims.deleteAllById()).isFalse();
    }

    @Test
    void shouldClaimTheFilteredDeleteHandlerWhenDeleteAllIsSelected() {

        // Arrange — DELETE_ALL and DELETE_FILTERED share the deleteAllFiltered handler; either selects it.
        final AsyncConfig async = async(EnumSet.of(AsyncOperation.DELETE_ALL));

        // Act
        final BulkOverrideClaims claims = BulkOverrideClaims.resolve(async, bulk(EnumSet.of(BulkOperation.DELETE_ALL)));

        // Assert
        assertThat(claims.deleteFiltered()).isTrue();
    }

    @Test
    void shouldClaimTheFilteredDeleteHandlerWhenDeleteFilteredIsSelected() {

        // Arrange
        final AsyncConfig async = async(EnumSet.of(AsyncOperation.DELETE_FILTERED));

        // Act
        final BulkOverrideClaims claims
            = BulkOverrideClaims.resolve(async, bulk(EnumSet.of(BulkOperation.DELETE_FILTERED)));

        // Assert
        assertThat(claims.deleteFiltered()).isTrue();
    }
}
