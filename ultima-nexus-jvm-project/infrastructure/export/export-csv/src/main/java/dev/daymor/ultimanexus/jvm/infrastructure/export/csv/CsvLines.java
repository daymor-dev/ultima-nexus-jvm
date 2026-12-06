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

import java.util.List;

import dev.daymor.ultimanexus.jvm.application.port.output.export.ExportColumn;
import dev.daymor.ultimanexus.jvm.application.port.output.export.ExportRow;
import dev.daymor.ultimanexus.jvm.application.port.output.export.ExportValues;

/**
 * Renders the header and data lines of an RFC 4180 document.
 *
 * <p>
 * The quoting rules live here alone so the blocking and reactive CSV ports
 * cannot drift: both render identical bytes for identical rows, and a fix
 * to the escaping applies to both at once.
 * </p>
 *
 * {@snippet :
 *
 * CsvLines lines = new CsvLines(',');
 *
 * String header = lines.header(columns);
 *
 * String row = lines.row(columns, exportRow);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class CsvLines {

    /** The record separator RFC 4180 mandates. */
    static final String RECORD_SEPARATOR = "\r\n";

    /** The byte-order mark some spreadsheet tools require to detect UTF-8. */
    static final char BYTE_ORDER_MARK = '﻿';

    /** The character enclosing a field that carries a delimiter or a newline. */
    private static final char QUOTE = '"';

    /** The character separating one field from the next. */
    private final char delimiter;

    /**
     * Creates a renderer using the given field delimiter.
     *
     * @param fieldDelimiter the character separating fields.
     */
    CsvLines(final char fieldDelimiter) {

        this.delimiter = fieldDelimiter;
    }

    /**
     * Renders the header line, terminated by the record separator.
     *
     * @param  columns the resolved columns, in order.
     * @return         the rendered line.
     */
    String header(final List<ExportColumn> columns) {

        final StringBuilder line = new StringBuilder();

        for (int i = 0; i < columns.size(); i++) {

            if (i > 0) {

                line.append(delimiter);
            }
            appendField(line, columns.get(i).header());
        }
        return line.append(RECORD_SEPARATOR).toString();
    }

    /**
     * Renders one data line, terminated by the record separator.
     *
     * @param  columns the resolved columns, in order.
     * @param  row     the row supplying each column's value.
     * @return         the rendered line.
     */
    String row(final List<ExportColumn> columns, final ExportRow row) {

        final StringBuilder line = new StringBuilder();

        for (int i = 0; i < columns.size(); i++) {

            if (i > 0) {

                line.append(delimiter);
            }

            final ExportColumn column = columns.get(i);
            appendField(line, ExportValues.render(column, row.value(column.property())));
        }
        return line.append(RECORD_SEPARATOR).toString();
    }

    private void appendField(final StringBuilder line, final String value) {

        if (!needsQuoting(value)) {

            line.append(value);
            return;
        }
        line.append(QUOTE);

        for (int i = 0; i < value.length(); i++) {

            final char character = value.charAt(i);

            if (character == QUOTE) {

                line.append(QUOTE);
            }
            line.append(character);
        }
        line.append(QUOTE);
    }

    private boolean needsQuoting(final String value) {

        for (int i = 0; i < value.length(); i++) {

            final char character = value.charAt(i);

            if (character == delimiter || character == QUOTE || character == '\r' || character == '\n') {

                return true;
            }
        }
        return false;
    }
}
