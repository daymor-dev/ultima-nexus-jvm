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

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Nested annotation referencing a secondary table for
 * multi-table entity mapping.
 *
 * {@snippet :
 * @Persistence(secondaryTables = @SecondaryTableRef(
 *     name = "company_details",
 *     pkJoinColumn = "company_id"))
 * }
 *
 * @author Malcolm Rozé
 * @see    Persistence#secondaryTables()
 * @since  0.9.0
 */
@Target({})
@Retention(RetentionPolicy.CLASS)
public @interface SecondaryTableRef {

    /**
     * The secondary table name.
     *
     * @return the table name
     */
    String name();

    /**
     * The primary key join column name.
     *
     * @return the join column name, or empty for default
     */
    String pkJoinColumn() default "";
}
