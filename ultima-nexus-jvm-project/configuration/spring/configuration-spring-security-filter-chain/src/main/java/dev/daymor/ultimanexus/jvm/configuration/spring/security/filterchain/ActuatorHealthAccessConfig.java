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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.springframework.boot.actuate.endpoint.web.PathMappedEndpoints;
import org.springframework.boot.actuate.endpoint.web.WebServerNamespace;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.health.actuate.endpoint.HealthEndpoint;
import org.springframework.context.annotation.Bean;

import dev.daymor.ultimanexus.jvm.application.contract.security.PublicEndpointContribution;

/**
 * Keeps the actuator health endpoint reachable without a credential, on both
 * web stacks.
 *
 * <p>
 * The framework's chain replaces the one Spring Boot would otherwise install,
 * and Boot's chain is the one that leaves health open. Without this, the chain
 * denies what it was not told about and a liveness or readiness probe gets
 * {@code 401}. The paths are read from the actuator's own endpoint mapping, so
 * a changed base path, a renamed health path and the additional probe paths
 * ({@code /livez}, {@code /readyz}) are all followed. Only the health endpoint
 * is opened; every other actuator endpoint still needs a credential.
 * </p>
 *
 * {@snippet lang=properties :
 *
 * # Require a credential for health too:
 * ultima-nexus.security.filter-chain.permit-health = false
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@AutoConfiguration(
    afterName = "org.springframework.boot.actuate.autoconfigure.endpoint.web.WebEndpointAutoConfiguration",
    before = {
        SecurityFilterChainAutoConfig.class, ReactiveSecurityFilterChainAutoConfig.class
    })
@ConditionalOnClass({
    PathMappedEndpoints.class, HealthEndpoint.class
})
@ConditionalOnBean(PathMappedEndpoints.class)
@ConditionalOnBooleanProperty(
    prefix = "ultima-nexus.security.filter-chain",
    name = "permit-health",
    matchIfMissing = true)
public class ActuatorHealthAccessConfig {

    /**
     * Opens the health endpoint, its groups and their additional paths.
     *
     * @param  endpoints The actuator's web endpoint mapping.
     * @return           The public health routes, at the application root.
     */
    @Bean
    public PublicEndpointContribution actuatorHealthIsPublic(final PathMappedEndpoints endpoints) {

        return PublicEndpointContribution.atApplicationRoot(healthPaths(endpoints));
    }

    /**
     * Lists the routes the health endpoint answers on.
     *
     * @param  endpoints The actuator's web endpoint mapping.
     * @return           The health subtree when the endpoint is exposed, then
     *                   each additional path served by the main server.
     */
    static List<String> healthPaths(final PathMappedEndpoints endpoints) {

        final List<String> paths = new ArrayList<>();
        final String health = endpoints.getPath(HealthEndpoint.ID);

        if (health != null) {

            paths.add(health + "/**");
        }
        paths.addAll(endpoints.getAdditionalPaths(WebServerNamespace.SERVER, HealthEndpoint.ID));
        return Collections.unmodifiableList(paths);
    }
}
