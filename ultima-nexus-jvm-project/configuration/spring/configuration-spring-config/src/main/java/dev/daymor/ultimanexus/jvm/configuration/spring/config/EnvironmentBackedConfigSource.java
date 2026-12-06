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

package dev.daymor.ultimanexus.jvm.configuration.spring.config;

import java.util.Objects;
import java.util.Optional;

import org.springframework.core.env.Environment;

import dev.daymor.ultimanexus.jvm.application.contract.config.ConfigSourcePort;

/**
 * {@link ConfigSourcePort} backed by Spring's {@link Environment}.
 *
 * <p>
 * The Spring backend of the neutral configuration port, and the reason the
 * framework does not reimplement centralized configuration on this stack.
 * Spring's {@code Environment} has already resolved every configured source
 * — {@code application.properties}, profiles, environment variables, and
 * anything imported through {@code spring.config.import} such as a Config
 * Server or Kubernetes ConfigMaps — so delegating to it means a Spring
 * application reading through the neutral port sees exactly what Spring
 * itself sees, with its documented precedence intact.
 * </p>
 *
 * <p>
 * Application code that reads through {@link ConfigSourcePort} therefore
 * moves between a Spring Boot application and any other JVM stack without
 * changing: only which implementation is wired behind the port differs.
 * </p>
 *
 * {@snippet :
 *
 * ConfigSourcePort config = new EnvironmentBackedConfigSource(environment);
 *
 * String url = config.require("ultima-nexus.http.services.billing.base-url");
 * }
 *
 * @author Malcolm Rozé
 * @see    ConfigSourcePort
 * @since  0.9.0
 */
public final class EnvironmentBackedConfigSource implements ConfigSourcePort {

    /** The Spring environment every lookup is answered from. */
    private final Environment environment;

    /**
     * Creates a source over the application's Spring environment.
     *
     * @param springEnvironment the Spring environment, never {@code null}.
     */
    public EnvironmentBackedConfigSource(final Environment springEnvironment) {

        this.environment = Objects.requireNonNull(springEnvironment, "springEnvironment");
    }

    @Override
    public Optional<String> get(final String key) {

        Objects.requireNonNull(key, "key");
        return Optional.ofNullable(environment.getProperty(key));
    }
}
