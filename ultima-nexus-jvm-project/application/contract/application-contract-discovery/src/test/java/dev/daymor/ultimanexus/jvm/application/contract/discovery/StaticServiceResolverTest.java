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

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link StaticServiceResolver}, covering resolution from
 * configured base URLs, load-balancing across several configured instances,
 * and the failure raised for an unconfigured service.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StaticServiceResolverTest {

    /** The logical service name under test. */
    private static final String BILLING = "billing";

    /** The first configured base URL. */
    private static final String FIRST_URL = "https://billing-1.internal";

    /** The second configured base URL. */
    private static final String SECOND_URL = "https://billing-2.internal";

    @Test
    void shouldResolveTheConfiguredInstanceWhenTheServiceIsConfigured() {

        final ServiceResolverPort resolver
            = new StaticServiceResolver(Map.of(BILLING, List.of(FIRST_URL)), new RoundRobinInstanceSelector());

        final ServiceInstance resolved = resolver.resolve(BILLING);

        assertThat(resolved.baseUrl()).isEqualTo(FIRST_URL);
        assertThat(resolved.service()).isEqualTo(BILLING);
    }

    @Test
    void shouldReturnEveryConfiguredInstanceWhenTheServiceListsSeveral() {

        final ServiceResolverPort resolver = new StaticServiceResolver(Map.of(BILLING, List.of(FIRST_URL, SECOND_URL)),
            new RoundRobinInstanceSelector());

        final List<ServiceInstance> instances = resolver.instances(BILLING);

        assertThat(instances).extracting(ServiceInstance::baseUrl).containsExactly(FIRST_URL, SECOND_URL);
    }

    @Test
    void shouldAlternateInstancesWhenTheServiceListsSeveral() {

        final ServiceResolverPort resolver = new StaticServiceResolver(Map.of(BILLING, List.of(FIRST_URL, SECOND_URL)),
            new RoundRobinInstanceSelector());

        final String first = resolver.resolve(BILLING).baseUrl();
        final String second = resolver.resolve(BILLING).baseUrl();

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void shouldReturnNoInstanceWhenTheServiceIsNotConfigured() {

        final ServiceResolverPort resolver = new StaticServiceResolver(Map.of(), new RoundRobinInstanceSelector());

        assertThat(resolver.instances(BILLING)).isEmpty();
    }

    @Test
    void shouldFailWithTheServiceNameWhenTheServiceIsNotConfigured() {

        final ServiceResolverPort resolver = new StaticServiceResolver(Map.of(), new RoundRobinInstanceSelector());

        assertThatThrownBy(() -> resolver.resolve(BILLING)).isInstanceOf(ServiceUnavailableException.class)
            .hasMessageContaining(BILLING)
            .extracting(exception -> ((ServiceUnavailableException) exception).getService())
            .isEqualTo(BILLING);
    }
}
