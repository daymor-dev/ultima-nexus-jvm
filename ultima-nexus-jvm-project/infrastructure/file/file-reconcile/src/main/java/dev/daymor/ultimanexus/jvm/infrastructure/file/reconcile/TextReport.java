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
import java.util.Locale;

/**
 * Writes a reconciliation report for a person.
 *
 * <p>
 * One line per finding, written as it is found: {@code orphan} lines first, then {@code dangling} lines, then the
 * summary. Every key is printed with its control characters escaped, so a hostile file name cannot forge a line.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class TextReport implements ReportWriter {

    /** The output. */
    private final PrintWriter out;

    TextReport(final PrintWriter out) {

        this.out = out;
    }

    @Override
    public void begin(final ReconcileOptions options, final List<String> buckets) {

        out.println("Buckets: " + String.join(", ", buckets.stream().map(Printable::line).toList()));

        if (options.delete()) {

            out.println("Mode: DELETE orphans older than " + options.gracePeriod());
        } else {

            out.println("Mode: dry run, nothing is deleted (grace period " + options.gracePeriod() + ")");
        }
    }

    @Override
    public void orphan(final Orphan orphan) {

        out.println("orphan "
            + orphan.outcome().name().toLowerCase(Locale.ROOT)
            + ' '
            + Printable.line(orphan.bucket())
            + '/'
            + Printable.line(orphan.key())
            + "  "
            + orphan.size()
            + " bytes  "
            + orphan.lastModified()
            + detail(orphan));
    }

    @Override
    public void refused(final String bucket) {

        out.println("refused "
            + Printable.line(bucket)
            + ": its tables record no storage key at all (wrong database?); nothing was deleted from it. "
            + "Pass --allow-empty-tables to delete anyway.");
    }

    @Override
    public void dangling(final DanglingRow row) {

        out.println("dangling "
            + row.table()
            + ' '
            + Printable.line(row.id())
            + " ("
            + row.attachment()
            + owner(row)
            + ") names the missing file "
            + Printable.line(row.bucket())
            + '/'
            + Printable.line(row.key()));
    }

    @Override
    public void finish(final ReconcileSummary summary) {

        final OrphanTotals orphans = summary.orphans();

        out.println("Summary: "
            + summary.referenced()
            + " referenced files, "
            + orphans.found()
            + " orphans ("
            + orphans.bytes()
            + " bytes), "
            + orphans.deleted()
            + " deleted, "
            + orphans.changed()
            + " changed since the scan, "
            + orphans.failed()
            + " failed, "
            + summary.young()
            + " unreferenced files too young to touch, "
            + summary.danglingRows()
            + " rows without a file, "
            + summary.refusedBuckets().size()
            + " buckets refused.");
        out.flush();
    }

    private static String detail(final Orphan orphan) {

        if (orphan.detail() == null) {

            return "";
        }
        return "  (" + Printable.line(orphan.detail()) + ')';
    }

    private static String owner(final DanglingRow row) {

        if (row.ownerId() == null) {

            return "";
        }
        return ", owner " + Printable.line(row.ownerId());
    }
}
