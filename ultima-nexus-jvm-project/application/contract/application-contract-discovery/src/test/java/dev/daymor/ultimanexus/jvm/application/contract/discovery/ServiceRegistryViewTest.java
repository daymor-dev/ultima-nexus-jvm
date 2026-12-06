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

/**
 * Unit tests for {@link ServiceRegistryView}, covering the snapshot taken
 * through a resolver, reachability reporting, and that an unreachable
 * service is still listed rather than dropped.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ServiceRegistryViewTest {

    /** A configured, reachable service. */
    private static final String BILLING = "billing";

    /** A service with no configured instance. */
    private static final String MISSING = "logistics";

    /** The base URL the reachable service answers on. */
    private static final String BASE_URL = "https://billing.internal";

    /** The resolver every snapshot is taken through. */
    private final ServiceResolverPort resolver
        = new StaticServiceResolver(Map.of(BILLING, List.of(BASE_URL)), new RoundRobinInstanceSelector());

    @Test
    void shouldReportTheServiceAsReachableWhenItHasInstances() {

        final ServiceRegistryView view = ServiceRegistryView.of(resolver, List.of(BILLING));

        assertThat(view.entries()).singleElement().satisfies(entry -> {

            assertThat(entry.reachable()).isTrue();
            assertThat(entry.instanceCount()).isEqualTo(1);
        });
    }

    @Test
    void shouldReportTheInstanceAddressWhenTheServiceIsReachable() {

        final ServiceRegistryView view = ServiceRegistryView.of(resolver, List.of(BILLING));

        assertThat(view.entries().getFirst().instances()).extracting(ServiceInstance::baseUrl)
            .containsExactly(BASE_URL);
    }

    @Test
    void shouldStillListTheServiceWhenItHasNoInstance() {

        final ServiceRegistryView view = ServiceRegistryView.of(resolver, List.of(MISSING));

        assertThat(view.entries()).singleElement().satisfies(entry -> {

            assertThat(entry.service()).isEqualTo(MISSING);
            assertThat(entry.reachable()).isFalse();
            assertThat(entry.instanceCount()).isZero();
        });
    }

    @Test
    void shouldKeepTheOrderTheServicesWereSuppliedIn() {

        final ServiceRegistryView view = ServiceRegistryView.of(resolver, List.of(MISSING, BILLING));

        assertThat(view.entries()).extracting(ServiceRegistryView.Entry::service).containsExactly(MISSING, BILLING);
    }

    @Test
    void shouldReportNothingWhenNoServiceIsNamed() {

        assertThat(ServiceRegistryView.of(resolver, List.of()).entries()).isEmpty();
    }
}
