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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.webhooks;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Runs the reactive managed-webhook example.
 *
 * <p>
 * Scheduling is enabled because delivery is driven by a poll: a retry has no
 * in-flight request to resume from, only a row that has become due again.
 * Without it the registry would accept subscriptions that are never delivered.
 * </p>
 *
 * {@snippet :
 *
 * SpringApplication.run(WebhookReactiveExampleApplication.class, args);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootApplication
@EnableScheduling
public final class WebhookReactiveExampleApplication {

    private WebhookReactiveExampleApplication() {

        // Default constructor
    }

    /**
     * Starts the application.
     *
     * @param args the command-line arguments.
     */
    public static void main(final String[] args) {

        SpringApplication.run(WebhookReactiveExampleApplication.class, args);
    }
}
