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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Import;

import dev.daymor.ultimanexus.jvm.annotation.ApiInfo;
import dev.daymor.ultimanexus.jvm.annotation.VersionStrategy;

/**
 * Spring Boot application entry point for the customized example.
 *
 * <p>
 * Declares the application-wide {@code MEDIA_TYPE} versioning
 * strategy through {@link ApiInfo#versioning()} so the framework
 * documents {@code Vary: Accept} on versioned reads (see
 * {@code VersionedNote}); the matching runtime resolver is wired by
 * the {@code ultima-nexus.api-versioning.use.media-type} property in
 * {@code application.properties}.
 * </p>
 *
 * {@snippet :
 *
 * // Run with: ./gradlew :example-spring-customized:bootRun
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootApplication
@ApiInfo(versioning = VersionStrategy.MEDIA_TYPE)
@Import({
    CustomExceptionHandler.class, ExampleAiConfig.class
})
public final class CustomizedExampleApplication {

    private CustomizedExampleApplication() {

        // Default constructor
    }

    /**
     * Application entry point.
     *
     * @param args The command-line arguments.
     */
    public static void main(final String[] args) {

        SpringApplication.run(CustomizedExampleApplication.class, args);
    }
}
