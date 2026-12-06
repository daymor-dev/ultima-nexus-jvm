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

import org.jspecify.annotations.Nullable;

/**
 * A single row of an exported document, read one property at a time.
 *
 * <p>
 * The export pipeline never materialises the whole document: a renderer
 * pulls each row's values through this interface as it writes them, so a
 * row implementation may adapt a DTO, a map, or a projection without the
 * export module knowing which. Returning {@code null} from
 * {@link #value(String)} yields an empty cell rather than the literal text
 * {@code null}.
 * </p>
 *
 * {@snippet :
 * ExportRow row = property -> switch (property) {
 *
 *     case "name" -> "Acme Corporation";
 *     case "email" -> "contact@acme.example";
 *     default -> null;
 * };
 *
 * System.out.println(row.value("name")); // Outputs: Acme Corporation
 * }
 *
 * @author Malcolm Rozé
 * @see    ExportColumn
 * @since  0.9.0
 */
@FunctionalInterface
public interface ExportRow {

    /**
     * Returns the value held by this row for the given property.
     *
     * {@snippet :
     *
     * Object name = row.value("name");
     * }
     *
     * @param  property The property name to read, never {@code null}.
     * @return          The value, or {@code null} when this row holds no
     *                  value for the property.
     */
    @Nullable
    Object value(String property);
}
