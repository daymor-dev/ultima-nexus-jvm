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

package dev.daymor.ultimanexus.jvm.test.functional.spring.http;

import java.util.List;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import dev.daymor.ultimanexus.jvm.application.contract.discovery.BlockingServiceResolverAdapter;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.ReactiveServiceResolverPort;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.ServiceInstance;
import dev.daymor.ultimanexus.jvm.application.contract.discovery.ServiceResolverPort;

/**
 * Points every outbound HTTP call of the application under test at a real
 * downstream service — an {@link HttpDownstream} started for the test context.
 *
 * <p>
 * Only service resolution is replaced: whatever logical service a generated
 * adapter names resolves to the downstream's base URL, and the application's
 * own HTTP client — its codecs, its status handling — does the rest. The
 * resolver is in memory, so resolving never blocks a reactive caller.
 * </p>
 *
 * {@snippet :
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * @Import({
 *     PostgresContainerTestConfig.class, HttpDownstreamTestConfig.class
 * })
 * class QuoteFT implements FTHttpDownstreamTest {
 *     // ...
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    HttpDownstream
 * @see    FTHttpDownstreamTest
 * @since  0.9.0
 */
@TestConfiguration(proxyBeanMethods = false)
public class HttpDownstreamTestConfig {

    /**
     * Starts the downstream service for the test context and stops it with the
     * context.
     *
     * {@snippet :
     *
     * HttpDownstream downstream = new HttpDownstreamTestConfig().httpDownstream();
     * }
     *
     * @return the running downstream service
     */
    @Bean(destroyMethod = "close")
    public HttpDownstream httpDownstream() {

        return HttpDownstream.start();
    }

    /**
     * Resolves every logical service to the downstream service.
     *
     * {@snippet :
     *
     * ServiceInstance instance = resolver.resolve("pricing");
     * }
     *
     * @param  downstream the running downstream service
     * @return            the resolver the application's blocking client uses
     */
    @Bean
    @Primary
    public ServiceResolverPort downstreamServiceResolver(final HttpDownstream downstream) {

        final String baseUrl = downstream.baseUrl();

        return new ServiceResolverPort() {

            @Override
            public List<ServiceInstance> instances(final String service) {

                return List.of(resolve(service));
            }

            @Override
            public ServiceInstance resolve(final String service) {

                return ServiceInstance.of(service, baseUrl);
            }
        };
    }

    /**
     * Resolves every logical service to the downstream service for the
     * application's reactive client.
     *
     * {@snippet :
     *
     * Flow.Publisher<ServiceInstance> instance = resolver.resolve("pricing");
     * }
     *
     * @param  downstreamServiceResolver the resolver pointing at the downstream service
     * @return                           the resolver the application's reactive client uses
     */
    @Bean
    @Primary
    public ReactiveServiceResolverPort downstreamReactiveServiceResolver(
        final ServiceResolverPort downstreamServiceResolver) {

        return new BlockingServiceResolverAdapter(downstreamServiceResolver);
    }
}
