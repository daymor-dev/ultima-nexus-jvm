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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Selects the persistence behaviors woven around an entity's generated output
 * port — transient-failure retry, read-replica routing, and port-boundary
 * metrics — changing how persistence behaves without touching the use case.
 *
 * <p>
 * This annotation carries <em>which</em> policy applies, never the tunable
 * numbers. {@link #retry()} names a retry policy whose values (attempt count,
 * backoff, retryable failures) live under
 * {@code ultima-nexus.persistence.retry.<name>}, so a developer commits "this
 * entity needs aggressive retry" in source while an operator tunes "aggressive =
 * five attempts in prod, two in dev" per environment. It is the persistence-path
 * peer of {@code @Cached} (which opts a tier in and defers the TTL to config) and
 * {@code @RateLimit} (which names a tier and defers the count to config).
 * </p>
 *
 * <p>
 * The annotation is entirely optional. An entity with no {@code @PersistencePolicy}
 * inherits the {@code default} policy from {@code ultima-nexus.persistence.*} (or,
 * when persistence behaviors are disabled, no wrapping at all). Naming a retry
 * policy that is not defined in configuration resolves to the {@code default}
 * policy at startup with a single warning that names the missing policy — a typo
 * degrades gracefully rather than failing the build or the boot.
 * </p>
 *
 * <p>
 * The behaviors wrap the output port, so they apply uniformly across every input
 * transport ({@code @ExposeRest}, {@code @ExposeMessaging}, reactive) and compose
 * with every store backend ({@code @PersistJpa}, {@code @PersistJooq},
 * {@code @PersistR2dbc}). Read-replica routing sends only side-effect-free reads
 * to the replica; every write runs against the primary.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @PersistJpa
 * @PersistencePolicy(retry = "aggressive", readReplica = true)
 * public record Order(@Nullable UUID id, String reference) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    Cached
 * @see    RateLimit
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface PersistencePolicy {

    /**
     * Names the retry policy applied to this entity's port calls.
     *
     * <p>
     * The value is a key under {@code ultima-nexus.persistence.retry.<name>},
     * where the attempt count, backoff, and retryable-failure list live. Empty
     * (the default) inherits the {@code default} retry policy from configuration;
     * {@code "none"} — or any name whose configured {@code max-attempts} is
     * {@code 1} — disables retry for this entity. A named policy absent from
     * configuration falls back to {@code default} with a startup warning.
     * </p>
     *
     * @return the retry-policy name, or empty for the {@code default} policy
     */
    String retry() default "";

    /**
     * Whether side-effect-free reads route to a configured read replica.
     *
     * <p>
     * When {@code true} and {@code ultima-nexus.persistence.read-replica.enabled}
     * is set, this entity's {@code findById} / {@code findAll} /
     * {@code existsById} / {@code count} calls run against the replica datasource
     * while every write runs against the primary. When no replica is configured
     * the flag is inert. Defaults to {@code false} — reads use the primary.
     * </p>
     *
     * @return {@code true} to route this entity's reads to the replica
     */
    boolean readReplica() default false;

    /**
     * Whether port-boundary latency and outcome metrics are recorded for this
     * entity, distinct from the service-level metrics.
     *
     * <p>
     * When {@code true}, each port call emits a timer tagged with the entity, the
     * read/write kind, and the outcome — measuring the store round-trip itself,
     * separately from the use-case timing {@code @Observed} produces. Requires a
     * metrics backend on the classpath; inert otherwise. Defaults to
     * {@code false}.
     * </p>
     *
     * @return {@code true} to record port-boundary metrics for this entity
     */
    boolean portMetrics() default false;
}
