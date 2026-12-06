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

package dev.daymor.ultimanexus.jvm.processor.common.export;

import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.annotation.ExportFormat;

/**
 * The resolved {@code @Export} configuration of a {@code @GenerateStack}
 * entity — which download formats the controller exposes, which fields the
 * document carries, the download's base name, and its row ceiling.
 *
 * <p>
 * {@code present} records whether the entity carries {@code @Export} at all.
 * {@code fields} is empty when the annotation names none, which means "every
 * field the caller may read." {@code fileName} is empty when the annotation
 * leaves it to be derived from the entity name. {@code maxRows} is
 * non-positive when the export is unbounded.
 * </p>
 *
 * @param  present  whether the entity carries the {@code @Export} annotation.
 * @param  formats  the formats an endpoint is generated for, in declaration
 *                  order; empty only when the entity carries no annotation.
 * @param  fields   the field names written to the document, in order; empty
 *                  means every readable field.
 * @param  fileName the download's base name without extension; empty means
 *                  derive it from the entity.
 * @param  maxRows  the greatest number of rows a single export may write;
 *                  non-positive leaves it unbounded.
 * @author          Malcolm Rozé
 * @see             dev.daymor.ultimanexus.jvm.annotation.Export
 * @since           0.9.0
 */
public record ExportConfig(
    boolean present, Set<ExportFormat> formats, List<String> fields, String fileName, long maxRows) {

    /** The shared disabled configuration returned by {@link #disabled()}. */
    private static final ExportConfig DISABLED
        = new ExportConfig(false, EnumSet.noneOf(ExportFormat.class), List.of(), "", -1);

    /**
     * Canonical constructor performing null-validation and defensively
     * copying the collections so the record stays immutable and its formats
     * keep declaration order.
     *
     * @param present  whether the entity carries the annotation.
     * @param formats  the requested formats.
     * @param fields   the exported field names.
     * @param fileName the download base name.
     * @param maxRows  the row ceiling.
     */
    public ExportConfig {

        Objects.requireNonNull(formats, "formats");
        Objects.requireNonNull(fields, "fields");
        Objects.requireNonNull(fileName, "fileName");

        // A LinkedHashSet preserves declaration order the way EnumSet.copyOf, which
        // re-sorts by ordinal, would not — the generated per-format endpoints and
        // the frontend "Export ▾" menu list the formats as the annotation declared.
        formats = Collections.unmodifiableSet(new LinkedHashSet<>(formats));
        fields = List.copyOf(fields);
    }

    /**
     * Returns the disabled configuration, for an entity that carries no
     * {@code @Export} annotation.
     *
     * @return the shared disabled {@code ExportConfig}.
     */
    public static ExportConfig disabled() {

        return DISABLED;
    }

    /**
     * Returns whether the entity exposes any export endpoint.
     *
     * @return {@code true} when the annotation is present with at least one
     *         format.
     */
    public boolean isEnabled() {

        return present && !formats.isEmpty();
    }

    /**
     * Returns whether the export is capped at a fixed number of rows.
     *
     * @return {@code true} when {@link #maxRows()} is positive.
     */
    public boolean hasRowLimit() {

        return maxRows > 0;
    }
}
