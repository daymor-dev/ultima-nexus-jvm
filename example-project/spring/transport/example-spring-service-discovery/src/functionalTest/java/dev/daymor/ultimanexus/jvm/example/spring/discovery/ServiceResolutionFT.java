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

package dev.daymor.ultimanexus.jvm.example.spring.discovery;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import dev.daymor.ultimanexus.jvm.application.contract.discovery.ServiceInstance;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.ServiceResolverPort;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.ServiceUnavailableException;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Functional test proving the application resolves a {@code @CallHttp}
 * logical service name to the configured live instances and spreads calls
 * across them, with the full application context wired.
 *
 * <p>
 * Asserts the resolver the generated output adapter actually injects, rather
 * than a resolver built in the test: what matters is that the auto-config
 * wired one over this application's own properties.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerTestConfig.class)
@ActiveProfiles("test")
class ServiceResolutionFT {

    /** The logical service the Order entity calls. */
    private static final String BILLING = "billing";

    /** The number of instances configured for that service. */
    private static final int CONFIGURED_INSTANCES = 2;

    /** The resolver the generated output adapter resolves its target through. */
    @Autowired
    private ServiceResolverPort resolver;

    @Test
    void shouldKnowEveryConfiguredInstanceOfTheLogicalService() {

        final List<ServiceInstance> instances = resolver.instances(BILLING);

        assertThat(instances).hasSize(CONFIGURED_INSTANCES);
    }

    @Test
    void shouldSpreadConsecutiveCallsAcrossTheConfiguredInstances() {

        final String first = resolver.resolve(BILLING).baseUrl();
        final String second = resolver.resolve(BILLING).baseUrl();

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void shouldResolveEveryCallToOneOfTheConfiguredInstances() {

        final List<String> configured = resolver.instances(BILLING).stream().map(ServiceInstance::baseUrl).toList();

        assertThat(resolver.resolve(BILLING).baseUrl()).isIn(configured);
    }

    @Test
    void shouldFailWithTheServiceNameWhenTheServiceIsNotConfigured() {

        final String unknown = "unconfigured";

        assertThatThrownBy(() -> resolver.resolve(unknown)).isInstanceOf(ServiceUnavailableException.class)
            .hasMessageContaining(unknown);
    }
}
