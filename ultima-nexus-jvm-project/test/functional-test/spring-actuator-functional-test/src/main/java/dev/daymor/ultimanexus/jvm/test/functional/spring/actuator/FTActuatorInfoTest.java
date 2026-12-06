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

import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpTestClient;
import dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpTestResult;

/**
 * Functional test interface for the
 * {@code /actuator/info} endpoint.
 *
 * <p>
 * Provides default tests that verify the endpoint returns a
 * {@code 200} JSON object containing the application metadata
 * declared in the configuration (e.g.
 * {@code info.app.name=...} in {@code application.properties}).
 * Each entry returned by
 * {@link FTActuatorTestBase#getExpectedApplicationMetadata()} is
 * asserted under the {@code $.app.<key>} JSON path.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * @AutoConfigureRestTestClient
 * class ActuatorFT implements FTActuatorInfoTest {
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
 *     // ... other template methods inherited from FTActuatorTestBase
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTActuatorTestBase
 * @since  0.9.0
 */
public interface FTActuatorInfoTest extends FTActuatorTestBase {

    /** JSON path prefix for application metadata keys under {@code $.app}. */
    String JSON_APP_PREFIX = "$.app.";

    /** JSON path to the {@code app} metadata block, present only when {@code info.app.*} is configured. */
    String JSON_APP = "$.app";

    /**
     * Skips the calling test when {@code /actuator/info} is not
     * exposed. Exposure is an application configuration choice
     * ({@code management.endpoints.web.exposure.include}); a
     * {@code 404} means the application chose not to expose it, which
     * is not a framework defect.
     */
    private void assumeInfoExposed() {

        final HttpTestResult<byte[]> probe
            = requestClient().get().uri(getInfoPath()).exchange().expectBody().returnResult();
        Assumptions.assumeFalse(probe.getStatus() == HttpStatus.NOT_FOUND,
            "/actuator/info is not exposed — skipping info assertions");
    }

    /**
     * Skips the calling test when the {@code app} metadata block is
     * absent. Whether {@code info.app.*} metadata is published is an
     * application configuration choice (the {@code info.app.*}
     * properties plus {@code management.info.env.enabled}); when it is
     * not configured the metadata assertions stand down.
     */
    private void assumeInfoMetadataPresent() {

        assumeInfoExposed();
        requestClient().get().uri(getInfoPath()).exchange().expectBody().jsonPath(JSON_APP).exists();
    }

    @Test
    @DisplayName("/actuator/info returns 200 with a JSON object")
    default void shouldReturnInfoEndpoint() {

        assumeInfoExposed();

        // Act / Assert
        requestClient().get().uri(getInfoPath()).exchange().expectStatus().isOk().expectBody().jsonPath("$").exists();
    }

    @Test
    @DisplayName("/actuator/info returns the configured application metadata")
    default void shouldIncludeApplicationMetadata() {

        assumeInfoMetadataPresent();

        // Arrange
        final HttpTestClient client = requestClient();

        // Act / Assert
        getExpectedApplicationMetadata().entrySet()
            .forEach(entry -> client.get()
                .uri(getInfoPath())
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath(JSON_APP_PREFIX + entry.getKey())
                .isEqualTo(entry.getValue()));
    }
}
