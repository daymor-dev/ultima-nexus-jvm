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

package dev.daymor.ultimanexus.jvm.infrastructure.discovery.cloud;

import java.net.URI;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cloud.client.DefaultServiceInstance;
import org.springframework.cloud.client.discovery.DiscoveryClient;

import dev.daymor.ultimanexus.jvm.application.contract.discovery.RoundRobinInstanceSelector;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.ServiceInstance;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.ServiceResolverPort;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.ServiceUnavailableException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

// Vendor type-name collision: the framework's ServiceInstance is imported; Spring
// Cloud's org.springframework.cloud.client.ServiceInstance is referenced by FQN.

/**
 * Unit tests for {@link DiscoveryClientServiceResolver}, covering mapping of
 * registry instances onto the neutral contract, load-balancing across live
 * instances, the failure raised when a service has none, and that the
 * registry is consulted on every call rather than cached.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class DiscoveryClientServiceResolverTest {

    /** The logical service name under test. */
    private static final String BILLING = "billing";

    /** The host the first registered instance answers on. */
    private static final String FIRST_HOST = "billing-1.internal";

    /** The host the second registered instance answers on. */
    private static final String SECOND_HOST = "billing-2.internal";

    /** The port every registered instance answers on. */
    private static final int PORT = 8080;

    /** The registry metadata key asserted to travel across. */
    private static final String ZONE_KEY = "zone";

    /** The registry metadata value asserted to travel across. */
    private static final String ZONE_VALUE = "eu-1";

    /** The Spring Cloud client the registry is queried through. */
    @Mock
    private DiscoveryClient discoveryClient;

    @Test
    void shouldMapTheRegistryInstanceWhenTheServiceIsRegistered() {

        given(discoveryClient.getInstances(BILLING)).willReturn(List.of(instance(FIRST_HOST)));
        final ServiceResolverPort resolver
            = new DiscoveryClientServiceResolver(discoveryClient, new RoundRobinInstanceSelector());

        final ServiceInstance resolved = resolver.resolve(BILLING);

        assertThat(resolved.baseUrl()).isEqualTo("http://" + FIRST_HOST + ':' + PORT);
        assertThat(resolved.service()).isEqualTo(BILLING);
    }

    @Test
    void shouldCarryTheRegistryMetadataWhenTheInstanceHasSome() {

        final DefaultServiceInstance registered = instance(FIRST_HOST);
        registered.getMetadata().put(ZONE_KEY, ZONE_VALUE);
        given(discoveryClient.getInstances(BILLING)).willReturn(List.of(registered));
        final ServiceResolverPort resolver
            = new DiscoveryClientServiceResolver(discoveryClient, new RoundRobinInstanceSelector());

        final ServiceInstance resolved = resolver.resolve(BILLING);

        assertThat(resolved.metadata()).containsEntry(ZONE_KEY, ZONE_VALUE);
    }

    @Test
    void shouldAlternateInstancesWhenTheServiceHasSeveral() {

        given(discoveryClient.getInstances(BILLING)).willReturn(List.of(instance(FIRST_HOST), instance(SECOND_HOST)));
        final ServiceResolverPort resolver
            = new DiscoveryClientServiceResolver(discoveryClient, new RoundRobinInstanceSelector());

        final String first = resolver.resolve(BILLING).baseUrl();
        final String second = resolver.resolve(BILLING).baseUrl();

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void shouldFailWhenTheServiceHasNoRegisteredInstance() {

        given(discoveryClient.getInstances(BILLING)).willReturn(List.of());
        final ServiceResolverPort resolver
            = new DiscoveryClientServiceResolver(discoveryClient, new RoundRobinInstanceSelector());

        assertThatThrownBy(() -> resolver.resolve(BILLING)).isInstanceOf(ServiceUnavailableException.class)
            .hasMessageContaining(BILLING);
    }

    @Test
    void shouldQueryTheRegistryOnEveryResolutionSoInstanceChangesTakeEffect() {

        given(discoveryClient.getInstances(BILLING)).willReturn(List.of(instance(FIRST_HOST)))
            .willReturn(List.of(instance(SECOND_HOST)));
        final ServiceResolverPort resolver
            = new DiscoveryClientServiceResolver(discoveryClient, new RoundRobinInstanceSelector());

        final String first = resolver.resolve(BILLING).baseUrl();
        final String second = resolver.resolve(BILLING).baseUrl();

        assertThat(first).contains(FIRST_HOST);
        assertThat(second).contains(SECOND_HOST);
    }

    @Test
    void shouldSkipTheInstanceWhenItExposesNoUri() {

        given(discoveryClient.getInstances(BILLING)).willReturn(List.of(new UriLessServiceInstance()));
        final ServiceResolverPort resolver
            = new DiscoveryClientServiceResolver(discoveryClient, new RoundRobinInstanceSelector());

        assertThat(resolver.instances(BILLING)).isEmpty();
    }

    private static DefaultServiceInstance instance(final String host) {

        return new DefaultServiceInstance(host, BILLING, host, PORT, false);
    }

    /**
     * A registry instance exposing no URI, as a registry can report for an
     * entry that is registered but not yet addressable.
     */
    private static final class UriLessServiceInstance implements org.springframework.cloud.client.ServiceInstance {

        @Override
        public String getServiceId() {

            return BILLING;
        }

        @Override
        public String getHost() {

            return "";
        }

        @Override
        public int getPort() {

            return 0;
        }

        @Override
        public boolean isSecure() {

            return false;
        }

        @Override
        public URI getUri() {

            return null;
        }

        @Override
        public Map<String, String> getMetadata() {

            return Map.of();
        }
    }
}
