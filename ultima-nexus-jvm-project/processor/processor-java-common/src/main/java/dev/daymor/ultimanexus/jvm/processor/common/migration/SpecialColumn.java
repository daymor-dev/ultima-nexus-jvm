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

package dev.daymor.ultimanexus.jvm.processor.common.migration;

/**
 * A framework-injected table column that a persistence backend adds
 * beyond an entity's declared fields — an auditing timestamp, a version
 * counter, or a soft-delete marker.
 *
 * <p>
 * The record is the vendor-neutral vehicle the persistence SPI uses to
 * tell the migration generator which extra columns an entity's table
 * needs, so the generated DDL matches the generated entity. The backend
 * that owns the special field (Spring Data auditing, Hibernate
 * versioning, etc.) supplies the column name and SQL type; the
 * migration layer stays free of any vendor type.
 * </p>
 *
 * {@snippet :
 *
 * SpecialColumn version = new SpecialColumn("version", "bigint", false);
 *
 * SpecialColumn createdAt = new SpecialColumn("created_at", "timestamptz", true);
 *
 * SpecialColumn versioned = new SpecialColumn("version", "bigint", false, "0");
 * }
 *
 * @param  name       the database column name (already in the backend's
 *                    naming convention, e.g. {@code "created_at"})
 * @param  sqlType    the rendered SQL type (e.g. {@code "bigint"},
 *                    {@code "timestamptz"}, {@code "varchar"})
 * @param  nullable   whether the column accepts {@code NULL}
 * @param  addDefault the SQL literal an {@code ALTER TABLE ... ADD COLUMN} fills existing rows with when
 *                    the column is required (for example {@code "0"}), or an empty string when the
 *                    column has none; the creation of a table never renders it
 * @author            Malcolm Rozé
 * @since             0.9.0
 */
public record SpecialColumn(String name, String sqlType, boolean nullable, String addDefault) {

    /**
     * Creates a column without a default for the rows of an existing table.
     *
     * @param name     the database column name
     * @param sqlType  the rendered SQL type
     * @param nullable whether the column accepts {@code NULL}
     */
    public SpecialColumn(final String name, final String sqlType, final boolean nullable) {

        this(name, sqlType, nullable, "");
    }
}
