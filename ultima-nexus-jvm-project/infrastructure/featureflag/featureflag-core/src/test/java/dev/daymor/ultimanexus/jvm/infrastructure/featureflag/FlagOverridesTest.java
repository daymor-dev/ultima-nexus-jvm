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

import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagOverride;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagRule;

import static org.assertj.core.api.Assertions.assertThat;

class FlagOverridesTest {

    /** A fixture value shared by the tests. */
    private static final String TENANT = "acme";

    /** A fixture value shared by the tests. */
    private static final String FLAG = "ai-tagging";

    /** A fixture value shared by the tests. */
    private static final String UNCONFIGURED = "semantic-search";

    /** A fixture value shared by the tests. */
    private static final int HALF = 50;

    /** A fixture value shared by the tests. */
    private static final FlagRule CONFIGURED = new FlagRule(true, Set.of(TENANT), HALF);

    @Test
    void shouldKeepConfiguredRulesWhenNothingIsOverridden() {

        final Map<String, FlagRule> merged = new FlagOverrides().mergedOver(Map.of(FLAG, CONFIGURED));

        assertThat(merged).containsExactly(Map.entry(FLAG, CONFIGURED));
    }

    @Test
    void shouldReplaceOnlyEnablementWhenFlagIsConfigured() {

        final FlagOverrides overrides = new FlagOverrides();
        overrides.put(new FlagOverride(FLAG, false));

        final FlagRule rule = overrides.mergedOver(Map.of(FLAG, CONFIGURED)).get(FLAG);

        assertThat(rule).isEqualTo(new FlagRule(false, Set.of(TENANT), HALF));
    }

    @Test
    void shouldCreateFullyRolledOutRuleWhenFlagIsNotConfigured() {

        final FlagOverrides overrides = new FlagOverrides();
        overrides.put(new FlagOverride(UNCONFIGURED, true));

        assertThat(overrides.mergedOver(Map.of()).get(UNCONFIGURED)).isEqualTo(FlagRule.on());
    }

    @Test
    void shouldRestoreTheConfiguredRuleWhenOverrideIsRemoved() {

        final FlagOverrides overrides = new FlagOverrides();
        overrides.put(new FlagOverride(FLAG, false));
        overrides.remove(FLAG);

        assertThat(overrides.mergedOver(Map.of(FLAG, CONFIGURED)).get(FLAG)).isEqualTo(CONFIGURED);
    }

    @Test
    void shouldDropEarlierOverridesWhenReplaced() {

        final FlagOverrides overrides = new FlagOverrides();
        overrides.put(new FlagOverride(FLAG, false));
        overrides.replace(Map.of(UNCONFIGURED, true));

        assertThat(overrides.snapshot()).containsExactly(Map.entry(UNCONFIGURED, true));
    }
}
