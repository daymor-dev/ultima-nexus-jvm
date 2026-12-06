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

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FeatureFlagPort;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagContext;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagDecision;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagReason;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagRule;

/**
 * Evaluates flags against rules held in the application's own
 * configuration.
 *
 * <p>
 * The zero-infrastructure backend: rules come from
 * {@code ultima-nexus.feature-flags.flags}, so an application gets
 * per-environment switches, tenant allow-lists, and percentage rollouts
 * without running a flag platform. A managed backend implements the same
 * {@link FeatureFlagPort} and replaces this one when targeting rules
 * outgrow what configuration expresses.
 * </p>
 *
 * <p>
 * Rules are read through a {@link Supplier} rather than captured once,
 * so a configuration source that refreshes at runtime takes effect
 * without rebuilding this bean — which is the entire point of a flag.
 * </p>
 *
 * {@snippet :
 *
 * FeatureFlagPort flags = new ConfigFeatureFlagProvider(() -> Map.of("new-checkout", FlagRule.on()));
 *
 * boolean enabled = flags.isEnabled("new-checkout", FlagContext.forTenant("acme"));
 * }
 *
 * @author Malcolm Rozé
 * @see    FeatureFlagPort
 * @see    RolloutBucket
 * @since  0.9.0
 */
public class ConfigFeatureFlagProvider implements FeatureFlagPort {

    /** Supplies the current rules, re-read on every evaluation. */
    private final Supplier<Map<String, FlagRule>> rules;

    /** The decision applied to a flag no rule defines. */
    private final boolean defaultWhenUndefined;

    /**
     * Creates a provider that treats an undefined flag as off.
     *
     * @param rules supplies the current rules by flag name.
     */
    public ConfigFeatureFlagProvider(final Supplier<Map<String, FlagRule>> rules) {

        this(rules, false);
    }

    /**
     * Creates a provider over the supplied rules.
     *
     * @param rules                supplies the current rules by flag
     *                             name.
     * @param defaultWhenUndefined the decision applied to a flag no rule
     *                             defines.
     */
    public ConfigFeatureFlagProvider(final Supplier<Map<String, FlagRule>> rules, final boolean defaultWhenUndefined) {

        this.rules = Objects.requireNonNull(rules, "rules");
        this.defaultWhenUndefined = defaultWhenUndefined;
    }

    @Override
    public FlagDecision evaluate(final String flag, final FlagContext context) {

        Objects.requireNonNull(flag, "flag");
        Objects.requireNonNull(context, "context");
        final FlagRule rule = currentRules().get(flag);

        if (rule == null) {

            return FlagDecision.notFound(flag, defaultWhenUndefined);
        }
        final FlagReason exclusion = exclusionOf(rule, context);

        if (exclusion != null) {

            return FlagDecision.off(flag, exclusion);
        }
        return applyRollout(flag, context, rule);
    }

    private static @Nullable FlagReason exclusionOf(final FlagRule rule, final FlagContext context) {

        if (!rule.enabled()) {

            return FlagReason.DISABLED;
        }

        if (!rule.admitsTenant(context.tenant())) {

            return FlagReason.TENANT_EXCLUDED;
        }
        return null;
    }

    private FlagDecision applyRollout(final String flag, final FlagContext context, final FlagRule rule) {

        if (!rule.isPartialRollout()) {

            return FlagDecision.on(flag);
        }

        if (admitsByRollout(flag, context, rule)) {

            return FlagDecision.on(flag);
        }
        return FlagDecision.off(flag, FlagReason.ROLLOUT_EXCLUDED);
    }

    private boolean admitsByRollout(final String flag, final FlagContext context, final FlagRule rule) {

        return context.effectiveTargetingKey()
            .map(targetKey -> RolloutBucket.of(flag, targetKey) < rule.rolloutPercentage())
            .orElse(false);
    }

    private Map<String, FlagRule> currentRules() {

        final Map<String, FlagRule> current = rules.get();

        if (current == null) {

            return Map.of();
        }
        return Collections.unmodifiableMap(new LinkedHashMap<>(current));
    }
}
