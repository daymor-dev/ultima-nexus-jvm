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
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiUnavailable;
import dev.daymor.ultimanexus.jvm.application.contract.ai.QuotaExhausted;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link AiQuotaGovernor}, driven by a fake clock and the in-memory ledger.
 */
@DisplayName("AiQuotaGovernor")
class AiQuotaGovernorTest {

    /** The provider's reset zone. */
    private static final ZoneId LOS_ANGELES = ZoneId.of("America/Los_Angeles");

    /** The model id of the first model. */
    private static final String FIRST_ID = "first";

    /** The model id of the model without structured output. */
    private static final String PLAIN_ID = "plain";

    /** The model id of the embedding model. */
    private static final String EMBED_ID = "embed";

    /** Requests a minute fast enough that spacing never matters. */
    private static final int FAST_RPM = 6000;

    /** Tokens a minute no test reaches. */
    private static final long BIG_TPM = 1_000_000L;

    /** The tokens each test call is estimated at. */
    private static final int TOKENS = 10;

    /** The longest wait a call tolerates, in seconds. */
    private static final int MAX_WAIT_SECONDS = 5;

    /** A retry hint, in seconds. */
    private static final int HINT_SECONDS = 30;

    /** Requests a minute of the slow model: one every five seconds. */
    private static final int SLOW_RPM = 12;

    /** Requests a day the slow model never runs out of. */
    private static final int DAILY_PLENTY = 100;

    /** The longest wait the slow model's caller tolerates, in seconds. */
    private static final int SLOW_WAIT_SECONDS = 10;

    /** The day the tests start on. */
    private static final int TODAY = 12;

    /** The day after. */
    private static final int TOMORROW = 13;

    /** The year the tests run in. */
    private static final int YEAR = 2026;

    /** The month the tests run in. */
    private static final int MONTH = 10;

    /** The hour the tests start at. */
    private static final int NOON_HOUR = 12;

    /** The instant every test starts at. */
    private static final Instant NOON = at(TODAY, NOON_HOUR, 0);

    /** The first model: two requests a day. */
    private static final ModelLimits FIRST = new ModelLimits(FIRST_ID, FAST_RPM, BIG_TPM, 2, true, true, false);

    /** A model without structured output: one request a day. */
    private static final ModelLimits PLAIN = new ModelLimits(PLAIN_ID, FAST_RPM, BIG_TPM, 1, false, false, false);

    /** The embedding model: two requests a day. */
    private static final ModelLimits EMBED = new ModelLimits(EMBED_ID, FAST_RPM, BIG_TPM, 2, true, true, false);

    /** The clock the governor reads. */
    private MutableClock clock;

    /** The shared ledger. */
    private AiUsageLedger ledger;

    /** The governor under test. */
    private AiQuotaGovernor governor;

    private static Instant at(final int day, final int hour, final int second) {

        return ZonedDateTime.of(YEAR, MONTH, day, hour, 0, second, 0, LOS_ANGELES).toInstant();
    }

    @BeforeEach
    void setUp() {

        clock = new MutableClock(NOON);
        ledger = new InMemoryAiUsageLedger();
        governor = governorOver(ledger);
    }

    private AiQuotaGovernor governorOver(final AiUsageLedger shared) {

        return new AiQuotaGovernor(new QuotaPolicy(List.of(FIRST, PLAIN), EMBED, 1.0,
            Duration.ofSeconds(MAX_WAIT_SECONDS), Duration.ofMinutes(1), LOS_ANGELES), shared, clock);
    }

    private String admit(final AiNeed need) {

        return governor.admitChat(TOKENS, need).block().model();
    }

    @Test
    void shouldUseTheFirstModelUntilItsDayIsSpentWhenTheChainIsWalkedInOrder() {

        assertThat(admit(AiNeed.TEXT)).isEqualTo(FIRST_ID);
        assertThat(admit(AiNeed.TEXT)).isEqualTo(FIRST_ID);
        assertThat(admit(AiNeed.TEXT)).isEqualTo(PLAIN_ID);
    }

    @Test
    void shouldSkipModelWithoutTheCapabilityWhenTheCallIsStructured() {

        assertThat(admit(AiNeed.STRUCTURED)).isEqualTo(FIRST_ID);
        assertThat(admit(AiNeed.STRUCTURED)).isEqualTo(FIRST_ID);
        assertThatThrownBy(() -> admit(AiNeed.STRUCTURED)).isInstanceOf(QuotaExhausted.class);
    }

    @Test
    void shouldFailUnavailableWhenNoModelCanAnswerStructuredRequests() {

        final AiQuotaGovernor plainOnly = new AiQuotaGovernor(new QuotaPolicy(List.of(PLAIN), EMBED, 1.0,
            Duration.ofSeconds(MAX_WAIT_SECONDS), Duration.ofMinutes(1), LOS_ANGELES), ledger, clock);

        assertThatThrownBy(() -> plainOnly.admitChat(TOKENS, AiNeed.STRUCTURED).block())
            .isInstanceOf(AiUnavailable.class);
    }

