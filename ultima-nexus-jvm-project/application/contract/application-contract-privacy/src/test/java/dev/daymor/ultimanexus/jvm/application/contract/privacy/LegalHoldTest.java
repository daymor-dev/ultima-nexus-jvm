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

package dev.daymor.ultimanexus.jvm.application.contract.privacy;

import java.time.Duration;
import java.time.Instant;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link LegalHold}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class LegalHoldTest {

    /** The entity a hold is declared over across the tests. */
    private static final String ENTITY_TYPE = "Invoice";

    /** The stated lawful reason used across the tests. */
    private static final String REASON = "tax-retention";

    /** A fixed instant the tests reason about. */
    private static final Instant NOW = Instant.parse("2026-08-01T00:00:00Z");

    /** How far past {@link #NOW} a lapsed hold expired. */
    private static final Duration ONE_DAY = Duration.ofDays(1);

    /** A century out, proving an open-ended hold never lapses on its own. */
    private static final Duration ONE_CENTURY = Duration.ofDays(36_500);

    @Test
    void shouldApplyWhenLapseInstantIsStillAhead() {

        final LegalHold hold = LegalHold.until(ENTITY_TYPE, REASON, NOW.plus(ONE_DAY));

        assertThat(hold.appliesAt(NOW)).isTrue();
    }

    @Test
    void shouldNotApplyWhenLapseInstantHasPassed() {

        final LegalHold hold = LegalHold.until(ENTITY_TYPE, REASON, NOW.minus(ONE_DAY));

        assertThat(hold.appliesAt(NOW)).isFalse();
    }

    @Test
    void shouldNotApplyAtTheExactLapseInstant() {

        final LegalHold hold = LegalHold.until(ENTITY_TYPE, REASON, NOW);

        assertThat(hold.appliesAt(NOW)).isFalse();
    }

    @Test
    void shouldAlwaysApplyWhenOpenEnded() {

        final LegalHold hold = LegalHold.openEnded(ENTITY_TYPE, "unresolved-investigation");

        assertThat(hold.until()).isNull();
        assertThat(hold.appliesAt(NOW)).isTrue();
        assertThat(hold.appliesAt(NOW.plus(ONE_CENTURY))).isTrue();
    }

    @Test
    void shouldRejectBlankReasonWhenHoldWouldBeUnaccountable() {

        assertThatThrownBy(() -> LegalHold.openEnded(ENTITY_TYPE, "   ")).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("reason");
    }

    @Test
    void shouldRejectBlankEntityType() {

        assertThatThrownBy(() -> LegalHold.openEnded("", REASON)).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("entityType");
    }

    @Test
    void shouldRejectNullLapseInstantOnBoundedHold() {

        assertThatThrownBy(() -> LegalHold.until(ENTITY_TYPE, REASON, null)).isInstanceOf(NullPointerException.class)
            .hasMessage("until");
    }
}
