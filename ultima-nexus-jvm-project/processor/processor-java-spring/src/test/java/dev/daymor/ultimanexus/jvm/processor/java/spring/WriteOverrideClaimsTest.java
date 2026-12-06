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

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.AsyncMode;
import dev.daymor.ultimanexus.jvm.annotation.AsyncOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.async.AsyncConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link WriteOverrideClaims}, the resolution of which
 * single-entity write handlers the async weave overrides.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class WriteOverrideClaimsTest {

    /** Operation name for the create handler. */
    private static final String SAVE = "SAVE";

    /** Operation name for the partial-update handler. */
    private static final String PATCH_BY_ID = "PATCH_BY_ID";

    @Test
    void shouldClaimNothingWhenAsyncDisabled() {

        // Act
        final WriteOverrideClaims claims = WriteOverrideClaims.resolve(AsyncConfig.disabled(), CrudOperationSet.all());

        // Assert
        assertThat(claims.any()).isFalse();
        assertThat(claims.save()).isFalse();
    }

    @Test
    void shouldClaimEveryEligibleWriteWhenSelectionEmpty() {

        // Arrange
        final AsyncConfig async = new AsyncConfig(true, EnumSet.noneOf(AsyncOperation.class), AsyncMode.POLL);

        // Act
        final WriteOverrideClaims claims = WriteOverrideClaims.resolve(async, CrudOperationSet.all());

        // Assert
        assertThat(claims.save()).isTrue();
        assertThat(claims.update()).isTrue();
        assertThat(claims.patch()).isTrue();
        assertThat(claims.delete()).isTrue();
    }

    @Test
    void shouldClaimOnlyListedWritesThatTheEntityExposes() {

        // Arrange — async selects SAVE and PATCH_BY_ID, but the entity exposes only SAVE.
        final AsyncConfig async
            = new AsyncConfig(true, EnumSet.of(AsyncOperation.SAVE, AsyncOperation.PATCH_BY_ID), AsyncMode.POLL);

        // Act
        final WriteOverrideClaims claims = WriteOverrideClaims.resolve(async, CrudOperationSet.of(SAVE));

        // Assert — PATCH_BY_ID is selected but not exposed, so it is not claimed.
        assertThat(claims.save()).isTrue();
        assertThat(claims.patch()).isFalse();
        assertThat(claims.update()).isFalse();
        assertThat(claims.delete()).isFalse();
    }

    @Test
    void shouldNotClaimReadsEvenWhenExposed() {

        // Arrange — empty selection means "all eligible"; reads are never eligible.
        final AsyncConfig async = new AsyncConfig(true, EnumSet.noneOf(AsyncOperation.class), AsyncMode.POLL);

        // Act
        final WriteOverrideClaims claims
            = WriteOverrideClaims.resolve(async, CrudOperationSet.of("FIND_ALL", PATCH_BY_ID));

        // Assert — only the exposed write (PATCH_BY_ID) is claimed.
        assertThat(claims.patch()).isTrue();
        assertThat(claims.save()).isFalse();
    }
}
