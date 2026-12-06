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

package dev.daymor.ultimanexus.jvm.configuration.spring.discovery;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.cloud.client.DefaultServiceInstance;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.discovery.InstanceSelector;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.ReactiveServiceResolverPort;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.RoundRobinInstanceSelector;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.ServiceResolverPort;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.StaticServiceResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.discovery.cloud.DiscoveryClientServiceResolver;

import static org.assertj.core.api.Assertions.assertThat;

// Spring Cloud's org.springframework.cloud.client.ServiceInstance is referenced by
// FQN in the stub client, so it does not collide with the framework's own type.

/**
 * Boot-context tests proving the discovery auto-config registers the
 * configured static resolver by default, swaps in the registry-backed
 * resolver when a discovery client is present, and backs off entirely when
 * the application supplies its own.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DiscoveryAutoConfigTest {

    /** The logical service name under test. */
    private static final String BILLING = "billing";

    /** The configured base URL. */
    private static final String BASE_URL = "https://billing.internal";

    /** The host a registered instance answers on. */
    private static final String REGISTRY_HOST = "billing-1.internal";

    /** The port a registered instance answers on. */
    private static final int PORT = 8080;

    /** Boot-context runner with the discovery auto-configs. */
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(CloudDiscoveryAutoConfig.BlockingDiscoveryConfiguration.class,
            CloudDiscoveryAutoConfig.ReactiveDiscoveryConfiguration.class, DiscoveryAutoConfig.class));

    @Test
    void shouldRegisterTheConfiguredResolverWhenNoRegistryIsPresent() {

        runner.run(context -> assertThat(context.getBean(ServiceResolverPort.class))
            .isInstanceOf(StaticServiceResolver.class));
    }

    @Test
    void shouldResolveFromConfigurationWhenNoRegistryIsPresent() {

        runner.withPropertyValues("ultima-nexus.http.services." + BILLING + ".base-url=" + BASE_URL)
            .run(context -> assertThat(context.getBean(ServiceResolverPort.class).resolve(BILLING).baseUrl())
                .isEqualTo(BASE_URL));
    }

    @Test
    void shouldRegisterTheRoundRobinSelectorByDefault() {

        runner.run(context -> assertThat(context.getBean(InstanceSelector.class))
            .isInstanceOf(RoundRobinInstanceSelector.class));
    }

    @Test
    void shouldRegisterTheReactiveResolverAlongsideTheBlockingOne() {

        runner.run(context -> assertThat(context).hasSingleBean(ReactiveServiceResolverPort.class));
    }

    @Test
    void shouldSwapInTheRegistryResolverWhenTheDiscoveryClientIsPresent() {

        runner.withUserConfiguration(RegistryConfig.class)
            .run(context -> assertThat(context.getBean(ServiceResolverPort.class))
                .isInstanceOf(DiscoveryClientServiceResolver.class));
    }

    @Test
    void shouldResolveFromTheRegistryWhenTheDiscoveryClientIsPresent() {

        runner.withUserConfiguration(RegistryConfig.class)
            .run(context -> assertThat(context.getBean(ServiceResolverPort.class).resolve(BILLING).baseUrl())
                .isEqualTo("http://" + REGISTRY_HOST + ':' + PORT));
    }

    @Test
    void shouldBackOffWhenTheApplicationDeclaresItsOwnResolver() {

        runner.withUserConfiguration(CustomResolverConfig.class)
            .run(context -> assertThat(context).hasSingleBean(ServiceResolverPort.class).hasBean("customResolver"));
    }

    /**
     * Supplies a registry client, standing in for a Consul, Eureka, or
     * Kubernetes discovery starter on the classpath.
     */
    @Configuration
    static class RegistryConfig {

        @Bean
        DiscoveryClient discoveryClient() {

            return new StubDiscoveryClient();
        }
    }

    /**
     * Supplies an application-owned resolver, which must win over both
     * framework defaults.
     */
    @Configuration
    static class CustomResolverConfig {

        @Bean
        ServiceResolverPort customResolver() {

            return new StaticServiceResolver(Map.of(), new RoundRobinInstanceSelector());
        }
    }

    /**
     * A discovery client answering with one fixed instance.
     */
    private static final class StubDiscoveryClient implements DiscoveryClient {

        @Override
        public String description() {

            return "stub";
        }

        @Override
        public List<org.springframework.cloud.client.ServiceInstance> getInstances(final String serviceId) {

            return List.of(new DefaultServiceInstance(REGISTRY_HOST, serviceId, REGISTRY_HOST, PORT, false));
        }

        @Override
        public List<String> getServices() {

            return List.of(BILLING);
        }
    }
}
