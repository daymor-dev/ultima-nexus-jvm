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

package dev.daymor.ultimanexus.jvm.starter.spring.discovery;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Sets fleet-friendly defaults when the service-discovery starter is on the
 * classpath, while leaving any explicit user override untouched.
 *
 * <p>
 * Two defaults matter for an application joining a service fleet. It
 * registers itself with the registry, so peers can discover it rather than
 * only discovering others — a one-way client is the more common
 * misconfiguration and the harder one to notice, because outbound calls
 * keep working while nothing can call back. And its health check is exposed,
 * because a registry that cannot see an instance's health will keep routing
 * to it after it has become unable to serve.
 * </p>
 *
 * <p>
 * Centralized configuration is deliberately <em>not</em> defaulted here.
 * Spring Boot's own {@code spring.config.import} is the mechanism for it —
 * {@code optional:configserver:} for a Config Server, {@code kubernetes:}
 * for ConfigMaps — and it must name a location this starter cannot guess.
 * Importing a source the application never asked for would either fail the
 * startup or, with {@code optional:}, silently do nothing; both are worse
 * than the application stating where its configuration lives.
 * </p>
 *
 * <p>
 * The post-processor runs at {@link Ordered#LOWEST_PRECEDENCE} and adds its
 * defaults below every standard Spring Boot property source, so
 * command-line args, system properties, environment variables, and config
 * files all override them when present.
 * </p>
 *
 * {@snippet :
 * # application.properties (defaults if the discovery starter is on the classpath)
 * # spring.cloud.service-registry.auto-registration.enabled = true
 * # management.endpoint.health.probes.enabled = true
 *
 * # Centralized configuration is opt-in and names its own source:
 * # spring.config.import = optional:configserver:http://config.internal:8888
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public class ServiceDiscoveryEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    /** Name of the property source the post-processor installs. */
    public static final String PROPERTY_SOURCE_NAME = "ultimaNexusServiceDiscoveryDefaults";

    /** Key enabling this application's own registration with the registry. */
    static final String AUTO_REGISTRATION_KEY = "spring.cloud.service-registry.auto-registration.enabled";

    /** Key exposing liveness and readiness probes the registry reads. */
    static final String HEALTH_PROBES_KEY = "management.endpoint.health.probes.enabled";

    @Override
    public void postProcessEnvironment(final ConfigurableEnvironment environment, final SpringApplication application) {

        final Map<String, Object> defaults = new LinkedHashMap<>(2);
        defaults.put(AUTO_REGISTRATION_KEY, Boolean.TRUE.toString());
        defaults.put(HEALTH_PROBES_KEY, Boolean.TRUE.toString());
        environment.getPropertySources().addLast(new MapPropertySource(PROPERTY_SOURCE_NAME, defaults));
    }

    @Override
    public int getOrder() {

        return LOWEST_PRECEDENCE;
    }
}
