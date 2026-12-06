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

package dev.daymor.ultimanexus.jvm.application.contract.featureflag;

import java.util.LinkedHashSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link FlagRule}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FlagRuleTest {

    /** A tenant admitted by the pilot rule. */
    private static final String ACME = "acme";

    /** A tenant outside the pilot rule. */
    private static final String OTHER = "globex";

    /** A partial rollout percentage. */
    private static final int QUARTER = 25;

    /** The rejected component named in the validation message. */
    private static final String PERCENTAGE_FIELD = "rolloutPercentage";

    @Test
    void shouldAdmitEveryTenantWhenNoAllowListIsConfigured() {

        final FlagRule rule = FlagRule.on();

        assertThat(rule.admitsTenant(ACME)).isTrue();
        assertThat(rule.isTenantScoped()).isFalse();
    }

    @Test
    void shouldAdmitOnlyListedTenantsWhenAllowListIsConfigured() {

        final FlagRule rule = new FlagRule(true, Set.of(ACME), FlagRule.FULL_ROLLOUT);

        assertThat(rule.admitsTenant(ACME)).isTrue();
        assertThat(rule.admitsTenant(OTHER)).isFalse();
        assertThat(rule.isTenantScoped()).isTrue();
    }

    @Test
    void shouldRejectUnresolvedTenantWhenAllowListIsConfigured() {

        final FlagRule rule = new FlagRule(true, Set.of(ACME), FlagRule.FULL_ROLLOUT);

        assertThat(rule.admitsTenant(null)).isFalse();
    }

    @Test
    void shouldAdmitUnresolvedTenantWhenNoAllowListIsConfigured() {

        final FlagRule rule = FlagRule.on();

        assertThat(rule.admitsTenant(null)).isTrue();
    }

    @Test
    void shouldReportPartialRolloutWhenPercentageIsBelowFull() {

        final FlagRule rule = new FlagRule(true, Set.of(), QUARTER);

        assertThat(rule.isPartialRollout()).isTrue();
        assertThat(FlagRule.on().isPartialRollout()).isFalse();
    }

    @Test
    void shouldBeOffWhenCreatedOff() {

        final FlagRule rule = FlagRule.off();

        assertThat(rule.enabled()).isFalse();
    }

    @Test
    void shouldRejectPercentageAboveFullRollout() {

        assertThatThrownBy(() -> new FlagRule(true, Set.of(), FlagRule.FULL_ROLLOUT + 1))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(PERCENTAGE_FIELD);
    }

    @Test
    void shouldRejectNegativePercentage() {

        assertThatThrownBy(() -> new FlagRule(true, Set.of(), -1)).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(PERCENTAGE_FIELD);
    }

    @Test
    void shouldRejectMutationOfTheTenantsAfterConstruction() {

        final Set<String> source = new LinkedHashSet<>(Set.of(ACME));
        final FlagRule rule = new FlagRule(true, source, FlagRule.FULL_ROLLOUT);

        source.add(OTHER);

        assertThat(rule.tenants()).containsExactly(ACME);
    }
}
