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

package dev.daymor.ultimanexus.jvm.configuration.spring.event;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Runtime configuration for the framework's domain-event publishing,
 * bound from {@code ultima-nexus.events.*}.
 *
 * <p>
 * Whether an entity publishes events at all is decided by the
 * {@code @Events} annotation on its source record — these properties
 * govern only the delivery backend. The in-process Spring backend is
 * the default; broker backends are selected here once they are on the
 * classpath.
 * </p>
 *
 * {@snippet lang=properties :
 * # application.properties
 * ultima-nexus.events.backend=spring
 * }
 *
 * @param  backend the delivery backend events are dispatched to.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.events")
public record EventProperties(Backend backend) {

    /**
     * Canonical constructor applying the in-process default when no
     * backend is configured.
     *
     * @param backend the configured backend, or {@code null} for the
     *                in-process default.
     */
    public EventProperties {

        if (backend == null) {

            backend = Backend.SPRING;
        }
    }

    /**
     * The delivery backend domain events are dispatched to.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public enum Backend {

        /**
         * In-process Spring {@code ApplicationEventPublisher} — the
         * default. Events are delivered to listeners in the same JVM,
         * transaction-bound by default.
         */
        SPRING,

        /**
         * Transactional outbox. Events are persisted to the
         * {@code un_event_outbox} table in the write transaction and a
         * scheduled relay forwards them to the broker for at-least-once
         * delivery. Requires the event-outbox backend on the classpath.
         */
        OUTBOX,

        /**
         * Apache Kafka. Events are sent to a per-entity-type topic
         * through the auto-configured {@code KafkaTemplate}. Requires
         * the Kafka backend on the classpath.
         */
        KAFKA,

        /**
         * RabbitMQ. Events are sent to a configurable exchange through
         * the auto-configured {@code RabbitTemplate}. Requires the
         * RabbitMQ backend on the classpath.
         */
        RABBITMQ
    }
}
