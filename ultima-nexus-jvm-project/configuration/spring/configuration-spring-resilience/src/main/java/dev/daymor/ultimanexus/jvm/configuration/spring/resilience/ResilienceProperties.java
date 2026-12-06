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

package dev.daymor.ultimanexus.jvm.configuration.spring.resilience;

import java.time.Duration;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import dev.daymor.ultimanexus.jvm.application.contract.resilience.ResiliencePolicy;

/**
 * Operator-tunable values for the framework's inbound-resilience limits, bound
 * from the {@code ultima-nexus.resilience.*} namespace.
 *
 * <p>
 * This is the configuration-as-environment half of the resilience-policy split:
 * an entity's {@code @Resilience} names <em>which</em> policy applies, while
 * this record holds <em>what</em> each named policy's values are — so the same
 * source compiles everywhere and an operator tunes the concurrency bound and
 * timeouts per environment without a recompile. The {@code policy} map is keyed
 * by policy name; a {@code default} entry supplies the policy for an entity
 * that names none, and an entity naming an undefined policy degrades to
 * {@code default} with a startup warning.
 * </p>
 *
 * {@snippet lang=properties :
 * ultima-nexus.resilience.enabled = true
 * ultima-nexus.resilience.policy.default.max-concurrent = -1
 * ultima-nexus.resilience.policy.strict.max-concurrent = 8
 * ultima-nexus.resilience.policy.strict.acquire-timeout = 50ms
 * ultima-nexus.resilience.policy.strict.call-timeout = 2s
 * }
 *
 * @param  enabled whether the resilience runtime is active; when {@code false}
 *                 no service is guarded. Default {@code true}.
 * @param  policy  the named policies, keyed by policy name; the {@code default}
 *                 key is the fallback policy.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.resilience")
public record ResilienceProperties(
    @DefaultValue("true") boolean enabled, @DefaultValue Map<String, PolicyProperties> policy) {

    /**
     * Canonical constructor; defensively copies {@code policy} into an
     * insertion-ordered immutable view so the binder's bound map cannot be
     * mutated after construction.
     *
     * @param enabled see record components.
     * @param policy  see record components.
     */
    public ResilienceProperties {

        policy = Collections.unmodifiableMap(new LinkedHashMap<>(policy));
    }

    /**
     * The tunable values of one named policy, bound under
     * {@code ultima-nexus.resilience.policy.<name>.*}.
     *
     * <p>
     * {@code maxConcurrent} is the bulkhead width — how many calls may run at
     * once; {@code -1} leaves concurrency unbounded while still allowing a call
     * timeout. {@code acquireTimeout} is how long a caller waits for a slot
     * before the call is shed; {@code 0} sheds immediately, which is the right
     * choice when a caller has its own short deadline. {@code callTimeout}
     * bounds one admitted call; {@code 0} disables it.
     * </p>
     *
     * @param  maxConcurrent  the concurrency bound, or {@code -1} for
     *                        unbounded. Default {@code -1}.
     * @param  acquireTimeout how long a caller waits for a slot. Default
     *                        {@code 0s} (shed immediately).
     * @param  callTimeout    the per-call budget. Default {@code 0s} (no
     *                        timeout).
     * @author                Malcolm Rozé
     * @since                 0.9.0
     */
    public record PolicyProperties(
        @DefaultValue("-1") int maxConcurrent, @DefaultValue("0s") Duration acquireTimeout,
        @DefaultValue("0s") Duration callTimeout) {

        /**
         * Converts these values into the neutral policy the gate enforces.
         *
         * @param  name the policy name.
         * @return      the resolved neutral policy.
         */
        public ResiliencePolicy toPolicy(final String name) {

            return new ResiliencePolicy(name, maxConcurrent, acquireTimeout, callTimeout);
        }
    }
}
