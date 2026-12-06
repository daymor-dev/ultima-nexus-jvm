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

package dev.daymor.ultimanexus.jvm.example.spring.performance;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point of the performance-archetype example application.
 *
 * <p>
 * Selecting {@code performance-backend} is the whole configuration: the
 * archetype assembles WebFlux + R2DBC over Netty with reflection-free
 * DSL-JSON serialization, so the application declares only its entity.
 * </p>
 *
 * {@snippet :
 *
 * // Run with: ./gradlew :example-spring-performance:bootRun
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootApplication
public final class PerformanceExampleApplication {

    private PerformanceExampleApplication() {

        // Default constructor
    }

    /**
     * Application entry point.
     *
     * @param args The command-line arguments.
     */
    public static void main(final String[] args) {

        SpringApplication.run(PerformanceExampleApplication.class, args);
    }
}
