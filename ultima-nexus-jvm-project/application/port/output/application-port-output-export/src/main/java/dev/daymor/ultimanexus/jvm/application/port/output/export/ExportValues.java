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

import dev.daymor.ultimanexus.jvm.annotation.MaskApplier;
import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;

/**
 * Turns a raw row value into the text a renderer writes for one column.
 *
 * <p>
 * Every renderer funnels its cell values through this class so that a
 * masked column is redacted identically in every document format. Because
 * masking is defined over text, a value is rendered to its string form
 * before the mask is applied — a renderer must therefore never write a raw
 * value for a masked column and mask it afterwards.
 * </p>
 *
 * {@snippet :
 * ExportColumn email = ExportColumn.masked("email", "Email", MaskStrategy.DOMAIN_ONLY);
 *
 * String cell = ExportValues.render(email, "contact@acme.example");
 * System.out.println(cell); // Outputs: ***@acme.example
 * }
 *
 * @author Malcolm Rozé
 * @see    ExportColumn
 * @since  0.9.0
 */
public final class ExportValues {

    /** The text written for a value the row does not hold. */
    private static final String EMPTY_CELL = "";

    private ExportValues() {

        // Not instantiable
    }

    /**
     * Renders one cell, applying the column's mask when it carries one.
     *
     * <p>
     * A {@code null} value renders as an empty cell rather than the literal
     * text {@code null}, for both masked and unmasked columns.
     * </p>
     *
     * {@snippet :
     *
     * String cell = ExportValues.render(column, row.value(column.property()));
     * }
     *
     * @param  column The column being written, supplying the mask.
     * @param  value  The raw value read from the row, possibly
     *                {@code null}.
     * @return        The text to write, never {@code null}.
     */
    public static String render(final ExportColumn column, final @Nullable Object value) {

        final MaskStrategy mask = column.mask();

        if (value == null) {

            return EMPTY_CELL;
        }

        final String text = String.valueOf(value);

        if (mask == null) {

            return text;
        }

        return Objects.requireNonNullElse(MaskApplier.apply(text, mask), EMPTY_CELL);
    }
}
