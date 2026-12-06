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

package dev.daymor.ultimanexus.jvm.processor.common.observability;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Resolved per-entity observability configuration read from the
 * {@code @Observed} annotation.
 *
 * <p>
 * Drives whether {@link #enabled()} the generated {@code @Service}
 * class carries a class-level
 * {@code @io.micrometer.observation.annotation.Observed} and, when
 * it does, the metric/span name prefix to use plus the set of CRUD
 * operations to weave the observation join point onto. The
 * {@link #spanName()} is the explicit prefix from
 * {@code @Observed(spanName = ...)} or empty when the generator
 * should derive it from the entity name. The {@link #operations()}
 * are the service method names from
 * {@code @Observed(operations = ...)}; an empty set observes every
 * operation.
 * </p>
 *
 * {@snippet :
 * ObservedConfig config = ObservedConfigResolver.resolve(typeElement);
 *
 * if (config.enabled() && config.observes("save")) {
 *
 *     // weave the observation override onto save
 * }
 * }
 *
 * @param  enabled    whether {@code @Observed} is present on the
 *                    source type.
 * @param  spanName   the explicit name prefix, or empty to derive it
 *                    from the entity name.
 * @param  operations the service method names to observe; empty
 *                    observes every operation.
 * @author            Malcolm Rozé
 * @see               dev.daymor.ultimanexus.jvm.annotation.Observed
 * @since             0.9.0
 */
public record ObservedConfig(boolean enabled, String spanName, Set<String> operations) {

    /** Shared disabled instance — no {@code @Observed} present. */
    private static final ObservedConfig DISABLED = new ObservedConfig(false, "", Set.of());

    /**
     * Canonical constructor defensively copying the operation set.
     *
     * @param enabled    whether {@code @Observed} is present.
     * @param spanName   the explicit name prefix.
     * @param operations the service method names to observe.
     */
    public ObservedConfig {

        operations = Collections.unmodifiableSet(new LinkedHashSet<>(operations));
    }

    /**
     * Returns the shared disabled configuration used when the source
     * type carries no {@code @Observed} annotation.
     *
     * {@snippet :
     *
     * ObservedConfig config = ObservedConfig.disabled();
     * }
     *
     * @return the disabled configuration.
     */
    public static ObservedConfig disabled() {

        return DISABLED;
    }

    /**
     * Returns whether the given service method should be observed:
     * {@code true} when no explicit operation selection was made
     * (observe all) or when the method is among the selected
     * operations.
     *
     * {@snippet :
     *
     * if (config.observes("findById")) {
     *
     *     // weave the override
     * }
     * }
     *
     * @param  methodName the service method name (for example
     *                    {@code save}, {@code findById}).
     * @return            whether the operation should be observed.
     */
    public boolean observes(final String methodName) {

        return operations.isEmpty() || operations.contains(methodName);
    }
}
