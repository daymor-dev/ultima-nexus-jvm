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

package dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Backend for the offline-capable multiplatform frontend example.
 *
 * <p>
 * This module is an ordinary generated Spring backend. What makes the example
 * is that its annotation processor also writes Kotlin Multiplatform sources
 * into the module beside it, so the same entity produces both the REST API and
 * the Android, iOS, desktop and browser screens that call it.
 * </p>
 *
 * {@snippet :
 *
 * // Run with: ./gradlew :example-spring-multiplatform:bootRun
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootApplication
public final class MultiplatformExampleApplication {

    private MultiplatformExampleApplication() {

        // Default constructor
    }

    /**
     * Application entry point.
     *
     * @param args The command-line arguments.
     */
    public static void main(final String[] args) {

        SpringApplication.run(MultiplatformExampleApplication.class, args);
    }
}
