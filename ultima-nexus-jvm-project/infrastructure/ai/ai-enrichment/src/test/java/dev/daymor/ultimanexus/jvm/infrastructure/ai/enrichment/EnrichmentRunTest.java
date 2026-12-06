/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiProviderUnavailableException;
import dev.daymor.ultimanexus.jvm.application.contract.ai.QuotaExhausted;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.Rejection;
import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobFailures;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRetryAtException;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobState;
import dev.daymor.ultimanexus.jvm.application.contract.job.NonRetryableJobException;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReasonedJobException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * A batch run: partial answers, restart, quota, privacy, give-up.
 */
@DisplayName("EnrichmentEngine run")
class EnrichmentRunTest {

    /** The source name. */
    private static final String NAME = "genres";

    /** The instant the quota opens again. */
    private static final Instant RESUME = Instant.parse("2026-11-04T00:00:00Z");

    /** The clock. */
    private static final Instant NOW = Instant.parse("2026-11-03T12:00:00Z");

    /** The clock. */
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    /** The first row. */
    private static final String FIRST = "a";

    /** The second row. */
    private static final String SECOND = "b";

    /** The third row. */
    private static final String THIRD = "c";

    /** A genre in the vocabulary. */
    private static final String ROCK = "rock";

    /** The title of the first row. */
    private static final String ONE = "One";

    /** The title of the second row. */
    private static final String TWO = "Two";

    /** The title of the third row. */
    private static final String THREE = "Three";

    /** A batch of the first row. */
    private static final String PAYLOAD_A = "2|a";

    /** A batch of the first two rows. */
    private static final String PAYLOAD_AB = "2|a,b";

    /** A batch of three rows. */
    private static final String PAYLOAD_ABC = "2|a,b,c";

    /** A batch with more rows than the batch size. */
    private static final String TOO_MANY = "2|a,b,c,d,e,f";

    /** A batch whose identifier holds a space. */
    private static final String SPACED = "2|a b";

    /** The detail of a row of a batch that was given up. */
    private static final String GAVE_UP = "the batch was given up";

    /** The rows per prompt of the fixture. */
    private static final int BATCH = 5;

    /** The message of the neutral failure. */
    private static final String FAILED = "completion failed";

    /** The reason key of an overloaded provider. */
    private static final String UNAVAILABLE_KEY = "ultima-nexus.run.failure.ai-provider-unavailable";

    /** The overload status of the provider. */
    private static final int OVERLOADED = 503;

    /** The seconds a rate-limited provider asks to wait. */
    private static final long RETRY_AFTER = 90;

    /** A valid genre. */
    private static final String JAZZ = "jazz";

    /** The queue. */
    private final FakeQueue queue = new FakeQueue();

    /** The source. */
    private FakeSource source
        = new FakeSource(EnrichmentDefinition.of(NAME, 2).withFields(FakeSource.TITLE).withBatchSize(BATCH));

    private EnrichmentEngine engine(final ScriptedAi model) {

        return new EnrichmentEngine(List.of(source), model, queue, () -> Mono.just(Allowance.unlimited()), CLOCK);
    }

    private static Job job(final String payload) {

        return new Job("1", JobRequest.of(EnrichmentEngine.JOB_KIND, NAME, payload), JobState.RUNNING, 1, null, NOW,
            NOW);
    }

    private static ScriptedAi answering(final Answer.Tag... tags) {

        return new ScriptedAi(prompt -> Mono.just(new Answer(List.of(tags))));
    }

    @Test
    @DisplayName("should store the valid items, skip the invalid and report the unanswered")
    void shouldStoreValidItemsAndReportTheRestWhenTheAnswerIsPartial() {

        source.row(FIRST, ONE).row(SECOND, TWO).row(THIRD, THREE);

        engine(answering(new Answer.Tag(FIRST, JAZZ), new Answer.Tag(SECOND, "polka"))).run(job(PAYLOAD_ABC)).block();

        assertThat(source.stored()).containsExactly(Map.entry(FIRST, JAZZ));
        assertThat(source.rejections()).containsExactlyInAnyOrder(
            new Rejection(SECOND, Rejection.Reason.INVALID, "not in the vocabulary"),
            new Rejection(THIRD, Rejection.Reason.UNANSWERED, ""));
    }

    @Test
    @DisplayName("should drop an id the batch did not ask for and keep the first of a repeated id")
    void shouldDropUnknownAndRepeatedIdsWhenTheModelAnswersMore() {

        source.row(FIRST, ONE).row(SECOND, TWO);

        engine(answering(new Answer.Tag("zzz", JAZZ), new Answer.Tag(FIRST, JAZZ), new Answer.Tag(FIRST, ROCK)))
            .run(job(PAYLOAD_AB))
            .block();

        assertThat(source.stored()).containsOnlyKeys(FIRST).containsEntry(FIRST, JAZZ);
        assertThat(source.rejections()).extracting(Rejection::id).containsExactly(SECOND);
    }

