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

/**
 * Auto-configuration for the message-driven input path.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.configuration.spring.event.consumer.EventConsumerAutoConfig}
 * registers the default
 * {@link dev.daymor.ultimanexus.jvm.application.contract.event.InboundEventMessageMapper}
 * so the generated message consumers rebuild models through the
 * application's chosen serializer. The consumers themselves are
 * generated per entity and bound to broker destinations by Spring Cloud
 * Stream, so the binder (Kafka or RabbitMQ) is a runtime dependency
 * choice and nothing here names a broker.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.event.consumer;

import org.jspecify.annotations.NullMarked;
