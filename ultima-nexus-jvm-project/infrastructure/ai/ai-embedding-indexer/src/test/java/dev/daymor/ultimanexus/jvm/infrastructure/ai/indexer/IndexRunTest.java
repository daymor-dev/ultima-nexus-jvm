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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiProviderUnavailableException;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiUnavailable;
import dev.daymor.ultimanexus.jvm.application.contract.ai.QuotaExhausted;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingSource;
import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRetryAtException;
import dev.daymor.ultimanexus.jvm.application.contract.job.ReasonedJobException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Keeping vectors current: changed rows, a new text version, a new model, the quota mid-run and restart safety.
 */
@DisplayName("EmbeddingIndexer runs")
class IndexRunTest {

    /** The rows per batch. */
    private static final int BATCH = 2;

    /** The instant the quota opens again. */
    private static final Instant RESUME = Instant.parse("2026-11-14T00:00:00Z");

    /** A row. */
    private static final String FIRST = "a";

    /** Another row. */
    private static final String SECOND = "b";

    /** A third row. */
    private static final String THIRD = "c";

    /** A fourth row. */
    private static final String FOURTH = "d";

    /** The first version of a row. */
    private static final String V1 = "v1";

    /** The text of the first row. */
    private static final String RAIN = "rain on the window";

    /** The start of every fixture text. */
    private static final String TEXT_OF = "text of ";

    /** Another text. */
    private static final String SUN = "sun";

    /** The overload status of the provider. */
    private static final int OVERLOADED = 503;

    /** The status of a rate-limited call. */
    private static final int TOO_MANY_REQUESTS = 429;

    /** The wait the provider asks for. */
    private static final int WAIT_SECONDS = 30;

    /** Three rows. */
    private static final int THREE = 3;

    /** Four rows. */
    private static final int FOUR = 4;

    /** The fixture. */
    private final Fixture fixture = new Fixture(Fixture.definition(BATCH));

    private void indexed(final String... ids) {

        for (final String id: ids) {

            fixture.source().put(id, V1, TEXT_OF + id);
        }
        fixture.sweep();
        fixture.drain();
    }

    @Test
    @DisplayName("should embed a changed row again with its new text, and only that row")
    void shouldEmbedChangedRowAgainWhenItsVersionChanged() {

        indexed(FIRST, SECOND);
        fixture.source().put(FIRST, "v2", RAIN);

        assertThat(fixture.status().pending()).isOne();

        final IndexSweep sweep = fixture.sweep();
        fixture.drain();

        assertThat(sweep.items()).isOne();
        assertThat(fixture.vectors().requests().getLast()).containsExactly(RAIN);
        assertThat(fixture.vectors().documents().get(FIRST).metadata()).containsEntry(EmbeddingSource.VERSION_KEY,
            "1:v2");
        assertThat(fixture.status().current()).isEqualTo(2);
    }

    @Test
    @DisplayName("should embed every row again when the text version changes, and skip batches of the old one")
    void shouldEmbedEveryRowAgainWhenTheTextVersionChanges() {

        indexed(FIRST, SECOND, THIRD);
        final FakeSource bumped = new FakeSource(EmbeddingDefinition.of(Fixture.NAME, 2).withBatchSize(BATCH));
        bumped.put(FIRST, V1, "x");
        bumped.put(SECOND, V1, "y");
        bumped.put(THIRD, V1, "z");
        final Fixture next = new Fixture(bumped, fixture.vectors());
        final Job obsolete = fixture.queue().accepted().getFirst();

        next.indexer().run(obsolete).block();

        assertThat(next.status().pending()).isEqualTo(THREE);
        assertThat(fixture.vectors().requests()).hasSize(2);

        next.sweep();
        next.drain();

        assertThat(next.status().current()).isEqualTo(THREE);
        assertThat(fixture.vectors().documents().get(FIRST).metadata()).containsEntry(EmbeddingSource.VERSION_KEY,
            "2:v1");
    }

    @Test
    @DisplayName("should embed every row again under a new model, whose store holds no vector yet")
    void shouldEmbedEveryRowAgainWhenTheModelChanges() {

        indexed(FIRST, SECOND);
        final FakeVectors newModel = new FakeVectors();
        final Fixture switched = new Fixture(fixture.source(), newModel);

        assertThat(switched.status()).isEqualTo(new IndexStatus(Fixture.NAME, 2, 0, 2, 0));

        switched.sweep();
        switched.drain();

        assertThat(newModel.documents()).containsOnlyKeys(FIRST, SECOND);
        assertThat(switched.status().current()).isEqualTo(2);
    }