    @Test
    @DisplayName("should report a row whose store fails as invalid and still store the others")
    void shouldStoreTheOthersWhenOneStoreFails() {

        source = new FakeSource(EnrichmentDefinition.of(NAME, 2).withFields(FakeSource.TITLE), Set.of(FIRST));
        source.row(FIRST, ONE).row(SECOND, TWO);

        engine(answering(new Answer.Tag(FIRST, JAZZ), new Answer.Tag(SECOND, ROCK))).run(job(PAYLOAD_AB)).block();

        assertThat(source.stored()).containsOnlyKeys(SECOND);
        assertThat(source.rejections())
            .containsExactly(new Rejection(FIRST, Rejection.Reason.INVALID, "the value could not be stored"));
    }

    @Test
    @DisplayName("should ask only for the rows still missing after an interrupted run")
    void shouldAskOnlyForTheMissingRowsWhenTheBatchRunsAgain() {

        source.row(FIRST, ONE).row(SECOND, TWO);
        final ScriptedAi model = answering(new Answer.Tag(FIRST, JAZZ), new Answer.Tag(SECOND, ROCK));
        final EnrichmentEngine engine = engine(model);

        engine(answering(new Answer.Tag(FIRST, JAZZ))).run(job(PAYLOAD_A)).block();
        engine.run(job(PAYLOAD_AB)).block();

        assertThat(model.prompts()).hasSize(1);
        assertThat(model.prompts().get(0).user()).contains("\"id\":\"b\"").doesNotContain("\"id\":\"a\"");
        assertThat(source.stored()).containsOnlyKeys(FIRST, SECOND);
    }

    @Test
    @DisplayName("should not call the model when nothing in the batch is pending")
    void shouldNotCallTheModelWhenTheBatchRunsTwice() {

        source.row(FIRST, ONE);
        final ScriptedAi model = answering(new Answer.Tag(FIRST, JAZZ));
        final EnrichmentEngine engine = engine(model);

        engine.run(job(PAYLOAD_A)).block();
        engine.run(job(PAYLOAD_A)).block();

        assertThat(model.prompts()).hasSize(1);
        assertThat(source.stored()).hasSize(1);
    }

    @Test
    @DisplayName("should retry at the instant the quota opens and store nothing when the quota is spent")
    void shouldRetryAtTheResumeInstantWhenTheQuotaIsExhausted() {

        source.row(FIRST, ONE);
        final ScriptedAi model = new ScriptedAi(prompt -> Mono.error(new QuotaExhausted("daily", RESUME)));

        assertThatThrownBy(() -> engine(model).run(job(PAYLOAD_A)).block())
            .isInstanceOfSatisfying(JobRetryAtException.class, retry -> assertThat(retry.retryAt()).isEqualTo(RESUME));
        assertThat(source.stored()).isEmpty();
        assertThat(source.rejections()).isEmpty();
    }

    @Test
    @DisplayName("should wait for the quota without calling the model when the budget is spent by the time it runs")
    void shouldRetryAtTheResumeInstantWithoutCallingTheModelWhenTheBudgetIsSpentAtRunTime() {

        source.row(FIRST, ONE);
        final ScriptedAi model = answering(new Answer.Tag(FIRST, JAZZ));
        final EnrichmentEngine spent
            = new EnrichmentEngine(List.of(source), model, queue, () -> Mono.just(Allowance.none(RESUME)), CLOCK);

        assertThatThrownBy(() -> spent.run(job(PAYLOAD_A)).block()).isInstanceOfSatisfying(JobRetryAtException.class,
            retry -> assertThat(retry.retryAt()).isEqualTo(RESUME));
        assertThat(model.prompts()).isEmpty();
        assertThat(source.stored()).isEmpty();
        assertThat(source.rejections()).isEmpty();
    }

    @Test
    @DisplayName("should not read the budget when nothing in the batch is pending any more")
    void shouldCompleteWithoutReadingTheBudgetWhenNothingIsPending() {

        final EnrichmentEngine failing = new EnrichmentEngine(List.of(source), answering(), queue,
            () -> Mono.error(new AssertionError("the budget must not be read")), CLOCK);

        failing.run(job(PAYLOAD_A)).block();

        assertThat(source.stored()).isEmpty();
    }

    @Test
    @DisplayName("should retry after the delay a rate-limited provider asked for")
    void shouldRetryAfterTheProviderDelayWhenRateLimited() {

        source.row(FIRST, ONE);
        final ScriptedAi model = new ScriptedAi(prompt -> Mono.error(new AiClientException("limited",
            AiClientException.TOO_MANY_REQUESTS, Duration.ofSeconds(RETRY_AFTER), null)));

        assertThatThrownBy(() -> engine(model).run(job(PAYLOAD_A)).block()).isInstanceOfSatisfying(
            JobRetryAtException.class, retry -> assertThat(retry.retryAt()).isEqualTo(NOW.plusSeconds(RETRY_AFTER)));
    }

