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
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingSource;
import dev.daymor.ultimanexus.jvm.application.contract.job.Job;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The sweep: new rows, deleted rows, the quota allowance, paging and the live-only status.
 */
@DisplayName("EmbeddingIndexer sweep")
class IndexSweepTest {

    /** The rows of the fixture. */
    private static final int ROWS = 25;

    /** The rows per batch. */
    private static final int BATCH = 10;

    /** The batches the rows fill. */
    private static final int BATCHES = 3;

    /** The instant the quota opens again. */
    private static final Instant RESUME = Instant.parse("2026-11-14T00:00:00Z");

    /** The first version of a row. */
    private static final String V1 = "v1";

    /** The identifier format of a fixture row. */
    private static final String ROW_ID = "n%02d";

    /** The first fixture row. */
    private static final String FIRST = "n00";

    /** A text. */
    private static final String NOTE = "note";

    /** A name no source has. */
    private static final String OTHER = "other";

    /** The fixture. */
    private final Fixture fixture = new Fixture(Fixture.definition(BATCH));

    private void fill() {

        for (int index = 0; index < ROWS; index++) {

            fixture.source().put(ROW_ID.formatted(index), V1, "note " + index);
        }
    }

    @Test
    @DisplayName("should queue the new rows in batches of identifiers only, and never call the model")
    void shouldQueueNewRowsInBatchesWhenNothingIsEmbedded() {

        fill();

        final IndexSweep sweep = fixture.sweep();

        assertThat(sweep.reason()).isEqualTo(IndexSweep.Reason.QUEUED);
        assertThat(sweep.batches()).isEqualTo(BATCHES);
        assertThat(sweep.items()).isEqualTo(ROWS);
        assertThat(fixture.queue().accepted()).extracting(Job::kind).containsOnly(EmbeddingIndexer.JOB_KIND);
        assertThat(fixture.queue().accepted()).extracting(Job::key).containsOnly(Fixture.NAME);
        assertThat(fixture.queue().accepted().getFirst().payload()).startsWith("1|n00,n01,").doesNotContain(NOTE);
        assertThat(fixture.vectors().requests()).isEmpty();
    }

    @Test
    @DisplayName("should embed every new row once its batches ran, one request per batch")
    void shouldEmbedEveryNewRowWhenTheBatchesRan() {

        fill();
        fixture.sweep();

        fixture.drain();

        assertThat(fixture.vectors().requests()).hasSize(BATCHES);
        assertThat(fixture.vectors().documents()).hasSize(ROWS);
        assertThat(fixture.vectors().documents().get(FIRST).metadata())
            .containsEntry(EmbeddingSource.COLLECTION_KEY, Fixture.NAME)
            .containsEntry(EmbeddingSource.VERSION_KEY, "1:v1")
            .containsEntry(EmbeddingSource.INDEXED_AT_KEY, Fixture.NOW.toString())
            .containsEntry(FakeSource.OWNER, "ada");
        assertThat(fixture.status()).isEqualTo(new IndexStatus(Fixture.NAME, ROWS, ROWS, 0, 0));
        assertThat(fixture.count(BatchEmbedder.EMBEDDED)).isEqualTo(ROWS);
    }

    @Test
    @DisplayName("should answer PAUSED and read, queue and remove nothing while the source is switched off")
    void shouldAnswerPausedWhenTheSourceIsSwitchedOff() {

        fill();
        fixture.sweep();
        fixture.drain();
        fixture.source().remove(FIRST);
        fixture.source().put("n99", V1, "new");
        fixture.source().switchTo(false);

        final IndexSweep sweep = fixture.sweep();

        assertThat(sweep).isEqualTo(IndexSweep.paused(Fixture.NAME));
        assertThat(sweep.reason()).isEqualTo(IndexSweep.Reason.PAUSED);
        assertThat(fixture.queue().waiting()).isEmpty();
        assertThat(fixture.vectors().documents()).containsKey(FIRST);
        assertThat(fixture.count("PAUSED")).isEqualTo(1);
        assertThat(fixture.indexer().enabled(Fixture.NAME)).isFalse();
    }

    @Test
    @DisplayName("should sweep again as before once the source is switched back on")
    void shouldSweepAgainWhenTheSourceIsSwitchedBackOn() {

        fill();
        fixture.source().switchTo(false);
        fixture.sweep();
        fixture.source().switchTo(true);

        final IndexSweep sweep = fixture.sweep();

        assertThat(sweep.reason()).isEqualTo(IndexSweep.Reason.QUEUED);
        assertThat(sweep.items()).isEqualTo(ROWS);
        assertThat(fixture.indexer().enabled(Fixture.NAME)).isTrue();
        assertThat(fixture.indexer().enabled(OTHER)).isFalse();
    }

    @Test
    @DisplayName("should queue nothing for a requested index while the source is switched off")
    void shouldQueueNothingForRequestedIndexWhenPaused() {

        fixture.source().put(FIRST, V1, NOTE);
        fixture.source().switchTo(false);

        final IndexSweep sweep = fixture.indexer().index(Fixture.NAME, List.of(FIRST)).block();

        assertThat(sweep.reason()).isEqualTo(IndexSweep.Reason.PAUSED);
        assertThat(fixture.queue().waiting()).isEmpty();
    }

