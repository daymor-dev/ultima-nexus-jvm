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
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagContext;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagDecision;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagReason;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagRule;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ConfigFeatureFlagProvider}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ConfigFeatureFlagProviderTest {

    /** The flag under test. */
    private static final String FLAG = "new-checkout";

    /** A tenant admitted by the pilot rule. */
    private static final String ACME = "acme";

    /** A tenant outside the pilot rule. */
    private static final String OTHER = "globex";

    /** Prefix of the synthetic subject identities. */
    private static final String USER_PREFIX = "user-";

    /** A half-audience rollout percentage. */
    private static final int HALF = 50;

    /** A sample size large enough to show the rollout share. */
    private static final int SAMPLE = 1000;

    /** A rollout percentage whose admitted share is asserted. */
    private static final int THIRTY = 30;

    /** Lower bound of the tolerated admitted count for a 30% rollout. */
    private static final int LOWER_BOUND = 230;

    /** Upper bound of the tolerated admitted count for a 30% rollout. */
    private static final int UPPER_BOUND = 370;

    /** Repeat count proving a decision is stable. */
    private static final int REPEATS = 20;

    @Test
    void shouldApplyDefaultWhenNoRuleDefinesTheFlag() {

        final ConfigFeatureFlagProvider provider = new ConfigFeatureFlagProvider(Map::of);

        final FlagDecision decision = provider.evaluate(FLAG, FlagContext.EMPTY);

        assertThat(decision.enabled()).isFalse();
        assertThat(decision.reason()).isEqualTo(FlagReason.NOT_FOUND);
    }

    @Test
    void shouldApplyConfiguredDefaultWhenNoRuleDefinesTheFlag() {

        final ConfigFeatureFlagProvider provider = new ConfigFeatureFlagProvider(Map::of, true);

        assertThat(provider.evaluate(FLAG, FlagContext.EMPTY).enabled()).isTrue();
    }

    @Test
    void shouldReportDisabledWhenRuleIsOff() {

        final FlagDecision decision = providerFor(FlagRule.off()).evaluate(FLAG, FlagContext.forTenant(ACME));

        assertThat(decision.enabled()).isFalse();
        assertThat(decision.reason()).isEqualTo(FlagReason.DISABLED);
    }

    @Test
    void shouldEnableForListedTenant() {

        final FlagRule rule = new FlagRule(true, Set.of(ACME), FlagRule.FULL_ROLLOUT);

        assertThat(providerFor(rule).isEnabled(FLAG, FlagContext.forTenant(ACME))).isTrue();
    }

    @Test
    void shouldExcludeUnlistedTenant() {

        final FlagRule rule = new FlagRule(true, Set.of(ACME), FlagRule.FULL_ROLLOUT);

        final FlagDecision decision = providerFor(rule).evaluate(FLAG, FlagContext.forTenant(OTHER));

        assertThat(decision.enabled()).isFalse();
        assertThat(decision.reason()).isEqualTo(FlagReason.TENANT_EXCLUDED);
    }

    @Test
    void shouldExcludeUnresolvedTenantFromTenantScopedRule() {

        final FlagRule rule = new FlagRule(true, Set.of(ACME), FlagRule.FULL_ROLLOUT);

        final FlagDecision decision = providerFor(rule).evaluate(FLAG, FlagContext.EMPTY);

        assertThat(decision.enabled()).isFalse();
        assertThat(decision.reason()).isEqualTo(FlagReason.TENANT_EXCLUDED);
    }

    @Test
    void shouldEnableEveryoneAtFullRollout() {

        assertThat(providerFor(FlagRule.on()).isEnabled(FLAG, FlagContext.EMPTY)).isTrue();
    }

    @Test
    void shouldExcludeSubjectWithoutTargetingKeyFromPartialRollout() {

        final FlagRule rule = new FlagRule(true, Set.of(), HALF);

        final FlagDecision decision = providerFor(rule).evaluate(FLAG, FlagContext.EMPTY);

        assertThat(decision.enabled()).isFalse();
        assertThat(decision.reason()).isEqualTo(FlagReason.ROLLOUT_EXCLUDED);
    }

    @Test
    void shouldExcludeEverySubjectAtZeroPercentRollout() {

        final ConfigFeatureFlagProvider provider = providerFor(new FlagRule(true, Set.of(), 0));

        for (int subject = 0; subject < HALF; subject++) {

            assertThat(provider.isEnabled(FLAG, FlagContext.forKey(USER_PREFIX + subject))).isFalse();
        }
    }

    @Test
    void shouldAdmitEverySubjectAtFullRolloutPercentage() {

        final ConfigFeatureFlagProvider provider = providerFor(new FlagRule(true, Set.of(), FlagRule.FULL_ROLLOUT));

        for (int subject = 0; subject < HALF; subject++) {

            assertThat(provider.isEnabled(FLAG, FlagContext.forKey(USER_PREFIX + subject))).isTrue();
        }
    }

    @Test
    void shouldReturnTheSameDecisionForTheSameSubjectAcrossEvaluations() {

        final ConfigFeatureFlagProvider provider = providerFor(new FlagRule(true, Set.of(), HALF));
        final FlagContext subject = FlagContext.forKey(USER_PREFIX + "42");

        final boolean first = provider.isEnabled(FLAG, subject);

        for (int attempt = 0; attempt < REPEATS; attempt++) {

            assertThat(provider.isEnabled(FLAG, subject)).isEqualTo(first);
        }
    }

    @Test
    void shouldAdmitRoughlyTheConfiguredShareOfSubjects() {

        final ConfigFeatureFlagProvider provider = providerFor(new FlagRule(true, Set.of(), THIRTY));
        int admitted = 0;

        for (int subject = 0; subject < SAMPLE; subject++) {

            if (provider.isEnabled(FLAG, FlagContext.forKey(USER_PREFIX + subject))) {

                admitted++;
            }
        }
        assertThat(admitted).isBetween(LOWER_BOUND, UPPER_BOUND);
    }

    @Test
    void shouldSeeRuleChangesWithoutRebuildingTheProvider() {

        final Map<String, FlagRule> mutable = new HashMap<>();
        mutable.put(FLAG, FlagRule.off());
        final ConfigFeatureFlagProvider provider = new ConfigFeatureFlagProvider(() -> mutable);

        assertThat(provider.isEnabled(FLAG, FlagContext.EMPTY)).isFalse();

        mutable.put(FLAG, FlagRule.on());

        assertThat(provider.isEnabled(FLAG, FlagContext.EMPTY)).isTrue();
    }

    private static ConfigFeatureFlagProvider providerFor(final FlagRule rule) {

        return new ConfigFeatureFlagProvider(() -> Map.of(FLAG, rule));
    }
}
