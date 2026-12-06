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

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingReprocessRequest;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingReprocessResult;
import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.NonRetryableJobException;
import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Embedding rows again on request: rows with a current vector redone, bounded, within the quota, paused with the
 * collection, deduplicated and refused with a typed error.
 */
@DisplayName("EmbeddingIndexer reprocess")
class IndexReprocessTest {

    /** The rows per batch. */
    private static final int BATCH = 2;

    /** The batches per run. */
    private static final int BATCHES_PER_RUN = 2;

    /** The rows a page covers: two batches of two. */
    private static final int PAGE = 4;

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

    /** A fifth row. */
    private static final String FIFTH = "e";

    /** The first version of a row. */
    private static final String V1 = "v1";

    /** The start of every fixture text. */
    private static final String TEXT_OF = "text of ";

    /** An identifier with a space, which no row may have. */
    private static final String SPACED = "bad id";

    /** An identifier no row has. */
    private static final String GHOST = "ghost";

    /** The payload of a forced batch of the first row. */
    private static final String FORCED_A = "1f|a";

    /** The payload of a batch of the first row a sweep queues. */
    private static final String SWEPT_A = "1|a";

    /** The fixture. */
    private final Fixture fixture = new Fixture(
        EmbeddingDefinition.of(Fixture.NAME, 1).withBatchSize(BATCH).withMaxBatchesPerRun(BATCHES_PER_RUN));

    private void indexed(final String... ids) {

        for (final String id: ids) {

            fixture.source().put(id, V1, TEXT_OF + id);
        }
        fixture.sweep();
        fixture.drain();
    }

    @Test
    @DisplayName("should embed a row with a current vector again, which a sweep would not")
    void shouldEmbedRowWithCurrentVectorAgain() {

        indexed(FIRST, SECOND);

        assertThat(fixture.sweep().items()).isZero();

        final int before = fixture.vectors().requests().size();
        final EmbeddingReprocessResult result = fixture.reprocess(EmbeddingReprocessRequest.ofIds(List.of(FIRST)));

        assertThat(result)
            .isEqualTo(new EmbeddingReprocessResult(EmbeddingReprocessResult.Reason.QUEUED, 1, 1, 0, 0, null, null));
        assertThat(fixture.queue().waiting()).extracting(Job::payload).containsExactly(FORCED_A);

        fixture.drain();

        assertThat(fixture.vectors().requests()).hasSize(before + 1);
        assertThat(fixture.vectors().requests().getLast()).containsExactly(TEXT_OF + FIRST);
        assertThat(fixture.count("reprocess-QUEUED")).isOne();
    }

    @Test
    @DisplayName("should queue a repeated request once, apart from a batch of the same row a sweep queued")
    void shouldDeduplicateRepeatedRequestAndKeepItApartFromTheSweepsBatch() {

        fixture.source().put(FIRST, V1, TEXT_OF + FIRST);
        fixture.sweep();

        fixture.reprocess(EmbeddingReprocessRequest.ofIds(List.of(FIRST)));
        fixture.reprocess(EmbeddingReprocessRequest.ofIds(List.of(FIRST)));

        assertThat(fixture.queue().accepted()).extracting(Job::payload).containsExactly(SWEPT_A, FORCED_A);
    }

    @Test
    @DisplayName("should queue one bounded page of all rows and give the cursor of the next page")
    void shouldQueueBoundedPageOfAllRowsWithTheCursor() {

        indexed(FIRST, SECOND, THIRD, FOURTH, FIFTH);

        final EmbeddingReprocessResult first = fixture.reprocess(EmbeddingReprocessRequest.all(null));
        final EmbeddingReprocessResult second = fixture.reprocess(EmbeddingReprocessRequest.all(FOURTH));

        assertThat(first).isEqualTo(
            new EmbeddingReprocessResult(EmbeddingReprocessResult.Reason.QUEUED, 2, PAGE, 0, 0, FOURTH, null));
        assertThat(second)
            .isEqualTo(new EmbeddingReprocessResult(EmbeddingReprocessResult.Reason.QUEUED, 1, 1, 0, 0, null, null));
        assertThat(fixture.queue().accepted()).extracting(Job::payload).endsWith("1f|a,b", "1f|c,d", "1f|e");
    }

