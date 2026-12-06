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

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cloud.client.DefaultServiceInstance;
import org.springframework.cloud.client.discovery.ReactiveDiscoveryClient;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.discovery.ReactiveServiceResolverPort;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.RoundRobinInstanceSelector;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.ServiceUnavailableException;

import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

/**
 * Unit tests for {@link ReactiveDiscoveryClientServiceResolver}, covering
 * emission of the resolved instance, the error signalled when a service has
 * no registered instance, and that the failure arrives as {@code onError}
 * rather than as a thrown exception.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class ReactiveDiscoveryClientServiceResolverTest {

    /** The logical service name under test. */
    private static final String BILLING = "billing";

    /** The host the registered instance answers on. */
    private static final String HOST = "billing-1.internal";

    /** The port the registered instance answers on. */
    private static final int PORT = 8080;

    /** The Spring Cloud reactive client the registry is queried through. */
    @Mock
    private ReactiveDiscoveryClient discoveryClient;

    @Test
    void shouldEmitTheResolvedInstanceWhenTheServiceIsRegistered() {

        given(discoveryClient.getInstances(BILLING))
            .willReturn(Flux.just(new DefaultServiceInstance(HOST, BILLING, HOST, PORT, false)));
        final ReactiveServiceResolverPort resolver
            = new ReactiveDiscoveryClientServiceResolver(discoveryClient, new RoundRobinInstanceSelector());

        StepVerifier.create(JdkFlowAdapter.flowPublisherToFlux(resolver.resolve(BILLING)))
            .expectNextMatches(instance -> ("http://" + HOST + ':' + PORT).equals(instance.baseUrl()))
            .verifyComplete();
    }

    @Test
    void shouldEmitEveryRegisteredInstanceWhenTheInstancesAreRequested() {

        given(discoveryClient.getInstances(BILLING))
            .willReturn(Flux.just(new DefaultServiceInstance(HOST, BILLING, HOST, PORT, false)));
        final ReactiveServiceResolverPort resolver
            = new ReactiveDiscoveryClientServiceResolver(discoveryClient, new RoundRobinInstanceSelector());

        StepVerifier.create(JdkFlowAdapter.flowPublisherToFlux(resolver.instances(BILLING)))
            .expectNextMatches(instances -> instances.size() == 1)
            .verifyComplete();
    }

    @Test
    void shouldSignalErrorWhenTheServiceHasNoRegisteredInstance() {

        given(discoveryClient.getInstances(BILLING)).willReturn(Flux.empty());
        final ReactiveServiceResolverPort resolver
            = new ReactiveDiscoveryClientServiceResolver(discoveryClient, new RoundRobinInstanceSelector());

        StepVerifier.create(JdkFlowAdapter.flowPublisherToFlux(resolver.resolve(BILLING)))
            .expectError(ServiceUnavailableException.class)
            .verify();
    }

    @Test
    void shouldEmitAnEmptyListWhenTheServiceHasNoRegisteredInstance() {

        given(discoveryClient.getInstances(BILLING)).willReturn(Flux.empty());
        final ReactiveServiceResolverPort resolver
            = new ReactiveDiscoveryClientServiceResolver(discoveryClient, new RoundRobinInstanceSelector());

        StepVerifier.create(JdkFlowAdapter.flowPublisherToFlux(resolver.instances(BILLING)))
            .expectNextMatches(List::isEmpty)
            .verifyComplete();
    }

    @Test
    void shouldNotQueryTheRegistryUntilSubscribed() {

        final ReactiveServiceResolverPort resolver
            = new ReactiveDiscoveryClientServiceResolver(discoveryClient, new RoundRobinInstanceSelector());

        resolver.resolve(BILLING);

        then(discoveryClient).shouldHaveNoInteractions();
    }
}
