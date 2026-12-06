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

package dev.daymor.ultimanexus.jvm.annotation;

/**
 * The file format an export endpoint renders its rows in.
 *
 * <p>
 * Each format is a pluggable renderer behind the neutral
 * {@code ExportPort}, and only the requested format's renderer is
 * loaded. Every renderer streams, so an export is bounded in memory no
 * matter how many rows it covers.
 * </p>
 *
 * {@snippet :
 * @Export(formats = {
 *     ExportFormat.CSV, ExportFormat.EXCEL
 * })
 * public record Invoice(@Nullable UUID id, String reference) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    Export
 * @since  0.9.0
 */
public enum ExportFormat {

    /**
     * Comma-separated values — the always-available default, the
     * cheapest to stream and the most portable.
     */
    CSV,

    /**
     * A spreadsheet workbook, written row by row so a large export
     * never materialises whole in memory.
     */
    EXCEL,

    /**
     * A paginated document, for an export meant to be read or printed
     * rather than re-imported.
     */
    PDF
}
