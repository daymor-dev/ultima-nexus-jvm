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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancyreactive;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Spring Boot entry point for the reactive row-level tenancy example.
 *
 * <p>
 * The entities are {@code @TenantScoped} and persisted through R2DBC: every tenant's rows share the tables, and the
 * generated adapters state the tenant in every statement. The tenant is resolved from the {@code X-Tenant-Id} header
 * at the edge and carried in the Reactor context to the statement, and a request naming none is refused.
 * </p>
 *
 * {@snippet :
 *
 * // Run with: ./gradlew :example-spring-tenancy-reactive:bootRun
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootApplication
public final class TenancyReactiveExampleApplication {

    private TenancyReactiveExampleApplication() {

        // Default constructor
    }

    /**
     * Application entry point.
     *
     * @param args The command-line arguments.
     */
    public static void main(final String[] args) {

        SpringApplication.run(TenancyReactiveExampleApplication.class, args);
    }
}
