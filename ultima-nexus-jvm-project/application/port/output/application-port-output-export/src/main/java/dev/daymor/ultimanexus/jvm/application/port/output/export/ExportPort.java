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

package dev.daymor.ultimanexus.jvm.application.port.output.export;

import java.io.IOException;
import java.io.OutputStream;
import java.util.Iterator;
import java.util.List;

import dev.daymor.ultimanexus.jvm.annotation.ExportFormat;

/**
 * Output port writing a tabular document to a caller-supplied stream.
 *
 * <p>
 * Implementations render one concrete document format and are selected by
 * {@link #format()}. Rows arrive as an {@link Iterator} rather than a
 * materialised collection so that an implementation writes each row as it
 * is produced and never holds the whole result set in memory; the caller
 * decides where the rows come from and how far ahead they are fetched.
 * </p>
 *
 * <p>
 * The column list is resolved once by {@link ExportColumns} before this
 * port is invoked, and already reflects the caller's field-level read
 * permissions. An implementation writes exactly the columns it is given,
 * in the order it is given them, applying each column's mask to every
 * value — it never re-derives the column set and never reads a property
 * absent from the list.
 * </p>
 *
 * {@snippet :
 * ExportPort port = new CsvExportPort();
 *
 * List<ExportColumn> columns = exportColumns.resolve(CompanyDto.class, List.of("name", "email"));
 *
 * try (OutputStream out = response.getOutputStream()) {
 *
 *     port.write(columns, rows.iterator(), out);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ExportColumns
 * @see    ExportFormat
 * @since  0.9.0
 */
public interface ExportPort {

    /**
     * Returns the document format this port renders.
     *
     * {@snippet :
     *
     * if (port.format() == ExportFormat.CSV) {
     *
     *     System.out.println("comma-separated output");
     * }
     * }
     *
     * @return The rendered format, never {@code null}.
     */
    ExportFormat format();

    /**
     * Returns the media type to advertise for the rendered document.
     *
     * {@snippet :
     * response.setContentType(port.contentType());
     * }
     *
     * @return The media type, never {@code null}.
     */
    String contentType();

    /**
     * Returns the file-name extension for the rendered document, without a
     * leading dot.
     *
     * {@snippet :
     *
     * String fileName = "companies." + port.fileExtension();
     * }
     *
     * @return The extension, never {@code null}.
     */
    String fileExtension();

    /**
     * Writes the header row followed by every supplied row.
     *
     * <p>
     * The stream is written but never closed: ownership stays with the
     * caller, which may need to continue writing to the same response.
     * </p>
     *
     * {@snippet :
     * port.write(columns, rows.iterator(), outputStream);
     * }
     *
     * @param  columns     The resolved columns, in document order.
     * @param  rows        The rows to write, consumed lazily and exactly
     *                     once.
     * @param  output      The stream receiving the rendered document.
     * @throws IOException When the underlying stream fails.
     */
    void write(List<ExportColumn> columns, Iterator<ExportRow> rows, OutputStream output) throws IOException;
}
