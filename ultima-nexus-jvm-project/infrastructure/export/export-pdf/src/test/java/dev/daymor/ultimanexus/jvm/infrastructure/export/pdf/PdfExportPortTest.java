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

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;

import dev.daymor.ultimanexus.jvm.annotation.ExportFormat;
import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;
import dev.daymor.ultimanexus.jvm.application.port.output.export.ExportColumn;
import dev.daymor.ultimanexus.jvm.application.port.output.export.ExportRow;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link PdfExportPort}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PdfExportPortTest {

    /** The property name of the unrestricted column. */
    private static final String NAME = "name";

    /** The property name of the restricted column. */
    private static final String EMAIL = "email";

    /** The header label of the unrestricted column. */
    private static final String NAME_HEADER = "Name";

    /** The header label of the restricted column. */
    private static final String EMAIL_HEADER = "Email";

    /** A secret that must never appear verbatim in a masked document. */
    private static final String SECRET = "contact@acme.example";

    /** The unrestricted value written into the showcase rows. */
    private static final String COMPANY = "Acme";

    /** The bytes every PDF document starts with. */
    private static final String PDF_MAGIC = "%PDF-";

    /** The marker closing a well-formed PDF document. */
    private static final String PDF_TRAILER = "%%EOF";

    /** A row count large enough to span several pages. */
    private static final int MULTI_PAGE_ROW_COUNT = 400;

    @Test
    void shouldAdvertisePdfFormatAndMediaType() {

        final PdfExportPort port = new PdfExportPort();

        assertThat(port.format()).isEqualTo(ExportFormat.PDF);
        assertThat(port.fileExtension()).isEqualTo("pdf");
        assertThat(port.contentType()).isEqualTo("application/pdf");
    }

    @Test
    void shouldWriteWellFormedDocumentWhenExporting() throws IOException {

        final String document
            = writeAsText(List.of(ExportColumn.visible(NAME, NAME_HEADER)), List.of(rowOf(Map.of(NAME, COMPANY))));

        assertThat(document).as("carries the PDF signature").startsWith(PDF_MAGIC);
        assertThat(document).as("is terminated").contains(PDF_TRAILER);
    }

    @Test
    void shouldWriteReadableDocumentWhenNoRowsSupplied() throws IOException {

        final ByteArrayOutputStream output = new ByteArrayOutputStream();

        new PdfExportPort().write(List.of(ExportColumn.visible(NAME, NAME_HEADER)), List.<ExportRow>of().iterator(),
            output);

        assertThat(new String(output.toByteArray(), StandardCharsets.ISO_8859_1)).startsWith(PDF_MAGIC);
        assertThat(pageCount(output.toByteArray())).as("an empty export is still a readable page").isEqualTo(1);
    }

    @Test
    void shouldNeverEmitRawValueOfMaskedColumnWhenExporting() throws IOException {

        final String document = writeAsText(List.of(ExportColumn.masked(EMAIL, EMAIL_HEADER, MaskStrategy.DOMAIN_ONLY)),
            List.of(rowOf(Map.of(EMAIL, SECRET))));

        assertThat(document).as("the raw secret never reaches the document bytes").doesNotContain(SECRET);
    }

    @Test
    void shouldRenderRowMissingItsValueWhenExporting() throws IOException {

        final String document = writeAsText(List.of(ExportColumn.visible(NAME, NAME_HEADER)), List.of(rowOf(Map.of())));

        assertThat(document).startsWith(PDF_MAGIC);
        assertThat(document).contains(PDF_TRAILER);
    }

    @Test
    void shouldPaginateWhenRowsExceedOnePage() throws IOException {

        final ByteArrayOutputStream output = new ByteArrayOutputStream();

        new PdfExportPort().write(List.of(ExportColumn.visible(NAME, NAME_HEADER)),
            IntStream.range(0, MULTI_PAGE_ROW_COUNT)
                .<ExportRow>mapToObj(index -> rowOf(Map.of(NAME, COMPANY + index)))
                .iterator(),
            output);

        assertThat(pageCount(output.toByteArray())).as("spans more than one page").isGreaterThan(1);
    }

    @Test
    void shouldRenderLandscapeWhenRequested() throws IOException {

        final ByteArrayOutputStream output = new ByteArrayOutputStream();

        new PdfExportPort(true).write(List.of(ExportColumn.visible(NAME, NAME_HEADER)),
            List.of(rowOf(Map.of(NAME, COMPANY))).iterator(), output);

        assertThat(new String(output.toByteArray(), StandardCharsets.ISO_8859_1)).startsWith(PDF_MAGIC);
    }

    private static String writeAsText(final List<ExportColumn> columns, final List<ExportRow> rows) throws IOException {

        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        new PdfExportPort().write(columns, rows.iterator(), output);
        return new String(output.toByteArray(), StandardCharsets.ISO_8859_1);
    }

    private static int pageCount(final byte[] document) throws IOException {

        try (PdfReader reader = new PdfReader(document)) {

            return reader.getNumberOfPages();
        }
    }

    private static ExportRow rowOf(final Map<String, Object> values) {

        return values::get;
    }
}
