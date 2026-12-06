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

package dev.daymor.ultimanexus.jvm.application.contract.cache;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link CacheKeyGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CacheKeyGeneratorTest {

    /** Stable fixture identifier. */
    private static final UUID FIXTURE_ID = UUID.fromString("123e4567-e89b-12d3-a456-426614174000");

    /** Custom-key prefix used by the lambda fixture. */
    private static final String CUSTOM_PREFIX = "custom-";

    @Test
    void shouldUseObjectToStringByDefault() {

        final CacheKeyGenerator<UUID> generator = CacheKeyGenerator.byToString();

        assertThat(generator.toKey(FIXTURE_ID)).isEqualTo(FIXTURE_ID.toString());
    }

    @Test
    void shouldProduceSameKeyForSameInput() {

        final CacheKeyGenerator<UUID> generator = CacheKeyGenerator.byToString();

        assertThat(generator.toKey(FIXTURE_ID)).isEqualTo(generator.toKey(FIXTURE_ID));
    }

    @Test
    void shouldSupportFunctionalInterfaceInstantiation() {

        final CacheKeyGenerator<UUID> generator = id -> CUSTOM_PREFIX + id;

        assertThat(generator.toKey(FIXTURE_ID)).isEqualTo(CUSTOM_PREFIX + FIXTURE_ID);
    }
}