    @Test
    @DisplayName("should end a batch queued before the pause without embedding, leaving the rows pending")
    void shouldEndQueuedBatchWithoutEmbeddingWhenPaused() {

        fill();
        fixture.sweep();
        fixture.source().switchTo(false);

        fixture.drain();

        assertThat(fixture.vectors().requests()).isEmpty();
        assertThat(fixture.count(BatchEmbedder.PAUSED)).isEqualTo(ROWS);
        fixture.source().switchTo(true);
        assertThat(fixture.status().pending()).isEqualTo(ROWS);
    }

    @Test
    @DisplayName("should queue nothing new when swept again before the batches ran")
    void shouldQueueNothingNewWhenSweptAgain() {

        fill();
        fixture.sweep();

        fixture.sweep();

        assertThat(fixture.queue().accepted()).hasSize(BATCHES);
    }

    @Test
    @DisplayName("should report nothing pending when every row is current")
    void shouldReportNothingPendingWhenEveryRowIsCurrent() {

        fill();
        fixture.sweep();
        fixture.drain();

        final IndexSweep again = fixture.sweep();

        assertThat(again.reason()).isEqualTo(IndexSweep.Reason.NOTHING_PENDING);
        assertThat(fixture.vectors().requests()).hasSize(BATCHES);
    }

    @Test
    @DisplayName("should remove the vectors of deleted rows and count only live rows")
    void shouldRemoveVectorsOfDeletedRowsAndCountLiveRowsOnly() {

        fill();
        fixture.sweep();
        fixture.drain();
        fixture.source().remove("n03");
        fixture.source().remove("n04");

        assertThat(fixture.status()).isEqualTo(new IndexStatus(Fixture.NAME, ROWS - 2, ROWS - 2, 0, 0));

        final IndexSweep sweep = fixture.sweep();

        assertThat(sweep.removed()).isEqualTo(2);
        assertThat(fixture.vectors().documents()).doesNotContainKeys("n03", "n04").hasSize(ROWS - 2);
        assertThat(fixture.count(Sweeper.REMOVED)).isEqualTo(2);
    }

    @Test
    @DisplayName("should leave the vectors of another collection alone when removing")
    void shouldLeaveOtherCollectionsAloneWhenRemoving() {

        fixture.vectors().putForeign("t1", Map.of(EmbeddingSource.COLLECTION_KEY, "tracks"));

        fixture.sweep();

        assertThat(fixture.vectors().documents()).containsKey("t1");
    }

    @Test
    @DisplayName("should queue nothing and say when the quota opens, yet still remove deleted rows")
    void shouldStopAtTheQuotaButStillRemoveDeletedRows() {

        fill();
        fixture.sweep();
        fixture.drain();
        fixture.source().remove(FIRST);
        fixture.source().put("new", V1, "a new note");
        fixture.allow(IndexAllowance.none(RESUME));

        final IndexSweep sweep = fixture.sweep();

        assertThat(sweep).isEqualTo(new IndexSweep(Fixture.NAME, IndexSweep.Reason.QUOTA_EXHAUSTED, 0, 0, 1, RESUME));
        assertThat(fixture.queue().waiting()).isEmpty();
        assertThat(fixture.count(IndexSweep.Reason.QUOTA_EXHAUSTED.name())).isOne();
    }

    @Test
    @DisplayName("should queue no more batches than the quota allows")
    void shouldQueueNoMoreBatchesThanTheQuotaAllows() {

        fill();
        fixture.allow(new IndexAllowance(1, null));

        final IndexSweep sweep = fixture.sweep();

        assertThat(sweep.batches()).isOne();
        assertThat(sweep.items()).isEqualTo(BATCH);
    }

    @Test
    @DisplayName("should scan past the first page and stop at the last")
    void shouldScanEveryPageWhenTheCollectionIsLargerThanOne() {

        final Fixture paged = new Fixture(EmbeddingDefinition.of(Fixture.NAME, 1).withBatchSize(BATCH).withPageSize(4));

        for (int index = 0; index < ROWS; index++) {

            paged.source().put(ROW_ID.formatted(index), V1, NOTE);
        }

        assertThat(paged.status().rows()).isEqualTo(ROWS);
        assertThat(paged.sweep().items()).isEqualTo(ROWS);
    }

    @Test
    @DisplayName("should fail instead of looping when a source lists a row again on the next page")
    void shouldFailWhenSourceRepeatsPages() {

        final Fixture paged = new Fixture(EmbeddingDefinition.of(Fixture.NAME, 1).withPageSize(2));
        paged.source().put("a", V1, "x");
        paged.source().put("b", V1, "y");
        paged.source().put("c", V1, "z");
        paged.source().repeatPages();

        assertThatThrownBy(paged::status).isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("versions(after, limit)");
    }

    @Test
    @DisplayName("should refuse an unknown collection name")
    void shouldRefuseUnknownName() {

        assertThatThrownBy(() -> fixture.indexer().sweep(OTHER).block()).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> fixture.indexer().status(OTHER).block()).isInstanceOf(IllegalArgumentException.class);
    }
}
