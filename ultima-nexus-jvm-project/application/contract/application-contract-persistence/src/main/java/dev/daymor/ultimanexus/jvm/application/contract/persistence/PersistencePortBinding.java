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

package dev.daymor.ultimanexus.jvm.application.contract.persistence;

/**
 * The compile-time-resolved link between one generated output-port bean and the
 * persistence policy its entity selected — the bridge that carries a source-level
 * {@code @PersistencePolicy} selection into the running application.
 *
 * <p>
 * The code generator emits one implementation per entity that carries a
 * {@code @PersistencePolicy}, each a small bean naming the entity's output-port
 * bean and the policy it opted into. The framework's persistence-behavior
 * registrar reads these bindings to decide which policy wraps which port —
 * additive to the generated stack, requiring no change to the port or service
 * shape, and leaving the custom-output-port escape hatch intact (a hand-written
 * port simply has no binding and inherits the {@code default} policy).
 * </p>
 *
 * {@snippet :
 * public final class OrderPersistencePolicyBinding implements PersistencePortBinding {
 *
 *     @Override
 *     public String portBeanName() {
 *
 *         return "orderOutputPort";
 *     }
 *
 *     @Override
 *     public String policyName() {
 *
 *         return "aggressive";
 *     }
 *
 *     @Override
 *     public boolean readReplica() {
 *
 *         return true;
 *     }
 *
 *     @Override
 *     public boolean portMetrics() {
 *
 *         return false;
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    PersistencePolicy
 * @since  0.9.0
 */
public interface PersistencePortBinding {

    /**
     * The Spring bean name of the generated output port this policy applies to —
     * the key the registrar wraps by name (there are two for a CQRS entity: the
     * read port and the write port).
     *
     * @return the output-port bean name; never blank
     */
    String portBeanName();

    /**
     * The name of the retry policy the entity selected — a key under
     * {@code ultima-nexus.persistence.retry.<name>}, or empty for the
     * {@code default} policy.
     *
     * @return the selected retry-policy name, possibly empty
     */
    String policyName();

    /**
     * Whether the entity opted its side-effect-free reads into replica routing.
     *
     * @return {@code true} to route this port's reads to the configured replica
     */
    boolean readReplica();

    /**
     * Whether the entity opted into port-boundary metrics.
     *
     * @return {@code true} to record port-boundary metrics for this port
     */
    boolean portMetrics();
}
