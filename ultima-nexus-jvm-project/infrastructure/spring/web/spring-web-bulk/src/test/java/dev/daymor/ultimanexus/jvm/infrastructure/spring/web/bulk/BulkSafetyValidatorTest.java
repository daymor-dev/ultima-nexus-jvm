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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk;

import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkOperation;
import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.exception.BulkSafetyViolationException;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link BulkSafetyValidator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BulkSafetyValidatorTest {

    /** Item-count cap used by the limits fixtures. */
    private static final int MAX_ITEMS = 100;

    /** Affected-row cap used by the limits fixtures. */
    private static final int MAX_ROWS = 10_000;

    /** A smaller affected-row cap used by the clamp test. */
    private static final int SMALL_CAP = 5000;

    /** A per-request override smaller than {@link #SMALL_CAP}. */
    private static final int SMALLER_OVERRIDE = 1000;

    /** A per-request override larger than {@link #SMALL_CAP}. */
    private static final int LARGER_OVERRIDE = 9999;

    /** Bounded-write {@code ?limit} fixture. */
    private static final int LIMIT = 100;

    /** Validator under test — stateless. */
    private final BulkSafetyValidator validator = new BulkSafetyValidator();

    @Test
    void shouldRejectUnfilteredWriteWhenPolicyEnforcesAndNotConfirmed() {

        final BulkLimits limits
            = BulkLimits.of(MAX_ITEMS, MAX_ROWS, Map.of(BulkOperation.DELETE_ALL, BulkSafety.ENFORCE), BulkSafety.OFF);

        assertThatThrownBy(() -> validator.requireUnfilteredWriteAllowed(BulkOperation.DELETE_ALL, limits, null, null))
            .isInstanceOf(BulkSafetyViolationException.class)
            .hasMessageContaining("DELETE_ALL");
    }

    @Test
    void shouldRejectEmptyFilteredWriteWhenPolicyEnforces() {

        final BulkLimits limits = BulkLimits.of(MAX_ITEMS, MAX_ROWS,
            Map.of(BulkOperation.DELETE_FILTERED, BulkSafety.ENFORCE), BulkSafety.OFF);

        assertThatThrownBy(() -> validator.requireUnfilteredWriteAllowed(BulkOperation.DELETE_FILTERED, limits, null,
            FilterRequest.of())).isInstanceOf(BulkSafetyViolationException.class)
            .hasMessageContaining("DELETE_FILTERED");
    }

    @Test
    void shouldAllowUnfilteredWriteWhenConfirmEmptyTrue() {

        final BulkLimits limits
            = BulkLimits.of(MAX_ITEMS, MAX_ROWS, Map.of(BulkOperation.DELETE_ALL, BulkSafety.ENFORCE), BulkSafety.OFF);

        assertThatCode(() -> validator.requireUnfilteredWriteAllowed(BulkOperation.DELETE_ALL, limits, "true", null))
            .doesNotThrowAnyException();
    }

    @Test
    void shouldAllowFilteredWriteWithNonEmptyPredicateEvenWhenPolicyEnforces() {

        final BulkLimits limits = BulkLimits.of(MAX_ITEMS, MAX_ROWS,
            Map.of(BulkOperation.DELETE_FILTERED, BulkSafety.ENFORCE), BulkSafety.OFF);
        final FilterRequest filter = FilterRequest.of(FilterCriterion.of("name", Operator.EQ, "Acme"));

        assertThatCode(
            () -> validator.requireUnfilteredWriteAllowed(BulkOperation.DELETE_FILTERED, limits, null, filter))
            .doesNotThrowAnyException();
    }

    @Test
    void shouldNotRejectUnfilteredWriteWhenPolicyIsWarn() {

        final BulkLimits limits = BulkLimits.of(MAX_ITEMS, MAX_ROWS,
            Map.of(BulkOperation.UPDATE_FILTERED, BulkSafety.WARN), BulkSafety.OFF);

        assertThatCode(() -> validator.requireUnfilteredWriteAllowed(BulkOperation.UPDATE_FILTERED, limits, null, null))
            .doesNotThrowAnyException();
    }

    // A body-driven batch writes only the items it was sent, so it is never a whole-collection write.
    @Test
    void shouldNotGuardBodyDrivenOperationsEvenWhenThePolicyEnforces() {

        final BulkLimits limits
            = BulkLimits.of(MAX_ITEMS, MAX_ROWS, Map.of(BulkOperation.SAVE_ALL, BulkSafety.ENFORCE), BulkSafety.OFF);

        assertThatCode(() -> validator.requireUnfilteredWriteAllowed(BulkOperation.SAVE_ALL, limits, null, null))
            .doesNotThrowAnyException();
    }

    @Test
    void shouldRejectMissingIdempotencyKeyWhenPolicyEnforces() {

        final BulkLimits limits = BulkLimits.of(MAX_ITEMS, MAX_ROWS, Map.of(), BulkSafety.ENFORCE);

        assertThatThrownBy(() -> validator.requireIdempotencyKey(limits, null))
            .isInstanceOf(BulkSafetyViolationException.class)
            .hasMessageContaining("Idempotency-Key");
        assertThatThrownBy(() -> validator.requireIdempotencyKey(limits, "   "))
            .isInstanceOf(BulkSafetyViolationException.class);
    }

    @Test
    void shouldAllowSuppliedIdempotencyKeyWhenPolicyEnforces() {

        final BulkLimits limits = BulkLimits.of(MAX_ITEMS, MAX_ROWS, Map.of(), BulkSafety.ENFORCE);

        assertThatCode(() -> validator.requireIdempotencyKey(limits, "client-key-1")).doesNotThrowAnyException();
    }

    @Test
    void shouldAllowMissingIdempotencyKeyWhenPolicyOff() {

        final BulkLimits limits = BulkLimits.of(MAX_ITEMS, MAX_ROWS, Map.of(), BulkSafety.OFF);

        assertThatCode(() -> validator.requireIdempotencyKey(limits, null)).doesNotThrowAnyException();
    }

    @Test
    void shouldRejectLimitWithoutOrder() {

        final BulkPreferences prefs = BulkPreferences.builder().limit(LIMIT).build();

        assertThatThrownBy(() -> validator.requireOrderWhenLimited(prefs)).isInstanceOf(InvalidInputException.class)
            .hasMessageContaining("?order");
    }

    @Test
    void shouldAcceptLimitWithOrder() {

        final BulkPreferences prefs = BulkPreferences.builder().limit(LIMIT).order("createdAt").build();

        assertThatCode(() -> validator.requireOrderWhenLimited(prefs)).doesNotThrowAnyException();
    }

    @Test
    void shouldClampPerRequestMaxAffectedToConfiguredCap() {

        final BulkLimits limits = BulkLimits.of(MAX_ITEMS, SMALL_CAP, Map.of(), BulkSafety.OFF);

        assertThat(validator.resolveAffectedRowCap(limits,
            BulkPreferences.builder().maxAffectedOverride(LARGER_OVERRIDE).build())).isEqualTo(SMALL_CAP);
        assertThat(validator.resolveAffectedRowCap(limits,
            BulkPreferences.builder().maxAffectedOverride(SMALLER_OVERRIDE).build())).isEqualTo(SMALLER_OVERRIDE);
        assertThat(validator.resolveAffectedRowCap(limits, BulkPreferences.none())).isEqualTo(SMALL_CAP);
    }
}
