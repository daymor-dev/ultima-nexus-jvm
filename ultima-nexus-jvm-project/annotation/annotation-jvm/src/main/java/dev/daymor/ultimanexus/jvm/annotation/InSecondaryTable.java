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

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Routes a record component to a secondary table declared on the
 * enclosing entity via
 * {@link Persistence#secondaryTables() @Persistence(secondaryTables = ...)}.
 *
 * <p>
 * When present, the framework emits
 * {@code @Column(table = "<value>")} on the generated entity field
 * so Hibernate stores the column in the named secondary table
 * rather than the primary table. The secondary table must be
 * declared on the enclosing type via
 * {@link SecondaryTableRef} — the framework does not validate
 * unknown table names at compile time, but Hibernate will fail at
 * bootstrap if the table is not registered.
 * </p>
 *
 * <p>
 * Intended for legacy database integration where a single
 * conceptual entity is persisted across multiple physical tables
 * linked by a shared primary key. For greenfield schemas, prefer a
 * single table per entity and use {@code @Embedded} value objects
 * instead.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @Persistence(secondaryTables = @SecondaryTableRef(name = "company_details"))
 * public record Company(
 *     @Nullable UUID id, String name, @InSecondaryTable("company_details") String description,
 *     @InSecondaryTable("company_details") String logoUrl) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    Persistence#secondaryTables()
 * @see    SecondaryTableRef
 * @since  0.9.0
 */
@Target({
    ElementType.FIELD, ElementType.RECORD_COMPONENT
})
@Retention(RetentionPolicy.CLASS)
public @interface InSecondaryTable {

    /**
     * The secondary table name this field is stored in. Must
     * match a table declared in
     * {@link Persistence#secondaryTables()}.
     *
     * @return the secondary table name
     */
    String value();
}
