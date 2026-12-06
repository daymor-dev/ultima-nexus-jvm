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

package dev.daymor.ultimanexus.jvm.configuration.spring.event.async;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Runtime configuration for asynchronous domain-event delivery, bound
 * from {@code ultima-nexus.events.async.*}.
 *
 * <p>
 * The framework registers a dedicated event executor named
 * {@code ultimaNexusEventExecutor} so that off-thread listeners — a
 * {@code @TransactionalEventListener} (or {@code @EventListener})
 * additionally annotated {@code @Async("ultimaNexusEventExecutor")} —
 * run on a pool reserved for event delivery rather than competing with
 * the application's general {@code @Async} work. By default the
 * executor is backed by virtual threads, which fits the I/O-bound work
 * a listener typically performs; switching {@code virtual-threads} off
 * falls back to a bounded {@link Pool thread pool} for explicit
 * back-pressure.
 * </p>
 *
 * {@snippet lang=properties :
 * # application.properties
 * ultima-nexus.events.async.enabled=true
 * ultima-nexus.events.async.virtual-threads=true
 * ultima-nexus.events.async.thread-name-prefix=un-events-
 * }
 *
 * @param  enabled          whether the dedicated event executor is
 *                          registered.
 * @param  virtualThreads   whether the executor is backed by virtual
 *                          threads; when {@code false} the bounded
 *                          {@link Pool} is used.
 * @param  threadNamePrefix the prefix applied to executor thread names.
 * @param  pool             the bounded-pool sizing applied when
 *                          {@code virtualThreads} is {@code false}.
 * @author                  Malcolm Rozé
 * @since                   0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.events.async")
public record EventAsyncProperties(
    @DefaultValue("true") boolean enabled, @DefaultValue("true") boolean virtualThreads,
    @DefaultValue(DEFAULT_THREAD_NAME_PREFIX) String threadNamePrefix, @DefaultValue Pool pool) {

    /** The default executor thread-name prefix when none is configured. */
    public static final String DEFAULT_THREAD_NAME_PREFIX = "un-events-";

    /**
     * Canonical constructor applying the dedicated-executor defaults
     * when a property is absent.
     *
     * @param enabled          whether the executor is registered.
     * @param virtualThreads   whether virtual threads back the executor.
     * @param threadNamePrefix the executor thread-name prefix, defaulted
     *                         when blank.
     * @param pool             the bounded-pool sizing, defaulted when
     *                         absent.
     */
    public EventAsyncProperties {

        if (threadNamePrefix == null || threadNamePrefix.isBlank()) {

            threadNamePrefix = DEFAULT_THREAD_NAME_PREFIX;
        }

        if (pool == null) {

            pool = new Pool(Pool.DEFAULT_CORE_SIZE, Pool.DEFAULT_MAX_SIZE, Pool.DEFAULT_QUEUE_CAPACITY);
        }
    }

    /**
     * Bounded thread-pool sizing used when virtual threads are
     * disabled.
     *
     * @param  coreSize      the number of always-live worker threads.
     * @param  maxSize       the maximum number of worker threads.
     * @param  queueCapacity the bounded backlog before the pool grows
     *                       past {@code coreSize}.
     * @author               Malcolm Rozé
     * @since                0.9.0
     */
    @SuppressWarnings("PMD.DataClass")
    public record Pool(
        @DefaultValue("2") int coreSize, @DefaultValue("8") int maxSize, @DefaultValue("256") int queueCapacity) {

        /** The smallest legal always-live worker count. */
        public static final int MIN_CORE_SIZE = 1;

        /** The default always-live worker count. */
        public static final int DEFAULT_CORE_SIZE = 2;

        /** The default worker-thread ceiling. */
        public static final int DEFAULT_MAX_SIZE = 8;

        /** The default bounded backlog before the pool grows past core. */
        public static final int DEFAULT_QUEUE_CAPACITY = 256;

        /**
         * Canonical constructor guarding the sizing invariants so a
         * misconfiguration fails fast at startup rather than producing
         * a silently degenerate pool.
         *
         * @param coreSize      the always-live worker count, at least
         *                      one.
         * @param maxSize       the ceiling, at least {@code coreSize}.
         * @param queueCapacity the backlog, never negative.
         */
        public Pool {

            if (coreSize < MIN_CORE_SIZE) {

                throw new IllegalArgumentException("ultima-nexus.events.async.pool.core-size must be at least 1");
            }

            if (maxSize < coreSize) {

                throw new IllegalArgumentException(
                    "ultima-nexus.events.async.pool.max-size must be at least core-size");
            }

            if (queueCapacity < 0) {

                throw new IllegalArgumentException(
                    "ultima-nexus.events.async.pool.queue-capacity must not be negative");
            }
        }
    }
}
