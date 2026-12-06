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

import java.io.IOException;
import java.io.OutputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Iterator;
import java.util.List;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;

import dev.daymor.ultimanexus.jvm.annotation.ExportFormat;
import dev.daymor.ultimanexus.jvm.application.port.output.export.ExportColumn;
import dev.daymor.ultimanexus.jvm.application.port.output.export.ExportPort;
import dev.daymor.ultimanexus.jvm.application.port.output.export.ExportRow;
import dev.daymor.ultimanexus.jvm.application.port.output.export.ExportValues;

/**
 * Writes an export as an Office Open XML workbook.
 *
 * <p>
 * Rendering streams through POI's windowed writer: only a bounded number
 * of rows is held in memory at once and everything above the window is
 * flushed to a temporary file, so a large export stays within a fixed
 * memory budget instead of growing with the row count. Those temporary
 * files are cleaned up before the method returns.
 * </p>
 *
 * <p>
 * A value is written as a typed cell — a number as a number, a boolean as
 * a boolean, a date as a date-formatted cell — so the spreadsheet sorts
 * and aggregates it correctly rather than treating everything as text. A
 * <em>masked</em> column is the deliberate exception: masking is defined
 * over text, so a masked value is rendered through {@link ExportValues}
 * and written as a string. Writing it as a typed cell would leak the
 * value the mask exists to hide.
 * </p>
 *
 * {@snippet :
 * ExportPort port = new ExcelExportPort();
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
public class ExcelExportPort implements ExportPort {

    /** The media type advertised for an Office Open XML workbook. */
    private static final String CONTENT_TYPE = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    /** The file-name extension of an Office Open XML workbook. */
    private static final String FILE_EXTENSION = "xlsx";

    /** The name given to the single sheet the export writes. */
    private static final String SHEET_NAME = "Export";

    /** The number of rows held in memory before older rows are flushed to disk. */
    private static final int DEFAULT_WINDOW_SIZE = 100;

    /** The date format applied to a temporal cell. */
    private static final String DATE_FORMAT = "yyyy-mm-dd";

    /** The date-time format applied to a temporal cell carrying a time. */
    private static final String DATE_TIME_FORMAT = "yyyy-mm-dd hh:mm:ss";

    /** The number of rows kept in memory while writing. */
    private final int windowSize;

    /**
     * Creates a port streaming with the default row window.
     *
     * {@snippet :
     *
     * ExportPort port = new ExcelExportPort();
     * }
     */
    public ExcelExportPort() {

        this(DEFAULT_WINDOW_SIZE);
    }

    /**
     * Creates a port streaming with the given row window.
     *
     * {@snippet :
     *
     * ExportPort port = new ExcelExportPort(500);
     * }
     *
     * @param rowWindowSize The number of rows held in memory before older
     *                      rows are flushed to a temporary file. A larger
     *                      window trades memory for fewer flushes.
     */
    public ExcelExportPort(final int rowWindowSize) {

        this.windowSize = rowWindowSize;
    }

    @Override
    public ExportFormat format() {

        return ExportFormat.EXCEL;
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

        // close() disposes the temporary files the row window flushed to disk.
        try (SXSSFWorkbook workbook = new SXSSFWorkbook(windowSize)) {

            final Sheet sheet = workbook.createSheet(SHEET_NAME);
            final CellStyles styles = CellStyles.of(workbook);
            int rowIndex = 0;

            writeHeader(sheet.createRow(rowIndex), columns, styles);

            while (rows.hasNext()) {

                rowIndex++;
                writeRow(sheet.createRow(rowIndex), columns, rows.next(), styles);
            }
            workbook.write(output);
            output.flush();
        }
    }

    private static void writeHeader(final Row row, final List<ExportColumn> columns, final CellStyles styles) {

        for (int i = 0; i < columns.size(); i++) {

            final Cell cell = row.createCell(i);
            cell.setCellValue(columns.get(i).header());
            cell.setCellStyle(styles.header());
        }
    }

    private static void writeRow(
        final Row row, final List<ExportColumn> columns, final ExportRow source, final CellStyles styles) {

        for (int i = 0; i < columns.size(); i++) {

            final ExportColumn column = columns.get(i);
            writeCell(row.createCell(i), column, source.value(column.property()), styles);
        }
    }

    private static
        void writeCell(final Cell cell, final ExportColumn column, final Object value, final CellStyles styles) {

        if (column.isMasked() || value == null) {

            cell.setCellValue(ExportValues.render(column, value));
            return;
        }

        switch (value) {

            case final Number number -> cell.setCellValue(number.doubleValue());
            case final Boolean flag -> cell.setCellValue(flag);
            case final LocalDate date -> {

                cell.setCellValue(date);
                cell.setCellStyle(styles.date());
            }
            case final LocalDateTime dateTime -> {

                cell.setCellValue(dateTime);
                cell.setCellStyle(styles.dateTime());
            }
            default -> cell.setCellValue(ExportValues.render(column, value));
        }
    }

    /**
     * The cell styles a workbook reuses across every row.
     *
     * <p>
     * A style is a workbook-scoped resource and a spreadsheet tolerates
     * only a bounded number of them, so each style is created once and
     * shared rather than created per cell.
     * </p>
     *
     * {@snippet :
     *
     * CellStyles styles = CellStyles.of(workbook);
     * }
     *
     * @param  header   The style applied to the header row.
     * @param  date     The style applied to a date cell.
     * @param  dateTime The style applied to a date-time cell.
     * @author          Malcolm Rozé
     * @since           0.9.0
     */
    private record CellStyles(CellStyle header, CellStyle date, CellStyle dateTime) {

        private static CellStyles of(final SXSSFWorkbook workbook) {

            final Font bold = workbook.createFont();
            bold.setBold(true);

            final CellStyle headerStyle = workbook.createCellStyle();
            headerStyle.setFont(bold);

            return new CellStyles(headerStyle, dateStyle(workbook, DATE_FORMAT), dateStyle(workbook, DATE_TIME_FORMAT));
        }

        private static CellStyle dateStyle(final SXSSFWorkbook workbook, final String pattern) {

            final CellStyle style = workbook.createCellStyle();
            style.setDataFormat(workbook.createDataFormat().getFormat(pattern));
            return style;
        }
    }
}
