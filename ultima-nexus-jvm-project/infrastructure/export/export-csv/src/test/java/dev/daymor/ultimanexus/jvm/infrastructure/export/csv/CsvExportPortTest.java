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

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.ExportFormat;
import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;
import dev.daymor.ultimanexus.jvm.application.port.output.export.ExportColumn;
import dev.daymor.ultimanexus.jvm.application.port.output.export.ExportRow;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link CsvExportPort}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CsvExportPortTest {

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

    /** The record separator RFC 4180 prescribes. */
    private static final String CRLF = "\r\n";

    /** The unrestricted value written into the showcase rows. */
    private static final String COMPANY = "Acme";

    /** The header row produced for the two-column showcase. */
    private static final String TWO_COLUMN_HEADER = "Name,Email";

    private static ExportRow rowOf(final Map<String, Object> values) {

        return values::get;
    }

    private static String write(final CsvExportPort port, final List<ExportColumn> columns, final List<ExportRow> rows)
        throws IOException {

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            port.write(columns, rows.iterator(), out);
            return out.toString(StandardCharsets.UTF_8);
        }
    }

    @Test
    void shouldReportCsvFormatWhenAsked() {

        // Arrange
        final CsvExportPort port = new CsvExportPort();

        // Act + Assert
        assertThat(port.format()).isEqualTo(ExportFormat.CSV);
        assertThat(port.fileExtension()).isEqualTo("csv");
        assertThat(port.contentType()).contains("text/csv");
    }

    @Test
    void shouldWriteHeaderAndRowsWhenColumnsAreVisible() throws IOException {

        // Arrange
        final CsvExportPort port = new CsvExportPort(',', false);
        final List<ExportColumn> columns
            = List.of(ExportColumn.visible(NAME, NAME_HEADER), ExportColumn.visible(EMAIL, EMAIL_HEADER));
        final List<ExportRow> rows = List.of(rowOf(Map.of(NAME, COMPANY, EMAIL, SECRET)));

        // Act
        final String document = write(port, columns, rows);

        // Assert
        assertThat(document).isEqualTo(TWO_COLUMN_HEADER + CRLF + COMPANY + "," + SECRET + CRLF);
    }

    @Test
    void shouldMaskRestrictedValueWhenColumnCarriesMask() throws IOException {

        // Arrange
        final CsvExportPort port = new CsvExportPort(',', false);
        final List<ExportColumn> columns = List.of(ExportColumn.visible(NAME, NAME_HEADER),
            ExportColumn.masked(EMAIL, EMAIL_HEADER, MaskStrategy.FULL));
        final List<ExportRow> rows = List.of(rowOf(Map.of(NAME, COMPANY, EMAIL, SECRET)));

        // Act
        final String document = write(port, columns, rows);

        // Assert
        assertThat(document).doesNotContain(SECRET);
        assertThat(document).contains(TWO_COLUMN_HEADER);
    }

    @Test
    void shouldOmitHiddenColumnFromHeaderWhenColumnWasDropped() throws IOException {

        // Arrange
        final CsvExportPort port = new CsvExportPort(',', false);
        final List<ExportColumn> columns = List.of(ExportColumn.visible(NAME, NAME_HEADER));
        final List<ExportRow> rows = List.of(rowOf(Map.of(NAME, COMPANY, EMAIL, SECRET)));

        // Act
        final String document = write(port, columns, rows);

        // Assert
        assertThat(document).doesNotContain(EMAIL_HEADER);
        assertThat(document).doesNotContain(SECRET);
    }

    @Test
    void shouldQuoteFieldWhenValueContainsDelimiter() throws IOException {

        // Arrange
        final CsvExportPort port = new CsvExportPort(',', false);
        final List<ExportColumn> columns = List.of(ExportColumn.visible(NAME, NAME_HEADER));
        final List<ExportRow> rows = List.of(rowOf(Map.of(NAME, "Acme, Inc.")));

        // Act
        final String document = write(port, columns, rows);

        // Assert
        assertThat(document).isEqualTo(NAME_HEADER + CRLF + "\"Acme, Inc.\"" + CRLF);
    }

    @Test
    void shouldDoubleEmbeddedQuoteWhenValueContainsQuote() throws IOException {

        // Arrange
        final CsvExportPort port = new CsvExportPort(',', false);
        final List<ExportColumn> columns = List.of(ExportColumn.visible(NAME, NAME_HEADER));
        final List<ExportRow> rows = List.of(rowOf(Map.of(NAME, "The \"Big\" One")));

        // Act
        final String document = write(port, columns, rows);

        // Assert
        assertThat(document).isEqualTo(NAME_HEADER + CRLF + "\"The \"\"Big\"\" One\"" + CRLF);
    }

    @Test
    void shouldQuoteFieldWhenValueSpansSeveralLines() throws IOException {

        // Arrange
        final CsvExportPort port = new CsvExportPort(',', false);
        final List<ExportColumn> columns = List.of(ExportColumn.visible(NAME, NAME_HEADER));
        final List<ExportRow> rows = List.of(rowOf(Map.of(NAME, "line one\nline two")));

        // Act
        final String document = write(port, columns, rows);

        // Assert
        assertThat(document).isEqualTo(NAME_HEADER + CRLF + "\"line one\nline two\"" + CRLF);
    }

    @Test
    void shouldWriteEmptyCellWhenRowHoldsNoValue() throws IOException {

        // Arrange
        final CsvExportPort port = new CsvExportPort(',', false);
        final List<ExportColumn> columns
            = List.of(ExportColumn.visible(NAME, NAME_HEADER), ExportColumn.visible(EMAIL, EMAIL_HEADER));
        final List<ExportRow> rows = List.of(rowOf(Map.of(NAME, COMPANY)));

        // Act
        final String document = write(port, columns, rows);

        // Assert
        assertThat(document).isEqualTo(TWO_COLUMN_HEADER + CRLF + COMPANY + "," + CRLF);
    }

    @Test
    void shouldWriteHeaderOnlyWhenNoRowsAreSupplied() throws IOException {

        // Arrange
        final CsvExportPort port = new CsvExportPort(',', false);
        final List<ExportColumn> columns = List.of(ExportColumn.visible(NAME, NAME_HEADER));

        // Act
        final String document = write(port, columns, List.of());

        // Assert
        assertThat(document).isEqualTo(NAME_HEADER + CRLF);
    }

    @Test
    void shouldSeparateFieldsWithConfiguredDelimiterWhenNotComma() throws IOException {

        // Arrange
        final CsvExportPort port = new CsvExportPort(';', false);
        final List<ExportColumn> columns
            = List.of(ExportColumn.visible(NAME, NAME_HEADER), ExportColumn.visible(EMAIL, EMAIL_HEADER));
        final List<ExportRow> rows = List.of(rowOf(Map.of(NAME, COMPANY, EMAIL, SECRET)));

        // Act
        final String document = write(port, columns, rows);

        // Assert
        assertThat(document).isEqualTo(NAME_HEADER + ";" + EMAIL_HEADER + CRLF + COMPANY + ";" + SECRET + CRLF);
    }

    @Test
    void shouldPrefixDocumentWithByteOrderMarkWhenRequested() throws IOException {

        // Arrange
        final CsvExportPort port = new CsvExportPort();
        final List<ExportColumn> columns = List.of(ExportColumn.visible(NAME, NAME_HEADER));

        // Act
        final String document = write(port, columns, List.of());

        // Assert
        assertThat(document).startsWith("﻿");
    }

    @Test
    void shouldLeaveStreamOpenWhenDocumentIsWritten() throws IOException {

        // Arrange
        final CsvExportPort port = new CsvExportPort(',', false);
        final List<ExportColumn> columns = List.of(ExportColumn.visible(NAME, NAME_HEADER));

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {

            // Act
            port.write(columns, List.<ExportRow>of().iterator(), out);
            out.write('!');

            // Assert
            assertThat(out.toString(StandardCharsets.UTF_8)).endsWith("!");
        }
    }
}
