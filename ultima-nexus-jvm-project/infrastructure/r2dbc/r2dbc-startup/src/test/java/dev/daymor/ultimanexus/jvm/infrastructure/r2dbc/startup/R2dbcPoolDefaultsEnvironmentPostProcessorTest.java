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

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link R2dbcPoolDefaultsEnvironmentPostProcessor}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class R2dbcPoolDefaultsEnvironmentPostProcessorTest {

    /** The key bounding how long a caller waits for a connection. */
    private static final String ACQUIRE = "spring.r2dbc.pool.max-acquire-time";

    /** The key bounding how long a new connection may take to open. */
    private static final String CREATE = "spring.r2dbc.pool.max-create-connection-time";

    @Test
    void boundsTheAcquireTimeByDefault() {

        final MockEnvironment environment = new MockEnvironment();

        new R2dbcPoolDefaultsEnvironmentPostProcessor().postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(ACQUIRE)).isEqualTo("30s");
    }

    @Test
    void boundsTheCreateTimeByDefault() {

        final MockEnvironment environment = new MockEnvironment();

        new R2dbcPoolDefaultsEnvironmentPostProcessor().postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(CREATE)).isEqualTo("5s");
    }

    @Test
    void anExplicitValueWins() {

        final MockEnvironment environment = new MockEnvironment().withProperty(ACQUIRE, "2m");

        new R2dbcPoolDefaultsEnvironmentPostProcessor().postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(ACQUIRE)).isEqualTo("2m");
    }
}
