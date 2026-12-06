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

import dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpTestResult;

/**
 * Functional test interface for the
 * {@code /actuator/health} endpoint.
 *
 * <p>
 * Provides default tests that verify the endpoint returns
 * {@code 200} with {@code status: UP} and that the
 * {@code components} block reports {@code UP} for the standard
 * sub-components ({@code db}, {@code diskSpace},
 * {@code livenessState}, {@code readinessState}).
 * </p>
 *
 * <p>
 * Whether the endpoint is reachable and whether component details
 * are shown are application configuration choices
 * ({@code management.endpoints.web.exposure.include} and
 * {@code management.endpoint.health.show-details}), not framework
 * defects. The endpoint-level test stands down when the endpoint is
 * not exposed ({@code 404}); the component-detail tests stand down
 * additionally when details are not shown (no {@code components}
 * block).
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * @AutoConfigureRestTestClient
 * @Import(PostgresContainerTestConfig.class)
 * class ActuatorFT implements FTActuatorHealthTest {
 *
 *     @Override
 *     public String getHealthCheckPath() {
 *
 *         return "/actuator/health";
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
public interface FTActuatorHealthTest extends FTActuatorTestBase {

    /** Expected top-level {@code status} value. */
    String STATUS_UP = "UP";

    /** JSON path for the top-level status field. */
    String JSON_STATUS = "$.status";

    /** JSON path for the database component status. */
    String JSON_COMPONENT_DB_STATUS = "$.components.db.status";

    /** JSON path for the disk-space component status. */
    String JSON_COMP_DISK_STATUS = "$.components.diskSpace.status";

    /** JSON path for the liveness-state component status. */
    String JSON_COMPONENT_LIVENESS_STATUS = "$.components.livenessState.status";

    /** JSON path for the readiness-state component status. */
    String JSON_COMP_READINESS_STATUS = "$.components.readinessState.status";

    /** JSON path to the {@code components} block, present only when health details are shown. */
    String JSON_COMPONENTS = "$.components";

    /**
     * Skips the calling test when {@code /actuator/health} is not
     * exposed. Exposure is an application configuration choice
     * ({@code management.endpoints.web.exposure.include}); a
     * {@code 404} means the application chose not to expose it, which
     * is not a framework defect.
     */
    private void assumeHealthExposed() {

        final HttpTestResult<byte[]> probe
            = requestClient().get().uri(getHealthCheckPath()).exchange().expectBody().returnResult();
        Assumptions.assumeFalse(probe.getStatus() == HttpStatus.NOT_FOUND,
            "/actuator/health is not exposed — skipping health assertions");
    }

    /**
     * Skips the calling test when the {@code components} block is
     * absent. Whether per-component health is shown is an application
     * configuration choice
     * ({@code management.endpoint.health.show-details}); when details
     * are hidden the response carries only the top-level
     * {@code status}, so the component assertions stand down.
     */
    private void assumeHealthDetailsShown() {

        assumeHealthExposed();
        requestClient().get().uri(getHealthCheckPath()).exchange().expectBody().jsonPath(JSON_COMPONENTS).exists();
    }

    @Test
    @DisplayName("/actuator/health returns 200 with status: UP")
    default void shouldReturnHealthUpStatus() {

        assumeHealthExposed();

        // Act / Assert
        requestClient().get()
            .uri(getHealthCheckPath())
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_STATUS)
            .isEqualTo(STATUS_UP);
    }

    @Test
    @DisplayName("/actuator/health reports db, diskSpace, livenessState, and readinessState components as UP")
    default void shouldIncludeComponentHealthDetails() {

        assumeHealthDetailsShown();

        // Act / Assert
        requestClient().get()
            .uri(getHealthCheckPath())
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_COMPONENT_DB_STATUS)
            .isEqualTo(STATUS_UP)
            .jsonPath(JSON_COMP_DISK_STATUS)
            .isEqualTo(STATUS_UP)
            .jsonPath(JSON_COMPONENT_LIVENESS_STATUS)
            .isEqualTo(STATUS_UP)
            .jsonPath(JSON_COMP_READINESS_STATUS)
            .isEqualTo(STATUS_UP);
    }

    @Test
    @DisplayName("/actuator/health reports the db component as UP when the database is reachable")
    default void shouldReportDatabaseHealth() {

        assumeHealthDetailsShown();

        // Act / Assert
        requestClient().get()
            .uri(getHealthCheckPath())
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_COMPONENT_DB_STATUS)
            .isEqualTo(STATUS_UP);
    }
}