    @Test
    @DisplayName("should fail the attempt for a plain provider error so the job backs off")
    void shouldFailTheAttemptWhenTheProviderFails() {

        source.row(FIRST, ONE);
        final ScriptedAi model = new ScriptedAi(prompt -> Mono.error(new AiClientException("boom")));

        assertThatThrownBy(() -> engine(model).run(job(PAYLOAD_A)).block())
            .isInstanceOfSatisfying(ReasonedJobException.class, failure -> {

                assertThat(failure.reasonKey()).isEqualTo("ultima-nexus.run.failure.ai-upstream-error");
                assertThat(failure.getCause()).isInstanceOf(AiClientException.class);
            });
    }

    @Test
    @DisplayName("should report an overloaded provider with its reason, its sanitized sentence and the cause kept")
    void shouldNameTheReasonWhenTheProviderIsOverloaded() {

        source.row(FIRST, ONE);
        final ScriptedAi model = new ScriptedAi(prompt -> Mono.error(AiClientException.of(FAILED, OVERLOADED, null,
            new IllegalStateException("503 . This model is currently experiencing high demand."))));

        assertThatThrownBy(() -> engine(model).run(job(PAYLOAD_A)).block())
            .isInstanceOfSatisfying(ReasonedJobException.class, failure -> {

                assertThat(failure.reasonKey()).isEqualTo(UNAVAILABLE_KEY);
                assertThat(JobFailures.describe(failure))
                    .startsWith("[ultima-nexus.run.failure.ai-provider-unavailable]")
                    .contains("high demand")
                    .contains("HTTP 503");
                assertThat(failure.getCause()).isInstanceOf(AiProviderUnavailableException.class);
            });
    }

    @Test
    @DisplayName("should retry an overloaded provider at the instant it asked for and name the reason")
    void shouldRetryAtTheInstantAnOverloadedProviderAskedFor() {

        source.row(FIRST, ONE);
        final ScriptedAi model = new ScriptedAi(
            prompt -> Mono.error(AiClientException.of(FAILED, OVERLOADED, Duration.ofSeconds(RETRY_AFTER), null)));

        assertThatThrownBy(() -> engine(model).run(job(PAYLOAD_A)).block())
            .isInstanceOfSatisfying(JobRetryAtException.class, retry -> {

                assertThat(retry.retryAt()).isEqualTo(NOW.plusSeconds(RETRY_AFTER));
                assertThat(retry.reasonKey()).isEqualTo(UNAVAILABLE_KEY);
            });
    }

    @Test
    @DisplayName("should refuse a field the source did not declare and send nothing")
    void shouldSendNothingWhenTheSourceOffersAnUndeclaredField() {

        final FakeSource leaky = new FakeSource(EnrichmentDefinition.of(NAME, 2).withFields(FakeSource.TITLE)) {

            @Override
            public Map<String, String> fields(final String row) {

                return Map.of(TITLE, "T", "email", "someone@example.com");
            }
        };
        leaky.row(FIRST, ONE);
        final ScriptedAi model = answering(new Answer.Tag(FIRST, JAZZ));
        final EnrichmentEngine leaking
            = new EnrichmentEngine(List.of(leaky), model, queue, () -> Mono.just(Allowance.unlimited()), CLOCK);

        assertThatThrownBy(() -> leaking.run(job(PAYLOAD_A)).block()).isInstanceOf(NonRetryableJobException.class);
        assertThat(model.prompts()).isEmpty();
    }

    @Test
    @DisplayName("should complete without a call when the batch was queued for an older prompt version")
    void shouldSkipBatchOfAnOlderPromptVersion() {

        source.row(FIRST, ONE);
        final ScriptedAi model = answering(new Answer.Tag(FIRST, JAZZ));

        engine(model).run(job("1|a")).block();

        assertThat(model.prompts()).isEmpty();
        assertThat(source.stored()).isEmpty();
    }

    @Test
    @DisplayName("should refuse a malformed payload and an unknown source as not retryable")
    void shouldRefuseMalformedBatchAsNotRetryable() {

        final EnrichmentEngine engine = engine(answering());
        final Job foreign = new Job("2", JobRequest.of(EnrichmentEngine.JOB_KIND, "other", PAYLOAD_A), JobState.RUNNING,
            1, null, NOW, NOW);

        assertThatThrownBy(() -> engine.run(job("garbage")).block()).isInstanceOf(NonRetryableJobException.class);
        assertThatThrownBy(() -> engine.run(job(SPACED)).block()).isInstanceOf(NonRetryableJobException.class);
        assertThatThrownBy(() -> engine.run(job(TOO_MANY)).block()).isInstanceOf(NonRetryableJobException.class);
        assertThatThrownBy(() -> engine.run(foreign).block()).isInstanceOf(NonRetryableJobException.class);
    }

    @Test
    @DisplayName("should report the pending rows of a given-up batch as gave up")
    void shouldReportGaveUpWhenTheBatchIsGivenUp() {

        source.row(FIRST, ONE).row(SECOND, TWO);

        engine(answering()).giveUp(job(PAYLOAD_AB)).block();

        assertThat(source.rejections()).containsExactly(new Rejection(FIRST, Rejection.Reason.GAVE_UP, GAVE_UP),
            new Rejection(SECOND, Rejection.Reason.GAVE_UP, GAVE_UP));
        assertThat(source.stored()).isEmpty();
    }
}
