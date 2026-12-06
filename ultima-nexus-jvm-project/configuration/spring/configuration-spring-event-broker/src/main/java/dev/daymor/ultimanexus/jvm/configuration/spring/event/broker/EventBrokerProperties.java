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

package dev.daymor.ultimanexus.jvm.configuration.spring.event.broker;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Routing and relay properties for the external event backends, bound
 * from {@code ultima-nexus.events.*}.
 *
 * <p>
 * The {@code backend} selector itself lives in the base
 * {@code EventProperties}; these properties supply the broker-specific
 * routing (Kafka topic prefix, RabbitMQ exchange) and the outbox relay
 * schedule, each ignored unless its backend is active.
 * </p>
 *
 * {@snippet :
 * # application.properties (showing every default)
 * # ultima-nexus.events.backend = spring                  (spring | outbox | kafka | rabbitmq)
 * # ultima-nexus.events.kafka.topic-prefix = ultima-nexus. (prepended to the entity type to form the topic)
 * # ultima-nexus.events.rabbitmq.exchange = ultima-nexus.events (exchange every event is published to)
 * # ultima-nexus.events.outbox.batch-size = 100           (rows the relay forwards per poll)
 * # ultima-nexus.events.outbox.poll-interval = PT1S        (delay between relay polls)
 * # ultima-nexus.events.outbox.initialize-schema = true     (create un_event_outbox at startup when it is missing)
 * }
 *
 * @param  kafka    the Kafka routing properties.
 * @param  rabbitmq the RabbitMQ routing properties.
 * @param  outbox   the outbox relay properties.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.events")
public record EventBrokerProperties(
    @DefaultValue Kafka kafka, @DefaultValue Rabbitmq rabbitmq, @DefaultValue Outbox outbox) {

    /**
     * Kafka routing properties.
     *
     * @param  topicPrefix the prefix prepended to the entity type to
     *                     form the topic name.
     * @author             Malcolm Rozé
     * @since              0.9.0
     */
    public record Kafka(@DefaultValue("ultima-nexus.") String topicPrefix) {}

    /**
     * RabbitMQ routing properties.
     *
     * @param  exchange the exchange every event is published to.
     * @author          Malcolm Rozé
     * @since           0.9.0
     */
    public record Rabbitmq(@DefaultValue("ultima-nexus.events") String exchange) {}

    /**
     * Outbox relay properties.
     *
     * @param  batchSize        the maximum rows the relay forwards per
     *                          poll.
     * @param  pollInterval     the delay between successive relay polls.
     * @param  healthThreshold  the unprocessed-row count at or above
     *                          which the outbox health contributor
     *                          reports {@code DOWN} (the relay has
     *                          stalled or the broker is unreachable).
     * @param  initializeSchema whether the {@code un_event_outbox} table
     *                          is created at startup when it is missing; an
     *                          application whose generated migration chain
     *                          holds it sets this to {@code false}.
     * @author                  Malcolm Rozé
     * @since                   0.9.0
     */
    public record Outbox(
        @DefaultValue("100") int batchSize, @DefaultValue("PT1S") Duration pollInterval,
        @DefaultValue("10000") long healthThreshold, @DefaultValue("true") boolean initializeSchema) {}
}
