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

package dev.daymor.ultimanexus.jvm.configuration.spring.observation;

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * The actuator exposure of an application under the {@code ultima-nexus.observability} prefix: which
 * endpoints are reachable over HTTP, how much the health endpoint reveals and whether the Kubernetes probes
 * are served.
 *
 * <p>
 * Each key translates into the Spring-native {@code management.*} setting named on its component, through
 * {@link ObservabilityExposurePostProcessor}. The native keys keep working and win where an application
 * sets both. A key left unset contributes nothing, so the framework or Spring Boot default applies.
 * </p>
 *
 * {@snippet lang=properties :
 * # application.properties
 * ultima-nexus.observability.endpoints = health,info,prometheus
 * ultima-nexus.observability.health-details = when-authorized
 * ultima-nexus.observability.probes = true
 * ultima-nexus.observability.hibernate-statistics = true
 * }
 *
 * @param  endpoints           the actuator endpoints exposed over HTTP; translates into
 *                             {@code management.endpoints.web.exposure.include}. Empty leaves the setting alone.
 * @param  healthDetails       how much the health endpoint reveals; translates into
 *                             {@code management.endpoint.health.show-details}.
 * @param  probes              whether the liveness and readiness probes are served; translates into
 *                             {@code management.endpoint.health.probes.enabled}.
 * @param  hibernateStatistics whether Hibernate collects statistics (query counts, cache hits) for the
 *                             metrics; translates into {@code spring.jpa.properties.hibernate.generate_statistics}.
 * @author                     Malcolm Rozé
 * @since                      0.9.0
 */
@ConfigurationProperties(prefix = ObservabilityExposureProperties.PREFIX)
public record ObservabilityExposureProperties(
    @DefaultValue List<String> endpoints, @Nullable HealthDetails healthDetails, @Nullable Boolean probes,
    @Nullable Boolean hibernateStatistics) {

    /** The configuration-property prefix. */
    public static final String PREFIX = "ultima-nexus.observability";

    /**
     * Canonical constructor; copies {@code endpoints} into an immutable list.
     *
     * @param endpoints           see record components.
     * @param healthDetails       see record components.
     * @param probes              see record components.
     * @param hibernateStatistics see record components.
     */
    public ObservabilityExposureProperties {

        endpoints = List.copyOf(endpoints);
    }

    /**
     * How much the health endpoint reveals.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public enum HealthDetails {

        /** The status only. */
        NEVER("never"),

        /** The components, to an authenticated caller with the right authority. */
        WHEN_AUTHORIZED("when-authorized"),

        /** The components, to every caller. */
        ALWAYS("always");

        /** The value of {@code management.endpoint.health.show-details}. */
        private final String showDetails;

        HealthDetails(final String actuatorValue) {

            this.showDetails = actuatorValue;
        }

        /**
         * Returns the {@code management.endpoint.health.show-details} value of this level.
         *
         * @return the actuator value.
         */
        public String actuatorValue() {

            return showDetails;
        }
    }
}
