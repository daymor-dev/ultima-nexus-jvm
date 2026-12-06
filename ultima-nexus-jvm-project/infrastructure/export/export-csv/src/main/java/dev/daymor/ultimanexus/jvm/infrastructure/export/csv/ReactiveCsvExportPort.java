/*
 * Copyright (C) 2025 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.export.csv;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.annotation.ExportFormat;
import dev.daymor.ultimanexus.jvm.application.port.output.export.ConcatPublisher;
import dev.daymor.ultimanexus.jvm.application.port.output.export.ExportColumn;
import dev.daymor.ultimanexus.jvm.application.port.output.export.ExportRow;
import dev.daymor.ultimanexus.jvm.application.port.output.export.ReactiveExportPort;

/**
 * Renders an export as RFC 4180 text, emitted as a stream of byte chunks.
 *
 * <p>
 * The reactive peer of {@link CsvExportPort}: it shares the same
 * {@link CsvLines} renderer, so both produce identical bytes for identical
 * rows. The header is concatenated ahead of the rows, and each row renders to
 * one chunk, so a subscriber's demand propagates straight to the row
 * publisher and neither the result set nor the document is ever held whole.
 * </p>
 *
 * <p>
 * The port speaks only {@link Flow}: it subscribes to the caller's row
 * publisher and hands bytes to the caller's subscriber, with no reactive
 * library on either side of the seam.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveExportPort port = new ReactiveCsvExportPort();
 *
 * Flow.Publisher<byte[]> document = port.write(columns, rows);
 * }
 *
 * @author Malcolm Rozé
 * @see    CsvExportPort
 * @since  0.9.0
 */
public class ReactiveCsvExportPort implements ReactiveExportPort {

    /** The media type of comma-separated text. */
    private static final String CONTENT_TYPE = "text/csv;charset=UTF-8";

    /** The file-name extension of a comma-separated document. */
    private static final String FILE_EXTENSION = "csv";

    /** Renders the header and data lines, shared with the blocking port. */
    private final CsvLines lines;

    /** Whether a byte-order mark precedes the header row. */
    private final boolean writeByteOrderMark;

    /**
     * Creates a port emitting comma-separated text preceded by a
     * byte-order mark.
     *
     * {@snippet :
     *
     * ReactiveExportPort port = new ReactiveCsvExportPort();
     * }
     */
    public ReactiveCsvExportPort() {

        this(',', true);
    }

    /**
     * Creates a port emitting text separated by the given delimiter.
     *
     * {@snippet :
     *
     * ReactiveExportPort port = new ReactiveCsvExportPort(';', false);
     * }
     *
     * @param fieldDelimiter the character separating two fields.
     * @param prefixWithBom  whether to emit a leading byte-order mark.
     */
    public ReactiveCsvExportPort(final char fieldDelimiter, final boolean prefixWithBom) {

        this.lines = new CsvLines(fieldDelimiter);
        this.writeByteOrderMark = prefixWithBom;
    }

    @Override
    public ExportFormat format() {

        return ExportFormat.CSV;
    }

    @Override
    public String contentType() {

        return CONTENT_TYPE;
    }

    @Override
    public String fileExtension() {

        return FILE_EXTENSION;
    }

    @Override
    public Flow.Publisher<byte[]> write(final List<ExportColumn> columns, final Flow.Publisher<ExportRow> rows) {

        final List<ExportColumn> resolved = List.copyOf(columns);
        final Flow.Publisher<byte[]> body = subscriber -> rows.subscribe(new RenderingSubscriber(resolved, subscriber));

        return new ConcatPublisher<>(List.of(header(resolved)), body);
    }

    private byte[] header(final List<ExportColumn> columns) {

        final String rendered = lines.header(columns);

        if (writeByteOrderMark) {

            return (CsvLines.BYTE_ORDER_MARK + rendered).getBytes(StandardCharsets.UTF_8);
        }
        return rendered.getBytes(StandardCharsets.UTF_8);
    }

    /**
     * Subscribes to the rows and re-emits each as a rendered chunk.
     *
     * <p>
     * Demand passes straight through: the byte subscriber's request becomes
     * the row subscription's request, so one row in yields exactly one chunk
     * out and a slow consumer slows the read side rather than filling a
     * buffer. The header is not this subscriber's concern — it is
     * concatenated ahead of these chunks, which keeps every emission here a
     * faithful one-row-one-chunk mapping.
     * </p>
     */
    private final class RenderingSubscriber implements Flow.Subscriber<ExportRow> {

        /** The resolved columns every line is rendered against. */
        private final List<ExportColumn> columns;

        /** The caller's subscriber receiving the document's chunks. */
        private final Flow.Subscriber<? super byte[]> downstream;

        RenderingSubscriber(final List<ExportColumn> exportColumns, final Flow.Subscriber<? super byte[]> subscriber) {

            this.columns = exportColumns;
            this.downstream = subscriber;
        }

        @Override
        public void onSubscribe(final Flow.Subscription subscription) {

            downstream.onSubscribe(subscription);
        }

        @Override
        public void onNext(final ExportRow row) {

            downstream.onNext(lines.row(columns, row).getBytes(StandardCharsets.UTF_8));
        }

        @Override
        public void onError(final Throwable throwable) {

            downstream.onError(throwable);
        }

        @Override
        public void onComplete() {

            downstream.onComplete();
        }
    }
}
