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

package dev.daymor.ultimanexus.jvm.application.contract.discovery;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ServiceInstance}, covering trailing-slash
 * normalisation of the base URL, defensive copying of the metadata, and the
 * required components.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ServiceInstanceTest {

    /** The logical service name under test. */
    private static final String BILLING = "billing";

    /** The normalised base URL every case expects. */
    private static final String BASE_URL = "https://billing.internal";

    /** The metadata key used by the defensive-copy case. */
    private static final String ZONE_KEY = "zone";

    /** The metadata value captured before the source is mutated. */
    private static final String ORIGINAL_ZONE = "eu-1";

    /** The instance identity used by the explicit-constructor cases. */
    private static final String INSTANCE_ID = "billing-1";

    @Test
    void shouldStripTheTrailingSlashWhenTheBaseUrlEndsWithOne() {

        final ServiceInstance instance = ServiceInstance.of(BILLING, BASE_URL + '/');

        assertThat(instance.baseUrl()).isEqualTo(BASE_URL);
    }

    @Test
    void shouldKeepTheBaseUrlWhenItHasNoTrailingSlash() {

        final ServiceInstance instance = ServiceInstance.of(BILLING, BASE_URL);

        assertThat(instance.baseUrl()).isEqualTo(BASE_URL);
    }

    @Test
    void shouldCarryNoMetadataWhenBuiltFromTheServiceAndBaseUrl() {

        final ServiceInstance instance = ServiceInstance.of(BILLING, BASE_URL);

        assertThat(instance.metadata()).isEmpty();
        assertThat(instance.instanceId()).isEqualTo(BASE_URL);
    }

    @Test
    void shouldNotReflectLaterSourceChangesWhenMetadataIsSupplied() {

        final Map<String, String> source = new LinkedHashMap<>();
        source.put(ZONE_KEY, ORIGINAL_ZONE);
        final ServiceInstance instance = new ServiceInstance(BILLING, INSTANCE_ID, BASE_URL, source);

        source.put(ZONE_KEY, "us-1");

        assertThat(instance.metadata()).containsExactly(Map.entry(ZONE_KEY, ORIGINAL_ZONE));
    }

    @Test
    void shouldRejectTheInstanceWhenTheBaseUrlIsMissing() {

        assertThatThrownBy(() -> new ServiceInstance(BILLING, INSTANCE_ID, null, Map.of()))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("baseUrl");
    }
}
