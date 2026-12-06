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

package dev.daymor.ultimanexus.jvm.processor.common.async;

import java.util.EnumSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.AsyncMode;
import dev.daymor.ultimanexus.jvm.annotation.AsyncOperation;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the {@link AsyncConfig} record's "empty means all
 * eligible" rule and its convenience accessors.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AsyncConfigTest {

    @Test
    void shouldNotBeEnabledWhenDisabled() {

        // Act
        final AsyncConfig config = AsyncConfig.disabled();

        // Assert
        assertThat(config.enabled()).isFalse();
        assertThat(config.isAsync(AsyncOperation.SAVE)).isFalse();
    }

    @Test
    void shouldMarkEveryOperationAsyncWhenPresentWithEmptySelection() {

        // Arrange
        final AsyncConfig config = new AsyncConfig(true, EnumSet.noneOf(AsyncOperation.class), AsyncMode.POLL);

        // Assert
        assertThat(config.enabled()).isTrue();
        assertThat(config.isAsync(AsyncOperation.SAVE)).isTrue();
        assertThat(config.isAsync(AsyncOperation.DELETE_FILTERED)).isTrue();
    }

    @Test
    void shouldMarkOnlyListedOperationsAsyncWhenSelectionGiven() {

        // Arrange
        final AsyncConfig config
            = new AsyncConfig(true, EnumSet.of(AsyncOperation.SAVE, AsyncOperation.SAVE_ALL), AsyncMode.POLL);

        // Assert
        assertThat(config.isAsync(AsyncOperation.SAVE)).isTrue();
        assertThat(config.isAsync(AsyncOperation.SAVE_ALL)).isTrue();
        assertThat(config.isAsync(AsyncOperation.UPDATE_BY_ID)).isFalse();
        assertThat(config.isAsync(AsyncOperation.PATCH_BY_ID)).isFalse();
    }

    @Test
    void shouldDefensivelyCopySelection() {

        // Arrange
        final Set<AsyncOperation> source = EnumSet.of(AsyncOperation.SAVE);
        final AsyncConfig config = new AsyncConfig(true, source, AsyncMode.POLL);

        // Act — mutating the source must not leak into the config
        source.add(AsyncOperation.DELETE_BY_ID);

        // Assert
        assertThat(config.isAsync(AsyncOperation.DELETE_BY_ID)).isFalse();
    }

    @Test
    void shouldCarryTheConfiguredMode() {

        // Arrange
        final AsyncConfig config
            = new AsyncConfig(true, EnumSet.noneOf(AsyncOperation.class), AsyncMode.FIRE_AND_FORGET);

        // Assert
        assertThat(config.mode()).isEqualTo(AsyncMode.FIRE_AND_FORGET);
    }
}
