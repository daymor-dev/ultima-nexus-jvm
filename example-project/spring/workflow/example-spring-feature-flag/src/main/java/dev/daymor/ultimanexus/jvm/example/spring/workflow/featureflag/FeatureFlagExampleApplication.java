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

package dev.daymor.ultimanexus.jvm.example.spring.workflow.featureflag;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Spring Boot application entry point for the feature-flag example.
 *
 * <p>
 * The gated entity's full CRUD stack is generated from its annotations
 * at compile time; whether its endpoints answer or report {@code 404} is
 * decided at runtime by the rules under
 * {@code ultima-nexus.feature-flags.flags}, so flipping a flag in
 * configuration changes the API without a recompile.
 * </p>
 *
 * {@snippet :
 *
 * // Run with: ./gradlew :example-spring-feature-flag:bootRun
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootApplication
public final class FeatureFlagExampleApplication {

    private FeatureFlagExampleApplication() {

        // Default constructor
    }

    /**
     * Application entry point.
     *
     * @param args The command-line arguments.
     */
    public static void main(final String[] args) {

        SpringApplication.run(FeatureFlagExampleApplication.class, args);
    }
}
