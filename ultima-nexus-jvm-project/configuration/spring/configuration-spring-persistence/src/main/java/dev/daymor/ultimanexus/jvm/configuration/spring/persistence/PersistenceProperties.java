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

package dev.daymor.ultimanexus.jvm.configuration.spring.persistence;

import java.time.Duration;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Operator-tunable values for the framework's persistence behaviors, bound from
 * the {@code ultima-nexus.persistence.*} namespace.
 *
 * <p>
 * This is the configuration-as-environment half of the persistence-policy split:
 * an entity's {@code @PersistencePolicy} names <em>which</em> retry policy applies
 * and opts into replica routing / port metrics, while this record holds
 * <em>what</em> each named policy's values are — so the same source compiles
 * everywhere and an operator tunes attempts and backoff per environment without a
 * recompile. The {@code retry} map is keyed by policy name (the value of
 * {@code @PersistencePolicy.retry()}); a {@code default} entry supplies the
 * policy for a port that names none, and an entity naming an undefined policy
 * degrades to {@code default} with a startup warning.
 * </p>
 *
 * {@snippet lang=properties :
 * ultima-nexus.persistence.enabled = true
 * ultima-nexus.persistence.retry.default.max-attempts = 3
 * ultima-nexus.persistence.retry.aggressive.max-attempts = 5
 * ultima-nexus.persistence.retry.aggressive.initial-backoff = 200ms
 * ultima-nexus.persistence.read-replica.enabled = true
 * ultima-nexus.persistence.read-replica.replica-data-source = replicaDataSource
 * }
 *
 * @param  enabled     whether the persistence-behavior runtime is active; when
 *                     {@code false} no output port is wrapped. Default
 *                     {@code true}.
 * @param  retry       the named retry policies, keyed by policy name; the
 *                     {@code default} key is the fallback policy.
 * @param  readReplica the read-replica routing configuration.
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.persistence")
public record PersistenceProperties(
    @DefaultValue("true") boolean enabled, @DefaultValue Map<String, RetryProperties> retry,
    @DefaultValue ReadReplicaProperties readReplica) {

    /**
     * Canonical constructor; defensively copies {@code retry} into an
     * insertion-ordered immutable view so the binder's bound map cannot be
     * mutated after construction.
     *
     * @param enabled     see record components.
     * @param retry       see record components.
     * @param readReplica see record components.
     */
    public PersistenceProperties {

        retry = Collections.unmodifiableMap(new LinkedHashMap<>(retry));
    }

    /**
     * The tunable values of one named retry policy, bound under
     * {@code ultima-nexus.persistence.retry.<name>.*}.
     *
     * <p>
     * {@code on} lists the transient-failure categories that are retried — the
     * framework maps each token onto the matching Spring data-access exception
     * type ({@code deadlock} / {@code lock} → the lock-acquisition failures,
     * {@code connection} / {@code transient} → the recoverable connectivity
     * failures). An empty list retries every failure, which is safe only for a
     * side-effect-free read; for a write, list the effect-free categories so a
     * partial-effect failure is never re-run.
     * </p>
     *
     * @param  maxAttempts    total attempts including the first; {@code 1}
     *                        disables retry. Default {@code 3}.
     * @param  initialBackoff delay before the second attempt. Default
     *                        {@code 100ms}.
     * @param  multiplier     exponential-backoff multiplier. Default {@code 2.0}.
     * @param  maxBackoff     the backoff ceiling. Default {@code 2s}.
     * @param  jitter         whether backoff is jittered to avoid a retry
     *                        stampede. Default {@code true}.
     * @param  on             the retryable failure categories. Default
     *                        {@code [deadlock, connection]}.
     * @author                Malcolm Rozé
     * @since                 0.9.0
     */
    public record RetryProperties(
        @DefaultValue("3") int maxAttempts, @DefaultValue("100ms") Duration initialBackoff,
        @DefaultValue("2.0") double multiplier, @DefaultValue("2s") Duration maxBackoff,
        @DefaultValue("true") boolean jitter, @DefaultValue("deadlock,connection") List<String> on) {

        /**
         * Canonical constructor; defensively copies {@code on} into an immutable
         * list.
         *
         * @param maxAttempts    see record components.
         * @param initialBackoff see record components.
         * @param multiplier     see record components.
         * @param maxBackoff     see record components.
         * @param jitter         see record components.
         * @param on             see record components.
         */
        public RetryProperties {

            on = List.copyOf(on);
        }
    }

    /**
     * Read-replica routing configuration, bound under
     * {@code ultima-nexus.persistence.read-replica.*}.
     *
     * <p>
     * When {@link #enabled()} is {@code true} the framework installs a routing
     * datasource that sends side-effect-free reads of every replica-opted entity
     * ({@code @PersistencePolicy(readReplica = true)}) to the datasource named by
     * {@link #replicaDataSource()}, while all writes stay on the primary. When
     * {@code false} the {@code readReplica} opt-in is inert and every call uses
     * the primary.
     * </p>
     *
     * @param  enabled           whether replica routing is installed. Default
     *                           {@code false}.
     * @param  replicaDataSource the bean name of the replica {@code DataSource};
     *                           empty uses the framework's conventional
     *                           {@code replicaDataSource} bean name.
     * @author                   Malcolm Rozé
     * @since                    0.9.0
     */
    public record ReadReplicaProperties(
        @DefaultValue("false") boolean enabled, @DefaultValue("") String replicaDataSource) {

        // No validation — an empty replicaDataSource means "use the conventional bean name".
    }
}
