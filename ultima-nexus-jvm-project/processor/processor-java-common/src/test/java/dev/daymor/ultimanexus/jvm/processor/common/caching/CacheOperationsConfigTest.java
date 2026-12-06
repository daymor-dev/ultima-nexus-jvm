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

package dev.daymor.ultimanexus.jvm.processor.common.caching;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link CacheOperationsConfig}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CacheOperationsConfigTest {

    @Test
    void shouldEnableEveryOperationOnAll() {

        final CacheOperationsConfig all = CacheOperationsConfig.all();

        assertThat(all.findById()).isTrue();
        assertThat(all.findAll()).isTrue();
        assertThat(all.existsById()).isTrue();
        assertThat(all.aggregate()).isTrue();
        assertThat(all.count()).isTrue();
        assertThat(all.any()).isTrue();
    }

    @Test
    void shouldDisableEveryOperationOnNone() {

        final CacheOperationsConfig none = CacheOperationsConfig.none();

        assertThat(none.findById()).isFalse();
        assertThat(none.findAll()).isFalse();
        assertThat(none.existsById()).isFalse();
        assertThat(none.aggregate()).isFalse();
        assertThat(none.count()).isFalse();
        assertThat(none.any()).isFalse();
    }

    @Test
    void shouldShareAllSingleton() {

        assertThat(CacheOperationsConfig.all()).isSameAs(CacheOperationsConfig.all());
    }

    @Test
    void shouldShareNoneSingleton() {

        assertThat(CacheOperationsConfig.none()).isSameAs(CacheOperationsConfig.none());
    }

    @Test
    void shouldReturnAnyTrueWhenOnlyOneOperationCached() {

        final CacheOperationsConfig onlyFindById = new CacheOperationsConfig(true, false, false, false, false);

        assertThat(onlyFindById.any()).isTrue();
    }

    @Test
    void shouldExposeCustomCombination() {

        final CacheOperationsConfig custom = new CacheOperationsConfig(true, false, true, false, false);

        assertThat(custom.findById()).isTrue();
        assertThat(custom.findAll()).isFalse();
        assertThat(custom.existsById()).isTrue();
        assertThat(custom.aggregate()).isFalse();
        assertThat(custom.count()).isFalse();
    }
}
