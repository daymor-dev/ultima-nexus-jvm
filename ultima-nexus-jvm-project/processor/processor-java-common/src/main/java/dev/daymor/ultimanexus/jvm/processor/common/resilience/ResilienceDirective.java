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

package dev.daymor.ultimanexus.jvm.processor.common.resilience;

import java.util.Objects;

/**
 * The resolved {@code @Resilience} selection for one entity — the neutral,
 * code-generation-side view of which resilience policy the entity's operations
 * opt into.
 *
 * <p>
 * It carries only the developer's selection (the policy name), never the
 * operator's tunable values — those live in {@code ultima-nexus.resilience.*}
 * and are read at runtime, not at compile time. When the entity carries no
 * {@code @Resilience} the resolver returns {@link #absent()}; the code
 * generator then emits no binding bean for the entity, and its operations run
 * unguarded.
 * </p>
 *
 * {@snippet :
 * ResilienceDirective directive = ResilienceReader.resolve(typeElement);
 *
 * if (directive.present()) {
 *
 *     // emit the {Entity}ResilienceBinding bean naming directive.policyName()
 * }
 * }
 *
 * @param  present    whether the entity carries a {@code @Resilience}
 * @param  policyName the {@code policy()} name, or empty for the
 *                    {@code default} policy; verbatim from the annotation
 * @author            Malcolm Rozé
 * @see               ResilienceReader
 * @since             0.9.0
 */
public record ResilienceDirective(boolean present, String policyName) {

    /**
     * Validates the directive.
     *
     * @throws NullPointerException if {@code policyName} is {@code null}
     */
    public ResilienceDirective {

        Objects.requireNonNull(policyName, "policyName");
    }

    /**
     * The absent directive — the entity carries no {@code @Resilience}, so no
     * binding bean is emitted and its operations run unguarded.
     *
     * @return the shared absent directive
     */
    public static ResilienceDirective absent() {

        return new ResilienceDirective(false, "");
    }
}
