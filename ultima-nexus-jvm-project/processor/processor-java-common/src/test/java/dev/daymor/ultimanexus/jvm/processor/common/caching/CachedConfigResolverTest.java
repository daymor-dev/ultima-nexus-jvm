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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.CacheTier;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link CachedConfigResolver} covering the {@code @Cached}
 * attributes, the per-operation overrides, and the absent-annotation default.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CachedConfigResolverTest {

    /** The {@code @Cached} annotation FQN. */
    private static final String CACHED_FQN = "dev.daymor.ultimanexus.jvm.annotation.Cached";

    /** An explicit time-to-live. */
    private static final String TTL_THIRTY_MINUTES = "30m";

    /** An explicit cache-region prefix. */
    private static final String REGION_PREFIX_CUSTOM = "tenant-companies";

    /** The nested per-operation attribute name. */
    private static final String OPERATIONS_ATTR = "operations";

    /** The {@code findAll} operation attribute name. */
    private static final String FIND_ALL_ATTR = "findAll";

    @Test
    void shouldReturnDisabledWhenAnnotationAbsent() {

        // Arrange, Act
        final CachedConfig config = CachedConfigResolver.resolve(typeWith());

        // Assert
        assertThat(config.enabled()).isFalse();
        assertThat(config).isSameAs(CachedConfig.disabled());
    }

    @Test
    void shouldReturnEnabledWithDefaultsWhenBareAnnotation() {

        // Arrange, Act
        final CachedConfig config = CachedConfigResolver.resolve(typeWith(cached()));

        // Assert
        assertThat(config.enabled()).isTrue();
        assertThat(config.ttl()).isEmpty();
        assertThat(config.regionPrefix()).isEmpty();
        assertThat(config.jpaEnabled()).isTrue();
        assertThat(config.serviceEnabled()).isTrue();
        assertThat(config.operations()).isSameAs(CacheOperationsConfig.all());
    }

    @Test
    void shouldReadExplicitTtl() {

        // Arrange, Act
        final CachedConfig config = CachedConfigResolver.resolve(typeWith(cached().with("ttl", TTL_THIRTY_MINUTES)));

        // Assert
        assertThat(config.ttl()).isEqualTo(TTL_THIRTY_MINUTES);
    }

    @Test
    void shouldReadExplicitRegionPrefix() {

        // Arrange, Act
        final CachedConfig config
            = CachedConfigResolver.resolve(typeWith(cached().with("regionPrefix", REGION_PREFIX_CUSTOM)));

        // Assert
        assertThat(config.regionPrefix()).isEqualTo(REGION_PREFIX_CUSTOM);
    }

    @Test
    void shouldDisableJpaTierWhenSetToOff() {

        // Arrange, Act
        final CachedConfig config = CachedConfigResolver.resolve(typeWith(cached().with("jpa", CacheTier.OFF.name())));

        // Assert
        assertThat(config.enabled()).isTrue();
        assertThat(config.jpaEnabled()).isFalse();
        assertThat(config.serviceEnabled()).isTrue();
        assertThat(config.emitsJpaAnnotations()).isFalse();
        assertThat(config.emitsServiceAnnotations()).isTrue();
    }

    @Test
    void shouldDisableServiceTierWhenSetToOff() {

        // Arrange, Act
        final CachedConfig config
            = CachedConfigResolver.resolve(typeWith(cached().with("service", CacheTier.OFF.name())));

        // Assert
        assertThat(config.serviceEnabled()).isFalse();
        assertThat(config.emitsServiceAnnotations()).isFalse();
    }

    @Test
    void shouldReadPerOperationOverridesAndKeepUnsetOperationsOn() {

        // Arrange, Act
        final CachedConfig config
            = CachedConfigResolver.resolve(typeWith(cachedWithOperations(Map.of(FIND_ALL_ATTR, CacheTier.OFF))));

        // Assert
        assertThat(config.operations().findById()).isTrue();
        assertThat(config.operations().findAll()).isFalse();
        assertThat(config.operations().existsById()).isTrue();
        assertThat(config.operations().aggregate()).isTrue();
    }

    @Test
    void shouldDisableEveryOperationWhenAllSetToOff() {

        // Arrange
        final Map<String, CacheTier> overrides = new LinkedHashMap<>();
        overrides.put("findById", CacheTier.OFF);
        overrides.put(FIND_ALL_ATTR, CacheTier.OFF);
        overrides.put("existsById", CacheTier.OFF);
        overrides.put("aggregate", CacheTier.OFF);
        overrides.put("count", CacheTier.OFF);

        // Act
        final CachedConfig config = CachedConfigResolver.resolve(typeWith(cachedWithOperations(overrides)));

        // Assert
        assertThat(config.operations().any()).isFalse();
        assertThat(config.emitsServiceAnnotations()).isFalse();
    }

    @Test
    void shouldReadStampedeProtectionFlag() {

        // Arrange, Act
        final CachedConfig config
            = CachedConfigResolver.resolve(typeWith(cached().with("stampedeProtection", Boolean.FALSE)));

        // Assert
        assertThat(config.stampedeProtection()).isFalse();
    }

    @Test
    void shouldReadCacheNullsFlag() {

        // Arrange, Act
        final CachedConfig config = CachedConfigResolver.resolve(typeWith(cached().with("cacheNulls", Boolean.FALSE)));

        // Assert
        assertThat(config.cacheNulls()).isFalse();
    }

    @Test
    void shouldTolerateUnknownAttributesForForwardCompatibility() {

        // Arrange, Act
        final CachedConfig config = CachedConfigResolver.resolve(typeWith(cached().with("futureAttribute", "ignored")));

        // Assert
        assertThat(config.enabled()).isTrue();
        assertThat(config.jpaEnabled()).isTrue();
        assertThat(config.serviceEnabled()).isTrue();
    }

    private static FakeSourceAnnotation cached() {

        return FakeSourceAnnotation.of(CACHED_FQN);
    }

    private static FakeSourceAnnotation cachedWithOperations(final Map<String, CacheTier> overrides) {

        FakeSourceAnnotation operations = FakeSourceAnnotation.of(CACHED_FQN + ".Operations");

        for (final Map.Entry<String, CacheTier> entry: overrides.entrySet()) {

            operations = operations.with(entry.getKey(), entry.getValue().name());
        }
        return cached().with(OPERATIONS_ATTR, operations);
    }

    private static SourceType typeWith(final FakeSourceAnnotation... annotations) {

        FakeSourceType type = FakeSourceType.of("com.example.Company", SourceShape.RECORD, List.of(), List.of());

        for (final FakeSourceAnnotation annotation: annotations) {

            type = type.withAnnotation(annotation);
        }
        return type;
    }
}
