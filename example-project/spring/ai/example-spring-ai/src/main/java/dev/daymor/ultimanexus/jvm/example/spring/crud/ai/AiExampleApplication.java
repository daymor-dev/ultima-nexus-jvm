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

package dev.daymor.ultimanexus.jvm.example.spring.crud.ai;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

/**
 * Spring Boot application entry point for the AI example.
 *
 * <p>
 * The {@code Summary} entity's full CRUD stack and its {@code @CallAi} output
 * adapter are generated from its annotations at compile time; this class only
 * boots the Spring context and imports the deterministic stub
 * {@link ExampleAiConfig} so the showcase runs offline with no real model
 * provider.
 * </p>
 *
 * {@snippet :
 *
 * // Run with: ./gradlew :example-spring-ai:bootRun
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootApplication
@Import(ExampleAiConfig.class)
public final class AiExampleApplication {

    private AiExampleApplication() {

        // Default constructor
    }

    /**
     * Application entry point.
     *
     * @param args The command-line arguments.
     */
    public static void main(final String[] args) {

        SpringApplication.run(AiExampleApplication.class, args);
    }
}
