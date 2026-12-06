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

package dev.daymor.ultimanexus.jvm.configuration.spring.cache;

import java.time.Duration;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.configuration.spring.cache.CacheProperties.RegionProperties;
import dev.daymor.ultimanexus.jvm.configuration.spring.cache.CacheProperties.TenantProperties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Pure-record unit tests for the {@link CacheProperties} canonical
 * constructor proving the {@code regions} map is defensively copied:
 * mutating the source after construction does not leak through, and
 * the returned map rejects every mutation attempt. Regression here
 * would let callers tamper with the framework's cache configuration
 * after binding, defeating the immutability contract.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CachePropertiesTest {

    /** Default TTL used for fixture construction. */
    private static final Duration TTL = Duration.ofMinutes(10);

    /** Default per-region max size. */
    private static final long MAX_SIZE = 10_000L;

    /** Region name used in defensive-copy assertions. */
    private static final String REGION_COMPANY = "company";

    /** Region name added to the source AFTER record construction (must not leak). */
    private static final String REGION_LEAKED = "leaked";

    /** First region key for the insertion-order assertion. */
    private static final String REGION_ALPHA = "alpha";

    /** Second region key for the insertion-order assertion. */
    private static final String REGION_BETA = "beta";

    /** Third region key for the insertion-order assertion. */
    private static final String REGION_GAMMA = "gamma";

    @Test
    void shouldDefensivelyCopyRegionsMapWhenSourceMutatedAfterConstruction() {

        // Arrange
        final Map<String, RegionProperties> source = new HashMap<>();
        source.put(REGION_COMPANY, new RegionProperties(TTL, MAX_SIZE));
        final CacheProperties properties
            = new CacheProperties(true, true, TTL, MAX_SIZE, source, new TenantProperties(false));

        // Act
        source.put(REGION_LEAKED, new RegionProperties(TTL, MAX_SIZE));

        // Assert
        assertThat(properties.regions()).containsOnlyKeys(REGION_COMPANY).doesNotContainKey(REGION_LEAKED);
    }

    @Test
    void shouldReturnImmutableRegionsMapWhenAttemptingMutation() {

        // Arrange
        final Map<String, RegionProperties> source = new LinkedHashMap<>();
        source.put(REGION_COMPANY, new RegionProperties(TTL, MAX_SIZE));
        final CacheProperties properties
            = new CacheProperties(true, true, TTL, MAX_SIZE, source, new TenantProperties(false));

        // Act / Assert
        assertThatThrownBy(() -> properties.regions().put(REGION_LEAKED, new RegionProperties(TTL, MAX_SIZE)))
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void shouldPreserveInsertionOrderWhenSourceIsLinkedHashMap() {

        // Arrange
        final Map<String, RegionProperties> source = new LinkedHashMap<>();
        source.put(REGION_ALPHA, new RegionProperties(TTL, MAX_SIZE));
        source.put(REGION_BETA, new RegionProperties(TTL, MAX_SIZE));
        source.put(REGION_GAMMA, new RegionProperties(TTL, MAX_SIZE));

        // Act
        final CacheProperties properties
            = new CacheProperties(true, true, TTL, MAX_SIZE, source, new TenantProperties(false));

        // Assert
        assertThat(properties.regions().keySet()).containsExactly(REGION_ALPHA, REGION_BETA, REGION_GAMMA);
    }

    @Test
    void shouldAcceptEmptyRegionsMap() {

        // Arrange / Act
        final CacheProperties properties
            = new CacheProperties(true, true, TTL, MAX_SIZE, Map.of(), new TenantProperties(false));

        // Assert
        assertThat(properties.regions()).isEmpty();
    }
}