    @Test
    @DisplayName("should queue nothing and say when the quota opens when the allowance is spent")
    void shouldQueueNothingWhenTheQuotaIsSpent() {

        indexed(FIRST, SECOND);
        fixture.allow(IndexAllowance.none(RESUME));

        final EmbeddingReprocessResult result = fixture.reprocess(EmbeddingReprocessRequest.all(null));

        assertThat(result).isEqualTo(
            new EmbeddingReprocessResult(EmbeddingReprocessResult.Reason.QUOTA_EXHAUSTED, 0, 0, 0, 2, null, RESUME));
        assertThat(fixture.queue().waiting()).isEmpty();
    }

    @Test
    @DisplayName("should defer the rows the quota has no room for and stop the cursor before them")
    void shouldDeferTheRowsBeyondTheAllowance() {

        indexed(FIRST, SECOND, THIRD, FOURTH);
        fixture.allow(new IndexAllowance(1, RESUME));

        final EmbeddingReprocessResult result = fixture.reprocess(EmbeddingReprocessRequest.all(null));

        assertThat(result.reason()).isEqualTo(EmbeddingReprocessResult.Reason.QUEUED);
        assertThat(result.queued()).isEqualTo(BATCH);
        assertThat(result.deferred()).isEqualTo(BATCH);
        assertThat(result.nextAfter()).isEqualTo(SECOND);
        assertThat(result.resumeAt()).isEqualTo(RESUME);
        assertThat(fixture.queue().waiting()).hasSize(1);
    }

    @Test
    @DisplayName("should answer paused and queue nothing while the collection is switched off")
    void shouldAnswerPausedWhenTheCollectionIsSwitchedOff() {

        indexed(FIRST);
        fixture.source().switchTo(false);

        assertThat(fixture.reprocess(EmbeddingReprocessRequest.ofIds(List.of(FIRST))))
            .isEqualTo(EmbeddingReprocessResult.paused());
        assertThat(fixture.reprocess(EmbeddingReprocessRequest.all(null)).reason())
            .isEqualTo(EmbeddingReprocessResult.Reason.PAUSED);
        assertThat(fixture.queue().waiting()).isEmpty();
    }

    @Test
    @DisplayName("should count named rows that do not exist as skipped")
    void shouldCountUnknownRowsAsSkipped() {

        indexed(FIRST);

        assertThat(fixture.reprocess(EmbeddingReprocessRequest.ofIds(List.of(FIRST, GHOST))).skipped()).isOne();
        assertThat(fixture.reprocess(EmbeddingReprocessRequest.ofIds(List.of(GHOST))))
            .isEqualTo(EmbeddingReprocessResult.nothingToDo(1));
    }

    @Test
    @DisplayName("should refuse an invalid or too many identifiers, an invalid cursor and an unknown collection")
    void shouldRefuseWhatCannotBeCarriedOut() {

        assertThatThrownBy(() -> fixture.reprocess(EmbeddingReprocessRequest.ofIds(List.of(SPACED))))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(
            () -> fixture.reprocess(EmbeddingReprocessRequest.ofIds(List.of(FIRST, SECOND, THIRD, FOURTH, FIFTH))))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> fixture.reprocess(EmbeddingReprocessRequest.all(SPACED)))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> fixture.indexer().reprocess("nope", EmbeddingReprocessRequest.all(null)).block())
            .isInstanceOf(IllegalArgumentException.class);
        assertThat(fixture.queue().accepted()).isEmpty();
    }

    @Test
    @DisplayName("should refuse a tenant-scoped collection with no tenant, queueing nothing")
    void shouldRefuseWhenNoTenantIsCarried() {

        final Fixture scoped = new Fixture(EmbeddingDefinition.of(Fixture.NAME, 1).withTenantScope());

        assertThatThrownBy(() -> scoped.reprocess(EmbeddingReprocessRequest.all(null)))
            .isInstanceOf(TenantRequiredException.class);
        assertThat(scoped.queue().accepted()).isEmpty();
    }

    @Test
    @DisplayName("should treat a payload with an unknown mark as malformed")
    void shouldRefusePayloadWithUnknownMark() {

        assertThatThrownBy(() -> IndexBatch.decode("1x|a", BATCH)).isInstanceOf(NonRetryableJobException.class);
        assertThat(IndexBatch.decode(FORCED_A, BATCH)).isEqualTo(new IndexBatch(1, List.of(FIRST), true));
        assertThat(IndexBatch.decode(SWEPT_A, BATCH)).isEqualTo(new IndexBatch(1, List.of(FIRST), false));
    }
}