    @Test
    void shouldResumeAtTheNextMidnightOfTheResetZoneWhenEveryModelIsSpent() {

        admit(AiNeed.TEXT);
        admit(AiNeed.TEXT);
        admit(AiNeed.TEXT);

        assertThatThrownBy(() -> admit(AiNeed.TEXT)).isInstanceOfSatisfying(QuotaExhausted.class,
            refusal -> assertThat(refusal.resumeAt()).isEqualTo(at(TOMORROW, 0, 0)));
    }

    @Test
    void shouldOpenTheChainAgainWhenTheResetZoneRollsOverMidnight() {

        admit(AiNeed.TEXT);
        admit(AiNeed.TEXT);
        admit(AiNeed.TEXT);
        clock.set(at(TOMORROW, 0, 1));

        assertThat(admit(AiNeed.TEXT)).isEqualTo(FIRST_ID);
    }

    @Test
    void shouldKeepTheCountWhenTheGovernorIsRecreatedOverTheSameLedger() {

        admit(AiNeed.TEXT);
        admit(AiNeed.TEXT);

        final AiQuotaGovernor restarted = governorOver(ledger);

        assertThat(restarted.admitChat(TOKENS, AiNeed.TEXT).block().model()).isEqualTo(PLAIN_ID);
    }

    @Test
    void shouldMoveToTheNextModelWhenTheFirstIsBlockedByRetryHint() {

        final Instant until
            = governor.rateLimited(FIRST_ID, RateLimitKind.PER_MINUTE, Duration.ofSeconds(HINT_SECONDS)).block();

        assertThat(until).isEqualTo(NOON.plusSeconds(HINT_SECONDS));
        assertThat(admit(AiNeed.TEXT)).isEqualTo(PLAIN_ID);

        clock.advance(Duration.ofSeconds(HINT_SECONDS + 1));

        assertThat(admit(AiNeed.TEXT)).isEqualTo(FIRST_ID);
    }

    @Test
    void shouldBlockToMidnightWhenTheProviderNamesTheDayBelowTheConfiguredCap() {

        final Instant until = governor.rateLimited(FIRST_ID, RateLimitKind.PER_DAY, null).block();

        assertThat(until).isEqualTo(at(TOMORROW, 0, 0));
    }

    @Test
    void shouldBlockToMidnightWhenTheProviderAnswersRateLimitRepeatedlyWithoutHint() {

        governor.rateLimited(FIRST_ID, RateLimitKind.PER_MINUTE, null).block();
        final Instant second = governor.rateLimited(FIRST_ID, RateLimitKind.PER_MINUTE, null).block();

        assertThat(second).isEqualTo(at(TOMORROW, 0, 0));
    }

    @Test
    void shouldSpaceRequestsOfOneModelWhenTheRateIsPerMinute() {

        final ModelLimits slow = new ModelLimits("slow", SLOW_RPM, BIG_TPM, DAILY_PLENTY, true, true, false);
        final AiQuotaGovernor spaced = new AiQuotaGovernor(new QuotaPolicy(List.of(slow), EMBED, 1.0,
            Duration.ofSeconds(SLOW_WAIT_SECONDS), Duration.ofMinutes(1), LOS_ANGELES), ledger, clock);

        assertThat(spaced.admitChat(1, AiNeed.TEXT).block().delay()).isZero();
        assertThat(spaced.admitChat(1, AiNeed.TEXT).block().delay()).isEqualTo(Duration.ofSeconds(MAX_WAIT_SECONDS));
    }

    @Test
    void shouldAlwaysAdmitEmbeddingsOnThePinnedModelWhenChatModelsAreSpent() {

        admit(AiNeed.TEXT);
        admit(AiNeed.TEXT);
        admit(AiNeed.TEXT);

        assertThat(governor.admitEmbedding().block().model()).isEqualTo(EMBED_ID);
        assertThat(governor.policy().embedding().id()).isEqualTo(EMBED_ID);
    }

    @Test
    void shouldReportRemainingRequestsAndExhaustionWhenStatusIsRead() {

        admit(AiNeed.TEXT);

        final QuotaStatus open = governor.status().block();

        assertThat(open.exhausted()).isFalse();
        assertThat(open.chat()).extracting(ModelQuota::remaining).containsExactly(1, 1);

        admit(AiNeed.TEXT);
        admit(AiNeed.TEXT);

        final QuotaStatus spent = governor.status().block();

        assertThat(spent.exhausted()).isTrue();
        assertThat(spent.resumeAt()).isNotNull();
        assertThat(spent.embedding().model()).isEqualTo(EMBED_ID);
    }
}
