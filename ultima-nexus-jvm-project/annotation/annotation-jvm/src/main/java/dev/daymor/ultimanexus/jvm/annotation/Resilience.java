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
 * Bounds how much work an entity's generated operations accept at once —
 * limiting concurrency, shedding excess load, and capping how long one call may
 * run — so a traffic spike or a slow dependency degrades this entity instead of
 * collapsing the service.
 *
 * <p>
 * This annotation carries <em>which</em> policy applies, never the tunable
 * numbers. {@link #policy()} names a policy whose values (concurrency limit,
 * how long a caller waits for a slot, the per-call time budget) live under
 * {@code ultima-nexus.resilience.policy.<name>}, so a developer commits "this
 * entity needs a strict limit" in source while an operator tunes "strict = eight
 * at once in prod, two in dev" per environment. It is the request-path peer of
 * {@code @PersistencePolicy} (which names a retry policy and defers the attempt
 * count to config) and {@code @RateLimit} (which names a tier and defers the
 * count to config).
 * </p>
 *
 * <p>
 * The limit guards the entity's service, not one transport's handler, so every
 * input transport shares it: a REST call, a consumed message, a CLI invocation,
 * and a reactive request all draw from the same allowance rather than each
 * getting a private one. That is what makes the bound meaningful — the point is
 * to protect a downstream resource, which does not care which door the traffic
 * came through.
 * </p>
 *
 * <p>
 * The annotation is entirely optional. An entity with no {@code @Resilience}
 * inherits the {@code default} policy from {@code ultima-nexus.resilience.*}
 * (which bounds nothing unless configured), so adding it costs nothing until an
 * operator sets values. Naming a policy that is not defined in configuration
 * resolves to the {@code default} policy at startup with a single warning that
 * names the missing policy — a typo degrades gracefully rather than failing the
 * build or the boot.
 * </p>
 *
 * <p>
 * A call that cannot get a slot within the policy's wait is rejected as
 * temporarily unavailable ({@code 503} with a {@code Retry-After} hint over
 * HTTP), and one that outruns its budget is abandoned the same way. Both are
 * healthy responses to saturation: refusing work the service cannot start
 * promptly keeps latency bounded for the calls it did admit.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @PersistJpa
 * @Resilience(policy = "strict")
 * public record Order(@Nullable UUID id, String reference) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    PersistencePolicy
 * @see    RateLimit
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface Resilience {

    /**
     * Names the resilience policy applied to this entity's operations.
     *
     * <p>
     * The value is a key under
     * {@code ultima-nexus.resilience.policy.<name>}, where the concurrency
     * limit, acquire wait, and call-timeout budget live. Empty (the default)
     * inherits the {@code default} policy from configuration. A named policy
     * absent from configuration falls back to {@code default} with a startup
     * warning.
     * </p>
     *
     * @return the policy name, or empty for the {@code default} policy
     */
    String policy() default "";
}
