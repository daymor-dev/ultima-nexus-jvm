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

package dev.daymor.ultimanexus.jvm.example.spring.crud.application;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point for the Spring REST API example application.
 *
 * <p>
 * {@code SpringRestApiApplication} bootstraps the Spring Boot
 * context for the company CRUD example, demonstrating a complete
 * Ultima Nexus hexagonal architecture stack with hand-written
 * classes rather than code generation.
 * </p>
 *
 * {@snippet :
 * // Run the application
 * SpringRestApiApplication.main(new String[] {});
 * }
 *
 * @author Malcolm Rozé
 * @see    CompanyController
 * @since  0.9.0
 */
@SpringBootApplication
public final class SpringRestApiApplication {

    private SpringRestApiApplication() {

        // Default constructor
    }

    /**
     * Application entry point.
     *
     * @param args The command-line arguments.
     */
    public static void main(final String[] args) {

        SpringApplication.run(SpringRestApiApplication.class, args);
    }
}
