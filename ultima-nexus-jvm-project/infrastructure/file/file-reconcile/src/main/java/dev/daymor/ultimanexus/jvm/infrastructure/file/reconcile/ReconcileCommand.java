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

import java.time.Duration;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.Callable;

import picocli.CommandLine.Command;
import picocli.CommandLine.ITypeConverter;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.ParameterException;
import picocli.CommandLine.Spec;
import picocli.CommandLine.TypeConversionException;

/**
 * {@code files reconcile}: lists the stored files no row refers to and the rows whose file is missing, and with
 * {@code --delete} removes the orphans.
 *
 * <p>
 * It lists by default and removes nothing. {@code --delete} removes only the orphans older than
 * {@code --grace-period} (default 24 hours, at least one minute), each checked again just before it goes; see
 * {@link FileReconciler} for what is never removed. The report goes to standard output as text or, with
 * {@code --format json}, as one JSON document; errors go to standard error.
 * </p>
 *
 * <p>
 * Exit status: {@code 0} when the store and the tables agree (or every orphan was removed), {@code 1} when orphans
 * or rows without a file remain, {@code 2} when the arguments are wrong, {@code 3} when the run failed, a removal
 * failed or a bucket was refused. The report is written as findings arrive, so a run that fails midway leaves a
 * partial report and says why on standard error.
 * </p>
 *
 * {@snippet :
 *
 * // app files reconcile list only
 * // app files reconcile --delete --grace-period PT48H remove what has been unreferenced for two days
 * // app files reconcile --format json --bucket track machine-readable report of one bucket
 * }
 *
 * @author Malcolm Rozé
 * @see    FileReconciler
 * @since  0.9.0
 */
@Command(
    name = "reconcile",
    mixinStandardHelpOptions = true,
    description = "Lists stored files no row refers to and rows whose file is missing; with --delete removes orphans.",
    exitCodeOnExecutionException = ReconcileCommand.FAILED,
    exitCodeListHeading = "%nExit codes:%n",
    exitCodeList = {
        "0:The store and the tables agree, or every orphan was removed.", "1:Orphans or rows without a file remain.",
        "2:The arguments are wrong.", "3:The run failed, a removal failed or a bucket was refused."
    })
public final class ReconcileCommand implements Callable<Integer> {

    /** The store and the tables agree. */
    static final int CLEAN = 0;

    /** Differences remain. */
    static final int FINDINGS = 1;

    /** The run failed. */
    static final int FAILED = 3;

    /** The reconciler. */
    private final FileReconciler reconciler;

    /** The command's own model, injected by picocli. */
    @Spec
    private CommandSpec spec;

    /** Whether the orphans are removed. */
    private boolean delete;

    /** How old an unreferenced file must be. */
    private Duration gracePeriod = ReconcileOptions.DEFAULT_GRACE_PERIOD;

    /** The report format. */
    private ReportFormat format = ReportFormat.TEXT;

    /** The buckets to look at. */
    private final Set<String> buckets = new LinkedHashSet<>();

    /** Whether an empty database may be trusted. */
    private boolean allowEmptyTables;

    /**
     * Creates the command.
     *
     * @param reconciler the reconciler over the application's store and tables.
     */
    public ReconcileCommand(final FileReconciler reconciler) {

        this.reconciler = reconciler;
    }

    @Option(
        names = "--delete",
        description = "Remove the orphans older than the grace period. Without it nothing is changed.")
    void removeOrphans(final boolean remove) {

        this.delete = remove;
    }

    @Option(
        names = "--grace-period",
        converter = DurationConverter.class,
        defaultValue = "PT24H",
        description = "How old an unreferenced file must be to count as an orphan, as an ISO-8601 duration (at "
            + "least PT1M). Protects uploads in flight. Default: ${DEFAULT-VALUE}.")
    void useGracePeriod(final Duration period) {

        this.gracePeriod = period;
    }

    @Option(
        names = "--format",
        converter = FormatConverter.class,
        defaultValue = "text",
        description = "Report format: text or json. Default: ${DEFAULT-VALUE}.")
    void useFormat(final ReportFormat reportFormat) {

        this.format = reportFormat;
    }

    @Option(
        names = "--bucket",
        description = "Look only at this bucket; repeat for several. Default: every bucket the attachments declare.")
    void addBucket(final String name) {

        buckets.add(name);
    }

    @Option(
        names = "--allow-empty-tables",
        description = "With --delete, also remove from a bucket whose tables record no key at all. Usually the "
            + "wrong database was read.")
    void trustEmptyTables(final boolean allow) {

        this.allowEmptyTables = allow;
    }

    @Override
    public Integer call() {

        try {

            final ReconcileOptions options = new ReconcileOptions(gracePeriod, delete, allowEmptyTables, buckets);
            final ReportWriter report = format.writer(spec.commandLine().getOut());

            report.begin(options, selected(options));
            final ReconcileSummary summary = reconciler.run(options, report);

            report.finish(summary);
            return status(summary);
        } catch (final IllegalArgumentException exception) {

            throw new ParameterException(spec.commandLine(), Printable.line(String.valueOf(exception.getMessage())),
                exception);
        }
    }

    private List<String> selected(final ReconcileOptions options) {

        if (options.buckets().isEmpty()) {

            return reconciler.buckets();
        }
        return reconciler.buckets().stream().filter(options.buckets()::contains).toList();
    }

    private static int status(final ReconcileSummary summary) {

        if (summary.failedOrRefused()) {

            return FAILED;
        }

        if (summary.clean()) {

            return CLEAN;
        }
        return FINDINGS;
    }

    // picocli's conversion failure takes a message only, so the cause is attached here.
    private static TypeConversionException rejected(final String message, final Exception cause) {

        final TypeConversionException failure = new TypeConversionException(message);

        failure.initCause(cause);
        return failure;
    }

    /** Reads an ISO-8601 duration. */
    static final class DurationConverter implements ITypeConverter<Duration> {

        @Override
        public Duration convert(final String value) {

            try {

                return Duration.parse(value);
            } catch (final DateTimeParseException exception) {

                throw rejected("'" + value + "' is not an ISO-8601 duration such as PT24H", exception);
            }
        }
    }

    /** Reads a report format, whatever the case. */
    static final class FormatConverter implements ITypeConverter<ReportFormat> {

        @Override
        public ReportFormat convert(final String value) {

            try {

                return ReportFormat.valueOf(value.toUpperCase(Locale.ROOT));
            } catch (final IllegalArgumentException exception) {

                throw rejected("'" + value + "' is not a report format; use text or json", exception);
            }
        }
    }
}
