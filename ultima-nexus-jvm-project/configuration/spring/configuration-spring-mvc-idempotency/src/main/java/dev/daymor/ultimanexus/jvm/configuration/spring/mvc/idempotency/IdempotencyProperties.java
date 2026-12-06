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

package dev.daymor.ultimanexus.jvm.configuration.spring.mvc.idempotency;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Runtime properties for the framework's idempotency-key dedup
 * support, shared by the single-resource write path and the bulk
 * path so one backend and one time-to-live govern both.
 *
 * {@snippet :
 * # application.properties (showing every default)
 * # ultima-nexus.idempotency.enabled = true     (disable the whole sub-system without removing the dependency)
 * # ultima-nexus.idempotency.store = in-memory   (in-memory | redis | database)
 * # ultima-nexus.idempotency.ttl = PT10M         (time-to-live for every cached entry)
 * # ultima-nexus.idempotency.max-size = 10000    (capacity; in-memory store only)
 * }
 *
 * @param  enabled         when {@code true} (default), the framework
 *                         registers
 *                         {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency.IdempotencyKeyFilter}
 *                         and the selected store. Set to {@code false} to
 *                         disable the entire sub-system without removing the
 *                         dependency.
 * @param  store           which backend implements the store: an in-memory
 *                         Caffeine cache (default, single-instance only), a
 *                         shared Redis cache, or a relational database table.
 *                         Redis and database require the corresponding driver
 *                         on the classpath.
 * @param  ttl             the time-to-live for cached entries (defaults to
 *                         {@link CaffeineIdempotencyStore#DEFAULT_TTL} — 10
 *                         minutes). Applies to every framework-provided store.
 * @param  maxSize         the cache capacity (defaults to
 *                         {@link CaffeineIdempotencyStore#DEFAULT_MAX_SIZE} —
 *                         10 000). Applies only to the in-memory store.
 * @param  inFlightTimeout how long the claim of a running request holds its {@code Idempotency-Key} before it lapses
 *                         (a request that died cannot block its key for longer).
 * @author                 Malcolm Rozé
 * @since                  0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.idempotency")
public record IdempotencyProperties(
    @DefaultValue("true") boolean enabled, @DefaultValue("in-memory") Store store, @DefaultValue("PT10M") Duration ttl,
    @DefaultValue("10000") long maxSize, @DefaultValue("PT30S") Duration inFlightTimeout) {

    /**
     * The backend that implements the framework's
     * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency.IdempotencyStore}.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public enum Store {

        /** In-memory Caffeine cache — single-instance deployments only. */
        IN_MEMORY,

        /** Shared Redis cache — requires Spring Data Redis on the classpath. */
        REDIS,

        /** Relational database table — requires Spring JDBC on the classpath. */
        DATABASE
    }
}
