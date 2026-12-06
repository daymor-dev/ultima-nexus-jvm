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

package dev.daymor.ultimanexus.jvm.configuration.spring.featureflag;

import java.time.Duration;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagRule;

/**
 * The operator-owned half of every flag the application declares.
 *
 * <p>
 * Source names a flag; this names what the flag currently means, per
 * environment, without a recompile. Keys under {@code flags} are the
 * names {@code @FeatureFlag} refers to, so a dev profile can leave a
 * capability on while production keeps it dark or rolls it out to a
 * quarter of its tenants.
 * </p>
 *
 * {@snippet lang=properties :
 * ultima-nexus.feature-flags.enabled=true
 * ultima-nexus.feature-flags.flags.new-checkout.enabled=true
 * ultima-nexus.feature-flags.flags.new-checkout.tenants=acme,globex
 * ultima-nexus.feature-flags.flags.beta-search.enabled=true
 * ultima-nexus.feature-flags.flags.beta-search.rollout-percentage=25
 * }
 *
 * @param  enabled              whether the feature-flag support is
 *                              active.
 * @param  defaultWhenUndefined the decision applied to a flag no rule
 *                              defines.
 * @param  flags                the rules, keyed by flag name.
 * @param  store                the optional writable override store.
 * @param  admin                the optional admin endpoint.
 * @author                      Malcolm Rozé
 * @see                         FlagRule
 * @since                       0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.feature-flags")
public record FeatureFlagProperties(
    @DefaultValue("true") boolean enabled, @DefaultValue("false") boolean defaultWhenUndefined,
    @DefaultValue Map<String, FlagProperties> flags, @DefaultValue StoreProperties store,
    @DefaultValue AdminProperties admin) {

    /**
     * Creates the properties, defensively copying the rules.
     *
     * @param enabled              whether the support is active.
     * @param defaultWhenUndefined the decision for an undefined flag.
     * @param flags                the rules, keyed by flag name.
     * @param store                the optional writable override store.
     * @param admin                the optional admin endpoint.
     */
    public FeatureFlagProperties {

        flags = Collections.unmodifiableMap(new LinkedHashMap<>(flags));
    }

    /**
     * Converts the configured rules into the neutral contract type the
     * evaluation backend consumes.
     *
     * @return the rules, keyed by flag name, in declaration order.
     */
    public Map<String, FlagRule> toRules() {

        final Map<String, FlagRule> rules = new LinkedHashMap<>(flags.size());
        flags.forEach((name, properties) -> rules.put(name, properties.toRule()));
        return Collections.unmodifiableMap(rules);
    }

    /**
     * One flag's rule as an operator writes it.
     *
     * @param  enabled           whether the flag is on before tenant and
     *                           rollout narrowing.
     * @param  tenants           the tenants the flag is confined to,
     *                           empty for all tenants.
     * @param  rolloutPercentage the percentage of subjects admitted.
     * @author                   Malcolm Rozé
     * @since                    0.9.0
     */
    public record FlagProperties(
        @DefaultValue("false") boolean enabled, @DefaultValue Set<String> tenants,
        @DefaultValue("100") int rolloutPercentage) {

        /**
         * Creates the rule properties, defensively copying the tenants.
         *
         * @param enabled           whether the flag is on.
         * @param tenants           the tenant allow-list.
         * @param rolloutPercentage the admitted percentage.
         */
        public FlagProperties {

            tenants = Collections.unmodifiableSet(new LinkedHashSet<>(tenants));
        }

        /**
         * Converts these properties into the neutral rule.
         *
         * @return the rule.
         */
        public FlagRule toRule() {

            return new FlagRule(enabled, tenants, rolloutPercentage);
        }
    }

    /**
     * Which store, if any, persists runtime overrides over the configured rules.
     *
     * <p>
     * {@code none} (the default) keeps the flags read-only, exactly as
     * configured. {@code jdbc} or {@code r2dbc} persists the overrides in the
     * {@code feature_flag_override} table, merges them over the configured
     * rules and reloads them on the {@code refresh} interval so every
     * instance converges.
     * </p>
     *
     * {@snippet lang=properties :
     * ultima-nexus.feature-flags.store.type=r2dbc
     * ultima-nexus.feature-flags.store.refresh=PT15S
     * }
     *
     * @param type             where overrides are persisted.
     * @param refresh          how often overrides written by other instances are reloaded.
     * @param initializeSchema whether to create the table at startup when it is missing.
     */
    public record StoreProperties(
        @DefaultValue("none") StoreType type, @DefaultValue("PT15S") Duration refresh,
        @DefaultValue("true") boolean initializeSchema) {}

    /** Where runtime flag overrides are persisted. */
    public enum StoreType {

        /** No store: the flags stay read-only. */
        NONE,

        /** A relational table over JDBC. */
        JDBC,

        /** A relational table over R2DBC. */
        R2DBC
    }

    /**
     * The opt-in admin endpoint that lists the flags and switches them.
     *
     * <p>
     * Only registered when a store is configured. Every route answers
     * {@code 401} without a signed-in caller. Switching a flag ({@code PUT},
     * {@code DELETE}) answers {@code 403} to a caller without the {@code role};
     * reading them ({@code GET}) is open to any signed-in caller.
     * </p>
     *
     * {@snippet lang=properties :
     * ultima-nexus.feature-flags.admin.enabled=true
     * ultima-nexus.feature-flags.admin.role=ADMIN
     * }
     *
     * @param enabled whether the endpoint is registered.
     * @param path    the route, below the API prefix.
     * @param role    the role a caller needs, without the {@code ROLE_} prefix.
     */
    public record AdminProperties(
        @DefaultValue("false") boolean enabled, @DefaultValue("/flags") String path,
        @DefaultValue("ADMIN") String role) {}
}
