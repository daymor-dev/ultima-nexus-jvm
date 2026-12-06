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

package dev.daymor.ultimanexus.jvm.example.spring.workflow.resilience;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Spring Boot application entry point for the resilience example.
 *
 * <p>
 * The bounded entity's full CRUD stack is generated from its annotations
 * at compile time; how many of its calls may run at once, how long a
 * caller waits for a slot, and how long an admitted call may run are
 * decided at runtime by the values under
 * {@code ultima-nexus.resilience.policy}, so retuning a limit changes
 * the application's behaviour under load without a recompile.
 * </p>
 *
 * {@snippet :
 *
 * // Run with: ./gradlew :example-spring-resilience:bootRun
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootApplication
public final class ResilienceExampleApplication {

    private ResilienceExampleApplication() {

        // Default constructor
    }

    /**
     * Application entry point.
     *
     * @param args The command-line arguments.
     */
    public static void main(final String[] args) {

        SpringApplication.run(ResilienceExampleApplication.class, args);
    }
}
