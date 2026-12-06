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

import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the text and JSON renderings of a reconciliation.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReportFormatTest {

    /** The date of the sample orphan. */
    private static final Instant WHEN = Instant.parse("2026-10-01T00:00:00Z");

    /** The size of the sample orphan. */
    private static final long SIZE = 42L;

    /** The size of the second sample orphan. */
    private static final long SMALL = 1L;

    /** A key that tries to forge a line and break out of a JSON string. */
    private static final String HOSTILE = "evil\"\n{\"forged\":true}\033[2J";

    /** The bucket of the samples. */
    private static final String TRACK = "track";

    /** The bucket the summary refuses. */
    private static final String ALBUM = "album";

    /** The attachment of the sample row. */
    private static final String ATTACHMENT = "Track";

    /** The table of the sample row. */
    private static final String TABLE = "track_file";

    /** The identity of the sample row. */
    private static final String ROW_ID = "id-1";

    /** A detail with a newline in it. */
    private static final String DETAIL = "disk\nfull";

    /** The default grace period as text. */
    private static final String DAY = "PT24H";

    /** The JSON member of the dry-run flag. */
    private static final String DRY_RUN = "dryRun";

    /** The JSON member of the orphans. */
    private static final String ORPHANS = "orphans";

    /** The JSON member of the dangling rows. */
    private static final String DANGLING_ROWS = "danglingRows";

    /** The JSON member of the summary. */
    private static final String SUMMARY_MEMBER = "summary";

    /** The JSON member of the detail. */
    private static final String DETAIL_MEMBER = "detail";

    /** The JSON member of the clean flag. */
    private static final String CLEAN = "clean";

    /** Two days. */
    private static final Duration TWO_DAYS = Duration.ofHours(48);

    /** The number of lines the text report of the sample run has. */
    private static final int TEXT_LINES = 6;

    /** The line of the orphan in the sample text report. */
    private static final int ORPHAN_LINE = 2;

    /** The line of the refusal. */
    private static final int REFUSED_LINE = 3;

    /** The line of the dangling row. */
    private static final int DANGLING_LINE = 4;

    /** The line of the summary. */
    private static final int SUMMARY_LINE = 5;

    /** The empty-run options. */
    private static final ReconcileOptions OPTIONS = ReconcileOptions.report();

    /** The summary of a run with one orphan and one dangling row. */
    private static final ReconcileSummary SUMMARY
        = new ReconcileSummary(3, 1, new OrphanTotals(1, SIZE, 0, 0, 0), 1, List.of(ALBUM));

    /** Where the report goes. */
    private final StringWriter written = new StringWriter();

    @Test
    void jsonIsOneWellFormedDocumentWhateverTheKeysContain() throws Exception {

        final ReportWriter report = ReportFormat.JSON.writer(new PrintWriter(written));

        report.begin(OPTIONS, List.of(TRACK, ALBUM));
        report.orphan(new Orphan(TRACK, HOSTILE, SIZE, WHEN, Orphan.Outcome.REPORTED, null));
        report.orphan(new Orphan(TRACK, "b", SMALL, WHEN, Orphan.Outcome.FAILED, DETAIL));
        report.dangling(new DanglingRow(ATTACHMENT, TABLE, ROW_ID, null, TRACK, HOSTILE));
        report.finish(SUMMARY);
        final JsonNode document = new ObjectMapper().readTree(written.toString());

        assertThat(document.get(DRY_RUN).asBoolean()).isTrue();
        assertThat(document.get("gracePeriod").asText()).isEqualTo(DAY);
        assertThat(document.get("buckets")).hasSize(2);
        assertThat(document.get(ORPHANS)).hasSize(2);
        assertThat(document.get(ORPHANS).get(0).get("key").asText()).isEqualTo(HOSTILE);
        assertThat(document.get(ORPHANS).get(0).get(DETAIL_MEMBER).isNull()).isTrue();
        assertThat(document.get(ORPHANS).get(1).get(DETAIL_MEMBER).asText()).isEqualTo(DETAIL);
        assertThat(document.get(DANGLING_ROWS)).hasSize(1);
        assertThat(document.get(DANGLING_ROWS).get(0).get("ownerId").isNull()).isTrue();
        assertThat(document.get(SUMMARY_MEMBER).get(ORPHANS).asLong()).isEqualTo(1);
        assertThat(document.get(SUMMARY_MEMBER).get("refusedBuckets").get(0).asText()).isEqualTo(ALBUM);
        assertThat(document.get(SUMMARY_MEMBER).get(CLEAN).asBoolean()).isFalse();
        assertThat(document.has("forged")).isFalse();
    }

    @Test
    void jsonOfAnEmptyRunIsStillWellFormed() throws Exception {

        final ReportWriter report = ReportFormat.JSON.writer(new PrintWriter(written));

        report.begin(new ReconcileOptions(TWO_DAYS, true, false, Set.of()), List.of());
        report.finish(new ReconcileSummary(0, 0, new OrphanTotals(0, 0, 0, 0, 0), 0, List.of()));
        final JsonNode document = new ObjectMapper().readTree(written.toString());

        assertThat(document.get(DRY_RUN).asBoolean()).isFalse();
        assertThat(document.get(ORPHANS)).isEmpty();
        assertThat(document.get(DANGLING_ROWS)).isEmpty();
        assertThat(document.get(SUMMARY_MEMBER).get(CLEAN).asBoolean()).isTrue();
    }

    @Test
    void textWritesOneLinePerFindingAndNeverLetsKeysForgeLines() {

        final ReportWriter report = ReportFormat.TEXT.writer(new PrintWriter(written));

        report.begin(OPTIONS, List.of(TRACK));
        report.orphan(new Orphan(TRACK, HOSTILE, SIZE, WHEN, Orphan.Outcome.REPORTED, null));
        report.refused(ALBUM);
        report.dangling(new DanglingRow(ATTACHMENT, TABLE, ROW_ID, "owner-1", TRACK, "gone"));
        report.finish(SUMMARY);
        final List<String> lines = written.toString().lines().toList();

        assertThat(lines).hasSize(TEXT_LINES);
        assertThat(lines.get(0)).isEqualTo("Buckets: track");
        assertThat(lines.get(1)).contains("dry run").contains(DAY);
        assertThat(lines.get(ORPHAN_LINE)).startsWith("orphan reported track/evil").contains("42 bytes");
        assertThat(lines.get(ORPHAN_LINE)).doesNotContain("\033");
        assertThat(lines.get(REFUSED_LINE)).startsWith("refused album");
        assertThat(lines.get(DANGLING_LINE)).startsWith("dangling track_file id-1 (Track, owner owner-1)")
            .contains("track/gone");
        assertThat(lines.get(SUMMARY_LINE)).startsWith("Summary: 3 referenced files, 1 orphans (42 bytes)");
    }

    @Test
    void textSaysWhenItIsDeleting() {

        final ReportWriter report = ReportFormat.TEXT.writer(new PrintWriter(written));

        report.begin(ReconcileOptions.removing(TWO_DAYS), List.of(TRACK));

        assertThat(written.toString()).contains("DELETE orphans older than PT48H");
    }
}
