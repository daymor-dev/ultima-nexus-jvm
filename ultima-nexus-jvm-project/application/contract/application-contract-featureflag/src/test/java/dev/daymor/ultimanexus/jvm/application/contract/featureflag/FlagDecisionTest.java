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

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FlagDecision} and {@link FeatureDisabledException}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FlagDecisionTest {

    /** The flag under test. */
    private static final String FLAG = "new-checkout";

    @Test
    void shouldReportEnabledWhenSwitchedOn() {

        final FlagDecision decision = FlagDecision.on(FLAG);

        assertThat(decision.enabled()).isTrue();
        assertThat(decision.reason()).isEqualTo(FlagReason.ENABLED);
    }

    @Test
    void shouldCarryTheExcludingRuleWhenSwitchedOff() {

        final FlagDecision decision = FlagDecision.off(FLAG, FlagReason.TENANT_EXCLUDED);

        assertThat(decision.enabled()).isFalse();
        assertThat(decision.reason()).isEqualTo(FlagReason.TENANT_EXCLUDED);
    }

    @Test
    void shouldApplyDeclaredDefaultWhenFlagIsUndefined() {

        assertThat(FlagDecision.notFound(FLAG, true).enabled()).isTrue();
        assertThat(FlagDecision.notFound(FLAG, false).enabled()).isFalse();
        assertThat(FlagDecision.notFound(FLAG, true).reason()).isEqualTo(FlagReason.NOT_FOUND);
    }

    @Test
    void shouldApplyDeclaredDefaultWhenBackendFails() {

        final FlagDecision decision = FlagDecision.error(FLAG, true);

        assertThat(decision.enabled()).isTrue();
        assertThat(decision.reason()).isEqualTo(FlagReason.ERROR);
    }

    @Test
    void shouldCarryFlagAndReasonOnTheDisabledException() {

        final FeatureDisabledException exception
            = new FeatureDisabledException(FlagDecision.off(FLAG, FlagReason.ROLLOUT_EXCLUDED));

        assertThat(exception.getFlag()).isEqualTo(FLAG);
        assertThat(exception.getReason()).isEqualTo(FlagReason.ROLLOUT_EXCLUDED);
        assertThat(exception).hasMessageNotContaining(FLAG);
    }
}
