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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.export;

import java.io.Serializable;
import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import dev.daymor.ultimanexus.jvm.annotation.ExportFormat;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.port.output.export.ExportColumn;
import dev.daymor.ultimanexus.jvm.application.port.output.export.ExportPort;
import dev.daymor.ultimanexus.jvm.application.port.output.export.PagedExportRows;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring MVC controller seam for an entity's on-demand export endpoints.
 *
 * <p>
 * The generated controller carries one {@code @GetMapping} per requested
 * format — {@code GET /export.csv}, {@code GET /export.xlsx}, and so on —
 * and delegates each to {@link #export(ExportFormat, FindAllQuery)}. Every
 * mapping binds the same {@link FindAllQuery} the list endpoint binds, so
 * the download reproduces exactly the filter, sort and paging the caller is
 * looking at; only the output is a file instead of a page.
 * </p>
 *
 * <p>
 * The rows are streamed. {@link PagedExportRows} walks the read side one
 * page at a time and the selected {@link ExportPort} writes each row as it
 * arrives, so the response never materialises whole in memory and an export
 * of any size stays within a bounded footprint.
 * </p>
 *
 * <p>
 * Columns are resolved once, before a byte is written, against the caller's
 * field-level read permissions: a field the caller may not read is masked
 * or dropped in the file exactly as it is in the API response. The seam
 * therefore takes the already-resolved columns rather than re-deriving them.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/invoices")
 * public class InvoiceExportController implements MvcControllerExport<UUID, Invoice> {
 *
 *     @GetMapping("/export.csv")
 *     public ResponseEntity<StreamingResponseBody> exportCsv(FindAllQuery<Invoice> query) {
 *
 *         return export(ExportFormat.CSV, query);
 *     }
 * }
 * }
 *
 * @param  <I> The entity identifier type.
 * @param  <M> The {@link Identifiable} model being exported.
 * @author     Malcolm Rozé
 * @see        ExportPort
 * @see        PagedExportRows
 * @since      0.9.0
 */
public interface MvcControllerExport<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>> {

    /** The file-name stem an export download is offered under. */
    String DEFAULT_DOWNLOAD_NAME = "export";

    /**
     * Returns the export port that renders the given format.
     *
     * <p>
     * The generated controller wires exactly the ports for the formats its
     * {@code @Export} declared, so a lookup never misses; a missing port is
     * a generation defect, not a runtime input error.
     * </p>
     *
     * @param  format The requested document format.
     * @return        The port rendering that format, never {@code null}.
     */
    ExportPort exportPort(ExportFormat format);

    /**
     * Returns the columns to write, already narrowed to what the caller may
     * read.
     *
     * @return The resolved columns, in document order.
     */
    List<ExportColumn> exportColumns();

    /**
     * Returns the row source reproducing the query the list endpoint runs.
     *
     * @param  query The bound list query whose filter, sort and paging the
     *               export reproduces.
     * @return       The lazy row source over every matching row.
     */
    PagedExportRows<I, M> exportRows(FindAllQuery<M> query);

    /**
     * Streams the rows matching the query as a document in the given format.
     *
     * @param  format The document format to render.
     * @param  query  The bound list query whose filter, sort and paging the
     *                export reproduces.
     * @return        The streaming response carrying the rendered document.
     */
    default ResponseEntity<StreamingResponseBody> export(final ExportFormat format, final FindAllQuery<M> query) {

        final ExportPort port = exportPort(format);
        final List<ExportColumn> columns = exportColumns();
        final PagedExportRows<I, M> rows = exportRows(query);

        final StreamingResponseBody body = output -> port.write(columns, rows.iterator(), output);

        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(port.contentType()))
            .header(HttpHeaders.CONTENT_DISPOSITION, contentDisposition(port))
            .body(body);
    }

    private static String contentDisposition(final ExportPort port) {

        return "attachment; filename=\"" + DEFAULT_DOWNLOAD_NAME + '.' + port.fileExtension() + '"';
    }
}
