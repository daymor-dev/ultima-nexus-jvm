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
 * Unit tests for {@link CachedConfig}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CachedConfigTest {

    /** Sample explicit TTL. */
    private static final String SAMPLE_TTL = "30m";

    /** Sample explicit region prefix. */
    private static final String SAMPLE_REGION_PREFIX = "tenant-companies";

    @Test
    void shouldReturnDisabledSingleton() {

        assertThat(CachedConfig.disabled()).isSameAs(CachedConfig.disabled());
    }

    @Test
    void shouldExposeInertDisabledState() {

        final CachedConfig disabled = CachedConfig.disabled();

        assertThat(disabled.enabled()).isFalse();
        assertThat(disabled.ttl()).isEmpty();
        assertThat(disabled.regionPrefix()).isEmpty();
        assertThat(disabled.jpaEnabled()).isFalse();
        assertThat(disabled.serviceEnabled()).isFalse();
        assertThat(disabled.operations()).isSameAs(CacheOperationsConfig.none());
        assertThat(disabled.stampedeProtection()).isFalse();
        assertThat(disabled.cacheNulls()).isTrue();
        assertThat(disabled.emitsJpaAnnotations()).isFalse();
        assertThat(disabled.emitsServiceAnnotations()).isFalse();
    }

    @Test
    void shouldEmitJpaAnnotationsWhenEnabledAndJpaTierOn() {

        final CachedConfig enabled
            = new CachedConfig(true, "", "", true, false, CacheOperationsConfig.none(), CachedBehaviour.defaults());

        assertThat(enabled.emitsJpaAnnotations()).isTrue();
        assertThat(enabled.emitsServiceAnnotations()).isFalse();
    }

    @Test
    void shouldSuppressJpaAnnotationsWhenJpaTierOff() {

        final CachedConfig serviceOnly
            = new CachedConfig(true, "", "", false, true, CacheOperationsConfig.all(), CachedBehaviour.defaults());

        assertThat(serviceOnly.emitsJpaAnnotations()).isFalse();
        assertThat(serviceOnly.emitsServiceAnnotations()).isTrue();
    }

    @Test
    void shouldSuppressServiceAnnotationsWhenAllOperationsOptedOut() {

        final CachedConfig serviceWithoutOps
            = new CachedConfig(true, "", "", true, true, CacheOperationsConfig.none(), CachedBehaviour.defaults());

        assertThat(serviceWithoutOps.emitsJpaAnnotations()).isTrue();
        assertThat(serviceWithoutOps.emitsServiceAnnotations()).isFalse();
    }

    @Test
    void shouldEmitServiceAnnotationsWhenAtLeastOneOperationCached() {

        final CacheOperationsConfig onlyFindById = new CacheOperationsConfig(true, false, false, false, false);
        final CachedConfig single
            = new CachedConfig(true, "", "", true, true, onlyFindById, CachedBehaviour.defaults());

        assertThat(single.emitsServiceAnnotations()).isTrue();
    }

    @Test
    void shouldRetainExplicitTtlAndRegionPrefix() {

        final CachedConfig explicit = new CachedConfig(true, SAMPLE_TTL, SAMPLE_REGION_PREFIX, true, true,
            CacheOperationsConfig.all(), CachedBehaviour.defaults());

        assertThat(explicit.ttl()).isEqualTo(SAMPLE_TTL);
        assertThat(explicit.regionPrefix()).isEqualTo(SAMPLE_REGION_PREFIX);
    }

    @Test
    void shouldDelegateStampedeProtectionAndCacheNullsToBehaviourBundle() {

        final CachedBehaviour behaviour = new CachedBehaviour(false, false, HttpCachePolicy.AUTO);
        final CachedConfig config = new CachedConfig(true, "", "", true, true, CacheOperationsConfig.all(), behaviour);

        assertThat(config.stampedeProtection()).isFalse();
        assertThat(config.cacheNulls()).isFalse();
    }

    @Test
    void shouldDelegateHttpCachePolicyToBehaviourBundle() {

        final CachedBehaviour behaviour = new CachedBehaviour(true, true, HttpCachePolicy.NO_STORE);
        final CachedConfig config = new CachedConfig(true, "", "", true, true, CacheOperationsConfig.all(), behaviour);

        assertThat(config.httpCachePolicy()).isEqualTo(HttpCachePolicy.NO_STORE);
    }
}
