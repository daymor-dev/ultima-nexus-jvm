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

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Replaces the application's outbound {@code HttpClientPort} with a
 * {@link RecordingHttpClientPort}, so a functional test drives the real
 * {@code @CallHttp} write path without a downstream service listening.
 *
 * <p>
 * The generated functional test imports this configuration whenever the entity's
 * adapter plan calls an HTTP service. Every layer the application generates —
 * controller, input adapter, service weave, output port — runs unchanged; only
 * the network boundary is substituted, exactly as
 * {@code PostgresContainerTestConfig} substitutes the database boundary.
 * </p>
 *
 * {@snippet :
 * @SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
 * @Import({
 *     PostgresContainerTestConfig.class, HttpClientStubTestConfig.class
 * })
 * class ShipmentFT {
 *     // the @CallHttp side effect runs against the recording port
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    RecordingHttpClientPort
 * @since  0.9.0
 */
@TestConfiguration(proxyBeanMethods = false)
public class HttpClientStubTestConfig {

    /**
     * Registers the recording port as the primary {@code HttpClientPort}, taking
     * precedence over the auto-configured transport.
     *
     * @return the recording port the test can assert against.
     */
    @Bean
    @Primary
    public RecordingHttpClientPort recordingHttpClientPort() {

        return new RecordingHttpClientPort();
    }
}
