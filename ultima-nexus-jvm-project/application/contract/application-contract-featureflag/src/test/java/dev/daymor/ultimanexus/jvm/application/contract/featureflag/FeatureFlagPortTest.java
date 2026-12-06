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
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * Unit tests for the default methods on {@link FeatureFlagPort}.
 *
 * <p>
 * These defaults are the gate every surface without a request to
 * short-circuit relies on, so the cases assert that a closed flag stops
 * the operation and that the raised exception carries the decision an
 * operator needs.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FeatureFlagPortTest {

    /** The flag under test. */
    private static final String FLAG = "new-checkout";

    /** The tenant a confined rule admits. */
    private static final String TENANT = "acme";

    @Test
    void shouldProceedWhenTheFlagIsOn() {

        final FeatureFlagPort port = portReturning(FlagDecision.on(FLAG));

        assertThatCode(() -> port.requireEnabled(FLAG)).doesNotThrowAnyException();
    }

    @Test
    void shouldRefuseWhenTheFlagIsOff() {

        final FeatureFlagPort port = portReturning(FlagDecision.off(FLAG, FlagReason.DISABLED));

        assertThatExceptionOfType(FeatureDisabledException.class).isThrownBy(() -> port.requireEnabled(FLAG));
    }

    @Test
    void shouldCarryTheDecisionOnTheRaisedException() {

        final FeatureFlagPort port = portReturning(FlagDecision.off(FLAG, FlagReason.TENANT_EXCLUDED));

        assertThatExceptionOfType(FeatureDisabledException.class)
            .isThrownBy(() -> port.requireEnabled(FLAG, FlagContext.forTenant(TENANT)))
            .satisfies(exception -> {

                assertThat(exception.getFlag()).isEqualTo(FLAG);
                assertThat(exception.getReason()).isEqualTo(FlagReason.TENANT_EXCLUDED);
            });
    }

    @Test
    void shouldNotNameTheFlagInTheMessageReachingTheCaller() {

        final FeatureFlagPort port = portReturning(FlagDecision.off(FLAG, FlagReason.DISABLED));

        assertThatExceptionOfType(FeatureDisabledException.class).isThrownBy(() -> port.requireEnabled(FLAG))
            .satisfies(exception -> assertThat(exception.getMessage()).doesNotContain(FLAG));
    }

    @Test
    void shouldEvaluateAgainstTheSuppliedSubject() {

        final FeatureFlagPort port = (flag, context) -> {

            if (TENANT.equals(context.tenant())) {

                return FlagDecision.on(flag);
            }
            return FlagDecision.off(flag, FlagReason.TENANT_EXCLUDED);
        };

        assertThat(port.isEnabled(FLAG, FlagContext.forTenant(TENANT))).isTrue();
        assertThat(port.isEnabled(FLAG)).isFalse();
    }

    private static FeatureFlagPort portReturning(final FlagDecision decision) {

        return (flag, context) -> decision;
    }
}
