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

package dev.daymor.ultimanexus.jvm.configuration.spring.webflux.bulk;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuration of the {@code Idempotency-Key} replay on the reactive bulk routes, under the same
 * {@code ultima-nexus.idempotency} prefix the blocking stack uses.
 *
 * {@snippet :
 *
 * ultima-nexus.idempotency.enabled=true
 * ultima-nexus.idempotency.ttl=PT10M
 * ultima-nexus.idempotency.max-size=10000
 * }
 *
 * @param  enabled         whether a repeated {@code Idempotency-Key} on a bulk route replays the stored response.
 * @param  ttl             how long the in-memory store remembers a response.
 * @param  maxSize         the most responses the in-memory store remembers at once; the oldest makes room.
 * @param  inFlightTimeout how long a running request holds its {@code Idempotency-Key} before a duplicate may run
 *                         (a request that died cannot block its key for longer).
 * @author                 Malcolm Rozé
 * @since                  0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.idempotency")
public record ReactiveIdempotencyProperties(
    @DefaultValue("true") boolean enabled, @DefaultValue("PT10M") Duration ttl, @DefaultValue("10000") long maxSize,
    @DefaultValue("PT30S") Duration inFlightTimeout) {

}
