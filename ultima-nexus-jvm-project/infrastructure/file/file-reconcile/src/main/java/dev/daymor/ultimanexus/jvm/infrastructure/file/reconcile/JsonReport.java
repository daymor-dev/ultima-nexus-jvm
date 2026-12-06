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
import java.util.List;

/**
 * Writes a reconciliation report as one JSON document, while the findings arrive.
 *
 * <p>
 * The document is {@code {"dryRun", "gracePeriod", "buckets", "orphans": [...], "danglingRows": [...],
 * "summary": {...}}}. The arrays are written element by element, so a store of millions of files never builds the
 * report in memory; the document is complete only once {@link #finish} has run.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class JsonReport implements ReportWriter {

    /** The member naming a stored key. */
    private static final String KEY = ",\"key\":";

    /** The close of the orphan array and the open of the dangling one. */
    private static final String DANGLING_ARRAY = "],\"danglingRows\":[";

    /** The output. */
    private final PrintWriter out;

    /** Whether the dangling array was opened. */
    private boolean danglingOpen;

    /** Whether the array being written has an element already. */
    private boolean any;

    JsonReport(final PrintWriter out) {

        this.out = out;
    }

    @Override
    public void begin(final ReconcileOptions options, final List<String> buckets) {

        out.print("{\"dryRun\":"
            + !options.delete()
            + ",\"gracePeriod\":"
            + Printable.json(options.gracePeriod().toString())
            + ",\"buckets\":[");
        out.print(String.join(",", buckets.stream().map(Printable::json).toList()));
        out.print("],\"orphans\":[");
        any = false;
    }

    @Override
    public void orphan(final Orphan orphan) {

        element("{\"bucket\":"
            + Printable.json(orphan.bucket())
            + KEY
            + Printable.json(orphan.key())
            + ",\"size\":"
            + orphan.size()
            + ",\"lastModified\":"
            + Printable.json(orphan.lastModified().toString())
            + ",\"outcome\":"
            + Printable.json(orphan.outcome().name())
            + ",\"detail\":"
            + Printable.json(orphan.detail())
            + '}');
    }

    @Override
    public void refused(final String bucket) {

        // Carried by the summary's refusedBuckets: the orphan array is the only thing written until it closes.
    }

    @Override
    public void dangling(final DanglingRow row) {

        if (!danglingOpen) {

            out.print(DANGLING_ARRAY);
            danglingOpen = true;
            any = false;
        }
        element("{\"attachment\":"
            + Printable.json(row.attachment())
            + ",\"table\":"
            + Printable.json(row.table())
            + ",\"id\":"
            + Printable.json(row.id())
            + ",\"ownerId\":"
            + Printable.json(row.ownerId())
            + ",\"bucket\":"
            + Printable.json(row.bucket())
            + KEY
            + Printable.json(row.key())
            + '}');
    }

    @Override
    public void finish(final ReconcileSummary summary) {

        if (!danglingOpen) {

            out.print(DANGLING_ARRAY);
        }
        final OrphanTotals orphans = summary.orphans();

        out.println("],\"summary\":{\"referenced\":"
            + summary.referenced()
            + ",\"young\":"
            + summary.young()
            + ",\"orphans\":"
            + orphans.found()
            + ",\"orphanBytes\":"
            + orphans.bytes()
            + ",\"deleted\":"
            + orphans.deleted()
            + ",\"changed\":"
            + orphans.changed()
            + ",\"failed\":"
            + orphans.failed()
            + ",\"danglingRows\":"
            + summary.danglingRows()
            + ",\"refusedBuckets\":["
            + String.join(",", summary.refusedBuckets().stream().map(Printable::json).toList())
            + "],\"clean\":"
            + summary.clean()
            + "}}");
        out.flush();
    }

    private void element(final String json) {

        if (any) {

            out.print(',');
        }
        out.print('\n');
        out.print(json);
        any = true;
    }
}
