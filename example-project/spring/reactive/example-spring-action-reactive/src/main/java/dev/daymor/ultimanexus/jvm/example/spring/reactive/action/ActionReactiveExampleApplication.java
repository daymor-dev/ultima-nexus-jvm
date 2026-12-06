/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.action;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Runs the reactive business-action and schedule example.
 *
 * <p>
 * Nothing declares {@code @EnableScheduling}: the reactive starter brings the
 * scheduling configuration, so the declared schedule fires on its own.
 * </p>
 *
 * {@snippet :
 *
 * SpringApplication.run(ActionReactiveExampleApplication.class, args);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootApplication
public final class ActionReactiveExampleApplication {

    private ActionReactiveExampleApplication() {

        // Default constructor
    }

    /**
     * Starts the application.
     *
     * @param args the command-line arguments.
     */
    public static void main(final String[] args) {

        SpringApplication.run(ActionReactiveExampleApplication.class, args);
    }
}
