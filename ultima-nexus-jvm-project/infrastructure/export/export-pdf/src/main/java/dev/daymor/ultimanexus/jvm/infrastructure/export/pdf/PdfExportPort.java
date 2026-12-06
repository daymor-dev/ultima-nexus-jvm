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

package dev.daymor.ultimanexus.jvm.infrastructure.export.pdf;

import java.io.IOException;
import java.io.OutputStream;
import java.util.Iterator;
import java.util.List;

import org.openpdf.text.Document;
import org.openpdf.text.DocumentException;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.FontFactory;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfWriter;

import dev.daymor.ultimanexus.jvm.annotation.ExportFormat;
import dev.daymor.ultimanexus.jvm.application.port.output.export.ExportColumn;
import dev.daymor.ultimanexus.jvm.application.port.output.export.ExportPort;
import dev.daymor.ultimanexus.jvm.application.port.output.export.ExportRow;
import dev.daymor.ultimanexus.jvm.application.port.output.export.ExportValues;

/**
 * Writes an export as a paginated PDF table.
 *
 * <p>
 * The header row repeats at the top of every page, so a printed export
 * stays readable past the first page. Values are rendered as text through
 * {@link ExportValues}: a PDF is a presentation format with no cell types
 * to preserve, so every value — masked or not — reaches the page as the
 * string a reader sees.
 * </p>
 *
 * <p>
 * Unlike the delimited and spreadsheet backends, this one is <em>not</em>
 * incremental. Laying out a table across page breaks requires the row set
 * to be measurable, so the table is assembled before the document is
 * written and memory grows with the row count. It suits a report a person
 * reads; for an export of unbounded size prefer a format that streams.
 * </p>
 *
 * {@snippet :
 * ExportPort port = new PdfExportPort();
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
public class PdfExportPort implements ExportPort {

    /** The media type advertised for a PDF document. */
    private static final String CONTENT_TYPE = "application/pdf";

    /** The file-name extension of a PDF document. */
    private static final String FILE_EXTENSION = "pdf";

    /** The font size used for a body cell. */
    private static final float BODY_FONT_SIZE = 9f;

    /** The font size used for a header cell. */
    private static final float HEADER_FONT_SIZE = 10f;

    /** The padding applied inside every cell. */
    private static final float CELL_PADDING = 4f;

    /** The share of the page width the table occupies. */
    private static final float TABLE_WIDTH_PERCENTAGE = 100f;

    /** The typeface used throughout the document. */
    private static final String FONT_FAMILY = "Helvetica";

    /** Whether the page is laid out with its long edge horizontal. */
    private final boolean landscape;

    /**
     * Creates a port rendering portrait pages.
     *
     * {@snippet :
     *
     * ExportPort port = new PdfExportPort();
     * }
     */
    public PdfExportPort() {

        this(false);
    }

    /**
     * Creates a port rendering pages in the given orientation.
     *
     * {@snippet :
     *
     * ExportPort wide = new PdfExportPort(true);
     * }
     *
     * @param useLandscape Whether to lay the page out with its long edge
     *                     horizontal, which fits more columns per page.
     */
    public PdfExportPort(final boolean useLandscape) {

        this.landscape = useLandscape;
    }

    @Override
    public ExportFormat format() {

        return ExportFormat.PDF;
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
    // Document predates AutoCloseable and does not implement it, so the close
    // has to stay in a finally block rather than a try-with-resources.
    @SuppressWarnings("PMD.UseTryWithResources")
    public void write(final List<ExportColumn> columns, final Iterator<ExportRow> rows, final OutputStream output)
        throws IOException {

        final Document document = new Document(pageSize());

        try {

            // The stream belongs to the caller: the document is closed, the stream is not.
            PdfWriter.getInstance(document, output);
            document.open();
            document.add(table(columns, rows));

            // A table carrying only a repeating header row lays out no content, and
            // a document with no page cannot be closed. An empty paragraph is
            // discarded before it reaches the page, so the placeholder carries a
            // space: that is the smallest content that actually starts a page and
            // lets an empty result set yield a readable one-page document.
            if (document.getPageNumber() == 0) {

                document.add(new Paragraph(" "));
            }
        } catch (final DocumentException exception) {

            throw new IOException("Failed to render the PDF export", exception);
        } finally {

            document.close();
        }
        output.flush();
    }

    private Rectangle pageSize() {

        if (landscape) {

            return PageSize.A4.rotate();
        }
        return PageSize.A4;
    }

    private static PdfPTable table(final List<ExportColumn> columns, final Iterator<ExportRow> rows) {

        final PdfPTable table = new PdfPTable(columns.size());
        table.setWidthPercentage(TABLE_WIDTH_PERCENTAGE);
        table.setHeaderRows(1);

        final Font headerFont = FontFactory.getFont(FONT_FAMILY, HEADER_FONT_SIZE, Font.BOLD);
        final Font bodyFont = FontFactory.getFont(FONT_FAMILY, BODY_FONT_SIZE);

        for (final ExportColumn column: columns) {

            table.addCell(cell(column.header(), headerFont));
        }

        while (rows.hasNext()) {

            addRow(table, columns, rows.next(), bodyFont);
        }
        return table;
    }

    private static
        void addRow(final PdfPTable table, final List<ExportColumn> columns, final ExportRow row, final Font font) {

        for (final ExportColumn column: columns) {

            table.addCell(cell(ExportValues.render(column, row.value(column.property())), font));
        }
    }

    private static PdfPCell cell(final String text, final Font font) {

        final PdfPCell cell = new PdfPCell(new Paragraph(text, font));
        cell.setPadding(CELL_PADDING);
        cell.setVerticalAlignment(Element.ALIGN_TOP);
        return cell;
    }
}
