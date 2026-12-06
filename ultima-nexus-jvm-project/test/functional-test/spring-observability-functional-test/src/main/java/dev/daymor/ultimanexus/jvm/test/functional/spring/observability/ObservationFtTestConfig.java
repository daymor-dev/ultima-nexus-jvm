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

package dev.daymor.ultimanexus.jvm.test.functional.spring.observability;

import io.micrometer.observation.ObservationRegistry;
import io.micrometer.observation.tck.TestObservationRegistry;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * Turnkey test configuration that contributes a
 * {@link TestObservationRegistry} so the framework's observation
 * auto-configuration wires the {@code ObservedAspect} and records
 * every observation opened by an {@code @Observed} service.
 *
 * <p>
 * The framework collects every {@code ObservationHandler} bean onto
 * the application's {@link ObservationRegistry}; supplying the test
 * registry as that {@code ObservationRegistry} lets a functional test
 * inspect the recorded observations after routing a request through
 * the HTTP stack. Import this alongside the database container config
 * and enable annotation-driven observations via a property on the
 * test class.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(
 *     webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
 *     properties = "management.observations.annotations.enabled=true")
 * @AutoConfigureRestTestClient
 * @Import({
 *     PostgresContainerTestConfig.class, ObservationFtTestConfig.class
 * })
 * class CompanyFT implements FTObservabilityTest {
 *     // template methods supplied by the generator
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    TestObservationRegistry
 * @since  0.9.0
 */
@TestConfiguration
public class ObservationFtTestConfig {

    /**
     * Registers the {@link TestObservationRegistry} as the
     * application's {@link ObservationRegistry} so the framework
     * observed-aspect records observations the test can assert.
     *
     * @return The test observation registry.
     */
    @Bean
    public TestObservationRegistry observationRegistry() {

        return TestObservationRegistry.create();
    }
}