    @Test
    @DisplayName("should retry at the instant the quota opens when it is spent mid-run, and resume where it stopped")
    void shouldResumeWhenTheQuotaIsSpentMidRun() {

        for (final String id: List.of(FIRST, SECOND, THIRD, FOURTH)) {

            fixture.source().put(id, V1, TEXT_OF + id);
        }
        fixture.sweep();
        fixture.runNext();
        fixture.vectors().refuseNext(new QuotaExhausted("rpd", RESUME));
        final Job refused = fixture.queue().take();

        assertThatThrownBy(() -> fixture.indexer().run(refused).block())
            .isInstanceOfSatisfying(JobRetryAtException.class, retry -> {

                assertThat(retry.retryAt()).isEqualTo(RESUME);
                assertThat(retry.reasonKey()).isEqualTo("ultima-nexus.run.failure.ai-quota-exhausted");
            });
        assertThat(fixture.status()).isEqualTo(new IndexStatus(Fixture.NAME, FOUR, 2, 2, 0));

        fixture.indexer().run(refused).block();

        assertThat(fixture.status().current()).isEqualTo(FOUR);
    }

    @Test
    @DisplayName("should embed nothing when the same batch runs again after a restart")
    void shouldEmbedNothingWhenTheSameBatchRunsTwice() {

        fixture.source().put(FIRST, V1, RAIN);
        fixture.sweep();
        final Job job = fixture.runNext();

        fixture.indexer().run(job).block();

        assertThat(fixture.vectors().requests()).hasSize(1);
    }

    @Test
    @DisplayName("should not embed a row deleted after its batch was queued")
    void shouldNotEmbedRowDeletedAfterItWasQueued() {

        fixture.source().put(FIRST, V1, RAIN);
        fixture.source().put(SECOND, V1, SUN);
        fixture.sweep();
        fixture.source().remove(FIRST);

        fixture.drain();

        assertThat(fixture.vectors().requests()).containsExactly(List.of(SUN));
    }

    @Test
    @DisplayName("should leave the rows pending and finish the job when no model is available")
    void shouldLeaveRowsPendingWhenNoModelIsAvailable() {

        fixture.source().put(FIRST, V1, RAIN);
        fixture.sweep();
        fixture.vectors().refuseNext(new AiUnavailable("no model"));

        fixture.drain();

        assertThat(fixture.status().pending()).isOne();
        assertThat(fixture.count(BatchEmbedder.UNAVAILABLE)).isOne();
    }

    @Test
    @DisplayName("should retry when the provider asks to wait, after the time it named")
    void shouldRetryAfterTheProviderHintWhenRateLimited() {

        fixture.source().put(FIRST, V1, RAIN);
        fixture.sweep();
        fixture.vectors()
            .refuseNext(new AiClientException("slow down", TOO_MANY_REQUESTS, Duration.ofSeconds(WAIT_SECONDS), null));
        final Job job = fixture.queue().take();

        assertThatThrownBy(() -> fixture.indexer().run(job).block()).isInstanceOf(JobRetryAtException.class)
            .extracting(failure -> ((JobRetryAtException) failure).retryAt())
            .isEqualTo(Fixture.NOW.plusSeconds(WAIT_SECONDS));
    }

    @Test
    @DisplayName("should fail the attempt with the reason and the cause when the provider is overloaded")
    void shouldNameTheReasonWhenTheProviderIsOverloaded() {

        fixture.source().put(FIRST, V1, RAIN);
        fixture.sweep();
        fixture.vectors()
            .refuseNext(AiClientException.of("embedding failed", OVERLOADED, null,
                new IllegalStateException("503 . This model is currently experiencing high demand.")));
        final Job job = fixture.queue().take();

        assertThatThrownBy(() -> fixture.indexer().run(job).block()).isInstanceOfSatisfying(ReasonedJobException.class,
            failure -> {

                assertThat(failure.reasonKey()).isEqualTo("ultima-nexus.run.failure.ai-provider-unavailable");
                assertThat(failure.getMessage()).contains("high demand");
                assertThat(failure.getCause()).isInstanceOf(AiProviderUnavailableException.class);
            });
    }

    @Test
    @DisplayName("should index rows on demand, skipping those already current when the batch runs")
    void shouldIndexRowsOnDemand() {

        indexed(FIRST);
        fixture.source().put(SECOND, V1, SUN);

        final IndexSweep queued = fixture.indexer().index(Fixture.NAME, List.of(FIRST, SECOND, SECOND)).block();
        fixture.drain();

        assertThat(queued.items()).isEqualTo(2);
        assertThat(fixture.vectors().requests().getLast()).containsExactly(SUN);
        assertThatThrownBy(() -> fixture.indexer().index(Fixture.NAME, List.of("a,b")).block())
            .isInstanceOf(IllegalArgumentException.class);
    }
}
