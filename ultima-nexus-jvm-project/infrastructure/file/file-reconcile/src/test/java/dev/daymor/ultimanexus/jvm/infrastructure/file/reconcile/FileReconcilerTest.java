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

package dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileKeyTable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for what {@link FileReconciler} finds and reports.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FileReconcilerTest {

    /** The instant "now" is fixed at. */
    private static final Instant NOW = Instant.parse("2026-10-31T12:00:00Z");

    /** A file written long before the grace period. */
    private static final Instant OLD = NOW.minus(Duration.ofDays(10));

    /** A file written an hour ago. */
    private static final Instant RECENT = NOW.minus(Duration.ofHours(1));

    /** The bucket the tests use. */
    private static final String BUCKET = "track";

    /** The second bucket. */
    private static final String ALBUM = "album";

    /** A key no row records. */
    private static final String ORPHAN = "orphan";

    /** A key that is recorded. */
    private static final String KEPT = "kept";

    /** A key some other file has. */
    private static final String ELSEWHERE = "elsewhere";

    /** The attachment's name in reports. */
    private static final String TRACK_NAME = "Track";

    /** The table of the track attachment. */
    private static final String TRACK_TABLE = "track_file";

    /** The kind of event an orphan is. */
    private static final String ORPHAN_EVENT = ORPHAN;

    /** The kind of event a dangling row is. */
    private static final String DANGLING_EVENT = "dangling";

    /** A key the first table records. */
    private static final String BY_FIRST = "by-first";

    /** A key the second table records. */
    private static final String BY_SECOND = "by-second";

    /** A key no table records. */
    private static final String BY_NONE = "by-none";

    /** A key whose file exists. */
    private static final String PRESENT = "present";

    /** A key whose file is lost. */
    private static final String GONE = "gone";

    /** A bucket nobody declares. */
    private static final String NOPE = "nope";

    /** How many orphans the dry-run test stores. */
    private static final int FEW = 20;

    /** Just under the shortest grace period. */
    private static final Duration JUST_BELOW_FLOOR = Duration.ofSeconds(59);

    /** The default grace period. */
    private static final Duration DEFAULT_GRACE = Duration.ofHours(24);

    /** How many files the batch test stores. */
    private static final int MANY = 1234;

    /** The most keys the contract allows in a batch. */
    private static final int BATCH_LIMIT = 1000;

    /** The table recording the files of {@link #BUCKET}. */
    private static final FileKeyTable TRACK_FILES = AttachmentDeclarations.table(TRACK_TABLE);

    /** The table recording the files of {@link #ALBUM}. */
    private static final FileKeyTable ALBUM_FILES = AttachmentDeclarations.table("album_file");

    /** The clock the reconciler measures age with. */
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    /** The store. */
    private final FakeInventory inventory = new FakeInventory();

    /** The tables. */
    private final FakeReferences references = new FakeReferences();

    /** What the reconciler reported. */
    private final RecordingListener recorded = new RecordingListener();

    @Test
    void reportsAnOldUnreferencedFileAndLeavesItInPlace() {

        inventory.put(BUCKET, KEPT, OLD).put(BUCKET, ORPHAN, OLD);
        references.row(TRACK_FILES, "1", KEPT);

        final ReconcileSummary summary = reconciler().run(ReconcileOptions.report(), recorded);

        assertThat(recorded.orphans()).extracting(Orphan::key).containsExactly(ORPHAN);
        assertThat(recorded.orphans()).extracting(Orphan::outcome).containsExactly(Orphan.Outcome.REPORTED);
        assertThat(summary.referenced()).isEqualTo(1);
        assertThat(summary.orphans().found()).isEqualTo(1);
        assertThat(summary.orphans().bytes()).isEqualTo(FakeInventory.SIZE);
        assertThat(summary.orphans().deleted()).isZero();
        assertThat(summary.clean()).isFalse();
        assertThat(inventory.removed()).isEmpty();
    }

    @Test
    void aDryRunRemovesNothingWhateverTheStore() {

        for (int i = 0; i < FEW; i++) {

            inventory.put(BUCKET, ORPHAN + i, OLD);
        }
        references.row(TRACK_FILES, "1", ELSEWHERE);

        reconciler().run(ReconcileOptions.report(), recorded);
        reconciler().run(new ReconcileOptions(Duration.ofMinutes(1), false, true, Set.of()), recorded);

        assertThat(inventory.removed()).isEmpty();
    }

    @Test
    void aYoungFileIsCountedAndNeitherReportedNorRemoved() {

        inventory.put(BUCKET, "inflight", RECENT).put(BUCKET, ORPHAN, OLD);
        references.row(TRACK_FILES, "1", ELSEWHERE);

        final ReconcileSummary summary = reconciler().run(ReconcileOptions.report(), recorded);

        assertThat(summary.young()).isEqualTo(1);
        assertThat(recorded.orphans()).extracting(Orphan::key).containsExactly(ORPHAN);
    }

    @Test
    void aKeyRecordedByAnyTableOfTheBucketCountsAsReferenced() {

        final FileKeyTable extra = AttachmentDeclarations.table("track_extra");

        inventory.put(BUCKET, BY_FIRST, OLD).put(BUCKET, BY_SECOND, OLD).put(BUCKET, BY_NONE, OLD);
        references.row(TRACK_FILES, "1", BY_FIRST).row(extra, "2", BY_SECOND);

        final FileReconciler reconciler = new FileReconciler(inventory, references,
            List.of(AttachmentDeclarations.attachment(TRACK_NAME, BUCKET, TRACK_FILES),
                AttachmentDeclarations.attachment("TrackExtra", BUCKET, extra)),
            clock);

        reconciler.run(ReconcileOptions.report(), recorded);

        assertThat(recorded.orphans()).extracting(Orphan::key).containsExactly(BY_NONE);
    }

    @Test
    void reportsRowsWhoseFileIsMissingAndIgnoresRowsWithoutKey() {

        inventory.put(BUCKET, PRESENT, OLD);
        references.row(TRACK_FILES, "1", PRESENT).row(TRACK_FILES, "2", GONE).rowWithoutKey(TRACK_FILES, "3");

        final ReconcileSummary summary = reconciler().run(ReconcileOptions.report(), recorded);

        assertThat(recorded.danglingRows()).hasSize(1);
        final DanglingRow row = recorded.danglingRows().get(0);

        assertThat(row.id()).isEqualTo("2");
        assertThat(row.key()).isEqualTo(GONE);
        assertThat(row.bucket()).isEqualTo(BUCKET);
        assertThat(row.attachment()).isEqualTo(TRACK_NAME);
        assertThat(row.table()).isEqualTo(TRACK_TABLE);
        assertThat(row.ownerId()).isEqualTo(FakeReferences.OWNER_PREFIX + "2");
        assertThat(summary.danglingRows()).isEqualTo(1);
        assertThat(summary.clean()).isFalse();
        assertThat(inventory.removed()).isEmpty();
    }

    @Test
    void everyOrphanIsDeliveredBeforeTheFirstDanglingRow() {

        inventory.put(BUCKET, ORPHAN, OLD).put(ALBUM, "orphan-2", OLD);
        references.row(TRACK_FILES, "1", GONE);

        twoBuckets().run(ReconcileOptions.report(), recorded);

        assertThat(recorded.order()).containsExactly(ORPHAN_EVENT, ORPHAN_EVENT, DANGLING_EVENT);
    }

    @Test
    void readsTheStoreInBoundedBatches() {

        for (int i = 0; i < MANY; i++) {

            inventory.put(BUCKET, "k-" + i, OLD);
            references.row(TRACK_FILES, String.valueOf(i), "k-" + i);
        }

        final ReconcileSummary summary = reconciler().run(ReconcileOptions.report(), recorded);

        assertThat(summary.referenced()).isEqualTo(MANY);
        assertThat(references.largestBatch()).isLessThanOrEqualTo(FileReconciler.BATCH_SIZE);
        assertThat(FileReconciler.BATCH_SIZE).isLessThanOrEqualTo(BATCH_LIMIT);
    }

    @Test
    void closesEveryListing() {

        inventory.put(BUCKET, "a", OLD);

        reconciler().run(ReconcileOptions.report(), recorded);

        assertThat(inventory.allListingsClosed()).isTrue();
    }

    @Test
    void limitsTheRunToTheNamedBuckets() {

        inventory.put(BUCKET, "a", OLD).put(ALBUM, "b", OLD);
        references.row(TRACK_FILES, "1", ELSEWHERE).row(ALBUM_FILES, "2", ELSEWHERE);

        twoBuckets().run(new ReconcileOptions(Duration.ofHours(1), false, false, Set.of(ALBUM)), recorded);

        assertThat(recorded.orphans()).extracting(Orphan::bucket).containsExactly(ALBUM);
    }

    @Test
    void refusesToLookAtBucketsNoAttachmentDeclares() {

        final ReconcileOptions options = new ReconcileOptions(Duration.ofHours(1), false, false, Set.of(NOPE));

        assertThatThrownBy(() -> reconciler().run(options, recorded)).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(NOPE);
    }

    @Test
    void neverLooksAtBucketsNoAttachmentDeclares() {

        inventory.put("foreign", "precious", OLD);
        references.row(TRACK_FILES, "1", ELSEWHERE);

        reconciler().run(ReconcileOptions.removing(Duration.ofHours(1)), recorded);

        assertThat(inventory.removed()).isEmpty();
        assertThat(recorded.orphans()).isEmpty();
    }

    @Test
    void theGracePeriodHasFloorOfOneMinute() {

        assertThatThrownBy(() -> ReconcileOptions.removing(Duration.ZERO)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ReconcileOptions.removing(JUST_BELOW_FLOOR))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ReconcileOptions.removing(Duration.ofHours(-1)))
            .isInstanceOf(IllegalArgumentException.class);
        assertThat(ReconcileOptions.report().gracePeriod()).isEqualTo(DEFAULT_GRACE);
        assertThat(ReconcileOptions.report().delete()).isFalse();
    }

    private FileReconciler reconciler() {

        return new FileReconciler(inventory, references,
            List.of(AttachmentDeclarations.attachment(TRACK_NAME, BUCKET, TRACK_FILES)), clock);
    }

    private FileReconciler twoBuckets() {

        return new FileReconciler(inventory, references,
            List.of(AttachmentDeclarations.attachment(TRACK_NAME, BUCKET, TRACK_FILES),
                AttachmentDeclarations.attachment("Album", ALBUM, ALBUM_FILES)),
            clock);
    }
}
