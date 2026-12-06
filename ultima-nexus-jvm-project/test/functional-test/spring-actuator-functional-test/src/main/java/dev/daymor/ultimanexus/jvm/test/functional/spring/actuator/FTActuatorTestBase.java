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

package dev.daymor.ultimanexus.jvm.test.functional.spring.actuator;

import java.util.Map;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

/**
 * Base interface for Spring Boot Actuator functional tests.
 *
 * <p>
 * Extends {@link FTTestBase} with template methods specific to
 * actuator-endpoint assertions: pointing at the
 * {@code /actuator/health} and {@code /actuator/info} paths, and
 * supplying the expected application metadata
 * (name / version / description) that the
 * {@code /actuator/info} endpoint should return. When a concrete
 * test class implements multiple actuator FT interfaces, these
 * methods only need to be implemented once.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * @AutoConfigureRestTestClient
 * class CompanyFT implements FTActuatorHealthTest, FTActuatorInfoTest {
 *
 *     @Override
 *     public String getHealthCheckPath() {
 *
 *         return "/actuator/health";
 *     }
 *
 *     @Override
 *     public String getInfoPath() {
 *
 *         return "/actuator/info";
 *     }
 *
 *     @Override
 *     public Map<String, String> getExpectedApplicationMetadata() {
 *
 *         return Map.of("name", "company-api", "version", "1.0.0");
 *     }
 *
 *     // ... other template methods inherited from FTTestBase
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @since  0.9.0
 */
public interface FTActuatorTestBase extends FTTestBase {

    /**
     * Returns the path of the actuator health endpoint, typically
     * {@code "/actuator/health"}.
     *
     * @return The health-check endpoint path.
     */
    String getHealthCheckPath();

    /**
     * Returns the path of the actuator info endpoint, typically
     * {@code "/actuator/info"}.
     *
     * @return The info endpoint path.
     */
    String getInfoPath();

    /**
     * Returns the application metadata that
     * {@code /actuator/info} is expected to return, keyed by the
     * top-level info section name (e.g. {@code "name"},
     * {@code "version"}, {@code "description"}).
     *
     * @return A map of expected metadata key-value pairs.
     */
    Map<String, String> getExpectedApplicationMetadata();
}
