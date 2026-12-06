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

package dev.daymor.ultimanexus.jvm.infrastructure.export.excel;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.ExportFormat;
import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;
import dev.daymor.ultimanexus.jvm.application.port.output.export.ExportColumn;
import dev.daymor.ultimanexus.jvm.application.port.output.export.ExportRow;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ExcelExportPort}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ExcelExportPortTest {

    /** The property name of the unrestricted column. */
    private static final String NAME = "name";

    /** The property name of the restricted column. */
    private static final String EMAIL = "email";

    /** The property name of the numeric column. */
    private static final String HEADCOUNT = "headcount";

    /** The header label of the unrestricted column. */
    private static final String NAME_HEADER = "Name";

    /** The header label of the restricted column. */
    private static final String EMAIL_HEADER = "Email";

    /** The header label of the numeric column. */
    private static final String HEADCOUNT_HEADER = "Headcount";

    /** A secret that must never appear verbatim in a masked document. */
    private static final String SECRET = "contact@acme.example";

    /** The unrestricted value written into the showcase rows. */
    private static final String COMPANY = "Acme";

    /** The second unrestricted value written into the showcase rows. */
    private static final String OTHER_COMPANY = "Globex";

    /** The property name of the temporal column. */
    private static final String FOUNDED = "founded";

    /** The header label of the temporal column. */
    private static final String FOUNDED_HEADER = "Founded";

    /** The headcount written into the numeric-cell showcase. */
    private static final int HEADCOUNT_VALUE = 42;

    /** The date written into the temporal-cell showcase. */
    private static final LocalDate FOUNDED_ON = LocalDate.of(1999, 3, 14);

    /** A row count comfortably above the streaming window. */
    private static final int STREAMED_ROW_COUNT = 250;

    /** A window small enough that most rows are flushed to disk. */
    private static final int SMALL_WINDOW = 10;

    @Test
    void shouldAdvertiseExcelFormatAndMediaType() {

        final ExcelExportPort port = new ExcelExportPort();

        assertThat(port.format()).isEqualTo(ExportFormat.EXCEL);
        assertThat(port.fileExtension()).isEqualTo("xlsx");
        assertThat(port.contentType()).contains("spreadsheetml.sheet");
    }

    @Test
    void shouldWriteHeaderAndRowsWhenExporting() throws IOException {

        final byte[] document = write(List.of(ExportColumn.visible(NAME, NAME_HEADER)),
            List.of(rowOf(Map.of(NAME, COMPANY)), rowOf(Map.of(NAME, OTHER_COMPANY))));

        try (Workbook workbook = read(document)) {

            final Sheet sheet = workbook.getSheetAt(0);

            assertThat(sheet.getRow(0).getCell(0).getStringCellValue()).isEqualTo(NAME_HEADER);
            assertThat(sheet.getRow(1).getCell(0).getStringCellValue()).isEqualTo(COMPANY);
            assertThat(sheet.getRow(2).getCell(0).getStringCellValue()).isEqualTo(OTHER_COMPANY);
        }
    }

    @Test
    void shouldWriteNumberAsNumericCellWhenExporting() throws IOException {

        final byte[] document = write(List.of(ExportColumn.visible(HEADCOUNT, HEADCOUNT_HEADER)),
            List.of(rowOf(Map.of(HEADCOUNT, HEADCOUNT_VALUE))));

        try (Workbook workbook = read(document)) {

            final Cell cell = workbook.getSheetAt(0).getRow(1).getCell(0);

            assertThat(cell.getCellType()).isEqualTo(CellType.NUMERIC);
            assertThat(cell.getNumericCellValue()).isEqualTo((double) HEADCOUNT_VALUE);
        }
    }

    @Test
    void shouldWriteDateAsDateFormattedCellWhenExporting() throws IOException {

        final byte[] document = write(List.of(ExportColumn.visible(FOUNDED, FOUNDED_HEADER)),
            List.of(rowOf(Map.of(FOUNDED, FOUNDED_ON))));

        try (Workbook workbook = read(document)) {

            final Cell cell = workbook.getSheetAt(0).getRow(1).getCell(0);

            assertThat(cell.getCellType()).isEqualTo(CellType.NUMERIC);
            assertThat(cell.getLocalDateTimeCellValue().toLocalDate()).isEqualTo(FOUNDED_ON);
        }
    }

    @Test
    void shouldMaskRestrictedColumnAsTextWhenExporting() throws IOException {

        final byte[] document = write(List.of(ExportColumn.masked(EMAIL, EMAIL_HEADER, MaskStrategy.DOMAIN_ONLY)),
            List.of(rowOf(Map.of(EMAIL, SECRET))));

        try (Workbook workbook = read(document)) {

            final Cell cell = workbook.getSheetAt(0).getRow(1).getCell(0);

            assertThat(cell.getCellType()).as("a masked value is text, never a typed cell").isEqualTo(CellType.STRING);
            assertThat(cell.getStringCellValue()).isNotEqualTo(SECRET);
        }
        assertThat(new String(document, StandardCharsets.ISO_8859_1))
            .as("the raw secret never reaches the document bytes")
            .doesNotContain(SECRET);
    }

    @Test
    void shouldWriteEmptyCellWhenRowHoldsNoValue() throws IOException {

        final byte[] document = write(List.of(ExportColumn.visible(NAME, NAME_HEADER)), List.of(rowOf(Map.of())));

        try (Workbook workbook = read(document)) {

            assertThat(workbook.getSheetAt(0).getRow(1).getCell(0).getStringCellValue()).isEmpty();
        }
    }

    @Test
    void shouldWriteHeaderOnlyWhenNoRowsSupplied() throws IOException {

        final byte[] document = write(List.of(ExportColumn.visible(NAME, NAME_HEADER)), List.of());

        try (Workbook workbook = read(document)) {

            final Sheet sheet = workbook.getSheetAt(0);

            assertThat(sheet.getRow(0).getCell(0).getStringCellValue()).isEqualTo(NAME_HEADER);
            assertThat(sheet.getLastRowNum()).isZero();
        }
    }

    @Test
    void shouldStreamBeyondTheRowWindowWhenExporting() throws IOException {

        final ExcelExportPort port = new ExcelExportPort(SMALL_WINDOW);
        final ByteArrayOutputStream output = new ByteArrayOutputStream();

        port.write(List.of(ExportColumn.visible(HEADCOUNT, HEADCOUNT_HEADER)),
            IntStream.range(0, STREAMED_ROW_COUNT)
                .<ExportRow>mapToObj(index -> rowOf(Map.of(HEADCOUNT, index)))
                .iterator(),
            output);

        try (Workbook workbook = read(output.toByteArray())) {

            final Sheet sheet = workbook.getSheetAt(0);

            assertThat(sheet.getLastRowNum()).as("every row above the window survives the flush")
                .isEqualTo(STREAMED_ROW_COUNT);
            assertThat(sheet.getRow(STREAMED_ROW_COUNT).getCell(0).getNumericCellValue())
                .isEqualTo(STREAMED_ROW_COUNT - 1d);
        }
    }

    private static byte[] write(final List<ExportColumn> columns, final List<ExportRow> rows) throws IOException {

        final ByteArrayOutputStream output = new ByteArrayOutputStream();
        new ExcelExportPort().write(columns, rows.iterator(), output);
        return output.toByteArray();
    }

    private static Workbook read(final byte[] document) throws IOException {

        return new XSSFWorkbook(new ByteArrayInputStream(document));
    }

    private static ExportRow rowOf(final Map<String, Object> values) {

        return values::get;
    }
}
