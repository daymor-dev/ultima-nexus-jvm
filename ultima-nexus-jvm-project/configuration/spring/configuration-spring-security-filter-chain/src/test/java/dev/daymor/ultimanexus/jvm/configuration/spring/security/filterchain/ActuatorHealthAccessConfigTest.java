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

package dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.actuate.endpoint.web.PathMappedEndpoints;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import dev.daymor.ultimanexus.jvm.application.contract.security.PublicEndpointContribution;
import dev.daymor.ultimanexus.jvm.application.contract.security.PublicEndpointRoot;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ActuatorHealthAccessConfig}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ActuatorHealthAccessConfigTest {

    /** The health endpoint's id, which is also its default path. */
    private static final String HEALTH = "health";

    /** The health subtree under the default base path. */
    private static final String HEALTH_SUBTREE = "/actuator/health/**";

    /** An additional liveness path served by the main server. */
    private static final String LIVEZ = "/livez";

    /** The health endpoint mapped at its default path, with no additional path. */
    private static final MappedEndpoint DEFAULT_HEALTH = new MappedEndpoint(HEALTH, HEALTH, List.of());

    /** The runner holding only the configuration under test. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(ActuatorHealthAccessConfig.class));

    @Test
    @DisplayName("Should open the health subtree and each additional probe path")
    void shouldOpenHealthSubtreeAndAdditionalPaths() {

        final PathMappedEndpoints endpoints
            = MappedEndpoint.mapping(new MappedEndpoint(HEALTH, HEALTH, List.of(LIVEZ)));

        assertThat(ActuatorHealthAccessConfig.healthPaths(endpoints)).containsExactly(HEALTH_SUBTREE, LIVEZ);
    }

    @Test
    @DisplayName("Should open nothing when the health endpoint is not exposed over the web")
    void shouldOpenNothingWhenHealthIsNotExposed() {

        final PathMappedEndpoints endpoints = MappedEndpoint.mapping(new MappedEndpoint("info", "metrics", List.of()));

        assertThat(ActuatorHealthAccessConfig.healthPaths(endpoints)).isEmpty();
    }

    @Test
    @DisplayName("Should follow a renamed health path")
    void shouldFollowRenamedHealthPath() {

        final PathMappedEndpoints endpoints = MappedEndpoint.mapping(new MappedEndpoint(HEALTH, "status", List.of()));

        assertThat(ActuatorHealthAccessConfig.healthPaths(endpoints)).containsExactly("/actuator/status/**");
    }

    @Test
    @DisplayName("Should contribute the health routes at the application root when the endpoints are mapped")
    void shouldContributeHealthRoutesAtApplicationRoot() {

        runner.withBean(PathMappedEndpoints.class, () -> MappedEndpoint.mapping(DEFAULT_HEALTH)).run(context -> {

            final PublicEndpointContribution contribution = context.getBean(PublicEndpointContribution.class);
            assertThat(contribution.root()).isEqualTo(PublicEndpointRoot.APPLICATION_ROOT);
            assertThat(contribution.publicPaths()).containsExactly(HEALTH_SUBTREE);
        });
    }

    @Test
    @DisplayName("Should contribute nothing when health is switched back behind a credential")
    void shouldContributeNothingWhenPermitHealthIsOff() {

        runner.withBean(PathMappedEndpoints.class, () -> MappedEndpoint.mapping(DEFAULT_HEALTH))
            .withPropertyValues("ultima-nexus.security.filter-chain.permit-health=false")
            .run(context -> assertThat(context).doesNotHaveBean(PublicEndpointContribution.class));
    }

    @Test
    @DisplayName("Should contribute nothing when the application exposes no actuator endpoint")
    void shouldContributeNothingWithoutActuatorEndpoints() {

        runner.run(context -> assertThat(context).doesNotHaveBean(PublicEndpointContribution.class));
    }
}
