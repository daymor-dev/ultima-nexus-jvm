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

import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.List;

import dev.daymor.ultimanexus.jvm.annotation.ExportFormat;
import dev.daymor.ultimanexus.jvm.application.port.output.export.ExportColumn;
import dev.daymor.ultimanexus.jvm.application.port.output.export.ExportPort;
import dev.daymor.ultimanexus.jvm.application.port.output.export.ExportRow;

/**
 * Writes an export as RFC 4180 delimiter-separated text.
 *
 * <p>
 * Each row is written and flushed as it is pulled from the iterator, so
 * the document is produced incrementally and memory stays bounded by a
 * single row regardless of how many rows the export covers.
 * </p>
 *
 * <p>
 * Field values are quoted only when they have to be — when they contain
 * the delimiter, a quote, a carriage return or a line feed — and an
 * embedded quote is doubled, as RFC 4180 requires. Records are separated
 * by CRLF for the same reason. A leading byte-order mark is written by
 * default because spreadsheet applications otherwise misread UTF-8
 * accented text as the platform's legacy encoding.
 * </p>
 *
 * {@snippet :
 * ExportPort port = new CsvExportPort();
 *
 * try (OutputStream out = response.getOutputStream()) {
 *
 *     port.write(columns, rows.iterator(), out);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ExportPort
 * @since  0.9.0
 */
public class CsvExportPort implements ExportPort {

    /** The media type advertised for a CSV document. */
    private static final String CONTENT_TYPE = "text/csv;charset=UTF-8";

    /** The file-name extension of a CSV document. */
    private static final String FILE_EXTENSION = "csv";

    /** Renders the header and data lines, shared with the reactive port. */
    private final CsvLines lines;

    /** Whether a byte-order mark precedes the header row. */
    private final boolean writeByteOrderMark;

    /**
     * Creates a port writing comma-separated text preceded by a
     * byte-order mark.
     *
     * {@snippet :
     *
     * ExportPort port = new CsvExportPort();
     * }
     */
    public CsvExportPort() {

        this(',', true);
    }

    /**
     * Creates a port writing text separated by the given delimiter.
     *
     * {@snippet :
     *
     * ExportPort semicolonSeparated = new CsvExportPort(';', true);
     * }
     *
     * @param fieldDelimiter The character separating two fields.
     * @param prefixWithBom  Whether to precede the header row with a
     *                       byte-order mark, which spreadsheet
     *                       applications need to read UTF-8 correctly.
     */
    public CsvExportPort(final char fieldDelimiter, final boolean prefixWithBom) {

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
    public void write(final List<ExportColumn> columns, final Iterator<ExportRow> rows, final OutputStream output)
        throws IOException {

        // The writer is deliberately not closed: the stream belongs to the
        // caller, which may keep writing to the same response.
        final Writer writer = new OutputStreamWriter(output, StandardCharsets.UTF_8);

        if (writeByteOrderMark) {

            writer.write(CsvLines.BYTE_ORDER_MARK);
        }

        writer.write(lines.header(columns));

        while (rows.hasNext()) {

            writer.write(lines.row(columns, rows.next()));
        }

        writer.flush();
    }
}
