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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc;

import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * The application every R2DBC slice test of this module boots: auto-configuration
 * over a PostgreSQL container.
 *
 * <p>
 * The one {@code @SpringBootConfiguration} of the package, so each
 * {@code @DataR2dbcTest} finds it without naming it.
 * </p>
 *
 * {@snippet :
 *
 * @DataR2dbcTest
 * class R2dbcConditionalWriterIT {}
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootConfiguration(proxyBeanMethods = false)
@EnableAutoConfiguration
class R2dbcTestApplication {

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgres() {

        return new PostgreSQLContainer("postgres:18-alpine");
    }
}
