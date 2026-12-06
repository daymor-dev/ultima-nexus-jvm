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

package dev.daymor.ultimanexus.jvm.processor.common.persistence;

import java.util.Objects;

/**
 * The resolved {@code @PersistencePolicy} selection for one entity — the
 * neutral, code-generation-side view of which persistence behaviors the entity's
 * output port opts into.
 *
 * <p>
 * It carries only the developer's selection (the policy name plus the two opt-in
 * flags), never the operator's tunable values — those live in
 * {@code ultima-nexus.persistence.*} and are read at runtime, not at compile
 * time. When the entity carries no {@code @PersistencePolicy} the resolver
 * returns {@link #absent()}; the code generator then emits no policy-binding bean
 * for the entity, and its port inherits the runtime {@code default} policy.
 * </p>
 *
 * {@snippet :
 * PersistencePolicyDirective directive = PersistencePolicyReader.resolve(typeElement);
 *
 * if (directive.present()) {
 *
 *     // emit the {Entity}PersistencePolicyBinding bean naming directive.policyName()
 * }
 * }
 *
 * @param  present     whether the entity carries a {@code @PersistencePolicy}
 * @param  policyName  the {@code retry()} policy name, or empty for the
 *                     {@code default} policy; verbatim from the annotation
 * @param  readReplica whether {@code readReplica()} opted this entity's reads into
 *                     replica routing
 * @param  portMetrics whether {@code portMetrics()} opted this entity into
 *                     port-boundary metrics
 * @author             Malcolm Rozé
 * @see                PersistencePolicyReader
 * @since              0.9.0
 */
public record PersistencePolicyDirective(boolean present, String policyName, boolean readReplica, boolean portMetrics) {

    /**
     * Validates the directive.
     *
     * @throws NullPointerException if {@code policyName} is {@code null}
     */
    public PersistencePolicyDirective {

        Objects.requireNonNull(policyName, "policyName");
    }

    /**
     * The absent directive — the entity carries no {@code @PersistencePolicy}, so
     * no binding bean is emitted and the runtime {@code default} policy applies.
     *
     * @return the shared absent directive
     */
    public static PersistencePolicyDirective absent() {

        return new PersistencePolicyDirective(false, "", false, false);
    }
}
