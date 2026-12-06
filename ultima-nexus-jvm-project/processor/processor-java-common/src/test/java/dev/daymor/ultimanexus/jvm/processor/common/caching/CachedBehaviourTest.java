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

import dev.daymor.ultimanexus.jvm.annotation.HttpCachePolicy;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link CachedBehaviour}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CachedBehaviourTest {

    @Test
    void shouldShareDefaultsSingleton() {

        assertThat(CachedBehaviour.defaults()).isSameAs(CachedBehaviour.defaults());
    }

    @Test
    void shouldShareDisabledSingleton() {

        assertThat(CachedBehaviour.disabled()).isSameAs(CachedBehaviour.disabled());
    }

    @Test
    void shouldEnableStampedeProtectionByDefault() {

        assertThat(CachedBehaviour.defaults().stampedeProtection()).isTrue();
    }

    @Test
    void shouldCacheNullsByDefault() {

        assertThat(CachedBehaviour.defaults().cacheNulls()).isTrue();
    }

    @Test
    void shouldDisableStampedeProtectionWhenDisabled() {

        assertThat(CachedBehaviour.disabled().stampedeProtection()).isFalse();
    }

    @Test
    void shouldDefaultHttpCachePolicyToAuto() {

        assertThat(CachedBehaviour.defaults().httpCachePolicy()).isEqualTo(HttpCachePolicy.AUTO);
    }

    @Test
    void shouldExposeCustomCombination() {

        final CachedBehaviour custom = new CachedBehaviour(false, false, HttpCachePolicy.NO_STORE);

        assertThat(custom.stampedeProtection()).isFalse();
        assertThat(custom.cacheNulls()).isFalse();
        assertThat(custom.httpCachePolicy()).isEqualTo(HttpCachePolicy.NO_STORE);
    }
}
