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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.quota;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link AiQuotaGovernor#settle}, driven by a fake clock and the in-memory ledger.
 */
@DisplayName("AiQuotaGovernor settle")
class AiQuotaGovernorSettleTest {

    /** The provider's reset zone. */
    private static final ZoneId ZONE = ZoneId.of("America/Los_Angeles");

    /** The day of the fixed clock in the reset zone. */
    private static final LocalDate DAY = LocalDate.parse("2026-10-12");

    /** The model id of the first model. */
    private static final String FIRST_ID = "first";

    /** The model id of the tight model. */
    private static final String TIGHT_ID = "tight";

    /** The model id of the embedding model. */
    private static final String EMBED_ID = "embed";

    /** Requests a minute fast enough that spacing never matters. */
    private static final int FAST_RPM = 6000;

    /** Tokens a minute no test reaches. */
    private static final long BIG_TPM = 1_000_000L;

    /** Requests a day of the models. */
    private static final int RPD = 50;

    /** The tokens each test call is estimated at. */
    private static final int TOKENS = 10;

    /** A provider figure above the estimate. */
    private static final int HIGHER = 50;

    /** A provider figure below the estimate. */
    private static final int LOWER = 4;

    /** The tokens a minute of the tight model. */
    private static final long TIGHT_TPM = 100L;

    /** A figure that nearly fills the tight model's minute. */
    private static final int NEARLY_FULL = 95;

    /** The longest wait a call tolerates, in seconds. */
    private static final int MAX_WAIT_SECONDS = 5;

    /** The ledger shared by the governors. */
    private InMemoryAiUsageLedger ledger;

    /** The governor under test. */
    private AiQuotaGovernor governor;

    @BeforeEach
    void setUp() {

        ledger = new InMemoryAiUsageLedger();
        governor = governorOver(List.of(model(FIRST_ID, BIG_TPM)));
    }

    private AiQuotaGovernor governorOver(final List<ModelLimits> chain) {

        return new AiQuotaGovernor(new QuotaPolicy(chain, model(EMBED_ID, BIG_TPM), 1.0,
            Duration.ofSeconds(MAX_WAIT_SECONDS), Duration.ofMinutes(1), ZONE), ledger,
            new MutableClock(Instant.parse("2026-10-12T19:00:00Z")));
    }

    private static ModelLimits model(final String id, final long tpm) {

        return new ModelLimits(id, FAST_RPM, tpm, RPD, true, true, false);
    }

    private long tokensToday(final String model) {

        return ledger.usage(model, DAY).block().tokensEst();
    }

    private String admit(final AiQuotaGovernor over) {

        return over.admitChat(TOKENS, AiNeed.TEXT).block().model();
    }

    @Test
    void shouldKeepTheEstimateWhenTheProviderReportsNoTokens() {

        admit(governor);
        governor.settle(FIRST_ID, TOKENS, 0).block();

        assertThat(tokensToday(FIRST_ID)).isEqualTo(TOKENS);
    }

    @Test
    void shouldRaiseTheDayCountWhenTheProviderReportsMoreThanTheEstimate() {

        admit(governor);
        governor.settle(FIRST_ID, TOKENS, HIGHER).block();

        assertThat(tokensToday(FIRST_ID)).isEqualTo(HIGHER);
    }

    @Test
    void shouldLowerTheDayCountWhenTheProviderReportsLessThanTheEstimate() {

        admit(governor);
        governor.settle(FIRST_ID, TOKENS, LOWER).block();

        assertThat(tokensToday(FIRST_ID)).isEqualTo(LOWER);
    }

    @Test
    void shouldKeepTheCorrectedFigureWhenTheGovernorIsRecreatedOverTheSameLedger() {

        admit(governor);
        governor.settle(FIRST_ID, TOKENS, HIGHER).block();

        final AiQuotaGovernor restarted = governorOver(List.of(model(FIRST_ID, BIG_TPM)));

        assertThat(tokensToday(FIRST_ID)).isEqualTo(HIGHER);

        restarted.settle(FIRST_ID, HIGHER, LOWER).block();

        assertThat(tokensToday(FIRST_ID)).isEqualTo(LOWER);
    }

    @Test
    void shouldGrowTheMinuteWindowWhenTheProviderReportsMoreAndNeverShrinkIt() {

        final AiQuotaGovernor tightFirst = governorOver(List.of(model(TIGHT_ID, TIGHT_TPM), model(FIRST_ID, BIG_TPM)));

        assertThat(admit(tightFirst)).isEqualTo(TIGHT_ID);

        tightFirst.settle(TIGHT_ID, TOKENS, NEARLY_FULL).block();

        assertThat(admit(tightFirst)).isEqualTo(FIRST_ID);

        tightFirst.settle(TIGHT_ID, NEARLY_FULL, 1).block();

        assertThat(tokensToday(TIGHT_ID)).isEqualTo(1L);
        assertThat(admit(tightFirst)).isEqualTo(FIRST_ID);
    }
}
