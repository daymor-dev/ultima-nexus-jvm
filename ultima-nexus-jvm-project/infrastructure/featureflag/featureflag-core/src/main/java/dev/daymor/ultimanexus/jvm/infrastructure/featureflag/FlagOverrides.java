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

package dev.daymor.ultimanexus.jvm.infrastructure.featureflag;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagOverride;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagRule;

/**
 * Holds the runtime overrides in memory and merges them over the configured
 * flag rules.
 *
 * <p>
 * The evaluation path reads this snapshot and never the database: a write
 * updates it at once on the instance that took it, and a periodic reload
 * brings the other instances' writes in. An override replaces only a flag's
 * enablement — the configured tenant allow-list and rollout percentage stay —
 * and a flag with no configured rule becomes a fully rolled-out rule.
 * </p>
 *
 * {@snippet :
 *
 * FlagOverrides overrides = new FlagOverrides();
 * overrides.put(new FlagOverride("ai-tagging", false));
 * Map<String, FlagRule> rules = overrides.mergedOver(configured);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class FlagOverrides {

    /** The current overrides by flag name, replaced as a whole. */
    private final AtomicReference<Map<String, Boolean>> current = new AtomicReference<>(Map.of());

    /**
     * Replaces every override, as a reload does.
     *
     * @param overrides the enabled state by flag name.
     */
    public void replace(final Map<String, Boolean> overrides) {

        current.set(Map.copyOf(Objects.requireNonNull(overrides, "overrides")));
    }

    /**
     * Sets one override.
     *
     * @param override the flag and its new state.
     */
    public void put(final FlagOverride override) {

        current.updateAndGet(overrides -> {

            final Map<String, Boolean> next = new HashMap<>(overrides);
            next.put(override.name(), override.enabled());
            return Map.copyOf(next);
        });
    }

    /**
     * Removes one override.
     *
     * @param name the flag name.
     */
    public void remove(final String name) {

        current.updateAndGet(overrides -> {

            final Map<String, Boolean> next = new HashMap<>(overrides);
            next.remove(name);
            return Map.copyOf(next);
        });
    }

    /**
     * Returns the current overrides.
     *
     * @return the enabled state by flag name, never modifiable by the caller.
     */
    public Map<String, Boolean> snapshot() {

        return current.get();
    }

    /**
     * Returns the configured rules with the overrides put over them.
     *
     * @param  configured the rules the application is configured with.
     * @return            the rules to evaluate, by flag name.
     */
    public Map<String, FlagRule> mergedOver(final Map<String, FlagRule> configured) {

        final Map<String, FlagRule> merged = new HashMap<>(configured);
        current.get().forEach((name, enabled) -> {

            final FlagRule base = configured.get(name);

            if (base == null) {

                merged.put(name, new FlagRule(enabled, Set.of(), FlagRule.FULL_ROLLOUT));
            } else {

                merged.put(name, new FlagRule(enabled, base.tenants(), base.rolloutPercentage()));
            }
        });
        return Map.copyOf(merged);
    }
}
