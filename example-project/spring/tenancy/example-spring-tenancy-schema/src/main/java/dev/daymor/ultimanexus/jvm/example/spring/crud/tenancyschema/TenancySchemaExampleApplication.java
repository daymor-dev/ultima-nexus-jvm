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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancyschema;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Spring Boot entry point for the schema-per-tenant example.
 *
 * <p>
 * The entities are {@code @TenantScoped(strategy = "SCHEMA")} and persisted through Spring Data JDBC and jOOQ: each
 * tenant's rows live in a schema of its own, named after the tenant, and the framework's routing data source selects
 * it for every connection of the request. The tenant runtime is enabled
 * ({@code ultima-nexus.tenancy.enabled=true}, {@code ultima-nexus.tenancy.strategy=SCHEMA}) and resolves the tenant
 * from the {@code X-Tenant-Id} header; a request naming none, or naming a shared schema, is refused.
 * </p>
 *
 * {@snippet :
 *
 * // Run with: ./gradlew :example-spring-tenancy-schema:bootRun
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootApplication
public final class TenancySchemaExampleApplication {

    private TenancySchemaExampleApplication() {

        // Default constructor
    }

    /**
     * Application entry point.
     *
     * @param args The command-line arguments.
     */
    public static void main(final String[] args) {

        SpringApplication.run(TenancySchemaExampleApplication.class, args);
    }
}
