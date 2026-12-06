/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.startup;

import java.util.Map;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Bounds the R2DBC connection pool by default, while leaving any explicit
 * setting untouched.
 *
 * <p>
 * Spring Boot builds the pool, and leaves both waits unlimited: a request
 * waits for ever for a connection when the pool is exhausted, and opening a
 * connection to an unreachable database never gives up. This post-processor
 * sets {@code spring.r2dbc.pool.max-acquire-time} to 30 seconds and
 * {@code spring.r2dbc.pool.max-create-connection-time} to 5 seconds, below
 * every standard property source, so any configuration file, environment
 * variable or argument overrides them. No validation query is set: the
 * framework does not own the pool and the query depends on the database;
 * set {@code spring.r2dbc.pool.validation-query} for the database in use.
 * </p>
 *
 * {@snippet lang=properties :
 *
 * # Defaults applied when a framework R2DBC module is on the classpath:
 * spring.r2dbc.pool.max-acquire-time=30s
 * spring.r2dbc.pool.max-create-connection-time=5s
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public class R2dbcPoolDefaultsEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    /** Name of the property source the post-processor installs. */
    public static final String PROPERTY_SOURCE_NAME = "ultimaNexusR2dbcPoolDefaults";

    @Override
    public void postProcessEnvironment(final ConfigurableEnvironment environment, final SpringApplication application) {

        environment.getPropertySources()
            .addLast(new MapPropertySource(PROPERTY_SOURCE_NAME, Map.of("spring.r2dbc.pool.max-acquire-time", "30s",
                "spring.r2dbc.pool.max-create-connection-time", "5s")));
    }

    @Override
    public int getOrder() {

        return LOWEST_PRECEDENCE;
    }
}
