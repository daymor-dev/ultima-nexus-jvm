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

package dev.daymor.ultimanexus.jvm.example.spring.frontend.only;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Spring Boot application entry point for the frontend-only example — a
 * standalone frontend deployable of the multi-repo topology.
 *
 * <p>
 * The application generates no backend: each entity carries
 * {@code @GenerateClient} and {@code @GenerateFrontend(dataAccess = CLIENT)} but
 * no {@code @GenerateStack}, so the framework emits only the wire DTO records, the
 * typed client, and the Vaadin and htmx views. The views reach their data over the
 * client against a remote backend configured through {@code ultima-nexus.client.*},
 * proving the frontend is an independent, backend-free piece of the puzzle.
 * </p>
 *
 * {@snippet :
 *
 * // Run with: ./gradlew :example-spring-frontend-only:bootRun
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootApplication
public final class FrontendOnlyExampleApplication {

    private FrontendOnlyExampleApplication() {

        // Not instantiable
    }

    /**
     * Boots the frontend-only application.
     *
     * @param args the command-line arguments.
     */
    public static void main(final String[] args) {

        SpringApplication.run(FrontendOnlyExampleApplication.class, args);
    }
}
