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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.Objects;

import dev.daymor.ultimanexus.jvm.processor.common.persistence.PersistencePolicyDirective;
import dev.daymor.ultimanexus.jvm.processor.common.resilience.ResilienceDirective;

/**
 * Bundles the per-entity policy selections — the behaviors an entity opts into
 * by name while leaving the tunable values to configuration.
 *
 * <p>
 * Both members follow the same split: the annotation names <em>which</em>
 * policy applies and the operator's {@code ultima-nexus.*} properties hold
 * <em>what</em> its values are. {@code persistencePolicy} guards the outbound
 * store call (retry, replica routing, port metrics); {@code resilience} guards
 * the inbound request path (concurrency bound, load shedding, call timeout).
 * Grouping them keeps {@link EmissionOptions} within the framework's
 * record-component ceiling and puts the two policy directives where a reader
 * expects to find them together.
 * </p>
 *
 * {@snippet :
 *
 * PolicyOptions policies
 *     = new PolicyOptions(PersistencePolicyReader.resolve(typeElement), ResilienceReader.resolve(typeElement));
 *
 * boolean guarded = policies.resilience().present();
 * }
 *
 * @param  persistencePolicy the resolved {@code @PersistencePolicy} selection;
 *                           drives the generated
 *                           {@code {Entity}PersistencePolicyBinding} bean. Pass
 *                           {@link PersistencePolicyDirective#absent()} when the
 *                           annotation is absent.
 * @param  resilience        the resolved {@code @Resilience} selection; drives
 *                           the generated {@code {Entity}ResilienceBinding}
 *                           bean. Pass {@link ResilienceDirective#absent()} when
 *                           the annotation is absent.
 * @author                   Malcolm Rozé
 * @see                      EmissionOptions
 * @since                    0.9.0
 */
public record PolicyOptions(PersistencePolicyDirective persistencePolicy, ResilienceDirective resilience) {

    /**
     * Canonical constructor performing null-validation.
     *
     * @param persistencePolicy the resolved persistence-policy selection
     * @param resilience        the resolved resilience selection
     */
    public PolicyOptions {

        Objects.requireNonNull(persistencePolicy, "persistencePolicy");
        Objects.requireNonNull(resilience, "resilience");
    }

    /**
     * Returns the policy selections with both directives absent — the entity
     * carries neither annotation.
     *
     * @return the empty policy options.
     */
    public static PolicyOptions none() {

        return new PolicyOptions(PersistencePolicyDirective.absent(), ResilienceDirective.absent());
    }
}
