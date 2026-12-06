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

import java.util.List;
import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.annotation.ExportFormat;

/**
 * The reactive peer of {@link ExportPort}, rendering a tabular document as
 * a stream of byte chunks.
 *
 * <p>
 * Where the blocking port writes into a caller-supplied
 * {@link java.io.OutputStream} and returns when the document is complete,
 * this port returns immediately with a publisher of the document's bytes.
 * The caller subscribes and writes each chunk onward as it arrives, so a
 * slow consumer applies backpressure all the way to the row source rather
 * than forcing the renderer to buffer a whole document.
 * </p>
 *
 * <p>
 * The rows arrive as a publisher for the same reason: a reactive read side
 * emits them as the database produces them, so neither the result set nor
 * the rendered document is ever held whole in memory. The port speaks only
 * {@link Flow}, so a reactive backend chooses its own library without that
 * choice reaching the application.
 * </p>
 *
 * {@snippet :
 * ReactiveExportPort port = ...;
 *
 * List<ExportColumn> columns = exportColumns.resolve(CompanyDto.class, List.of("name", "email"));
 *
 * Flow.Publisher<byte[]> document = port.write(columns, rows);
 * }
 *
 * @author Malcolm Rozé
 * @see    ExportPort
 * @since  0.9.0
 */
public interface ReactiveExportPort {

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
     * Renders the rows as a stream of the document's byte chunks.
     *
     * <p>
     * The returned publisher is cold: rendering starts on subscription, so
     * a document is produced once per subscriber and never before one
     * arrives. A chunk boundary carries no meaning — a consumer must
     * concatenate the chunks in order rather than treat each as a record.
     * </p>
     *
     * {@snippet :
     *
     * Flow.Publisher<byte[]> document = port.write(columns, rows);
     * }
     *
     * @param  columns The resolved, disclosure-narrowed columns to write,
     *                 in order.
     * @param  rows    The rows to render, emitted as the read side
     *                 produces them.
     * @return         A publisher of the document's byte chunks, in order.
     */
    Flow.Publisher<byte[]> write(List<ExportColumn> columns, Flow.Publisher<ExportRow> rows);
}
