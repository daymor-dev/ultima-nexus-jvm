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

/**
 * Unit tests for what {@link FileReconciler} must never remove, and for what it removes when asked.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FileReconcilerRemovalTest {

    /** The instant "now" is fixed at. */
    private static final Instant NOW = Instant.parse("2026-10-31T12:00:00Z");

    /** A file written long before the grace period. */
    private static final Instant OLD = NOW.minus(Duration.ofDays(10));

    /** A file written an hour ago. */
    private static final Instant RECENT = NOW.minus(Duration.ofHours(1));

    /** The bucket the tests use. */
    private static final String BUCKET = "track";

    /** The prefix of a path in {@link #BUCKET}. */
    private static final String IN_BUCKET = BUCKET + '/';

    /** A key no row records. */
    private static final String ORPHAN = "orphan";

    /** A key some other file has. */
    private static final String ELSEWHERE = "elsewhere";

    /** The first row's id. */
    private static final String ROW_1 = "1";

    /** The second row's id. */
    private static final String ROW_2 = "2";

    /** The attachment's name in reports. */
    private static final String TRACK_NAME = "Track";

    /** A file exactly as old as the grace period. */
    private static final String EDGE = "edge";

    /** A recently written file. */
    private static final String RECENT_KEY = "recent";

    /** The prefix of the referenced files. */
    private static final String KEPT_PREFIX = "kept-";

    /** A file a row refers to by the time it is removed. */
    private static final String LATE = "late";

    /** A file written again after the scan. */
    private static final String REWRITTEN = "rewritten";

    /** A file gone after the scan. */
    private static final String VANISHED = "vanished";

    /** A day. */
    private static final Duration GRACE_DAY = Duration.ofHours(24);

    /** Two days. */
    private static final Duration GRACE_TWO_DAYS = Duration.ofHours(48);

    /** Half an hour. */
    private static final Duration GRACE_HALF_HOUR = Duration.ofMinutes(30);

    /** How many referenced files the test keeps. */
    private static final int KEPT_FILES = 50;

    /** The table recording the files of {@link #BUCKET}. */
    private static final FileKeyTable TRACK_FILES = AttachmentDeclarations.table("track_file");

    /** The clock the reconciler measures age with. */
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    /** The store. */
    private final FakeInventory inventory = new FakeInventory();

    /** The tables. */
    private final FakeReferences references = new FakeReferences();

    /** What the reconciler reported. */
    private final RecordingListener recorded = new RecordingListener();

    @Test
    void removesAnOldOrphanOnlyWhenAsked() {

        inventory.put(BUCKET, ORPHAN, OLD);
        references.row(TRACK_FILES, ROW_1, ELSEWHERE);

        final ReconcileSummary summary = reconciler().run(ReconcileOptions.removing(GRACE_DAY), recorded);

        assertThat(inventory.removed()).containsExactly(IN_BUCKET + ORPHAN);
        assertThat(summary.orphans().deleted()).isEqualTo(1);
        assertThat(recorded.orphans()).extracting(Orphan::outcome).containsExactly(Orphan.Outcome.DELETED);
    }

    @Test
    void aYoungFileIsNeverRemoved() {

        inventory.put(BUCKET, "inflight", RECENT).put(BUCKET, "old", OLD);
        references.row(TRACK_FILES, ROW_1, ELSEWHERE);

        final ReconcileSummary summary = reconciler().run(ReconcileOptions.removing(GRACE_DAY), recorded);

        assertThat(inventory.removed()).containsExactly(IN_BUCKET + "old");
        assertThat(summary.young()).isEqualTo(1);
        assertThat(recorded.orphans()).extracting(Orphan::key).containsExactly("old");
    }

    @Test
    void aFileExactlyAsOldAsTheGracePeriodIsOldEnough() {

        inventory.put(BUCKET, EDGE, NOW.minus(GRACE_DAY));
        references.row(TRACK_FILES, ROW_1, ELSEWHERE);

        reconciler().run(ReconcileOptions.removing(GRACE_DAY), recorded);

        assertThat(inventory.removed()).containsExactly(IN_BUCKET + EDGE);
    }

    @Test
    void theGracePeriodIsConfigurable() {

        inventory.put(BUCKET, RECENT_KEY, RECENT);
        references.row(TRACK_FILES, ROW_1, ELSEWHERE);

        reconciler().run(ReconcileOptions.removing(GRACE_TWO_DAYS), recorded);
        assertThat(inventory.removed()).isEmpty();

        reconciler().run(ReconcileOptions.removing(GRACE_HALF_HOUR), recorded);
        assertThat(inventory.removed()).containsExactly(IN_BUCKET + RECENT_KEY);
    }

    @Test
    void aReferencedFileIsNeverRemovedHoweverOld() {

        for (int i = 0; i < KEPT_FILES; i++) {

            inventory.put(BUCKET, KEPT_PREFIX + i, OLD);
            references.row(TRACK_FILES, String.valueOf(i), KEPT_PREFIX + i);
        }
        inventory.put(BUCKET, ORPHAN, OLD);

        final ReconcileSummary summary = reconciler().run(ReconcileOptions.removing(Duration.ofHours(1)), recorded);

        assertThat(inventory.removed()).containsExactly(IN_BUCKET + ORPHAN);
        assertThat(summary.referenced()).isEqualTo(KEPT_FILES);
        assertThat(summary.orphans().deleted()).isEqualTo(1);
        assertThat(summary.clean()).isTrue();
    }

    @Test
    void aRowAppearingAfterTheScanSavesItsFile() {

        inventory.put(BUCKET, LATE, OLD).put(BUCKET, ORPHAN, OLD);
        references.row(TRACK_FILES, ROW_1, ELSEWHERE);
        references.afterFirstLookup(() -> references.row(TRACK_FILES, ROW_2, LATE));

        final ReconcileSummary summary = reconciler().run(ReconcileOptions.removing(Duration.ofHours(1)), recorded);

        assertThat(inventory.removed()).containsExactly(IN_BUCKET + ORPHAN);
        assertThat(summary.orphans().changed()).isEqualTo(1);
        assertThat(recorded.orphans()).filteredOn(orphan -> LATE.equals(orphan.key()))
            .extracting(Orphan::outcome)
            .containsExactly(Orphan.Outcome.CHANGED);
    }

    @Test
    void aFileWrittenAgainAfterTheScanIsLeftAlone() {

        inventory.put(BUCKET, REWRITTEN, OLD);
        references.row(TRACK_FILES, ROW_1, ELSEWHERE);
        inventory.beforeStat(() -> inventory.put(BUCKET, REWRITTEN, NOW));

        final ReconcileSummary summary = reconciler().run(ReconcileOptions.removing(Duration.ofHours(1)), recorded);

        assertThat(inventory.removed()).isEmpty();
        assertThat(summary.orphans().changed()).isEqualTo(1);
    }

    @Test
    void aFileGoneAfterTheScanIsNotCountedAsRemoved() {

        inventory.put(BUCKET, VANISHED, OLD);
        references.row(TRACK_FILES, ROW_1, ELSEWHERE);
        inventory.beforeStat(() -> inventory.removeQuietly(BUCKET, VANISHED));

        final ReconcileSummary summary = reconciler().run(ReconcileOptions.removing(Duration.ofHours(1)), recorded);

        assertThat(inventory.removed()).isEmpty();
        assertThat(summary.orphans().deleted()).isZero();
        assertThat(summary.orphans().found()).isZero();
    }

    @Test
    void aFailedRemovalIsReportedAndTheRunContinues() {

        inventory.put(BUCKET, "a", OLD).put(BUCKET, "b", OLD).failRemoving("a");
        references.row(TRACK_FILES, ROW_1, ELSEWHERE);

        final ReconcileSummary summary = reconciler().run(ReconcileOptions.removing(Duration.ofHours(1)), recorded);

        assertThat(inventory.removed()).containsExactly(IN_BUCKET + "b");
        assertThat(summary.orphans().failed()).isEqualTo(1);
        assertThat(summary.orphans().deleted()).isEqualTo(1);
        assertThat(summary.failedOrRefused()).isTrue();
        assertThat(recorded.orphans()).filteredOn(orphan -> orphan.outcome() == Orphan.Outcome.FAILED)
            .extracting(Orphan::key)
            .containsExactly("a");
    }

    @Test
    void tablesThatRecordNoKeyRefuseTheRemoval() {

        inventory.put(BUCKET, "a", OLD).put(BUCKET, "b", OLD);

        final ReconcileSummary refused = reconciler().run(ReconcileOptions.removing(Duration.ofHours(1)), recorded);

        assertThat(inventory.removed()).isEmpty();
        assertThat(recorded.refusedBuckets()).containsExactly(BUCKET);
        assertThat(refused.refusedBuckets()).containsExactly(BUCKET);
        assertThat(refused.failedOrRefused()).isTrue();
        assertThat(recorded.orphans()).extracting(Orphan::outcome).containsOnly(Orphan.Outcome.REPORTED);
    }

    @Test
    void anExplicitFlagAllowsRemovingFromEmptyTables() {

        inventory.put(BUCKET, "a", OLD).put(BUCKET, "b", OLD);

        reconciler().run(new ReconcileOptions(Duration.ofHours(1), true, true, Set.of()), recorded);

        assertThat(inventory.removed()).containsExactlyInAnyOrder(IN_BUCKET + "a", IN_BUCKET + "b");
    }

    @Test
    void anEmptyStoreOverEmptyTablesIsNotRefused() {

        final ReconcileSummary summary = reconciler().run(ReconcileOptions.removing(Duration.ofHours(1)), recorded);

        assertThat(summary.refusedBuckets()).isEmpty();
        assertThat(summary.clean()).isTrue();
    }

    private FileReconciler reconciler() {

        return new FileReconciler(inventory, references,
            List.of(AttachmentDeclarations.attachment(TRACK_NAME, BUCKET, TRACK_FILES)), clock);
    }
}
