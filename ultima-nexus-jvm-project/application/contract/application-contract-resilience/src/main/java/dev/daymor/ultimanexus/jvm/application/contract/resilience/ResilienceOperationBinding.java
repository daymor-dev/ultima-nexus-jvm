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

package dev.daymor.ultimanexus.jvm.application.contract.resilience;

/**
 * The compile-time-resolved link between one generated service bean and the
 * resilience policy its entity selected — the bridge that carries a
 * source-level {@code @Resilience} selection into the running application.
 *
 * <p>
 * The code generator emits one implementation per entity that carries a
 * {@code @Resilience}, each a small bean naming the entity's service bean and
 * the policy it opted into. The framework's resilience registrar reads these
 * bindings to decide which policy guards which operation — additive to the
 * generated stack, requiring no change to the service or controller shape. A
 * service with no binding is left unguarded, so an entity without
 * {@code @Resilience} pays nothing.
 * </p>
 *
 * <p>
 * The binding names the <em>service</em>, not a transport handler, which is
 * what makes one limit protect every input transport at once: a REST call, a
 * consumed message, a CLI invocation, and a reactive request all pass through
 * the same guarded bean, sharing its permits rather than each getting a private
 * allowance.
 * </p>
 *
 * {@snippet :
 * public final class OrderResilienceBinding implements ResilienceOperationBinding {
 *
 *     @Override
 *     public String serviceBeanName() {
 *
 *         return "orderService";
 *     }
 *
 *     @Override
 *     public String policyName() {
 *
 *         return "strict";
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ResiliencePolicy
 * @since  0.9.0
 */
public interface ResilienceOperationBinding {

    /**
     * The Spring bean name of the generated service this policy guards — the
     * key the registrar wraps by name.
     *
     * @return the service bean name; never blank
     */
    String serviceBeanName();

    /**
     * The name of the resilience policy the entity selected — a key under
     * {@code ultima-nexus.resilience.policy.<name>}, or empty for the
     * {@code default} policy.
     *
     * @return the selected policy name, possibly empty
     */
    String policyName();
}
