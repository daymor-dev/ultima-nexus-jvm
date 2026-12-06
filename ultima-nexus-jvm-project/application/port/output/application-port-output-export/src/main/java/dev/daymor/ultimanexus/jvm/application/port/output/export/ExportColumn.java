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

import java.util.Objects;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;

/**
 * A single resolved column of an exported document.
 *
 * <p>
 * A column pairs the property name read from each row with the header
 * label written into the document, and carries the mask that must be
 * applied to every value in that column. A column whose value must never
 * reach the caller is not represented here at all — it is dropped while
 * the column list is being resolved, so that the header row and every
 * data row stay aligned for the whole document.
 * </p>
 *
 * {@snippet :
 * ExportColumn visible = ExportColumn.visible("name", "Name");
 * ExportColumn masked = ExportColumn.masked("email", "Email", MaskStrategy.DOMAIN_ONLY);
 *
 * System.out.println(visible.isMasked()); // Outputs: false
 * System.out.println(masked.isMasked()); // Outputs: true
 * }
 *
 * @param  property The row property name this column reads.
 * @param  header   The label written into the document header row.
 * @param  mask     The mask applied to every value, or {@code null} when
 *                  the raw value is disclosed unchanged.
 * @author          Malcolm Rozé
 * @see             ExportColumns
 * @since           0.9.0
 */
public record ExportColumn(String property, String header, @Nullable MaskStrategy mask) {

    /**
     * Canonical constructor validating the required components.
     *
     * @param property The row property name this column reads.
     * @param header   The label written into the document header row.
     * @param mask     The mask applied to every value, or {@code null}.
     */
    public ExportColumn {

        Objects.requireNonNull(property, "property");
        Objects.requireNonNull(header, "header");
    }

    /**
     * Creates a column whose values are disclosed unchanged.
     *
     * {@snippet :
     *
     * ExportColumn column = ExportColumn.visible("name", "Name");
     * }
     *
     * @param  property The row property name this column reads.
     * @param  header   The label written into the document header row.
     * @return          A column carrying no mask.
     */
    public static ExportColumn visible(final String property, final String header) {

        return new ExportColumn(property, header, null);
    }

    /**
     * Creates a column whose values are masked before being written.
     *
     * {@snippet :
     *
     * ExportColumn column = ExportColumn.masked("email", "Email", MaskStrategy.DOMAIN_ONLY);
     * }
     *
     * @param  property The row property name this column reads.
     * @param  header   The label written into the document header row.
     * @param  mask     The mask applied to every value in this column.
     * @return          A column carrying the given mask.
     */
    public static ExportColumn masked(final String property, final String header, final MaskStrategy mask) {

        return new ExportColumn(property, header, Objects.requireNonNull(mask, "mask"));
    }

    /**
     * Indicates whether values in this column are masked before writing.
     *
     * {@snippet :
     *
     * if (column.isMasked()) {
     *
     *     System.out.println("column " + column.header() + " is masked");
     * }
     * }
     *
     * @return {@code true} when a mask is applied to every value.
     */
    public boolean isMasked() {

        return mask != null;
    }
}
